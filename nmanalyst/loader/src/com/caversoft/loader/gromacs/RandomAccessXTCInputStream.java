package com.caversoft.loader.gromacs;

import com.caversoft.loader.io.RandomAccess;
import com.caversoft.loader.io.RandomAccessInputStream;
import com.caversoft.structure.io.RandomAccessAtomPositionsInput;
import java.io.EOFException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.vecmath.Vector3f;

/**
 * XTC input stream implementation whitch allows random access to the atom
 * coordinates.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class RandomAccessXTCInputStream extends XTCInputStream implements RandomAccessAtomPositionsInput {
    
    /*
     * Random access.
     */
    private RandomAccess ra;
    /**
     * Index. 
     */
    private Map<Integer, Long> index;

    public RandomAccessXTCInputStream(RandomAccessInputStream in) throws IOException, InterruptedException {
        super(in);
        ra = in;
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
    
    @Override
    public int getSnapshotCount() throws IOException {
        return index.size();
    }

    @Override
    public List<Vector3f> readPositions(int snapshot) throws IOException {
        ra.seek(index.get(snapshot));
        return readPositions();
    }

    @Override
    public List<List<Vector3f>> readPositions(int begin, int end) throws IOException {
        ra.seek(index.get(begin));
        List<List<Vector3f>> snapshots = new ArrayList<>(end - begin);
        for (int s = begin; s < end; s++) {
            // read snapshots sequentially
            snapshots.add(readPositions());
        }
        return snapshots;
    }
    
    private Map<Integer, Long> index() throws IOException, InterruptedException {
        index = new HashMap<>();
        
        int snapshot = 0;
        long position = 0;
        try {
            while (true) {
                // enable for interrupt
                if (Thread.interrupted()) {
                    throw new InterruptedException();
                }
                
                readPositions();
                index.put(snapshot, position);
                snapshot++;
                position = ra.tell();
            }
        } catch (EOFException ex) {
            // everything was read
        }
        
        return index;
    }
    
}
