package tw.toukou.atosworldtime.core;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Locale;

/** A time-of-day source. {@link #fetch()} runs on the background network thread. */
public interface ClockSource {
    ClockSnapshot fetch() throws IOException;

    /** Short label for status and logs, e.g. {@code NTP time.apple.com}. */
    String describe();

    final class Local {
        private Local() { }

        /** Builds a snapshot for an absolute instant shown in the given zone. */
        public static ClockSnapshot at(long epochMillis, ZoneId zone, long completedNano, long roundTripNanos, String detail) {
            LocalTime time = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalTime();
            double seconds = time.toNanoOfDay() / 1000000000.0D;
            String text = String.format(Locale.ROOT, "%02d:%02d:%02d", time.getHour(), time.getMinute(), time.getSecond());
            return new ClockSnapshot(seconds, text, completedNano, roundTripNanos, 0L, null, detail);
        }
    }
}
