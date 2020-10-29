package com.caversoft.console.variables.types;

import com.caversoft.console.variables.AbstractVariable;
import com.caversoft.console.variables.Variable;

/**
 * Boolean variable.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class BooleanVariable extends AbstractVariable<Boolean> {
    
    public BooleanVariable(String name) {
        this(name, "", "");        
    }
    
    public BooleanVariable(String name, String description) {
        this(name, description, "");
    }
    
    public BooleanVariable(String name, String description, String hint) {
        super(name, Boolean.class, description, hint);
    }
    
    @Override
    public String print() {
        return print(this);
    }

    static String print(Variable<Boolean> variable) {
        return String.format("%s=%b", variable.getName(), variable.getValue());
    }
    
    @Override
    public void parseValue(String value) {
        this.value = parseBoolean(this, value);
    }
    
    static boolean parseBoolean(Variable<?> variable, String value) {
        return Boolean.parseBoolean(value);
    }
    
}
