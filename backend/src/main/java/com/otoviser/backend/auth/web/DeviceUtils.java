package com.otoviser.backend.auth.web;

/**
 * Turns a User-Agent into a short device label ("OtoViser · iPhone", "Chrome / macOS").
 * The OtoViser app sends {@code OtoViser/1.0 (Android 16; Pixel 9)}-style agents; browsers are matched like AlgoryQR does.
 */
public final class DeviceUtils {

    static final String UNKNOWN_DEVICE = "Bilinmeyen cihaz";

    private DeviceUtils() {
    }

    public static String resolveDeviceType(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return "UNKNOWN";
        }
        String ua = userAgent.toLowerCase();
        if (ua.contains("ipad") || ua.contains("tablet") || ua.contains("kindle")) {
            return "TABLET";
        }
        if (ua.contains("mobile") || ua.contains("iphone") || ua.contains("android") || ua.contains("ios")
                || ua.contains("ipod") || ua.contains("phone")) {
            return "MOBILE";
        }
        if (ua.contains("windows") || ua.contains("macintosh") || ua.contains("mac os") || ua.contains("linux")
                || ua.contains("cros")) {
            return "DESKTOP";
        }
        return "UNKNOWN";
    }

    public static String resolveDeviceName(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return UNKNOWN_DEVICE;
        }
        String app = resolveApp(userAgent);
        if (app != null) {
            String model = resolveAppDeviceModel(userAgent);
            return app + " · " + (model != null ? model : resolveOperatingSystem(userAgent));
        }
        return resolveBrowser(userAgent) + " / " + resolveOperatingSystem(userAgent);
    }

    private static String resolveApp(String ua) {
        if (ua.startsWith("OtoViser/")) {
            return "OtoViser";
        }
        return null;
    }

    /** "OtoViser/1.0 (Android 16; Pixel 9)" → "Pixel 9". */
    private static String resolveAppDeviceModel(String ua) {
        int open = ua.indexOf('(');
        int close = ua.indexOf(')', open + 1);
        if (open < 0 || close < 0) {
            return null;
        }
        String[] parts = ua.substring(open + 1, close).split(";");
        String model = parts.length > 1 ? parts[1].trim() : null;
        return model == null || model.isBlank() ? null : model;
    }

    private static String resolveBrowser(String ua) {
        if (ua.contains("Edg/")) {
            return "Microsoft Edge";
        }
        if (ua.contains("OPR/") || ua.contains("Opera")) {
            return "Opera";
        }
        if (ua.contains("Chrome/")) {
            return "Chrome";
        }
        if (ua.contains("Safari/")) {
            return "Safari";
        }
        if (ua.contains("Firefox/")) {
            return "Firefox";
        }
        if (ua.startsWith("Ktor")) {
            return "Uygulama";
        }
        return "Bilinmeyen tarayıcı";
    }

    private static String resolveOperatingSystem(String ua) {
        if (ua.contains("iPhone") || ua.contains("iOS")) {
            return "iPhone";
        }
        if (ua.contains("iPad")) {
            return "iPad";
        }
        if (ua.contains("Android")) {
            return "Android";
        }
        if (ua.contains("Windows")) {
            return "Windows";
        }
        if (ua.contains("Mac OS X") || ua.contains("Macintosh")) {
            return "macOS";
        }
        if (ua.contains("Linux")) {
            return "Linux";
        }
        return "Bilinmeyen sistem";
    }
}
