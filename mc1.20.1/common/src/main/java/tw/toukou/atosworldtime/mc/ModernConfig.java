package tw.toukou.atosworldtime.mc;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.apache.logging.log4j.Logger;
import tw.toukou.atosworldtime.core.Settings;

/** {@code config/atosworldtime.properties}: read at startup and by {@code /ATOSWorldTime reload}, written by commands. */
public final class ModernConfig {
    private final Path file;
    private final Settings settings;
    private final Logger logger;

    public ModernConfig(Path file, Settings settings, Logger logger) {
        this.file = file;
        this.settings = settings;
        this.logger = logger;
    }

    public synchronized void load() {
        Properties values = new Properties();
        if (Files.isRegularFile(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                values.load(reader);
            } catch (IOException | IllegalArgumentException exception) {
                logger.error("Could not read {}; using defaults.", file, exception);
            }
        }
        settings.setSource(values.getProperty("source", Settings.DEFAULT_SOURCE));
        settings.setNtpServer(values.getProperty("ntpServer", Settings.DEFAULT_NTP_SERVER));
        settings.setTimeZone(values.getProperty("timeZone", ""));
        settings.setHttpUrl(values.getProperty("apiUrl", ""));
        settings.setIntervalSeconds(integer(values, "syncIntervalSeconds", 30));
        settings.setNtpRefreshSeconds(integer(values, "ntpRefreshSeconds", 900));
        settings.setDeadbandSeconds(integer(values, "deadbandSeconds", 4));
        settings.setMinimumHardSyncSeconds(integer(values, "minimumHardSyncSeconds", 60));
        settings.setConnectTimeoutMillis(integer(values, "connectTimeoutMillis", 5000));
        settings.setReadTimeoutMillis(integer(values, "readTimeoutMillis", 5000));
        settings.setStaleAfterSeconds(integer(values, "staleAfterSeconds", 300));
        settings.setSyncLogIntervalSeconds(integer(values, "syncSummaryIntervalSeconds", 300));
        save();
    }

    public synchronized void save() {
        StringBuilder text = new StringBuilder();
        text.append("# ATOSWorldTime settings. Edit this file and run /ATOSWorldTime reload, or restart the server.\n\n");
        text.append("# Time source: ntp (an NTP server), system (this server's own clock) or atos (the ATOS clock API, needs apiUrl).\n");
        text.append("# In game: /ATOSWorldTime source <ntp|system|atos>\n");
        line(text, "source", settings.getSource());
        text.append("\n# NTP server used when source=ntp, e.g. time.apple.com, time.google.com, pool.ntp.org.\n");
        text.append("# In game: /ATOSWorldTime ntp <server>\n");
        line(text, "ntpServer", settings.getNtpServer());
        text.append("\n# Time zone of the world clock, e.g. Asia/Taipei, Asia/Tokyo, UTC+8. Empty = this server's zone.\n");
        text.append("# In game: /ATOSWorldTime timezone <zone|default>\n");
        line(text, "timeZone", settings.getTimeZone());
        text.append("\n# ATOS clock API URL used when source=atos (no default; ask the ATOS operator). In game: /ATOSWorldTime api <url>\n");
        line(text, "apiUrl", settings.getHttpUrl());
        text.append("\n# Seconds between clock checks (5..3600). In game: /ATOSWorldTime interval <seconds>\n");
        line(text, "syncIntervalSeconds", settings.getIntervalSeconds());
        text.append("\n# Seconds between NTP queries (64..86400). Between queries the measured offset is applied to the server clock.\n");
        line(text, "ntpRefreshSeconds", settings.getNtpRefreshSeconds());
        text.append("\n# Errors below this many seconds are absorbed without a visible correction (0..30).\n");
        line(text, "deadbandSeconds", settings.getDeadbandSeconds());
        text.append("\n# Minimum error in seconds that causes an immediate hard sync (10..3600).\n");
        line(text, "minimumHardSyncSeconds", settings.getMinimumHardSyncSeconds());
        text.append("\n# Network timeouts in milliseconds (1000..30000). readTimeoutMillis is also the NTP reply timeout.\n");
        line(text, "connectTimeoutMillis", settings.getConnectTimeoutMillis());
        line(text, "readTimeoutMillis", settings.getReadTimeoutMillis());
        text.append("\n# Status shows STALE after this many seconds without a successful reading (30..86400).\n");
        line(text, "staleAfterSeconds", settings.getStaleAfterSeconds());
        text.append("\n# Seconds between normal sync summaries in the log (0 disables; 0..3600).\n");
        line(text, "syncSummaryIntervalSeconds", settings.getSyncLogIntervalSeconds());
        try {
            Files.createDirectories(file.getParent());
            Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
            try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                writer.write(text.toString());
            }
            Files.move(temporary, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            logger.error("Could not write {}.", file, exception);
        }
    }

    private static void line(StringBuilder text, String key, Object value) {
        String escaped = String.valueOf(value).replace("\\", "\\\\");
        text.append(key).append('=').append(escaped).append('\n');
    }

    private static int integer(Properties values, String key, int fallback) {
        String text = values.getProperty(key);
        if (text == null) return fallback;
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }
}
