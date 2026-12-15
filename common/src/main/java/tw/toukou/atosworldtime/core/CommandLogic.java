package tw.toukou.atosworldtime.core;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** {@code /ATOSWorldTime} subcommands, shared by every Minecraft version. */
public final class CommandLogic {
    public static final String NAME = "ATOSWorldTime";
    public static final String ALIAS = "atosworldtime";
    public static final int PERMISSION_LEVEL = 2;
    public static final String USAGE = "/ATOSWorldTime <status | follow on|off | sync | interval <5..3600>"
            + " | source <ntp|system|atos> | ntp <server> | timezone <zone|default> | api <url> | reload>";

    private static final List<String> SUBCOMMANDS = Arrays.asList(
            "status", "follow", "sync", "interval", "source", "ntp", "timezone", "api", "reload");
    private static final List<String> COMMON_ZONES = Arrays.asList(
            "default", "Asia/Taipei", "Asia/Tokyo", "Asia/Shanghai", "Asia/Hong_Kong", "UTC");
    private static final List<String> COMMON_NTP = Arrays.asList(
            "time.apple.com", "time.google.com", "time.cloudflare.com", "pool.ntp.org", "time.stdtime.gov.tw");

    public static final class UsageException extends RuntimeException {
        public UsageException(String message) {
            super(message);
        }
    }

    private final WorldTimeService service;

    public CommandLogic(WorldTimeService service) {
        this.service = service;
    }

    public String execute(String[] arguments) {
        if (arguments.length == 0 || "status".equalsIgnoreCase(arguments[0])) return service.getStatus();
        String sub = arguments[0].toLowerCase(Locale.ROOT);
        if ("follow".equals(sub) && arguments.length == 2) {
            if ("on".equalsIgnoreCase(arguments[1])) return service.enableFollowing();
            if ("off".equalsIgnoreCase(arguments[1])) return service.disableFollowing();
        }
        if ("sync".equals(sub) && arguments.length == 1) return service.forceSync();
        if ("reload".equals(sub) && arguments.length == 1) return service.reload();
        if ("interval".equals(sub) && arguments.length == 2) {
            int seconds;
            try {
                seconds = Integer.parseInt(arguments[1]);
            } catch (NumberFormatException exception) {
                throw new UsageException("Interval must be a number of seconds (5..3600).");
            }
            if (seconds < Settings.MIN_INTERVAL_SECONDS || seconds > Settings.MAX_INTERVAL_SECONDS) {
                throw new UsageException("Interval must be 5..3600 seconds.");
            }
            return service.setIntervalSeconds(seconds);
        }
        if ("source".equals(sub) && arguments.length == 2) {
            String reply = service.setSource(arguments[1]);
            if (reply == null) throw new UsageException("Source must be ntp, system or atos.");
            return reply;
        }
        if ("ntp".equals(sub) && arguments.length == 2) {
            String reply = service.setNtpServer(arguments[1]);
            if (reply == null) throw new UsageException("Invalid NTP server name: " + arguments[1]);
            return reply;
        }
        if ("timezone".equals(sub) && arguments.length == 2) {
            String reply = service.setTimeZone(arguments[1]);
            if (reply == null) {
                throw new UsageException("Unknown time zone: " + arguments[1]
                        + ". Use a name like Asia/Taipei, an offset like UTC+8, or default.");
            }
            return reply;
        }
        if ("api".equals(sub) && arguments.length == 2) {
            String reply = service.setApiUrl(arguments[1]);
            if (reply == null) throw new UsageException("The ATOS API URL must start with http:// or https://.");
            return reply;
        }
        throw new UsageException(USAGE);
    }

    public List<String> complete(String[] arguments) {
        if (arguments.length <= 1) return matching(arguments.length == 0 ? "" : arguments[0], SUBCOMMANDS);
        if (arguments.length != 2) return Collections.emptyList();
        String sub = arguments[0].toLowerCase(Locale.ROOT);
        String last = arguments[1];
        if ("follow".equals(sub)) return matching(last, Arrays.asList("on", "off"));
        if ("source".equals(sub)) {
            return matching(last, Arrays.asList(Settings.SOURCE_NTP, Settings.SOURCE_SYSTEM, Settings.SOURCE_HTTP));
        }
        if ("api".equals(sub)) return matching(last, Arrays.asList("https://"));
        if ("ntp".equals(sub)) return matching(last, COMMON_NTP);
        if ("interval".equals(sub)) return matching(last, Arrays.asList("30", "60", "300"));
        if ("timezone".equals(sub)) {
            if (last.isEmpty()) return COMMON_ZONES;
            List<String> zones = new ArrayList<String>(COMMON_ZONES);
            List<String> all = new ArrayList<String>(ZoneId.getAvailableZoneIds());
            Collections.sort(all);
            zones.addAll(all);
            List<String> result = matching(last, zones);
            return result.size() > 60 ? result.subList(0, 60) : result;
        }
        return Collections.emptyList();
    }

    private static List<String> matching(String prefix, List<String> options) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<String>();
        for (String option : options) {
            if (option.toLowerCase(Locale.ROOT).startsWith(lower) && !result.contains(option)) result.add(option);
        }
        return result;
    }
}
