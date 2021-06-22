package com.caversoft.console.command.embedded;

import com.caversoft.console.command.AbstractCommand;
import com.caversoft.console.command.CommandHelper;
import com.caversoft.console.command.Syntax.RE;
import com.caversoft.console.script.CaverScript;
import com.caversoft.console.script.CaverScriptParser;
import com.caversoft.console.script.CaverScriptParsingException;
import com.caversoft.console.script.CaverScriptProcessor;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Runs a command script.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public class RunCommand extends AbstractCommand {

    public RunCommand() {
        command = "run";
        description = "Runs a command script (a file with .cas extension).";
        syntax.parameter(true, RE.PATH).build();
        // examples
        addExample("run demo.cas", "runs script demo.cas");
    }

    @Override
    public String getDescripiton() {
        return "runs a command script";
    }

    @Override
    public boolean hasValidParameters() {
        if (!isValidPath(parameters)) {
            error = CommandHelper.ERROR_FILE_NOT_FOUND;
            return false;
        }
        return true;
    }

    /**
     * Checks if there exists a file for given path.
     *
     * @param path path to file
     * @return true if the path to file is valid, false otherwise
     */
    private boolean isValidPath(String path) {
        path = path.replace("\"", "");
        File file = CommandHelper.createFile(path);
        if (!file.exists() || file.isDirectory()) {
            return false;
        }
        return true;
    }

    @Override
    public List<String> complete() {
        //split parameters to individual paths
        String path = parameters.replace("\"", "").trim();
        List<String> result = new ArrayList<>();

        File file = CommandHelper.createFile(path);
        if (file.exists() && file.isDirectory()) {
            for (File f : file.listFiles()) {
                result.add(f.getName());
            }
        } else if (file.getParentFile().exists()) {
            for (File f : file.getParentFile().listFiles()) {
                if (file.exists()) {
                    //list all files in same directory if last file in parameters exists
                    result.add(f.getName());
                } else if (f.getName().startsWith(file.getName())) {
                    result.add(f.getName());
                }
            }
        }

        return result;
    }

    @Override
    public void execute() {
        String path = parameters.replace("\"", "").trim();
        File sourceFile;
        sourceFile = CommandHelper.createFile(path);

        try {
            CaverScript cs = CaverScriptParser.parse(sourceFile);
            CaverScriptProcessor.runScript(cs);
        } catch (CaverScriptParsingException ex) {
            setError("Could not parse script. See application log");
            log.error("Error executing " + command, ex);
        } catch (Exception ex) {
            setError("Script execution failed. See application log");
            log.error("Error executing " + command, ex);
        }
    }
    
}
