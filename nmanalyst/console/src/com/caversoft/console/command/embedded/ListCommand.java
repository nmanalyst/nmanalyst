package com.caversoft.console.command.embedded;

import com.caversoft.console.command.AbstractCommand;
import com.caversoft.console.variables.VariablesEngine;
import com.caversoft.console.variables.exceptions.MultipleVariablesFoundException;
import com.caversoft.console.variables.exceptions.NamespaceNotExistsException;
import com.caversoft.console.variables.exceptions.VariableNotFoundException;
import java.util.Set;
import org.openide.util.Lookup;

/**
 * Sets a variable.
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ListCommand extends AbstractCommand {

    public ListCommand() {
        command = "list";
        description = "Lists all available variables of CAVER Analyst, which are modifiable by the user.";
        syntax.build();
        // examples
        addExample("list", "lists CAVER Analyst variables");
    }

    @Override
    public String getDescripiton() {
        return "lists all available CAVER Analyst's variables";
    }

    @Override
    public void execute() {
        try {
            VariablesEngine engine = Lookup.getDefault().lookup(VariablesEngine.class);

            if (parameters.isEmpty() || parameters.equals("variables")) {
                StringBuilder sb = new StringBuilder();

                for (String var : engine.getAllVariables()) {
                    if (sb.length() > 0) {
                        sb.append("\n");
                    }
                    sb.append(var).append(" - ").append(engine.getVariable(var).getDescription());
                }
                
                setOutput(sb.toString());
            } else { // namespace was given
                StringBuilder sb = new StringBuilder();

                Set<String> variables = engine.getAllVariablesInNamespace(parameters);
                for (String var : variables) {
                    if (sb.length() > 0) {
                        sb.append("\n");
                    }
                    sb.append(var).append(" - ").append(engine.getVariable(var).getDescription()).append("\n");
                }
                
                setOutput(sb.toString());
            }
        } catch (VariableNotFoundException ex) {
            setError(String.format("Variable '%s' not found", ex.getName()));
        } catch (MultipleVariablesFoundException ex) {
            setError(String.format("Ambiguous variable name '%s'", ex.getNames()));
        } catch (NamespaceNotExistsException ex) {
            setError(String.format("Namespace '%s' does not exist", ex.getNamespace()));
        }
    }

}
