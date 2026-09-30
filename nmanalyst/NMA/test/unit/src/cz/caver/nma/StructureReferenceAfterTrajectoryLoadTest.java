package cz.caver.nma;

import com.caversoft.structure.Structure;
import static org.junit.Assert.assertEquals;
import org.junit.Test;

/**
 * The structure reference snapshot after a workspace load that restores a stored mode trajectory (round BZ apply 16).
 * <p>
 * The load replaces the structure's positions by the stored frames (applyTrajectoryDataBatchedOptimized): frame 0 is
 * then the sweep's most negative conformer, and the zero-coefficient conformer is frame ceil(trajRange / 4) (4 of 17),
 * the frame setActiveInitialStructureSnapshotIdFromModeTraj takes after an in-session compute. The load never set the
 * reference, so getActiveInitialStructureSnapshotIdByStruct read its default, 0, and every CNMV, SNMV, Suggest and
 * gate-scan read of the reference took the -A conformer.
 */
public class StructureReferenceAfterTrajectoryLoadTest {

    @Test
    public void aLoadedSweepMakesItsZeroCoefficientFrameTheReference() {
        NMAController controller = new NMAController();
        Structure structure = new Structure();
        assertEquals("the default before any load", 0, controller.getActiveInitialStructureSnapshotIdByStruct(structure));

        controller.restoreStructureReferenceAfterTrajectoryLoad(structure, 17, 8);

        assertEquals("17 frames, trajRangeNegPos 8: the zero-coefficient frame is 4", 4,
                controller.getActiveInitialStructureSnapshotIdByStruct(structure));
    }

    @Test
    public void aTrajectoryOfAnotherLayoutKeepsFrameZero() {
        // the setter's "MD or imported" branch: a snapshot count that is not trajRange + 1
        NMAController controller = new NMAController();
        Structure structure = new Structure();

        controller.restoreStructureReferenceAfterTrajectoryLoad(structure, 9, 8);

        assertEquals(0, controller.getActiveInitialStructureSnapshotIdByStruct(structure));
    }
}
