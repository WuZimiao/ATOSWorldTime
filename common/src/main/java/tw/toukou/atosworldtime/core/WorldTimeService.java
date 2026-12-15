package tw.toukou.atosworldtime.core;

import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.logging.log4j.Logger;
import tw.toukou.atosworldtime.core.TimeController.SyncDecision;
import tw.toukou.atosworldtime.core.TimeController.SyncMode;

/** Loader-independent server logic: polling, steering world time, follow state and commands. */
public final class WorldTimeService {
    private static final long ERROR_LOG_INTERVAL_NANOS = TimeUnit.MINUTES.toNanos(5);
    private static final long HARD_NOTICE_INTERVAL_NANOS = TimeUnit.MINUTES.toNanos(5);
    private static final long EXTERNAL_TIME_LOG_INTERVAL_NANOS = TimeUnit.MINUTES.toNanos(1);
    private static final long DYNMAP_RETRY_INTERVAL_NANOS = TimeUnit.SECONDS.toNanos(1);
    private static final int DYNMAP_MAX_READY_ATTEMPTS = 15;

    private final Settings settings;
    private final Logger logger;
    private final DedicatedLog dedicatedLog;
    private final DynmapControl dynmap;
    private final String modVersion;
    private final String userAgent;
    private final TimeController controller = new TimeController();
    private final AtomicReference<CompletedRequest> completedRequest = new AtomicReference<CompletedRequest>();
    private final AtomicBoolean requestInFlight = new AtomicBoolean(false);
    private final AtomicLong generation = new AtomicLong(0L);

    private Platform platform;
    private volatile ClockSource source;
    private ExecutorService networkExecutor;
    private long nextPollNano;
    private long lastSuccessNano;
    private long lastErrorLogNano;
    private long lastHardNoticeNano;
    private long lastSyncSummaryNano;
    private long lastExternalTimeLogNano;
    private int suppressedExternalTimeChanges;
    private ClockSnapshot lastSnapshot;
    private String lastError;
    private boolean dynmapPausePending;
    private long nextDynmapRetryNano;
    private int dynmapReadyAttempts;

    public WorldTimeService(Settings settings, Logger logger, DedicatedLog dedicatedLog,
                            String modVersion, String minecraftVersion, String dynmapModId) {
        this.settings = settings;
        this.logger = logger;
        this.dedicatedLog = dedicatedLog;
        this.modVersion = modVersion;
        this.userAgent = "ATOSWorldTime/" + modVersion + " Minecraft/" + minecraftVersion;
        this.dynmap = new DynmapControl(logger, dedicatedLog, dynmapModId);
    }

    public Settings getSettings() { return settings; }

    // ---------------------------------------------------------------- lifecycle

