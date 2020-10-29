package com.caversoft.console.variables;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class VariablesList {
    
    public static final String BACKGROUND_COLOR = "bg_color";
   
    public static final String CURRENT_DIRECTORY = "dir";
    
    public static final String NAMESPACE_SEPARATOR = ".";
    
    public static String getFullName(String namespace, String variable) {
        return namespace + NAMESPACE_SEPARATOR + variable;
    }
    
}
