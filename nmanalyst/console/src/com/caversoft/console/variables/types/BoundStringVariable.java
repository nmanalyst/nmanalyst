package com.caversoft.console.variables.types;

import com.caversoft.console.variables.BoundVariable;
import com.caversoft.console.variables.exceptions.WrongValueException;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class BoundStringVariable extends BoundVariable<String> {

    public BoundStringVariable(String name, Object bean, String property) {
        this(name, "", "", bean, property);
    }

    public BoundStringVariable(String name, String description, Object bean, String property) {
        this(name, description, "", bean, property);
    }

    public BoundStringVariable(String name, String description, String hint, Object bean, String property) {
        super(name, String.class, description, hint, bean, property);
    }

    @Override
    public String print() {
        return StringVariable.print(this);
    }
    
    @Override
    protected String parseValueImpl(String value) throws WrongValueException {
        return StringVariable.parseString(this, value);
    }
    
}
