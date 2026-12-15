package tw.toukou.atosworldtime.config;

import java.io.File;
import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;
import tw.toukou.atosworldtime.core.Settings;

/** Reads and writes {@code config/atosworldtime.cfg} into the shared {@link Settings}. */
public final class ModConfig {
    private final File file;
    private final Settings settings;
    private Configuration configuration;
    private Property source;
    private Property ntpServer;
    private Property timeZone;
    private Property interval;
    private Property apiUrl;

    public ModConfig(File file, Settings settings) {
        this.file = file;
        this.settings = settings;
    }

    public synchronized void load() {
        configuration = new Configuration(file);
        configuration.load();
        ConfigCategory clock = configuration.getCategory("clock");
        boolean hadSource = clock.containsKey("source");
        boolean hadHttpUrl = clock.containsKey("apiUrl");
        // 0.3.x installs had only the HTTP clock; keep them on it until changed.
        String defaultSource = !hadSource && hadHttpUrl ? Settings.SOURCE_HTTP : Settings.DEFAULT_SOURCE;

        source = configuration.get("clock", "source", defaultSource,
                "Time source: ntp (an NTP server), system (this server's own clock) or atos (the ATOS clock API, needs apiUrl).\n"
                        + "In game: /ATOSWorldTime source <ntp|system|atos>");
        settings.setSource(source.getString());
        ntpServer = configuration.get("clock", "ntpServer", Settings.DEFAULT_NTP_SERVER,
                "NTP server used when source=ntp, e.g. time.apple.com, time.google.com, pool.ntp.org.\n"
                        + "In game: /ATOSWorldTime ntp <server>");
        settings.setNtpServer(ntpServer.getString());
        timeZone = configuration.get("clock", "timeZone", "",
                "Time zone of the world clock, e.g. Asia/Taipei, Asia/Tokyo, UTC+8. Empty = this server's zone.\n"
                        + "In game: /ATOSWorldTime timezone <zone|default>");
        settings.setTimeZone(timeZone.getString());
        apiUrl = configuration.get("clock", "apiUrl", "",
                "ATOS clock API URL used when source=atos. No default; ask the ATOS operator.\n"
                        + "In game: /ATOSWorldTime api <url>");
        settings.setHttpUrl(apiUrl.getString());

        interval = configuration.get("clock", "syncIntervalSeconds", 30,
                "Seconds between clock checks. In game: /ATOSWorldTime interval <seconds>",
                Settings.MIN_INTERVAL_SECONDS, Settings.MAX_INTERVAL_SECONDS);
        settings.setIntervalSeconds(interval.getInt(30));
        settings.setNtpRefreshSeconds(configuration.getInt("ntpRefreshSeconds", "clock", 900, 64, 86400,
                "Seconds between NTP queries. Between queries the measured offset is applied to the server clock."));
        settings.setDeadbandSeconds(configuration.getInt("deadbandSeconds", "clock", 4, 0, 30,
                "Errors below this value are absorbed without a visible correction."));
        settings.setMinimumHardSyncSeconds(configuration.getInt("minimumHardSyncSeconds", "clock", 60, 10, 3600,
                "Minimum error that causes an immediate hard sync."));
        settings.setConnectTimeoutMillis(configuration.getInt("connectTimeoutMillis", "network", 5000, 1000, 30000,
                "Connection timeout."));
        settings.setReadTimeoutMillis(configuration.getInt("readTimeoutMillis", "network", 5000, 1000, 30000,
                "Response timeout (also the NTP reply timeout)."));
        settings.setStaleAfterSeconds(configuration.getInt("staleAfterSeconds", "network", 300, 30, 86400,
                "Status becomes stale after this many seconds without a successful reading."));
        settings.setSyncLogIntervalSeconds(configuration.getInt("syncSummaryIntervalSeconds", "logging", 300, 0, 3600,
                "Seconds between normal sync summaries in the log. 0 disables them; important events are still logged."));
        if (configuration.hasChanged()) configuration.save();
    }

    public synchronized void save() {
        source.set(settings.getSource());
        ntpServer.set(settings.getNtpServer());
        timeZone.set(settings.getTimeZone());
        interval.set(settings.getIntervalSeconds());
        apiUrl.set(settings.getHttpUrl());
        configuration.save();
    }
}
