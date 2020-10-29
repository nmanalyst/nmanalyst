package com.caversoft.loader.charmm;

import static com.caversoft.core.lang.PrimitiveConstants.*;
import com.caversoft.loader.io.RandomAccess;
import com.caversoft.loader.io.RandomAccessInputStream;
import com.caversoft.structure.io.RandomAccessAtomPositionsInput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.vecmath.Vector3f;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class RandomAccessDCDInputStream extends DCDInputStream implements RandomAccessAtomPositionsInput {
    
    /*
     * Random access.
     */
    private RandomAccess ra;
    /*
     * Index.
     */
    private Map<Integer, Long> index = new HashMap<>();
    
    public RandomAccessDCDInputStream(RandomAccessInputStream rais) throws IOException {
        super(rais);
        ra = rais;
        indexSnapshots();
    }
    
    private void indexSnapshots() throws IOException {
        long position = 0;
        
        int firstBlockSize = 6 * SIZE_INT + 3 * header.atomCount * SIZE_FLOAT;
        int otherBlockSize = firstBlockSize - 3 * header.namnf * SIZE_FLOAT;
        int extraBlockSize = 0;
        
        // compute position of first snapshot
        position += 2 * SIZE_INT + FIRST_BLOCK_SIZE; // skip first block
        position += 2 * SIZE_INT + SIZE_INT + header.ntitle * TITLE_SIZE; // skip titles
        position += 2 * SIZE_INT + SIZE_INT; // skip atom count
        if (header.namnf > 0) {
            int freeAtomCount = header.atomCount - header.namnf;
            position += 2 * SIZE_INT + freeAtomCount * SIZE_INT;
        }
        
        // read extra block size
        ra.seek(position);
        if (header.hasExtraBlock) {
            extraBlockSize += 2 * SIZE_INT + in.readInt();
        }
        
        // index first snapshot
        ra.seek(position);
        if (is.read() >= 0) {
            index.put(0, position);
        }
        
        // index remaining snapshots
        int snapshot = 1;
        position += extraBlockSize + firstBlockSize;
        ra.seek(position);
        while (is.read() >= 0) {
            index.put(snapshot++, position);
            position += extraBlockSize + otherBlockSize;
            ra.seek(position);
        }
    }

    @Override
    public int getSnapshotCount() {
        return index.size();
    }

    @Override
    public List<Vector3f> readPositions(int snapshot) throws IOException {
        ra.seek(index.get(snapshot));
        step = snapshot;
        return readPositions();
    }

    @Override
    public List<List<Vector3f>> readPositions(int begin, int end) throws IOException {
        ra.seek(index.get(begin));
        step = begin;
        List<List<Vector3f>> snapshots = new ArrayList<>();
        for (int s = begin; s < end; s++) {
            // read snapshots sequentially
            snapshots.add(readPositions());
        }
        return snapshots;
    }
    
}
