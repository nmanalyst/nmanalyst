package com.caversoft.console.variables.types;

import com.caversoft.console.variables.AbstractVariable;
import com.caversoft.console.variables.exceptions.WrongValueException;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class StringArrayVariable extends AbstractVariable<String[]> {

    public StringArrayVariable(String name) {
        super(name, String[].class);
    }

    public StringArrayVariable(String name, String description) {
        super(name, String[].class, description);
    }

    public StringArrayVariable(String name, String description, String hint) {
        super(name, String[].class, description, hint);
    }
    
    @Override
    public String print() {
        StringBuilder sb = new StringBuilder("=");
        for (String s : value) {
            if (sb.length() > 1) {
                sb.append(" ");
            }
            sb.append(s);
        }
        return sb.insert(0, name).toString();
    }
    
    @Override
    public void parseValue(String value) throws WrongValueException {
        value = value.trim();
        if (!value.isEmpty()) {
            this.value = value.split(" ");
        } else {
            this.value = new String[0];
        }
    }
    
}
