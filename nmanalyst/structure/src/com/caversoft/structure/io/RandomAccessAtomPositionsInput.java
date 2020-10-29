package com.caversoft.structure.io;

import java.io.IOException;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface RandomAccessAtomPositionsInput extends AtomPositionsInput {
    
    int getSnapshotCount() throws IOException;
    
    /**
     * Reads atom positions for specified snapshot.
     * 
     * @param snapshot
     * @return atom positions for snapshot
     * @throws java.io.IOException 
     */
    List<Vector3f> readPositions(int snapshot) throws IOException;
    
    /**
     * Reads atom positions for range of snapshots specified by begin (inclusive)
     * and end (exclusive) snapshot indices.
     * 
     * @param begin
     * @param end
     * @return atom positions for snapshot range
     * @throws java.io.IOException 
     */
    List<List<Vector3f>> readPositions(int begin, int end) throws IOException;
    
}
