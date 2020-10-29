package com.caversoft.loader.io;

import com.caversoft.structure.io.RandomAccessAtomPositionsInput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import javax.vecmath.Vector3f;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class ConcatAtomPositionsInput implements RandomAccessAtomPositionsInput {

    private List<RandomAccessAtomPositionsInput> inputs;
    private NavigableMap<Integer, Integer> index = new TreeMap<>();
    private int snapshotCount;
    private int snapshot = 0;

    public ConcatAtomPositionsInput(List<RandomAccessAtomPositionsInput> inputs) throws IOException {
        this.inputs = new ArrayList<>(inputs);
        // index inputs
        snapshotCount = 0;
        int idx = 0;
        for (RandomAccessAtomPositionsInput in : inputs) {
            index.put(snapshotCount, idx);
            snapshotCount += in.getSnapshotCount();
            idx++;
        }
    }
    
    @Override
    public int getSnapshotCount() throws IOException {
        return snapshotCount;
    }

    @Override
    public List<Vector3f> readPositions(int snapshot) throws IOException {
        this.snapshot = snapshot;
        return readPositions();
    }

    @Override
    public List<List<Vector3f>> readPositions(int begin, int end) throws IOException {
        snapshot = begin;
        List<List<Vector3f>> snapshots = new ArrayList<>();
        for (int s = begin; s < end; s++) {
            // read snapshots sequentially
            snapshots.add(readPositions());
        }
        return snapshots;
    }

    @Override
    public List<Vector3f> readPositions() throws IOException {
        Map.Entry<Integer, Integer> idx = index.floorEntry(snapshot);
        RandomAccessAtomPositionsInput in = inputs.get(idx.getValue());
        
        return in.readPositions(snapshot++ - idx.getKey());
    }
    
}
