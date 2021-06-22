package com.caversoft.loader.exception;

/**
 * Thrown when file with given ID doesn't exist on the remote server.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class StructureIdException extends Exception {

    /**
     * Creates a new instance of the exception.
     */
    public StructureIdException() {
    }

    /**
     * Creates a new instance of the exception with a specified detail message.
     *
     * @param msg the detail message
     */
    public StructureIdException(String msg) {
        super(msg);
    }

    /**
     * Creates a new instance of the exception with a specified detail message
     * and cause.
     *
     * @param message the detail message
     * @param cause the cause
     */
    public StructureIdException(String message, Throwable cause) {
        super(message, cause);
    }
}
