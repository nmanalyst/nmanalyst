package com.caversoft.console.variables.types;

import com.caversoft.console.variables.AbstractVariable;
import com.caversoft.console.variables.exceptions.WrongValueException;
import java.util.Arrays;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class IntArrayVariable extends AbstractVariable<int[]> {

    public IntArrayVariable(String name) {
        super(name, int[].class);
    }

    public IntArrayVariable(String name, String description) {
        super(name, int[].class, description);
    }

    public IntArrayVariable(String name, String description, String hint) {
        super(name, int[].class, description, hint);
    }
    
    @Override
    public String print() {
        StringBuilder sb = new StringBuilder("=");
        for (int i : value) {
            if (sb.length() > 1) {
                sb.append(" ");
            }
            sb.append(i);
        }
        return sb.insert(0, name).toString();
    }
    
    @Override
    public void parseValue(String value) throws WrongValueException {
        value = value.trim();
        if (!value.isEmpty()) {
            this.value = Arrays.stream(value.split(" ")).mapToInt(Integer::parseInt).toArray();
        } else {
            this.value = new int[0];
        }
    }
    
}
