package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Collections;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * Unit tests for what a structure removal must record and must clean up.
 * <p>
 * BOTH HALVES EXIST FOR THE SAME REASON. A workspace load keeps running after the user removes
 * a structure mid-load, and its background tasks then write that structure's state back into the
 * controller. The record below is the signal those tasks consult — it has to be readable from a
 * background thread, which neither {@code structureController.getStructures()} (a plain
 * {@code ArrayList}) nor {@code Structure.isMarkedAsRemoved()} (a non-volatile field) is.
 * <p>
 * IDS, NOT OBJECTS. {@code Structure} equality and hash are by {@code id}, so an id set has
 * exactly the semantics of the per-structure maps it protects, and holds no reference that would
 * keep a removed structure's atoms alive. Ids are safe as keys because they are never reused:
 * {@code StructureController.generateStructureId} only increments, and the reset method is a
 * documented no-op with its only caller commented out.
 * <p>
 * THE SLIDER MAPS WERE SIMPLY FORGOTTEN — none of the four is cleared anywhere on removal, so
 * every removed structure has been leaking its slider state for the life of the session. The
 * cleanup is wired into {@code structureRemoved} and deliberately NOT into
 * {@code removeFromModeDataMapsByStruct}, which also runs when an NMA result is removed while
 * the structure stays loaded — clearing a live structure's slider memo there would be a
 * behaviour change nobody asked for.
 */
public class StructureRemovalCleanupTest {

    private static NMAController controller;

    /** Same recipe and reasoning as {@code SphereRadiusClearanceTest} — see its {@code @BeforeClass}. */
    @BeforeClass
    public static void installControllersWithoutBootingTheModuleSystem() throws IOException {
        MockServices.setServices(
                Configuration.class,
                LogController.class,
                StructureController.class,
                DynamicsController.class,
                TunnelController.class,
                WorkspaceControllerImpl.class);

        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        assertNotNull("Configuration service did not install", configuration);
        configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR,
                Files.createTempDirectory("nma-removal-cleanup-test").toString());

        controller = new NMAController();
    }

    private static Structure structureWithId(int id) {
        Structure structure = new Structure();
        structure.setId(id);
        return structure;
    }

    // --- the record of removed structures -------------------------------------

    @Test
    public void aMarkedStructureReadsAsRemoved() {
        NMAController.RemovedStructures removed = new NMAController.RemovedStructures();
        Structure structure = structureWithId(5101);

        removed.markRemoved(structure);

        assertTrue(removed.isRemoved(structure));
    }

    @Test
    public void anUnmarkedStructureDoesNot() {
        NMAController.RemovedStructures removed = new NMAController.RemovedStructures();
        removed.markRemoved(structureWithId(5102));

        assertFalse(removed.isRemoved(structureWithId(5103)));
    }

    /**
     * Intended, not incidental: every per-structure map keys by a Structure whose equality is by
     * id, so the record must answer the same way for any object carrying that id.
     */
    @Test
    public void anotherObjectWithTheSameIdAlsoReadsAsRemoved() {
        NMAController.RemovedStructures removed = new NMAController.RemovedStructures();
        removed.markRemoved(structureWithId(5104));

        assertTrue(removed.isRemoved(structureWithId(5104)));
    }

    /**
     * A structure that has not been through {@code preprocessStructures} still carries id 0.
     * Recording that would mark EVERY unnumbered structure as removed.
     */
    @Test
    public void anUnassignedIdIsNeverRecorded() {
        NMAController.RemovedStructures removed = new NMAController.RemovedStructures();
        Structure unnumbered = new Structure();

        removed.markRemoved(unnumbered);

        assertFalse(removed.isRemoved(unnumbered));
        assertFalse(removed.isRemoved(new Structure()));
    }

    @Test
    public void nullIsIgnoredOnBothSides() {
        NMAController.RemovedStructures removed = new NMAController.RemovedStructures();

        removed.markRemoved(null);

        assertFalse(removed.isRemoved(null));
    }

    // --- the slider state a removal must take with it -------------------------

    @Test
    public void removalClearsEverySliderStateMapForThatStructure() {
        Structure structure = structureWithId(5201);
        seedSliderState(structure, 7, 33);

        controller.clearSliderStateForStructure(structure);

        assertNull("mode range", controller.getModeRangeSliderValue(structure));
        assertNull("comparative mode range", controller.getModeRangeSliderComparativeFluctsValue(structure));
        assertNull("initial lower", controller.getInitialLowerSliderValueMapByStruct().get(structure));
        assertNull("initial upper", controller.getInitialUpperSliderValueMapByStruct().get(structure));
        assertNull("testListSel indices", controller.getTestListSelIndexSetByStruct(structure));
    }

    @Test
    public void removalLeavesOtherStructuresAlone() {
        Structure removed = structureWithId(5202);
        Structure kept = structureWithId(5203);
        seedSliderState(removed, 7, 33);
        seedSliderState(kept, 4, 12);

        controller.clearSliderStateForStructure(removed);

        assertNotNull("the surviving structure keeps its mode range",
                controller.getModeRangeSliderValue(kept));
        assertNotNull("and its comparative range",
                controller.getModeRangeSliderComparativeFluctsValue(kept));
        assertNotNull("and its memoized lower bound",
                controller.getInitialLowerSliderValueMapByStruct().get(kept));
        assertNotNull("and its memoized upper bound",
                controller.getInitialUpperSliderValueMapByStruct().get(kept));
        assertNotNull("and its selection indices",
                controller.getTestListSelIndexSetByStruct(kept));
    }

    private static void seedSliderState(Structure structure, int lower, int upper) {
        controller.setModeRangeSliderValue(structure, lower, upper);
        controller.setModeRangeSliderComparativeFluctsValue(structure, lower, upper);
        controller.getInitialLowerSliderValueMapByStruct().put(structure, lower);
        controller.getInitialUpperSliderValueMapByStruct().put(structure, upper);
        controller.setTestListSelIndexMapByStruct(structure, Collections.singleton(lower));
    }
}
