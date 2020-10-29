package com.caversoft.loader.exception;

/**
 *
 * @author Lukas
 */
public class StructureExportException extends Exception {

    /**
     * Creates a new instance of the exception.
     */
    public StructureExportException() {
    }

    /**
     * Creates a new instance of the exception with s specified detail message.
     *
     * @param msg the detail message
     */
    public StructureExportException(String msg) {
        super(msg);
    }

    /**
     * Creates a new instance of the exception with a specified detail message
     * and cause.
     *
     * @param message the detail message
     * @param cause the cause
     */
    public StructureExportException(String message, Throwable cause) {
        super(message, cause);
    }
}
