package com.caversoft.core.utilities.ftp;

import java.io.IOException;
import java.io.InputStream;

/**
 * Interface implemented by ftp adapters.
 */
public interface FTPInterface {

    public enum Mode {

        ACTIVE,
        PASSIVE
    }

    public enum TransferType {

        ASCII,
        BINARY
    }

    /**
     * Connects to server.
     *
     * @param host address of server(IP or reachable domain)
     * @throws FTPConnectException if host is unreachable
     */
    void connect(String host) throws FTPConnectException;

    /**
     * Logins with provided name and password.
     *
     * @param name username
     * @param password plain text password
     * @throws FTPLoginException if can not login with used name, password
     * combination
     */
    void login(String name, String password) throws FTPLoginException;

    /**
     * Sets active or passive mode.
     *
     * @param mode mode of client to use
     */
    void setMode(Mode mode);

    /**
     * Sets ascii or binary file tranfer.
     *
     * @param type type of transfer
     * @throws IOException if transfer type is not supported
     */
    void setTransferType(TransferType type) throws IOException;

    /**
     * Changes working directory.
     *
     * @param dir new working directory
     * @throws IOException if directory does not exist
     */
    void chdir(String dir) throws IOException;

    /**
     * Returns file as stream.
     *
     * @param name name of the file
     * @throws IOException if file does not exist or stream error occured
     */
    InputStream getStream(String name) throws IOException;

    /**
     * Decompress GZip file and returns it as stream.
     *
     * @param name name of the file
     * @throws IOException if file does not exist or stream error occured
     * @throws FTPDecompressException if decompression error occured
     */
    InputStream getDecompressedStream(String name) throws IOException, FTPDecompressException;
}
