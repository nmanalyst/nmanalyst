package com.caversoft.loader.exception;

/**
 * Thrown when an unknown structure format was provided.
 * 
 * @author <a href="author06@nmanalyst.invalid">Adam Jurčík</a>
 * @since 2.1.0
 */
public class UnknownStructureFormatException extends StructureLoaderException {
    
    /**
     * Creates a new instance of the exception.
     */
    public UnknownStructureFormatException() {
        // empty
    }

    /**
     * Creates a new instance of the exception with s specified detail message.
     *
     * @param message the detail message
     */
    public UnknownStructureFormatException(String message) {
        super(message);
    }
    
}
