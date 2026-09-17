package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.nma.gui.GUIState;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Map;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * Unit tests for {@link NMAController#updateSliderRange}, which dereferenced the
 * per-structure GUI state without checking it.
 * <p>
 * MEASURED, not hypothetical: this NPE was reported from the shipped NMAnalyst 1.3 build
 * at {@code NMAController.java:32042} — the same statement, before later commits moved it
 * down the file — reached from {@code NMATopComponent.syncSliderFromActiveSelection} while
 * a workspace load restored the active combination of a structure the user had removed
 * mid-load. Removing a structure clears {@code guiStateMapByStruct}, so
 * {@code getGuiStateByStruct} returns null for it while other maps still answer.
 * <p>
 * The write ordering is asserted deliberately. {@code setModeRangeSliderValue} ran BEFORE
 * the dereference, so every crash also left a slider entry behind for a structure that no
 * longer existed; a guard placed after that call would stop the exception and keep the
 * leak. Pure controller state only — no widget is touched, so this runs without a platform.
 */
public class UpdateSliderRangeGuardTest {

    private static NMAController controller;

    /**
     * Same recipe, and the same reasoning, as {@code SphereRadiusClearanceTest} — see its
     * {@code @BeforeClass} for why each service is in the list and why {@code CAVER_HOME_DIR}
     * is redirected.
     */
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
                Files.createTempDirectory("nma-slider-guard-test").toString());

        controller = new NMAController();
    }

    /**
     * Distinct ids are load-bearing: {@code Structure} equality and hash are by {@code id},
     * and a freshly constructed one has id 0 — so two unnumbered fixtures would be the same
     * key in every per-structure map.
     */
    private static Structure structureWithId(int id) {
        Structure structure = new Structure();
        structure.setId(id);
        return structure;
    }

    @Test
    public void missingGuiStateDoesNotThrow() {
        controller.updateSliderRange(structureWithId(9101), 7, 33);
    }

    @Test
    public void missingGuiStateLeavesNoSliderEntryBehind() {
        Structure structure = structureWithId(9102);

        controller.updateSliderRange(structure, 7, 33);

        assertNull("a structure with no GUI state must not gain a slider entry",
                controller.getModeRangeSliderValue(structure));
    }

    @Test
    public void presentGuiStateIsStillUpdated() {
        Structure structure = structureWithId(9103);
        controller.getGuiSateMapByStruct().put(structure, new GUIState());

        controller.updateSliderRange(structure, 7, 33);

        Map.Entry<Integer, Integer> stored = controller.getModeRangeSliderValue(structure);
        assertNotNull("the slider entry must still be written for a live structure", stored);
        assertEquals(7, stored.getKey().intValue());
        assertEquals(33, stored.getValue().intValue());

        GUIState updated = controller.getGuiStateByStruct(structure);
        assertNotNull("the GUI state must survive the update", updated);
        assertEquals(7, updated.getModeRangeSliderValueLower());
        assertEquals(33, updated.getModeRangeSliderValueUpper());
    }
}
