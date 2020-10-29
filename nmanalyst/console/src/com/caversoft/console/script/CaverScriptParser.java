package com.caversoft.console.script;

import com.caversoft.console.Console;
import com.caversoft.console.command.Command;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.Map;
import java.util.Map.Entry;
import java.util.TreeMap;
import org.openide.util.Lookup;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class CaverScriptParser {

    private static Console console = Lookup.getDefault().lookup(Console.class);
    private static final String ON_ERROR = "onerror";

    public static CaverScript parse(File file) throws CaverScriptParsingException, Exception {

        CaverScript cs = new CaverScript(file);
        String line;

        Map<String, String> variables = new TreeMap<>();

        // parse script parameters and variables -- TODO this not preserve script order
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {

            int lineCounter = 0;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("$") && line.contains("=")) {
                    String var = line.substring(0, line.indexOf("="));
                    String value = line.substring(line.indexOf("=") + 1);

                    if (var.toLowerCase().equals(ON_ERROR)) {
                        cs.setErrorAction(parseErrorAction(var));
                    } else if (variables.containsKey(var)) {
                        throw new CaverScriptParsingException(lineCounter + ": Multiple definition of '" + var + "' found!");
                    } else {
                        variables.put(var, value);
                    }
                }

                lineCounter++;
            }
        } catch (Exception ex) {
            throw ex;
        }

        // parse commands
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("//") || line.startsWith("#") || line.isEmpty()) {
                    continue;
                }

                if (line.contains("$")) {
                    line = replaceVariables(line, variables);
                }

                Command cmd = parseLine(line);
                if (cmd != null) {
                    // cmd.getParameters() = hack for multiple use of the same command
                    cs.addCommand(cmd, cmd.getParameters());
                }
            }
        } catch (CaverScriptParsingException ex) {
            throw ex;
        } catch (FileNotFoundException ex) {
            throw new CaverScriptParsingException(ex.getMessage());
        } catch (IOException ex) {
            throw new CaverScriptParsingException(ex.getMessage());
        }

        return cs;
    }

    private static CaverScriptErrorAction parseErrorAction(String value) {
        switch (value.toLowerCase()) {
            case "terminate":
            default:
                return CaverScriptErrorAction.TERMINATE;
            case "exit":
                return CaverScriptErrorAction.EXIT;
            case "skip":
                return CaverScriptErrorAction.SKIP;
        }
    }

    private static String replaceVariables(String line, Map<String, String> variables) {
        for (Entry<String, String> value : variables.entrySet()) {
            line = line.replace(value.getKey(), value.getValue());
        }

        return line;
    }

    private static Command parseLine(String line) throws CaverScriptParsingException {
        if (line.length() < 3) { // minimal lenght of a command
            return null;
        }

        String cmd;
        String parameters = null;

        try {
            if (line.contains(" ")) {
                cmd = line.substring(0, line.indexOf(" "));
                parameters = line.substring(line.indexOf(" ") + 1);
            } else {
                cmd = line;
            }

            Command command = console.getCommand(cmd);

            if (command == null) {
                throw new CaverScriptParsingException(String.format("Parameter '%s' not known!", cmd));
            }

            command.setParameters(parameters);

            return command;
        } catch (Exception ex) {
            throw new CaverScriptParsingException(ex.getMessage());
        }
    }
}