    public synchronized void onServerStarting() {
        dedicatedLog.start();
        source = buildSource();
        dedicatedLog.info("Server starting; version=" + modVersion + ", interval=" + settings.getIntervalSeconds()
                + "s, source=" + source.describe() + ", zone=" + settings.zoneLabel());
        networkExecutor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "ATOSWorldTime-Net");
            thread.setDaemon(true);
            thread.setPriority(Thread.MIN_PRIORITY);
            return thread;
        });
    }

    public synchronized void onServerStarted(Platform startedPlatform) {
        platform = startedPlatform;
        FollowState state = platform.state();
        if (state.isFollowEnabled()) {
            if (!state.isOriginalDaylightCycleCaptured()) {
                logger.error("Saved follow state has no original doDaylightCycle value. Following was disabled without changing the gamerule.");
                dedicatedLog.error("Saved follow state had no original doDaylightCycle value; following was disabled.");
                state.disableFollowing(false);
                platform.persistState();
                return;
            }
            activateController();
            pauseDynmapOrScheduleRetry();
            logger.info("Time following resumed after server startup.");
            dedicatedLog.info("Following resumed after server startup; doDaylightCycle=false.");
        } else {
            dedicatedLog.info("Server started; following=" + (state.isPausedByTimeCommand() ? "PAUSED" : "OFF")
                    + ", doDaylightCycle=" + platform.getDaylightCycle() + ".");
        }
    }

    public synchronized void onServerStopping() {
        generation.incrementAndGet();
        completedRequest.set(null);
        controller.stop();
        dynmapPausePending = false;
        if (platform != null) {
            FollowState state = platform.state();
            if (state.isFollowEnabled() && state.isOriginalDaylightCycleCaptured()) {
                platform.setDaylightCycle(state.isOriginalDaylightCycle());
                logger.info("Restored doDaylightCycle={} for clean server shutdown.", state.isOriginalDaylightCycle());
                dedicatedLog.info("Clean shutdown restored doDaylightCycle=" + state.isOriginalDaylightCycle() + ".");
            }
        }
        if (networkExecutor != null) {
            networkExecutor.shutdownNow();
            networkExecutor = null;
        }
        requestInFlight.set(false);
        platform = null;
        dedicatedLog.stop();
    }

    /** Call at the end of every server tick. */
    public synchronized void onServerTick() {
        if (!isReady() || !platform.state().isFollowEnabled()) return;
        long now = System.nanoTime();
        retryDynmapPauseIfNeeded(now);
        processCompletedRequest(now);
        detectExternalTimeChange(now);
        long desired = controller.tick(now);
        if (desired != Long.MIN_VALUE && platform.getWorldTime() != desired) platform.setWorldTime(desired);
        if (now >= nextPollNano) submitPoll(now);
    }

    /**
     * Call before a vanilla {@code /time set|add} runs, with the arguments after {@code time}.
     * Pauses following so the command's time stays. Returns a message for the sender, or null.
     */
    public synchronized String onVanillaTimeCommand(String[] arguments) {
        if (!isReady() || !platform.state().isFollowEnabled()) return null;
        stopFollowing(true);
        String message = "ATOSWorldTime: following paused by /time " + arguments[0] + " " + arguments[1]
                + "; use /ATOSWorldTime follow on to resume.";
        logger.info(message);
        dedicatedLog.info("Following paused by vanilla /time " + arguments[0] + " " + arguments[1] + ".");
        return message;
    }

    // ---------------------------------------------------------------- commands

    public synchronized String enableFollowing() {
        if (!isReady()) return "ATOSWorldTime: Overworld is not ready.";
        FollowState state = platform.state();
        if (state.isFollowEnabled()) return "ATOSWorldTime: following is already enabled.";

        boolean original = platform.getDaylightCycle();
        state.enableFollowing(original);
        if (!platform.persistState()) {
            state.disableFollowing(false);
            platform.persistState();
            logger.error("Refused to enable following because the recovery state could not be saved.");
            return "ATOSWorldTime: could not save recovery state; following remains disabled.";
        }
        activateController();
        pauseDynmapOrScheduleRetry();
        logger.info("Time following enabled. Saved doDaylightCycle={}.", original);
        dedicatedLog.info("Following enabled; saved doDaylightCycle=" + original + ", source=" + source.describe() + ".");
        return "ATOSWorldTime: following enabled (" + source.describe() + "); saved doDaylightCycle=" + original + ".";
    }

    public synchronized String disableFollowing() {
        if (!isReady()) return "ATOSWorldTime: Overworld is not ready.";
        FollowState state = platform.state();
        if (!state.isFollowEnabled()) {
            if (state.isPausedByTimeCommand()) {
                state.disableFollowing(false);
                platform.persistState();
                return "ATOSWorldTime: following was paused by /time; it is now off.";
            }
            return "ATOSWorldTime: following is already disabled.";
        }
        return stopFollowing(false);
    }

    private String stopFollowing(boolean pausedByTimeCommand) {
        FollowState state = platform.state();
        generation.incrementAndGet();
        completedRequest.set(null);
        controller.stop();
        dynmapPausePending = false;
        boolean restore = state.isOriginalDaylightCycleCaptured() && state.isOriginalDaylightCycle();
        platform.setDaylightCycle(restore);
        dynmap.resume(platform);
        state.disableFollowing(pausedByTimeCommand);
        boolean saved = platform.persistState();
        logger.info("Time following {}. Restored doDaylightCycle={}.", pausedByTimeCommand ? "paused" : "disabled", restore);
        dedicatedLog.info("Following " + (pausedByTimeCommand ? "paused" : "disabled") + "; restored doDaylightCycle=" + restore + ".");
        return "ATOSWorldTime: following disabled; restored doDaylightCycle=" + restore
                + (saved ? "." : ". WARNING: state save failed; check the server log.");
    }

    public synchronized String forceSync() {
        if (!isReady() || !platform.state().isFollowEnabled()) return "ATOSWorldTime: enable following before syncing.";
        nextPollNano = 0L;
        if (requestInFlight.get()) return "ATOSWorldTime: a clock request is already in progress.";
        submitPoll(System.nanoTime());
        return "ATOSWorldTime: clock sync requested.";
    }

    public synchronized String setIntervalSeconds(int seconds) {
        settings.setIntervalSeconds(seconds);
        saveSettings();
        nextPollNano = 0L;
        logger.info("Clock sync interval changed to {} seconds.", settings.getIntervalSeconds());
        dedicatedLog.info("Sync interval changed to " + settings.getIntervalSeconds() + " seconds.");
        return "ATOSWorldTime: sync interval set to " + settings.getIntervalSeconds() + " seconds.";
    }

    public synchronized String setSource(String value) {
        String normalized = Settings.normalizeSource(value);
        if (normalized == null) return null;
        if (Settings.SOURCE_HTTP.equals(normalized) && !settings.hasHttpUrl()) {
            return "ATOSWorldTime: set the ATOS API URL first with /ATOSWorldTime api <url>; the source was not changed.";
        }
        settings.setSource(normalized);
        saveSettings();
        sourceChanged();
        return "ATOSWorldTime: time source set to " + source.describe() + ".";
    }

    public synchronized String setNtpServer(String host) {
        if (!Settings.isValidHost(host)) return null;
        settings.setNtpServer(host);
        saveSettings();
        sourceChanged();
        String note = Settings.SOURCE_NTP.equals(settings.getSource())
                ? "" : " (the current source is " + source.describe() + "; use /ATOSWorldTime source ntp)";
        return "ATOSWorldTime: NTP server set to " + settings.getNtpServer() + note + ".";
    }

    public synchronized String setApiUrl(String url) {
        if (!Settings.isValidHttpUrl(url)) return null;
        settings.setHttpUrl(url);
        saveSettings();
        sourceChanged();
        String note = Settings.SOURCE_HTTP.equals(settings.getSource())
                ? "" : " (the current source is " + source.describe() + "; use /ATOSWorldTime source atos)";
        return "ATOSWorldTime: ATOS API URL set to " + settings.getHttpUrl() + note + ".";
    }

    public synchronized String setTimeZone(String zone) {
        try {
            Settings.parseZone(zone);
        } catch (IllegalArgumentException exception) {
            return null;
        }
        settings.setTimeZone(zone);
        saveSettings();
        sourceChanged();
        String note = Settings.SOURCE_HTTP.equals(settings.getSource())
                ? " (not used by the current source)" : "";
        return "ATOSWorldTime: time zone set to " + settings.zoneLabel() + note + ".";
    }

    public synchronized String reload() {
        if (platform != null) platform.reloadSettings();
        sourceChanged();
        nextPollNano = 0L;
        dedicatedLog.info("Settings reloaded; source=" + source.describe() + ", zone=" + settings.zoneLabel()
                + ", interval=" + settings.getIntervalSeconds() + "s.");
        return "ATOSWorldTime: settings reloaded; source=" + source.describe() + ", zone=" + settings.zoneLabel()
                + ", interval=" + settings.getIntervalSeconds() + "s.";
    }

    public synchronized String getStatus() {
        if (!isReady()) return "ATOSWorldTime: Overworld is not ready.";
        FollowState state = platform.state();
        StringBuilder text = new StringBuilder("ATOSWorldTime ").append(modVersion).append(": follow=");
        if (state.isFollowEnabled()) {
            text.append("ON");
        } else {
            text.append(state.isPausedByTimeCommand() ? "PAUSED (by /time)" : "OFF");
        }
        text.append(", source=").append(source.describe());
        if (Settings.SOURCE_HTTP.equals(settings.getSource())) {
            text.append(", api=").append(settings.hasHttpUrl() ? settings.getHttpUrl() : "NOT SET");
        } else {
            text.append(", zone=").append(settings.zoneLabel());
        }
        text.append(", interval=").append(settings.getIntervalSeconds()).append("s");
        text.append(", doDaylightCycle=").append(platform.getDaylightCycle());
        if (state.isFollowEnabled()) {
            text.append(", request=").append(requestInFlight.get() ? "RUNNING" : "IDLE");
            if (lastSnapshot != null) {
                long age = Math.max(0L, TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - lastSuccessNano));
                text.append(", target=").append(lastSnapshot.getTime24h());
                if (lastSnapshot.getClockVersion() > 0L) text.append(", version=").append(lastSnapshot.getClockVersion());
                if (lastSnapshot.getOffsetSeconds() != null) {
                    text.append(", offset=").append(Texts.signedHours(lastSnapshot.getOffsetSeconds().intValue()));
                }
                text.append(", age=").append(age).append("s");
                if (age > settings.getStaleAfterSeconds()) text.append("(STALE)");
                text.append(", correction=").append(controller.getLastMode());
                text.append(", error=").append(String.format(Locale.ROOT, "%+.1fs", controller.getLastErrorSeconds()));
                text.append(", rate=").append(String.format(Locale.ROOT, "%.2fx", controller.getRate()));
                if (lastSnapshot.getDetail() != null) text.append(", ").append(lastSnapshot.getDetail());
            } else {
                text.append(", target=WAITING");
            }
            if (lastError != null) text.append(", lastError=").append(lastError);
        }
        return text.toString();
    }

    // ---------------------------------------------------------------- internals

    private ClockSource buildSource() {
        String type = settings.getSource();
        if (Settings.SOURCE_HTTP.equals(type)) {
            return new AtosClockSource(settings.getHttpUrl(), settings.getConnectTimeoutMillis(),
                    settings.getReadTimeoutMillis(), userAgent);
        }
        if (Settings.SOURCE_SYSTEM.equals(type)) return new SystemClockSource(settings.zone());
        return new NtpClockSource(settings.getNtpServer(), settings.getReadTimeoutMillis(), settings.zone(),
                settings.getNtpRefreshSeconds());
    }

    private void sourceChanged() {
        source = buildSource();
        generation.incrementAndGet();
        completedRequest.set(null);
        lastSnapshot = null;
        lastError = null;
        if (isReady() && platform.state().isFollowEnabled()) {
            controller.start(platform.getWorldTime(), System.nanoTime());
        }
        nextPollNano = 0L;
        dedicatedLog.info("Clock source is now " + source.describe() + ", zone=" + settings.zoneLabel() + ".");
    }

    private void saveSettings() {
        if (platform != null) platform.saveSettings();
    }

    private void activateController() {
        platform.setDaylightCycle(false);
        generation.incrementAndGet();
        completedRequest.set(null);
        lastError = null;
        lastSnapshot = null;
        lastSuccessNano = 0L;
        lastSyncSummaryNano = 0L;
        lastExternalTimeLogNano = 0L;
        suppressedExternalTimeChanges = 0;
        controller.start(platform.getWorldTime(), System.nanoTime());
        nextPollNano = 0L;
    }

    private void pauseDynmapOrScheduleRetry() {
        dynmapPausePending = false;
        dynmapReadyAttempts = 0;
        if (!dynmap.isInstalled(platform) || dynmap.isCommandReady(platform)) {
            dynmap.pause(platform);
            return;
        }
        dynmapPausePending = true;
        nextDynmapRetryNano = System.nanoTime() + DYNMAP_RETRY_INTERVAL_NANOS;
        dedicatedLog.info("Dynmap is installed but its command is not ready; pause will be retried.");
    }

    private void retryDynmapPauseIfNeeded(long nowNano) {
        if (!dynmapPausePending || nowNano < nextDynmapRetryNano) return;
        dynmapReadyAttempts++;
        if (dynmap.isCommandReady(platform)) {
            dynmapPausePending = false;
            dynmap.pause(platform);
            dedicatedLog.info("Dynmap pause applied after waiting for command registration; attempts="
                    + dynmapReadyAttempts + ".");
            return;
        }
        if (dynmapReadyAttempts >= DYNMAP_MAX_READY_ATTEMPTS) {
            dynmapPausePending = false;
            logger.warn("Dynmap command was not ready after {} seconds; time following remains active.",
                    DYNMAP_MAX_READY_ATTEMPTS);
            dedicatedLog.warn("Dynmap command was not ready after " + DYNMAP_MAX_READY_ATTEMPTS
                    + " seconds; rendering could not be paused.");
            return;
        }
        nextDynmapRetryNano = nowNano + DYNMAP_RETRY_INTERVAL_NANOS;
    }

    private void submitPoll(long nowNano) {
        if (networkExecutor == null || networkExecutor.isShutdown()) return;
        nextPollNano = nowNano + TimeUnit.SECONDS.toNanos(settings.getIntervalSeconds());
        if (!requestInFlight.compareAndSet(false, true)) return;
        final long requestGeneration = generation.get();
        final ClockSource requestSource = source;
        try {
            networkExecutor.submit(() -> {
                CompletedRequest result;
                try {
                    result = CompletedRequest.success(requestGeneration, requestSource.fetch());
                } catch (Exception exception) {
                    result = CompletedRequest.failure(requestGeneration, Texts.safeError(exception));
                }
                completedRequest.set(result);
                requestInFlight.set(false);
            });
        } catch (RuntimeException exception) {
            requestInFlight.set(false);
            completedRequest.set(CompletedRequest.failure(requestGeneration, Texts.safeError(exception)));
        }
    }

    private void processCompletedRequest(long nowNano) {
        CompletedRequest result = completedRequest.getAndSet(null);
        if (result == null || result.generation != generation.get()) return;
        if (result.error != null) {
            lastError = result.error;
            if (lastErrorLogNano == 0L || nowNano - lastErrorLogNano >= ERROR_LOG_INTERVAL_NANOS) {
                logger.warn("Clock request failed ({}): {}", source.describe(), result.error);
                dedicatedLog.warn("Clock request failed (" + source.describe() + "): " + result.error);
                lastErrorLogNano = nowNano;
            }
            return;
        }

        ClockSnapshot previous = lastSnapshot;
        ClockSnapshot snapshot = result.snapshot;
        SyncDecision decision = controller.accept(snapshot, nowNano, settings);
        lastSnapshot = snapshot;
        lastSuccessNano = nowNano;
        lastError = null;
        if (previous != null && previous.getClockVersion() != snapshot.getClockVersion()) {
            String message = "Clock version changed from " + previous.getClockVersion() + " to "
                    + snapshot.getClockVersion() + "; offset " + offsetText(previous) + " -> " + offsetText(snapshot) + ".";
            logger.info(message);
            dedicatedLog.info(message);
        }
        if (decision.getMode() == SyncMode.HARD) {
            String message = String.format(Locale.ROOT, "[ATOSWorldTime] Hard sync: target=%s, error=%+.1fs%s%s",
                    snapshot.getTime24h(), decision.getErrorSeconds(), versionText(snapshot),
                    decision.hasPreventedNegativeTime() ? ", non-negative day guard applied" : "");
            logger.warn(message);
            dedicatedLog.warn(message);
            if (lastHardNoticeNano == 0L || nowNano - lastHardNoticeNano >= HARD_NOTICE_INTERVAL_NANOS
                    || previous == null || previous.getClockVersion() != snapshot.getClockVersion()) {
                platform.notifyOperators(message);
                lastHardNoticeNano = nowNano;
            }
            lastSyncSummaryNano = nowNano;
        } else if (decision.getMode() == SyncMode.INITIAL) {
            String message = String.format(Locale.ROOT,
                    "Initial sync (%s): target=%s, world=%s, error=%+.1fs%s, rtt=%dms%s.",
                    source.describe(), snapshot.getTime24h(), Texts.minecraftClock(platform.getWorldTime()),
                    decision.getErrorSeconds(), versionText(snapshot),
                    TimeUnit.NANOSECONDS.toMillis(snapshot.getRoundTripNanos()),
                    decision.hasPreventedNegativeTime() ? ", monotonic forward-day guard applied" : "");
            logger.info("[ATOSWorldTime] {}", message);
            dedicatedLog.info(message);
            lastSyncSummaryNano = nowNano;
        } else {
            logSyncSummaryIfDue(snapshot, decision, nowNano);
        }
    }

    private void logSyncSummaryIfDue(ClockSnapshot snapshot, SyncDecision decision, long nowNano) {
        int intervalSeconds = settings.getSyncLogIntervalSeconds();
        if (intervalSeconds <= 0) return;
        long intervalNanos = TimeUnit.SECONDS.toNanos(intervalSeconds);
        if (lastSyncSummaryNano != 0L && nowNano - lastSyncSummaryNano < intervalNanos) return;
        String message = String.format(Locale.ROOT,
                "Sync summary (%s): target=%s, world=%s, mode=%s, error=%+.1fs, rate=%.2fx%s, rtt=%dms%s.",
                source.describe(), snapshot.getTime24h(), Texts.minecraftClock(platform.getWorldTime()),
                decision.getMode(), decision.getErrorSeconds(), decision.getRate(), versionText(snapshot),
                TimeUnit.NANOSECONDS.toMillis(snapshot.getRoundTripNanos()),
                snapshot.getDetail() == null ? "" : ", " + snapshot.getDetail());
        logger.info("[ATOSWorldTime] {}", message);
        dedicatedLog.info(message);
        lastSyncSummaryNano = nowNano;
    }

    private void detectExternalTimeChange(long nowNano) {
        long expected = controller.getLastAppliedWorldTime();
        long actual = platform.getWorldTime();
        if (expected == Long.MIN_VALUE || actual == expected) return;
        if (lastExternalTimeLogNano != 0L && nowNano - lastExternalTimeLogNano < EXTERNAL_TIME_LOG_INTERVAL_NANOS) {
            suppressedExternalTimeChanges++;
            return;
        }
        String suppressed = suppressedExternalTimeChanges == 0 ? "" : ", suppressedSinceLast=" + suppressedExternalTimeChanges;
        String message = "External world-time change detected while following: expected=" + expected
                + " (" + Texts.minecraftClock(expected) + "), actual=" + actual
                + " (" + Texts.minecraftClock(actual) + "), delta=" + (actual - expected)
                + suppressed + "; restoring the clock target.";
        logger.warn("[ATOSWorldTime] {}", message);
        dedicatedLog.warn(message);
        lastExternalTimeLogNano = nowNano;
        suppressedExternalTimeChanges = 0;
    }

    private static String versionText(ClockSnapshot snapshot) {
        if (snapshot.getClockVersion() <= 0L) return "";
        return ", version=" + snapshot.getClockVersion() + ", offset=" + offsetText(snapshot);
    }

    private static String offsetText(ClockSnapshot snapshot) {
        return snapshot.getOffsetSeconds() == null ? "n/a" : Texts.signedHours(snapshot.getOffsetSeconds().intValue());
    }

    private boolean isReady() {
        return platform != null && source != null;
    }

    private static final class CompletedRequest {
        private final long generation;
        private final ClockSnapshot snapshot;
        private final String error;

        private CompletedRequest(long generation, ClockSnapshot snapshot, String error) {
            this.generation = generation;
            this.snapshot = snapshot;
            this.error = error;
        }

        private static CompletedRequest success(long generation, ClockSnapshot snapshot) {
            return new CompletedRequest(generation, snapshot, null);
        }

        private static CompletedRequest failure(long generation, String error) {
            return new CompletedRequest(generation, null, error);
        }
    }
}
