package com.otoviser.backend;

import com.otoviser.backend.auth.mail.VerificationMailSender;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Sign-in protection copied from AlgoryQR: lockout, session rules, devices, e-mail verification, code-based password change. */
@SpringBootTest(properties = {
        "app.auth.email-verification.enabled=true",
        "app.auth.login-max-failures=3"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthHardeningIntegrationTest {

    private static final String PASSWORD = "guclu-sifre-1";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CapturingMailSender mail;

    @Test
    void repeatedWrongPasswordsLockTheAccount() throws Exception {
        String email = registerCustomer()[1];
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(login(email, "yanlis-sifre"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        }
        // The fourth miss starts a lock; even the right password waits now.
        mockMvc.perform(login(email, "yanlis-sifre")).andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        mockMvc.perform(login(email, PASSWORD))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("LOGIN_LOCKED"));
        // Unknown accounts get the same answer as a wrong password.
        mockMvc.perform(login("yok-" + email, PASSWORD)).andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void refreshGraceSignOutAndOtherDevices() throws Exception {
        String[] customer = registerCustomer();
        String refreshA = JsonPath.read(customer[2], "$.refreshToken");

        // A retried refresh (lost answer) inside the grace window still works.
        String first = body(json(post("/api/v1/auth/refresh"), refresh(refreshA)));
        String retry = body(json(post("/api/v1/auth/refresh"), refresh(refreshA)));
        String refreshC = JsonPath.read(retry, "$.refreshToken");
        String accessC = "Bearer " + JsonPath.read(retry, "$.accessToken");
        org.junit.jupiter.api.Assertions.assertNotNull(JsonPath.read(first, "$.accessToken"));

        // A second device signs in; both are listed, this one marked current.
        String other = body(login(customer[1], PASSWORD));
        String otherAccess = "Bearer " + JsonPath.read(other, "$.accessToken");
        String otherRefresh = JsonPath.read(other, "$.refreshToken");
        mockMvc.perform(auth(accessC, get("/api/v1/auth/sessions")))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[?(@.current == true)]", hasSize(1)));

        // "Diğer cihazlardan çıkış yap": the other device's access token stops at once, its refresh says why.
        mockMvc.perform(auth(accessC, post("/api/v1/auth/sessions/revoke-others")))
                .andExpect(jsonPath("$.revoked").value(1));
        mockMvc.perform(auth(otherAccess, get("/api/v1/market/vehicles"))).andExpect(status().isUnauthorized());
        mockMvc.perform(json(post("/api/v1/auth/refresh"), refresh(otherRefresh)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("SESSION_REVOKED"));
        mockMvc.perform(auth(accessC, get("/api/v1/market/vehicles"))).andExpect(status().isOk());

        // Signing out ends this session too; doing it twice is harmless.
        mockMvc.perform(json(post("/api/v1/auth/logout"), refresh(refreshC))).andExpect(status().isNoContent());
        mockMvc.perform(json(post("/api/v1/auth/logout"), refresh(refreshC))).andExpect(status().isNoContent());
        mockMvc.perform(auth(accessC, get("/api/v1/market/vehicles"))).andExpect(status().isUnauthorized());
        mockMvc.perform(json(post("/api/v1/auth/refresh"), refresh(refreshC)))
                .andExpect(jsonPath("$.code").value("SESSION_REVOKED"));
        mockMvc.perform(json(post("/api/v1/auth/refresh"), refresh("bilinmeyen-token")))
                .andExpect(jsonPath("$.code").value("SESSION_EXPIRED"));
    }

    @Test
    void businessesVerifyTheirEmailBeforeUsingTheApp() throws Exception {
        String[] provider = registerProvider();
        String email = provider[1];
        org.junit.jupiter.api.Assertions.assertEquals(false, JsonPath.read(provider[2], "$.user.emailVerified"));

        mockMvc.perform(auth(provider[0], get("/api/v1/provider/business")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));
        mockMvc.perform(login(email, PASSWORD)).andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));
        // A new code cannot be asked for right away.
        mockMvc.perform(auth(provider[0], post("/api/v1/auth/email-verification/request-code")))
                .andExpect(jsonPath("$.code").value("VERIFICATION_COOLDOWN"));

        String code = mail.codes.get(email);
        String wrong = code.equals("000000") ? "111111" : "000000";
        mockMvc.perform(auth(provider[0], json(post("/api/v1/auth/email-verification/confirm"), "{\"code\": \"%s\"}".formatted(wrong))))
                .andExpect(jsonPath("$.code").value("VERIFICATION_CODE_INVALID"));
        mockMvc.perform(auth(provider[0], json(post("/api/v1/auth/email-verification/confirm"), "{\"code\": \"%s\"}".formatted(code))))
                .andExpect(jsonPath("$.verified").value(true));
        mockMvc.perform(auth(provider[0], get("/api/v1/provider/business"))).andExpect(status().isOk());
        mockMvc.perform(login(email, PASSWORD)).andExpect(status().isOk());

        // From the sign-in screen: verify by e-mail address, then sign in.
        String second = registerProvider()[1];
        mockMvc.perform(json(post("/api/v1/auth/email-verification/verify"),
                        "{\"email\": \"%s\", \"code\": \"%s\"}".formatted(second, mail.codes.get(second))))
                .andExpect(jsonPath("$.verified").value(true));
        mockMvc.perform(login(second, PASSWORD)).andExpect(status().isOk());

        // Customers are never asked.
        String[] customer = registerCustomer();
        org.junit.jupiter.api.Assertions.assertEquals(true, JsonPath.read(customer[2], "$.user.emailVerified"));
        mockMvc.perform(auth(customer[0], get("/api/v1/market/vehicles"))).andExpect(status().isOk());
    }

    @Test
    void passwordChangeWithEmailedCode() throws Exception {
        String[] customer = registerCustomer();
        String other = body(login(customer[1], PASSWORD));
        String otherRefresh = JsonPath.read(other, "$.refreshToken");

        mockMvc.perform(auth(customer[0], post("/api/v1/auth/password-change/request-code")))
                .andExpect(jsonPath("$.maskedEmail").value(org.hamcrest.Matchers.containsString("***")))
                .andExpect(jsonPath("$.validityMinutes").value(5));
        String code = mail.codes.get(customer[1]);
        String newPassword = "yeni-sifre-22";

        mockMvc.perform(auth(customer[0], json(post("/api/v1/auth/password-change/confirm"), confirm(code, newPassword, "baska-sifre-1"))))
                .andExpect(jsonPath("$.code").value("PASSWORD_CONFIRM_MISMATCH"));
        mockMvc.perform(auth(customer[0], json(post("/api/v1/auth/password-change/confirm"), confirm(code, PASSWORD, PASSWORD))))
                .andExpect(jsonPath("$.code").value("PASSWORD_SAME_AS_OLD"));
        mockMvc.perform(auth(customer[0], json(post("/api/v1/auth/password-change/confirm"), confirm(code, newPassword, newPassword))))
                .andExpect(status().isNoContent());

        // This device stays in, the other one is signed out, and only the new password works.
        mockMvc.perform(auth(customer[0], get("/api/v1/market/vehicles"))).andExpect(status().isOk());
        mockMvc.perform(json(post("/api/v1/auth/refresh"), refresh(otherRefresh)))
                .andExpect(jsonPath("$.code").value("SESSION_REVOKED"));
        mockMvc.perform(login(customer[1], PASSWORD)).andExpect(status().isUnauthorized());
        mockMvc.perform(login(customer[1], newPassword)).andExpect(status().isOk());
        // A used code cannot be replayed.
        mockMvc.perform(auth(customer[0], json(post("/api/v1/auth/password-change/confirm"), confirm(code, "ucuncu-sifre-3", "ucuncu-sifre-3"))))
                .andExpect(jsonPath("$.code").value("VERIFICATION_CODE_INVALID"));
    }

    // --- helpers -------------------------------------------------------------------------------------------

    private String[] registerCustomer() throws Exception {
        String email = UUID.randomUUID() + "@otoviser.test";
        String response = mockMvc.perform(json(post("/api/v1/auth/register/customer"), """
                        {"fullName": "Ayşe Yılmaz", "email": "%s", "phone": "05320000000", "password": "%s"}
                        """.formatted(email, PASSWORD)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return new String[]{"Bearer " + JsonPath.read(response, "$.accessToken"), email, response};
    }

    private String[] registerProvider() throws Exception {
        String email = UUID.randomUUID() + "@otoviser.test";
        String response = mockMvc.perform(json(post("/api/v1/auth/register/provider"), """
                        {"fullName": "Mehmet Usta", "email": "%s", "password": "%s",
                         "business": {"name": "Güven Oto", "phone": "02163334455", "city": "Bursa", "district": "Nilüfer",
                                      "address": "Sanayi", "categories": ["REPAIR"]}}
                        """.formatted(email, PASSWORD)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return new String[]{"Bearer " + JsonPath.read(response, "$.accessToken"), email, response};
    }

    private MockHttpServletRequestBuilder login(String email, String password) {
        return json(post("/api/v1/auth/login"), "{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, password));
    }

    private static String refresh(String token) {
        return "{\"refreshToken\": \"%s\"}".formatted(token);
    }

    private static String confirm(String code, String password, String again) {
        return "{\"code\": \"%s\", \"newPassword\": \"%s\", \"confirmPassword\": \"%s\"}".formatted(code, password, again);
    }

    private String body(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private static MockHttpServletRequestBuilder auth(String token, MockHttpServletRequestBuilder request) {
        return request.header(HttpHeaders.AUTHORIZATION, token);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    /** Keeps the last code mailed to each address. */
    static class CapturingMailSender implements VerificationMailSender {
        final Map<String, String> codes = new ConcurrentHashMap<>();

        @Override
        public void send(Kind kind, String email, String userName, String code, int validityMinutes) {
            codes.put(email, code);
        }
    }

    @TestConfiguration
    static class MailCapture {
        @Bean
        @Primary
        CapturingMailSender capturingMailSender() {
            return new CapturingMailSender();
        }
    }
}
