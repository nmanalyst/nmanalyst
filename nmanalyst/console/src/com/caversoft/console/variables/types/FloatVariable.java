package com.caversoft.console.variables.types;

import com.caversoft.console.variables.AbstractVariable;
import com.caversoft.console.variables.exceptions.WrongValueException;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class FloatVariable extends AbstractVariable<Float> {

    public FloatVariable(String name) {
        this(name, "", "");        
    }
    
    public FloatVariable(String name, String description) {
        this(name, description, "");
    }
    
    public FloatVariable(String name, String description, String hint) {
        super(name, Float.class, description, hint);
    }
    
    @Override
    public String print() {
        return String.format("%s=%.2f", name, value);
    }

    @Override
    public void parseValue(String value) throws WrongValueException {
        try {
            this.value = Float.parseFloat(value);
        } catch (NumberFormatException ex) {
            throw new WrongValueException(this, value);
        }
    }
    
}
