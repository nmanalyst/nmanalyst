package com.caversoft.console.variables.types;

import com.caversoft.console.variables.BoundVariable;
import com.caversoft.console.variables.exceptions.WrongValueException;

/**
 * Boolean variable which can be bound.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class BoundBooleanVariable extends BoundVariable<Boolean> {
    
    public BoundBooleanVariable(String name, Object bean, String property) {
        this(name, "", "", bean, property);
    }

    public BoundBooleanVariable(String name, String description, Object bean, String property) {
        this(name, description, "", bean, property);
    }

    public BoundBooleanVariable(String name, String description, String hint, Object bean, String property) {
        super(name, Boolean.class, description, hint, bean, property);
    }
    
    @Override
    public String print() {
        return BooleanVariable.print(this);
    }

    @Override
    public Boolean parseValueImpl(String value) throws WrongValueException {
        return BooleanVariable.parseBoolean(this, value);
    }
    
}
