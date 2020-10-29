package com.caversoft.console.command.embedded;

import com.caversoft.color.Color;
import com.caversoft.console.Console;
import com.caversoft.console.command.AbstractCommand;
import com.caversoft.console.command.Command;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.openide.util.Lookup;

/**
 * Command which searches for other choose specified in parameter and prints
 * its help message.
 *
 * @author Andrej Kuročenko <author13@nmanalyst.invalid>
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 * @atuhor Jan Byška <author01@nmanalyst.invalid>
 */
public class HelpCommand extends AbstractCommand {

    /**
     * Error returned when choose with given name was not found.
     */
    private static final String ERR_NOT_FOUND = "No help for such command";

    public HelpCommand() {
        command = "help";
        description = "Displays help for other commands.\n"
                + "If no parameter is provided the list of all available commands is printed.";
        syntax.append(false, "command", ".+").build();
        // examples
        addExample("help cd", "prints help for cd command");
    }

    @Override
    public String getDescripiton() {
        return "prints help";
    }

    @Override
    public boolean hasValidParameters() {
        Console cl = Lookup.getDefault().lookup(Console.class);
        if ((!parameters.isEmpty()) && (cl.getCommand(parameters) == null)) {
            setError(ERR_NOT_FOUND);
            return false;
        }
        clearError();
        return true;
    }

    @Override
    public void execute() {
        Console console = Lookup.getDefault().lookup(Console.class);
        
        String help = parameters.isEmpty() ? listCommands()
                : console.getCommand(parameters.trim()).getHelp();
        
        console.println(help, Color.BLUE);
    }

    @Override
    public List<String> complete() {
        Console cl = Lookup.getDefault().lookup(Console.class);
        List<String> result = new ArrayList<>();

        for (Command cmd : cl.getCommands()) {
            if (cmd.getCommandName().startsWith(parameters)) {
                result.add(cmd.getCommandName());
            }
        }

        return result;
    }

    private String listCommands() {
        Console console = Lookup.getDefault().lookup(Console.class);
        
        List<String> names = new ArrayList<>(console.getCommandNames());
        Collections.sort(names);

        // find longest name
        int maxLength = 0;
        for (String name : names) {
            maxLength = Math.max(maxLength, name.length());
        }
        
        StringBuilder sb = new StringBuilder();
        for (String name : names) {
            Command cmd = console.getCommand(name);
            if (!cmd.isHidden()) {
                String spaces = StringUtils.repeat(' ', maxLength - name.length() + 3);
                if (sb.length() > 0) {
                    sb.append("\n");
                }
                sb.append(" ").append(name).append(spaces).append(cmd.getDescripiton());
            }
        }
        
        return sb.toString();
    }
}
