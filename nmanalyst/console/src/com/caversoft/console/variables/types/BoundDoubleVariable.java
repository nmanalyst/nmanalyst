package com.caversoft.console.variables.types;

import com.caversoft.console.variables.BoundVariable;
import com.caversoft.console.variables.exceptions.WrongValueException;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class BoundDoubleVariable extends BoundVariable<Double> {

    public BoundDoubleVariable(String name, Object bean, String property) {
        this(name, "", "", bean, property);
    }

    public BoundDoubleVariable(String name, String description, Object bean, String property) {
        this(name, description, "", bean, property);
    }

    public BoundDoubleVariable(String name, String description, String hint, Object bean, String property) {
        super(name, Double.class, description, hint, bean, property);
    }
    
    @Override
    public String print() {
        return DoubleVariable.print(this);
    }

    @Override
    public Double parseValueImpl(String value) throws WrongValueException {
        return DoubleVariable.parseDouble(this, value);
    }
    
}
