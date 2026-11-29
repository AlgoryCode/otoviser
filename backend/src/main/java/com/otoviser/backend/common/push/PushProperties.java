package com.otoviser.backend.common.push;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param firebaseCredentialsFile path of the Firebase service account key; empty turns push off
 * @param fcmUrl                  FCM API root; only tests point it elsewhere
 */
@ConfigurationProperties(prefix = "app.push")
public record PushProperties(String firebaseCredentialsFile, String fcmUrl) {

    public PushProperties {
        if (fcmUrl == null || fcmUrl.isBlank()) {
            fcmUrl = "https://fcm.googleapis.com";
        }
    }
}
