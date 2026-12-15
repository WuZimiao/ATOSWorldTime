package tw.toukou.atosworldtime.core;

/** Follow state saved with the world. */
public interface FollowState {
    boolean isFollowEnabled();

    boolean isOriginalDaylightCycle();

    boolean isOriginalDaylightCycleCaptured();

    /** True when following was stopped by a vanilla {@code /time set} or {@code /time add}. */
    boolean isPausedByTimeCommand();

    void enableFollowing(boolean originalDaylightCycle);

    void disableFollowing(boolean pausedByTimeCommand);
}
