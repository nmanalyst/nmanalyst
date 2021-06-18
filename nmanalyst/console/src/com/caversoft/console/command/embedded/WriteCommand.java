package com.caversoft.console.command.embedded;

import com.caversoft.color.Color;
import com.caversoft.console.Console;
import com.caversoft.console.command.AbstractCommand;
import org.openide.util.Lookup;

/**
 * Writes a given text into console.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class WriteCommand extends AbstractCommand {

    public WriteCommand() {
        command = "write";
        description = "Writes a given text to console.";
        syntax.append(true, "some_text", ".+").build();
        // examples
        addExample("write Hello, Analyst!", "writes Hello, Analyst! to console");
    }

    @Override
    public String getDescripiton() {
        return "writes a given text to console";
    }

    @Override
    public void execute() {
        Console console = Lookup.getDefault().lookup(Console.class);
        console.println(parameters, Color.BLUE);
    }
    
}
