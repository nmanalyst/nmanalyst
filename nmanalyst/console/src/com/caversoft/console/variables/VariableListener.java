package com.caversoft.console.variables;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public interface VariableListener {
    
    void variableChanged(Variable<?> variable);
    
    void variableUpdateRequest(Variable<?> variable);
    
}
