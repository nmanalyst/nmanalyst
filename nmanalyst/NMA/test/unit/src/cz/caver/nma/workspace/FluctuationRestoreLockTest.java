package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.computation.SafePoints;
import cz.caver.nma.gui.NMATopComponent;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.renderer.NMAFluctuationListener;
import java.awt.EventQueue;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.AfterClass;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;
import sun.misc.Unsafe;

/**
 * The reopen's fluctuation restore and the structure's lock (apply 117, step 3; T31 a). A workspace saved with the
 * Fluctuations toggle on is reopened; its restore (NMAController.computeFluctuationsAsync) is held at the start of the
 * computation (the safe point fluctuations.compute), as a long computation is. Then: a screen step that takes the
 * structure's lock (the vector toggle, NMATopComponent.jToggleVectorsActionPerformed) does not wait for the restore;
 * and closing the structure while the restore runs applies no result to the closed structure and leaves nothing
 * locked. A hang test: run alone; a screen thread that does not answer within 2 s is reported with its stack.
 *
 * <p>(apply 212) The announcements are recorded by structure, not by name, from the start of the screen-thread step that
 * closes the structure: every announcement reaches the listeners on the screen thread, so one the load made while the
 * structure was open is delivered before that step, and one made by the close itself or after it is recorded. Each test ends when its restore has
 * ended, so no restore of it runs on into the next test.</p>
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class FluctuationRestoreLockTest {

    private static final String NAME = "restore_t3r";
    private static final String POINT = "fluctuations.compute";
    private static File cws;
    private static Unsafe unsafe;
    private static final List<Structure> COMPUTED = new CopyOnWriteArrayList<>();
    private static ExecutorService loads;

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

    /** Records the structures whose fluctuations are announced as computed. */
    public static final class Computed implements NMAFluctuationListener {

        @Override
        public void onComparativeModeActivated() {
        }

        @Override
        public void onComparativeModeDeactivated() {
        }

        @Override
        public void onStructuralAlignmentModeActivated() {
        }

        @Override
        public void onStructuresAlignmentComputed() {
        }

        @Override
        public void onFluctuationsComputed(List<Structure> structureList) {
            COMPUTED.addAll(structureList);
        }

        @Override
        public void onFluctuationsChanged(Structure structure) {
        }
    }

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        unsafe = (Unsafe) theUnsafe.get(null);
        NetworkFixture.nma.registerListener(new Computed());
        // a workspace saved with the Fluctuations toggle on: its reopen restores the fluctuations
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), NAME, "A");
        cz.caver.nma.model.NMAResult computed = NetworkFixture.modes(s);
        // a save keeps the fluctuations' state only for a structure that has fluctuations (hasFluctuations)
        NetworkFixture.nma.computeFluctuationsSequentially(s, computed);
        NetworkFixture.nma.setFluctuationBooleanStructMap(s, true);
        cws = new File(RoundTrip.folder("restore_lock"), NAME + ".cws");
        LoadsAtOnce.listen();
        try {
            assertTrue("saved", RoundTrip.workspace.save(cws, true, true));
        } finally {
            LoadsAtOnce.unlisten();
        }
        NetworkFixture.close(s);
        RoundTrip.clearSession();
        loads = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "restore-lock-load");
            t.setDaemon(true);
            return t;
        });
    }

    @After
    public void close() throws Exception {
        SafePoints.clear();
        LoadsAtOnce.closeAll();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    /** The reopen, its restore held at the start of the computation; the load's own future. */
    private static Future<Boolean> heldRestore(SafePoints.Hold hold) throws Exception {
        LoadsAtOnce.fresh();
        Future<Boolean> load = loads.submit(() -> RoundTrip.workspace.load(cws));
        assertTrue("the restore's computation reached its start", hold.awaitReached(180));
        return load;
    }

    @Test
    public void aTheVectorToggleDoesNotWaitForTheRestore() throws Exception {
        SafePoints.Hold hold = SafePoints.hold(POINT, NAME);
        Future<Boolean> load = heldRestore(hold);
        Structure s = RoundTrip.structure(NAME);
        assertTrue("the reopened structure", s != null);
        RoundTrip.structures.setActiveStructure(s);
        Window window = (Window) unsafe.allocateInstance(Window.class);
        set(window, "structureController", RoundTrip.structures);
        set(window, "nmaController", NetworkFixture.nma);
        long[] waited = {-1};
        String[] thrown = {"none"};
        long posted = System.currentTimeMillis();
        EventQueue.invokeLater(() -> {
            long t0 = System.nanoTime();
            try {
                Method m = NMATopComponent.class.getDeclaredMethod("jToggleVectorsActionPerformed",
                        java.awt.event.ActionEvent.class);
                m.setAccessible(true);
                m.invoke(window, (Object) null);
            } catch (Exception e) {
                Throwable cause = e.getCause() != null ? e.getCause() : e;
                thrown[0] = cause.getClass().getSimpleName();
            }
            waited[0] = (System.nanoTime() - t0) / 1_000_000;
        });
        boolean answers = screenAnswers(2000);
        if (!answers) {
            stacks("the vector toggle during the restore");
        }
        // the restore is let go 3 s after the toggle was asked for
        long rest = 3000 - (System.currentTimeMillis() - posted);
        if (rest > 0) {
            Thread.sleep(rest);
        }
        hold.release();
        LoadsAtOnce.waitUntil(() -> waited[0] >= 0, 120);
        assertTrue("the reopen", load.get(300, TimeUnit.SECONDS));
        // the restore let go runs on after the reopen: the test ends when it has ended (apply 212), or the close after
        // the test stops it midway
        assertTrue("the restore ends", restoreEnded(s));
        record("vector toggle during the restore: the screen thread answers within 2 s " + answers + "; the toggle's"
                + " step took " + waited[0] + " ms (the restore was let go after 3000 ms); after the lock it threw "
                + thrown[0]);
        assertTrue("the screen thread does not wait for the restore", answers);
        assertTrue("the toggle's step does not wait for the restore: " + waited[0] + " ms", waited[0] < 2000);
    }

    @Test
    public void bClosingTheStructureDuringTheRestoreAppliesNoResultAndLeavesNothingLocked() throws Exception {
        SafePoints.Hold hold = SafePoints.hold(POINT, NAME);
        Future<Boolean> load = heldRestore(hold);
        Structure s = RoundTrip.structure(NAME);
        assertTrue("the reopened structure", s != null);
        // the close button's own call, on the screen thread; the record starts at the start of that same step (apply
        // 212): an announcement the load made while the structure was open is delivered before it; one made by the close
        // itself, or after it, is recorded
        javax.swing.SwingUtilities.invokeAndWait(() -> {
            COMPUTED.clear();
            RoundTrip.structures.removeStructure(s);
        });
        hold.release();
        load.get(300, TimeUnit.SECONDS);
        boolean ended = restoreEnded(s);
        boolean free = LoadsAtOnce.waitUntil(() -> freeForAnotherThread(s), 10);
        screenAnswers(5000);
        Map<?, ?> fluctuations = NetworkFixture.nma.getFluctMapRawByMode(s);
        record("structure closed during the restore: the restore ended " + ended + "; its lock free " + free
                + "; fluctuations announced for it " + announcedFor(s) + "; its fluctuation entries "
                + fluctuations.size());
        assertTrue("the restore ends", ended);
        assertTrue("nothing locked: the closed structure's lock is free", free);
        assertFalse("no result announced for the closed structure", announcedFor(s));
        assertEquals("no fluctuations kept for the closed structure", 0, fluctuations.size());
    }

    // ---- helpers ----

    /** The restore has ended when its in-progress mark is free; at most 120 s. */
    private static boolean restoreEnded(Structure s) throws Exception {
        return LoadsAtOnce.waitUntil(() -> {
            if (NetworkFixture.nma.tryStartFluctuationComputation(s)) {
                NetworkFixture.nma.endFluctuationComputation(s);
                return true;
            }
            return false;
        }, 120);
    }

    /** Whether fluctuations were announced for that structure itself (not another of the same name). */
    private static boolean announcedFor(Structure s) {
        for (Structure each : COMPUTED) {
            if (each == s) {
                return true;
            }
        }
        return false;
    }

    private static boolean freeForAnotherThread(Structure s) {
        if (RoundTrip.structures.tryLockStructureRead(s)) {
            RoundTrip.structures.unlockStructureRead(s);
            return true;
        }
        return false;
    }

    private static boolean screenAnswers(long millis) throws InterruptedException {
        CountDownLatch ran = new CountDownLatch(1);
        EventQueue.invokeLater(ran::countDown);
        return ran.await(millis, TimeUnit.MILLISECONDS);
    }

    private static void set(Object target, String field, Object value) throws Exception {
        Field f = NMATopComponent.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static void stacks(String when) {
        for (Map.Entry<Thread, StackTraceElement[]> each : Thread.getAllStackTraces().entrySet()) {
            Thread t = each.getKey();
            if (t.getName().startsWith("AWT-EventQueue")) {
                System.out.println("RESTORESTACK|" + when + ": " + t.getName() + " " + t.getState());
                StackTraceElement[] frames = each.getValue();
                for (int i = 0; i < Math.min(frames.length, 12); i++) {
                    System.out.println("RESTORESTACK|    at " + frames[i]);
                }
            }
        }
    }

    private static void record(String line) {
        System.out.println("RESTORELOCK|" + line);
    }
}
