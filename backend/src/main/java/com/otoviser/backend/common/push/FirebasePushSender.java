package com.otoviser.backend.common.push;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Sends push notifications through the FCM HTTP v1 API with a Firebase service account: a signed JWT is traded for
 * a one-hour OAuth token, which is reused until shortly before it expires. Without a key file it does nothing, so
 * local runs and tests need no Firebase project.
 */
@Slf4j
@Component
public class FirebasePushSender {

    private static final String SCOPE = "https://www.googleapis.com/auth/firebase.messaging";
    private static final String DEFAULT_TOKEN_URI = "https://oauth2.googleapis.com/token";

    /** Outcome per device; the caller forgets tokens that FCM no longer knows. */
    public enum Result { SENT, INVALID_TOKEN, FAILED, DISABLED }

    /** Own instance: Spring Boot 4 configures Jackson 3, while jjwt brings this Jackson 2 mapper along. */
    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final Account account;
    private final String fcmUrl;

    private String accessToken;
    private Instant accessTokenExpiry = Instant.EPOCH;

    public FirebasePushSender(PushProperties properties) {
        this.fcmUrl = properties.fcmUrl();
        this.account = load(properties.firebaseCredentialsFile());
        if (account != null) {
            log.info("Push notifications enabled for Firebase project {}", account.projectId());
        }
    }

    public boolean enabled() {
        return account != null;
    }

    public Result send(String deviceToken, PushMessage message) {
        if (account == null) {
            return Result.DISABLED;
        }
        try {
            Map<String, Object> data = new LinkedHashMap<>();
            if (message.bookingId() != null) {
                data.put("bookingId", message.bookingId().toString());
            }
            if (message.tagMessageId() != null) {
                data.put("tagMessageId", message.tagMessageId().toString());
            }
            if (message.campaignId() != null) {
                data.put("campaignId", message.campaignId().toString());
            }
            Map<String, Object> body = Map.of("message", Map.of(
                    "token", deviceToken,
                    "notification", Map.of("title", message.title(), "body", message.body()),
                    "data", data,
                    "android", Map.of("priority", "high", "notification", Map.of("channel_id", "otoviser")),
                    "apns", Map.of("payload", Map.of("aps", Map.of("sound", "default")))));
            HttpRequest request = HttpRequest.newBuilder(
                            URI.create("%s/v1/projects/%s/messages:send".formatted(fcmUrl, account.projectId())))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + accessToken())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) {
                return Result.SENT;
            }
            // 404 UNREGISTERED: the app was removed or the token rotated.
            if (response.statusCode() == 404 || response.body().contains("UNREGISTERED") || response.body().contains("INVALID_ARGUMENT")) {
                return Result.INVALID_TOKEN;
            }
            log.warn("FCM rejected a push: {} {}", response.statusCode(), response.body());
            return Result.FAILED;
        } catch (IOException | RuntimeException ex) {
            log.warn("Push could not be sent: {}", ex.getMessage());
            return Result.FAILED;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return Result.FAILED;
        }
    }

    private synchronized String accessToken() throws IOException, InterruptedException {
        if (accessToken != null && Instant.now().isBefore(accessTokenExpiry.minusSeconds(60))) {
            return accessToken;
        }
        Instant now = Instant.now();
        String assertion = Jwts.builder()
                .issuer(account.clientEmail())
                // Google wants "aud" as a plain string; add() would write a one-element array and be refused.
                .audience().single(account.tokenUri())
                .claim("scope", SCOPE)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(3600)))
                .signWith(account.privateKey(), Jwts.SIG.RS256)
                .compact();
        String form = "grant_type=" + URLEncoder.encode("urn:ietf:params:oauth:grant-type:jwt-bearer", StandardCharsets.UTF_8)
                + "&assertion=" + URLEncoder.encode(assertion, StandardCharsets.UTF_8);
        HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create(account.tokenUri()))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build(), HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IOException("token request failed: " + response.statusCode() + " " + response.body());
        }
        JsonNode token = json.readTree(response.body());
        accessToken = token.path("access_token").asText();
        accessTokenExpiry = now.plusSeconds(token.path("expires_in").asLong(3600));
        return accessToken;
    }

    private Account load(String file) {
        if (!StringUtils.hasText(file)) {
            log.info("Push notifications off: FIREBASE_CREDENTIALS_FILE is not set");
            return null;
        }
        try {
            // The key's JSON itself (FIREBASE_CREDENTIALS_JSON, as hosting panels pass it) or a path to the file.
            String text = file.strip().startsWith("{") ? file : Files.readString(Path.of(file));
            JsonNode key = json.readTree(text);
            String pem = key.path("private_key").asText()
                    .replace("-----BEGIN PRIVATE KEY-----", "")
                    .replace("-----END PRIVATE KEY-----", "")
                    .replaceAll("\\s", "");
            PrivateKey privateKey = KeyFactory.getInstance("RSA")
                    .generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(pem)));
            String tokenUri = key.hasNonNull("token_uri") ? key.get("token_uri").asText() : DEFAULT_TOKEN_URI;
            return new Account(key.path("project_id").asText(), key.path("client_email").asText(), privateKey, tokenUri);
        } catch (Exception ex) {
            log.error("Push notifications off: could not read Firebase key: {}", ex.getMessage());
            return null;
        }
    }

    private record Account(String projectId, String clientEmail, PrivateKey privateKey, String tokenUri) {
    }
}
