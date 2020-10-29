package com.caversoft.loader.exception;

/**
 * Thrown when structure loading failed for some reason.
 *
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 */
public class StructureLoaderException extends Exception {

    /**
     * Creates a new instance of the exception.
     */
    public StructureLoaderException() {
        // empty
    }

    /**
     * Creates a new instance of the exception with s specified detail message.
     *
     * @param message the detail message
     */
    public StructureLoaderException(String message) {
        super(message);
    }

    /**
     * Creates a new instance of the exception with a specified detail message
     * and cause.
     *
     * @param message the detail message
     * @param cause the cause
     */
    public StructureLoaderException(String message, Throwable cause) {
        super(message, cause);
    }
    
}
