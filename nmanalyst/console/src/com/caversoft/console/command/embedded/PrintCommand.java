package com.caversoft.console.command.embedded;

import com.caversoft.console.command.AbstractCommand;
import com.caversoft.console.command.Syntax.RE;
import com.caversoft.console.variables.Variable;
import com.caversoft.console.variables.VariablesEngine;
import com.caversoft.console.variables.exceptions.MultipleVariablesFoundException;
import com.caversoft.console.variables.exceptions.VariableNotFoundException;
import org.openide.util.Lookup;

/**
 * Prints the currently set value of the variable specified in the input parameter.
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class PrintCommand extends AbstractCommand {
    
    public PrintCommand() {
        command = "print";
        description = "Prints the currently set value of the variable specified in the input parameter.";
        syntax.parameter(true, RE.VARIABLE).build();
        // examples
        addExample("print bg_color", "prints value of bg_color variable");
        addExample("print tunnels.probe_radius", "prints value of tunnels.probe_radius variable");
    }

    @Override
    public String getDescripiton() {
        return "prints the current value of a variable";
    }

    @Override
    public void execute() {
        try {
            VariablesEngine engine = Lookup.getDefault().lookup(VariablesEngine.class);

            Variable<?> var = engine.getVariable(parameters);

            output = var.print();
        } catch (VariableNotFoundException ex) {
            setError(String.format("Variable '%s' not found!", ex.getName()));
        } catch (MultipleVariablesFoundException ex) {
            setError(String.format("Ambiguous variable name!\n'%s'!", ex.getNames()));
        }
    }

}
