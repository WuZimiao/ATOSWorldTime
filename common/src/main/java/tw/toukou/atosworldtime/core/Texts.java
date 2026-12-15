package tw.toukou.atosworldtime.core;

import java.util.Locale;

final class Texts {
    private Texts() { }

    static String safeError(Throwable throwable) {
        String name = throwable.getClass().getSimpleName();
        String message = throwable.getMessage();
        if (message == null || message.length() == 0) return name;
        String result = name + ": " + message.replace('\n', ' ').replace('\r', ' ');
        return result.length() > 240 ? result.substring(0, 240) : result;
    }

    static String signedHours(int seconds) {
        String sign = seconds < 0 ? "-" : "+";
        int absolute = Math.abs(seconds);
        return String.format(Locale.ROOT, "%s%02d:%02d", sign, absolute / 3600, (absolute % 3600) / 60);
    }

    static String clock(int seconds) {
        return String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, (seconds % 3600) / 60, seconds % 60);
    }

    static String minecraftClock(long worldTime) {
        int seconds = (int) Math.floor(TimeMath.minecraftTimeToSeconds(worldTime));
        return String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, (seconds % 3600) / 60, seconds % 60);
    }
}
