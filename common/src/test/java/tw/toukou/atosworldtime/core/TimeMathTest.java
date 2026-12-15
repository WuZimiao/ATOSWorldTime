package tw.toukou.atosworldtime.core;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public final class TimeMathTest {
    @Test
    public void mapsCivilHoursToMinecraftTicks() {
        assertEquals(18000, TimeMath.secondsToMinecraftTick(0));
        assertEquals(0, TimeMath.secondsToMinecraftTick(6 * 3600));
        assertEquals(6000, TimeMath.secondsToMinecraftTick(12 * 3600));
        assertEquals(12000, TimeMath.secondsToMinecraftTick(18 * 3600));
    }

    @Test
    public void convertsMinecraftTicksBackToCivilTime() {
        assertEquals(0.0D, TimeMath.minecraftTimeToSeconds(18000), 0.0001D);
        assertEquals(21600.0D, TimeMath.minecraftTimeToSeconds(24000), 0.0001D);
        assertEquals(43200.0D, TimeMath.minecraftTimeToSeconds(30000), 0.0001D);
    }

    @Test
    public void choosesShortestDifferenceAcrossMidnight() {
        assertEquals(20.0D, TimeMath.signedClockDifference(10, 86390), 0.0001D);
        assertEquals(-20.0D, TimeMath.signedClockDifference(86390, 10), 0.0001D);
    }

    @Test
    public void convertsBackwardCorrectionToNextDayForwardCorrection() {
        assertEquals(22 * 3600.0D, TimeMath.forwardClockDifference(10 * 3600, 12 * 3600), 0.0001D);
        assertEquals(2 * 3600.0D, TimeMath.forwardClockDifference(12 * 3600, 10 * 3600), 0.0001D);
        assertEquals(0.0D, TimeMath.forwardClockDifference(10 * 3600, 10 * 3600), 0.0001D);
    }

    @Test
    public void normalizesNegativeSeconds() {
        assertEquals(84600.0D, TimeMath.normalizeSeconds(-1800), 0.0001D);
    }
}
