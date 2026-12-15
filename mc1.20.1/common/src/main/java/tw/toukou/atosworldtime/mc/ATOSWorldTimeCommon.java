package tw.toukou.atosworldtime.mc;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.architectury.event.EventResult;
import dev.architectury.event.events.common.CommandPerformEvent;
import dev.architectury.event.events.common.CommandRegistrationEvent;
import dev.architectury.event.events.common.LifecycleEvent;
import dev.architectury.event.events.common.TickEvent;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import tw.toukou.atosworldtime.core.CommandLogic;
import tw.toukou.atosworldtime.core.DedicatedLog;
import tw.toukou.atosworldtime.core.Settings;
import tw.toukou.atosworldtime.core.VanillaTimeCommand;
import tw.toukou.atosworldtime.core.WorldTimeService;

/** Loader-independent setup for Minecraft 1.20.1, called by the Fabric and Forge entrypoints. */
public final class ATOSWorldTimeCommon {
    public static final String MOD_ID = "atosworldtime";
    public static final String VERSION = "0.5.1";

    private static WorldTimeService service;
    private static CommandLogic commands;
    private static ModernConfig config;

    private ATOSWorldTimeCommon() { }

    public static void init() {
        Logger logger = LogManager.getLogger("ATOSWorldTime");
        Path gameDir = dev.architectury.platform.Platform.getGameFolder();
        Settings settings = new Settings();
        config = new ModernConfig(dev.architectury.platform.Platform.getConfigFolder().resolve("atosworldtime.properties"),
                settings, logger);
        config.load();
        DedicatedLog dedicatedLog = new DedicatedLog(gameDir.resolve("logs").toFile(), logger);
        service = new WorldTimeService(settings, logger, dedicatedLog, VERSION, "1.20.1", "dynmap");
        commands = new CommandLogic(service);

        LifecycleEvent.SERVER_STARTING.register(server -> service.onServerStarting());
        LifecycleEvent.SERVER_STARTED.register(server -> service.onServerStarted(new ModernPlatform(server, config)));
        LifecycleEvent.SERVER_STOPPING.register(server -> service.onServerStopping());
        TickEvent.SERVER_POST.register(server -> service.onServerTick());
        CommandRegistrationEvent.EVENT.register((dispatcher, registry, selection) -> register(dispatcher));
        CommandPerformEvent.EVENT.register(ATOSWorldTimeCommon::beforeCommand);
    }

    /** Pauses following before a vanilla /time set|add runs, so its time stays. */
    private static EventResult beforeCommand(CommandPerformEvent event) {
        ParseResults<CommandSourceStack> results = event.getResults();
        if (results == null || !results.getExceptions().isEmpty() || results.getContext().getCommand() == null) {
            return EventResult.pass();
        }
        String[] arguments = VanillaTimeCommand.parseLine(results.getReader().getString(), true);
        if (arguments == null) return EventResult.pass();
        String message = service.onVanillaTimeCommand(arguments);
        if (message != null) results.getContext().getSource().sendSystemMessage(Component.literal(message));
        return EventResult.pass();
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(root(CommandLogic.NAME));
        dispatcher.register(root(CommandLogic.ALIAS));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> root(String name) {
        return Commands.literal(name)
                .requires(source -> source.hasPermission(CommandLogic.PERMISSION_LEVEL))
                .executes(context -> run(context, new String[0]))
                .then(Commands.argument("arguments", StringArgumentType.greedyString())
                        .suggests(ATOSWorldTimeCommon::suggest)
                        .executes(context -> run(context, split(StringArgumentType.getString(context, "arguments")))));
    }

    private static int run(CommandContext<CommandSourceStack> context, String[] arguments) {
        try {
            String reply = commands.execute(arguments);
            context.getSource().sendSuccess(() -> Component.literal(reply), false);
            return 1;
        } catch (CommandLogic.UsageException exception) {
            context.getSource().sendFailure(Component.literal(exception.getMessage()));
            return 0;
        }
    }

    private static CompletableFuture<Suggestions> suggest(CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
        String remaining = builder.getRemaining();
        String[] typed = split(remaining);
        boolean newWord = remaining.isEmpty() || remaining.endsWith(" ");
        String[] arguments;
        if (newWord) {
            arguments = new String[typed.length + 1];
            System.arraycopy(typed, 0, arguments, 0, typed.length);
            arguments[typed.length] = "";
        } else {
            arguments = typed;
        }
        int wordStart = newWord ? remaining.length() : remaining.lastIndexOf(' ') + 1;
        SuggestionsBuilder word = builder.createOffset(builder.getStart() + wordStart);
        List<String> options = commands.complete(arguments);
        for (String option : options) word.suggest(option);
        return word.buildFuture();
    }

    private static String[] split(String text) {
        String trimmed = text.trim();
        return trimmed.isEmpty() ? new String[0] : trimmed.split("\\s+");
    }
}
