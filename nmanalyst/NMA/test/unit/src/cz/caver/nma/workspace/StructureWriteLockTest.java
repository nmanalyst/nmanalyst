package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.nma.NMAConfiguration;
import cz.caver.nma.NMAController;
import cz.caver.nma.computation.SafePoints;
import cz.caver.nma.gui.NMATopComponent;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.workspace.TrajectoryReopenRecordTest.Saved;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import javax.swing.DefaultListModel;
import javax.swing.JList;
import javax.swing.SwingUtilities;
import org.junit.After;
import org.junit.AfterClass;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;
import org.openide.util.Lookup;
import sun.misc.Unsafe;

/**
 * The structure's write lock over the steps that write the structure (apply 117, step 2). A worker that reads the
 * structure under its read lock, as an export does (GUI Functions' exports, the correlation loader), sees each write
 * wholly before or wholly after, never part of it, while the write runs:
 * <ul>
 * <li>a: Compute trajectory, through the window's own step: the frames' replacement on the screen thread (the apply
 * step, EDTStructureModifier through NMAController.showTrajectoryIfLatest);</li>
 * <li>b: a save: the player's stop (frame 0) and the return to the frame shown (T29), on the save's thread;</li>
 * <li>c: a reopen whose trajectory is rebuilt: the same apply step, then the move to the starting frame on the
 * rebuild's thread.</li>
 * </ul>
 * The reader takes the read lock (waiting up to 120 s if a writer holds the lock), then reads the frames (count and a
 * fingerprint of every frame) or the current frame over and over, until they change, a writer waits for the lock, or
 * 30 s pass. A lock test: run alone.
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class StructureWriteLockTest {

    private static final String RUN_END = TrajectoryReopenRecordTest.RUN_END;
    private static final String THRESHOLD = "TRAJECTORY_ATOM_THRESHOLD";
    private static NMAController nma;
    private static Map<Structure, ReentrantReadWriteLock> locks;
    private static Unsafe unsafe;
    private static ExecutorService side;

    /** The window, its calls into controls this test does not build answered. Never constructed. */
    static class Window extends NMATopComponent {

        @Override
        public void setGUIEnabled(boolean enabled, boolean isImportExcluded, boolean isTrajectoryExcluded) {
        }

        @Override
        public ModeTrajectory testModeTrajectory() {
            return null;
        }
    }

    /** What the reader saw while it held the read lock. */
    static final class Seen {

        boolean acquired;
        boolean changed;
        boolean queued;
        String failure = "none";
        int reads;
        long heldMs;
        String first;
        String last;

        @Override
        public String toString() {
            return "acquired " + acquired + ", reads " + reads + ", held " + heldMs + " ms, changed " + changed
                    + ", a writer waited " + queued + ", failure " + failure;
        }
    }

    @BeforeClass
    @SuppressWarnings("unchecked")
    public static void install() throws Exception {
        TrajectoryReopenRecordTest.install();
        nma = NetworkFixture.nma;
        Field lockMap = com.caversoft.structure.controller.StructureController.class.getDeclaredField("locks");
        lockMap.setAccessible(true);
        locks = (Map<Structure, ReentrantReadWriteLock>) lockMap.get(RoundTrip.structures);
        Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        unsafe = (Unsafe) theUnsafe.get(null);
        side = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "write-lock-side");
            t.setDaemon(true);
            return t;
        });
    }

    @After
    public void close() throws Exception {
        SafePoints.clear();
        Field timer = DynamicsController.class.getDeclaredField("timer");
        timer.setAccessible(true);
        ((javax.swing.Timer) timer.get(DynamicsController.getDefault())).stop();
        TrajectoryReopenRecordTest.waitForWorkers();
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(s);
        }
        RoundTrip.clearSession();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    // ---------------------------------------------------------------- a, Compute trajectory

    @Test
    public void aTheTrajectorysFramesReachAReaderWhollyBeforeOrAfter() throws Exception {
        Structure s = withATrajectory("wlock_traj");
        NMAResult r = nma.getLatestCompletedNMAResultByStructure(s).get();
        String before = frames(s);
        // the next request, from the window: mode 8
        nma.setActiveModeByStruct(s, NetworkFixture.mode(r, 8), false);
        RoundTrip.structures.getActiveStructures().clear();
        RoundTrip.structures.getActiveStructures().add(s);
        Window window = window();
        SafePoints.Hold hold = SafePoints.hold("trajectory.before-apply", s.getName());
        int ends = TrajectoryReopenRecordTest.lines(RUN_END);
        SwingUtilities.invokeAndWait(() -> {
            try {
                Method m = NMATopComponent.class.getDeclaredMethod("performTrajectoryComputation", Structure.class);
                m.setAccessible(true);
                m.invoke(window, s);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        assertTrue("the trajectory reached its apply", hold.awaitReached(180));
        Seen seen = readWhileTheWriteRuns(s, () -> frames(s), hold::release);
        TrajectoryReopenRecordTest.waitForLines(RUN_END, ends + 1);
        TrajectoryReopenRecordTest.waitForWorkers();
        String after = frames(s);
        record("a Compute trajectory: the reader " + seen + "; the new frames applied " + !after.equals(before));
        assertTrue("the reader took the read lock", seen.acquired);
        assertFalse("a reader under the read lock saw the frames change: " + seen, seen.changed);
        assertNotEquals("the new trajectory is applied", before, after);
    }

    // ---------------------------------------------------------------- b, a save

    @Test
    public void bTheSavesStopAndReturnReachAReaderWhollyBeforeOrAfter() throws Exception {
        Structure s = withATrajectory("wlock_save");
        DynamicsController dynamics = DynamicsController.getDefault();
        SwingUtilities.invokeAndWait(() -> {
            dynamics.setStructure(s);
            dynamics.setCurentFrame(11);
        });
        File cws = new File(RoundTrip.folder("wlock_save"), "save.cws");
        Seen during = readDuringASave(s, cws);
        record("b a save: the reader " + during + "; the frame after the save " + s.getCurrentFrame());
        assertTrue("the reader took the read lock", during.acquired);
        assertFalse("a reader under the read lock saw the current frame change during the save: " + during,
                during.changed);
        assertEquals("after the save, the frame shown", 11f, s.getCurrentFrame(), 0f);
    }

    /** A reader holding the read lock while a save runs on another thread; the save starts once the reader holds it. */
    private static Seen readDuringASave(Structure s, File cws) throws Exception {
        CountDownLatch acquired = new CountDownLatch(1);
        Future<Seen> reader = side.submit(() -> read(s, () -> Float.toString(s.getCurrentFrame()), acquired));
        assertTrue("the reader holds the read lock", acquired.await(120, TimeUnit.SECONDS));
        Future<Boolean> save = side.submit(() -> {
            // the session listening as a save needs it (as LoadsAtOnce.listen, inline: that class is newer than 73f604e55)
            RoundTrip.isolate();
            RoundTrip.structures.addStructureListener(nma);
            RoundTrip.workspace.addWorkspaceListener(nma);
            RoundTrip.workspace.addWorkspaceDataListener(nma);
            RoundTrip.workspace.addWorkspaceStateListener(nma);
            try {
                return RoundTrip.workspace.save(cws, true, true);
            } finally {
                RoundTrip.structures.removeStructureListener(nma);
                RoundTrip.workspace.removeWorkspaceListener(nma);
                RoundTrip.workspace.removeWorkspaceDataListener(nma);
                RoundTrip.workspace.removeWorkspaceStateListener(nma);
            }
        });
        Seen seen = reader.get(180, TimeUnit.SECONDS);
        assertTrue("saved", save.get(300, TimeUnit.SECONDS));
        return seen;
    }

    // ---------------------------------------------------------------- c, a reopen whose trajectory is rebuilt

    @Test
    public void cTheRebuildsFramesAndStartingFrameReachAReaderWhollyBeforeOrAfter() throws Exception {
        NMAConfiguration configuration = NMAConfiguration.getDefault();
        Object threshold = configuration.getParameter(THRESHOLD);
        configuration.setParameter(THRESHOLD, 1000);
        Saved saved;
        try {
            saved = TrajectoryReopenRecordTest.showAndSave("wlock_rebuild", TrajectoryReopenRecordTest::oneMode, null);
        } finally {
            configuration.setParameter(THRESHOLD, threshold);
        }
        RoundTrip.clearSession();
        SafePoints.Hold hold = SafePoints.hold("rebuild.before-apply", saved.name);
        Future<Structure> reopen = side.submit(() -> TrajectoryReopenRecordTest.reopen(saved.cws, saved.name));
        assertTrue("the rebuild reached its apply", hold.awaitReached(300));
        Structure s = RoundTrip.structure(saved.name);
        assertTrue("the reopened structure", s != null);
        Seen seen = readWhileTheWriteRuns(s, () -> frames(s) + "|frame " + s.getCurrentFrame(), hold::release);
        Structure again = reopen.get(600, TimeUnit.SECONDS);
        record("c a rebuilt reopen: the reader " + seen + "; frames after " + again.getSnapshotCount()
                + ", current frame " + again.getCurrentFrame());
        assertTrue("the reader took the read lock", seen.acquired);
        assertFalse("a reader under the read lock saw the rebuild's writes: " + seen, seen.changed);
        assertEquals("the rebuilt frames", saved.shown.count, again.getSnapshotCount());
    }

    // ---------------------------------------------------------------- helpers

    /** A structure with modes and a first trajectory (mode 7) shown. */
    private static Structure withATrajectory(String name) throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), name, "A");
        NMAResult r = NetworkFixture.modes(s);
        List<String> names = NetworkFixture.chosenChains(s);
        List<com.caversoft.structure.primary.Chain> chains = s.getChains().stream()
                .filter(ch -> names.contains(ch.getIdentifier())).collect(Collectors.toList());
        nma.getInitialPositionMapByStruct(s, 0);
        ModeTrajectory trajectory = new ModeTrajectory.Builder(s, null).chains(chains).amplitude(5f).build();
        nma.addActiveModeTrajectorySet(s, trajectory);
        TrajectoryReopenRecordTest.oneMode(s, r);
        TrajectoryReopenRecordTest.waitForWorkers();
        assertTrue("a trajectory shown", s.getSnapshotCount() > 1);
        return s;
    }

    /**
     * The reader started on a thread of its own; once it holds the read lock (or after 2 s, if a writer holds the
     * lock), the write is let go; the reader's own view returned when it ends.
     */
    private static Seen readWhileTheWriteRuns(Structure s, Supplier<String> state, Runnable letTheWriteGo)
            throws Exception {
        CountDownLatch acquired = new CountDownLatch(1);
        Future<Seen> reader = side.submit(() -> read(s, state, acquired));
        acquired.await(2, TimeUnit.SECONDS);
        letTheWriteGo.run();
        return reader.get(300, TimeUnit.SECONDS);
    }

    /** Takes the read lock as an export does, and reads the state until it changes, a writer waits, or 30 s pass. */
    private static Seen read(Structure s, Supplier<String> state, CountDownLatch acquired) throws Exception {
        Seen seen = new Seen();
        ReentrantReadWriteLock lock = locks.get(s);
        if (lock == null || !lock.readLock().tryLock(120, TimeUnit.SECONDS)) {
            acquired.countDown();
            return seen;
        }
        long t0 = System.currentTimeMillis();
        try {
            seen.acquired = true;
            acquired.countDown();
            seen.first = state.get();
            while (System.currentTimeMillis() - t0 < 30_000) {
                String now;
                try {
                    now = state.get();
                } catch (RuntimeException e) {
                    seen.failure = e.getClass().getSimpleName();
                    seen.changed = true;
                    break;
                }
                seen.reads++;
                if (!now.equals(seen.first)) {
                    seen.changed = true;
                    seen.last = now;
                    break;
                }
                if (lock.hasQueuedThreads()) {
                    seen.queued = true;
                    break;
                }
            }
        } finally {
            seen.heldMs = System.currentTimeMillis() - t0;
            lock.readLock().unlock();
        }
        return seen;
    }

    /** The frames: their count and, for each, its first atom's position. */
    private static String frames(Structure s) {
        int count = s.getSnapshotCount();
        StringBuilder b = new StringBuilder().append(count).append(':');
        for (int k = 0; k < count; k++) {
            javax.vecmath.Vector3f v = s.getAtomPositions().getSnapshot(k).get(0);
            b.append(Float.floatToIntBits(v.x) ^ Float.floatToIntBits(v.y) ^ Float.floatToIntBits(v.z)).append(',');
        }
        return b.toString();
    }

    private static Window window() throws Exception {
        Window w = (Window) unsafe.allocateInstance(Window.class);
        set(w, "nmaController", nma);
        set(w, "structureController", RoundTrip.structures);
        TunnelController tunnels = Lookup.getDefault().lookup(TunnelController.class);
        set(w, "tunnelController", tunnels != null ? tunnels : new TunnelController());
        DefaultListModel<NMA> listed = new DefaultListModel<>();
        listed.addElement(null);
        JList<NMA> list = new JList<>(listed);
        list.setSelectedIndex(0);
        set(w, "testListSel", list);
        return w;
    }

    private static void set(Object target, String field, Object value) throws Exception {
        Field f = NMATopComponent.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static void record(String line) {
        System.out.println("WRITELOCK|" + line);
    }
}
