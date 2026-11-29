package com.otoviser.backend;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Verified badge, reports, hidden reviews, account deletion and the admin panel API. */
@SpringBootTest(properties = {"app.platform-admin.email=panel@otoviser.test", "app.platform-admin.password=panel-sifre-1"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OtoViserTrustIntegrationTest {

    private static final String PASSWORD = "guclu-sifre-1";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void verificationReportsAndSuspension() throws Exception {
        String admin = login("panel@otoviser.test", "panel-sifre-1");
        String[] provider = register("provider");
        String customer = register("customer")[0];
        int businessId = JsonPath.read(body(auth(provider[0], get("/api/v1/provider/business"))), "$.id");

        // Customers and providers cannot reach the panel API; the admin cannot reach the workshop API.
        mockMvc.perform(auth(customer, get("/api/v1/admin/stats"))).andExpect(status().isForbidden());
        mockMvc.perform(auth(admin, get("/api/v1/vehicles"))).andExpect(status().isForbidden());

        // The owner uploads a PDF tax certificate; it waits for review and the badge is not shown yet.
        byte[] pdf = "%PDF-1.4 vergi levhasi".getBytes(StandardCharsets.US_ASCII);
        mockMvc.perform(multipart(org.springframework.http.HttpMethod.PUT, "/api/v1/provider/business/document")
                        .file(new MockMultipartFile("file", "levha.pdf", "application/pdf", pdf)).header(HttpHeaders.AUTHORIZATION, provider[0]))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verification").value("PENDING"))
                .andExpect(jsonPath("$.verified").value(false));
        mockMvc.perform(multipart(org.springframework.http.HttpMethod.PUT, "/api/v1/provider/business/document")
                        .file(new MockMultipartFile("file", "x.txt", "text/plain", "merhaba dunya!".getBytes())).header(HttpHeaders.AUTHORIZATION, provider[0]))
                .andExpect(jsonPath("$.code").value("DOCUMENT_INVALID"));

        mockMvc.perform(auth(admin, get("/api/v1/admin/businesses").param("verification", "PENDING")))
                .andExpect(jsonPath("$[?(@.business.id == %d)]".formatted(businessId), hasSize(1)));
        mockMvc.perform(auth(admin, get("/api/v1/admin/businesses/" + businessId + "/document")))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().contentType("application/pdf"));
        mockMvc.perform(auth(admin, json(put("/api/v1/admin/businesses/" + businessId + "/verification"), "{\"decision\": \"APPROVE\"}")))
                .andExpect(jsonPath("$.business.verified").value(true));
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses/" + businessId)))
                .andExpect(jsonPath("$.verified").value(true))
                .andExpect(jsonPath("$.verification").doesNotExist());

        // A customer reports the business twice: only one open report is kept.
        String report = "{\"businessId\": %d, \"reason\": \"WRONG_INFO\", \"description\": \"Adres yanlış\"}".formatted(businessId);
        mockMvc.perform(auth(customer, json(post("/api/v1/reports"), report))).andExpect(status().isNoContent());
        mockMvc.perform(auth(customer, json(post("/api/v1/reports"), report))).andExpect(status().isNoContent());
        mockMvc.perform(auth(customer, json(post("/api/v1/reports"), "{\"reason\": \"SPAM\"}")))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mockMvc.perform(auth(admin, get("/api/v1/admin/businesses/" + businessId + "/reports")))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].target").value("BUSINESS"))
                .andExpect(jsonPath("$[0].status").value("OPEN"));

        // Suspending takes the listing down and resolves the report.
        mockMvc.perform(auth(admin, json(put("/api/v1/admin/businesses/" + businessId + "/suspension"),
                        "{\"suspended\": true, \"reason\": \"Sahte ilan\"}")))
                .andExpect(jsonPath("$.business.active").value(false))
                .andExpect(jsonPath("$.openReports").value(0));
        mockMvc.perform(auth(customer, get("/api/v1/market/businesses/" + businessId))).andExpect(status().isNotFound());
        mockMvc.perform(auth(provider[0], get("/api/v1/provider/business")))
                .andExpect(jsonPath("$.suspendedReason").value("Sahte ilan"));
        mockMvc.perform(auth(customer, get("/api/v1/inbox/notifications")))
                .andExpect(jsonPath("$[0].type").value("ADMIN_NOTICE"));

        // Blocking a user stops sign-in.
        int providerUserId = JsonPath.read(provider[2], "$.user.id");
        mockMvc.perform(auth(admin, json(put("/api/v1/admin/users/" + providerUserId + "/active"), "{\"active\": false}")))
                .andExpect(jsonPath("$.person.active").value(false));
        mockMvc.perform(json(post("/api/v1/auth/login"), "{\"email\": \"%s\", \"password\": \"%s\"}".formatted(provider[1], PASSWORD)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(auth(admin, get("/api/v1/admin/stats"))).andExpect(jsonPath("$.verifiedBusinesses").isNumber());
    }

    @Test
    void customerDeletesAccount() throws Exception {
        String[] customer = register("customer");
        mockMvc.perform(auth(customer[0], json(post("/api/v1/market/vehicles"), "{\"plate\": \"06 KVK 06\"}")))
                .andExpect(status().isCreated());
        mockMvc.perform(auth(customer[0], json(post("/api/v1/auth/account/delete"), "{\"password\": \"yanlis-sifre\"}")))
                .andExpect(jsonPath("$.code").value("PASSWORD_MISMATCH"));
        mockMvc.perform(auth(customer[0], json(post("/api/v1/auth/account/delete"), "{\"password\": \"%s\"}".formatted(PASSWORD))))
                .andExpect(status().isNoContent());
        mockMvc.perform(json(post("/api/v1/auth/login"), "{\"email\": \"%s\", \"password\": \"%s\"}".formatted(customer[1], PASSWORD)))
                .andExpect(status().isUnauthorized());
        // The e-mail address is free again.
        mockMvc.perform(json(post("/api/v1/auth/register/customer"), """
                        {"fullName": "Yeni Hesap", "email": "%s", "phone": "05320000000", "password": "%s"}
                        """.formatted(customer[1], PASSWORD)))
                .andExpect(status().isCreated());
    }

    /** @return bearer token, e-mail, raw auth response */
    @Test
    void usersReportProblemsAndTheTeamAnswers() throws Exception {
        String admin = login("panel@otoviser.test", "panel-sifre-1");
        String customer = register("customer")[0];
        String provider = register("provider")[0];

        mockMvc.perform(auth(customer, json(post("/api/v1/support"), "{\"topic\": \"APP_BUG\", \"message\": \"kısa\"}")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(auth(customer, json(post("/api/v1/support"), "{\"message\": \"Konu seçmeden gönderilen bir mesaj\"}")))
                .andExpect(status().isBadRequest());
        int ticket = JsonPath.read(body(auth(customer, json(post("/api/v1/support"),
                "{\"topic\": \"APP_BUG\", \"message\": \"Randevu formu açılırken uygulama kapanıyor.\", \"platform\": \"ANDROID\", \"appVersion\": \"1.0\"}"))), "$.id");
        mockMvc.perform(auth(provider, json(post("/api/v1/support"), "{\"topic\": \"VERIFICATION\", \"message\": \"Onay başvurum ne zaman sonuçlanır?\"}")))
                .andExpect(status().isCreated());
        // Each user sees only their own.
        mockMvc.perform(auth(customer, get("/api/v1/support")))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].status").value("OPEN"));
        // The admin sees both open, with the sender; users cannot reach the admin inbox.
        mockMvc.perform(auth(customer, get("/api/v1/admin/support"))).andExpect(status().isForbidden());
        mockMvc.perform(auth(admin, get("/api/v1/admin/support").param("status", "OPEN")))
                .andExpect(jsonPath("$[?(@.id == " + ticket + ")].platform").value("ANDROID"))
                .andExpect(jsonPath("$[?(@.id == " + ticket + ")].userRole").value("CUSTOMER"));
        mockMvc.perform(auth(admin, json(put("/api/v1/admin/support/" + ticket + "/resolve"), "{\"answer\": \"Düzeltme bir sonraki sürümde.\"}")))
                .andExpect(jsonPath("$.status").value("RESOLVED"));
        mockMvc.perform(auth(customer, get("/api/v1/support")))
                .andExpect(jsonPath("$[0].answer").value("Düzeltme bir sonraki sürümde."));
        mockMvc.perform(auth(customer, get("/api/v1/inbox/notifications")))
                .andExpect(jsonPath("$[0].title").value("Bildiriminiz yanıtlandı"));
        // Five an hour at most.
        for (int i = 0; i < 4; i++) {
            mockMvc.perform(auth(customer, json(post("/api/v1/support"), "{\"topic\": \"OTHER\", \"message\": \"Deneme mesajı numara " + i + "\"}")))
                    .andExpect(status().isCreated());
        }
        mockMvc.perform(auth(customer, json(post("/api/v1/support"), "{\"topic\": \"OTHER\", \"message\": \"Bir tane daha deneme\"}")))
                .andExpect(jsonPath("$.code").value("SUPPORT_LIMIT_REACHED"));
    }

    private String[] register(String kind) throws Exception {
        String email = UUID.randomUUID() + "@otoviser.test";
        String payload = kind.equals("customer")
                ? """
                {"fullName": "Ayşe Yılmaz", "email": "%s", "phone": "05320000000", "password": "%s"}
                """.formatted(email, PASSWORD)
                : """
                {"fullName": "Mehmet Usta", "email": "%s", "password": "%s",
                 "business": {"name": "Güven Oto", "phone": "02163334455", "city": "Bursa", "district": "Nilüfer",
                              "address": "Sanayi", "categories": ["REPAIR"]}}
                """.formatted(email, PASSWORD);
        String response = mockMvc.perform(json(post("/api/v1/auth/register/" + kind), payload))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return new String[]{"Bearer " + JsonPath.read(response, "$.accessToken"), email, response};
    }

    private String login(String email, String password) throws Exception {
        String response = mockMvc.perform(json(post("/api/v1/auth/login"), "{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, password)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(response, "$.accessToken");
    }

    private String body(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request).andReturn().getResponse().getContentAsString();
    }

    private static MockHttpServletRequestBuilder auth(String token, MockHttpServletRequestBuilder request) {
        return request.header(HttpHeaders.AUTHORIZATION, token);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
