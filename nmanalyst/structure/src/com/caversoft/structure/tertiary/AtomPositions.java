package com.caversoft.structure.tertiary;

import java.util.List;
import javax.vecmath.Vector3f;

/**
 * Atom positions in time. <<interface>> <<strategy>>
 * 
 * The implementation can make use of system or other resources that need to be
 * closed when not needed. Therefore, the implementing class must implement a
 * close() method from the AutoCloseable interface.
 * 
 * The implementation may support full or only limited, in terms of performance,
 * random access to atom positions. This has to be taken into account when
 * designing an algorithm which processes atom positions.
 * 
 * @author Andrej Kuročenko <author13@nmanalyst.invalid>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author Ondřej Strnad <author07@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
//@WorkspaceType(uuid = "3d102b28-d9b2-41c5-8e13-112783e83984")
public interface AtomPositions extends AutoCloseable {

    /**
     * Gets atom position represented as Vector3f object according to internal
     * atom ID and number of snapshot.
     *
     * @param internalAtomId unique internal atom ID
     * @param snapshotId number of snapshot in which atom has required position
     * @return atoms position in specified snapshot as Vector3f object
     */
    Vector3f getPosition(int internalAtomId, int snapshotId);

    /**
     * Sets position represented as Vector3f according to internal atom ID and
     * number of snapshot
     *
     * @param internalAtomId
     * @param snapshotId snapshot number
     * @param position new atom position
     */
    void setPosition(int internalAtomId, int snapshotId, Vector3f position);

    /**
     * Adds given atom's position to given snapshot.
     *
     * @param snapshotId
     * @param position
     */
    void addPosition(int snapshotId, Vector3f position);

    /**
     * Removes position of atom with given ID in all snapshots.
     *
     * @param internalAtomid unique internal atom ID
     */
    void removePosition(int internalAtomid);
    
    /**
     * Removes position of atom with given IDs in all snapshots in a batch.
     * WARNING It is supposed (by implementations) that atom IDs are ordered in
     * ascending order.
     *
     * @param internalAtomIds unique internal atom IDs
     */
    void removePositions(List<Integer> internalAtomIds);
    
    /**
     * Adds one snapshot of atom positions.
     *
     * @param snapshot map container with atoms internal ID as key and Vector3f
     * positions as value
     */
    public void addSnapshot(List<Vector3f> snapshot);
    
    /**
     * Removes all positions from the selected snapshot.
     * @param index 
     */
    public void removeSnapshot(int index);

    /**
     * Gets all atom positions in a single snapshot. <b>Note</b>, the list is
     * continuous and does not contain breaks caused by atom removal. Individual
     * positions can be retrieved using internal atom IDs.
     *
     * @param snapshotId number of snapshot
     * @return list of atom positions in given snapshot
     */
    public List<Vector3f> getSnapshot(int snapshotId);

    /**
     * Gets number of loaded snapshots.
     *
     * @return number of snapshots
     */
    int getSnapshotCount();

    //TODO comment
    /**
     *
     * @param snapshotId
     * @return
     */
    public Vector3f getCenter(int snapshotId);
    
}
