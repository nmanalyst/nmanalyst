package com.caversoft.structure.exception;

/**
 * Thrown when currently loaded snapshot has different topology than the
 * structure, we are trying to add the snapshot to.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public class StructureInconsistenceException extends Exception {

    /**
     * Creates a new instance of the exception.
     */
    public StructureInconsistenceException() {
        // empty
    }

    /**
     * Creates a new instance of the exception with a specified detail message.
     *
     * @param msg the detail message
     */
    public StructureInconsistenceException(String msg) {
        super(msg);
    }

    /**
     * Creates a new instance of the exception with a specified detail message
     * and cause.
     *
     * @param message the detail message
     * @param cause the cause
     */
    public StructureInconsistenceException(String message, Throwable cause) {
        super(message, cause);
    }
    
}