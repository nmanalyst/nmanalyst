package com.caversoft.console.command.embedded;

import com.caversoft.configuration.Configuration;
import com.caversoft.console.Console;
import com.caversoft.console.command.AbstractCommand;
import com.caversoft.console.command.CommandHelper;
import com.caversoft.console.command.Syntax.RE;
import com.caversoft.console.variables.VariablesEngine;
import com.caversoft.console.variables.VariablesList;
import com.caversoft.console.variables.types.StringVariable;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.openide.util.Lookup;

/**
 * Changes working directory of the console to directory specified by parameter.
 * If no parameter is specified, then directory is changed to user's home
 * directory.
 *
 * @author Andrej Kuročenko <author13@nmanalyst.invalid>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ChangeDirectoryCommand extends AbstractCommand {

    /**
     * Error returned when specified directory does not exist.
     */
    private final String ERR_NOT_FOUND = "No such directory";
    /**
     * Error returned when specified file is not directory.
     */
    private final String ERR_NOT_DIR = "Not a directory";

    public ChangeDirectoryCommand() {
        command = "cd";
        description = "Changes the working directory to the directory specified by the input parameter.\n"
                + "If no parameter is specified, the working directory is changed to the user's CAVER home directory.";
        syntax.parameter(false, RE.PATH).build();
        // examples
        addExample("cd ..", "navigates to parent directory");
        addExample("cd caver3", "navigates to caver3 directory");
        addExample("cd ~/caver", "navigates to CAVER home on Linux, Mac");
        addExample("cd C:\\Users\\(user)\\caver", "navigates to CAVER home on Windows");
    }

    @Override
    public String getDescripiton() {
        return "changes working directory";
    }

    @Override
    public boolean hasValidParameters() {
        // remove quotes from "/path/to" or "C:\path\to"
        String path = parameters.replace("\"", "").trim();

        File file = CommandHelper.createFile(path);
        if (!file.exists()) {
            error = ERR_NOT_FOUND + ": " + file;
            return false;
        }
        if (!file.isDirectory()) {
            error = ERR_NOT_DIR + ": " + file;
            return false;
        }
        error = "";
        return true;
    }

    @Override
    public void execute() throws Exception {
        // remove quotes
        String path = parameters.replace("\"", "").trim();

        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        File file = CommandHelper.createFile(path.isEmpty() ? ((String) configuration.getParameter("CAVER_HOME_DIR")) : path);
        try {
            Console console = Lookup.getDefault().lookup(Console.class);
            console.setWorkingDir(file.getCanonicalPath());

            VariablesEngine engine = Lookup.getDefault().lookup(VariablesEngine.class);
            ((StringVariable) (engine.getVariable(VariablesList.CURRENT_DIRECTORY))).setValue(file.getCanonicalPath());
        } catch (IOException ex) {
            setError("Path does not exists: " + file);
        }
    }

    @Override
    public List<String> complete() {
        List<String> result = new ArrayList<>();
        File file = CommandHelper.createFile(parameters);
        if (file.exists() && file.isDirectory()) {
            for (File f : file.listFiles()) {
                if (f.isDirectory()) {
                    result.add('"'+f.getName()+'"');
                }
            }
        } else if (!file.exists() && file.getParentFile().exists()) {
            for (File f : file.getParentFile().listFiles()) {
                if (f.getName().startsWith(file.getName()) && f.isDirectory()) {
                    result.add('"'+f.getName()+'"');
                }
            }
        }

        return result;
    }
    
}
