package com.caversoft.loader.amber;

import com.caversoft.loader.io.RandomAccess;
import com.caversoft.loader.io.RandomAccessInputStream;
import com.caversoft.loader.io.RandomAccessInputStreamReader;
import com.caversoft.structure.io.RandomAccessAtomPositionsInput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 * http://ambermd.org/formats.html#trajectory
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class RandomAccessTrajReader extends TrajReader implements RandomAccessAtomPositionsInput, AutoCloseable {
    
    private static final int MAX_PEEK_LENGTH = 1 * 1024 * 1024; // 1 MB
    
    private static final byte CR = '\r';
    private static final byte LF = '\n';
    
    /**
     * Random access.
     */
    private RandomAccess ra;
    /**
     * Index.
     */
    private Index index;
    
    public RandomAccessTrajReader(RandomAccessInputStream in, int atomCount)
            throws IOException, InterruptedException {
        this(in, new RandomAccessInputStreamReader(in), atomCount);
    }
    
    private RandomAccessTrajReader(RandomAccessInputStream in, RandomAccessInputStreamReader reader,
            int atomCount) throws IOException, InterruptedException {
        super(in, reader, atomCount);
        ra = reader;
        try {
            index = index();
        } catch (IOException | InterruptedException ex) {
            try {
                close();
            } catch (IOException ex2) {
                // close quitely
            }
            throw ex;
        }
    }
    
    private Index index() throws IOException, InterruptedException {
        byte[] bytes = new byte[MAX_PEEK_LENGTH];
        int peekLength = in.read(bytes);

        // determine line endings length
        int lineEndingsLength = 0;
        for (int i = 0; i < peekLength; i++) {
            byte b = bytes[i];
            if (b == CR) {
                lineEndingsLength = 1;
                if (i < bytes.length) {
                    if (bytes[i + 1] == LF) {
                        lineEndingsLength = 2;
                    }
                } else {
                    lineEndingsLength = 0;
                }
                break;
            } else if (b == LF) {
                lineEndingsLength = 1;
                break;
            }
        }

        if (lineEndingsLength == 0) {
            throw new IOException("Could not determine line endings in input. Peek length: " + peekLength);
        }

        // skip first line
        int length = 0;
        while (bytes[length] != CR && bytes[length] != LF) {
            length++;
        }
        long position = length + lineEndingsLength;

        int snapshotCoordsCount = 3 * atomCount;
        int lineEndingCount = (snapshotCoordsCount + 9) / 10;
        int snapshotLength = snapshotCoordsCount * LENGTH_F8_3 + lineEndingCount * lineEndingsLength;

        // check whether periodic box is present after first snapshot
        boolean hasPeriodicBox = false;
        int perodicBoxLength = 3 * LENGTH_F8_3 + lineEndingsLength;
        byte[] boxBuffer = new byte[perodicBoxLength];
        
        ra.seek(position + snapshotLength);
        
        int bytesRead = in.read(boxBuffer);
        if (bytesRead == boxBuffer.length) {
            byte lineEndingChar = boxBuffer[3 * LENGTH_F8_3];
            if (lineEndingChar == CR || lineEndingChar == LF) {
                // short line with 3 coordinates means periodic box
                hasPeriodicBox = true;
            }
        }
        
        List<Long> snapshotPositions = new ArrayList<>();
        
        ra.seek(position);
        while (in.read() >= 0) {
            // enable interruption
            if (Thread.interrupted()) {
                throw new InterruptedException();
            }
            
            snapshotPositions.add(position);
            // move position after snapshot
            position += snapshotLength;
            // skip periodic box, WARNING, perodic box may not be present
            if (hasPeriodicBox) {
                position += perodicBoxLength;
            }
            ra.seek(position);
        }
        
        // reset file pointer to begining
        ra.seek(0);

        return new Index(snapshotPositions, snapshotLength);
    }
    
    private static class Index {
        
        private final List<Long> snapshotPositions;
        private final int snapshotLength;

        public Index(List<Long> snapshotPositions, int snapshotLength) {
            this.snapshotPositions = snapshotPositions;
            this.snapshotLength = snapshotLength;
        }

        public List<Long> getSnapshotPositions() {
            return snapshotPositions;
        }

        public int getSnapshotLength() {
            return snapshotLength;
        }
        
    }
    
    @Override
    public int getSnapshotCount() {
        return index.getSnapshotPositions().size();
    }
    
    @Override
    public List<Vector3f> readPositions(int snapshot) throws IOException {
        // seek within input stream
        ra.seek(index.getSnapshotPositions().get(snapshot));
        // reset sequential reader
        commentSkipped = true;
        line = null;
        // read snapshot sequentially
        return readPositions();
    }
    
    @Override
    public List<List<Vector3f>> readPositions(int begin, int end) throws IOException {
        // seek within input stream
        ra.seek(index.getSnapshotPositions().get(begin));
        // reset sequential reader
        commentSkipped = true;
        line = null;
        // read snapshots sequentially
        List<List<Vector3f>> snapshots = new ArrayList<>();
        for (int s = begin; s < end; s++) {
            snapshots.add(readPositions());
        }
        return snapshots;
    }
    
}
