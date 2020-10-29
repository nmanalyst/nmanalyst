package com.caversoft.core.utilities.ftp;

/**
 * Thrown to indicate error when decompressing stream.
 */
public class FTPDecompressException extends Exception {

    /**
     * Creates a new instance of the exception.
     */
    public FTPDecompressException() {
    }

    /**
     * Creates a new instance of the exception with a specified detail message.
     *
     * @param msg the detail message
     */
    public FTPDecompressException(String msg) {
        super(msg);
    }

    /**
     * Creates a new instance of the exception with a specified detail message
     * and cause.
     *
     * @param message the detail message
     * @param cause the cause
     */
    public FTPDecompressException(String message, Throwable cause) {
        super(message, cause);
    }
}