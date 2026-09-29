package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.nma.gui.GUIState;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import cz.caver.visualization.IDataType;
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
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * OPTION 2 of Round BZ check 10 part B2 (chosen on 29 Sep 2026): the last active mode cannot be removed by emptying
 * the Mode Selection list. The guard is at the top of NMAController.userClearedSelection, the one method
 * NMATopComponent's list listener calls when the list holds no selection. Two gestures reach it: a Cmd-click (Ctrl-click
 * off macOS) on the last selected list item, and an Option-click on the header of the last active mode (NMA.toggleSelect flips the mode's flag,
 * NMA.onSelectionChanged -> synchronizeListSelectionForNMA removes the list item, the same listener).
 * <p>
 * The caller (handleTestListSelValueChanged) already re-selects the list from the active set and re-syncs the
 * slider right after userClearedSelection returns (updateSharedListSelection, syncSliderFromActiveSelection), so
 * the guard only has to leave the set alone and write the header flag back.
 */
public class EmptiedListOption2Test {

    private static final int MODE_COUNT = 106;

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
                Files.createTempDirectory("nma-last-active-mode-test").toString());
        controller = new NMAController();
    }

    private static int nextStructureId = 9850;

    private Structure structure;
    private List<NMA> modes;
    private final List<String> announcements = new ArrayList<>();
    private NMACombinationListener listener;

    @Before
    public void freshStructureAndListener() throws Exception {
        structure = new Structure();
        structure.setId(nextStructureId++);
        NMAResult result = new NMAResult(1, structure);
        NMAs nmas = new NMAs(1, result, null);
        modes = new ArrayList<>();
        for (int i = 0; i < MODE_COUNT; i++) {
            modes.add(new NMA(i, i, nmas));
        }
        controller.setNmaListByStruct(structure, modes);
        controller.getGuiSateMapByStruct().put(structure, new GUIState());

        announcements.clear();
        listener = new NMACombinationListener() {
            @Override
            public void activeNMACombinationsChanged(NMACombinationEvent e) {
                if (e.getStructure() != null && e.getStructure().equals(structure)) {
                    announcements.add(e.getNMACombination() == null ? "null" : "combination");
                }
            }

            @Override
            public void activeNMACombinationSetsChanged() {
            }

            @Override
            public IDataType getDataType() {
                return null;
            }

            @Override
            public void onDatasetReplaced(IDataType visType,
                    cz.caver.visualization.dataset.IDataset<? extends cz.caver.visualization.dataitem.interfaces.IDataItem_OLD> dataset) {
            }
        };
        controller.registerListener(listener);
    }

    @After
    public void removeListener() {
        controller.removeListener(listener);
    }

    private NMA mode(int displayed) {
        return modes.get(displayed - 1);
    }

    private void activateCombination(int firstDisplayed, int lastDisplayed) {
        LinkedHashSet<NMA> members = new LinkedHashSet<>();
        for (int d = firstDisplayed; d <= lastDisplayed; d++) {
            members.add(mode(d));
        }
        controller.setActiveCombinationByStruct(structure,
                new NMACombination(controller.generateNMACombinationId(), structure, members, Color.CYAN),
                false, false);
    }

    private Set<Integer> activeModes() {
        Set<Integer> active = new TreeSet<>();
        for (NMA nma : controller.getActiveModes(structure)) {
            active.add(nma.getNumber() + 1);
        }
        return active;
    }

    private Set<Integer> marks() {
        Set<Integer> marked = new TreeSet<>();
        for (NMA nma : controller.getNmaListByStruct(structure)) {
            if (nma.isSelected()) {
                marked.add(nma.getNumber() + 1);
            }
        }
        return marked;
    }

    private static void quietly(Runnable action) {
        try {
            action.run();
        } catch (NullPointerException e) {
            StackTraceElement[] trace = e.getStackTrace();
            boolean fromEventFiring = trace.length > 0
                    && (trace[0].getMethodName().startsWith("changed") || trace[0].getMethodName().startsWith("fire"));
            if (!fromEventFiring) {
                throw e;
            }
        }
    }

    private void emptyTheList() {
        quietly(() -> controller.userClearedSelection(structure, new ArrayList<NMA>()));
    }

    @Test
    public void theLastActiveModeSurvivesAnEmptiedList() {
        quietly(() -> controller.setActiveModeByStruct(structure, mode(8), false));

        emptyTheList();

        assertEquals("a Cmd-click on the last selected item must not remove the last active mode",
                new TreeSet<>(Arrays.asList(8)), activeModes());
        assertEquals(new TreeSet<>(Arrays.asList(8)), marks());
    }

    @Test
    public void theActiveCombinationSurvivesAnEmptiedList() {
        activateCombination(7, 20);
        Set<Integer> before = activeModes();

        emptyTheList();

        assertEquals(before, activeModes());
        assertEquals(before, marks());
    }

    @Test
    public void anOptionClickOnTheHeaderOfTheLastActiveModeGetsItsMarkBack() {
        quietly(() -> controller.setActiveModeByStruct(structure, mode(8), false));
        // What NMA.toggleSelect does before the list listener runs: the flag is flipped off.
        mode(8).setSelected(false, true);
        assertTrue("fixture: the click flipped the mark off", marks().isEmpty());

        emptyTheList();

        assertEquals(new TreeSet<>(Arrays.asList(8)), activeModes());
        assertEquals("header marks equal the active set again", new TreeSet<>(Arrays.asList(8)), marks());
    }

    @Test
    public void theGuardAnnouncesNothingBecauseNothingChanged() {
        quietly(() -> controller.setActiveModeByStruct(structure, mode(8), false));
        announcements.clear();

        emptyTheList();

        assertTrue("the set did not change: " + announcements, announcements.isEmpty());
    }

    @Test
    public void anAlreadyEmptySetStaysEmptyWithoutAnyGuardInTheWay() {
        emptyTheList();

        assertEquals(new TreeSet<Integer>(), activeModes());
        assertTrue(marks().isEmpty());
    }

    @Test
    public void everyOtherPathToAnEmptySetIsUntouched() {
        // The spinner and slider paths, a chain change, the load and the compute all empty the set
        // through removeActiveCombination and removeModeInActiveModeStructMap directly, never through the
        // list listener: the guard must not reach them.
        activateCombination(7, 20);
        controller.removeActiveCombination(structure, false);
        controller.removeModeInActiveModeStructMap(structure, false);

        assertEquals(new TreeSet<Integer>(), activeModes());
        assertTrue(marks().isEmpty());
    }
}
