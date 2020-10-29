package com.caversoft.loader.io;

import java.io.DataInput;
import java.io.File;
import java.io.IOException;

/**
 * Input stream adapter for files read by java.io.RandomAccessFile class. The
 * stream is buffered and implements java.io.DataInput allowing reading binary
 * data.
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class RandomAccessFileInputStream extends RandomAccessInputStream implements DataInput {

    private static final int DEFAULT_BUFFER_SIZE = 64 * 1024;
    
    private BufferedRandomAccessFile braf;
    
    public RandomAccessFileInputStream(File file) throws IOException {
        braf = new BufferedRandomAccessFile(file, "r", DEFAULT_BUFFER_SIZE);
    }
    
    @Override
    public int read() throws IOException {
        return braf.read();
    }

    @Override
    public int read(byte[] b, int off, int len) throws IOException {
        return braf.read(b, off, len);
    }

    @Override
    public int read(byte[] b) throws IOException {
        return braf.read(b);
    }
    
    @Override
    public void readFully(byte[] b) throws IOException {
        braf.readFully(b);
    }

    @Override
    public void readFully(byte[] b, int off, int len) throws IOException {
        braf.readFully(b, off, len);
    }

    @Override
    public boolean readBoolean() throws IOException {
        return braf.readBoolean();
    }

    @Override
    public byte readByte() throws IOException {
        return braf.readByte();
    }

    @Override
    public int readUnsignedByte() throws IOException {
        return braf.readUnsignedByte();
    }

    @Override
    public short readShort() throws IOException {
        return braf.readShort();
    }

    @Override
    public int readUnsignedShort() throws IOException {
        return braf.readUnsignedShort();
    }

    @Override
    public char readChar() throws IOException {
        return braf.readChar();
    }

    @Override
    public int readInt() throws IOException {
        return braf.readInt();
    }

    @Override
    public long readLong() throws IOException {
        return braf.readLong();
    }

    @Override
    public float readFloat() throws IOException {
        return braf.readFloat();
    }

    @Override
    public double readDouble() throws IOException {
        return braf.readDouble();
    }

    @Override
    public String readLine() throws IOException {
        return braf.readLine();
    }

    @Override
    public String readUTF() throws IOException {
        return braf.readUTF();
    }
    
    public long getFilePointer() {
        return braf.getFilePointer();
    }

    @Override
    public long tell() {
        return getFilePointer();
    }

    @Override
    public void seek(long pos) throws IOException {
        braf.seek(pos);
    }

    @Override
    public int skipBytes(int n) throws IOException {
        return braf.skipBytes(n);
    }

    public long length() throws IOException {
        return braf.length();
    }

    @Override
    public void close() throws IOException {
        braf.close();
        braf = null;
    }
    
}
