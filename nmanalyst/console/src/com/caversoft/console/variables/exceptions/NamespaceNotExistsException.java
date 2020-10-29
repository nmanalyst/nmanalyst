package com.caversoft.console.variables.exceptions;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class NamespaceNotExistsException extends Exception {
    
    private String namespace;
    
    public NamespaceNotExistsException(String namespace) {
        super(String.format("Namespace '%s' does not exist!", namespace));
        this.namespace = namespace;
    }
    
    public String getNamespace() {
        return namespace;
    }
    
}
