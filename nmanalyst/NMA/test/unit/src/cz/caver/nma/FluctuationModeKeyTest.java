package cz.caver.nma;

import com.caversoft.caverapi.caver3.api.IncompleteDataException;
import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.nma.model.NMA;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * Unit tests for the key that identifies a mode selection in the fluctuation caches.
 * <p>
 * WHY THIS CLASS EXISTS. Two caches are keyed by this value: the normalized fluctuation map, and
 * the per-structure display map added on top of it. If two different mode selections produce the
 * same key, the second one is served the first one's numbers, and nothing announces it -- the chart
 * draws and the structure colours, both from a combination the user did not choose. That is a
 * data-fidelity failure in a tool used to produce figures, so what the key must and must not
 * separate is pinned here rather than left to inspection.
 * <p>
 * The test asserts on the returned objects rather than on their text, so it continues to hold if
 * the key stops being a string.
 */
public class FluctuationModeKeyTest {

    /**
     * Constructing an {@code NMA} touches the shared {@code Log}, which runs the controller
     * initialisers in this package. Same recipe and reasoning as {@code CorrelationSticksFlowTest}.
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
                Files.createTempDirectory("nma-mode-key-test").toString());
    }

    /** A selection of modes, identified by their mode numbers. */
    private static Set<NMA> modes(int... numbers) throws IncompleteDataException {
        Set<NMA> selection = new LinkedHashSet<>();
        for (int number : numbers) {
            selection.add(new NMA(number, number, null));
        }
        return selection;
    }

    // --- what the key must separate --------------------------------------------

    /**
     * THE BUG THIS CLASS WAS WRITTEN FOR. Above five modes the key was built as
     * {@code "combo_" + smallest + "_to_" + largest}, discarding which modes were actually
     * selected. Every selection spanning the same two endpoints therefore collided, and the later
     * one silently displayed the earlier one's fluctuations.
     */
    @Test
    public void twoLargeSelectionsSharingTheirEndpointsAreNotTheSameSelection()
            throws IncompleteDataException {
        assertNotEquals("{1,2,3,4,5,6,10} and {1,3,4,5,6,7,10} are different combinations",
                NMAController.modeSelectionKey(modes(1, 2, 3, 4, 5, 6, 10)),
                NMAController.modeSelectionKey(modes(1, 3, 4, 5, 6, 7, 10)));
    }

    /** The same collision with one mode swapped in the middle of a contiguous span. */
    @Test
    public void swappingOneModeInsideTheSpanChangesTheSelection() throws IncompleteDataException {
        assertNotEquals(
                NMAController.modeSelectionKey(modes(1, 2, 3, 5, 6, 7)),
                NMAController.modeSelectionKey(modes(1, 2, 3, 4, 6, 7)));
    }

    /** Dropping a mode from a large selection is a different selection, endpoints notwithstanding. */
    @Test
    public void aSubsetSharingTheEndpointsIsNotTheSameSelection() throws IncompleteDataException {
        assertNotEquals(
                NMAController.modeSelectionKey(modes(1, 2, 3, 4, 5, 6, 7)),
                NMAController.modeSelectionKey(modes(1, 2, 3, 5, 6, 7)));
    }

    @Test
    public void smallSelectionsAreSeparated() throws IncompleteDataException {
        assertNotEquals(
                NMAController.modeSelectionKey(modes(1, 2, 3)),
                NMAController.modeSelectionKey(modes(1, 2, 4)));
    }

    @Test
    public void differentSingleModesAreSeparated() throws IncompleteDataException {
        assertNotEquals(
                NMAController.modeSelectionKey(modes(7)),
                NMAController.modeSelectionKey(modes(8)));
    }

    @Test
    public void aSingleModeIsNotTheSameAsThatModeAmongOthers() throws IncompleteDataException {
        assertNotEquals(
                NMAController.modeSelectionKey(modes(3)),
                NMAController.modeSelectionKey(modes(3, 4)));
    }

    // --- what the key must unify -----------------------------------------------

    /**
     * The selection arrives from a map's key set, whose iteration order is not something to rely
     * on. Two spellings of one selection must not occupy two cache slots, or the cache would miss
     * on alternate calls and recompute the very thing it exists to avoid.
     */
    @Test
    public void theOrderTheModesArriveInDoesNotMatter() throws IncompleteDataException {
        assertEquals(
                NMAController.modeSelectionKey(modes(1, 2, 3, 4, 5, 6, 10)),
                NMAController.modeSelectionKey(modes(10, 6, 1, 5, 2, 4, 3)));
    }

    @Test
    public void theSameSmallSelectionGivesTheSameKey() throws IncompleteDataException {
        assertEquals(
                NMAController.modeSelectionKey(modes(4, 9)),
                NMAController.modeSelectionKey(modes(9, 4)));
    }

    /** Identity is by mode number: the same mode reached through a different object is the same mode. */
    @Test
    public void modesAreComparedByNumberNotIdentity() throws IncompleteDataException {
        Set<NMA> once = modes(2, 5, 8);
        Set<NMA> again = new LinkedHashSet<>(Arrays.asList(
                new NMA(99, 2, null), new NMA(98, 5, null), new NMA(97, 8, null)));

        assertEquals(NMAController.modeSelectionKey(once), NMAController.modeSelectionKey(again));
    }

    // --- selecting the modes a combination asks for -----------------------------

    /**
     * The combination names modes by NUMBER; the raw fluctuation map holds different {@code NMA}
     * objects for the same modes, so matching has to go through the numbers.
     */
    @Test
    public void modesAreSelectedByNumberNotByObject() throws IncompleteDataException {
        Set<NMA> available = modes(1, 2, 3, 4);

        Set<NMA> selected = NMAController.modesMatchingNumbers(
                available, new HashSet<>(Arrays.asList(2, 4)));

        assertEquals(new HashSet<>(Arrays.asList(2, 4)),
                NMAController.modeSelectionKey(selected));
    }

    @Test
    public void aWantedModeThatWasNeverComputedIsSkipped() throws IncompleteDataException {
        Set<NMA> selected = NMAController.modesMatchingNumbers(
                modes(1, 2), new HashSet<>(Arrays.asList(2, 99)));

        assertEquals(Collections.singleton(2), NMAController.modeSelectionKey(selected));
    }

    /** An empty result is what tells the caller to fall back to every available mode. */
    @Test
    public void nothingMatchingGivesAnEmptySelection() throws IncompleteDataException {
        assertTrue(NMAController.modesMatchingNumbers(
                modes(1, 2, 3), new HashSet<>(Arrays.asList(97, 98))).isEmpty());
    }

    @Test
    public void wantingNothingGivesAnEmptySelection() throws IncompleteDataException {
        assertTrue(NMAController.modesMatchingNumbers(
                modes(1, 2, 3), Collections.<Integer>emptySet()).isEmpty());
    }

    @Test
    public void everyWantedModeIsKept() throws IncompleteDataException {
        Set<NMA> available = modes(3, 6, 9, 12, 15);

        Set<NMA> selected = NMAController.modesMatchingNumbers(
                available, new HashSet<>(Arrays.asList(3, 9, 15)));

        assertEquals(new HashSet<>(Arrays.asList(3, 9, 15)),
                NMAController.modeSelectionKey(selected));
    }
}
