package cz.caver.nma.gui.fluctuation;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.NMACombinationEvent;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMAEvent;
import cz.caver.nma.gui.GUIState;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import javax.swing.SwingUtilities;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The Fluctuation window's two-thumb mode-range slider. {@code RangeSlider.setLowerValue} clamps to
 * the current upper thumb and {@code setUpperValue} to the current lower one, so the window's sites
 * that wrote "lower, then upper" left the wrong lower thumb whenever the new range lay wholly to the
 * right of the old one: from [7, 20], asking for [40, 60] ended on [20, 60]. Some sites also wrote
 * the spinners with only the slider's update guard set, so the spinner listeners took the writes for
 * user edits and undid the range (lower spinner 40 against the old upper spinner value 20 is
 * "out of range", so it was written back to 20).
 * <p>
 * The REAL {@code FluctuationTopComponent} is built by its own constructor and driven through the
 * public entry points that write the slider, see {@link FluctuationTopComponentFixture}. Each test
 * moves the range from [7, 20] to [40, 60] (wholly to the right), except the last, which covers the
 * moves that always worked.
 * <p>
 * B2c-3 (T39) adds the window's texts: its title names the structure the panel draws, the chart's title names none
 * once no curve is drawn, and the comparative title names each structure with its own modes.
 * <p>
 * B2c-4 (finding C) adds the Align button: on the screen thread it does not wait for a structure a step writes.
 */
public class FluctuationTopComponentSliderWriteTest {

    private FluctuationTopComponentFixture fixture;

    @BeforeClass
    public static void installControllersAndQuietTheEventThread() throws Exception {
        FluctuationTopComponentFixture.install();
    }

    @AfterClass
    public static void restoreTheEventThread() {
        FluctuationTopComponentFixture.uninstall();
    }

    @Before
    public void theComponentShowingSevenToTwenty() throws Exception {
        fixture = new FluctuationTopComponentFixture();
        fixture.showRange(7, 20);
    }

    @After
    public void leaveTheSharedControllersAsTheyWere() throws Exception {
        fixture.dispose();
    }

    // ---- B2c-3 (T39): the texts that describe the curves name the curves' own structure and modes ----

    /** F1: with two structures selected the panel draws the previous one; the window's title names the one drawn. */
    @Test
    public void theWindowTitleNamesTheStructureDrawn() throws Exception {
        List<Structure> both = named(fixture.structure, fixture.addSecondStructure(7, 20));
        Structure a = both.get(0);
        Structure b = both.get(1);
        FluctuationPanel panel = panel();
        select(b);
        FluctuationTopComponentFixture.onEventThread(() -> {
            recompute(panel);
            fixture.component.refresh();
        });
        FluctuationTopComponentFixture.controller.setPreviousStructure(a);
        select(a, b);
        FluctuationTopComponentFixture.onEventThread(() -> {
            recompute(panel);
            fixture.component.refresh();
        });
        FluctuationTopComponentFixture.flush();
        assertEquals("the panel draws the previous structure", a, panel.getCurrentlyDisplayedStructure());
        assertTrue("the window's title names the structure drawn: " + fixture.component.getName(),
                fixture.component.getName().endsWith("(" + a.getName() + ")"));
    }

    /** F2: once no curve is drawn, the chart's title names no structure (it kept the last one's). */
    @Test
    public void theChartTitleNamesNoStructureOnceNoneIsDrawn() throws Exception {
        Structure a = named(fixture.structure).get(0);
        fluctuations(a);
        FluctuationPanel panel = panel();
        FluctuationTopComponentFixture.onEventThread(() -> recompute(panel));
        String drawn = title(panel);
        assertTrue("a's curve is titled with a: " + drawn, drawn.startsWith(a.getName()));
        select();
        FluctuationTopComponentFixture.onEventThread(() -> recompute(panel));
        String none = title(panel);
        assertTrue("with no curve drawn the title names no structure: " + none, !none.contains(a.getName()));
    }

