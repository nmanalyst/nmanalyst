package com.caversoft.console.variables.exceptions;

import com.caversoft.console.variables.Variable;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class WrongValueException extends Exception {
    
    private String value;
    
    public WrongValueException(Variable<?> variable, String value) {
        super(String.format("Variable '%s' has wrong value!\n%s", variable.getName(), variable.getHint()));
        this.value = value;
    }
    
    public String getValue() {
        return value;
    }
    
}
