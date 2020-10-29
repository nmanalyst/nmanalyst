package com.caversoft.console.variables.types;

import com.caversoft.console.variables.BoundVariable;
import com.caversoft.console.variables.exceptions.WrongValueException;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class BoundIntegerVariable extends BoundVariable<Integer> {
    
    public BoundIntegerVariable(String name, Object bean, String property) {
        this(name, "", "", bean, property);
    }

    public BoundIntegerVariable(String name, String description, Object bean, String property) {
        this(name, description, "", bean, property);
    }

    public BoundIntegerVariable(String name, String description, String hint, Object bean, String property) {
        super(name, Integer.class, description, hint, bean, property);
    }
    
    @Override
    public String print() {
        return IntegerVariable.print(this);
    }

    @Override
    public Integer parseValueImpl(String value) throws WrongValueException {
        return IntegerVariable.parseInt(this, value);
    }
    
}
