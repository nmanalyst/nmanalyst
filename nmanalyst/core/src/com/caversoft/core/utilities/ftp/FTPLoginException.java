package com.caversoft.core.utilities.ftp;

/**
 * Thrown to indicate error when login to ftp server.
 */
public class FTPLoginException extends Exception {

    /**
     * Creates a new instance of the exception.
     */
    public FTPLoginException() {
    }

    /**
     * Creates a new instance of the exception with a specified detail message.
     *
     * @param msg the detail message
     */
    public FTPLoginException(String msg) {
        super(msg);
    }

    /**
     * Creates a new instance of the exception with a specified detail message
     * and cause.
     *
     * @param message the detail message
     * @param cause the cause
     */
    public FTPLoginException(String message, Throwable cause) {
        super(message, cause);
    }
}