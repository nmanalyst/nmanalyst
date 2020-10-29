package com.caversoft.console.variables.types;

import com.caversoft.console.variables.AbstractVariable;
import com.caversoft.console.variables.Variable;
import com.caversoft.console.variables.exceptions.WrongValueException;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class IntegerVariable extends AbstractVariable<Integer> {

    public IntegerVariable(String name) {
        this(name, "", "");        
    }
    
    public IntegerVariable(String name, String description) {
        this(name, description, "");
    }
    
    public IntegerVariable(String name, String description, String hint) {
        super(name, Integer.class, description, hint);
    }
    
    @Override
    public String print() {
        return print(this);
    }

    static String print(Variable<Integer> variable) {
        return String.format("%s=%d", variable.getName(), variable.getValue());
    }
    
    @Override
    public void parseValue(String value) throws WrongValueException {
        this.value = parseInt(this, value);
    }
    
    static int parseInt(Variable<?> variable, String value) throws WrongValueException {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            throw new WrongValueException(variable, value);
        }
    }
    
}
