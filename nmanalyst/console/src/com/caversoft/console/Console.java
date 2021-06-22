package com.caversoft.console;

import com.caversoft.color.Color;
import com.caversoft.configuration.Configuration;
import com.caversoft.console.command.Command;
import com.caversoft.console.command.embedded.ChangeDirectoryCommand;
import com.caversoft.console.command.embedded.HelpCommand;
import com.caversoft.console.command.embedded.LSCommand;
import com.caversoft.console.command.embedded.ListCommand;
import com.caversoft.console.command.embedded.PrintCommand;
import com.caversoft.console.command.embedded.RunCommand;
import com.caversoft.console.command.embedded.SetCommand;
import com.caversoft.console.command.embedded.SleepCommand;
import com.caversoft.console.command.embedded.WaitCommand;
import com.caversoft.console.command.embedded.WriteCommand;
import com.caversoft.console.gui.ConsoleCallbackComponent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * Contains logic for processing commands, history, parameters and
 * auto-completion in command line console.
 *
 * @author Andrej Kuročenko <author13@nmanalyst.invalid>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ServiceProvider(service = Console.class)
public final class Console {
    
    /**
     * Command line prompt.
     */
    public static final String PROMPT = " $ ";
    /**
     * Configuration.
     */
    private Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
    /**
     * Currently running command.
     */
    private Command command = null;
    /**
     * Console working directory.
     */
    private String workingDir = (String) configuration.getParameter("CAVER_HOME_DIR");
    /**
     * Maximum count of commands saved in history.
     */
    private final int MAX_HISTORY_SIZE = 30;
    /**
     * History of commands.
     */
    private List<String> commandHistory = new ArrayList<>(MAX_HISTORY_SIZE);
    /**
     * Executed commands that can be exported as a script.
     */
    private List<String> executedCommands = new ArrayList<>();
    /**
     * Commands currently loaded into console.
     */
    private Map<String, Command> commands = new HashMap<>();
    /**
     * Error message returned when called command is not currently loaded.
     */
    private final String ERR_NO_SUCH_CMD = " Unknown command";
    /**
     * ConsoleCallbackComponent instance registered by last command.
     */
    private ConsoleCallbackComponent callback;
    /**
     * Additional input for currently running command.
     */
    private String input = null;

    public Console() {
        addCommand(new ChangeDirectoryCommand());
        addCommand(new HelpCommand());
        addCommand(new SleepCommand());
        addCommand(new RunCommand());
        addCommand(new ListCommand());
        addCommand(new PrintCommand());
        addCommand(new SetCommand());
        addCommand(new WaitCommand());
        addCommand(new WriteCommand());
        addCommand(new LSCommand());
        //addCommand(new PlayMp3());
    }

    /**
     * Registers given command to the console.
     *
     * @param command
     */
    public void addCommand(Command command) {
        commands.put(command.getCommandName(), command);
    }

    /**
     * Removes specified command from the console.
     *
     * @param command
     */
    public void removeCommand(Command command) {
        commands.remove(command.getCommandName());
    }

    /**
     * Returns command prompt which contains working directory in it.
     *
     * @return command prompt with working directory
     */
    public String getPrompt() {
        return workingDir + PROMPT;
    }

    /**
     * Returns working directory.
     *
     * @return working directory
     */
    public String getWorkingDir() {
        return workingDir;
    }

    /**
     * Sets working directory.
     *
     * @param workingDir working directory
     */
    public void setWorkingDir(String workingDir) {
        this.workingDir = workingDir;
    }

    /**
     * Gets command from currently loaded commands using its name.
     *
     * @param cmd command name
     * @return command or {@code null} when command with given name is not
     * currently loaded
     */
    public Command getCommand(String cmd) {
        return commands.get(cmd);
    }

    /**
     * Gets collection of all currently loaded commands.
     *
     * @return collection of all currently loaded commands
     */
    public Collection<Command> getCommands() {
        return commands.values();
    }

    /**
     * Gets collection of names of all currently loaded commands.
     *
     * @return collection of names of all currently loaded commands
     */
    public Collection<String> getCommandNames() {
        return commands.keySet();
    }

    /**
     * Auto-completion logic for commands and its parameters.
     *
     * @param cmdWithParams command with parameters as was typed into
     * command-line
     * @return list of suggestions for auto-completion
     */
    public List<String> complete(String cmdWithParams) {
        String stringCmd = parseCommand(cmdWithParams);

        if (!commands.containsKey(stringCmd)) {
            List<String> result = new ArrayList<>();
            if (!"".equals(stringCmd)) { // remove this condition to display possible variants
                for (String key : commands.keySet()) {
                    if (key.startsWith(stringCmd)) {
                        result.add(key);
                    }
                }
            }

            return result;
        }

        Command cmd = commands.get(stringCmd);
        cmd.setParameters(parseParameters(cmdWithParams));

        return cmd.complete();
    }

