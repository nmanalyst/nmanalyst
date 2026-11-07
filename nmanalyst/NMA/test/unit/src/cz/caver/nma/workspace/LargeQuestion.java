package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.NMAConfiguration;
import cz.caver.nma.workspace.TrajectoryReopenRecordTest.Saved;
import java.awt.Dialog;
import java.awt.Window;
import java.io.File;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import javax.swing.SwingUtilities;

import static org.junit.Assert.assertTrue;

/**
 * The large-trajectory question at a workspace load (T27), for its tests: its thresholds lowered in the test session
 * (as the atom limit is), a daemon that answers it as the test says, and a load of a saved workspace that does not wait.
 */
final class LargeQuestion {

    static final String TITLE = "Large Trajectory Warning";
    static final String LOAD = "Load Trajectory";
    static final String RECOMPUTE = "Recompute Trajectory";
    static final String SKIP = "Skip";
    /** The point where the question is due (NMAController); a test holds the load there. */
    static final String POINT = "trajectory.large-question";
    private static final String[] THRESHOLDS = {"LARGE_TRAJECTORY_ATOMS", "LARGE_TRAJECTORY_FRAMES",
        "LARGE_TRAJECTORY_HEAP_SHARE"};

    /** The questions answered, by the answer given. */
    static final List<String> ASKED = new CopyOnWriteArrayList<>();
    /** The answer the daemon gives, or null: it then leaves the question open. */
    static volatile String answer;
    private static Thread answerer;
    private static final Object[] before = new Object[THRESHOLDS.length];
    private static Saved saved;

    private LargeQuestion() {
    }

    static void install() throws Exception {
        TrajectoryReopenRecordTest.install();
        answerer = new Thread(() -> {
            java.util.Set<Window> pressed = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    for (Window w : Window.getWindows()) {
                        String given = answer;
                        if (w instanceof Dialog && w.isShowing() && TITLE.equals(((Dialog) w).getTitle())
                                && given != null && pressed.add(w)) {
                            ASKED.add(given);
                            // posted, never waited for: the test may hold the screen thread
                            SwingUtilities.invokeLater(() -> ModalDriver.press((Dialog) w, given));
                        }
                    }
                    Thread.sleep(50);
                } catch (InterruptedException stop) {
                    return;
                } catch (Exception again) {
                    // look again
                }
            }
        }, "large-question-answerer");
        answerer.setDaemon(true);
        answerer.start();
    }

    static void uninstall() throws Exception {
        if (answerer != null) {
            answerer.interrupt();
        }
        TrajectoryReopenRecordTest.uninstall();
    }

    /** The question's thresholds lowered so that outp's saved trajectory asks it: 1,000 atoms, any memory estimate. */
    static void lowerTheThresholds() {
        NMAConfiguration configuration = NMAConfiguration.getDefault();
        for (int i = 0; i < THRESHOLDS.length; i++) {
            before[i] = configuration.getParameter(THRESHOLDS[i]);
        }
        configuration.setParameter(THRESHOLDS[0], 1000);
        configuration.setParameter(THRESHOLDS[1], 1000);
        configuration.setParameter(THRESHOLDS[2], 0.0);
    }

    static void restoreTheThresholds() {
        NMAConfiguration configuration = NMAConfiguration.getDefault();
        for (int i = 0; i < THRESHOLDS.length; i++) {
            configuration.setParameter(THRESHOLDS[i], before[i]);
        }
    }

    /** outp's trajectory of mode 7, saved with its frames (below the atom limit) and its record, made once. */
    static Saved saved() throws Exception {
        if (saved == null) {
            saved = TrajectoryReopenRecordTest.showAndSave("lq", TrajectoryReopenRecordTest::oneMode,
                    TrajectoryReopenRecordTest::otherSelection);
            RoundTrip.clearSession();
        }
        return saved;
    }

    /** Starts loading the workspace in a fresh session, on its own thread; returns the load's own result. */
    static Future<Boolean> startLoad(File cws) throws Exception {
        RoundTrip.clearSession();
        RoundTrip.asAFreshStart();
        RoundTrip.isolate();
        RoundTrip.structures.addStructureListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceDataListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceStateListener(NetworkFixture.nma);
        ExecutorService loader = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "large-question-load");
            t.setDaemon(true);
            return t;
        });
        Future<Boolean> done = loader.submit(() -> RoundTrip.workspace.load(cws));
        loader.shutdown();
        return done;
    }

    /** After a load: the listeners off again. */
    static void endLoad() {
        RoundTrip.structures.removeStructureListener(NetworkFixture.nma);
        RoundTrip.workspace.removeWorkspaceListener(NetworkFixture.nma);
        RoundTrip.workspace.removeWorkspaceDataListener(NetworkFixture.nma);
        RoundTrip.workspace.removeWorkspaceStateListener(NetworkFixture.nma);
    }

    static boolean waitUntil(BooleanSupplier condition, long seconds) throws InterruptedException {
        long end = System.currentTimeMillis() + seconds * 1000;
        while (!condition.getAsBoolean() && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        return condition.getAsBoolean();
    }

    /** Every thread's stack, printed (prefix LQSTACK|), with what it waits for: for a hang, before the run is stopped. */
    static void printStacks() {
        for (ThreadInfo info : ManagementFactory.getThreadMXBean().dumpAllThreads(true, true)) {
            String name = info.getThreadName();
            StringBuilder s = new StringBuilder("LQSTACK|").append(name).append(" ").append(info.getThreadState());
            if (info.getLockName() != null) {
                s.append(" on ").append(info.getLockName());
            }
            if (info.getLockOwnerName() != null) {
                s.append(" owned by ").append(info.getLockOwnerName());
            }
            System.out.println(s);
            StackTraceElement[] stack = info.getStackTrace();
            for (int i = 0; i < Math.min(stack.length, 14); i++) {
                System.out.println("LQSTACK|    at " + stack[i]);
            }
        }
    }

    static Structure structure(String name) {
        return RoundTrip.structure(name);
    }

    static void record(String line) {
        System.out.println("LQ|" + line);
    }

    static void assertLoaded(Future<Boolean> load) throws Exception {
        assertTrue("the workspace loaded", load.get(600, TimeUnit.SECONDS));
    }
}
