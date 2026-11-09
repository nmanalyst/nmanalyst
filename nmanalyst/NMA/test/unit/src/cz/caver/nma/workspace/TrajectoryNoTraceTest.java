package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import cz.caver.nma.NMAController;
import cz.caver.nma.computation.ComputationHandle;
import cz.caver.nma.computation.ComputationRegistry;
import cz.caver.nma.computation.SafePoints;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import java.awt.Dialog;
import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector3f;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * A stopped or superseded trajectory request leaves no trace (T6, T9), and both trajectory buttons name the signs their
 * sweep used (T12). Each request is held at a named safe point (SafePoints), so what it has written by then is seen.
 * The mode panel's request (computeTraj) and the CNMV conformer button's (computeCombineTrajFromChart) are both built on
 * modes 7 and 8 of the outp structure, the signs from a CNMV column.
 * <p>
 * B2c-4 (step 2a) adds the pairing of signs with modes: a CNMV column drawn for the same modes in another order gives
 * each mode its own sign, a column of other modes gives none, and a chain change keeps each mode's own phase.
 *
 * @author Pierre Bedoucha
 */
public class TrajectoryNoTraceTest {

    private static final String RUN_END = "Runnable execution finished";
    private static final String CHART_END = "Chart-based computation runnable finished";
    private static final float[] X = {1f, -1f};
    private static final float[] Y = {-1f, 1f};
    private static final float[] Z = {-1f, -1f};

