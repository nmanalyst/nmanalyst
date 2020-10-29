package com.caversoft.console.script;

import com.caversoft.console.command.Command;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class CaverScript {

    private List<Command> commands = new ArrayList<>();
    private List<String> parameters = new ArrayList<>();
    private File file = null;

    private CaverScriptErrorAction onErrorAction = CaverScriptErrorAction.TERMINATE;
    
    public CaverScript(File file) {
        this.file = file;
    }
    
    public void setErrorAction(CaverScriptErrorAction action) {
        this.onErrorAction = action;
    }
    
    public CaverScriptErrorAction getErrorAction() {
        return this.onErrorAction;
    }
    
    public void addCommand(Command command, String parameters) {
        this.commands.add(command);
        this.parameters.add(parameters);
    }

    public Command getCommand(int index) {
        return this.commands.get(index);
    }

    public String getParameters(int index) {
        return this.parameters.get(index);
    }

    public int getCommandsCount() {
        return this.commands.size();
    }

    public File getFile() {
        return this.file;
    }
}
