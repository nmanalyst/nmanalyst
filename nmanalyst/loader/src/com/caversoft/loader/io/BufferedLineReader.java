package com.caversoft.loader.io;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;

/**
 * LineInput facade over BufferedReader.
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class BufferedLineReader extends BufferedReader implements LineInput {

    public BufferedLineReader(Reader in, int sz) {
        super(in, sz);
    }

    public BufferedLineReader(Reader in) {
        super(in);
    }

    @Override
    public String readLine() throws IOException {
        return super.readLine();
    }
    
}
