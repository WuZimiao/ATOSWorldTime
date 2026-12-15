package tw.toukou.atosworldtime.core;

import java.util.Locale;

/** Recognizes vanilla {@code /time set ...} and {@code /time add ...} commands. */
public final class VanillaTimeCommand {
    private VanillaTimeCommand() { }

    /** Arguments after {@code time}. {@code modern} allows the 1.13+ names and units. */
    public static boolean changesTime(String[] arguments, boolean modern) {
        if (arguments == null || arguments.length != 2) return false;
        String action = arguments[0].toLowerCase(Locale.ROOT);
        String value = arguments[1].toLowerCase(Locale.ROOT);
        if ("set".equals(action)) {
            if ("day".equals(value) || "night".equals(value)) return true;
            if (modern && ("noon".equals(value) || "midnight".equals(value))) return true;
            return isAmount(value, modern);
        }
        return "add".equals(action) && isAmount(value, modern);
    }

    /** Splits a full command line such as {@code /time set day}; returns null unless it is a time change. */
    public static String[] parseLine(String commandLine, boolean modern) {
        if (commandLine == null) return null;
        String text = commandLine.trim();
        if (text.startsWith("/")) text = text.substring(1);
        String[] parts = text.split("\\s+");
        if (parts.length != 3) return null;
        String name = parts[0].toLowerCase(Locale.ROOT);
        if (!"time".equals(name) && !"minecraft:time".equals(name)) return null;
        String[] arguments = new String[] { parts[1], parts[2] };
        return changesTime(arguments, modern) ? arguments : null;
    }

    private static boolean isAmount(String value, boolean modern) {
        if (modern) return value.matches("\\d+(\\.\\d+)?[dst]?");
        return value.matches("\\d+");
    }
}
