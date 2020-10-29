package com.caversoft.core.utilities.ftp;

import com.caversoft.core.utilities.ftp.FTPInterface.Mode;
import com.caversoft.core.utilities.ftp.FTPInterface.TransferType;
import java.io.IOException;
import java.io.InputStream;

/**
 * Represents Facade implementation of FTP client. In creation process, user
 * selects desired FTP client, and later then every ftp request is dispatched to
 * this ftp client instance.
 */
public class FTPClient {

    /**
     * Lists all implemented ftp clients. DEFAULT represents ftp client selected
     * internally by FTPClient class.
     */
    public enum Implementation {

        JAKARTA,
        DEFAULT
    }
    private FTPInterface ftp;

    /**
     * Creates instance of FTPClient class and select desired ftp client
     * implementation.
     *
     * @param impl desired implemenation
     */
    public FTPClient(Implementation impl) {
        switch (impl) {
            case DEFAULT:
            case JAKARTA:
                ftp = new JakartaAdapter(new org.apache.commons.net.ftp.FTPClient());
                break;
        }
    }

    /**
     * Connects to server.
     *
     * @param host address of server(IP or reachable domain)
     * @throws FTPConnectException if host is unreachable
     */
    public void connect(String host) throws FTPConnectException {
        ftp.connect(host);
    }

    /**
     * Logins with given name and password.
     *
     * @param name username
     * @param password plain text password
     * @throws FTPLoginException if can not login with used name, password
     * combination
     */
    public void login(String name, String password) throws FTPLoginException {
        ftp.login(name, password);
    }

    /**
     * Sets active or passive mode.
     *
     * @param mode mode of client to use
     */
    public void setMode(Mode mode) {
        ftp.setMode(mode);
    }

    /**
     * Sets ascii or binary file tranfer
     *
     * @param type type of transfer
     * @throws IOException if transfer type is not supported
     */
    public void setTransferType(TransferType type) throws IOException {
        ftp.setTransferType(type);
    }

    /**
     * Changes working directory.
     *
     * @param dir new working directory
     * @throws IOException if directory does not exist
     */
    public void chdir(String dir) throws IOException {
        ftp.chdir(dir);
    }

    /**
     * Returns file as stream.
     *
     * @param name name of the file
     * @throws IOException if file does not exist or stream error occured
     */
    public InputStream getStream(String name) throws IOException {
        return ftp.getStream(name);
    }

    /**
     * Decompress GZip file and returns it as stream.
     *
     * @param name name of the file
     * @throws IOException if file does not exist or stream error occured
     * @throws FTPDecompressException if decompression error occured
     */
    public InputStream getDecompressedStream(String name) throws IOException, FTPDecompressException {
        return ftp.getDecompressedStream(name);
    }
}
