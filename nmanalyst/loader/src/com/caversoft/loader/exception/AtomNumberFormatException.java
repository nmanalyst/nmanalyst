package com.caversoft.loader.exception;

/**
 * Thrown, when an atom ID number is in a wrong format (not a number).
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class AtomNumberFormatException extends Exception {

    /**
     * Creates a new instance of
     * <code>UnknownAtomNumberFormatException</code> without detail message.
     */
    public AtomNumberFormatException() {
    }

    /**
     * Creates a new instance of
     * <code>UnknownAtomNumberFormatException</code> with specified detail
     * message.
     *
     * @param msg the detail message
     */
    public AtomNumberFormatException(String msg) {
        super(msg);
    }

    /**
     * Creates a new instance of
     * <code>UnknownAtomNumberFormatException</code> with specified detail
     * message and cause.
     *
     * @param message the detail message
     * @param cause the cause
     */
    public AtomNumberFormatException(String message, Throwable cause) {
        super(message, cause);
    }
}
