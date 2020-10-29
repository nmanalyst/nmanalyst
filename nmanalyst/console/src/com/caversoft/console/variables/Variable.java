package com.caversoft.console.variables;

import com.caversoft.console.variables.exceptions.WrongValueException;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public interface Variable<T> {
    
    String getName();
    
    Class<T> getType();
    
    T getValue();
    
    void setValue(T value);
    
    void parseValue(String value) throws WrongValueException; 
    
    String print();
    
    String getDescription();
    
    void setDescription(String desc);
    
    String getHint();
    
    void setHint(String hint);
    
}
