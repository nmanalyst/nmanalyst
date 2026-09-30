package cz.caver.nma;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.tertiary.AtomPositions;
import com.caversoft.structure.tertiary.FastAtomPositions;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import javax.vecmath.Vector3f;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import org.junit.Before;
import org.junit.Test;

/**
 * The C-alpha base of the deformations (getInitialPositionMapByStruct) must be read from ONE position store.
 * <p>
 * Round BZ apply 15: a workspace load fills the base on one thread while the trajectory it restores replaces the
 * structure's position store on another (applyTrajectoryDataBatchedOptimized). Read atom by atom through the structure,
 * the base took the loaded positions for the atoms read before the swap and the trajectory's frame 0 for the atoms read
 * after it; the golden CNMV of 27 September carries such a mixed base. The swap is replayed here deterministically: a
 * store that replaces the structure's store while the fill reads a given atom.
 */
public class InitialPositionBaseSwapTest {

    private static final int RESIDUES = 12;
    private static final int SWAP_AT = 5;

    private Structure structure;
    private final List<Atom> atoms = new ArrayList<>();
    private FastAtomPositions loaded;
    private FastAtomPositions trajectory;

    @Before
    public void buildStructure() {
        structure = new Structure();
        Chain chain = new Chain();
        chain.setIdentifier("A");
        chain.setStructure(structure);
        structure.addChain(chain);
        for (int seq = 1; seq <= RESIDUES; seq++) {
            Residue residue = new Residue();
            residue.setSequenceNumber(seq);
            residue.setIdentifier("ALA");
            residue.setChain(chain);
            chain.addResidue(residue);
            structure.addResidue(residue);
            Atom atom = new Atom();
            atom.setName("CA");
            atom.setElement((byte) 6);
            residue.addAtom(atom);
            atoms.add(atom);
        }
        loaded = storeOf(1, 0f);
        trajectory = storeOf(3, 100f);
    }

    /** A store of the given number of snapshots, each atom at (index + offset + 10 * snapshot, 0, 0). */
    private FastAtomPositions storeOf(int snapshots, float offset) {
        FastAtomPositions store = new FastAtomPositions();
        for (int snap = 0; snap < snapshots; snap++) {
            Vector3f[] frame = new Vector3f[atoms.size()];
            for (Atom atom : atoms) {
                frame[atom.getId()] = new Vector3f(atom.getId() + offset + 10f * snap, 0f, 0f);
            }
            store.addSnapshot(new ArrayList<>(Arrays.asList(frame)));
        }
        return store;
    }

    @Test
    public void theBaseIsReadFromOneStoreEvenWhenTheStoreIsReplacedDuringTheFill() {
        Atom swapAtom = atoms.get(SWAP_AT);
        structure.setAtomPositions(new SwappingPositions(loaded, structure, trajectory, swapAtom.getId()));

        Map<Atom, Vector3f> base = new NMAController().getInitialPositionMapByStruct(structure, 0).get(structure);

        assertNotNull(base);
        assertEquals(RESIDUES, base.size());
        for (Atom atom : atoms) {
            assertEquals("atom " + atom.getId() + " must come from the store the fill started with",
                    loaded.getPosition(atom.getId(), 0), base.get(atom));
        }
    }

    @Test
    public void aBaseOnceReadIsKeptWhenTheStoreIsReplacedAfterwards() {
        structure.setAtomPositions(loaded);
        NMAController controller = new NMAController();
        controller.getInitialPositionMapByStruct(structure, 0);
        structure.setAtomPositions(trajectory);

        Map<Atom, Vector3f> base = controller.getInitialPositionMapByStruct(structure, 0).get(structure);

        for (Atom atom : atoms) {
            assertEquals(loaded.getPosition(atom.getId(), 0), base.get(atom));
        }
    }

    /**
     * A store that delegates to another and, the first time the given atom's position is read, replaces the
     * structure's store: what the trajectory thread's setAtomPositions does while the base is being filled.
     */
    private static final class SwappingPositions implements AtomPositions {

        private final AtomPositions delegate;
        private final Structure structure;
        private final AtomPositions replacement;
        private final int swapAtomId;
        private boolean swapped;

        SwappingPositions(AtomPositions delegate, Structure structure, AtomPositions replacement, int swapAtomId) {
            this.delegate = delegate;
            this.structure = structure;
            this.replacement = replacement;
            this.swapAtomId = swapAtomId;
        }

        @Override
        public Vector3f getPosition(int internalAtomId, int snapshotId) {
            Vector3f position = delegate.getPosition(internalAtomId, snapshotId);
            if (internalAtomId == swapAtomId && !swapped) {
                swapped = true;
                structure.setAtomPositions(replacement);
            }
            return position;
        }

        @Override
        public void setPosition(int internalAtomId, int snapshotId, Vector3f position) {
            delegate.setPosition(internalAtomId, snapshotId, position);
        }

        @Override
        public void addPosition(int snapshotId, Vector3f position) {
            delegate.addPosition(snapshotId, position);
        }

        @Override
        public void removePosition(int internalAtomid) {
            delegate.removePosition(internalAtomid);
        }

        @Override
        public void removePositions(List<Integer> internalAtomIds) {
            delegate.removePositions(internalAtomIds);
        }

        @Override
        public void addSnapshot(List<Vector3f> snapshot) {
            delegate.addSnapshot(snapshot);
        }

        @Override
        public void removeSnapshot(int index) {
            delegate.removeSnapshot(index);
        }

        @Override
        public List<Vector3f> getSnapshot(int snapshotId) {
            return delegate.getSnapshot(snapshotId);
        }

        @Override
        public int getSnapshotCount() {
            return delegate.getSnapshotCount();
        }

        @Override
        public Vector3f getCenter(int snapshotId) {
            return delegate.getCenter(snapshotId);
        }

        @Override
        public void close() throws Exception {
            delegate.close();
        }
    }
}
