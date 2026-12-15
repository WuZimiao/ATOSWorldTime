package tw.toukou.atosworldtime.core;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * SNTP (RFC 4330) client. The server is queried only every {@code refreshSeconds};
 * between queries the measured offset is applied to the local clock, so public
 * NTP servers are not polled at the world-time sync interval.
 */
public final class NtpClockSource implements ClockSource {
    static final long NTP_TO_UNIX_SECONDS = 2208988800L;
    private static final long FAILURE_RETRY_NANOS = TimeUnit.SECONDS.toNanos(60);
    private static final long MAX_CACHED_OFFSET_AGE_NANOS = TimeUnit.HOURS.toNanos(24);

    private final String host;
    private final int port;
    private final int timeoutMillis;
    private final ZoneId zone;
    private final long refreshNanos;

    private boolean hasOffset;
    private long offsetMillis;
    private long lastQueryNano;
    private long lastRoundTripNanos;
    private long lastFailureNano;
    private String lastFailure;
    private String lastAddress;

    public NtpClockSource(String hostAndPort, int timeoutMillis, ZoneId zone, int refreshSeconds) {
        String text = hostAndPort.trim();
        int parsedPort = 123;
        int colon = text.lastIndexOf(':');
        if (colon > 0 && text.indexOf(':') == colon) {
            try {
                parsedPort = Integer.parseInt(text.substring(colon + 1));
                text = text.substring(0, colon);
            } catch (NumberFormatException ignored) {
                parsedPort = 123;
            }
        }
        this.host = text;
        this.port = parsedPort;
        this.timeoutMillis = timeoutMillis;
        this.zone = zone;
        this.refreshNanos = TimeUnit.SECONDS.toNanos(refreshSeconds);
    }

    @Override
    public String describe() {
        return "NTP " + host + (port == 123 ? "" : ":" + port);
    }

    @Override
    public synchronized ClockSnapshot fetch() throws IOException {
        long now = System.nanoTime();
        boolean due = !hasOffset || now - lastQueryNano >= refreshNanos;
        boolean mayRetry = lastFailureNano == 0L || now - lastFailureNano >= FAILURE_RETRY_NANOS;
        if (due && mayRetry) {
            try {
                Measurement measurement = query();
                offsetMillis = measurement.offsetMillis;
                lastRoundTripNanos = measurement.roundTripNanos;
                lastAddress = measurement.address;
                lastQueryNano = System.nanoTime();
                hasOffset = true;
                lastFailureNano = 0L;
                lastFailure = null;
            } catch (IOException exception) {
                lastFailureNano = System.nanoTime();
                lastFailure = exception.getMessage();
                if (!hasOffset || now - lastQueryNano > MAX_CACHED_OFFSET_AGE_NANOS) throw exception;
            }
        } else if (!hasOffset) {
            throw new IOException("waiting to retry NTP after failure: " + lastFailure);
        }
        long completed = System.nanoTime();
        long ageSeconds = TimeUnit.NANOSECONDS.toSeconds(completed - lastQueryNano);
        String detail = String.format(Locale.ROOT, "ntpOffset=%+.3fs, ntpQueried=%ds ago%s%s",
                offsetMillis / 1000.0D, ageSeconds,
                lastAddress == null ? "" : ", server=" + lastAddress,
                lastFailure == null ? "" : ", lastNtpError=" + lastFailure);
        return Local.at(System.currentTimeMillis() + offsetMillis, zone, completed, lastRoundTripNanos, detail);
    }

    private Measurement query() throws IOException {
        InetAddress address = InetAddress.getByName(host);
        DatagramSocket socket = new DatagramSocket();
        try {
            socket.setSoTimeout(timeoutMillis);
            byte[] request = new byte[48];
            request[0] = 0x23; // LI 0, version 4, mode 3 (client)
            long t1 = System.currentTimeMillis();
            writeTimestamp(request, 40, t1);
            long sentNano = System.nanoTime();
            socket.send(new DatagramPacket(request, request.length, address, port));

            byte[] response = new byte[512];
            DatagramPacket packet = new DatagramPacket(response, response.length);
            socket.receive(packet);
            long t4 = System.currentTimeMillis();
            long roundTrip = System.nanoTime() - sentNano;
            return new Measurement(parseOffset(request, response, packet.getLength(), t1, t4),
                    roundTrip, address.getHostAddress());
        } finally {
            socket.close();
        }
    }

    /** Validates a server reply and returns the clock offset in milliseconds. */
    static long parseOffset(byte[] request, byte[] response, int length, long t1, long t4) throws IOException {
        if (length < 48) throw new IOException("NTP reply too short");
        int leap = (response[0] >> 6) & 0x3;
        int mode = response[0] & 0x7;
        int stratum = response[1] & 0xff;
        if (mode != 4 && mode != 5) throw new IOException("NTP reply has mode " + mode);
        if (stratum == 0) {
            String code = new String(response, 12, 4, StandardCharsets.US_ASCII).trim();
            throw new IOException("NTP server refused (kiss code " + code + ")");
        }
        if (leap == 3 || stratum > 15) throw new IOException("NTP server is not synchronized");
        for (int index = 0; index < 8; index++) {
            if (response[24 + index] != request[40 + index]) throw new IOException("NTP reply does not match request");
        }
        long t2 = readTimestamp(response, 32);
        long t3 = readTimestamp(response, 40);
        if (t3 == 0L) throw new IOException("NTP reply has no transmit time");
        return ((t2 - t1) + (t3 - t4)) / 2L;
    }

    static void writeTimestamp(byte[] buffer, int offset, long epochMillis) {
        long seconds = epochMillis / 1000L + NTP_TO_UNIX_SECONDS;
        long fraction = (epochMillis % 1000L) * 0x100000000L / 1000L;
        for (int index = 0; index < 4; index++) {
            buffer[offset + index] = (byte) (seconds >>> (24 - 8 * index));
            buffer[offset + 4 + index] = (byte) (fraction >>> (24 - 8 * index));
        }
    }

    /** Reads an NTP timestamp as Unix milliseconds (era 1 after 2036 handled). */
    static long readTimestamp(byte[] buffer, int offset) {
        long seconds = 0L;
        long fraction = 0L;
        for (int index = 0; index < 4; index++) {
            seconds = (seconds << 8) | (buffer[offset + index] & 0xffL);
            fraction = (fraction << 8) | (buffer[offset + 4 + index] & 0xffL);
        }
        if (seconds == 0L && fraction == 0L) return 0L;
        if ((seconds & 0x80000000L) == 0L) seconds += 0x100000000L;
        return (seconds - NTP_TO_UNIX_SECONDS) * 1000L + fraction * 1000L / 0x100000000L;
    }

    private static final class Measurement {
        private final long offsetMillis;
        private final long roundTripNanos;
        private final String address;

        private Measurement(long offsetMillis, long roundTripNanos, String address) {
            this.offsetMillis = offsetMillis;
            this.roundTripNanos = roundTripNanos;
            this.address = address;
        }
    }
}
