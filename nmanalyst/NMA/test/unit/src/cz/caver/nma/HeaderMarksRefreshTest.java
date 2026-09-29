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
import cz.caver.nma.util.LoadingContextManager;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.awt.Color;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * {@link NMAController#refreshHeaderMarks} itself: what it writes, what it must not do, and when it
 * defers. The step-by-step behaviour of the widgets' entry points is
 * {@link HeaderMarksFollowActiveSetTest}; this class pins the method they all end in.
 */
public class HeaderMarksRefreshTest {

    private static final int MODE_COUNT = 40;

    private static NMAController controller;

    /**
     * An NMA that counts the selection callbacks. A write that goes through the silent primitive
     * must not reach {@code onSelectionChanged}: that callback is what synchronizes the Mode
     * Selection list and, from there, the active set, so a refresh that reached it could change the
     * set it is refreshing from.
     */
    private static class CountingNMA extends NMA {

        int selectionCallbacks;

        CountingNMA(int id, int number, NMAs nmas) throws Exception {
            super(id, number, nmas);
        }

        @Override
        protected void onSelectionChanged() {
            selectionCallbacks++;
        }
    }

    @BeforeClass
    public static void installControllersWithoutBootingTheModuleSystem() throws Exception {
        // This class can run before any class that builds atoms. Chemistry's static initializer asks
        // the module system which module owns it and fails once the controllers below are installed,
        // and a failed initializer fails every later class that builds an atom. Initialize it first.
        Class.forName("com.caversoft.structure.chemistry.Chemistry");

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
                Files.createTempDirectory("nma-header-refresh-test").toString());

        controller = new NMAController();
    }

    private static int nextStructureId = 9700;

    private Structure structure;
    private List<CountingNMA> modes;

    @Before
    public void freshStructureWithItsHeaderList() throws Exception {
        structure = new Structure();
        structure.setId(nextStructureId++);
        modes = newModes(structure);
        controller.setNmaListByStruct(structure, new ArrayList<NMA>(modes));
    }

    private static List<CountingNMA> newModes(Structure forStructure) throws Exception {
        NMAResult result = new NMAResult(1, forStructure);
        NMAs nmas = new NMAs(1, result, null);
        List<CountingNMA> list = new ArrayList<>();
        for (int i = 0; i < MODE_COUNT; i++) {
            list.add(new CountingNMA(i, i, nmas));
        }
        return list;
    }

    // ---- helpers ----
    private NMACombination combinationOf(List<? extends NMA> pool, int... displayed) {
        LinkedHashSet<NMA> members = new LinkedHashSet<>();
        for (int d : displayed) {
            members.add(pool.get(d - 1));
        }
        return new NMACombination(controller.generateNMACombinationId(), structure, members, Color.CYAN);
    }

    /**
     * Displayed numbers of the header list's objects whose flag is set.
     */
    private Set<Integer> marks() {
        Set<Integer> marked = new TreeSet<>();
        for (NMA nma : controller.getNmaListByStruct(structure)) {
            if (nma.isSelected()) {
                marked.add(nma.getNumber() + 1);
            }
        }
        return marked;
    }

    private static Set<Integer> setOf(Integer... displayed) {
        return new TreeSet<>(Arrays.asList(displayed));
    }

    private void markStale(int... displayed) {
        for (int d : displayed) {
            modes.get(d - 1).setSelected(true, true);
        }
    }

    private void setActiveCombinationInTheMapOnly(int... displayed) {
        controller.getActiveCombinationStructMap().put(structure, combinationOf(modes, displayed));
    }

    // ---- what it writes ----
    @Test
    public void everyFlagOfTheHeaderListIsRewrittenFromTheActiveCombination() {
        markStale(1, 2, 3, 20);
        setActiveCombinationInTheMapOnly(11, 33, 36);

        controller.refreshHeaderMarks(structure);

        assertEquals(setOf(11, 33, 36), marks());
    }

    @Test
    public void aSingleActiveModeIsTheOnlyMark() {
        markStale(5, 6, 7);
        controller.getActiveCombinationStructMap().remove(structure);
        controller.setActiveModeByStruct(structure, modes.get(10), false);

        controller.refreshHeaderMarks(structure);

        assertEquals(setOf(11), marks());
    }

    @Test
    public void nothingActiveClearsEveryMark() {
        markStale(1, 2, 3, 40);
        controller.getActiveCombinationStructMap().remove(structure);
        controller.removeModeInActiveModeStructMap(structure, false);

        controller.refreshHeaderMarks(structure);

        assertEquals(setOf(), marks());
    }

    @Test
    public void everyModeInsideTheSpanButNotActiveIsUnmarked() {
        setActiveCombinationInTheMapOnly(11, 33, 36);
        controller.refreshHeaderMarks(structure);

        assertFalse("Mode#34 lies between 33 and 36 but is not active", modes.get(33).isSelected());
        assertFalse(modes.get(34).isSelected());
    }

    @Test
    public void theWholeRangeMarksEveryModeOfIt() {
        int[] range = new int[34];
        for (int i = 0; i < range.length; i++) {
            range[i] = 7 + i;
        }
        setActiveCombinationInTheMapOnly(range);

        controller.refreshHeaderMarks(structure);

        assertEquals(34, marks().size());
        assertTrue(modes.get(6).isSelected());
        assertTrue(modes.get(39).isSelected());
        assertFalse(modes.get(5).isSelected());
    }

    @Test
    public void refreshingTwiceChangesNothing() {
        setActiveCombinationInTheMapOnly(11, 33, 36);
        controller.refreshHeaderMarks(structure);
        Set<Integer> first = marks();

        controller.refreshHeaderMarks(structure);

        assertEquals(first, marks());
    }

    // ---- what it must not do ----
    @Test
    public void noSelectionCallbackFiresSoTheRefreshCannotChangeTheSetItRefreshesFrom() {
        markStale(1, 2, 3);
        setActiveCombinationInTheMapOnly(11, 33, 36);

        controller.refreshHeaderMarks(structure);

        int callbacks = 0;
        for (CountingNMA nma : modes) {
            callbacks += nma.selectionCallbacks;
        }
        assertEquals("flags changed (3 cleared, 3 set) and no callback fired", 0, callbacks);
        assertEquals(setOf(11, 33, 36), marks());
    }

    @Test
    public void aStructureWithNoModeListAndANullStructureAreLeftAlone() {
        controller.refreshHeaderMarks(null);

        Structure unknown = new Structure();
        unknown.setId(nextStructureId++);
        controller.refreshHeaderMarks(unknown);
    }

    // ---- objects of another result ----
    /**
     * A chain change that restores a cached result installs that result's NMA objects as the active
     * set without replacing the structure's mode list, so the header renderer keeps reading the old
     * list. The marks must land on the objects the header reads, found by mode number.
     */
    @Test
    public void marksLandOnTheHeaderListEvenWhenTheActiveSetHoldsTheObjectsOfAnotherResult() throws Exception {
        List<CountingNMA> restored = newModes(structure);
        markStale(1, 2, 3);
        controller.getActiveCombinationStructMap().put(structure, combinationOf(restored, 11, 33, 36));

        controller.refreshHeaderMarks(structure);

        assertEquals("the header list's own objects carry the marks", setOf(11, 33, 36), marks());
        assertTrue("the active objects carry them too", restored.get(10).isSelected());
        assertFalse(restored.get(0).isSelected());
    }

    // ---- loading ----
    @Test
    public void nothingIsWrittenWhileTheWorkspaceLoadsAndTheRefreshAfterItIsExact() {
        LoadingContextManager loading = LoadingContextManager.getInstance();
        markStale(1, 2, 3);
        setActiveCombinationInTheMapOnly(11, 33, 36);
        loading.startWorkspaceLoading();
        try {
            controller.refreshHeaderMarks(structure);

            assertEquals("deferred as the silent primitive defers: the flags are as they were",
                    setOf(1, 2, 3), marks());
        } finally {
            loading.endWorkspaceLoading();
            loading.clearAllPendingStates();
        }

        controller.refreshHeaderMarks(structure);

        assertEquals(setOf(11, 33, 36), marks());
    }

    @Test
    public void nothingIsWrittenWhileTheGlobalLoadingFlagIsSet() {
        markStale(1, 2, 3);
        setActiveCombinationInTheMapOnly(11, 33, 36);
        controller.setGlobalLoadingFromWorkspace(true);
        try {
            controller.refreshHeaderMarks(structure);

            assertEquals(setOf(1, 2, 3), marks());
        } finally {
            controller.setGlobalLoadingFromWorkspace(false);
            LoadingContextManager.getInstance().clearAllPendingStates();
        }
    }

    /**
     * The end of a workspace load runs one refresh per structure, after the loading flags are
     * cleared, for the refreshes that were skipped while they were set.
     */
    @Test
    public void theEndOfALoadRefreshesEveryStructureThatHasAModeList() throws Exception {
        StructureController structures = Lookup.getDefault().lookup(StructureController.class);
        structures.getStructures().add(structure);
        try {
            markStale(1, 2, 3);
            setActiveCombinationInTheMapOnly(11, 33, 36);
            controller.setGlobalLoadingFromWorkspace(true);
            controller.refreshHeaderMarks(structure);
            assertEquals("skipped while loading", setOf(1, 2, 3), marks());
            controller.setGlobalLoadingFromWorkspace(false);

            Method endOfLoad = NMAController.class.getDeclaredMethod("refreshHeaderMarksForLoadedStructures");
            endOfLoad.setAccessible(true);
            endOfLoad.invoke(controller);

            assertEquals(setOf(11, 33, 36), marks());
        } finally {
            controller.setGlobalLoadingFromWorkspace(false);
            LoadingContextManager.getInstance().clearAllPendingStates();
            structures.getStructures().remove(structure);
        }
    }
}
