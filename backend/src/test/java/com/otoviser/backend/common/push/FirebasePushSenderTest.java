package com.otoviser.backend.common.push;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Runs the sender against a local stand-in for Google's token endpoint and FCM. */
class FirebasePushSenderTest {

    private final ObjectMapper json = new ObjectMapper();
    private final List<String> fcmBodies = new ArrayList<>();
    private final List<String> authHeaders = new ArrayList<>();
    private HttpServer server;
    private KeyPair keys;
    private int tokenRequests;

    @TempDir
    Path dir;

    @BeforeEach
    void start() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keys = generator.generateKeyPair();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/token", exchange -> {
            tokenRequests++;
            String form = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String assertion = URLDecoder.decode(form.substring(form.indexOf("assertion=") + 10), StandardCharsets.UTF_8);
            // The assertion must be signed by the service account's key and ask for the messaging scope.
            Claims claims = Jwts.parser().verifyWith(keys.getPublic()).build().parseSignedClaims(assertion).getPayload();
            assertEquals("push@test.iam.gserviceaccount.com", claims.getIssuer());
            assertEquals("https://www.googleapis.com/auth/firebase.messaging", claims.get("scope"));
            reply(exchange, 200, "{\"access_token\": \"oauth-1\", \"expires_in\": 3600}");
        });
        server.createContext("/v1/projects/test-project/messages:send", exchange -> {
            authHeaders.add(exchange.getRequestHeaders().getFirst("Authorization"));
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            fcmBodies.add(body);
            if (body.contains("dead-token")) {
                reply(exchange, 404, "{\"error\": {\"status\": \"NOT_FOUND\", \"details\": [{\"errorCode\": \"UNREGISTERED\"}]}}");
            } else {
                reply(exchange, 200, "{\"name\": \"projects/test-project/messages/1\"}");
            }
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void signsInOnceAndSendsTheMessage() throws Exception {
        FirebasePushSender sender = new FirebasePushSender(new PushProperties(keyFile(), base()));

        assertEquals(FirebasePushSender.Result.SENT,
                sender.send("phone-1", new PushMessage("Randevunuz onaylandı", "Usta Oto Servis · Pzt 10:00", 42L)));
        assertEquals(FirebasePushSender.Result.INVALID_TOKEN, sender.send("dead-token", new PushMessage("x", "y", null)));

        assertEquals(1, tokenRequests, "the OAuth token is reused");
        assertEquals("Bearer oauth-1", authHeaders.getFirst());
        JsonNode message = json.readTree(fcmBodies.getFirst()).path("message");
        assertEquals("phone-1", message.path("token").asText());
        assertEquals("Randevunuz onaylandı", message.path("notification").path("title").asText());
        assertEquals("42", message.path("data").path("bookingId").asText());
        assertEquals("otoviser", message.path("android").path("notification").path("channel_id").asText());
    }

    @Test
    void withoutAKeyNothingIsSent() {
        FirebasePushSender sender = new FirebasePushSender(new PushProperties("", base()));
        assertFalse(sender.enabled());
        assertEquals(FirebasePushSender.Result.DISABLED, sender.send("phone-1", new PushMessage("x", "y", null)));
        assertEquals(0, fcmBodies.size());
    }

    private String keyFile() throws IOException {
        String pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(keys.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n";
        Path file = dir.resolve("firebase.json");
        Files.writeString(file, json.writeValueAsString(Map.of(
                "type", "service_account",
                "project_id", "test-project",
                "client_email", "push@test.iam.gserviceaccount.com",
                "private_key", pem,
                "token_uri", base() + "/token")));
        return file.toString();
    }

    private String base() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    private static void reply(com.sun.net.httpserver.HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
