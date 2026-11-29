package com.otoviser.backend.auth.web;

import jakarta.servlet.http.HttpServletRequest;

/** Where a sign-in came from; stored on the session so the account can list and close its devices. */
public record ClientInfo(String ipAddress, String userAgent, String device, String deviceType) {

    public static final ClientInfo UNKNOWN = new ClientInfo(null, null, DeviceUtils.UNKNOWN_DEVICE, "UNKNOWN");

    public static ClientInfo from(HttpServletRequest request) {
        if (request == null) {
            return UNKNOWN;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        String ip = forwarded != null && !forwarded.isBlank() ? forwarded.split(",")[0].trim() : request.getRemoteAddr();
        String userAgent = request.getHeader("User-Agent");
        return new ClientInfo(
                truncate(ip, 64),
                truncate(userAgent, 512),
                truncate(DeviceUtils.resolveDeviceName(userAgent), 128),
                DeviceUtils.resolveDeviceType(userAgent));
    }

    private static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
