package com.caversoft.console.variables;

import com.caversoft.console.variables.exceptions.MultipleVariablesFoundException;
import com.caversoft.console.variables.exceptions.VariableNotFoundException;
import com.caversoft.console.variables.exceptions.WrongValueException;
import java.util.ArrayList;
import java.util.List;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class VariableUtils {
    
    private static VariablesEngine ve = Lookup.getDefault().lookup(VariablesEngine.class);
    
    /**
     * Gets names of specified variables.
     * 
     * @param variables
     * @return 
     */
    public static List<String> getVariableNames(List<Variable<?>> variables) {
        List<String> names = new ArrayList<>();
        
        for (Variable<?> var : variables) {
            names.add(var.getName());
        }
        
        return names;
    }
    
    /**
     * Gets variable value if types match, otherwise returns the specified
     * default.
     * 
     * @param variable
     * @param defaultValue
     * @return 
     */
    @SuppressWarnings("unchecked")
    public static <T> T getValueOrDefault(Variable<?> variable, T defaultValue) {
        if (defaultValue.getClass().isAssignableFrom(variable.getType())) {
            return (T) variable.getValue();
        }
        // types do not match
        return defaultValue;
    }
    
    /**
     * Sets variable value if types match. {@code true} is returned if the value
     * was set, {@code false} otherwise.
     * 
     * @param variable
     * @param value
     * @return 
     */
    public static <T> boolean trySetValue(Variable<T> variable, T value) {
        try {
            ve.setVariableValue(variable, value);
            return true;
        } catch (WrongValueException ex) {
            return false;
        }
    }
    
    public static <T> boolean trySetValue(String variable, T value) {
        try {
            ve.setVariableValue(variable, value);
            return true;
        } catch (VariableNotFoundException | MultipleVariablesFoundException | WrongValueException ex) {
            return false;
        }
    }
    
}
