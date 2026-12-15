package tw.toukou.atosworldtime.world;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import tw.toukou.atosworldtime.core.FollowState;

public final class ATOSWorldTimeData extends WorldSavedData implements FollowState {
    private static final String DATA_NAME = "ATOSWorldTimeState";

    private boolean followEnabled;
    private boolean originalDaylightCycle;
    private boolean originalDaylightCycleCaptured;
    private boolean pausedByTimeCommand;

    public ATOSWorldTimeData() {
        super(DATA_NAME);
    }

    public ATOSWorldTimeData(String name) {
        super(name);
    }

    public static ATOSWorldTimeData get(World world) {
        ATOSWorldTimeData data = (ATOSWorldTimeData) world.mapStorage.loadData(ATOSWorldTimeData.class, DATA_NAME);
        if (data == null) {
            data = new ATOSWorldTimeData(DATA_NAME);
            world.mapStorage.setData(DATA_NAME, data);
            data.markDirty();
        }
        return data;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        followEnabled = tag.getBoolean("followEnabled");
        originalDaylightCycle = tag.getBoolean("originalDaylightCycle");
        originalDaylightCycleCaptured = tag.getBoolean("originalDaylightCycleCaptured");
        pausedByTimeCommand = tag.getBoolean("pausedByTimeCommand");
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        tag.setBoolean("followEnabled", followEnabled);
        tag.setBoolean("originalDaylightCycle", originalDaylightCycle);
        tag.setBoolean("originalDaylightCycleCaptured", originalDaylightCycleCaptured);
        tag.setBoolean("pausedByTimeCommand", pausedByTimeCommand);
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
        markDirty();
    }

    @Override
    public void disableFollowing(boolean pausedByTime) {
        followEnabled = false;
        originalDaylightCycleCaptured = false;
        pausedByTimeCommand = pausedByTime;
        markDirty();
    }
}
