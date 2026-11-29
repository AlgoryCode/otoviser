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

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Araç QR'ı: the owner's QR, the public page a scanner opens, messages and the two-way chat. */
@SpringBootTest(properties = "app.tag.rate-limit.public-requests-per-minute=1000")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OtoViserVehicleTagIntegrationTest {

    private static final String PASSWORD = "guclu-sifre-1";
    /** Smallest valid JPEG header plus padding: enough for the image type check. */
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F', 0, 1, 1, 0};

    @Autowired
    private MockMvc mockMvc;

    @Test
    void scannerReachesOwnerAndTheyChat() throws Exception {
        String owner = registerCustomer();
        String stranger = registerCustomer();
        int vehicleId = JsonPath.read(body(auth(owner, json(post("/api/v1/market/vehicles"),
                "{\"plate\": \"34 QR 34\", \"description\": \"Renault Clio 2019\"}"))), "$.id");

        // The owner's QR: a link with a secret code; nobody else can see it.
        String settings = body(auth(owner, get("/api/v1/tag/vehicles/" + vehicleId)));
        String link = JsonPath.read(settings, "$.qrLink");
        assertThat(link).contains("/t/");
        String token = link.substring(link.lastIndexOf('/') + 1);
        mockMvc.perform(auth(stranger, get("/api/v1/tag/vehicles/" + vehicleId))).andExpect(status().isNotFound());
        mockMvc.perform(auth(owner, get("/api/v1/tag/vehicles/" + vehicleId + "/qr-code")))
                .andExpect(status().isOk()).andExpect(content().contentType(MediaType.IMAGE_PNG));
        mockMvc.perform(auth(owner, get("/api/v1/tag/vehicles/" + vehicleId + "/qr-code/label")))
                .andExpect(status().isOk()).andExpect(content().contentType(MediaType.APPLICATION_PDF));

        // Scanning opens the page without an account; the owner chose what it shows.
        mockMvc.perform(get("/t/" + token)).andExpect(forwardedUrl("/tag.html"));
        mockMvc.perform(get("/api/v1/public/tags/" + token))
                .andExpect(jsonPath("$.plate").value("34QR34"))
                .andExpect(jsonPath("$.brand").value("Renault Clio 2019"))
                .andExpect(jsonPath("$.ownerPhone").doesNotExist())
                .andExpect(jsonPath("$.available").value(true));
        mockMvc.perform(auth(owner, json(put("/api/v1/tag/vehicles/" + vehicleId),
                        "{\"acceptsCalls\": false, \"showPlate\": false, \"showVehicleInfo\": true, \"showOwnerPhone\": true, \"ownerNote\": \"Hemen gelirim\"}")))
                .andExpect(jsonPath("$.showPlate").value(false));
        mockMvc.perform(get("/api/v1/public/tags/" + token))
                .andExpect(jsonPath("$.plate").doesNotExist())
                .andExpect(jsonPath("$.ownerPhone").value("05320000000"))
                .andExpect(jsonPath("$.ownerNote").value("Hemen gelirim"))
                .andExpect(jsonPath("$.acceptsCalls").value(false));
        mockMvc.perform(auth(owner, get("/api/v1/tag/vehicles/" + vehicleId + "/scans"))).andExpect(jsonPath("$", hasSize(2)));

        // A message; calls are off, and rude words are refused.
        String visitor = JsonPath.read(body(json(post("/api/v1/public/tags/" + token + "/messages"),
                "{\"senderName\": \"Ali\", \"senderPhone\": \"0532 111 22 33\", \"content\": \"Aracınız çıkışı kapatıyor.\"}")), "$.conversationToken");
        mockMvc.perform(json(post("/api/v1/public/tags/" + token + "/call-requests"), "{\"callbackPhone\": \"05321112233\"}"))
                .andExpect(jsonPath("$.code").value("CALLS_NOT_ACCEPTED"));
        mockMvc.perform(json(post("/api/v1/public/tags/" + token + "/messages"), "{\"content\": \"siktir git\"}"))
                .andExpect(jsonPath("$.code").value("MESSAGE_REJECTED"));

        // The owner sees it, unread, and answers; the visitor's page has the answer and can write back.
        String inbox = body(auth(owner, get("/api/v1/tag/messages")));
        int messageId = JsonPath.read(inbox, "$.content[0].id");
        assertThat((String) JsonPath.read(inbox, "$.content[0].vehiclePlate")).isEqualTo("34QR34");
        mockMvc.perform(auth(owner, get("/api/v1/tag/messages/unread-count"))).andExpect(jsonPath("$.count").value(1));
        mockMvc.perform(auth(stranger, get("/api/v1/tag/messages"))).andExpect(jsonPath("$.content", hasSize(0)));
        mockMvc.perform(auth(owner, json(post("/api/v1/tag/messages/" + messageId + "/replies"), "{\"content\": \"5 dakikaya geliyorum\"}")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/public/conversations/" + visitor))
                .andExpect(jsonPath("$.replies[0].content").value("5 dakikaya geliyorum"))
                .andExpect(jsonPath("$.replies[0].author").value("OWNER"));
        mockMvc.perform(json(post("/api/v1/public/conversations/" + visitor + "/replies"), "{\"content\": \"Teşekkürler\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(auth(owner, get("/api/v1/tag/messages/" + messageId)))
                .andExpect(jsonPath("$.replies", hasSize(2)));
        mockMvc.perform(auth(owner, patch("/api/v1/tag/messages/" + messageId + "/read"))).andExpect(jsonPath("$.read").value(true));
        mockMvc.perform(get("/api/v1/public/conversations/" + visitor)).andExpect(jsonPath("$.ownerSeen").value(true));

        // Read receipts off: the visitor no longer sees "seen", and the owner no longer sees the visitor's.
        mockMvc.perform(auth(owner, json(put("/api/v1/tag/vehicles/" + vehicleId),
                        "{\"acceptsCalls\": false, \"showPlate\": false, \"showVehicleInfo\": true, \"showOwnerPhone\": true, \"readReceipts\": false}")))
                .andExpect(jsonPath("$.readReceipts").value(false));
        mockMvc.perform(post("/api/v1/public/conversations/" + visitor + "/seen")).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/public/conversations/" + visitor))
                .andExpect(jsonPath("$.ownerSeen").value(false)).andExpect(jsonPath("$.readReceipts").value(false));
        mockMvc.perform(auth(owner, get("/api/v1/tag/messages/" + messageId))).andExpect(jsonPath("$.visitorSeenAt").doesNotExist());
        mockMvc.perform(auth(owner, json(put("/api/v1/tag/vehicles/" + vehicleId),
                "{\"acceptsCalls\": false, \"showPlate\": false, \"showVehicleInfo\": true, \"showOwnerPhone\": true, \"readReceipts\": true}")));
        mockMvc.perform(auth(owner, get("/api/v1/tag/messages/" + messageId))).andExpect(jsonPath("$.visitorSeenAt").exists());

        // A damage report with a photo the owner can open.
        mockMvc.perform(multipart("/api/v1/public/tags/" + token + "/damage-reports")
                        .file(new MockMultipartFile("photo", "hasar.jpg", "image/jpeg", JPEG))
                        .param("note", "Sağ arka çamurluk"))
                .andExpect(status().isAccepted());
        int damageId = JsonPath.read(body(auth(owner, get("/api/v1/tag/messages").param("type", "DAMAGE_REPORT"))), "$.content[0].id");
        mockMvc.perform(auth(owner, get("/api/v1/tag/messages/" + damageId + "/photo")))
                .andExpect(status().isOk()).andExpect(content().contentType(MediaType.IMAGE_JPEG));

        // A blocked number's messages are dropped without the sender noticing.
        mockMvc.perform(auth(owner, json(post("/api/v1/tag/blocked-phones"), "{\"messageId\": %d}".formatted(messageId))))
                .andExpect(status().isCreated());
        mockMvc.perform(json(post("/api/v1/public/tags/" + token + "/messages"),
                        "{\"senderPhone\": \"05321112233\", \"content\": \"Yine ben\"}"))
                .andExpect(status().isAccepted());
        mockMvc.perform(auth(owner, get("/api/v1/tag/messages").param("type", "MESSAGE")))
                .andExpect(jsonPath("$.content", hasSize(1)));

        // Paused: the page says so and refuses messages; a run-out pause counts as available again.
        mockMvc.perform(auth(owner, json(put("/api/v1/tag/vehicles/" + vehicleId + "/availability"),
                        "{\"paused\": true, \"pausedUntil\": \"%s\"}".formatted(Instant.now().plus(2, ChronoUnit.HOURS)))))
                .andExpect(jsonPath("$.available").value(false));
        mockMvc.perform(get("/api/v1/public/tags/" + token)).andExpect(jsonPath("$.available").value(false));
        mockMvc.perform(json(post("/api/v1/public/tags/" + token + "/messages"), "{\"content\": \"Merhaba\"}"))
                .andExpect(jsonPath("$.code").value("VEHICLE_PAUSED"));
        mockMvc.perform(auth(owner, json(put("/api/v1/tag/vehicles/" + vehicleId + "/availability"), "{\"paused\": false}")))
                .andExpect(jsonPath("$.available").value(true));

        // A new code: the old sticker stops working.
        String rotated = JsonPath.read(body(auth(owner, post("/api/v1/tag/vehicles/" + vehicleId + "/qr-code/rotate"))), "$.qrLink");
        assertThat(rotated).doesNotEndWith(token);
        mockMvc.perform(get("/api/v1/public/tags/" + token)).andExpect(status().isNotFound());

        // Deleting the conversation.
        mockMvc.perform(auth(owner, delete("/api/v1/tag/messages/" + messageId))).andExpect(status().isNoContent());
        // The visitor's page simply finds nothing any more (no hint that it was deleted).
        mockMvc.perform(get("/api/v1/public/conversations/" + visitor)).andExpect(jsonPath("$.replies", hasSize(0)));
        mockMvc.perform(auth(owner, get("/api/v1/tag/vehicles")))
                .andExpect(jsonPath("$[0].qrLink", startsWith("http")));
    }

    private String registerCustomer() throws Exception {
        String email = UUID.randomUUID() + "@otoviser.test";
        String response = mockMvc.perform(json(post("/api/v1/auth/register/customer"),
                        "{\"fullName\": \"Ayşe Yılmaz\", \"email\": \"%s\", \"phone\": \"05320000000\", \"password\": \"%s\"}".formatted(email, PASSWORD)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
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
