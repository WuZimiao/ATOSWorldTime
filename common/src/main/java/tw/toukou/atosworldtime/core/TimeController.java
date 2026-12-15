package tw.toukou.atosworldtime.core;

/** Keeps an internal world clock and decides how to steer it toward the source time. */
public final class TimeController {
    public enum SyncMode { INITIAL, DEADBAND, SMOOTH, HARD }

    public static final class SyncDecision {
        private final SyncMode mode;
        private final double errorSeconds;
        private final double rate;
        private final boolean preventedNegativeTime;

        private SyncDecision(SyncMode mode, double errorSeconds, double rate, boolean preventedNegativeTime) {
            this.mode = mode;
            this.errorSeconds = errorSeconds;
            this.rate = rate;
            this.preventedNegativeTime = preventedNegativeTime;
        }

        public SyncMode getMode() { return mode; }
        public double getErrorSeconds() { return errorSeconds; }
        public double getRate() { return rate; }
        public boolean hasPreventedNegativeTime() { return preventedNegativeTime; }
    }

    private boolean running;
    private boolean hasAnchor;
    private double absoluteWorldTicks;
    private double rate = 1.0D;
    private long lastUpdateNano;
    private long correctionEndsNano;
    private long lastAppliedWorldTime = Long.MIN_VALUE;
    private double lastErrorSeconds;
    private SyncMode lastMode;

    public void start(long currentWorldTime, long nowNano) {
        running = true;
        hasAnchor = false;
        absoluteWorldTicks = Math.max(0L, currentWorldTime);
        rate = 0.0D;
        lastUpdateNano = nowNano;
        correctionEndsNano = 0L;
        lastAppliedWorldTime = currentWorldTime;
        lastErrorSeconds = 0.0D;
        lastMode = null;
    }

    public void stop() {
        running = false;
        hasAnchor = false;
        rate = 1.0D;
        correctionEndsNano = 0L;
        lastAppliedWorldTime = Long.MIN_VALUE;
    }

    public boolean isRunning() { return running; }

    /**
     * Advances the internal clock and returns the world time to apply, or
     * {@code Long.MIN_VALUE} when the controller is stopped.
     */
    public long tick(long nowNano) {
        if (!running) return Long.MIN_VALUE;
        updateInternalTime(nowNano);
        long desired = Math.max(0L, (long) Math.floor(absoluteWorldTicks));
        lastAppliedWorldTime = desired;
        return desired;
    }

    public SyncDecision accept(ClockSnapshot snapshot, long nowNano, Settings settings) {
        updateInternalTime(nowNano);
        double queueSeconds = Math.max(0.0D, (nowNano - snapshot.getCompletedNanoTime()) / 1000000000.0D);
        double targetSeconds = TimeMath.normalizeSeconds(snapshot.getSecondsSinceMidnight() + queueSeconds);
        double currentSeconds = TimeMath.minecraftTimeToSeconds(absoluteWorldTicks);
        double errorSeconds = TimeMath.signedClockDifference(targetSeconds, currentSeconds);
        boolean preventedNegative = false;
        SyncMode mode;

        if (!hasAnchor) {
            double forwardSeconds = TimeMath.forwardClockDifference(targetSeconds, currentSeconds);
            preventedNegative = errorSeconds < 0.0D;
            absoluteWorldTicks += forwardSeconds * TimeMath.TICKS_PER_REAL_SECOND;
            preventedNegative |= ensureNonNegative();
            rate = 1.0D;
            correctionEndsNano = 0L;
            mode = SyncMode.INITIAL;
            hasAnchor = true;
        } else if (Math.abs(errorSeconds) < settings.getDeadbandSeconds()) {
            rate = 1.0D;
            correctionEndsNano = 0L;
            mode = SyncMode.DEADBAND;
        } else if (Math.abs(errorSeconds) <= settings.getHardSyncThresholdSeconds()) {
            int window = settings.getSmoothCorrectionWindowSeconds();
            rate = clamp(1.0D + errorSeconds / window, 0.0D, 2.0D);
            correctionEndsNano = nowNano + window * 1000000000L;
            mode = SyncMode.SMOOTH;
        } else {
            double forwardSeconds = TimeMath.forwardClockDifference(targetSeconds, currentSeconds);
            preventedNegative = errorSeconds < 0.0D;
            absoluteWorldTicks += forwardSeconds * TimeMath.TICKS_PER_REAL_SECOND;
            preventedNegative |= ensureNonNegative();
            rate = 1.0D;
            correctionEndsNano = 0L;
            mode = SyncMode.HARD;
        }

        lastErrorSeconds = errorSeconds;
        lastMode = mode;
        return new SyncDecision(mode, errorSeconds, rate, preventedNegative);
    }

    private void updateInternalTime(long nowNano) {
        long elapsedNanos = nowNano - lastUpdateNano;
        if (elapsedNanos > 0L) {
            double elapsedSeconds = Math.min(300.0D, elapsedNanos / 1000000000.0D);
            absoluteWorldTicks += elapsedSeconds * rate * TimeMath.TICKS_PER_REAL_SECOND;
        }
        lastUpdateNano = nowNano;
        if (correctionEndsNano > 0L && nowNano >= correctionEndsNano) {
            rate = 1.0D;
            correctionEndsNano = 0L;
        }
    }

    private boolean ensureNonNegative() {
        if (absoluteWorldTicks >= 0.0D) return false;
        double days = Math.ceil(-absoluteWorldTicks / TimeMath.TICKS_PER_DAY);
        absoluteWorldTicks += Math.max(1.0D, days) * TimeMath.TICKS_PER_DAY;
        return true;
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    public double getLastErrorSeconds() { return lastErrorSeconds; }
    public double getRate() { return rate; }
    public SyncMode getLastMode() { return lastMode; }
    public boolean hasAnchor() { return hasAnchor; }
    public long getLastAppliedWorldTime() { return lastAppliedWorldTime; }
}
