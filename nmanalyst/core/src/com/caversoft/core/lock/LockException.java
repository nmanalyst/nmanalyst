package com.caversoft.core.lock;

/**
 * Trown when trying to access data owned by locked entity.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class LockException extends Exception {

    /**
     * Creates a new instance of the exception.
     */
    public LockException() {
    }

    /**
     * Creates a new instance of the exception with a specified detail message.
     *
     * @param msg the detail message
     */
    public LockException(String msg) {
        super(msg);
    }

    /**
     * Creates a new instance of the exception with a specified detail message
     * and cause.
     *
     * @param message the detail message
     * @param cause the cause
     */
    public LockException(String message, Throwable cause) {
        super(message, cause);
    }
}
