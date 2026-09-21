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
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * Unit tests for what a correlation toggle should display, read from the controller.
 * <p>
 * THE BUG THIS SUPPORTS. Correlation sticks have three controls: the toolbar action, the toggle on
 * the NMA panel, and (next) one on the correlation panel. The sync between the first two ran in ONE
 * direction only — clicking the panel toggle updated the toolbar, but using the toolbar left the
 * panel's toggle visually unchanged while the sticks appeared in 3D. The cause was that
 * {@code NMATopComponent.onCorrelationSticksChanged} had an empty body and the two
 * {@code setSelected} calls on that button were commented out, so nothing ever wrote its state.
 * <p>
 * WHAT IS PINNED HERE. Every control now answers the same question the same way: read the intent
 * from {@code correlationStickBooleanStructMap} and require the structure to actually have
 * correlation data. These tests drive that decision through the real controller rather than through
 * stub predicates, which is what distinguishes them from {@code CorrelationSticksFlowTest}. The
 * widget wiring itself has no seam and is verified in the running application.
 */
public class CorrelationToggleDisplayTest {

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
                Files.createTempDirectory("nma-toggle-display-test").toString());

        controller = new NMAController();
    }

    private Structure structure;

    @Before
    public void freshStructure() {
        structure = new Structure();
        structure.setId(9301 + counter++);
    }

    private static int counter = 0;

    private static Set<Structure> setOf(Structure... structures) {
        return new HashSet<>(Arrays.asList(structures));
    }

    @Test
    public void aStructureWithoutIntentReadsOff() {
        assertFalse(controller.shouldCorrelationToggleShowOn(setOf(structure)));
    }

    /**
     * Intent alone must not light the toggle: until correlations have been computed there is
     * nothing on screen for the toggle to correspond to, and this is the state right after a
     * click that starts a computation.
     */
    @Test
    public void intentWithoutComputedDataStillReadsOff() {
        controller.setCorrelationToggleState(structure, true);

        assertFalse(controller.shouldCorrelationToggleShowOn(setOf(structure)));
    }

    @Test
    public void noStructuresReadsOff() {
        assertFalse(controller.shouldCorrelationToggleShowOn(Collections.<Structure>emptySet()));
        assertFalse(controller.shouldCorrelationToggleShowOn(null));
    }

    /**
     * Clearing intent is what the toolbar action does when it is switched off; the panel toggle
     * has to see that through the same accessor.
     */
    @Test
    public void clearingIntentReadsOffAgain() {
        controller.setCorrelationToggleState(structure, true);
        controller.setCorrelationToggleState(structure, false);

        assertFalse(controller.shouldCorrelationToggleShowOn(setOf(structure)));
        assertFalse("the intent map must agree",
                controller.getCorrelationStickBooleanStructMap().getOrDefault(structure, false));
    }

    /** The accessor must tolerate a set holding a structure the controller has never seen. */
    @Test
    public void anUnknownStructureIsHarmless() {
        Structure unknown = new Structure();
        unknown.setId(9999);

        assertFalse(controller.shouldCorrelationToggleShowOn(setOf(unknown)));
    }

    /** Intent is per structure, so one structure's state must not leak into another's. */
    @Test
    public void intentIsNotSharedBetweenStructures() {
        Structure other = new Structure();
        other.setId(9500);
        controller.setCorrelationToggleState(structure, true);

        assertTrue(controller.getCorrelationStickBooleanStructMap().getOrDefault(structure, false));
        assertFalse(controller.getCorrelationStickBooleanStructMap().getOrDefault(other, false));
    }
}
