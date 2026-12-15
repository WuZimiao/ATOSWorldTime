package tw.toukou.atosworldtime.core;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.Charset;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.logging.log4j.Logger;

/**
 * A bounded, asynchronous diagnostic log that can never block the server tick
 * on disk I/O. Failures disable only this log and are reported to Forge once.
 */
public final class DedicatedLog {
    private static final Charset UTF8 = Charset.forName("UTF-8");
    private static final long MAX_BYTES = 5L * 1024L * 1024L;
    private static final int BACKUP_COUNT = 3;
    private static final int QUEUE_CAPACITY = 512;

    private final File logFile;
    private final Logger forgeLogger;
    private final ArrayBlockingQueue<Entry> queue = new ArrayBlockingQueue<Entry>(QUEUE_CAPACITY);
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicInteger dropped = new AtomicInteger(0);
    private Thread writerThread;

    public DedicatedLog(File logDirectory, Logger forgeLogger) {
        this.logFile = new File(logDirectory, "ATOSWorldTime.log");
        this.forgeLogger = forgeLogger;
    }

    public void start() {
        if (!running.compareAndSet(false, true)) return;
        writerThread = new Thread(new Runnable() {
            @Override
            public void run() {
                runWriter();
            }
        }, "ATOSWorldTime-Log");
        writerThread.setDaemon(true);
        writerThread.setPriority(Thread.MIN_PRIORITY);
        writerThread.start();
        info("Dedicated log started.");
    }

    public void info(String message) {
        offer("INFO", message);
    }

    public void warn(String message) {
        offer("WARN", message);
    }

    public void error(String message) {
        offer("ERROR", message);
    }

    public void stop() {
        if (!running.get()) return;
        info("Dedicated log stopping.");
        running.set(false);
        Thread thread = writerThread;
        if (thread != null) {
            try {
                thread.join(2000L);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
            if (thread.isAlive()) thread.interrupt();
        }
        writerThread = null;
    }

    private void offer(String level, String message) {
        if (!running.get() || message == null) return;
        if (!queue.offer(new Entry(System.currentTimeMillis(), level, sanitize(message)))) {
            dropped.incrementAndGet();
        }
    }

    private void runWriter() {
        Writer writer = null;
        try {
            writer = openWriter();
            SimpleDateFormat timestamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS XXX", Locale.ROOT);
            timestamp.setTimeZone(TimeZone.getDefault());
            while (running.get() || !queue.isEmpty()) {
                Entry entry = queue.poll(1L, TimeUnit.SECONDS);
                if (entry == null) continue;
                int droppedCount = dropped.getAndSet(0);
                if (droppedCount > 0) {
                    writeLine(writer, timestamp, new Entry(System.currentTimeMillis(), "WARN",
                            "Dropped " + droppedCount + " dedicated log entries because the queue was full."));
                }
                writeLine(writer, timestamp, entry);
                writer.flush();
                if (logFile.length() >= MAX_BYTES) {
                    writer.close();
                    writer = null;
                    rotate();
                    writer = openWriter();
                }
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (Exception exception) {
            forgeLogger.error("ATOSWorldTime dedicated log failed and has been disabled.", exception);
        } finally {
            running.set(false);
            if (writer != null) {
                try {
                    writer.flush();
                    writer.close();
                } catch (Exception ignored) {
                    // The Forge logger already receives the primary failure.
                }
            }
            queue.clear();
        }
    }

    private Writer openWriter() throws Exception {
        File directory = logFile.getParentFile();
        if (!directory.exists() && !directory.mkdirs() && !directory.isDirectory()) {
            throw new IllegalStateException("Could not create log directory: " + directory);
        }
        return new BufferedWriter(new OutputStreamWriter(new FileOutputStream(logFile, true), UTF8), 8192);
    }

    private void rotate() {
        for (int index = BACKUP_COUNT; index >= 1; index--) {
            File source = index == 1 ? logFile : new File(logFile.getPath() + "." + (index - 1));
            File destination = new File(logFile.getPath() + "." + index);
            if (!source.exists()) continue;
            if (destination.exists() && !destination.delete()) {
                forgeLogger.warn("Could not delete old ATOSWorldTime log backup: {}", destination);
                return;
            }
            if (!source.renameTo(destination)) {
                forgeLogger.warn("Could not rotate ATOSWorldTime log file {} to {}.", source, destination);
                return;
            }
        }
    }

    private static void writeLine(Writer writer, SimpleDateFormat timestamp, Entry entry) throws Exception {
        writer.write('[');
        writer.write(timestamp.format(new Date(entry.epochMillis)));
        writer.write("] [");
        writer.write(entry.level);
        writer.write("] ");
        writer.write(entry.message);
        writer.write(System.getProperty("line.separator"));
    }

    private static String sanitize(String message) {
        return message.replace('\r', ' ').replace('\n', ' ');
    }

    private static final class Entry {
        private final long epochMillis;
        private final String level;
        private final String message;

        private Entry(long epochMillis, String level, String message) {
            this.epochMillis = epochMillis;
            this.level = level;
            this.message = message;
        }
    }
}
