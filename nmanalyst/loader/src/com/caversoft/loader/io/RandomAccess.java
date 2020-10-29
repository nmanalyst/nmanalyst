package com.caversoft.loader.io;

import java.io.IOException;

/**
 * The implementation supports random access to its underlying resource. For
 * example, the interface is implemented by streams backed by RandomAccessFile.
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface RandomAccess {
    
    long tell();
    
    void seek(long pos) throws IOException;
    
}
