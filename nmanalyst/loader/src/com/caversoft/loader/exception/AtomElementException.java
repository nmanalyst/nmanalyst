package com.caversoft.loader.exception;

/**
 * Thrown, when an atom with unknown element type is encountered while loading a
 * structure file.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class AtomElementException extends Exception {

    /**
     * Creates a new instance of
     * <code>UnknownAtomElementException</code> without detail message.
     */
    public AtomElementException() {
    }

    /**
     * Creates a new instance of
     * <code>UnknownAtomElementException</code> with specified detail message.
     *
     * @param msg the detail message
     */
    public AtomElementException(String msg) {
        super(msg);
    }

    /**
     * Creates a new instance of
     * <code>UnknownAtomElementException</code> with specified detail message
     * and cause.
     *
     * @param message the detail message
     * @param cause the cause
     */
    public AtomElementException(String message, Throwable cause) {
        super(message, cause);
    }
}
