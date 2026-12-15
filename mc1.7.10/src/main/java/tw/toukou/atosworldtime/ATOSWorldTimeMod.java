package tw.toukou.atosworldtime;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.event.FMLServerStoppingEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import java.io.File;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.CommandEvent;
import tw.toukou.atosworldtime.command.CommandATOSWorldTime;
import tw.toukou.atosworldtime.config.ModConfig;
import tw.toukou.atosworldtime.core.CommandLogic;
import tw.toukou.atosworldtime.core.DedicatedLog;
import tw.toukou.atosworldtime.core.Settings;
import tw.toukou.atosworldtime.core.VanillaTimeCommand;
import tw.toukou.atosworldtime.core.WorldTimeService;
import tw.toukou.atosworldtime.platform.LegacyPlatform;

@Mod(
        modid = ATOSWorldTimeMod.MOD_ID,
        name = ATOSWorldTimeMod.NAME,
        version = ATOSWorldTimeMod.VERSION,
        acceptableRemoteVersions = "*"
)
public final class ATOSWorldTimeMod {
    public static final String MOD_ID = "atosworldtime";
    public static final String NAME = "Follow The Clock";
    public static final String VERSION = "0.6.0";

    private ModConfig config;
    private WorldTimeService service;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        Settings settings = new Settings();
        config = new ModConfig(event.getSuggestedConfigurationFile(), settings);
        config.load();
        DedicatedLog dedicatedLog = new DedicatedLog(
                new File(event.getModConfigurationDirectory().getParentFile(), "logs"), event.getModLog());
        service = new WorldTimeService(settings, event.getModLog(), dedicatedLog, VERSION, "1.7.10", "Dynmap");
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance().bus().register(this);
        MinecraftForge.EVENT_BUS.register(this);
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        service.onServerStarting();
        event.registerServerCommand(new CommandATOSWorldTime(new CommandLogic(service)));
    }

    @Mod.EventHandler
    public void serverStarted(FMLServerStartedEvent event) {
        MinecraftServer server = MinecraftServer.getServer();
        service.onServerStarted(new LegacyPlatform(server, server.worldServerForDimension(0), config));
    }

    @Mod.EventHandler
    public void serverStopping(FMLServerStoppingEvent event) {
        service.onServerStopping();
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) service.onServerTick();
    }

    /** Fires after the permission check and before a command runs. */
    @SubscribeEvent
    public void onCommand(CommandEvent event) {
        if (event.command == null || !"time".equalsIgnoreCase(event.command.getCommandName())) return;
        if (!VanillaTimeCommand.changesTime(event.parameters, false)) return;
        String message = service.onVanillaTimeCommand(event.parameters);
        if (message != null && event.sender != null) event.sender.addChatMessage(new ChatComponentText(message));
    }
}
