package tw.toukou.atosworldtime.core;

import java.time.ZoneId;

/** Uses the server computer's own clock. */
public final class SystemClockSource implements ClockSource {
    private final ZoneId zone;

    public SystemClockSource(ZoneId zone) {
        this.zone = zone;
    }

    @Override
    public ClockSnapshot fetch() {
        return Local.at(System.currentTimeMillis(), zone, System.nanoTime(), 0L, null);
    }

    @Override
    public String describe() {
        return "system clock";
    }
}
