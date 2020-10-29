package com.caversoft.console.variables.exceptions;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class VariableNotFoundException extends Exception {
    
    private String name;
    private Class<?> type;
    
    public VariableNotFoundException(String name) {
        super(String.format("Variable '%s' not found!", name));
        this.name = name;
    }
    
    public VariableNotFoundException(String name, Class<?> type) {
        super(String.format("Variable '%s' of type '%s' not found!", name, type.getName()));
        this.name = name;
        this.type = type;
    }
    
    public String getName() {
        return name;
    }

    public Class<?> getType() {
        return type;
    }
    
}
