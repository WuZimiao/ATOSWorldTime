package tw.toukou.atosworldtime.core;

import java.io.IOException;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.Test;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public final class ClockSourcesTest {
    @Test
    public void ntpTimestampsRoundTrip() {
        byte[] buffer = new byte[48];
        long millis = 1797000000123L; // 2026-12
        NtpClockSource.writeTimestamp(buffer, 40, millis);
        assertEquals(millis, NtpClockSource.readTimestamp(buffer, 40), 1L);
    }

    @Test
    public void ntpOffsetUsesBothTimestamps() throws IOException {
        byte[] request = new byte[48];
        request[0] = 0x23;
        long t1 = 1797000000000L;
        NtpClockSource.writeTimestamp(request, 40, t1);
        byte[] response = new byte[48];
        response[0] = 0x24; // version 4, mode 4
        response[1] = 2;
        System.arraycopy(request, 40, response, 24, 8);
        NtpClockSource.writeTimestamp(response, 32, t1 + 1050); // server is 1 s ahead, 100 ms each way
        NtpClockSource.writeTimestamp(response, 40, t1 + 1050);
        long offset = NtpClockSource.parseOffset(request, response, 48, t1, t1 + 100);
        assertEquals(1000L, offset, 1L);
    }

    @Test
    public void ntpRejectsKissOfDeathAndMismatches() {
        byte[] request = new byte[48];
        NtpClockSource.writeTimestamp(request, 40, 1797000000000L);
        byte[] response = new byte[48];
        response[0] = 0x24;
        response[1] = 0;
        response[12] = 'R'; response[13] = 'A'; response[14] = 'T'; response[15] = 'E';
        try {
            NtpClockSource.parseOffset(request, response, 48, 0L, 0L);
            fail();
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("RATE"));
        }
        response[1] = 2;
        try {
            NtpClockSource.parseOffset(request, response, 48, 0L, 0L);
            fail();
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("does not match"));
        }
    }

    @Test
    public void localSnapshotUsesZone() {
        long epoch = 1797000000000L; // 2026-12-12T14:40:00Z
        ClockSnapshot utc = ClockSource.Local.at(epoch, ZoneOffset.UTC, 0L, 0L, null);
        ClockSnapshot taipei = ClockSource.Local.at(epoch, ZoneId.of("Asia/Taipei"), 0L, 0L, null);
        assertEquals("14:40:00", utc.getTime24h());
        assertEquals("22:40:00", taipei.getTime24h());
        assertEquals(8 * 3600.0D, TimeMath.forwardClockDifference(taipei.getSecondsSinceMidnight(), utc.getSecondsSinceMidnight()), 0.001D);
    }

    @Test
    public void parsesZones() {
        assertEquals(ZoneId.of("Asia/Taipei"), Settings.parseZone("Asia/Taipei"));
        assertEquals(ZoneId.of("UTC+08:00").getRules().getOffset(java.time.Instant.EPOCH),
                Settings.parseZone("UTC+8").getRules().getOffset(java.time.Instant.EPOCH));
        assertEquals(ZoneId.systemDefault(), Settings.parseZone("default"));
        try {
            Settings.parseZone("Mars/Base");
            fail();
        } catch (IllegalArgumentException expected) {
            // ok
        }
    }

    @Test
    public void recognizesVanillaTimeChanges() {
        assertTrue(VanillaTimeCommand.changesTime(new String[] { "set", "day" }, false));
        assertTrue(VanillaTimeCommand.changesTime(new String[] { "set", "6000" }, false));
        assertTrue(VanillaTimeCommand.changesTime(new String[] { "add", "100" }, false));
        assertFalse(VanillaTimeCommand.changesTime(new String[] { "set", "noon" }, false));
        assertTrue(VanillaTimeCommand.changesTime(new String[] { "set", "noon" }, true));
        assertTrue(VanillaTimeCommand.changesTime(new String[] { "add", "1d" }, true));
        assertFalse(VanillaTimeCommand.changesTime(new String[] { "query", "daytime" }, true));
        assertArrayEquals(new String[] { "set", "day" }, VanillaTimeCommand.parseLine("time set day", true));
        assertArrayEquals(new String[] { "set", "1000" }, VanillaTimeCommand.parseLine("/minecraft:time set 1000", true));
        assertNull(VanillaTimeCommand.parseLine("time query daytime", true));
        assertNull(VanillaTimeCommand.parseLine("weather clear", true));
    }

    @Test
    public void httpClockKeepsCompatibility() throws IOException {
        String body = "{\"seconds_since_midnight\":3600,\"time_24h\":\"01:00:00\",\"service_date\":\"2026-12-15\","
                + "\"calendar_date\":\"2026-12-15\",\"database_time_zone\":\"Asia/Taipei\","
                + "\"system_time_offset_seconds\":1800,\"clock_version\":7}";
        ClockSnapshot snapshot = AtosClockSource.parse(body, 0L, 2000000000L);
        assertEquals(3601.0D, snapshot.getSecondsSinceMidnight(), 0.001D);
        assertEquals(7L, snapshot.getClockVersion());
        assertEquals(Integer.valueOf(1800), snapshot.getOffsetSeconds());
    }

    @Test
    public void minimalApiResponseOnlyNeedsSeconds() throws IOException {
        ClockSnapshot snapshot = AtosClockSource.parse("{\"seconds_since_midnight\":45296}", 0L, 0L);
        assertEquals(45296.0D, snapshot.getSecondsSinceMidnight(), 0.001D);
        assertEquals("12:34:56", snapshot.getTime24h());
        assertEquals(0L, snapshot.getClockVersion());
        assertNull(snapshot.getOffsetSeconds());
        try {
            AtosClockSource.parse("{\"time_24h\":\"12:00:00\"}", 0L, 0L);
            fail("seconds_since_midnight is required");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("seconds_since_midnight"));
        }
    }

    @Test
    public void legacyAtosSourceNameMapsToApi() {
        assertEquals(Settings.SOURCE_API, Settings.normalizeSource("atos"));
        assertEquals(Settings.SOURCE_API, Settings.normalizeSource("API"));
        assertNull(Settings.normalizeSource("gps"));
    }

    @Test
    public void apiUrlHasNoDefault() {
        Settings settings = new Settings();
        assertFalse(settings.hasHttpUrl());
        settings.setHttpUrl("ftp://example.com/clock");
        assertFalse(settings.hasHttpUrl());
        settings.setHttpUrl(" https://example.com/api/clock ");
        assertEquals("https://example.com/api/clock", settings.getHttpUrl());
        assertTrue(Settings.isValidHttpUrl("http://192.168.1.2:8080/clock"));
        assertFalse(Settings.isValidHttpUrl("https://"));
        assertFalse(Settings.isValidHttpUrl("example.com/clock"));
        try {
            new AtosClockSource("", 1000, 1000, "test").fetch();
            fail("an empty URL must be rejected");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("not set"));
        }
    }
}
