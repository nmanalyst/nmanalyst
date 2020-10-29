package com.caversoft.loader.exception;

/**
 * Thrown when structure download failed.
 *
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 */
public class StructureDownloadException extends Exception {

    /**
     * Creates a new instance of the exception.
     */
    public StructureDownloadException() {
    }

    /**
     * Creates a new instance of the exception with a specified detail message.
     *
     * @param message the detail message
     */
    public StructureDownloadException(String message) {
        super(message);
    }

    /**
     * {@inheritDoc}
     */
    public StructureDownloadException(Throwable cause) {
        super(cause);
    }
    
    /**
     * Creates a new instance of the exception with a specified detail message
     * and cause.
     *
     * @param message the detail message
     * @param cause the cause
     */
    public StructureDownloadException(String message, Throwable cause) {
        super(message, cause);
    }
    
}