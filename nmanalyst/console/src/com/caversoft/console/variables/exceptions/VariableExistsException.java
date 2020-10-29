package com.caversoft.console.variables.exceptions;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class VariableExistsException extends Exception {
    
    private String variableName;
    
    public VariableExistsException(String variableName) {
        super(String.format("Variable '%s' already defined!", variableName));
        this.variableName = variableName;
    }
    
    public String getVariableName() {
        return variableName;
    }
    
}
