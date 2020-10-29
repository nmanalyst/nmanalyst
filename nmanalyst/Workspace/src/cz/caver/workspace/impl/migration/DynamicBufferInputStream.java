package cz.caver.workspace.impl.migration;

import java.io.InputStream;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class DynamicBufferInputStream extends InputStream {

    private int position;
    private DynamicBuffer buffer;
    
    public DynamicBufferInputStream(DynamicBuffer buffer) {
        this.buffer = buffer;
    }
    
    @Override
    public int read() {
        if (position < buffer.length()) {
            return buffer.get(position++);
        } else {
            return -1;
        }
    }
    
}
