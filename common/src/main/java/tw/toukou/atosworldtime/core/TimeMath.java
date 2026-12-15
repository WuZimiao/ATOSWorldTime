package tw.toukou.atosworldtime.core;

public final class TimeMath {
    public static final double SECONDS_PER_DAY = 86400.0D;
    public static final double TICKS_PER_DAY = 24000.0D;
    public static final double TICKS_PER_REAL_SECOND = TICKS_PER_DAY / SECONDS_PER_DAY;

    private TimeMath() { }

    public static int secondsToMinecraftTick(double secondsSinceMidnight) {
        double normalized = normalizeSeconds(secondsSinceMidnight - 21600.0D);
        return (int) Math.floor(normalized * TICKS_PER_DAY / SECONDS_PER_DAY);
    }

    public static double minecraftTimeToSeconds(double absoluteWorldTicks) {
        double tickOfDay = positiveModulo(absoluteWorldTicks, TICKS_PER_DAY);
        return normalizeSeconds(tickOfDay * SECONDS_PER_DAY / TICKS_PER_DAY + 21600.0D);
    }

    public static double signedClockDifference(double targetSeconds, double currentSeconds) {
        double difference = normalizeSeconds(targetSeconds) - normalizeSeconds(currentSeconds);
        if (difference >= SECONDS_PER_DAY / 2.0D) difference -= SECONDS_PER_DAY;
        if (difference < -SECONDS_PER_DAY / 2.0D) difference += SECONDS_PER_DAY;
        return difference;
    }

    public static double forwardClockDifference(double targetSeconds, double currentSeconds) {
        double difference = normalizeSeconds(targetSeconds) - normalizeSeconds(currentSeconds);
        return difference < 0.0D ? difference + SECONDS_PER_DAY : difference;
    }

    public static double normalizeSeconds(double value) {
        return positiveModulo(value, SECONDS_PER_DAY);
    }

    private static double positiveModulo(double value, double modulus) {
        double result = value % modulus;
        return result < 0.0D ? result + modulus : result;
    }
}
