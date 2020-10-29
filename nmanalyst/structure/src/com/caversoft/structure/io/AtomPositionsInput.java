package com.caversoft.structure.io;

import java.io.IOException;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface AtomPositionsInput {
    
    /**
     * Reads atom positions.
     * 
     * @return atom positions for snapshot
     * @throws java.io.IOException 
     */
    List<Vector3f> readPositions() throws IOException;
    
}
