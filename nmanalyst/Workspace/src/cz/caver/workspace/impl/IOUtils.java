package cz.caver.workspace.impl;

import java.io.IOException;
import java.io.InputStream;
import java.io.PushbackInputStream;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public final class IOUtils {
    
    public static InputStream peekFully(InputStream stream, byte[] buffer) throws IOException {
        int length = buffer.length;
        PushbackInputStream wrapped = new PushbackInputStream(stream, length);
        // InputStream.read(byte[] buffer) may not fill whole buffer
        int value;
        int count = 0;
        while (count < length && (value = wrapped.read()) != -1) {
            buffer[count] = (byte) value;
            count++;
        }
        wrapped.unread(buffer, 0, count);
        if (count != length) {
            throw new IOException("EOF encountered in input before " + length + " bytes read");
        }
        return wrapped;
    }
    
}