    /** F3: the comparative title names each structure with its own modes (it gave one structure's for all). */
    @Test
    public void theComparativeTitleNamesEachStructuresOwnModes() throws Exception {
        List<Structure> both = named(fixture.structure, fixture.addSecondStructure(7, 12));
        Structure a = both.get(0);
        Structure b = both.get(1);
        fluctuations(a);
        fluctuations(b);
        complete(a);
        complete(b);
        fixture.setComparativeMode(true);
        FluctuationTopComponentFixture.controller.setPreviousStructure(a);
        select(a, b);
        FluctuationPanel panel = panel();
        String modesA = modes(panel, a);
        String modesB = modes(panel, b);
        assertTrue("the two structures' modes differ: " + modesA + " and " + modesB, !modesA.equals(modesB));
        FluctuationTopComponentFixture.onEventThread(() -> recompute(panel));
        String title = title(panel);
        assertTrue("the comparative title names a with its modes: " + title, title.contains(a.getName() + " Mode(s): " + modesA));
        assertTrue("the comparative title names b with its modes: " + title, title.contains(b.getName() + " Mode(s): " + modesB));
    }

    // ---- B2c-4 (finding C): the screen thread does not wait for a structure a step writes ----

    /**
     * C: the Align button on the screen thread, with two structures selected while a step holds the second structure's
     * write lock: the screen thread does not wait for that lock (it took each selected structure's read lock in turn,
     * holding the ones before), and nothing is changed while the structure is busy (the button's state, the structures
     * stored for the alignment).
     */
    @Test
    public void theAlignButtonDoesNotWaitForAStructureAStepWrites() throws Exception {
        List<Structure> both = named(fixture.structure, fixture.addSecondStructure(7, 20));
        select(both.get(0), both.get(1));
        Structure busy = both.get(1);
        // each structure's lock, as the structure controller makes it when it adds a structure (the fixture puts its
        // structures in the list directly: without a lock, their lock calls do nothing)
        Map<Structure, ReentrantReadWriteLock> locks = structureLocks();
        for (Structure s : both) {
            locks.put(s, new ReentrantReadWriteLock());
        }
        NMAController controller = FluctuationTopComponentFixture.controller;
        boolean state = controller.isAlignStructuresToggleButtonState();
        CountDownLatch held = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Thread step = new Thread(() -> {
            FluctuationTopComponentFixture.structureController.lockStructureWrite(busy);
            try {
                held.countDown();
                release.await(300, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                FluctuationTopComponentFixture.structureController.unlockStructureWrite(busy);
            }
        }, "align-test-step");
        step.start();
        assertTrue("the step holds the second structure's write lock", held.await(60, TimeUnit.SECONDS));
        Method align = FluctuationTopComponent.class.getDeclaredMethod("alignStructuresJButtonActionPerformed",
                java.awt.event.ActionEvent.class);
        align.setAccessible(true);
        CountDownLatch answered = new CountDownLatch(1);
        boolean noWait;
        boolean stateWhileBusy;
        try {
            SwingUtilities.invokeLater(() -> {
                try {
                    align.invoke(fixture.component, (Object) null);
                } catch (Exception alignmentFailed) {
                    // what the alignment does once started is not this test's
                } finally {
                    answered.countDown();
                }
            });
            noWait = answered.await(5, TimeUnit.SECONDS);
            stateWhileBusy = controller.isAlignStructuresToggleButtonState();
        } finally {
            release.countDown();
            step.join(60_000);
        }
        assertTrue("the screen thread answered once the step ended", answered.await(300, TimeUnit.SECONDS));
        FluctuationTopComponentFixture.flush();
        controller.setAlignStructuresToggleButtonState(state);
        for (Structure s : both) {
            locks.remove(s);
        }
        assertTrue("the screen thread did not wait for the second structure's lock (it answered within 5 s)", noWait);
        assertEquals("the button's state while the structure was busy", state, stateWhileBusy);
    }

    /** The structure controller's lock of each structure it added. */
    @SuppressWarnings("unchecked")
    private static Map<Structure, ReentrantReadWriteLock> structureLocks() throws Exception {
        Field f = com.caversoft.structure.controller.StructureController.class.getDeclaredField("locks");
        f.setAccessible(true);
        return (Map<Structure, ReentrantReadWriteLock>) f.get(FluctuationTopComponentFixture.structureController);
    }

    private static List<Structure> named(Structure... structures) {
        List<Structure> named = new ArrayList<>();
        for (Structure s : structures) {
            s.setName("fluct_" + s.getId());
            named.add(s);
        }
        return named;
    }

    /** Exactly these structures selected (the active structures), in this order. */
    private static void select(Structure... structures) {
        FluctuationTopComponentFixture.structureController.getActiveStructures().clear();
        for (Structure s : structures) {
            FluctuationTopComponentFixture.structureController.getActiveStructures().add(s);
        }
    }

    /** Raw fluctuations for every mode of the structure: one residue each, so every active mode has data. */
    private static void fluctuations(Structure s) {
        for (NMA mode : FluctuationTopComponentFixture.controller.getLatestCompletedNMAResultByStructure(s).get().getNMAs().getNMAList()) {
            Residue residue = new Residue();
            residue.setChain(new Chain());
            Map<Residue, Double> perResidue = new HashMap<>();
            perResidue.put(residue, 1.0);
            FluctuationTopComponentFixture.controller.getFluctMapRawByMode(s).put(mode, perResidue);
        }
    }

    @SuppressWarnings("unchecked")
    private static void complete(Structure s) throws Exception {
        Field f = NMAController.class.getDeclaredField("fluctuationsComputationComplete");
        f.setAccessible(true);
        ((Map<Structure, Boolean>) f.get(FluctuationTopComponentFixture.controller)).put(s, Boolean.TRUE);
    }

    private FluctuationPanel panel() throws Exception {
        Field f = FluctuationTopComponent.class.getDeclaredField("fluctuationPanel1");
        f.setAccessible(true);
        return (FluctuationPanel) f.get(fixture.component);
    }

    /**
     * The panel's recompute, run now (recomputeDataset debounces it on a Swing timer); the fixture's curves have no real
     * residues to draw, so a failure after the title is let go.
     */
    private static void recompute(FluctuationPanel panel) throws Exception {
        Method m = FluctuationPanel.class.getDeclaredMethod("recomputeDatasetWithLock", Boolean.class);
        m.setAccessible(true);
        try {
            m.invoke(panel, Boolean.TRUE);
        } catch (java.lang.reflect.InvocationTargetException noResiduesToDraw) {
            // the title is set before the curves are built
        }
    }

    private static String title(FluctuationPanel panel) {
        return panel.getChart() == null || panel.getChart().getTitle() == null ? "" : panel.getChart().getTitle().getText();
    }

    /** The structure's active modes as the panel writes them in a title. */
    private static String modes(FluctuationPanel panel, Structure s) throws Exception {
        Method m = FluctuationPanel.class.getDeclaredMethod("getActiveModeStringBuider", Structure.class, StringBuilder.class);
        m.setAccessible(true);
        return m.invoke(panel, s, new StringBuilder()).toString();
    }

    private void assertShows(String step, int lower, int upper) {
        assertEquals(step + ": " + fixture.widgets() + " (slider)", lower + "-" + upper,
                fixture.slider.getLowerValue() + "-" + fixture.slider.getUpperValue());
        assertEquals(step + ": " + fixture.widgets() + " (spinners)", lower + "-" + upper,
                fixture.lowerSpinner.getValue() + "-" + fixture.upperSpinner.getValue());
    }

    // ---- the sites, one entry point each ----
    private void syncFromMain(int lower, int upper) throws Exception {
        fixture.setComparativeMode(true);
        FluctuationTopComponentFixture.onEventThread(() -> fixture.component.syncComparativeSliderFromMain(lower, upper));
        FluctuationTopComponentFixture.flush();
    }

    private void comparativeModeActivated(int lower, int upper) throws Exception {
        FluctuationTopComponentFixture.controller.setModeRangeSliderValue(fixture.structure, lower, upper);
        FluctuationTopComponentFixture.onEventThread(() -> fixture.component.onComparativeModeActivated());
        FluctuationTopComponentFixture.flush();
    }

    private void singleModeBecameActive(int displayed) throws Exception {
        fixture.setComparativeMode(true);
        FluctuationTopComponentFixture.controller.setActiveModeByStruct(fixture.structure, fixture.modes.get(displayed - 1), false);
        final NMAEvent event = new NMAEvent(FluctuationTopComponentFixture.controller, fixture.structure, null,
                fixture.modes.get(displayed - 1));
        FluctuationTopComponentFixture.onEventThread(() -> fixture.component.activeNMAsChanged(event));
        FluctuationTopComponentFixture.flush();
    }

    private void combinationBecameActive(int lower, int upper) throws Exception {
        fixture.setComparativeMode(true);
        NMACombination combination = fixture.combination(lower, upper);
        FluctuationTopComponentFixture.controller.setActiveCombinationByStruct(fixture.structure, combination, false, false);
        final NMACombinationEvent event = new NMACombinationEvent(FluctuationTopComponentFixture.controller,
                fixture.structure, combination, false);
        FluctuationTopComponentFixture.onEventThread(() -> fixture.component.activeNMACombinationsChanged(event));
        FluctuationTopComponentFixture.flush();
    }

    private void workspaceSaveFinished(int storedLower, int storedUpper) throws Exception {
        FluctuationTopComponentFixture.controller.setModeRangeSliderValue(fixture.structure, storedLower, storedUpper);
        FluctuationTopComponentFixture.onEventThread(() -> fixture.component.onWorkspaceSaveFinished());
        FluctuationTopComponentFixture.flush();
    }

    private void workspaceLoadFinished(int storedLower, int storedUpper) throws Exception {
        FluctuationTopComponentFixture.controller.setModeRangeSliderValue(fixture.structure, storedLower, storedUpper);
        FluctuationTopComponentFixture.onEventThread(() -> fixture.component.onWorkspaceLoadFinished());
        FluctuationTopComponentFixture.flush();
    }

    private void comparativeModeDeactivated(int mainLower, int mainUpper) throws Exception {
        FluctuationTopComponentFixture.controller.getGuiSateMapByStruct().put(fixture.structure,
                new GUIState().withModeRangeSliderValues(mainLower, mainUpper));
        FluctuationTopComponentFixture.onEventThread(() -> fixture.component.onComparativeModeDeactivated());
        FluctuationTopComponentFixture.flush();
    }

    private void comparativeModeActivatedProgrammatically(int lower, int upper) throws Exception {
        FluctuationTopComponentFixture.onEventThread(() -> fixture.component.activateComparativeMode(lower, upper));
        FluctuationTopComponentFixture.flush();
    }

    private void refreshedWithoutSliderUpdate(int lower, int upper) throws Exception {
        fixture.setComparativeMode(true);
        FluctuationTopComponentFixture.controller.setActiveCombinationByStruct(fixture.structure, fixture.combination(lower, upper), false, false);
        FluctuationTopComponentFixture.onEventThread(() -> fixture.component.refreshWithoutSliderUpdate());
        FluctuationTopComponentFixture.flush();
    }

    private void structureActivated() throws Exception {
        FluctuationTopComponentFixture.onEventThread(
                () -> fixture.component.activeStructuresAdded(Collections.singletonList(fixture.structure)));
        FluctuationTopComponentFixture.flush();
    }

    // ---- a range wholly to the right of the old one ----
    /**
     * configureSliderAndSpinners, reached from NMAController.syncFluctuationTopComponent whenever the main
     * window's range changes in comparative mode.
     */
    @Test
    public void syncFromTheMainWindowShowsARangeWhollyToTheRight() throws Exception {
        syncFromMain(40, 60);

        assertShows("syncComparativeSliderFromMain [7, 20] to [40, 60]", 40, 60);
    }

    @Test
    public void activatingComparativeModeShowsTheMainWindowsRangeWhollyToTheRight() throws Exception {
        comparativeModeActivated(40, 60);

        assertShows("onComparativeModeActivated [7, 20] to [40, 60]", 40, 60);
    }

    /**
     * The single active mode 40 shown as [40, 40]; it was [20, 40] on both the slider and the spinners.
     */
    @Test
    public void aSingleActiveModeToTheRightOfTheRangeIsShownAsThatModeAlone() throws Exception {
        singleModeBecameActive(40);

        assertShows("activeNMAsChanged, single mode 40", 40, 40);
    }

    @Test
    public void aCombinationEventToTheRightOfTheRangeIsShown() throws Exception {
        combinationBecameActive(40, 60);

        assertShows("activeNMACombinationsChanged 40-60", 40, 60);
    }

    @Test
    public void aWorkspaceSaveFinishedShowsTheStoredRangeWhollyToTheRight() throws Exception {
        workspaceSaveFinished(40, 60);

        assertShows("onWorkspaceSaveFinished [7, 20] to [40, 60]", 40, 60);
    }

    @Test
    public void aWorkspaceLoadFinishedShowsTheStoredRangeWhollyToTheRight() throws Exception {
        workspaceLoadFinished(40, 60);

        assertShows("onWorkspaceLoadFinished [7, 20] to [40, 60]", 40, 60);
    }

    @Test
    public void leavingComparativeModeRestoresTheMainWindowsRangeWhollyToTheRight() throws Exception {
        comparativeModeDeactivated(40, 60);

        assertShows("onComparativeModeDeactivated [7, 20] to [40, 60]", 40, 60);
    }

    @Test
    public void activatingComparativeModeWithAStoredRangeShowsItWhollyToTheRight() throws Exception {
        comparativeModeActivatedProgrammatically(40, 60);

        assertShows("activateComparativeMode(40, 60)", 40, 60);
    }

    /**
     * The entry into comparative mode, the toggle button: the main window is on [40, 60], the
     * Fluctuation window on its own default [7, 33]. onComparativeModeActivated wrote the slider
     * "lower, then upper" (33 for 40, the old upper thumb), and comparativeToggleButtonAction then READ
     * the slider back and handed [33, 60] on, to the propagation and to the main window's toggle sync,
     * which set the main window to [33, 60] (measured with both real windows, see the report).
     */
    @Test
    public void switchingComparativeModeOnShowsTheMainWindowsRangeWhollyToTheRightOfTheDefault() throws Exception {
        fixture.showRange(7, 33);
        FluctuationTopComponentFixture.controller.setModeRangeSliderValue(fixture.structure, 40, 60);

        FluctuationTopComponentFixture.onEventThread(
                () -> fixture.invokePrivate("comparativeToggleButtonAction", new Class<?>[]{boolean.class}, true));
        FluctuationTopComponentFixture.flush();

        assertShows("comparativeToggleButtonAction(true), main window on [40, 60]", 40, 60);
    }

    /**
     * Comparative mode on: the spinner listeners are live, and with only the slider guard set the
     * lower spinner's listener wrote the old upper value back, so writing the slider in one go is not
     * enough here: the range must end on [40, 60] on the slider and on both spinners.
     */
    @Test
    public void refreshingWithoutASliderUpdateInComparativeModeShowsTheActiveCombination() throws Exception {
        refreshedWithoutSliderUpdate(40, 60);

        assertShows("refreshWithoutSliderUpdate, comparative mode, combination 40-60", 40, 60);
    }

    // ---- sites that came out right through the spinner listeners: they must stay right ----
    @Test
    public void activatingAStructureInComparativeModeShowsItsCombination() throws Exception {
        fixture.setComparativeMode(true);
        FluctuationTopComponentFixture.controller.setActiveCombinationByStruct(fixture.structure, fixture.combination(40, 60), false, false);

        structureActivated();

        assertShows("activeStructuresAdded, combination 40-60", 40, 60);
    }

    @Test
    public void activatingAStructureWithASingleModeInComparativeModeShowsThatMode() throws Exception {
        fixture.setComparativeMode(true);
        FluctuationTopComponentFixture.controller.setActiveModeByStruct(fixture.structure, fixture.modes.get(39), false);

        structureActivated();

        assertShows("activeStructuresAdded, single mode 40", 40, 40);
    }

    @Test
    public void activatingAStructureWithOnlyAStoredRangeInComparativeModeShowsIt() throws Exception {
        fixture.setComparativeMode(true);
        FluctuationTopComponentFixture.controller.removeActiveCombination(fixture.structure, false);
        FluctuationTopComponentFixture.controller.removeModeInActiveModeStructMap(fixture.structure, false);
        fixture.component.getInitialLowerSliderValueMapByStruct().put(fixture.structure, 40);
        fixture.component.getInitialUpperSliderValueMapByStruct().put(fixture.structure, 60);

        structureActivated();

        assertShows("activeStructuresAdded, stored range 40, 60", 40, 60);
    }

    /**
     * The site's own comment says the local widgets are updated "without triggering propagation". A
     * range wholly to the right made the spinner listeners call handleComparativeModeSliderFinished, which
     * re-applied the activated structure's combination to every other structure; the other moves never did.
     */
    @Test
    public void activatingAStructureInComparativeModeDoesNotRewriteTheOtherStructuresCombination() throws Exception {
        fixture.addSecondStructure(7, 20);
        fixture.setComparativeMode(true);
        FluctuationTopComponentFixture.controller.setActiveCombinationByStruct(fixture.structure, fixture.combination(40, 60), false, false);

        structureActivated();

        assertEquals("the other structure keeps its combination", "7-20", fixture.activeModesOfSecond());
    }

    // ---- the moves that always worked ----
    @Test
    public void movesToTheLeftAndOverlappingMovesAreShownAtEverySite() throws Exception {
        int[][] moves = {{40, 60, 7, 20}, {7, 33, 20, 50}, {20, 50, 7, 33}};
        List<String> wrong = new ArrayList<>();
        for (int[] move : moves) {
            for (int site = 0; site < 9; site++) {
                fixture.dispose();
                fixture = new FluctuationTopComponentFixture();
                fixture.showRange(move[0], move[1]);
                switch (site) {
                    case 0:
                        syncFromMain(move[2], move[3]);
                        break;
                    case 1:
                        comparativeModeActivated(move[2], move[3]);
                        break;
                    case 2:
                        combinationBecameActive(move[2], move[3]);
                        break;
                    case 3:
                        workspaceSaveFinished(move[2], move[3]);
                        break;
                    case 4:
                        workspaceLoadFinished(move[2], move[3]);
                        break;
                    case 5:
                        comparativeModeDeactivated(move[2], move[3]);
                        break;
                    case 6:
                        comparativeModeActivatedProgrammatically(move[2], move[3]);
                        break;
                    case 7:
                        refreshedWithoutSliderUpdate(move[2], move[3]);
                        break;
                    default:
                        singleModeBecameActive(move[2]);
                        break;
                }
                int expectedUpper = site == 8 ? move[2] : move[3];
                String shown = fixture.widgets();
                String expected = "slider [" + move[2] + ", " + expectedUpper + "], spinners [" + move[2] + ", " + expectedUpper + "]";
                if (!shown.equals(expected)) {
                    wrong.add("site " + site + " [" + move[0] + ", " + move[1] + "] to [" + move[2] + ", " + move[3] + "]: " + shown);
                }
            }
        }
        assertTrue("moves that must have come out right: " + wrong, wrong.isEmpty());
    }
}