    /**
     * Logic for running command with parameters and handle errors.
     *
     * @param cmdWithParams command with parameters as was typed in command line
     * @param ccc
     * 
     * @return status
     */
    public Command.Status run(String cmdWithParams, ConsoleCallbackComponent ccc) {
        // if command is not running than create new command with parameters and run it
        addToHistory(cmdWithParams);
        String stringCmd = parseCommand(cmdWithParams);
        if (!commands.containsKey(stringCmd)) {
            ccc.finish(ERR_NO_SUCH_CMD + ": " + stringCmd, Color.RED);
            command = null;
            return Command.Status.FINISHED;
        }

        // create command and register the callback instace
        callback = ccc;
        command = commands.get(stringCmd);
        command.setParameters(parseParameters(cmdWithParams));
        command.clearError();
        command.clearOutput();

        if (!command.isValid()) {
            ccc.finish(command.getError(), Color.RED);
            command = null;
            return Command.Status.FINISHED;
        }

        // remember executed commands, independently of command history
        executedCommands.add(cmdWithParams);

        Command.Status status = command.run(); // RunCommand sets command = null on script exit
        if (status == Command.Status.FINISHED) {
            finish();
        }
        return status;
    }

    public void finish() {
        if (command != null) {
            if (!command.getError().isEmpty()) {
                callback.finish(command.getError(), Color.RED);
            } else {
                callback.finish(command.getOutput(), Color.BLACK);
            }
        }
        command = null;
    }
    
    public void notifyScriptRun(Command command, ConsoleCallbackComponent callback) {
        this.command = command;
        this.callback = callback;
    }

    public void notifyScriptExit() {
        this.command = null;
    }

    public void setCallback(ConsoleCallbackComponent callback) {
        this.callback = callback;
    }

    /**
     * Parses command name from command with parameters as was typed into
     * command-line.
     *
     * @param cmdWithParams command with parameters as was typed into
     * command-line
     * @return command name
     */
    private String parseCommand(String cmdWithParams) {
        int i = cmdWithParams.indexOf(" ");
        return (i == -1) ? cmdWithParams : cmdWithParams.substring(0, i).trim();
    }

    /**
     * Parses command parameters from command with parameters as was typed into
     * command-line.
     *
     * @param cmdWithParams command with parameters as was typed into
     * command-line
     * @return command parameters
     */
    private String parseParameters(String cmdWithParams) {
        int i = cmdWithParams.indexOf(" ");
        return (i == -1) ? "" : cmdWithParams.substring(i, cmdWithParams.length()).trim();
    }

    /**
     * Adds command with parameters to console commands history. If same command
     * with same parameters {@code lastCommand.equals(newCommand) == true} was
     * saved to history last time, new command will not be saved -- no
     * duplications. This method also controls count of saved commands in
     * history. If count exceeds {@code MAX_HISTORY_SIZE} then oldest command is
     * removed before new one is added.
     *
     * @param cmd command to save into history
     * @throws IllegalArgumentException when {@code cmd} is {@code null}
     */
    private void addToHistory(String cmd) {
        if (cmd == null) {
            throw new IllegalArgumentException("Command is null");
        }

        if (!commandHistory.isEmpty() && commandHistory.get(commandHistory.size() - 1).equals(cmd)) {
            return;
        }

        if (commandHistory.size() == MAX_HISTORY_SIZE) {
            commandHistory.remove(MAX_HISTORY_SIZE - 1);
        }
        commandHistory.add(0, cmd);
    }

    /**
     * Returns count of commands stored in command line history.
     *
     * @return count of commands stored in command line history
     */
    public int getHistorySize() {
        return commandHistory.size();
    }

    /**
     * Gets command from command line history specified by index. The smaller
     * index the newer command will be returned (last command stored to history
     * has index 0).
     *
     * @param i index of command to return
     * @return command from command line history specified by index
     * @throws IndexOutOfBoundsException when index is negative or greater or
     * equal to command line commands count i.e.
     * {@code i < 0 || i >= history_size}
     */
    public String getCommandFromHistory(int i) {
        if (i < 0 || i >= commandHistory.size()) {
            throw new IndexOutOfBoundsException("Index to history command is out of bounds");
        }

        return commandHistory.get(i);
    }
    
    public void clearExecutedCommands() {
        executedCommands.clear();
    }
    
    public List<String> getExecutedCommands() {
        return executedCommands;
    }

    /**
     * Prints output to console without adding prompt.
     *
     * @param output string to dump to console
     * @param color color
     */
    public void print(String output, Color color) {
        if (callback != null) {
            callback.print(output, color);
        }
    }

    /**
     * Prints output (and terminate the line) to console without adding prompt.
     *
     * @param output string to dump to console
     */
    public void println(String output) {
        println(output, Color.BLACK);
    }

    /**
     * Prints output (and terminate the line) to console without adding prompt.
     *
     * @param output string to dump to console
     * @param color color
     */
    public void println(String output, Color color) {
        if (callback != null) {
            callback.println(output, color, true);
        }
    }

    public boolean isRunning() {
        return command != null;
    }
    
}
