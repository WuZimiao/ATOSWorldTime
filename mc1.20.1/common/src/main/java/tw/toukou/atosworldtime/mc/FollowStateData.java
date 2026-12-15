package tw.toukou.atosworldtime.mc;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import tw.toukou.atosworldtime.core.FollowState;

/** Follow state in {@code data/ATOSWorldTimeState.dat} of the Overworld (same name and keys as 1.7.10). */
public final class FollowStateData extends SavedData implements FollowState {
    private static final String DATA_NAME = "ATOSWorldTimeState";

    private boolean followEnabled;
    private boolean originalDaylightCycle;
    private boolean originalDaylightCycleCaptured;
    private boolean pausedByTimeCommand;

    public static FollowStateData get(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(FollowStateData::load, FollowStateData::new, DATA_NAME);
    }

    private static FollowStateData load(CompoundTag tag) {
        FollowStateData data = new FollowStateData();
        data.followEnabled = tag.getBoolean("followEnabled");
        data.originalDaylightCycle = tag.getBoolean("originalDaylightCycle");
        data.originalDaylightCycleCaptured = tag.getBoolean("originalDaylightCycleCaptured");
        data.pausedByTimeCommand = tag.getBoolean("pausedByTimeCommand");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("followEnabled", followEnabled);
        tag.putBoolean("originalDaylightCycle", originalDaylightCycle);
        tag.putBoolean("originalDaylightCycleCaptured", originalDaylightCycleCaptured);
        tag.putBoolean("pausedByTimeCommand", pausedByTimeCommand);
        return tag;
    }

    @Override public boolean isFollowEnabled() { return followEnabled; }
    @Override public boolean isOriginalDaylightCycle() { return originalDaylightCycle; }
    @Override public boolean isOriginalDaylightCycleCaptured() { return originalDaylightCycleCaptured; }
    @Override public boolean isPausedByTimeCommand() { return pausedByTimeCommand; }

    @Override
    public void enableFollowing(boolean originalValue) {
        followEnabled = true;
        originalDaylightCycle = originalValue;
        originalDaylightCycleCaptured = true;
        pausedByTimeCommand = false;
        setDirty();
    }

    @Override
    public void disableFollowing(boolean pausedByTime) {
        followEnabled = false;
        originalDaylightCycleCaptured = false;
        pausedByTimeCommand = pausedByTime;
        setDirty();
    }
}
