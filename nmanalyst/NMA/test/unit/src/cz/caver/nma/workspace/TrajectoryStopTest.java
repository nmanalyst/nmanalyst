package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import cz.caver.nma.computation.ComputationHandle;
import cz.caver.nma.computation.ComputationRegistry;
import cz.caver.nma.computation.SafePoints;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import java.awt.Dialog;
import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector3f;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * A trajectory that is no longer wanted stops, and what is displayed always matches its context: the structure's frames
 * and the trajectory's context (the modes its labels name, getActiveTrajectoryModes) change together, only for the
 * latest request, and a stopped or superseded run writes neither, nor any shared map.
 * <p>
 * The trajectory is the mode panel's (computeTraj), on the outp structure with its normal modes. Driven by events: the
 * run is held at a named safe point (SafePoints: the sweep's first coefficient, or after its last check before the
 * apply), the trigger is given, the test waits until the run's token is cancelled, then releases it, and reads where
 * the stopped run ended. "Applied" is the application's own log line for a trajectory applied to the structure; the
 * frames are compared by a fingerprint of every frame's positions. No elapsed-time bound: the tests wait for events.
 *
 * @author Pierre Bedoucha
 */
public class TrajectoryStopTest {

    private static final String APPLIED = "Trajectory modifications applied successfully";
    private static final String RUN_END = "Runnable execution finished";
    /** The CNMV conformer trajectory's own lines: applied, and its run's end. */
    private static final String CHART_APPLIED = "Chart trajectory modifications applied successfully";
    private static final String CHART_END = "Chart-based computation runnable finished";
    /** Two CNMV columns' phases for modes 7 and 8, and the labels a trajectory built with each names. */
    private static final float[] X = {1f, -1f};
    private static final float[] Y = {-1f, 1f};
    private static final String X_LABELS = "7,-8";
    /** The dialogs the trajectory path opens, closed by a daemon and counted. */
    private static final List<String> DIALOGS = new CopyOnWriteArrayList<>();
    private static Thread closer;
    private static File savedWorkspace;

