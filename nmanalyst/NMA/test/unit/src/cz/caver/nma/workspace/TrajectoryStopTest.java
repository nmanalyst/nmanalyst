package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMAResult;
import java.awt.Dialog;
import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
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
 * The trajectory is the mode panel's (computeTraj), on the outp structure with its normal modes. A run is caught in its
 * sweep by its worker's stack (StopWorkTest.Worker, inside compTrajectoryUnified) before the trigger. "Applied" is the
 * application's own log line for a trajectory applied to the structure; the frames are compared by a fingerprint of
 * every frame's positions. No elapsed-time bound: the tests wait for the run's end.
 *
 * @author Pierre Bedoucha
 */
public class TrajectoryStopTest {

    private static final String APPLIED = "Trajectory modifications applied successfully";
    private static final String RUN_END = "Runnable execution finished";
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
        request(p, 7);
        StopWorkTest.Worker.inside("compTrajectoryUnified", "rebuildSCKabsch", none());
        request(p, 8);
        waitForLines(RUN_END, ends + 2);
        waitForWorkers();
        assertEquals("trajectories applied: only the latest request's", 1, lines(APPLIED) - applied);
        assertEquals("the context its labels show", "8", NetworkFixture.nma.getActiveTrajectoryModes(p.structure));
        assertEquals("the displayed frames are the latest request's", cleanB, frames(p.structure));
        Thread.sleep(500);
        assertEquals("and stay so: the context", "8", NetworkFixture.nma.getActiveTrajectoryModes(p.structure));
        assertEquals("and stay so: the frames", cleanB, frames(p.structure));
        assertEquals("the trajectory's frame map is the latest request's, complete", p.mapOf8, sweepMap(p));
        assertEquals("no dialog", dialogs, DIALOGS.size());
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
        request(p, 7);
        StopWorkTest.Worker.inside("compTrajectoryUnified", "rebuildSCKabsch", none());
        NetworkFixture.nma.cancelRunningComputations();
        waitForLines(RUN_END, ends + 1);
        waitForWorkers();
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
        request(p, 7);
        StopWorkTest.Worker.inside("compTrajectoryUnified", "rebuildSCKabsch", none());
        NetworkFixture.close(p.structure);
        waitForLines(RUN_END, ends + 1);
        waitForWorkers();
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
        // the large structure: its sweep outlasts the load's own preparation, so the load's stop finds it running
        Prepared p = prepare("traj_d1", NetworkFixture.cqz());
        int ends = lines(RUN_END);
        int applied = lines(APPLIED);
        request(p, 7);
        StopWorkTest.Worker.inside("compTrajectoryUnified", "rebuildSCKabsch", none());
        assertTrue("the workspace loaded", load());
        waitForLines(RUN_END, ends + 1);
        waitForWorkers();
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
        request(p, 7);
        StopWorkTest.Worker.inside("compTrajectoryUnified", "rebuildSCKabsch", none());
        cz.caver.nma.Installer installer = new cz.caver.nma.Installer();
        if (installer.closing()) {
            installer.close();
        }
        waitForLines(RUN_END, ends + 1);
        waitForWorkers();
        assertEquals("the stop's own line", 1, StopWorkTest.stopLines("traj_d2", "trajectory"));
        assertEquals("nothing applied", 0, lines(APPLIED) - applied);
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

    private static java.util.Set<Thread> none() {
        return java.util.Collections.<Thread>emptySet();
    }
}
