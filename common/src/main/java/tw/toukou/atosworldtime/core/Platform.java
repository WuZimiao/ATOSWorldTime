package tw.toukou.atosworldtime.core;

import java.util.List;

/** What the service needs from one Minecraft version. All calls happen on the server thread. */
public interface Platform {
    long getWorldTime();

    void setWorldTime(long worldTime);

    boolean getDaylightCycle();

    void setDaylightCycle(boolean value);

    FollowState state();

    /** Writes the follow state to disk now. */
    boolean persistState();

    /** Writes the current settings back to the config file. */
    void saveSettings();

    /** Re-reads the config file into the shared settings. */
    void reloadSettings();

    void notifyOperators(String message);

    boolean isModLoaded(String modId);

    boolean hasCommand(String name);

    /** Runs a server command as the console and returns its result code and chat output. */
    CommandOutput runCommand(String command);

    final class CommandOutput {
        public final int result;
        public final List<String> messages;

        public CommandOutput(int result, List<String> messages) {
            this.result = result;
            this.messages = messages;
        }

        public String describe() {
            if (messages.isEmpty()) return "return=" + result + ", no response text";
            StringBuilder text = new StringBuilder("return=").append(result).append(", ");
            for (int index = 0; index < messages.size(); index++) {
                if (index > 0) text.append(" | ");
                text.append(messages.get(index));
            }
            return text.toString();
        }
    }
}
