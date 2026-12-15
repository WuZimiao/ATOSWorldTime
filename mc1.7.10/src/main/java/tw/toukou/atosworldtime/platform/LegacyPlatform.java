package tw.toukou.atosworldtime.platform;

import cpw.mods.fml.common.Loader;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import tw.toukou.atosworldtime.config.ModConfig;
import tw.toukou.atosworldtime.core.CommandLogic;
import tw.toukou.atosworldtime.core.FollowState;
import tw.toukou.atosworldtime.core.Platform;
import tw.toukou.atosworldtime.world.ATOSWorldTimeData;

/** Minecraft 1.7.10 / Forge implementation of {@link Platform}. */
public final class LegacyPlatform implements Platform {
    private final MinecraftServer server;
    private final WorldServer overworld;
    private final ModConfig config;
    private final ATOSWorldTimeData data;

    public LegacyPlatform(MinecraftServer server, WorldServer overworld, ModConfig config) {
        this.server = server;
        this.overworld = overworld;
        this.config = config;
        this.data = ATOSWorldTimeData.get(overworld);
    }

    @Override public long getWorldTime() { return overworld.getWorldTime(); }
    @Override public void setWorldTime(long worldTime) { overworld.setWorldTime(worldTime); }

    @Override
    public boolean getDaylightCycle() {
        return overworld.getGameRules().getGameRuleBooleanValue("doDaylightCycle");
    }

    @Override
    public void setDaylightCycle(boolean value) {
        overworld.getGameRules().setOrCreateGameRule("doDaylightCycle", Boolean.toString(value));
    }

    @Override public FollowState state() { return data; }

    @Override
    public boolean persistState() {
        try {
            overworld.mapStorage.saveAllData();
            return true;
        } catch (RuntimeException exception) {
            return false;
        }
    }

    @Override public void saveSettings() { config.save(); }
    @Override public void reloadSettings() { config.load(); }

    @Override
    public void notifyOperators(String message) {
        if (server.getConfigurationManager() == null) return;
        @SuppressWarnings("unchecked")
        List<EntityPlayerMP> players = server.getConfigurationManager().playerEntityList;
        for (EntityPlayerMP player : players) {
            if (player.canCommandSenderUseCommand(CommandLogic.PERMISSION_LEVEL, CommandLogic.NAME)) {
                player.addChatMessage(new ChatComponentText(message));
            }
        }
    }

    @Override public boolean isModLoaded(String modId) { return Loader.isModLoaded(modId); }

    @Override
    public boolean hasCommand(String name) {
        return server.getCommandManager() != null && server.getCommandManager().getCommands().containsKey(name);
    }

    @Override
    public CommandOutput runCommand(String command) {
        CapturingSender sender = new CapturingSender(server);
        int result = server.getCommandManager().executeCommand(sender, command);
        return new CommandOutput(result, sender.messages);
    }

    private static final class CapturingSender implements ICommandSender {
        private final MinecraftServer delegate;
        private final List<String> messages = new ArrayList<String>();

        private CapturingSender(MinecraftServer delegate) {
            this.delegate = delegate;
        }

        @Override public String getCommandSenderName() { return delegate.getCommandSenderName(); }
        @Override public IChatComponent func_145748_c_() { return delegate.func_145748_c_(); }

        @Override
        public void addChatMessage(IChatComponent component) {
            if (component != null) messages.add(component.getUnformattedText());
        }

        @Override
        public boolean canCommandSenderUseCommand(int permissionLevel, String commandName) {
            return delegate.canCommandSenderUseCommand(permissionLevel, commandName);
        }

        @Override public ChunkCoordinates getPlayerCoordinates() { return delegate.getPlayerCoordinates(); }
        @Override public World getEntityWorld() { return delegate.getEntityWorld(); }
    }
}
