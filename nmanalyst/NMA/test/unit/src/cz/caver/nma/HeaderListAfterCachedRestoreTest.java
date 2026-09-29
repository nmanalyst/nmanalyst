package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.awt.Color;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.fail;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * The SNMV header renderer reads the structure's mode list ({@link NMAController#getNmaListByStruct}), through
 * NMADataset.getColumnKeyDataItem. Compute, import and workspace load all leave that list holding the objects of
 * the result they install. A chain change that restores a CACHED result (NMATopComponent.restoreCachedNMAResult)
 * installs that result as the latest one, as the source of the Mode Selection list and as the owner of the active
 * mode or combination (updateActiveModeReferencesForChain), and used to leave the list holding the objects of the
 * result computed last. The header then read one result while the list, the active set and the sliders held
 * another: a click on a header handed the Mode Selection list an object it does not hold, and columns beyond the
 * old result's mode count fell back to a generic item.
 * <p>
 * The results below are for one structure, as after two computes with different chains. The "computed" result is
 * the one whose objects the list holds (compute sets it); "cached" is the one restored from the cache. Modes are
 * named by their DISPLAYED number ("Mode#11"); {@code NMA.getNumber()} is one less.
 */
public class HeaderListAfterCachedRestoreTest {

    private static final int MODE_COUNT = 40;

    private static NMAController controller;

    @BeforeClass
    public static void installControllersWithoutBootingTheModuleSystem() throws Exception {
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
                Files.createTempDirectory("nma-header-list-restore-test").toString());

