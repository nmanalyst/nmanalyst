package com.caversoft.console.variables.types;

import com.caversoft.console.variables.AbstractVariable;
import com.caversoft.console.variables.Variable;
import com.caversoft.console.variables.exceptions.WrongValueException;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class StringVariable extends AbstractVariable<String> {

    public StringVariable(String name) {
        this(name, "", "");
    }

    public StringVariable(String name, String description) {
        this(name, description, "");
    }

    public StringVariable(String name, String description, String hint) {
        super(name, String.class, description, hint);
    }

    @Override
    public String print() {
        return print(this);
    }
    
    static String print(Variable<String> variable) {
        return String.format("%s=\"%s\"", variable.getName(), variable.getValue());
    }

    @Override
    public void parseValue(String value) throws WrongValueException {
        this.value = parseString(this, value);
    }
    
    static String parseString(Variable<?> variable, String value) {
        return value.trim();
    }
    
}
