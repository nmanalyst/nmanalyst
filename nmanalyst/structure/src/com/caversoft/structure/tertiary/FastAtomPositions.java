package com.caversoft.structure.tertiary;

import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 * Provides storage of atom's positions according to loaded dynamics snapshots.
 * Simple implementation without buffering.
 *
 * @author Andrej Kuročenko <author13@nmanalyst.invalid>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author Ondřej Strnad <author07@nmanalyst.invalid>
 */
public class FastAtomPositions implements AtomPositions {

    /**
     * Array of snapshots which contain same-length array of atoms positions.
     */
    private final List<List<Vector3f>> positions;

    public FastAtomPositions() {
        positions = new ArrayList<>();
    }

    /**
     * Copy constructor.
     *
     * @param atomPositions atom positions
     */
    public FastAtomPositions(AtomPositions atomPositions) {
        positions = new ArrayList<>(atomPositions.getSnapshotCount());
        for (int snapshot = 0; snapshot < atomPositions.getSnapshotCount(); snapshot++) {
            List<Vector3f> positionsSnapshot = new ArrayList<>();
            for (Vector3f pos : atomPositions.getSnapshot(snapshot)) {
                if (pos != null) {
                    positionsSnapshot.add(new Vector3f(pos));
                }
            }
            positions.add(positionsSnapshot);
        }
    }

    @Override
    public void setPosition(int internalAtomId, int snapshotId, Vector3f position) {
        positions.get(snapshotId).set(internalAtomId, position);
    }

    @Override
    public Vector3f getPosition(int internalAtomId, int snapshotId) {
        List<Vector3f> pos = positions.get(snapshotId);
        return pos.get(internalAtomId);
    }

    @Override
    public void addPosition(int snapshotId, Vector3f position) {
        positions.get(snapshotId).add(position);
    }

    @Override
    public void removePosition(int internalAtomid) {
        for (List<Vector3f> pos : positions) {
            if (internalAtomid < pos.size()) {
                pos.remove(internalAtomid);
            }
        }
    }

    @Override
    public void removeSnapshot(int index) {
        if (index >= 0 && index < positions.size()) {
            positions.remove(index);
        }
    }

    @Override
    public void removePositions(List<Integer> internalAtomIds) {
        for (int i = internalAtomIds.size() - 1; i >= 0; i--) {
            removePosition(internalAtomIds.get(i));
        }
    }

    @Override
    public void addSnapshot(List<Vector3f> snapshot) {
        // make sure that ArrayList implementation is used
        positions.add(new ArrayList<>(snapshot));
    }

    @Override
    public List<Vector3f> getSnapshot(int snapshotId) {
        return positions.get(snapshotId);
    }

    @Override
    public int getSnapshotCount() {
        return positions.size();
    }

    @Override
    public Vector3f getCenter(int snapshotId) {
        double x = 0d, y = 0d, z = 0d;
        List<Vector3f> snapshot = this.getSnapshot(snapshotId);
        for (Vector3f v : snapshot) {
            x += v.x;
            y += v.y;
            z += v.z;
        }
        return new Vector3f((float) (x / snapshot.size()), (float) (y / snapshot.size()), (float) (z / snapshot.size()));
    }

    @Override
    public void close() {
        // Nothing has to be done
    }
    
}
