package tw.toukou.atosworldtime.core;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.Locale;

/**
 * Loader-independent settings. Each Minecraft version loads and saves these
 * values in its own config file format.
 */
public final class Settings {
    public static final int MIN_INTERVAL_SECONDS = 5;
    public static final int MAX_INTERVAL_SECONDS = 3600;

    public static final String SOURCE_NTP = "ntp";
    public static final String SOURCE_SYSTEM = "system";
    /** HTTP JSON clock API (the ATOS clock API format). The URL has no default; the server owner fills it in. */
    public static final String SOURCE_API = "api";
    /** Pre-0.6 name of {@link #SOURCE_API}, still read from old configs and accepted in commands. */
    public static final String LEGACY_SOURCE_ATOS = "atos";

    public static final String DEFAULT_SOURCE = SOURCE_NTP;
    public static final String DEFAULT_NTP_SERVER = "time.apple.com";

    private String source = DEFAULT_SOURCE;
    private String ntpServer = DEFAULT_NTP_SERVER;
    private String timeZone = "";
    private String httpUrl = "";
    private int intervalSeconds = 30;
    private int ntpRefreshSeconds = 900;
    private int connectTimeoutMillis = 5000;
    private int readTimeoutMillis = 5000;
    private int deadbandSeconds = 4;
    private int minimumHardSyncSeconds = 60;
    private int staleAfterSeconds = 300;
    private int syncLogIntervalSeconds = 300;

    public static String normalizeSource(String value) {
        String text = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        if (SOURCE_NTP.equals(text) || SOURCE_SYSTEM.equals(text) || SOURCE_API.equals(text)) return text;
        if (LEGACY_SOURCE_ATOS.equals(text) || "http".equals(text)) return SOURCE_API;
        return null;
    }

    /** Parses a zone such as {@code Asia/Taipei}, {@code UTC+8} or {@code +09:00}; blank means the server default. */
    public static ZoneId parseZone(String value) {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty() || "default".equalsIgnoreCase(text) || "system".equalsIgnoreCase(text)) {
            return ZoneId.systemDefault();
        }
        try {
            return ZoneId.of(text);
        } catch (DateTimeException first) {
            String upper = text.toUpperCase(Locale.ROOT);
            if (upper.startsWith("UTC") || upper.startsWith("GMT")) {
                try {
                    return ZoneId.of("UTC" + text.substring(3).trim());
                } catch (DateTimeException ignored) {
                    // fall through
                }
            }
            throw new IllegalArgumentException("Unknown time zone: " + text);
        }
    }

    public static boolean isValidHost(String host) {
        if (host == null) return false;
        String text = host.trim();
        if (text.isEmpty() || text.length() > 253) return false;
        for (int index = 0; index < text.length(); index++) {
            char c = text.charAt(index);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                    || c == '.' || c == '-' || c == ':' || c == '[' || c == ']';
            if (!ok) return false;
        }
        return true;
    }

    /** An absolute http:// or https:// URL with a host and no spaces. */
    public static boolean isValidHttpUrl(String value) {
        if (value == null) return false;
        String text = value.trim();
        if (text.isEmpty() || text.length() > 2048 || text.indexOf(' ') >= 0) return false;
        try {
            java.net.URI uri = new java.net.URI(text);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            return ("http".equals(scheme) || "https".equals(scheme)) && uri.getHost() != null;
        } catch (java.net.URISyntaxException exception) {
            return false;
        }
    }

    public synchronized boolean hasHttpUrl() {
        return !httpUrl.isEmpty();
    }

    public synchronized ZoneId zone() {
        try {
            return parseZone(timeZone);
        } catch (IllegalArgumentException exception) {
            return ZoneId.systemDefault();
        }
    }

    public synchronized String zoneLabel() {
        return timeZone.trim().isEmpty() ? ZoneId.systemDefault().getId() + " (server default)" : zone().getId();
    }

    public synchronized int getHardSyncThresholdSeconds() {
        return Math.max(minimumHardSyncSeconds, intervalSeconds * 2);
    }

    public synchronized int getSmoothCorrectionWindowSeconds() {
        return Math.max(60, intervalSeconds * 2);
    }

    public synchronized String getSource() { return source; }
    public synchronized void setSource(String value) {
        String normalized = normalizeSource(value);
        source = normalized == null ? DEFAULT_SOURCE : normalized;
    }

    public synchronized String getNtpServer() { return ntpServer; }
    public synchronized void setNtpServer(String value) {
        ntpServer = isValidHost(value) ? value.trim() : DEFAULT_NTP_SERVER;
    }

    public synchronized String getTimeZone() { return timeZone; }
    public synchronized void setTimeZone(String value) {
        String text = value == null ? "" : value.trim();
        if ("default".equalsIgnoreCase(text) || "system".equalsIgnoreCase(text)) text = "";
        if (!text.isEmpty()) {
            try {
                text = parseZone(text).getId();
            } catch (IllegalArgumentException exception) {
                text = "";
            }
        }
        timeZone = text;
    }

    public synchronized String getHttpUrl() { return httpUrl; }
    public synchronized void setHttpUrl(String value) {
        httpUrl = isValidHttpUrl(value) ? value.trim() : "";
    }

    public synchronized int getIntervalSeconds() { return intervalSeconds; }
    public synchronized void setIntervalSeconds(int value) {
        intervalSeconds = clamp(value, MIN_INTERVAL_SECONDS, MAX_INTERVAL_SECONDS);
    }

    public synchronized int getNtpRefreshSeconds() { return ntpRefreshSeconds; }
    public synchronized void setNtpRefreshSeconds(int value) { ntpRefreshSeconds = clamp(value, 64, 86400); }

    public synchronized int getConnectTimeoutMillis() { return connectTimeoutMillis; }
    public synchronized void setConnectTimeoutMillis(int value) { connectTimeoutMillis = clamp(value, 1000, 30000); }

    public synchronized int getReadTimeoutMillis() { return readTimeoutMillis; }
    public synchronized void setReadTimeoutMillis(int value) { readTimeoutMillis = clamp(value, 1000, 30000); }

    public synchronized int getDeadbandSeconds() { return deadbandSeconds; }
    public synchronized void setDeadbandSeconds(int value) { deadbandSeconds = clamp(value, 0, 30); }

    public synchronized int getMinimumHardSyncSeconds() { return minimumHardSyncSeconds; }
    public synchronized void setMinimumHardSyncSeconds(int value) { minimumHardSyncSeconds = clamp(value, 10, 3600); }

    public synchronized int getStaleAfterSeconds() { return staleAfterSeconds; }
    public synchronized void setStaleAfterSeconds(int value) { staleAfterSeconds = clamp(value, 30, 86400); }

    public synchronized int getSyncLogIntervalSeconds() { return syncLogIntervalSeconds; }
    public synchronized void setSyncLogIntervalSeconds(int value) { syncLogIntervalSeconds = clamp(value, 0, 3600); }

    private static int clamp(int value, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
