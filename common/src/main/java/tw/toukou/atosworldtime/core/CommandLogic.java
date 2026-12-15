package tw.toukou.atosworldtime.core;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** {@code /followtheclock} (alias {@code /ftc}) subcommands, shared by every Minecraft version. */
public final class CommandLogic {
    public static final String NAME = "followtheclock";
    public static final String SHORT_NAME = "ftc";
    /** Pre-0.6 command names, still accepted so existing scripts keep working; not documented. */
    public static final List<String> LEGACY_NAMES = Collections.unmodifiableList(Arrays.asList("ATOSWorldTime", "atosworldtime"));
    public static final int PERMISSION_LEVEL = 2;
    public static final String USAGE = "/ftc <status | on | off | sync | source <ntp [server] | system | api [url]>"
            + " | timezone <zone|default> | interval <5..3600> | reload>";

    private static final List<String> SUBCOMMANDS = Arrays.asList(
            "status", "on", "off", "sync", "source", "timezone", "interval", "reload");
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

    /** Every name the command is registered under: the two documented ones first, then the legacy ones. */
    public static List<String> allNames() {
        List<String> names = new ArrayList<String>();
        names.add(NAME);
        names.add(SHORT_NAME);
        names.addAll(LEGACY_NAMES);
        return names;
    }

    public String execute(String[] arguments) {
        if (arguments.length == 0 || "status".equalsIgnoreCase(arguments[0])) return service.getStatus();
        String sub = arguments[0].toLowerCase(Locale.ROOT);
        if ("on".equals(sub) && arguments.length == 1) return service.enableFollowing();
        if ("off".equals(sub) && arguments.length == 1) return service.disableFollowing();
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
        if ("source".equals(sub) && (arguments.length == 2 || arguments.length == 3)) {
            String type = Settings.normalizeSource(arguments[1]);
            if (type == null) throw new UsageException("Source must be ntp, system or api.");
            String location = arguments.length == 3 ? arguments[2] : null;
            if (Settings.SOURCE_SYSTEM.equals(type) && location != null) {
                throw new UsageException("The system source takes no server or URL.");
            }
            String reply = service.setSource(type, location);
            if (reply == null) {
                throw new UsageException(Settings.SOURCE_NTP.equals(type)
                        ? "Invalid NTP server name: " + location
                        : "The API URL must start with http:// or https://.");
            }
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
        // Pre-0.6 forms, kept working but no longer documented or completed.
        if ("follow".equals(sub) && arguments.length == 2) return execute(new String[] {arguments[1]});
        if ("ntp".equals(sub) && arguments.length == 2) return execute(new String[] {"source", "ntp", arguments[1]});
        if ("api".equals(sub) && arguments.length == 2) return execute(new String[] {"source", "api", arguments[1]});
        throw new UsageException(USAGE);
    }

    public List<String> complete(String[] arguments) {
        if (arguments.length <= 1) return matching(arguments.length == 0 ? "" : arguments[0], SUBCOMMANDS);
        String sub = arguments[0].toLowerCase(Locale.ROOT);
        String last = arguments[arguments.length - 1];
        if ("source".equals(sub)) {
            if (arguments.length == 2) {
                return matching(last, Arrays.asList(Settings.SOURCE_NTP, Settings.SOURCE_SYSTEM, Settings.SOURCE_API));
            }
            if (arguments.length == 3) {
                String type = Settings.normalizeSource(arguments[1]);
                if (Settings.SOURCE_NTP.equals(type)) return matching(last, COMMON_NTP);
                if (Settings.SOURCE_API.equals(type)) return matching(last, Arrays.asList("https://"));
            }
            return Collections.emptyList();
        }
        if (arguments.length != 2) return Collections.emptyList();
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
