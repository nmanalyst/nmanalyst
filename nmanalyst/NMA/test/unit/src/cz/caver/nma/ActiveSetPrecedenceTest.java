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
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * ONE rule for "the active set" of a structure: the active single mode if set, else the modes of the active
 * combination, else none (round BZ check 10, B3).
 * <p>
 * The controller holds the active single mode and the active combination in two maps that setActiveModeByStruct and
 * setActiveCombinationByStruct keep mutually exclusive. Readers disagreed on which of the two wins if both are set:
 * getActiveModes, the workspace save code, storedActiveModeNumbers, computeTraj, the fluctuation numbers tested the
 * single mode first; refreshHeaderMarks and NMATopComponent.activeModeNumbers tested the combination first.
 * <p>
 * The tests:
 * <ol>
 * <li>{@link #refreshHeaderMarksNeverReadsTheMarksWhileTheOldModeAndTheNewCombinationAreBothSet}: the only place the two
 * coexist inside a call that reads them is setActiveCombinationByStruct (it installs the new combination, refreshes the
 * marks, THEN removes the old single mode). Reachable from the app: a single mode is active and the user selects two or
 * more modes in the list.</li>
 * <li>{@link #everyControllerReaderAgreesOnTheActiveSetEvenWhenBothMapsAreSet}: the rule itself, stated once: a state with
 * both maps set is not reachable through the setters, so it is built through the map, and every controller reader must
 * return the same set (mode first, the side of getActiveModes).</li>
 * </ol>
 */
public class ActiveSetPrecedenceTest {

    private static final int MODE_COUNT = 60;

    private static NMAController controller;

    /**
     * A mode that reports every read and write of its flag together with the state of the two maps at that moment
     * and whether the call came from refreshHeaderMarks.
     */
    private static class RecordingNMA extends NMA {

        static final List<String> LOG = new ArrayList<>();
        static int refreshCallsSeeingBothMaps;
        static Structure watched;

        RecordingNMA(int id, int number, NMAs nmas) throws Exception {
            super(id, number, nmas);
        }

        private static void note(String what, int number) {
            if (watched == null) {
                return;
            }
            boolean fromRefresh = false;
            for (StackTraceElement e : new Throwable().getStackTrace()) {
                if ("refreshHeaderMarks".equals(e.getMethodName())) {
                    fromRefresh = true;
                    break;
                }
            }
            if (!fromRefresh) {
                return;
            }
            boolean mode = controller.getActiveModeByStruct(watched) != null;
            boolean combination = controller.getActiveCombinationByStruct(watched) != null;
            LOG.add("refreshHeaderMarks " + what + " Mode#" + (number + 1) + " while singleMode=" + mode
                    + " combination=" + combination);
            if (mode && combination) {
                refreshCallsSeeingBothMaps++;
            }
        }

        @Override
        public boolean isSelected() {
            note("read", getNumber());
            return super.isSelected();
        }

        @Override
        public boolean setSelected(boolean selected, boolean suppressSelectionEvents) {
            note("write=" + selected, getNumber());
            return super.setSelected(selected, suppressSelectionEvents);
        }
    }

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
                Files.createTempDirectory("nma-active-set-precedence-test").toString());
        controller = new NMAController();
    }

    private static int nextStructureId = 9800;

    private Structure structure;
    private List<NMA> modes;

    @Before
    public void freshStructure() throws Exception {
        structure = new Structure();
        structure.setId(nextStructureId++);
        NMAResult result = new NMAResult(1, structure);
        NMAs nmas = new NMAs(1, result, null);
        modes = new ArrayList<>();
        for (int i = 0; i < MODE_COUNT; i++) {
            modes.add(new RecordingNMA(i, i, nmas));
        }
        controller.setNmaListByStruct(structure, modes);
        controller.getGuiSateMapByStruct().put(structure, new GUIState());
        RecordingNMA.LOG.clear();
        RecordingNMA.refreshCallsSeeingBothMaps = 0;
        RecordingNMA.watched = structure;
    }

    private NMA mode(int displayed) {
        return modes.get(displayed - 1);
    }

    private NMACombination combinationOf(int... displayed) {
        LinkedHashSet<NMA> members = new LinkedHashSet<>();
        for (int d : displayed) {
            members.add(mode(d));
        }
        return new NMACombination(controller.generateNMACombinationId(), structure, members, Color.CYAN);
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

    private static Set<Integer> setOf(Integer... displayed) {
        return new TreeSet<>(Arrays.asList(displayed));
    }

    private Set<Integer> displayedNumbersOf(Set<NMA> active) {
        Set<Integer> numbers = new TreeSet<>();
        for (NMA nma : active) {
            numbers.add(nma.getNumber() + 1);
        }
        return numbers;
    }

    // ------------------------------------------------------------------ 1
    /**
     * A single mode is active; the user selects three modes in the list. userSelectedModeCombinationFromTestList ends in
     * setActiveCombinationByStruct, which must not let refreshHeaderMarks read the maps while the old single mode is
     * still installed next to the new combination.
     */
    @Test
    public void refreshHeaderMarksNeverReadsTheMarksWhileTheOldModeAndTheNewCombinationAreBothSet() {
        controller.setActiveModeByStruct(structure, mode(11), false);
        RecordingNMA.LOG.clear();
        RecordingNMA.refreshCallsSeeingBothMaps = 0;

        controller.setActiveCombinationByStruct(structure, combinationOf(30, 31, 32), false, false);

        // the outcome was always right (the trailing refresh in removeModeInActiveModeStructMap repairs it) ...
        assertEquals(setOf(30, 31, 32), marks());
        // ... but no refresh may have run inside the window
        assertEquals("refreshHeaderMarks read/wrote flags while singleMode and combination were both set:\n"
                + String.join("\n", firstOf(RecordingNMA.LOG, 6)),
                0, RecordingNMA.refreshCallsSeeingBothMaps);
    }

    /**
     * The other direction has no window at refresh time: setActiveModeByStruct removes the combination before its first
     * refresh. Pinned so the fix of the test above does not have to touch it.
     */
    @Test
    public void theCombinationToSingleModeDirectionHasNoRefreshInsideItsWindow() {
        controller.setActiveCombinationByStruct(structure, combinationOf(30, 31, 32), false, false);
        RecordingNMA.LOG.clear();
        RecordingNMA.refreshCallsSeeingBothMaps = 0;

        controller.setActiveModeByStruct(structure, mode(20), false);

        assertEquals(setOf(20), marks());
        assertEquals(0, RecordingNMA.refreshCallsSeeingBothMaps);
    }

    // ------------------------------------------------------------------ 2
    /**
     * One rule: with both maps set (built through the map, not reachable through the setters) every reader of the
     * controller must give the same active set. The rule of record is MODE FIRST, the side of getActiveModes,
     * storedActiveModeNumbers, the save code, computeTraj and the fluctuation numbers.
     */
    @Test
    public void everyControllerReaderAgreesOnTheActiveSetEvenWhenBothMapsAreSet() {
        controller.setActiveModeByStruct(structure, mode(11), false);
        controller.getActiveCombinationStructMap().put(structure, combinationOf(30, 31, 32));

        Set<Integer> byGetActiveModes = displayedNumbersOf(controller.getActiveModes(structure));
        controller.refreshHeaderMarks(structure);
        Set<Integer> byMarks = marks();

        assertEquals("getActiveModes says " + byGetActiveModes + ", the header marks say " + byMarks,
                byGetActiveModes, byMarks);
    }

    private static List<String> firstOf(List<String> all, int n) {
        return all.subList(0, Math.min(n, all.size()));
    }
}
