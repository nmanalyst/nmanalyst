package com.caversoft.core.utilities.ftp;

/**
 * Thrown to indicate error when connecting to ftp server.
 */
public class FTPConnectException extends Exception {

    /**
     * Creates a new instance of the exception.
     */
    public FTPConnectException() {
    }

    /**
     * Creates a new instance of the exception with a specified detail message.
     *
     * @param msg the detail message
     */
    public FTPConnectException(String msg) {
        super(msg);
    }

    /**
     * Creates a new instance of the exception with a specified detail message
     * and cause.
     *
     * @param message the detail message
     * @param cause the cause
     */
    public FTPConnectException(String message, Throwable cause) {
        super(message, cause);
    }
}