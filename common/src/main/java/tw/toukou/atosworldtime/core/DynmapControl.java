package tw.toukou.atosworldtime.core;

import org.apache.logging.log4j.Logger;

/**
 * Optional Dynmap integration implemented entirely through its server command,
 * with no compile-time or runtime dependency on Dynmap classes.
 */
public final class DynmapControl {
    private final Logger logger;
    private final DedicatedLog dedicatedLog;
    private final String modId;

    public DynmapControl(Logger logger, DedicatedLog dedicatedLog, String modId) {
        this.logger = logger;
        this.dedicatedLog = dedicatedLog;
        this.modId = modId;
    }

    public void pause(Platform platform) {
        change(platform, "all", "pause");
    }

    public void resume(Platform platform) {
        change(platform, "none", "resume");
    }

    public boolean isInstalled(Platform platform) {
        return platform != null && platform.isModLoaded(modId);
    }

    public boolean isCommandReady(Platform platform) {
        return platform != null && platform.hasCommand("dynmap");
    }

    private void change(Platform platform, String mode, String action) {
        if (platform == null) {
            warn("Dynmap " + action + " skipped: Minecraft server is unavailable.", null);
            return;
        }
        if (!isInstalled(platform)) {
            dedicatedLog.info("Dynmap " + action + " skipped: Dynmap is not installed.");
            return;
        }
        if (!isCommandReady(platform)) {
            warn("Dynmap " + action + " skipped: the dynmap command is not registered.", null);
            return;
        }
        try {
            dedicatedLog.info("Dynmap state before " + action + ": " + platform.runCommand("dynmap pause").describe());
            Platform.CommandOutput change = platform.runCommand("dynmap pause " + mode);
            if (change.result <= 0) {
                warn("Dynmap " + action + " command returned " + change.result + ": " + change.describe(), null);
            } else {
                dedicatedLog.info("Dynmap " + action + " command result: " + change.describe());
            }
            dedicatedLog.info("Dynmap state after " + action + ": " + platform.runCommand("dynmap pause").describe());
        } catch (RuntimeException exception) {
            warn("Dynmap " + action + " failed; time following will continue: " + Texts.safeError(exception), exception);
        } catch (LinkageError error) {
            warn("Dynmap " + action + " failed because Dynmap is incompatible; time following will continue: "
                    + Texts.safeError(error), error);
        }
    }

    private void warn(String message, Throwable throwable) {
        dedicatedLog.warn(message);
        if (throwable == null) {
            logger.warn(message);
        } else {
            logger.warn(message, throwable);
        }
    }
}
