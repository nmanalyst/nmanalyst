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
import static org.junit.Assert.assertNotNull;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * The blue mark on an SNMV column header is the per-mode flag {@code NMA.selected}. It must equal the
 * mode's membership in the structure's ACTIVE set after every change of that set, whichever path made
 * the change. Pierre's session of 28 September (log_2026-09-28-22-10-55) left 22 marked modes that
 * were not active after two spinner edits: the spinner path removes the old combination before it
 * sets the new one, so the deselect of the previous combination never ran.
 * <p>
 * The sequence below is that session's E0 to E10, with the spinner edits (E3, E4) once as spinner
 * edits and once as slider drags. Each step drives the controller through the same public entry
 * points the widgets call, and asserts every mode's flag against the active set. Modes are named by
 * their DISPLAYED number ("Mode#11"); {@code NMA.getNumber()} is one less.
 * <p>
 * Events are not fired ({@code fireEvent=false}) where the entry point allows it: a fired event
 * needs the render manager, which does not exist without the platform, and it fires after every flag
 * write, so it changes nothing this test looks at. The two entry points that always fire
 * ({@code updateActiveModeOrCombinationFromSlider}) are run through {@link #quietly}.
 */
public class HeaderMarksFollowActiveSetTest {

    private static final int MODE_COUNT = 106;

    private static NMAController controller;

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
                Files.createTempDirectory("nma-header-marks-test").toString());

        controller = new NMAController();
    }

    private static int nextStructureId = 9600;

    private Structure structure;
    private List<NMA> modes;

    @Before
    public void freshStructureWithHundredAndSixModes() throws Exception {
        structure = new Structure();
        structure.setId(nextStructureId++);
        NMAResult result = new NMAResult(1, structure);
        NMAs nmas = new NMAs(1, result, null);
        modes = new ArrayList<>();
        for (int i = 0; i < MODE_COUNT; i++) {
            modes.add(new NMA(i, i, nmas));
        }
        // The list the header renderer reads, as after a compute: the very objects written below.
        controller.setNmaListByStruct(structure, modes);
        controller.getGuiSateMapByStruct().put(structure, new GUIState());
    }

    // ---- fixture helpers ----
    private NMA mode(int displayed) {
        return modes.get(displayed - 1);
    }

    private List<NMA> range(int firstDisplayed, int lastDisplayed) {
        List<NMA> result = new ArrayList<>();
        for (int d = firstDisplayed; d <= lastDisplayed; d++) {
            result.add(mode(d));
        }
        return result;
    }

    private List<NMA> modesOf(int... displayed) {
        List<NMA> result = new ArrayList<>();
        for (int d : displayed) {
            result.add(mode(d));
        }
        return result;
    }

    private NMACombination combinationOf(List<NMA> members) {
        return new NMACombination(controller.generateNMACombinationId(), structure,
                new LinkedHashSet<>(members), Color.CYAN);
    }

    /**
     * Displayed numbers of the modes whose header carries the mark.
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

    /**
     * Displayed numbers of the active modes: the combination's, else the single mode's.
     */
    private Set<Integer> activeModes() {
        Set<Integer> active = new TreeSet<>();
        NMACombination combination = controller.getActiveCombinationByStruct(structure);
        NMA single = controller.getActiveModeByStruct(structure);
        if (combination != null) {
            for (NMA nma : combination.getNmaSet()) {
                active.add(nma.getNumber() + 1);
            }
        } else if (single != null) {
            active.add(single.getNumber() + 1);
        }
        return active;
    }

    private void assertMarksAreTheActiveSet(String step) {
        assertEquals(step + ": every mode's flag must equal its membership in the active set",
                activeModes(), marks());
    }

    /**
     * Runs an entry point that fires an event. The event needs the render manager, so it throws a
     * NullPointerException from a fire/changed method AFTER every flag has been written; that one is
     * swallowed, anything else is a failure.
     */
    private static void quietly(Runnable action) {
        try {
            action.run();
        } catch (NullPointerException e) {
            StackTraceElement[] trace = e.getStackTrace();
            boolean fromEventFiring = trace.length > 0
                    && (trace[0].getMethodName().startsWith("changed")
                    || trace[0].getMethodName().startsWith("fire"));
            if (!fromEventFiring) {
                throw e;
            }
        }
    }

    // ---- the widgets' entry points, statement for statement ----
    /**
     * The controller's own runtime selection logic, the trailing statement of
     * updateModeRangeSliderWithSync and userSelectedModeCombinationFromTestList (private, so by
     * reflection).
     */
    private void applyRuntimeSelectionLogic() throws Exception {
        NMACombination active = controller.getActiveCombinationByStruct(structure);
        if (active != null) {
            Method method = NMAController.class.getDeclaredMethod("applyRuntimeSelectionLogic",
                    Structure.class, NMACombination.class);
            method.setAccessible(true);
            method.invoke(controller, structure, active);
        }
    }

    /**
     * A drag of the range slider, released: NMATopComponent.modeRangeSliderStateChanged calls
     * updateModeRangeSliderWithSync, whose active-set statements are these two.
     */
    private void drag(int lower, int upper) throws Exception {
        quietly(() -> controller.updateActiveModeOrCombinationFromSlider(structure, range(lower, upper)));
        applyRuntimeSelectionLogic();
    }

    /**
     * A typed edit of a spinner: NMATopComponent.handleSliderInteractionSubMethod removes the old
     * combination and the old single mode FIRST, then sets the new one.
     */
    private void spinner(int lower, int upper) {
        if (controller.getActiveCombinationByStruct(structure) != null) {
            controller.removeActiveCombination(structure, false);
        }
        if (controller.getActiveModeByStruct(structure) != null) {
            controller.removeModeInActiveModeStructMap(structure, false);
        }
        if (lower == upper) {
            controller.setActiveModeByStruct(structure, mode(lower), false);
        } else {
            NMACombination combination = combinationOf(range(lower, upper));
            controller.setActiveCombinationByStruct(structure, combination, false, false);
            // The second call, with fireEvent=true (NMATopComponent 4670), fires after the writes.
            quietly(() -> controller.setActiveCombinationByStruct(structure, combination, true, false));
        }
    }

    /**
     * A click on one mode in the Mode Selection list.
     */
    private void listSingle(int displayed) {
        quietly(() -> controller.userSelectedSingleModeFromTestList(structure, mode(displayed), displayed - 1));
    }

    /**
     * Two or more modes selected in the Mode Selection list:
     * userSelectedModeCombinationFromTestList = replaceOrCreateModeListInActiveCombination, then the
     * runtime selection logic.
     */
    private void listCombination(int... displayed) throws Exception {
        controller.replaceOrCreateModeListInActiveCombination(structure, modesOf(displayed), false, false);
        applyRuntimeSelectionLogic();
    }

    /**
     * The workspace restored the combination (post-load), as E0.
     */
    private void restore(int... displayed) {
        controller.setActiveCombinationByStruct(structure, combinationOf(modesOf(displayed)), false, true);
    }

    // ---- the sequence ----
    /**
     * E0 to E10 of check 9 B3, the two range edits as SPINNER edits (the path that left 22 stale
     * marks).
     */
    @Test
    public void spinnerEditsLeaveEveryFlagEqualToItsMembershipAtEveryStep() throws Exception {
        restore(11, 33, 36, 61, 63, 69);
        assertMarksAreTheActiveSet("E0 restored {11,33,36,61,63,69}");
        assertEquals(new TreeSet<>(Arrays.asList(11, 33, 36, 61, 63, 69)), marks());

        drag(11, 106);
        assertMarksAreTheActiveSet("E1 drag 11 to 106");

        drag(7, 106);
        assertMarksAreTheActiveSet("E2 drag 7 to 106");
        assertEquals("7 to 106 is 100 modes, 100 marks", 100, marks().size());

        spinner(7, 70);
        assertMarksAreTheActiveSet("E3 spinner 7 to 70");
        assertEquals(64, marks().size());

        spinner(30, 70);
        assertMarksAreTheActiveSet("E4 spinner 30 to 70");
        assertEquals("the spinner edit must not leave the 22 marks of modes 7 to 29 behind",
                41, marks().size());

        finishWithTheListSequence();
    }

    /**
     * The same sequence with E3 and E4 as slider DRAGS (the path that always worked).
     */
    @Test
    public void slidersDraggedInsteadOfTypedLeaveEveryFlagEqualToItsMembershipAtEveryStep() throws Exception {
        restore(11, 33, 36, 61, 63, 69);
        assertMarksAreTheActiveSet("E0 restored");

        drag(11, 106);
        assertMarksAreTheActiveSet("E1 drag 11 to 106");

        drag(7, 106);
        assertMarksAreTheActiveSet("E2 drag 7 to 106");
        assertEquals(100, marks().size());

        drag(7, 70);
        assertMarksAreTheActiveSet("E3 drag 7 to 70");
        assertEquals(64, marks().size());

        drag(30, 70);
        assertMarksAreTheActiveSet("E4 drag 30 to 70");
        assertEquals(41, marks().size());

        finishWithTheListSequence();
    }

    /**
     * E5 to E10, the same after either variant of E3 and E4: Mode#11 alone, then Mode#33 added and
     * Mode#36, then Mode#11 removed, then added again.
     */
    private void finishWithTheListSequence() throws Exception {
        listSingle(11);
        assertMarksAreTheActiveSet("E5 Mode#11 alone");
        assertEquals(new TreeSet<>(Arrays.asList(11)), marks());

        listSingle(33);
        assertMarksAreTheActiveSet("E6 Mode#33 alone replaces Mode#11");
        assertEquals(new TreeSet<>(Arrays.asList(33)), marks());

        listCombination(11, 33);
        assertMarksAreTheActiveSet("E7 list {11,33}");

        listCombination(11, 33, 36);
        assertMarksAreTheActiveSet("E8 list {11,33,36}");
        assertEquals(new TreeSet<>(Arrays.asList(11, 33, 36)), marks());

        listCombination(33, 36);
        assertMarksAreTheActiveSet("E9 Mode#11 removed, list {33,36}");
        assertEquals("Mode#11 was active a step ago and must have lost its mark",
                new TreeSet<>(Arrays.asList(33, 36)), marks());

        listCombination(11, 33, 36);
        assertMarksAreTheActiveSet("E10 Mode#11 added again");
    }

    /**
     * The screenshot of 28 September, S2: {33,36} showed 22 extra marks, on modes 7 to 10 and 12 to
     * 29, left by the typed range 7 to 70 and then 30 to 70. The same modes must show none.
     */
    @Test
    public void afterTypingSevenToSeventyThenThirtyToSeventyNoModeBelowThirtyKeepsItsMark() throws Exception {
        drag(7, 106);
        spinner(7, 70);
        spinner(30, 70);

        for (int displayed = 7; displayed < 30; displayed++) {
            assertEquals("Mode#" + displayed + " left the active set", false, mode(displayed).isSelected());
        }
    }

    /**
     * Emptying the working group clears every mark, whatever the range before it was.
     */
    @Test
    public void anEmptyActiveSetLeavesNoMarkAtAll() throws Exception {
        drag(7, 106);
        assertEquals(100, marks().size());

        controller.removeActiveCombination(structure, false);
        controller.removeModeInActiveModeStructMap(structure, false);

        assertMarksAreTheActiveSet("emptied");
        assertEquals(new TreeSet<Integer>(), marks());
    }

    /**
     * The modes outside both the old and the new set are the ones the old code forgot: a jump from
     * one range to a wholly different one must clear the first range completely.
     */
    @Test
    public void jumpingToADisjointRangeClearsTheFirstRangeCompletely() throws Exception {
        spinner(7, 20);
        assertMarksAreTheActiveSet("7 to 20");
        assertEquals(14, marks().size());

        spinner(60, 70);
        assertMarksAreTheActiveSet("60 to 70");
        assertEquals(11, marks().size());
    }

    /**
     * A single mode replacing a combination clears the combination's marks even when the spinner
     * path removed the combination first.
     */
    @Test
    public void aSingleModeAfterTheSpinnerPathHasExactlyOneMark() throws Exception {
        spinner(7, 70);
        assertEquals(64, marks().size());

        spinner(40, 40);

        assertMarksAreTheActiveSet("single Mode#40");
        assertEquals(new TreeSet<>(Arrays.asList(40)), marks());
    }
}
