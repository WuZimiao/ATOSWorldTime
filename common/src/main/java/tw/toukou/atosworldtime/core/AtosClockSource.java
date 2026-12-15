package tw.toukou.atosworldtime.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Clock API (source = api): an HTTP JSON clock in the ATOS clock API format whose URL the server owner sets (apiUrl).
 * There is no built-in URL.
 */
public final class AtosClockSource implements ClockSource {
    private static final int MAX_RESPONSE_CHARS = 65536;
    private final String url;
    private final int connectTimeoutMillis;
    private final int readTimeoutMillis;
    private final String userAgent;

    public AtosClockSource(String url, int connectTimeoutMillis, int readTimeoutMillis, String userAgent) {
        this.url = url;
        this.connectTimeoutMillis = connectTimeoutMillis;
        this.readTimeoutMillis = readTimeoutMillis;
        this.userAgent = userAgent;
    }

    @Override
    public String describe() {
        return "clock API";
    }

    @Override
    public ClockSnapshot fetch() throws IOException {
        if (url == null || url.isEmpty()) {
            throw new IOException("API URL is not set; use /ftc source api <url> or apiUrl in the config");
        }
        long started = System.nanoTime();
        HttpURLConnection connection = null;
        InputStream stream = null;
        try {
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(connectTimeoutMillis);
            connection.setReadTimeout(readTimeoutMillis);
            connection.setUseCaches(false);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Cache-Control", "no-cache");
            connection.setRequestProperty("User-Agent", userAgent);

            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw new IOException("clock API returned HTTP " + responseCode);
            }
            stream = connection.getInputStream();
            String body = readLimited(stream);
            long completed = System.nanoTime();
            return parse(body, completed, completed - started);
        } finally {
            if (stream != null) {
                try { stream.close(); } catch (IOException ignored) { }
            }
            if (connection != null) connection.disconnect();
        }
    }

    static ClockSnapshot parse(String body, long completed, long roundTrip) throws IOException {
        try {
            JsonElement root = new JsonParser().parse(body);
            if (!root.isJsonObject()) throw new IOException("clock response is not a JSON object");
            JsonObject object = root.getAsJsonObject();
            int seconds = requiredInt(object, "seconds_since_midnight");
            if (seconds < 0 || seconds >= 86400) throw new IOException("seconds_since_midnight is outside 0..86399");
            Integer offset = null;
            if (object.has("system_time_offset_seconds")) {
                int value = requiredInt(object, "system_time_offset_seconds");
                if (value < -86400 || value > 86400) throw new IOException("system_time_offset_seconds is invalid");
                offset = Integer.valueOf(value);
            }
            long version = 0L;
            if (object.has("clock_version")) {
                version = requiredLong(object, "clock_version");
                if (version < 0) throw new IOException("clock_version must not be negative");
            }
            String time24h = object.has("time_24h") ? requiredString(object, "time_24h") : Texts.clock(seconds);
            long rtt = Math.max(0L, roundTrip);
            double atCompletion = seconds + rtt / 2000000000.0D;
            return new ClockSnapshot(atCompletion, time24h, completed, rtt, version, offset, null);
        } catch (IOException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new IOException("Invalid clock JSON: " + exception.getMessage(), exception);
        }
    }

    private static String readLimited(InputStream stream) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
        StringBuilder result = new StringBuilder();
        char[] buffer = new char[2048];
        int read;
        while ((read = reader.read(buffer)) >= 0) {
            if (result.length() + read > MAX_RESPONSE_CHARS) throw new IOException("clock response exceeds 64 KiB");
            result.append(buffer, 0, read);
        }
        return result.toString();
    }

    private static int requiredInt(JsonObject object, String name) throws IOException {
        JsonElement value = object.get(name);
        if (value == null || !value.isJsonPrimitive()) throw new IOException("Missing field: " + name);
        return value.getAsInt();
    }

    private static long requiredLong(JsonObject object, String name) throws IOException {
        JsonElement value = object.get(name);
        if (value == null || !value.isJsonPrimitive()) throw new IOException("Missing field: " + name);
        return value.getAsLong();
    }

    private static String requiredString(JsonObject object, String name) throws IOException {
        JsonElement value = object.get(name);
        if (value == null || !value.isJsonPrimitive()) throw new IOException("Missing field: " + name);
        String text = value.getAsString();
        if (text == null || text.length() == 0 || text.length() > 64) throw new IOException("Invalid field: " + name);
        return text;
    }
}