    private static NMAController nma;
    private static Thread closer;
    private final List<Structure> opened = new ArrayList<>();

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        nma = NetworkFixture.nma;
        closer = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    for (java.awt.Window w : java.awt.Window.getWindows()) {
                        if (w instanceof Dialog && w.isShowing() && ((Dialog) w).getTitle() != null
                                && ((Dialog) w).getTitle().contains("rajector")) {
                            SwingUtilities.invokeAndWait(w::dispose);
                        }
                    }
                    Thread.sleep(50);
                } catch (InterruptedException stop) {
                    return;
                } catch (Exception again) {
                    // look again
                }
            }
        }, "no-trace-dialog-closer");
        closer.setDaemon(true);
        closer.start();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        if (closer != null) {
            closer.interrupt();
        }
        NetworkFixture.uninstall();
    }

    @After
    public void close() throws Exception {
        SafePoints.clear();
        waitForWorkers();
        for (Structure s : opened) {
            if (RoundTrip.structures.getStructures().contains(s)) {
                NetworkFixture.close(s);
            }
        }
        opened.clear();
        nma.setActiveCnmvPhaseSelection(null);
    }

    // ---------------------------------------------------------------- the fixture

    /** One of the two trajectory buttons. */
    private enum Button {
        PANEL(RUN_END), CHART(CHART_END);

        final String end;

        Button(String end) {
            this.end = end;
        }
    }

    private Structure prepare(String name, boolean fillCache) throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outp(), name);
        opened.add(s);
        NMAResult result = NetworkFixture.modes(s);
        List<String> names = NetworkFixture.chosenChains(s);
        List<Chain> chains = s.getChains().stream().filter(c -> names.contains(c.getIdentifier())).collect(Collectors.toList());
        if (fillCache) {
            nma.getInitialPositionMapByStruct(s, 0);
        }
        ModeTrajectory trajectory = new ModeTrajectory.Builder(s, null).chains(chains).amplitude(5f).build();
        nma.addActiveModeTrajectorySet(s, trajectory);
        RoundTrip.structures.setActiveStructure(s);
        nma.addModeInActiveCombinationOrCreate(s, Arrays.asList(NetworkFixture.mode(result, 7), NetworkFixture.mode(result, 8)));
        return s;
    }

    /** The column a user selects in the CNMV: modes 7 and 8 with the given signs; null phases select no column. */
    private static void selectColumn(Structure s, float[] phases) {
        if (phases == null) {
            nma.clearActiveCnmvPhaseSelection(s);
            return;
        }
        NMACombination combination = nma.getActiveCombinationByStruct(s);
        NMACombination column = new NMACombination(-1, s, new LinkedHashSet<>(combination.getNmaSet()), java.awt.Color.GRAY);
        column.setPhases(new ArrayList<>(Arrays.asList(phases[0], phases[1])));
        nma.setActiveCnmvPhaseSelection(column);
    }

    private static void request(Structure s, Button button) throws Exception {
        RoundTrip.structures.setActiveStructure(s);
        if (button == Button.PANEL) {
            Field f = NMAController.class.getDeclaredField("activeModeStructMap");
            f.setAccessible(true);
            ((Map<?, ?>) f.get(nma)).remove(s);
            nma.computeTraj(s);
        } else {
            assertTrue("the CNMV request started", nma.computeCombineTrajFromChart() != null);
        }
    }

    /** One request to its end. */
    private static void run(Structure s, Button button) throws Exception {
        int ends = lines(button.end);
        request(s, button);
        waitForLines(button.end, ends + 1);
        waitForWorkers();
    }

    /** A request held at the named safe point; returns once it is held there. */
    private static SafePoints.Hold hold(Structure s, Button button, String point) throws Exception {
        SafePoints.Hold held = SafePoints.hold(point, s.getName());
        request(s, button);
        assertTrue("the run reached " + point, held.awaitReached(300));
        return held;
    }

    /** The trigger, on its own thread; once the held run's token is cancelled, the run is released. */
    private static Object stopWhileHeld(Structure s, SafePoints.Hold held, Callable<Object> trigger) throws Exception {
        ComputationHandle handle = runningHandle(s);
        ExecutorService thread = Executors.newSingleThreadExecutor();
        try {
            Future<Object> done = thread.submit(trigger);
            waitUntil("the held run's token cancelled by the trigger", handle::isCancelled, done);
            held.release();
            return done.get(300, TimeUnit.SECONDS);
        } finally {
            held.release();
            thread.shutdown();
        }
    }

    private static ComputationHandle runningHandle(Structure s) throws Exception {
        Field f = NMAController.class.getDeclaredField("computationRegistry");
        f.setAccessible(true);
        ComputationHandle found = null;
        for (ComputationHandle h : ((ComputationRegistry) f.get(nma)).getComputationsForStructure(s)) {
            if (h.getType().equals("Trajectory") && !h.isEnded() && !h.isCancelled()) {
                found = h;
            }
        }
        assertTrue("the held run's trajectory handle", found != null);
        return found;
    }

    private static void waitUntil(String event, BooleanSupplier happened, Future<?> trigger) throws Exception {
        long end = System.currentTimeMillis() + 300_000;
        while (!happened.getAsBoolean() && System.currentTimeMillis() < end) {
            if (trigger.isDone()) {
                trigger.get();
                assertTrue(event + ": the trigger ended without it", happened.getAsBoolean());
            }
            Thread.sleep(20);
        }
        assertTrue(event, happened.getAsBoolean());
    }

    private static int lines(String fragment) {
        String all = RoundTrip.linesWith(fragment);
        return all.isEmpty() ? 0 : all.split("\n").length;
    }

    private static void waitForLines(String fragment, int count) throws Exception {
        long end = System.currentTimeMillis() + 300_000;
        while (lines(fragment) < count && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        assertTrue("the trajectory runs did not end: " + lines(fragment) + " of " + count, lines(fragment) >= count);
    }

    private static void waitForWorkers() throws Exception {
        Field f = NMAController.class.getDeclaredField("activeTrajectoryTasks");
        f.setAccessible(true);
        long end = System.currentTimeMillis() + 120_000;
        while (System.currentTimeMillis() < end && !((Map<?, ?>) f.get(nma)).isEmpty()) {
            Thread.sleep(20);
        }
        SwingUtilities.invokeAndWait(() -> {
        });
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    // ---------------------------------------------------------------- what a request may change

    /** Every frame's positions, as text, bit for bit. */
    private static String frames(Structure s) {
        StringBuilder b = new StringBuilder().append(s.getSnapshotCount()).append(':');
        long hash = 17;
        for (int i = 0; i < s.getSnapshotCount(); i++) {
            for (Vector3f v : s.getAtomPositions().getSnapshot(i)) {
                hash = hash * 31 + (v == null ? 0 : Float.floatToIntBits(v.x) * 7 + Float.floatToIntBits(v.y) * 13
                        + Float.floatToIntBits(v.z));
            }
        }
        return b.append(hash).toString();
    }

    /** The reference-position cache's value for the structure, bit for bit (null: not filled). */
    private static String cache(Structure s) throws Exception {
        Field f = NMAController.class.getDeclaredField("posInitMapByStruct");
        f.setAccessible(true);
        Map<Atom, Vector3f> m = ((Map<Structure, Map<Atom, Vector3f>>) f.get(nma)).get(s);
        if (m == null) {
            return "null";
        }
        Map<Integer, Vector3f> byId = new TreeMap<>();
        for (Map.Entry<Atom, Vector3f> e : m.entrySet()) {
            byId.put(e.getKey().getId(), e.getValue());
        }
        long hash = 17;
        for (Map.Entry<Integer, Vector3f> e : byId.entrySet()) {
            Vector3f v = e.getValue();
            hash = hash * 31 + e.getKey() * 3 + (v == null ? 0 : Float.floatToIntBits(v.x) * 7 + Float.floatToIntBits(v.y) * 13
                    + Float.floatToIntBits(v.z));
        }
        return byId.size() + ":" + hash;
    }

    /** The trajectory's frame map, as text. */
    private static String frameMap(Structure s) {
        ModeTrajectory t = nma.getLatestActiveModeTrajectoryByStruct(s);
        Map<Integer, Map<Atom, Vector3f>> maps = t.getCurrSnapMapBySnapId();
        long hash = 17;
        for (Integer id : new java.util.TreeSet<>(maps.keySet())) {
            hash = hash * 31 + id;
            for (Atom a : maps.get(id).keySet().stream().sorted((x, y) -> Integer.compare(x.getId(), y.getId()))
                    .collect(Collectors.toList())) {
                Vector3f v = maps.get(id).get(a);
                hash = hash * 31 + (v == null ? 0 : Float.floatToIntBits(v.x) + Float.floatToIntBits(v.y) * 3
                        + Float.floatToIntBits(v.z) * 5);
            }
        }
        return maps.size() + ":" + hash;
    }

    private static List<Float> phases(Structure s) {
        NMACombination c = nma.getActiveCombinationByStruct(s);
        return c == null ? null : new ArrayList<>(c.getPhases());
    }

    /** Every value a request may change: the combination's phases, the snapshot id, the cache, frames, map, labels. */
    private static String state(Structure s) throws Exception {
        return "phases=" + phases(s) + " snapshotId=" + nma.getActiveInitialStructureSnapshotIdByStruct(s)
                + " cache=" + cache(s) + " frames=" + frames(s) + " frameMap=" + frameMap(s)
                + " labels=" + nma.getActiveTrajectoryModes(s);
    }

    private static List<Float> list(float[] phases) {
        return new ArrayList<>(Arrays.asList(phases[0], phases[1]));
    }

    // ---------------------------------------------------------------- a: Cancel leaves no trace

    private void cancelLeavesNoTrace(Button button, String name) throws Exception {
        Structure s = prepare(name, true);
        selectColumn(s, X);
        run(s, button);
        String before = state(s);
        assertEquals("X's phases are the combination's", list(X), phases(s));
        selectColumn(s, Y);
        SafePoints.Hold held = hold(s, button, "sweep.coefficient");
        stopWhileHeld(s, held, () -> {
            if (button == Button.PANEL) {
                nma.cancelRunningComputations();
            } else {
                nma.cancelAsyncTask();
            }
            return null;
        });
        waitForWorkers();
        assertEquals("after the Cancel, every value as before the request", before, state(s));
        // a save reads the combination's phases (NMAController save, the active combination's record): X's
        assertEquals("the phases a save writes", list(X), phases(s));
    }

    @Test
    public void aPanelCancelLeavesNoTrace() throws Exception {
        cancelLeavesNoTrace(Button.PANEL, "nt_a_panel");
    }

    @Test
    public void dChartCancelLeavesNoTrace() throws Exception {
        cancelLeavesNoTrace(Button.CHART, "nt_a_chart");
    }

    // ---------------------------------------------------------------- b: a superseded request leaves no trace

    private void supersededLeavesNoTrace(Button button, String name) throws Exception {
        Structure s = prepare(name, true);
        selectColumn(s, X);
        run(s, button);
        String before = state(s);
        selectColumn(s, Y);
        SafePoints.Hold first = hold(s, button, "sweep.coefficient");
        // the newer request, Z, held before its apply step: the superseded Y and Z itself have written nothing yet
        SafePoints.Hold second = SafePoints.hold(button == Button.PANEL ? "trajectory.before-apply" : "chart.before-apply",
                s.getName());
        selectColumn(s, Z);
        int ends = lines(button.end);
        stopWhileHeld(s, first, () -> {
            request(s, button);
            return null;
        });
        assertTrue("the newer request reached its apply step", second.awaitReached(300));
        assertEquals("before the newer request's apply step, every value as before", before, state(s));
        second.release();
        waitForLines(button.end, ends + 2);
        waitForWorkers();
        assertEquals("the shown request's phases, written in its own apply step", list(Z), phases(s));
        assertNotEquals("its frames shown", before, state(s));
    }

    @Test
    public void bPanelSupersededLeavesNoTrace() throws Exception {
        supersededLeavesNoTrace(Button.PANEL, "nt_b_panel");
    }

    @Test
    public void dChartSupersededLeavesNoTrace() throws Exception {
        supersededLeavesNoTrace(Button.CHART, "nt_b_chart");
    }

    // ---------------------------------------------------------------- c: the shown request writes in its apply step

    private void writesInItsApplyStep(Button button, String name) throws Exception {
        Structure s = prepare(name, true);
        selectColumn(s, X);
        run(s, button);
        String before = state(s);
        selectColumn(s, Y);
        int ends = lines(button.end);
        SafePoints.Hold held = hold(s, button, button == Button.PANEL ? "trajectory.before-apply" : "chart.before-apply");
        assertEquals("after its last check, before its apply step: every value as before", before, state(s));
        held.release();
        waitForLines(button.end, ends + 1);
        waitForWorkers();
        assertEquals("Y's phases, with its frames", list(Y), phases(s));
        assertEquals("the labels name Y's signs", "-7,8", nma.getActiveTrajectoryModes(s));
    }

    @Test
    public void cPanelWritesInItsApplyStep() throws Exception {
        writesInItsApplyStep(Button.PANEL, "nt_c_panel");
    }

    @Test
    public void dChartWritesInItsApplyStep() throws Exception {
        writesInItsApplyStep(Button.CHART, "nt_c_chart");
    }

    // ---------------------------------------------------------------- e: labels name the signs (T12)

    @Test
    public void eLabelsNameTheSignsTheSweepUsed() throws Exception {
        Structure s = prepare("nt_e_panel", true);
        selectColumn(s, X);
        run(s, Button.PANEL);
        assertEquals("the mode panel, signs (1, -1) from a column", "7,-8", nma.getActiveTrajectoryModes(s));
        String panel = nma.getActiveTrajectoryModes(s);

        // no column, the combination's own signed phases (as a load restores them)
        selectColumn(s, null);
        nma.getActiveCombinationByStruct(s).setPhases(list(Y));
        run(s, Button.PANEL);
        assertEquals("the mode panel, no column, the combination's signs (-1, 1)", "-7,8", nma.getActiveTrajectoryModes(s));

        Structure c = prepare("nt_e_chart", true);
        selectColumn(c, X);
        run(c, Button.CHART);
        assertEquals("for the same signs, both buttons' labels are the same text", panel, nma.getActiveTrajectoryModes(c));
    }

    // ---------------------------------------------------------------- g to i: signs paired by mode (B2c-4, step 2a)

    /**
     * g: the combination's modes in another order (8, 7) than the chart the selected column belongs to (7, 8: the CNMV
     * cache key is the sorted mode set, so a chart drawn for 7, 8 is shown for 8, 7, and a chart on screen is not checked
     * against the combination). The column means 7 +, 8 -: both buttons' trajectories give each mode its own sign.
     */
    @Test
    public void gAColumnOfAnotherOrderGivesEachModeItsOwnSign() throws Exception {
        for (Button button : Button.values()) {
            Structure s = prepare("nt_g_" + button.name().toLowerCase(java.util.Locale.ROOT), true);
            List<NMA> modes = new ArrayList<>(nma.getActiveCombinationByStruct(s).getNmaSet());
            NMACombination column = new NMACombination(-1, s, new LinkedHashSet<>(modes), java.awt.Color.GRAY);
            column.setPhases(list(X));
            LinkedHashSet<NMA> reversed = new LinkedHashSet<>(Arrays.asList(modes.get(1), modes.get(0)));
            nma.setActiveCombinationByStruct(s, new NMACombination(nma.generateNMACombinationId(), s, reversed,
                    java.awt.Color.CYAN), true, false);
            nma.setActiveCnmvPhaseSelection(column);
            run(s, button);
            assertEquals(button + ": the column's signs on their own modes, in the combination's order (8, 7)", "-8,7",
                    nma.getActiveTrajectoryModes(s));
        }
    }

    /**
     * h: a column of other modes (7, 9) than the combination's (7, 8), of the same count (a chart on screen for another
     * combination, or a column left selected by a change that did not clear it): its signs are not used.
     */
    @Test
    public void hAColumnOfOtherModesGivesNoSigns() throws Exception {
        Structure s = prepare("nt_h_chart", true);
        NMAResult result = nma.getLatestCompletedNMAResultByStructure(s).get();
        NMACombination column = new NMACombination(-1, s, new LinkedHashSet<>(Arrays.asList(NetworkFixture.mode(result, 7),
                NetworkFixture.mode(result, 9))), java.awt.Color.GRAY);
        column.setPhases(list(X));
        nma.setActiveCnmvPhaseSelection(column);
        run(s, Button.CHART);
        assertEquals("the combination's own (no) signs, not the signs of modes 7 and 9", "7,8", nma.getActiveTrajectoryModes(s));
    }

    /**
     * i: a chain change rebuilds the combination (8, 7), signed 8 +, 7 -, from the result's modes in their list order
     * (7, 8): each mode keeps its own phase.
     */
    @Test
    public void iAChainChangeKeepsEachModesPhase() throws Exception {
        Structure s = prepare("nt_i_chain", true);
        NMAResult result = nma.getLatestCompletedNMAResultByStructure(s).get();
        List<NMA> modes = new ArrayList<>(nma.getActiveCombinationByStruct(s).getNmaSet());
        NMACombination reversed = new NMACombination(nma.generateNMACombinationId(), s,
                new LinkedHashSet<>(Arrays.asList(modes.get(1), modes.get(0))), java.awt.Color.CYAN);
        reversed.setPhases(list(X));
        nma.setActiveCombinationByStruct(s, reversed, true, false);
        Field f = NMAController.class.getDeclaredField("activeModeStructMap");
        f.setAccessible(true);
        ((Map<?, ?>) f.get(nma)).remove(s);
        assertEquals("before the chain change", "8+ 7-", signed(nma.getActiveCombinationByStruct(s)));
        nma.updateActiveModeReferencesForChain(s, result);
        assertEquals("after the chain change, each mode's own phase", "7- 8+", signed(nma.getActiveCombinationByStruct(s)));
    }

    /** The combination's modes (as numbered on screen) in its order, each with its phase's sign. */
    private static String signed(NMACombination c) {
        StringBuilder text = new StringBuilder();
        int i = 0;
        for (NMA m : c.getNmaSet()) {
            Float phase = c.getPhases() == null || i >= c.getPhases().size() ? null : c.getPhases().get(i);
            text.append(text.length() > 0 ? " " : "").append(m.getNumber() + 1)
                    .append(phase == null ? "?" : phase < 0 ? "-" : "+");
            i++;
        }
        return text.toString();
    }

    // ---------------------------------------------------------------- f: the sweep's base is the reference

    /** The frames of the panel's X request on a fresh structure, and the reference cache value. */
    private String[] fresh(String name) throws Exception {
        Structure s = prepare(name, true);
        String reference = cache(s);
        selectColumn(s, X);
        run(s, Button.PANEL);
        return new String[]{frames(s), reference};
    }

    @Test
    public void fAfterADeformedFrameIsShownTheBaseIsTheReference() throws Exception {
        String[] fresh = fresh("nt_f_fresh1");
        Structure s = prepare("nt_f_shown", true);
        selectColumn(s, Y);
        run(s, Button.PANEL);
        s.setCurrentFrame(0);   // a deformed frame displayed
        selectColumn(s, X);
        run(s, Button.PANEL);
        assertEquals("the cache holds the reference", fresh[1], cache(s));
        assertEquals("the frames are the fresh session's, bit for bit", fresh[0], frames(s));
    }

    @Test
    public void fAfterAStoppedFirstFillerTheBaseIsTheReference() throws Exception {
        String[] fresh = fresh("nt_f_fresh2");
        Structure s = prepare("nt_f_stopped", false);
        assertEquals("the cache not yet filled", "null", cache(s));
        selectColumn(s, Y);
        SafePoints.Hold held = hold(s, Button.PANEL, "sweep.coefficient");
        stopWhileHeld(s, held, () -> {
            nma.cancelRunningComputations();
            return null;
        });
        waitForWorkers();
        selectColumn(s, X);
        run(s, Button.PANEL);
        assertEquals("the cache holds the reference", fresh[1], cache(s));
        assertEquals("the frames are the fresh session's, bit for bit", fresh[0], frames(s));
    }
}
