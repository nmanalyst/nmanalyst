package com.caversoft.loader.io;

import java.io.IOException;
import java.io.Reader;

/**
 * Reader which supports random access to the underlying resource, e.g., file.
 * The reader supports only US-ASCII encoding of the input text.
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class RandomAccessInputStreamReader extends Reader implements LineInput, RandomAccess {
    
    private RandomAccessInputStream in;
    private int c = 256;
    
    public RandomAccessInputStreamReader(RandomAccessInputStream in) {
        this.in = in;
    }

    @Override
    public int read(char[] cbuf, int off, int len) throws IOException {
        byte[] buffer = new byte[len];
        int count = in.read(buffer, 0, len);
        for (int i = 0; i < count; i++) {
            cbuf[off + i] = (char) (0xffff & buffer[i]);
        }
        return count;
    }
    
    @Override
    public String readLine() throws IOException {
        if (c == 256) {
            c = read();
        }
        if (c < 0) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        //sb.append((char) c);
        if (c != '\r' && c != '\n') {
            sb.append((char) c); //
            while (0 <= (c = read()) && c != '\r' && c != '\n') {
                sb.append((char) c);
            }
            if (c < 0) {
                return sb.toString();
            }
            //sb.append((char) c);
        }
        if (c == '\r') {
            c = read();
            if (c != '\n') {
                return sb.toString();
            } 
            //sb.append((char) '\n');
        }
        c = 256;
        return sb.toString();
    }

    @Override
    public void close() throws IOException {
        if (in != null) {
            in.close();
            in = null;
        }
    }

    @Override
    public long tell() {
        long pos = in.tell();
        if (c != 256) {
            pos--;
        }
        return pos;
    }
    
    @Override
    public void seek(long pos) throws IOException {
        in.seek(pos);
        c = 256;
    }
    
}
