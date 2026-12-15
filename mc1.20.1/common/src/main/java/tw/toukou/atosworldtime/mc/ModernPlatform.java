package tw.toukou.atosworldtime.mc;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import tw.toukou.atosworldtime.core.CommandLogic;
import tw.toukou.atosworldtime.core.FollowState;
import tw.toukou.atosworldtime.core.Platform;

/** Minecraft 1.20.1 implementation of {@link Platform}, shared by Fabric and Forge. */
public final class ModernPlatform implements Platform {
    private final MinecraftServer server;
    private final ServerLevel overworld;
    private final ModernConfig config;
    private final FollowStateData data;

    public ModernPlatform(MinecraftServer server, ModernConfig config) {
        this.server = server;
        this.overworld = server.overworld();
        this.config = config;
        this.data = FollowStateData.get(overworld);
    }

    @Override public long getWorldTime() { return overworld.getDayTime(); }
    @Override public void setWorldTime(long worldTime) { overworld.setDayTime(worldTime); }

    @Override
    public boolean getDaylightCycle() {
        return overworld.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT);
    }

    @Override
    public void setDaylightCycle(boolean value) {
        overworld.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(value, server);
    }

    @Override public FollowState state() { return data; }

    @Override
    public boolean persistState() {
        try {
            data.setDirty();
            overworld.getDataStorage().save();
            return true;
        } catch (RuntimeException exception) {
            return false;
        }
    }

    @Override public void saveSettings() { config.save(); }
    @Override public void reloadSettings() { config.load(); }

    @Override
    public void notifyOperators(String message) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.hasPermissions(CommandLogic.PERMISSION_LEVEL)) player.sendSystemMessage(Component.literal(message));
        }
    }

    @Override
    public boolean isModLoaded(String modId) {
        return dev.architectury.platform.Platform.isModLoaded(modId);
    }

    @Override
    public boolean hasCommand(String name) {
        return server.getCommands().getDispatcher().getRoot().getChild(name) != null;
    }

    @Override
    public CommandOutput runCommand(String command) {
        Capture capture = new Capture();
        CommandSourceStack source = new CommandSourceStack(capture, Vec3.atLowerCornerOf(overworld.getSharedSpawnPos()),
                Vec2.ZERO, overworld, 4, "FollowTheClock", Component.literal("FollowTheClock"), server, null);
        int result = server.getCommands().performPrefixedCommand(source, command);
        return new CommandOutput(result, capture.messages);
    }

    private static final class Capture implements CommandSource {
        private final List<String> messages = new ArrayList<>();

        @Override public void sendSystemMessage(Component component) { messages.add(component.getString()); }
        @Override public boolean acceptsSuccess() { return true; }
        @Override public boolean acceptsFailure() { return true; }
        @Override public boolean shouldInformAdmins() { return false; }
    }
}
