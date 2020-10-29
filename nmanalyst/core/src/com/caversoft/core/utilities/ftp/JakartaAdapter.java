package com.caversoft.core.utilities.ftp;

import java.io.IOException;
import java.io.InputStream;
import java.net.SocketException;
import java.util.zip.GZIPInputStream;
import org.apache.commons.net.ftp.FTP;

/**
 * Dispatches methods calling between user of FTPInterface class and Jakarta FTP
 * imeplemtation.
 */
public class JakartaAdapter implements FTPInterface {

    private org.apache.commons.net.ftp.FTPClient client;

    public JakartaAdapter(org.apache.commons.net.ftp.FTPClient client) {
        if (client == null) {
            throw new IllegalArgumentException("client");
        }
        this.client = client;
    }

    /**
     * Logins with provided name and password.
     *
     * @param name username
     * @param password plain text password
     * @throws FTPLoginException if cannot login with given name and password
     * combination
     */
    @Override
    public void login(String name, String password) throws FTPLoginException {
        if (name == null) {
            throw new IllegalArgumentException("name");
        }
        if (password == null) {
            throw new IllegalArgumentException("password");
        }
        try {
            client.login(name, password);
        } catch (IOException ex) {
            throw new FTPLoginException(name + ": " + password, ex);
        }
    }

    /**
     * Connects to server.
     *
     * @param host address of server(IP or reachable domain)
     * @throws FTPConnectException if host is unreachable
     */
    @Override
    public void connect(String host) throws FTPConnectException {
        if (host == null) {
            throw new IllegalArgumentException("host");
        }
        try {
            client.connect(host);
        } catch (SocketException ex) {
            throw new FTPConnectException(host, ex);
        } catch (IOException ex) {
            throw new FTPConnectException(host, ex);
        }
    }

    /**
     * Sets active or passive mode.
     *
     * @param mode mode of client to use
     */
    @Override
    public void setMode(Mode mode) {
        if (mode == Mode.ACTIVE) {
            client.enterLocalActiveMode();
        } else if (mode == Mode.PASSIVE) {
            client.enterLocalPassiveMode();
        }
    }

    /**
     * Sets ascii or binary file tranfer.
     *
     * @param type type of transfer
     * @throws IOException if transfer type is not supported
     */
    @Override
    public void setTransferType(TransferType type) throws IOException {
        if (type == TransferType.ASCII) {
            client.setFileType(FTP.ASCII_FILE_TYPE);
        } else if (type == TransferType.BINARY) {
            client.setFileType(FTP.BINARY_FILE_TYPE);
        }
    }

    /**
     * Changes working directory.
     *
     * @param dir new working directory
     * @throws IOException if directory does not exist
     */
    @Override
    public void chdir(String dir) throws IOException {
        if (dir == null) {
            throw new IllegalArgumentException("dir");
        }
        client.changeWorkingDirectory(dir);
    }

    /**
     * Returns file as a stream.
     *
     * @param name name of the file
     * @throws IOException if file does not exist or stream error occured
     */
    @Override
    public InputStream getStream(String name) throws IOException {
        if (name == null) {
            throw new IllegalArgumentException("dir");
        }
        return client.retrieveFileStream(name);
    }

    /**
     * Decompress GZip file and returns it as stream.
     *
     * @param name name of the file
     * @throws IOException if file does not exist or stream error occured
     * @throws FTPDecompressException if decompression error occured
     */
    @Override
    public InputStream getDecompressedStream(String name) throws IOException, FTPDecompressException {
        InputStream stream = getStream(name);
        if (stream == null) {
          return null;
        }
        try {
            return new GZIPInputStream(stream);
        } catch (IOException ex) {
            throw new FTPDecompressException(name, ex);
        }
    }
}
