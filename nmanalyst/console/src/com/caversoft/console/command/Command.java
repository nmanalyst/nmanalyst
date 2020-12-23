package com.caversoft.console.command;

import java.util.List;

/**
 * Interface of console command.
 *
 * @author Andrej Kuročenko <author13@nmanalyst.invalid>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public interface Command {

    public static enum Status {
        
        RUNNING, FINISHED
        
    }
    
    /**
     * Validates parameters of command. If {@code false} is returned, then
     * {@code getError()} method will return reason.
     *
     * @return {@code true} if parameters are OK, {@code false} otherwise
     */
    public boolean isValid();

    /**
     * Returns reason why validation method didn't end successfully.
     *
     * @return reason why validation method didn't end successfully
     */
    public String getError();

    /**
     * Returns command output.
     *
     * @return reason why validation method didn't end successfully
     */
    public String getOutput();

    /**
     * Returns short description for command.
     *
     * @return short description for command
     */
    public String getDescripiton();

    /**
     * Returns help for command.
     *
     * @return help for command
     */
    public String getHelp();

    /**
     * Returns command name, which is used for calling from console.
     *
     * @return command name
     */
    public String getCommandName();

    /**
     * Sets parameters passed to command.
     *
     * @param params parameters passed to command
     */
    public void setParameters(String params);
    
    /**
     * Sets additional command input.
     *
     * @param input parameters passed to command
     */
    public void setInput(String input);

    /**
     * Gets parameters passed to command.
     *
     * @return parameters passed to command
     */
    public String getParameters();

    /**
     * Runs command logic using parameters data, etc.
     * 
     * @return status, whether command is running or finished
     */
    public Status run();

    /**
     * Auto-complete logic for command parameters. Checks what was typed into
     * parameters so far and returns list of options..
     *
     * @return list of options what to add to auto-complete
     */
    public List<String> complete();

    /**
     * Some commands are hidden from listing to the user - they are used only
     * for scripting purposes such as "sleep".
     *
     * @return
     */
    public boolean isHidden();

    /**
     * Clears error variable.
     */
    public void clearError();
    
    /**
     * Clears output variable.
     */
    public void clearOutput();
    
}