    private final List<Structure> opened = new ArrayList<>();

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        closer = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    for (java.awt.Window w : java.awt.Window.getWindows()) {
                        if (w instanceof Dialog && w.isShowing() && "NMA Computation".equals(((Dialog) w).getTitle())) {
                            // compNormalModes asks at 1,000 nodes or more (1CQZ): answered Yes
                            SwingUtilities.invokeAndWait(() -> ModalDriver.press((Dialog) w, "Yes"));
                        } else if (w instanceof Dialog && w.isShowing() && ((Dialog) w).getTitle() != null
                                && ((Dialog) w).getTitle().contains("rajector")) {
                            DIALOGS.add(((Dialog) w).getTitle());
                            SwingUtilities.invokeAndWait(() -> w.dispose());
                        }
                    }
                    Thread.sleep(50);
                } catch (InterruptedException stop) {
                    return;
                } catch (Exception again) {
                    // look again
                }
            }
        }, "trajectory-dialog-closer");
        closer.setDaemon(true);
        closer.start();
        // a small saved workspace for the load trigger
        Structure small = NetworkFixture.open(NetworkFixture.t3r(), "traj_saved", "A");
        NetworkFixture.modes(small);
        savedWorkspace = new File(RoundTrip.folder("traj_load"), "saved.cws");
        RoundTrip.isolate();
        RoundTrip.workspace.addWorkspaceListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceDataListener(NetworkFixture.nma);
        try {
            assertTrue("the workspace was saved", RoundTrip.workspace.save(savedWorkspace, true, true));
        } finally {
            RoundTrip.workspace.removeWorkspaceListener(NetworkFixture.nma);
            RoundTrip.workspace.removeWorkspaceDataListener(NetworkFixture.nma);
        }
        NetworkFixture.close(small);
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
    }

    // ---------------------------------------------------------------- a, supersede

    /** Request A, then B with another context while A sweeps: only B applies, and the display and its context are B's. */
    @Test
    public void aSupersededRunNeverApplies() throws Exception {
        Prepared p = prepare("traj_a");
        String cleanB = run(p, 8);
        int applied = lines(APPLIED);
        int ends = lines(RUN_END);
        int dialogs = DIALOGS.size();
        SafePoints.Hold held = hold(p, "sweep.coefficient", 7);
        stopWhileHeld(p, held, () -> {
            request(p, 8);
            return null;
        });
        waitForLines(RUN_END, ends + 2);
        waitForWorkers();
        assertEquals("A stopped in its sweep", "sweep.coefficient", SafePoints.stoppedAt("traj_a"));
        assertEquals("trajectories applied: only the latest request's", 1, lines(APPLIED) - applied);
        assertEquals("the context its labels show", "8", NetworkFixture.nma.getActiveTrajectoryModes(p.structure));
        assertEquals("the displayed frames are the latest request's", cleanB, frames(p.structure));
        waitForWorkers();
        assertEquals("and stay so: the context", "8", NetworkFixture.nma.getActiveTrajectoryModes(p.structure));
        assertEquals("and stay so: the frames", cleanB, frames(p.structure));
        assertEquals("the trajectory's frame map is the latest request's, complete", p.mapOf8, sweepMap(p));
        assertEquals("no dialog", dialogs, DIALOGS.size());
        assertNoRunningEntry(p.structure);
    }

    /**
     * Request A held after its last token check, before its apply is posted; request B; A released: B's display and
     * context are shown, and A is never shown.
     */
    @Test
    public void aRunPastItsLastCheckIsNotShownOnceSuperseded() throws Exception {
        Prepared p = prepare("traj_a2");
        String cleanB = run(p, 8);
        int applied = lines(APPLIED);
        int ends = lines(RUN_END);
        SafePoints.Hold held = hold(p, "trajectory.before-apply", 7);
        stopWhileHeld(p, held, () -> {
            request(p, 8);
            return null;
        });
        waitForLines(RUN_END, ends + 2);
        waitForWorkers();
        assertEquals("A was not shown", "trajectory.not-shown", SafePoints.stoppedAt("traj_a2"));
        assertEquals("trajectories applied: only B's", 1, lines(APPLIED) - applied);
        assertEquals("the context its labels show is B's", "8",
                NetworkFixture.nma.getActiveTrajectoryModes(p.structure));
        assertEquals("the displayed frames are B's", cleanB, frames(p.structure));
        assertEquals("the trajectory's frame map is B's, complete", p.mapOf8, sweepMap(p));
        assertNoRunningEntry(p.structure);
    }

    // ---------------------------------------------------------------- b, stop of the latest

    /** Cancel the latest request while it sweeps: the display and its context stay the previous trajectory's (T5). */
    @Test
    public void aCancelledRunLeavesThePreviousTrajectory() throws Exception {
        Prepared p = prepare("traj_b");
        String previous = run(p, 9);
        String previousMap = sweepMap(p);
        int applied = lines(APPLIED);
        int ends = lines(RUN_END);
        SafePoints.Hold held = hold(p, "sweep.coefficient", 7);
        stopWhileHeld(p, held, () -> {
            NetworkFixture.nma.cancelRunningComputations();
            return null;
        });
        waitForLines(RUN_END, ends + 1);
        waitForWorkers();
        assertEquals("stopped in its sweep", "sweep.coefficient", SafePoints.stoppedAt("traj_b"));
        assertEquals("nothing applied after Cancel", 0, lines(APPLIED) - applied);
        assertEquals("the context stays the previous one", "9", NetworkFixture.nma.getActiveTrajectoryModes(p.structure));
        assertEquals("the frames stay the previous ones", previous, frames(p.structure));
        assertEquals("the trajectory's frame map stays the previous one", previousMap, sweepMap(p));
        assertNoRunningEntry(p.structure);
        // the cancelled context asked again is computed afresh and shown
        String again = run(p, 7);
        assertEquals("asked again: its context", "7", NetworkFixture.nma.getActiveTrajectoryModes(p.structure));
        assertTrue("asked again: its own frames", !again.equals(previous));
    }

    // ---------------------------------------------------------------- c, removal

    /** The structure removed while its trajectory sweeps: no apply, no skipped-frame dialog or count, no error. */
    @Test
    public void aRemovedStructureGetsNothing() throws Exception {
        Prepared p = prepare("traj_c");
        int applied = lines(APPLIED);
        int ends = lines(RUN_END);
        int skipped = lines("skipped snapshots");
        int errors = errorLines();
        int dialogs = DIALOGS.size();
        SafePoints.Hold held = hold(p, "sweep.coefficient", 7);
        stopWhileHeld(p, held, () -> {
            NetworkFixture.close(p.structure);
            return null;
        });
        waitForLines(RUN_END, ends + 1);
        waitForWorkers();
        assertEquals("stopped in its sweep", "sweep.coefficient", SafePoints.stoppedAt("traj_c"));
        assertEquals("nothing applied to the removed structure", 0, lines(APPLIED) - applied);
        assertEquals("no skipped-frame count", 0, lines("skipped snapshots") - skipped);
        assertEquals("no dialog", dialogs, DIALOGS.size());
        assertEquals("no error logged: " + RoundTrip.linesWith("ERROR|"), errors, errorLines());
        assertEquals("the stop's own line", 1, StopWorkTest.stopLines("traj_c", "trajectory"));
        assertEquals("no context left for the removed structure", null,
                NetworkFixture.nma.getActiveTrajectoryModes(p.structure));
        assertNoRunningEntry(p.structure);
    }

    // ---------------------------------------------------------------- d, workspace load and quit

    /** A workspace load while the trajectory sweeps: the worker ends, and its token was seen. */
    @Test
    public void aWorkspaceLoadStopsIt() throws Exception {
        Prepared p = prepare("traj_d1");
        int ends = lines(RUN_END);
        int applied = lines(APPLIED);
        SafePoints.Hold held = hold(p, "sweep.coefficient", 7);
        Object loaded = stopWhileHeld(p, held, () -> load());
        assertEquals("the workspace loaded", Boolean.TRUE, loaded);
        waitForLines(RUN_END, ends + 1);
        waitForWorkers();
        assertEquals("stopped in its sweep", "sweep.coefficient", SafePoints.stoppedAt("traj_d1"));
        assertEquals("the stop's own line; the load's lines:\n" + RoundTrip.linesWith("workspace generation")
                + RoundTrip.linesWith("from previous workspace") + RoundTrip.linesWith("Stopped ")
                + RoundTrip.linesWith("traj_d1").replaceAll("(?m)^.*(JUMP_DIAG|CONFORMER|PROVENANCE|Kabsch).*\\n?", ""),
                1, StopWorkTest.stopLines("traj_d1", "trajectory"));
        assertEquals("nothing applied", 0, lines(APPLIED) - applied);
        assertNoRunningEntry(p.structure);
        Structure back = RoundTrip.structure("traj_saved");
        if (back != null) {
            opened.add(back);
        }
    }

    /** The application quitting while the trajectory sweeps: the worker ends, and its token was seen. */
    @Test
    public void quittingStopsIt() throws Exception {
        Prepared p = prepare("traj_d2");
        int ends = lines(RUN_END);
        int applied = lines(APPLIED);
        SafePoints.Hold held = hold(p, "sweep.coefficient", 7);
        stopWhileHeld(p, held, () -> {
            cz.caver.nma.Installer installer = new cz.caver.nma.Installer();
            if (installer.closing()) {
                installer.close();
            }
            return null;
        });
        waitForLines(RUN_END, ends + 1);
        waitForWorkers();
        assertEquals("stopped in its sweep", "sweep.coefficient", SafePoints.stoppedAt("traj_d2"));
        assertEquals("the stop's own line", 1, StopWorkTest.stopLines("traj_d2", "trajectory"));
        assertEquals("nothing applied", 0, lines(APPLIED) - applied);
        assertNoRunningEntry(p.structure);
    }

    // ---------------------------------------------------------------- the CNMV conformer trajectory (B2b-4)

    /** A mode-panel request held in its sweep, then a CNMV conformer request: the CNMV's is shown with its labels, and stays. */
    @Test
    public void aChartRequestSupersedesTheModePanelsRun() throws Exception {
        Prepared p = prepare("traj_ca");
        String chart = runChart(p, X);
        String chartMap = sweepMap(p);
        int ends = lines(RUN_END);
        int chartEnds = lines(CHART_END);
        int applied = lines(APPLIED);
        int chartApplied = lines(CHART_APPLIED);
        SafePoints.Hold held = hold(p, "sweep.coefficient", 9);
        stopWhileHeld(p, held, () -> {
            chartRequest(p, X);
            return null;
        });
        waitForLines(RUN_END, ends + 1);
        waitForLines(CHART_END, chartEnds + 1);
        waitForWorkers();
        assertEquals("the mode panel's run stopped in its sweep", "sweep.coefficient", SafePoints.stoppedAt("traj_ca"));
        assertEquals("the mode panel's never applied", 0, lines(APPLIED) - applied);
        assertEquals("the CNMV's applied", 1, lines(CHART_APPLIED) - chartApplied);
        assertEquals("its labels", X_LABELS, NetworkFixture.nma.getActiveTrajectoryModes(p.structure));
        assertEquals("its frames", chart, frames(p.structure));
        waitForWorkers();
        assertEquals("and stay so: the labels", X_LABELS, NetworkFixture.nma.getActiveTrajectoryModes(p.structure));
        assertEquals("and stay so: the frames", chart, frames(p.structure));
        assertEquals("the frame map is the CNMV's", chartMap, sweepMap(p));
        assertNoRunningEntry(p.structure);
    }

    /** A CNMV conformer request held, then a mode-panel request: the mode panel's is shown. */
    @Test
    public void aModePanelRequestSupersedesTheChartsRun() throws Exception {
        Prepared p = prepare("traj_cb");
        String mode9 = run(p, 9);
        String map9 = sweepMap(p);
        int ends = lines(RUN_END);
        int chartEnds = lines(CHART_END);
        int applied = lines(APPLIED);
        int chartApplied = lines(CHART_APPLIED);
        SafePoints.Hold held = holdChart(p, "chart.start", X);
        stopWhileHeld(p, held, () -> {
            request(p, 9);
            return null;
        });
        waitForLines(CHART_END, chartEnds + 1);
        waitForLines(RUN_END, ends + 1);
        waitForWorkers();
        assertEquals("the CNMV's run stopped", "chart.start", SafePoints.stoppedAt("traj_cb"));
        assertEquals("the CNMV's never applied", 0, lines(CHART_APPLIED) - chartApplied);
        assertEquals("the mode panel's applied", 1, lines(APPLIED) - applied);
        assertEquals("its labels", "9", NetworkFixture.nma.getActiveTrajectoryModes(p.structure));
        assertEquals("its frames", mode9, frames(p.structure));
        assertEquals("its frame map", map9, sweepMap(p));
        assertNoRunningEntry(p.structure);
    }

    /** A CNMV conformer request held in its sweep, then its Cancel: the previous trajectory and its labels stay (T5). */
    @Test
    public void aCancelledChartRequestLeavesThePreviousTrajectory() throws Exception {
        Prepared p = prepare("traj_cc");
        String previous = run(p, 9);
        String previousMap = sweepMap(p);
        int chartEnds = lines(CHART_END);
        int chartApplied = lines(CHART_APPLIED);
        SafePoints.Hold held = holdChart(p, "sweep.coefficient", X);
        stopWhileHeld(p, held, () -> {
            // the CNMV progress bar's Cancel
            NetworkFixture.nma.cancelAsyncTask();
            return null;
        });
        waitForLines(CHART_END, chartEnds + 1);
        waitForWorkers();
        assertEquals("stopped in its sweep", "sweep.coefficient", SafePoints.stoppedAt("traj_cc"));
        assertEquals("nothing applied after Cancel", 0, lines(CHART_APPLIED) - chartApplied);
        assertEquals("the labels stay the previous ones", "9", NetworkFixture.nma.getActiveTrajectoryModes(p.structure));
        assertEquals("the frames stay the previous ones", previous, frames(p.structure));
        assertEquals("the frame map stays the previous one", previousMap, sweepMap(p));
        assertNoRunningEntry(p.structure);
    }

    /** A CNMV conformer request held, then its structure removed: stopped, nothing applied, no labels, no error. */
    @Test
    public void aRemovedStructureStopsTheChartsRun() throws Exception {
        Prepared p = prepare("traj_cd1");
        int chartEnds = lines(CHART_END);
        int chartApplied = lines(CHART_APPLIED);
        int errors = errorLines();
        SafePoints.Hold held = holdChart(p, "chart.start", X);
        stopWhileHeld(p, held, () -> {
            NetworkFixture.close(p.structure);
            return null;
        });
        waitForLines(CHART_END, chartEnds + 1);
        waitForWorkers();
        assertEquals("stopped", "chart.start", SafePoints.stoppedAt("traj_cd1"));
        assertEquals("nothing applied to the removed structure", 0, lines(CHART_APPLIED) - chartApplied);
        assertEquals("the stop's own line", 1, StopWorkTest.stopLines("traj_cd1", "trajectory"));
        assertEquals("no labels for the removed structure", null, NetworkFixture.nma.getActiveTrajectoryModes(p.structure));
        assertEquals("no error logged: " + RoundTrip.linesWith("ERROR|"), errors, errorLines());
        assertNoRunningEntry(p.structure);
    }

    /** A CNMV conformer request held, then a workspace load: stopped, nothing applied. */
    @Test
    public void aWorkspaceLoadStopsTheChartsRun() throws Exception {
        Prepared p = prepare("traj_cd2");
        int chartEnds = lines(CHART_END);
        int chartApplied = lines(CHART_APPLIED);
        SafePoints.Hold held = holdChart(p, "chart.start", X);
        Object loaded = stopWhileHeld(p, held, () -> load());
        assertEquals("the workspace loaded", Boolean.TRUE, loaded);
        waitForLines(CHART_END, chartEnds + 1);
        waitForWorkers();
        assertEquals("stopped", "chart.start", SafePoints.stoppedAt("traj_cd2"));
        assertEquals("nothing applied", 0, lines(CHART_APPLIED) - chartApplied);
        assertEquals("the stop's own line", 1, StopWorkTest.stopLines("traj_cd2", "trajectory"));
        assertNoRunningEntry(p.structure);
        Structure back = RoundTrip.structure("traj_saved");
        if (back != null) {
            opened.add(back);
        }
    }

    /** A CNMV conformer request held, then the application quitting: stopped, nothing applied. */
    @Test
    public void quittingStopsTheChartsRun() throws Exception {
        Prepared p = prepare("traj_cd3");
        int chartEnds = lines(CHART_END);
        int chartApplied = lines(CHART_APPLIED);
        SafePoints.Hold held = holdChart(p, "chart.start", X);
        stopWhileHeld(p, held, () -> {
            cz.caver.nma.Installer installer = new cz.caver.nma.Installer();
            if (installer.closing()) {
                installer.close();
            }
            return null;
        });
        waitForLines(CHART_END, chartEnds + 1);
        waitForWorkers();
        assertEquals("stopped", "chart.start", SafePoints.stoppedAt("traj_cd3"));
        assertEquals("nothing applied", 0, lines(CHART_APPLIED) - chartApplied);
        assertEquals("the stop's own line", 1, StopWorkTest.stopLines("traj_cd3", "trajectory"));
        assertNoRunningEntry(p.structure);
    }

    /** After a CNMV apply, the labels name what that trajectory was built with, whatever column is selected by then. */
    @Test
    public void theChartsLabelsNameWhatItWasBuiltWith() throws Exception {
        Prepared p = prepare("traj_cf");
        String chart = runChart(p, X);
        run(p, 9);
        int chartEnds = lines(CHART_END);
        SafePoints.Hold held = holdChart(p, "chart.before-apply", X);
        // another column selected before it shows
        chartSelection(p, Y);
        held.release();
        waitForLines(CHART_END, chartEnds + 1);
        waitForWorkers();
        assertEquals("the labels name what it was built with", X_LABELS,
                NetworkFixture.nma.getActiveTrajectoryModes(p.structure));
        assertEquals("its frames", chart, frames(p.structure));
        assertNoRunningEntry(p.structure);
    }

    // ---------------------------------------------------------------- the fixture

    /** A structure with its modes and its trajectory, the trajectory of mode 8 known complete. */
    private final class Prepared {
        Structure structure;
        NMAResult result;
        ModeTrajectory trajectory;
        String mapOf8;
    }

    private Prepared prepare(String name) throws Exception {
        return prepare(name, NetworkFixture.outp());
    }

    private Prepared prepare(String name, File pdb) throws Exception {
        Prepared p = new Prepared();
        p.structure = NetworkFixture.open(pdb, name);
        opened.add(p.structure);
        p.result = NetworkFixture.modes(p.structure);
        List<String> names = NetworkFixture.chosenChains(p.structure);
        List<Chain> chains = p.structure.getChains().stream().filter(c -> names.contains(c.getIdentifier()))
                .collect(Collectors.toList());
        NetworkFixture.nma.getInitialPositionMapByStruct(p.structure, 0);
        p.trajectory = new ModeTrajectory.Builder(p.structure, null).chains(chains).amplitude(5f).build();
        NetworkFixture.nma.addActiveModeTrajectorySet(p.structure, p.trajectory);
        p.mapOf8 = null;
        return p;
    }

    /** One trajectory to its end; the displayed frames' fingerprint. */
    private String run(Prepared p, int mode) throws Exception {
        int ends = lines(RUN_END);
        request(p, mode);
        waitForLines(RUN_END, ends + 1);
        waitForWorkers();
        if (mode == 8) {
            p.mapOf8 = sweepMap(p);
        }
        return frames(p.structure);
    }

    /** A request for the mode, its run held at the named safe point; returns once the run is held there. */
    private static SafePoints.Hold hold(Prepared p, String point, int mode) throws Exception {
        SafePoints.Hold held = SafePoints.hold(point, p.structure.getName());
        request(p, mode);
        assertTrue("the run reached " + point, held.awaitReached(300));
        return held;
    }

    /**
     * The trigger, on its own thread (it may wait for the held run); once the held run's token is cancelled, the run is
     * released. Returns the trigger's result.
     */
    private static Object stopWhileHeld(Prepared p, SafePoints.Hold held, Callable<Object> trigger) throws Exception {
        ComputationHandle handle = runningHandle(p.structure);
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

    /** The structure's running trajectory handle (the held run's). */
    private static ComputationHandle runningHandle(Structure s) throws Exception {
        Field f = cz.caver.nma.NMAController.class.getDeclaredField("computationRegistry");
        f.setAccessible(true);
        ComputationHandle found = null;
        for (ComputationHandle h : ((ComputationRegistry) f.get(NetworkFixture.nma)).getComputationsForStructure(s)) {
            if (h.getType().equals("Trajectory") && !h.isEnded()) {
                assertTrue("one running trajectory handle", found == null);
                found = h;
            }
        }
        assertTrue("the held run's trajectory handle", found != null);
        return found;
    }

    /** Waits for the event; fails with the trigger's own failure, if it ended with one, or after five minutes. */
    private static void waitUntil(String event, BooleanSupplier happened, Future<?> trigger) throws Exception {
        long end = System.currentTimeMillis() + 300_000;
        while (!happened.getAsBoolean() && System.currentTimeMillis() < end) {
            if (trigger.isDone()) {
                trigger.get();   // its failure, if any
                assertTrue(event + ": the trigger ended without it", happened.getAsBoolean());
            }
            Thread.sleep(20);
        }
        assertTrue(event, happened.getAsBoolean());
    }

    /** The CNMV's state for a conformer request: the structure selected, modes 7 and 8 combined, a column's phases. */
    private static void chartSelection(Prepared p, float[] phases) throws Exception {
        RoundTrip.structures.setActiveStructure(p.structure);
        assertEquals("the selected structure", p.structure, NetworkFixture.nma.getSelectedStructure());
        if (NetworkFixture.nma.getActiveCombinationByStruct(p.structure) == null) {
            NetworkFixture.nma.addModeInActiveCombinationOrCreate(p.structure,
                    Arrays.asList(NetworkFixture.mode(p.result, 7), NetworkFixture.mode(p.result, 8)));
        }
        NMACombination combination = NetworkFixture.nma.getActiveCombinationByStruct(p.structure);
        assertTrue("the active combination of modes 7 and 8", combination != null && combination.getNmaSet().size() == 2);
        NMACombination column = new NMACombination(-1, p.structure, new LinkedHashSet<>(combination.getNmaSet()),
                java.awt.Color.GRAY);
        column.setPhases(new ArrayList<>(Arrays.asList(phases[0], phases[1])));
        NetworkFixture.nma.setActiveCnmvPhaseSelection(column);
    }

    /** The CNMV's conformer trajectory button, with the column's phases selected. */
    private static void chartRequest(Prepared p, float[] phases) throws Exception {
        chartSelection(p, phases);
        assertTrue("the CNMV request started", NetworkFixture.nma.computeCombineTrajFromChart() != null);
    }

    /** One CNMV conformer trajectory to its end; the displayed frames' fingerprint. */
    private static String runChart(Prepared p, float[] phases) throws Exception {
        int ends = lines(CHART_END);
        chartRequest(p, phases);
        waitForLines(CHART_END, ends + 1);
        waitForWorkers();
        return frames(p.structure);
    }

    /**
     * A CNMV conformer request held at the named safe point; returns once it is held there. A run that ends without
     * reaching the point (a path without it) fails at once.
     */
    private static SafePoints.Hold holdChart(Prepared p, String point, float[] phases) throws Exception {
        SafePoints.Hold held = SafePoints.hold(point, p.structure.getName());
        int ends = lines(CHART_END);
        chartRequest(p, phases);
        long end = System.currentTimeMillis() + 300_000;
        while (!held.awaitReached(0) && lines(CHART_END) == ends && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        assertTrue("the CNMV run reached " + point + " (it ended without it: " + (lines(CHART_END) > ends) + ")",
                held.awaitReached(0));
        return held;
    }

    private static void request(Prepared p, int mode) throws Exception {
        NetworkFixture.nma.setActiveModeByStruct(p.structure, NetworkFixture.mode(p.result, mode), false);
        NetworkFixture.nma.computeTraj(p.structure);
    }

    /** Every frame's positions, as text: what is displayed. */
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

    /** The trajectory's frame map (ModeTrajectory.currSnapMapBySnapId), as text. */
    private static String sweepMap(Prepared p) {
        Map<Integer, Map<Atom, Vector3f>> maps = p.trajectory.getCurrSnapMapBySnapId();
        StringBuilder b = new StringBuilder().append(maps.size()).append(':');
        long hash = 17;
        for (Integer id : new java.util.TreeSet<>(maps.keySet())) {
            Map<Atom, Vector3f> m = maps.get(id);
            hash = hash * 31 + id;
            for (Atom a : m.keySet().stream().sorted((x, y) -> Integer.compare(x.getId(), y.getId()))
                    .collect(Collectors.toList())) {
                Vector3f v = m.get(a);
                hash = hash * 31 + (v == null ? 0 : Float.floatToIntBits(v.x) + Float.floatToIntBits(v.y) * 3
                        + Float.floatToIntBits(v.z) * 5);
            }
        }
        return b.append(hash).toString();
    }

    private static int lines(String fragment) {
        String all = RoundTrip.linesWith(fragment);
        return all.isEmpty() ? 0 : all.split("\n").length;
    }

    private static int errorLines() {
        int n = 0;
        for (String line : RoundTrip.linesWith("rajectory").split("\n")) {
            n += line.startsWith("ERROR|") ? 1 : 0;
        }
        return n;
    }

    private static void waitForLines(String fragment, int count) throws Exception {
        long end = System.currentTimeMillis() + 300_000;
        while (lines(fragment) < count && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        assertTrue("the trajectory runs did not end: " + lines(fragment) + " of " + count, lines(fragment) >= count);
    }

    /** Waits for the trajectory workers and the event queue, so what they post has been done. */
    private static void waitForWorkers() throws Exception {
        long end = System.currentTimeMillis() + 120_000;
        while (System.currentTimeMillis() < end && !runningEntries().isEmpty()) {
            Thread.sleep(20);
        }
        SwingUtilities.invokeAndWait(() -> {
        });
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    private static Collection<?> runningEntries() throws Exception {
        Field f = cz.caver.nma.NMAController.class.getDeclaredField("activeTrajectoryTasks");
        f.setAccessible(true);
        return ((Map<?, ?>) f.get(NetworkFixture.nma)).keySet();
    }

    private static void assertNoRunningEntry(Structure s) throws Exception {
        assertTrue("the running-trajectory entry released", !runningEntries().contains(s));
        assertEquals("the trajectory handle released", 0, StopWorkTest.handles(s, "Trajectory"));
    }

    private static boolean load() throws Exception {
        RoundTrip.isolate();
        RoundTrip.structures.addStructureListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceDataListener(NetworkFixture.nma);
        // as in the application, the controller hears the load start
        RoundTrip.workspace.addWorkspaceStateListener(NetworkFixture.nma);
        try {
            java.util.concurrent.ExecutorService loader = java.util.concurrent.Executors.newSingleThreadExecutor();
            try {
                return loader.submit(() -> RoundTrip.workspace.load(savedWorkspace)).get(300, TimeUnit.SECONDS);
            } finally {
                loader.shutdown();
            }
        } finally {
            RoundTrip.structures.removeStructureListener(NetworkFixture.nma);
            RoundTrip.workspace.removeWorkspaceListener(NetworkFixture.nma);
            RoundTrip.workspace.removeWorkspaceDataListener(NetworkFixture.nma);
            RoundTrip.workspace.removeWorkspaceStateListener(NetworkFixture.nma);
        }
    }
}
