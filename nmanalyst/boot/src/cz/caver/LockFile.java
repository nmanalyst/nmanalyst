package cz.caver;

import java.io.Closeable;
import java.io.DataInput;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.InetAddress;
import java.net.Socket;
import java.net.UnknownHostException;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.util.Arrays;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Copied and modified from {@code org.netbeans.CLIHandler}.
 * 
 * @author <a href="author06@nmanalyst.invalid">Adam Jurèík</a>
 */
public class LockFile {
    
    /** lenght of the key used for connecting */
    private static final int KEY_LENGTH = 10;
    private static final byte[] VERSION = {
        'N', 'B', 'C', 'L', 'I', 0, 0, 0, 0, 1
    };
    /** ok reply */
    private static final int REPLY_OK = 1;
    /** sends exit code */
    private static final int REPLY_EXIT = 2;
    /** fail reply */
    private static final int REPLY_FAIL = 0;
    /** the server is active, but cannot compute the value now */
    private static final int REPLY_DELAY = 3;
    
    /** request to read from input stream */
    private static final int REPLY_READ = 10;
    /** request to write */
    private static final int REPLY_WRITE = 11;
    /** request to find out how much data is available */
    private static final int REPLY_AVAILABLE = 12;
    /** request to write to stderr */
    private static final int REPLY_ERROR = 13;
    /** returns version of the protocol */
    private static final int REPLY_VERSION = 14;
    
    private static Logger log = Logger.getLogger(LockFile.class.getName());
    
