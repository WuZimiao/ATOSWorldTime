package tw.toukou.atosworldtime.core;

/**
 * One reading of a clock source. {@link #getSecondsSinceMidnight()} is the local
 * time of day at {@link #getCompletedNanoTime()}, already corrected for transport delay.
 */
public final class ClockSnapshot {
    private final double secondsSinceMidnight;
    private final String time24h;
    private final long completedNanoTime;
    private final long roundTripNanos;
    private final long clockVersion;
    private final Integer offsetSeconds;
    private final String detail;

    public ClockSnapshot(double secondsSinceMidnight, String time24h, long completedNanoTime,
                         long roundTripNanos, long clockVersion, Integer offsetSeconds, String detail) {
        this.secondsSinceMidnight = TimeMath.normalizeSeconds(secondsSinceMidnight);
        this.time24h = time24h;
        this.completedNanoTime = completedNanoTime;
        this.roundTripNanos = roundTripNanos;
        this.clockVersion = clockVersion;
        this.offsetSeconds = offsetSeconds;
        this.detail = detail;
    }

    public double getSecondsSinceMidnight() { return secondsSinceMidnight; }
    public String getTime24h() { return time24h; }
    public long getCompletedNanoTime() { return completedNanoTime; }
    public long getRoundTripNanos() { return roundTripNanos; }
    /** Version of the remote clock schedule; 0 when the source has none. */
    public long getClockVersion() { return clockVersion; }
    /** Offset the remote clock applies to real time; null when the source has none. */
    public Integer getOffsetSeconds() { return offsetSeconds; }
    /** Extra text for status output; may be null. */
    public String getDetail() { return detail; }
}
