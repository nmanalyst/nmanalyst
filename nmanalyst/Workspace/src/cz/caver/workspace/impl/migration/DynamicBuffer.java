package cz.caver.workspace.impl.migration;

import java.util.ArrayList;
import java.util.List;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class DynamicBuffer {
    
    /**
     * Sorted list of buffers
     */
    private List<Buffer> buffers = new ArrayList<>();
    
    public DynamicBuffer(byte[] buffer) {
        buffers.add(new Buffer(buffer));
    }
    
    public int length() {
        return getLastBuffer().getEnd();
    }
    
    public byte get(int index) {
        if (index < 0 || index >= getLastBuffer().getEnd()) {
            throw new IndexOutOfBoundsException("index: " + index);
        }
        Buffer buf = getBuffer(index);
        return buf.buffer[index - buf.position];
    }
    
    public void insert(int position, byte[] buffer) {
        // Check position is contained
        if (buffers.isEmpty()) {
            throw new IllegalArgumentException("position: " + position);
        }
        int length = getLastBuffer().getEnd();
        if (position < 0 || position >= length) {
            throw new IllegalArgumentException("position: " + position);
        }
        int bufIndex = indexOfBuffer(position);
        Buffer buf = buffers.get(bufIndex);
        if (buf.position == position) {
            buffers.add(bufIndex, new Buffer(position, buffer));
            updateOffsets(bufIndex + 1, buffer.length);
        } else {
            // Split buffer at position
            sliceBuffer(buf, bufIndex, position);
            buffers.add(bufIndex + 1, new Buffer(position, buffer));
        }
    }
    
    public void delete(int position, int length) {
        // TODO check arguments
        int startBufIndex = indexOfBuffer(position);
        int endBufIndex = indexOfBuffer(position + length);
        updateOffsets(endBufIndex + 1, -length);
        // Remove or slice (possibly end) buffer
        int end = position + length;
        Buffer buf = buffers.get(endBufIndex);
        if (end == buf.getEnd()) {
            // Remove buffer or shorten end of it
            if (position == buf.position) {
                buffers.remove(endBufIndex);
            } else if (position > buf.position) {
                buf.length = buf.length - length;
            }
        } else {
            // Slice buffer or move it
            if (position > buf.position) {
                // Slice end buffer
                int start = position - buf.position;
                Buffer startBuf = buf.sliceStart(start);
                buffers.add(endBufIndex, startBuf);
            }
            // Move end buffer
            int endOffset = end - buf.position;
            buf.position = position;
            buf.offset = buf.offset + endOffset;
            buf.length = buf.length - endOffset;
        }
        // Delete can affect only one buffer
        if (startBufIndex == endBufIndex) {
            return;
        }
        // Remove middle buffers (if any)
        for (int index = startBufIndex + 1; index < endBufIndex; index++) {
            buffers.remove(index);
        }
        // Remove or shorten start buffer
        buf = buffers.get(startBufIndex);
        if (position == buf.position) {
            // Remove start buffer
            buffers.remove(startBufIndex);
        } else {
            // Shorten start buffer
            int startLength = buf.getEnd() - position;
            buf.length = buf.length - startLength;
        }
    }
    
    private int indexOfBuffer(int position) {
        return indexOfBuffer(position, 0, buffers.size());
    }
    
    private int indexOfBuffer(int position, int start, int end) {
        // Binary search
        if (end - start == 1) {
            return start;
        }
        int middle = (start + end) / 2;
        if (position < buffers.get(middle).position) {
            return indexOfBuffer(position, start, middle);
        } else {
            return indexOfBuffer(position, middle, end);
        }
    }
    
    private Buffer getBuffer(int position) {
        int index = indexOfBuffer(position);
        return buffers.get(index);
    }
    
    private Buffer getLastBuffer() {
        return buffers.get(buffers.size() - 1);
    }
    
    private void updateOffsets(int fromIndex, int diff) {
        for (int index = fromIndex; index < buffers.size(); index++) {
            buffers.get(index).position += diff;
        }
    }
    
    private void sliceBuffer(Buffer buffer, int bufferIndex, int position) {
        int sliceIndex = position - buffer.position;
        // Add new right buffer
        Buffer right = buffer.sliceEnd(sliceIndex);
        buffers.add(bufferIndex + 1, right);
        // Shorten left buffer
        buffer.length = sliceIndex;
    }
    
    private static class Buffer {
        
        int position;
        byte[] buffer;
        int offset;
        int length;

        Buffer(byte[] buffer) {
            this(0, buffer);
        }
        
        Buffer(int position, byte[] buffer) {
            this(position, buffer, 0, buffer.length);
        }
        
        Buffer(int position, byte[] buffer, int offset, int length) {
            this.position = position;
            this.buffer = buffer;
            this.offset = offset;
            this.length = length;
        }
        
        int getEnd() {
            return position + buffer.length;
        }
        
        Buffer sliceStart(int length) {
            return new Buffer(position, buffer, 0, length);
        }
        
        Buffer sliceEnd(int length) {
            return new Buffer(position + length, buffer, length, buffer.length - length);
        }
        
    }
    
}
