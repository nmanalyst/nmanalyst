package com.caversoft.console.variables.exceptions;

import com.caversoft.core.utilities.strings.StringUtilities;
import java.util.List;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class MultipleVariablesFoundException extends Exception {
    
    private List<String> variableNames;
    
    public MultipleVariablesFoundException(List<String> variableNames) {
        super(String.format("Variable '%s' not found!", StringUtilities.concat("\n", variableNames)));
        this.variableNames = variableNames;
    }
    
    public List<String> getNames() {
        return variableNames;
    }
    
}