    public static boolean isValid(File lockFile, File userDir) {
        for (int i = 0; i < 5; i++) {
            // try few times to succeed
            RandomAccessFile raf = null;
            FileLock lock = null;
            try {
                if (lockFile.isFile()) {
                    if (!lockFile.canWrite()) {
                        return true;
                    }
                    raf = new RandomAccessFile(lockFile, "rw");
                    lock = tryLock(raf);
                    if (log.isLoggable(Level.FINER)) {
                        log.log(Level.FINER, "tryLock on {0} result: {1}", new Object[] { lockFile, lock });
                    }
                    if (lock != null && lock.isValid()) {
                        // not locked by anyone,
                        try {
                            lock.release();
                        } catch (IOException ex) {
                            ex.printStackTrace();
                        }
                        return false;
                    }
                    throw new IOException("EXISTS");
                }
                
                return false;
            } catch (IOException ex) {
                if (!"EXISTS".equals(ex.getMessage())) {
                    ex.printStackTrace();
                }
                // already exists, try to read
                byte[] key = null;
                byte[] serverAddress = null;
                int port = -1;
                DataInput is = null;
                try {
                    if (log.isLoggable(Level.FINER)) {
                        log.log(Level.FINER, "Reading lock file {0}", lockFile);
                    }
                    is = raf;
                    port = is.readInt();
                    key = new byte[KEY_LENGTH];
                    is.readFully(key);
                    byte[] x = new byte[4];
                    is.readFully(x);
                    serverAddress = x;
                } catch (EOFException eof) {
                    // not yet fully written down
                    if (port != -1) {
                        try {
                            try {
                                Socket socket = new Socket(localHostAddress(), port);
                                socket.close();
                            } catch (Exception ex3) {
                                // socket is not open, remove the file and try once more
                                lockFile.delete();
                                continue;
                            }
                            // just wait a while
                            Thread.sleep(2000);
                        } catch (InterruptedException inter) {
                            inter.printStackTrace();
                        }
                        continue;
                    }
                } catch (IOException ex2) {
                    // ok, try to read it once more
                } finally {
                    if (is instanceof Closeable) {
                        try {
                            ((Closeable)is).close();
                        } catch (IOException ex3) {
                            // ignore here
                        }
                    }
                }
                
                if (key != null && port != -1) {
                    int version = -1;
                    RESTART: for (;;) try {
                        // ok, try to connect
                        Socket socket = new Socket(localHostAddress(), port);
                        // wait max of 1s for reply
                        socket.setSoTimeout(5000);
                        DataOutputStream os = new DataOutputStream(socket.getOutputStream());
                        if (version == -1) {
                            os.write(VERSION);
                        } else {
                            os.write(key);
                        }
                        assert VERSION.length == key.length;
                        os.flush();
                        
                        DataInputStream replyStream = new DataInputStream(socket.getInputStream());
                        
                        COMMUNICATION: for (;;) {
                            int reply = replyStream.read();
                            //System.err.println("reply=" + reply);
                            
                            switch (reply) {
                                case REPLY_VERSION:
                                    version = replyStream.readInt();
                                    os.write(key);
                                    os.flush();
                                    break;
                                case REPLY_FAIL:
                                    if (version == -1) {
                                        os.close();
                                        replyStream.close();
                                        socket.close();
                                        version = 0;
                                        continue RESTART;
                                    }
                                    break COMMUNICATION;
                                case REPLY_OK:
                                    // CLIServer expects arguments
                                    // write uknown option, fail intentionally
                                    os.writeInt(2);
                                    os.writeUTF("--uknown-option");
                                    os.writeUTF("-");
                                    os.writeUTF(userDir.toString());
                                    os.flush();
                                case REPLY_EXIT:
                                    // ignore exit code, we know we failed
                                    return true;
                                case REPLY_ERROR:
                                    // expected error due to --unknown-option
                                    int howMuch = replyStream.readInt();
                                    byte[] outputArr = new byte[howMuch];
                                    replyStream.read(outputArr, 0, howMuch);
                                    break;
                                case REPLY_DELAY:
                                    // ok, try once more
                                    break;
                                case -1:
                                    // EOF. Why does this happen?
                                    break COMMUNICATION;
                                default:
                                    assert false : reply;
                            }
                        }
                        
                        // connection ok, butlockFile secret key not recognized
                        // delete the lock file
                        break RESTART;
                    } catch (java.net.SocketTimeoutException ex2) {
                        // connection failed, the port is dead
                        break RESTART;
                    } catch (java.net.ConnectException ex2) {
                        // connection failed, the port is dead
                        break RESTART;
                    } catch (IOException ex2) {
                        // some strange exception
                        ex2.printStackTrace();
                        break RESTART;
                    }
                    
                    boolean isSameHost = true;
                    if (serverAddress != null) {
                        try {
                            isSameHost = Arrays.equals(InetAddress.getLocalHost().getAddress(), serverAddress);
                        } catch (UnknownHostException ex5) {
                            // ok, we will not try to connect
                        }
                    }
                    
                    if (lock == null) {
                        // process exists (we cannot lock the file), but does not respond
                        return true;
                    }
                    
                    if (isSameHost) {
                        // remove the file and try once more
                        lockFile.delete();
                    } else {
                        return true;
                    }
                }
            }
            
            try {
                Thread.sleep((long) (Math.random() * 1000.0));
            } catch (InterruptedException ex) {
                // means nothing
            }
        }
        
        return true;
    }
    
    private static FileLock tryLock(RandomAccessFile raf) throws IOException {
        try {
            return raf.getChannel().tryLock(333L, 1L, false);
        } catch (OverlappingFileLockException ex) {
            log.log(Level.INFO, "tryLock fails in the same VM", ex);
            // happens in CLIHandlerTest as it simulates running multiple
            // instances of the application in the same VM
            return null;
        }
    }
    
    /** Enhanced search for localhost address that works also behind VPN
     */
    private static InetAddress localHostAddress() throws IOException {
        java.net.NetworkInterface net = java.net.NetworkInterface.getByName ("lo");
        if (net == null || !net.getInetAddresses().hasMoreElements()) {
            net = java.net.NetworkInterface.getByInetAddress(InetAddress.getByAddress(new byte[] { 127, 0, 0, 1 }));
        }
        if (net == null || !net.getInetAddresses().hasMoreElements()) {
            return InetAddress.getLocalHost();
        }
        else {
            return net.getInetAddresses().nextElement();
        }
    }
    
}
