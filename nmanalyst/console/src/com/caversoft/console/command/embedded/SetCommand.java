package com.caversoft.console.command.embedded;

import com.caversoft.console.command.AbstractCommand;
import com.caversoft.console.variables.Variable;
import com.caversoft.console.variables.VariablesEngine;
import com.caversoft.console.variables.exceptions.MultipleVariablesFoundException;
import com.caversoft.console.variables.exceptions.VariableNotFoundException;
import com.caversoft.console.variables.exceptions.WrongValueException;
import org.openide.util.Lookup;

/**
 * Sets a variable.
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class SetCommand extends AbstractCommand {

    public SetCommand() {
        command = "set";
        description = "Sets a variable.";
        syntax.append(true, "variable name=value", "[a-zA-Z0-9._]+=.*").build();
        // examples
        addExample("set bg_color=[64, 64, 64]", "sets variable bg_color to [64, 64, 64]");
        addExample("set tunnels.probe_radius=0.7", "sets variable tunnels.probe_radius to 0.7");
    }
    
    @Override
    public String getDescripiton() {
        return "sets a variable";
    }

    @Override
    public void execute() {
        try {
            VariablesEngine engine = Lookup.getDefault().lookup(VariablesEngine.class);
            
            int equalsIdx = parameters.indexOf("=");
            String var = parameters.substring(0, equalsIdx);
            String value = parameters.substring(equalsIdx + 1);
            
            engine.parseVariableValue(var, value);
            
            Variable<?> variable = engine.getVariable(var);
            setOutput(variable.toString());
        } catch (VariableNotFoundException ex) {
            setError(String.format("Variable '%s' not found!", ex.getName()));
        } catch (WrongValueException ex) {
            setError(String.format("Value format error! '%s'", ex.getValue()));
        } catch (MultipleVariablesFoundException ex) {
            setError(String.format("Ambiguous variable name!\n'%s'!", ex.getNames()));
        }
    }

}
