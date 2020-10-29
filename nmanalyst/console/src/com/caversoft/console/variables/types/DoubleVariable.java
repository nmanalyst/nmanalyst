package com.caversoft.console.variables.types;

import com.caversoft.console.variables.AbstractVariable;
import com.caversoft.console.variables.Variable;
import com.caversoft.console.variables.exceptions.WrongValueException;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class DoubleVariable extends AbstractVariable<Double> {

    public DoubleVariable(String name) {
        this(name, "", "");        
    }
    
    public DoubleVariable(String name, String description) {
        this(name, description, "");
    }
    
    public DoubleVariable(String name, String description, String hint) {
        super(name, Double.class, description, hint);
    }
    
    @Override
    public String print() {
        return print(this);
    }

    static String print(Variable<Double> variable) {
        return String.format("%s=%s", variable.getName(), variable.getValue().toString());
    }
    
    @Override
    public void parseValue(String value) throws WrongValueException {
        this.value = parseDouble(this, value);
    }
    
    static double parseDouble(Variable<?> variable, String value) throws WrongValueException {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException ex) {
            throw new WrongValueException(variable, value);
        }
    }
    
}
