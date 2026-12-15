package tw.toukou.atosworldtime.command;

import java.util.Arrays;
import java.util.List;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.util.ChatComponentText;
import tw.toukou.atosworldtime.core.CommandLogic;

public final class CommandATOSWorldTime extends CommandBase {
    private final CommandLogic logic;

    public CommandATOSWorldTime(CommandLogic logic) {
        this.logic = logic;
    }

    @Override
    public String getCommandName() {
        return CommandLogic.NAME;
    }

    @Override
    public List getCommandAliases() {
        List<String> names = CommandLogic.allNames();
        return names.subList(1, names.size());
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return CommandLogic.USAGE;
    }

    @Override
    public int getRequiredPermissionLevel() {
        return CommandLogic.PERMISSION_LEVEL;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] arguments) {
        String reply;
        try {
            reply = logic.execute(arguments);
        } catch (CommandLogic.UsageException exception) {
            throw new WrongUsageException(exception.getMessage());
        }
        sender.addChatMessage(new ChatComponentText(reply));
    }

    @Override
    public List addTabCompletionOptions(ICommandSender sender, String[] arguments) {
        List<String> options = logic.complete(arguments);
        return options.isEmpty() ? null : options;
    }
}