        controller = new NMAController();
    }

    private static int nextStructureId = 9900;

    private Structure structure;
    private NMAResult computed;
    private NMAResult cached;

    @Before
    public void twoResultsOfOneStructureAndTheListOfTheComputedOne() throws Exception {
        structure = new Structure();
        structure.setId(nextStructureId++);
        computed = newResult(structure, 1, 100, MODE_COUNT, "B");
        cached = newResult(structure, 2, 200, MODE_COUNT, "A");
        // What compute (NMAController 19439) and import (2025) do: the list is the new result's objects.
        controller.setNmaListByStruct(structure, computed.getNMAs().getNMAList());
    }

    // ---- fixtures ----
    /**
     * A result of {@code count} modes numbered from zero, with internal ids from {@code firstId}: another
     * result of the same structure never shares an id or an object with this one.
     */
    private static NMAResult newResult(Structure forStructure, int resultId, int firstId, int count,
            String... chains) throws Exception {
        NMAResult result = new NMAResult(resultId, forStructure);
        NMAs nmas = new NMAs(resultId, result, null);
        result.setNMAs(nmas);
        for (int i = 0; i < count; i++) {
            nmas.add(new NMA(firstId + i, i, nmas));
        }
        nmas.setComputedForChainList(new ArrayList<>(Arrays.asList(chains)));
        return result;
    }

    private NMACombination combinationOf(NMAResult from, int... displayed) {
        LinkedHashSet<NMA> members = new LinkedHashSet<>();
        for (int d : displayed) {
            members.add(from.getNMAs().getNMAList().get(d - 1));
        }
        return new NMACombination(controller.generateNMACombinationId(), structure, members, Color.CYAN);
    }

    private static Set<Integer> setOf(Integer... displayed) {
        return new TreeSet<>(Arrays.asList(displayed));
    }

    private static Set<Integer> flagged(List<NMA> modes) {
        Set<Integer> marked = new TreeSet<>();
        for (NMA nma : modes) {
            if (nma.isSelected()) {
                marked.add(nma.getNumber() + 1);
            }
        }
        return marked;
    }

    /**
     * Same object, and on failure say which one each side is: two modes of one number print alike, so the
     * internal id (unique per object) is what tells the results apart.
     */
    private static void assertIdentical(String message, NMA expected, NMA actual) {
        if (expected != actual) {
            fail(message + ": expected the object with internal id " + expected.getInternalId()
                    + " but the list holds the object with internal id "
                    + (actual == null ? "none" : String.valueOf(actual.getInternalId())));
        }
    }

    /**
     * The list the header renderer reads must be, element for element, the objects of {@code result}.
     */
    private void assertHeaderListIs(String why, NMAResult result) {
        List<NMA> header = NMAController.getNmaListByStruct(structure);
        List<NMA> expected = result.getNMAs().getNMAList();
        assertNotNull(why + ": the structure has no mode list", header);
        assertEquals(why + ": mode count of the list", expected.size(), header.size());
        for (int i = 0; i < expected.size(); i++) {
            assertIdentical(why + ": Mode#" + (i + 1) + " of the list must be the object of the restored result",
                    expected.get(i), header.get(i));
        }
    }

    // ---- the list follows the restored result ----
    @Test
    public void theHeaderListHoldsTheRestoredResultsObjectsWhenACombinationIsActive() {
        controller.setActiveCombinationByStruct(structure, combinationOf(computed, 11, 33, 36), false, false);

        controller.updateActiveModeReferencesForChain(structure, cached);

        assertHeaderListIs("active combination", cached);
    }

    @Test
    public void theHeaderListHoldsTheRestoredResultsObjectsWhenASingleModeIsActive() {
        controller.setActiveModeByStruct(structure, computed.getNMAs().getNMAList().get(10), false);

        controller.updateActiveModeReferencesForChain(structure, cached);

        assertHeaderListIs("active single mode", cached);
    }

    @Test
    public void theHeaderListHoldsTheRestoredResultsObjectsWhenNothingIsActive() {
        // The invalid-memoization branch of restoreCachedNMAResult has cleared the active set first.
        controller.updateActiveModeReferencesForChain(structure, cached);

        assertHeaderListIs("nothing active", cached);
    }

    @Test
    public void theHeaderListHasAsManyModesAsTheRestoredResultWhenTheChainSetsDiffer() throws Exception {
        // Another chain set is another number of C-alpha atoms, so another number of modes.
        NMAResult larger = newResult(structure, 3, 300, 60, "A", "B");
        controller.setActiveCombinationByStruct(structure, combinationOf(computed, 11, 33, 36), false, false);

        controller.updateActiveModeReferencesForChain(structure, larger);

        assertHeaderListIs("60 modes restored over a list of 40", larger);
    }

    /**
     * NMADataset.getColumnKeyDataItem resolves a chart column to a mode by scanning the list for the mode's
     * number. Whatever it finds is what the header shape draws and what a click on the header hands on.
     */
    @Test
    public void theObjectTheHeaderResolvesForAColumnIsTheObjectTheActiveSetHolds() {
        controller.setActiveCombinationByStruct(structure, combinationOf(computed, 11, 33, 36), false, false);

        controller.updateActiveModeReferencesForChain(structure, cached);

        NMACombination active = controller.getActiveCombinationByStruct(structure);
        for (NMA activeMode : active.getNmaSet()) {
            NMA resolved = null;
            for (NMA mode : NMAController.getNmaListByStruct(structure)) {
                if ((double) mode.getNumber() == (double) activeMode.getNumber()) {
                    resolved = mode;
                    break;
                }
            }
            assertIdentical("column " + (activeMode.getNumber() + 1) + " must resolve to the active object",
                    activeMode, resolved);
        }
    }

    // ---- the marks stay right (guards, true before and after the fix) ----
    @Test
    public void theMarksTheUserSeesStillEqualTheActiveSetAfterTheRestore() {
        controller.setActiveCombinationByStruct(structure, combinationOf(computed, 11, 33, 36), false, false);

        controller.updateActiveModeReferencesForChain(structure, cached);

        assertEquals("the header list's objects carry the marks", setOf(11, 33, 36),
                flagged(NMAController.getNmaListByStruct(structure)));
        assertEquals("the active objects carry them too", setOf(11, 33, 36),
                flagged(new ArrayList<>(controller.getActiveCombinationByStruct(structure).getNmaSet())));
    }

    /**
     * The objects of a result carry the flags they were left with the last time that result was active. Once
     * the list holds them the header shows them, so the swap has to rewrite the flags of the new list from the
     * active set, here empty. A list swap that does not shows three marks with nothing active.
     */
    @Test
    public void noStaleMarkShowsWhenTheRestoredObjectsWereFlaggedEarlierAndNothingIsActive() {
        for (int displayed : new int[]{11, 33, 36}) {
            cached.getNMAs().getNMAList().get(displayed - 1).setSelected(true, true);
        }

        controller.updateActiveModeReferencesForChain(structure, cached);

        assertEquals("nothing is active, so no header carries a mark", setOf(),
                flagged(NMAController.getNmaListByStruct(structure)));
    }

    @Test
    public void anActiveModeTheRestoredResultLacksIsClearedAndLeavesNoMark() throws Exception {
        NMAResult smaller = newResult(structure, 3, 300, 30, "A");
        controller.setActiveModeByStruct(structure, computed.getNMAs().getNMAList().get(34), false);

        // The emptied set is announced (activeNMACombinationsChanged(null)); without the platform the render
        // manager the announcement ends in is absent, so that NullPointerException alone is expected.
        try {
            controller.updateActiveModeReferencesForChain(structure, smaller);
        } catch (NullPointerException e) {
            if (!"changedRenderManager".equals(e.getStackTrace()[0].getMethodName())) {
                throw e;
            }
        }

        assertNull("Mode#35 does not exist in a result of 30 modes", controller.getActiveModeByStruct(structure));
        assertEquals(setOf(), flagged(NMAController.getNmaListByStruct(structure)));
    }

    /**
     * Computing again with the same chains is a cache hit on the very result the list already holds: nothing
     * may change.
     */
    @Test
    public void restoringTheVeryResultTheListAlreadyHoldsLeavesTheListAndTheMarksAsTheyWere() {
        controller.setActiveCombinationByStruct(structure, combinationOf(computed, 11, 33, 36), false, false);

        controller.updateActiveModeReferencesForChain(structure, computed);

        assertHeaderListIs("same result restored", computed);
        assertEquals(setOf(11, 33, 36), flagged(NMAController.getNmaListByStruct(structure)));
    }

    // ---- the static map is shared by all structures ----
    @Test
    public void aRestoreForOneStructureLeavesTheListOfAnotherStructureAlone() throws Exception {
        Structure other = new Structure();
        other.setId(nextStructureId++);
        NMAResult othersResult = newResult(other, 9, 900, MODE_COUNT, "A");
        controller.setNmaListByStruct(other, othersResult.getNMAs().getNMAList());

        controller.updateActiveModeReferencesForChain(structure, cached);

        List<NMA> othersList = NMAController.getNmaListByStruct(other);
        assertEquals(MODE_COUNT, othersList.size());
        for (int i = 0; i < MODE_COUNT; i++) {
            assertSame(othersResult.getNMAs().getNMAList().get(i), othersList.get(i));
        }
    }
}
