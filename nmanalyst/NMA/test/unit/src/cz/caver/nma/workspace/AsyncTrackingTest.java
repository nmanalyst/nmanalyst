package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.model.NMAResult;
import cz.visitlab.core.controller.AbstractController;
import java.awt.Dialog;
import java.io.File;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import net.tascalate.concurrent.Promise;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * How NMA tracks its background computations (AbstractController's task list and what NMAController builds on it),
 * case by case, headless: computations at the same time, a compute clicked twice, the active structure changed, the
 * structure removed, a workspace loaded, Cancel, a trajectory request, and whether a finished computation's result can
 * be collected. Where a case needs a computation that stays running, a task that waits on a latch runs on the same
 * controller, through the same runAsyncTask the application's own long tasks use.
 */
public class AsyncTrackingTest {

    /** Records the messages the application shows, and shows none. */
    public static final class RecordingDialogs extends DialogDisplayer {

        static final List<String> MESSAGES = new CopyOnWriteArrayList<>();

        @Override
        public Object notify(NotifyDescriptor descriptor) {
            MESSAGES.add(String.valueOf(descriptor.getMessage()));
            return NotifyDescriptor.OK_OPTION;
        }

        @Override
        public Dialog createDialog(DialogDescriptor descriptor) {
            throw new UnsupportedOperationException("no dialog in this test");
        }
    }

    /** The failures logged at SEVERE, and the exceptions no code caught, while a test runs. */
    private static final List<String> FAILURES = new CopyOnWriteArrayList<>();
    private static final Handler SEVERE = new Handler() {
        @Override
        public void publish(LogRecord r) {
            if (r.getLevel().intValue() >= Level.SEVERE.intValue()) {
                FAILURES.add(r.getMessage() + (r.getThrown() != null ? ": " + r.getThrown() : ""));
            }
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    };
    private static Thread.UncaughtExceptionHandler previousHandler;
    /** The titles of the dialog windows the closer shut (the load's error dialog is a raw JOptionPane of its own). */
    private static final List<String> DIALOGS = new CopyOnWriteArrayList<>();
    private static Thread closer;

    private final List<Structure> opened = new ArrayList<>();
    private final List<CountDownLatch> latches = new ArrayList<>();

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(RecordingDialogs.class);
        Logger.getLogger("").addHandler(SEVERE);
        // as WorkspaceOpensTest does: a dialog window that shows (the load's error dialog) is recorded and closed
        closer = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    for (java.awt.Window w : java.awt.Window.getWindows()) {
                        if (w instanceof java.awt.Dialog && w.isShowing()) {
                            DIALOGS.add(String.valueOf(((java.awt.Dialog) w).getTitle()));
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
        }, "async-tracking-dialog-closer");
        closer.setDaemon(true);
        closer.start();
        previousHandler = Thread.getDefaultUncaughtExceptionHandler();
        // only what the code under test throws: the harness's own GUI stand-ins fail on their own at times
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            java.io.StringWriter trace = new java.io.StringWriter();
            e.printStackTrace(new java.io.PrintWriter(trace));
            if (trace.toString().contains("at cz.caver.nma.") || trace.toString().contains("at cz.visitlab.core.controller.")) {
                FAILURES.add("uncaught in " + t.getName() + ": " + e);
            }
            System.err.print(trace);
        });
    }

    @AfterClass
    public static void uninstall() throws Exception {
        if (closer != null) {
            closer.interrupt();
        }
        Logger.getLogger("").removeHandler(SEVERE);
        Thread.setDefaultUncaughtExceptionHandler(previousHandler);
        NetworkFixture.uninstall();
    }

    @Before
    public void clean() {
        FAILURES.clear();
        RecordingDialogs.MESSAGES.clear();
    }

    @After
    public void release() throws Exception {
        for (CountDownLatch l : latches) {
            l.countDown();
        }
        waitForWorkers(NetworkFixture.nma);
        for (Structure s : opened) {
            if (RoundTrip.structures.getStructures().contains(s)) {
                NetworkFixture.close(s);
            }
        }
        waitForTheEventThread();
    }

    // ---------------------------------------------------------------- the controllers, as the application has them

    private static Set<?> tasks(AbstractController controller) throws Exception {
        Field f = AbstractController.class.getDeclaredField("tasks");
        f.setAccessible(true);
        return (Set<?>) f.get(controller);
    }

    private static AbstractController nested(String field) throws Exception {
        Field f = cz.caver.nma.NMAController.class.getDeclaredField(field);
        f.setAccessible(true);
        return (AbstractController) f.get(NetworkFixture.nma);
    }

    /** A task on the controller through runAsyncTask, as computeCombineTrajFromChart and renderCorrelationChart start theirs. */
    @SuppressWarnings("unchecked")
    private static Promise<Void> run(AbstractController controller, String message, Runnable runnable) throws Exception {
        Method m = AbstractController.class.getDeclaredMethod("runAsyncTask", String.class, Runnable.class);
        m.setAccessible(true);
        return (Promise<Void>) m.invoke(controller, message, runnable);
    }

    /** A task that runs until its latch opens (or the test ends). */
    private Runnable waiting(CountDownLatch started, CountDownLatch release) {
        latches.add(release);
        return () -> {
            started.countDown();
            try {
                release.await(120, TimeUnit.SECONDS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        };
    }

    private Structure open(File pdb, String name, String... chains) throws Exception {
        Structure s = NetworkFixture.open(pdb, name, chains);
        opened.add(s);
        return s;
    }

    private static Promise<LinkedHashSet<NMAResult>> modes(Structure s) {
        return NetworkFixture.nma.computeNormalModesAsync(s, r -> {
        });
    }

    private static void waitForTheEventThread() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
        });
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    /** Waits for the promise, and for the completion handlers it posts to the event thread. */
    private static <T> T end(Promise<T> p) throws Exception {
        try {
            return p.get(300, TimeUnit.SECONDS);
        } finally {
            waitForTheEventThread();
        }
    }

    /**
     * Collects garbage until the reference is cleared, as NbTestCase.assertGC does, without its heap scanner: the
     * suite's runner (build-nma.sh) has none on its classpath, and assertGC needs it from its first call.
     */
    private static void assertCollected(String text, WeakReference<?> ref) throws Exception {
        List<byte[]> pressure = new ArrayList<>();
        for (int i = 0; i < 50 && ref.get() != null; i++) {
            System.gc();
            System.runFinalization();
            try {
                pressure.add(new byte[1 << 20]);
                if (pressure.size() > 256) {
                    pressure.clear();
                }
            } catch (OutOfMemoryError full) {
                pressure.clear();
            }
            if (i % 3 == 0) {
                Thread.sleep(100);
            }
        }
        pressure.clear();
        assertNull(text, ref.get());
    }

    private static boolean cancelled(Promise<?> p) throws Exception {
        try {
            p.get(60, TimeUnit.SECONDS);
            return false;
        } catch (CancellationException ex) {
            return true;
        } catch (ExecutionException ex) {
            Throwable c = ex.getCause();
            while (c != null && !(c instanceof CancellationException)) {
                c = c.getCause();
            }
            return c != null;
        } finally {
            waitForTheEventThread();
        }
    }

    /**
     * Waits until no computation the controller started still runs. A cancelled computation's worker runs on to its
     * end (a promise's cancel does not stop it), and what it throws then belongs to the test that started it.
     */
    private static void waitForWorkers(AbstractController controller) throws Exception {
        long end = System.currentTimeMillis() + 120_000;
        while (System.currentTimeMillis() < end) {
            boolean running = false;
            for (Object task : tasks(controller)) {
                running |= !((java.util.concurrent.Future<?>) task).isDone();
            }
            if (!running) {
                break;
            }
            Thread.sleep(50);
        }
        waitForTheEventThread();
    }

    private static void assertNoFailure() throws Exception {
        waitForWorkers(NetworkFixture.nma);
        assertEquals("failures logged or not caught", new ArrayList<String>(), new ArrayList<>(FAILURES));
    }

    // ---------------------------------------------------------------- a, b: computations at the same time

    /**
     * a. Modes and a trajectory at the same time on the same controller (8e3d166df's first exception): the modes finish
     * while the trajectory runs; the trajectory stays tracked (pending, and its Cancel reaches it), the modes land on
     * their structure, and nothing fails.
     */
    @Test
    public void aModesAndATrajectoryAtTheSameTime() throws Exception {
        Structure s = open(NetworkFixture.t3r(), "async_a", "A");
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Promise<Void> trajectory = run(NetworkFixture.nma, "Computing Normal Mode trajectory.", waiting(started, release));
        assertTrue(started.await(30, TimeUnit.SECONDS));
        LinkedHashSet<NMAResult> set = end(modes(s));
        assertSame("the modes landed on their structure", set.iterator().next(), NetworkFixture.latest().get(s));
        assertFalse("the trajectory still runs", trajectory.isDone());
        assertTrue("a running trajectory is pending after the modes finished", NetworkFixture.nma.isAsyncTaskPending());
        NetworkFixture.nma.cancelAsyncTask();
        assertTrue("the progress Cancel reaches the trajectory still running", cancelled(trajectory));
        assertNoFailure();
    }

    /**
     * b. Many correlation charts at once (its second exception): eight rendering tasks on the controller; four finish,
     * the other four stay tracked and Cancel reaches each of them; nothing fails.
     */
    @Test
    public void bManyCorrelationChartsAtOnce() throws Exception {
        List<Promise<Void>> charts = new ArrayList<>();
        List<CountDownLatch> releases = new ArrayList<>();
        CountDownLatch started = new CountDownLatch(8);
        for (int i = 0; i < 8; i++) {
            CountDownLatch release = new CountDownLatch(1);
            releases.add(release);
            charts.add(run(NetworkFixture.nma, "Rendering-chart" + i, waiting(started, release)));
        }
        assertTrue(started.await(30, TimeUnit.SECONDS));
        for (int i = 0; i < 4; i++) {
            releases.get(i).countDown();
            end(charts.get(i));
        }
        assertTrue("four charts still render: pending", NetworkFixture.nma.isAsyncTaskPending());
        NetworkFixture.nma.cancelAsyncTask();
        int reached = 0;
        for (int i = 4; i < 8; i++) {
            reached += cancelled(charts.get(i)) ? 1 : 0;
        }
        assertEquals("charts still rendering that Cancel reached", 4, reached);
        assertNoFailure();
    }

    // ---------------------------------------------------------------- c, d, e: one structure's computations

    /** c. Compute clicked twice quickly on one structure: today the second cancels the first, says so, and stores its own. */
    @Test
    public void cComputeClickedTwiceOnOneStructure() throws Exception {
        Structure s = open(NetworkFixture.raw4tpo(), "async_c", "A");
        Promise<LinkedHashSet<NMAResult>> first = modes(s);
        Promise<LinkedHashSet<NMAResult>> second = modes(s);
        assertTrue("the first computation was cancelled", cancelled(first));
        LinkedHashSet<NMAResult> set = end(second);
        assertSame("the second computation's result is stored", set.iterator().next(), NetworkFixture.latest().get(s));
        assertTrue(RecordingDialogs.MESSAGES.toString(), RecordingDialogs.MESSAGES.stream().anyMatch(m -> m.startsWith("Previous computation was cancelled")));
        assertNoFailure();
    }

    /** d. The active structure changed while modes are computed: the result lands on its own structure only. */
    @Test
    public void dActiveStructureChangedWhileComputing() throws Exception {
        Structure s = open(NetworkFixture.raw4tpo(), "async_d1", "A");
        Structure other = open(NetworkFixture.t3r(), "async_d2", "A");
        RoundTrip.structures.setActiveStructure(s);
        Promise<LinkedHashSet<NMAResult>> p = modes(s);
        RoundTrip.structures.setActiveStructure(other);
        assertFalse("the change came while the modes ran", p.isDone());
        LinkedHashSet<NMAResult> set = end(p);
        NMAResult r = set.iterator().next();
        assertSame(s, r.getStructure());
        assertSame(r, NetworkFixture.latest().get(s));
        assertNull("nothing landed on the new active structure", NetworkFixture.latest().get(other));
        assertNoFailure();
    }

    /** e. The structure removed while modes are computed: nothing fails, nothing is stored for it. */
    @Test
    public void eStructureRemovedWhileComputing() throws Exception {
        Structure s = open(NetworkFixture.raw4tpo(), "async_e", "A");
        Promise<LinkedHashSet<NMAResult>> p = modes(s);
        assertFalse("the removal comes while the modes run", p.isDone());
        NetworkFixture.close(s);
        assertTrue("the computation of a removed structure ended cancelled", cancelled(p));
        Thread.sleep(500);
        waitForTheEventThread();
        assertFalse("nothing stored for the removed structure", NetworkFixture.latest().containsKey(s));
        assertNoFailure();
    }

    /**
     * j. The modes computation of a structure removed while it runs ends quietly: one line at INFO names the
     * structure, nothing is logged at SEVERE or ERROR, nothing is stored.
     */
    @Test
    public void jARemovedStructuresComputationEndsQuietly() throws Exception {
        Structure s = open(NetworkFixture.raw4tpo(), "async_j_gone", "A");
        Promise<LinkedHashSet<NMAResult>> p = modes(s);
        assertFalse("the removal comes while the modes run", p.isDone());
        NetworkFixture.close(s);
        assertTrue("the computation of a removed structure ended cancelled", cancelled(p));
        assertNoFailure();
        List<String> lines = new ArrayList<>();
        for (String line : RoundTrip.linesWith("async_j_gone").split("\n")) {
            // the computation's own line, not the removal's
            if (line.toLowerCase(java.util.Locale.ROOT).contains("normal modes") && line.contains("removed")) {
                lines.add(line);
            }
        }
        assertEquals("one line of the computation about the removed structure: " + lines, 1, lines.size());
        assertTrue(lines.get(0), lines.get(0).startsWith("INFO|"));
        assertFalse("an error logged for it: " + RoundTrip.linesWith("async_j_gone"),
                RoundTrip.linesWith("async_j_gone").contains("ERROR|"));
        assertFalse("nothing stored for the removed structure", NetworkFixture.latest().containsKey(s));
    }

    // ---------------------------------------------------------------- f: a workspace loaded during a computation

    /**
     * The workspace controller's state: its loading flag, its last refusal, the start-up registration's latch (0 when it
     * ended) and its failure, each read from its own field.
     */
    static String workspaceState() {
        StringBuilder b = new StringBuilder();
        for (String name : new String[]{"loading", "lastLoadRefused", "registration", "registrationFailure"}) {
            try {
                Field f = RoundTrip.workspace.getClass().getDeclaredField(name);
                f.setAccessible(true);
                Object v = f.get(RoundTrip.workspace);
                if (v instanceof CountDownLatch) {
                    v = "latch " + ((CountDownLatch) v).getCount();
                }
                b.append(name).append('=').append(v).append("; ");
            } catch (Exception e) {
                b.append(name).append(" unread (").append(e).append("); ");
            }
        }
        return b.toString().trim();
    }

    /**
     * Every thread now inside a workspace load or the start-up registration (WorkspaceControllerImpl's load, loadNow,
     * registerWorkspace, or a test's held registration): its name, its state, its stack, and the test class and method
     * on that stack when there is one (a load run on another thread shows none).
     */
    static String threadsInLoad() {
        StringBuilder b = new StringBuilder();
        int n = 0;
        for (Map.Entry<Thread, StackTraceElement[]> e : Thread.getAllStackTraces().entrySet()) {
            StackTraceElement[] stack = e.getValue();
            boolean inLoad = false;
            String test = null;
            for (StackTraceElement f : stack) {
                String c = f.getClassName();
                String m = f.getMethodName();
                if (c.endsWith("WorkspaceControllerImpl") && (m.equals("load") || m.equals("loadNow") || m.startsWith("register")
                        || m.startsWith("awaitRegistration"))
                        || c.endsWith("TestWorkspace") && m.contains("egistration")) {
                    inLoad = true;
                }
                if (test == null && c.startsWith("cz.caver.") && c.endsWith("Test") && !c.endsWith("AsyncTrackingTest")) {
                    test = c.substring(c.lastIndexOf('.') + 1) + "." + m;
                }
            }
            if (!inLoad) {
                continue;
            }
            n++;
            b.append("\n  thread '").append(e.getKey().getName()).append("' ").append(e.getKey().getState())
                    .append(", started from the test ").append(test == null ? "(none on its stack)" : test).append(':');
            for (int i = 0; i < stack.length && i < 40; i++) {
                b.append("\n    at ").append(stack[i]);
            }
        }
        return n + " thread(s) inside a workspace load or the registration" + b;
    }

    /** Why a load returned false: the controller's own flags, its refusal messages, its logged error, the dialogs shut. */
    private static String whyNotLoaded(int logBefore, int dialogsBefore) {
        StringBuilder b = new StringBuilder(" (it returned false: " + workspaceState() + "; " + threadsInLoad() + ";");
        for (String name : new String[]{"lastLoadRefused", "loading", "registrationFailure"}) {
            try {
                Field f = RoundTrip.workspace.getClass().getDeclaredField(name);
                f.setAccessible(true);
                b.append(' ').append(name).append('=').append(f.get(RoundTrip.workspace)).append(';');
            } catch (Exception e) {
                b.append(' ').append(name).append(" unread (").append(e).append(");");
            }
        }
        b.append(" refusal messages ").append(RecordingDialogs.MESSAGES).append(';');
        List<String> lines = new ArrayList<>();
        for (String l : RoundTrip.log.lines.subList(logBefore, RoundTrip.log.lines.size())) {
            if ((l.startsWith("ERROR") || l.startsWith("WARN")) && lines.size() < 60) {
                lines.add(l);
            }
        }
        b.append(" its ERROR and WARN lines ").append(lines).append(';');
        b.append(" dialogs shut ").append(DIALOGS.subList(dialogsBefore, DIALOGS.size())).append(')');
        return b.toString();
    }

    /**
     * f. A workspace loaded while modes are computed: the load succeeds, nothing fails, the old result goes nowhere.
     * The controller listens to structures and the workspace during the load, as the application registers it
     * (NMAController's own addStructureListener); the suite's harness otherwise keeps only the loader listening.
     */
    @Test
    public void fWorkspaceLoadedWhileComputing() throws Exception {
        // the state f starts from, printed each run: a refusal's source, if one is already there, shows here
        System.out.println("FSTART|" + workspaceState() + "|" + threadsInLoad().replace("\n", " | "));
        Structure small = open(NetworkFixture.t3r(), "async_f_saved", "A");
        NetworkFixture.modes(small);
        File cws = new File(RoundTrip.folder("async_f"), "saved.cws");
        RoundTrip.isolate();
        RoundTrip.workspace.addWorkspaceListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceDataListener(NetworkFixture.nma);
        try {
            assertTrue("the workspace was saved", RoundTrip.workspace.save(cws, true, true));
        } finally {
            RoundTrip.workspace.removeWorkspaceListener(NetworkFixture.nma);
            RoundTrip.workspace.removeWorkspaceDataListener(NetworkFixture.nma);
        }
        NetworkFixture.close(small);
        Structure big = open(NetworkFixture.raw4tpo(), "async_f_running", "A");
        Promise<LinkedHashSet<NMAResult>> p = modes(big);
        assertFalse("the load comes while the modes run", p.isDone());
        RoundTrip.isolate();
        RoundTrip.structures.addStructureListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceDataListener(NetworkFixture.nma);
        try {
            int logBefore = RoundTrip.log.lines.size();
            int dialogsBefore = DIALOGS.size();
            System.out.println("FLOAD|" + workspaceState());
            java.util.concurrent.Future<Boolean> load = java.util.concurrent.Executors.newSingleThreadExecutor()
                    .submit(() -> RoundTrip.workspace.load(cws));
            boolean loaded = load.get(300, TimeUnit.SECONDS);
            assertTrue("the workspace loaded" + (loaded ? "" : whyNotLoaded(logBefore, dialogsBefore)), loaded);
            assertTrue("the old computation ended", cancelled(p) || p.isDone());
            Thread.sleep(500);
            waitForTheEventThread();
            assertNotNull("the saved structure is back", RoundTrip.structure("async_f_saved"));
            for (NMAResult r : NetworkFixture.latest().values()) {
                assertFalse("the old computation's result is stored", r.getStructure() == big);
            }
            assertFalse(NetworkFixture.latest().containsKey(big));
            assertNoFailure();
        } finally {
            RoundTrip.structures.removeStructureListener(NetworkFixture.nma);
            RoundTrip.workspace.removeWorkspaceListener(NetworkFixture.nma);
            RoundTrip.workspace.removeWorkspaceDataListener(NetworkFixture.nma);
            Structure back = RoundTrip.structure("async_f_saved");
            if (back != null) {
                opened.add(back);
            }
        }
    }

    // ---------------------------------------------------------------- g, h: Cancel and the trajectory request

    /** g. Cancel while modes are computed: the computation ends cancelled, nothing is stored, the next one runs. */
    @Test
    public void gCancelWhileComputing() throws Exception {
        Structure s = open(NetworkFixture.raw4tpo(), "async_g", "A");
        Promise<LinkedHashSet<NMAResult>> p = modes(s);
        assertFalse("Cancel comes while the modes run", p.isDone());
        NetworkFixture.nma.cancelAsyncTask();
        assertTrue("the computation ended cancelled", cancelled(p));
        Thread.sleep(500);
        waitForTheEventThread();
        assertFalse("nothing stored after Cancel", NetworkFixture.latest().containsKey(s));
        LinkedHashSet<NMAResult> next = end(modes(s));
        assertSame("the next computation ran and stored its result", next.iterator().next(), NetworkFixture.latest().get(s));
        assertNoFailure();
    }

    /**
     * h. A trajectory requested while correlations are computed: the request (NMATopComponent calls
     * cancelRunningComputations before computeTraj) cancels a running trajectory on the trajectory controller, and
     * leaves the running correlation computation (computeCorrelationsForChains, the correlation manager) alone.
     */
    @Test
    public void hTrajectoryRequestedWhileCorrelationsRun() throws Exception {
        Structure s = open(NetworkFixture.raw4tpo(), "async_h", "A");
        NetworkFixture.modes(s);
        AbstractController trajectories = nested("trajControler");
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Promise<Void> trajectory = run(trajectories, "run trajetory", waiting(started, release));
        assertTrue(started.await(30, TimeUnit.SECONDS));
        java.util.Map<Structure, List<String>> chains = new java.util.HashMap<>();
        chains.put(s, NetworkFixture.chosenChains(s));
        Promise<List<org.apache.commons.lang3.tuple.Pair<Structure, cz.caver.nma.gui.correlation.CorrelationDataset>>> correlations
                = NetworkFixture.nma.computeCorrelationsForChains(chains, () -> {
                });
        assertFalse("the trajectory is requested while the correlations run", correlations.isDone());
        NetworkFixture.nma.cancelRunningComputations();
        assertTrue("the running trajectory was cancelled", cancelled(trajectory));
        List<org.apache.commons.lang3.tuple.Pair<Structure, cz.caver.nma.gui.correlation.CorrelationDataset>> done = end(correlations);
        assertEquals("the correlations finished, on their structure", 1, done.size());
        assertSame(s, done.get(0).getLeft());
        assertTrue("with a matrix", done.get(0).getRight() != null && !done.get(0).getRight().getDataItems().isEmpty());
        assertNoFailure();
    }

    // ---------------------------------------------------------------- i: the leak

    /** i. After a computation finishes, its result can be collected: nothing keeps the finished computation. */
    @Test
    public void iAFinishedComputationsResultCanBeCollected() throws Exception {
        Structure s = open(NetworkFixture.t3r(), "async_i", "A");
        Promise<LinkedHashSet<NMAResult>> p = modes(s);
        LinkedHashSet<NMAResult> set = end(p);
        assertFalse(set.isEmpty());
        WeakReference<Object> ref = new WeakReference<>(set);
        set = null;
        p = null;
        // the result is handed over before the computation's own cleanup ends, on its worker thread: the controller's
        // task list and the structure's running-computation map are waited for (at most ten seconds)
        Field running = cz.caver.nma.NMAController.class.getDeclaredField("activeNMAResultStructPromiseSetMap");
        running.setAccessible(true);
        Map<?, ?> runningByStructure = (Map<?, ?>) running.get(NetworkFixture.nma);
        long end = System.currentTimeMillis() + 10_000;
        while (System.currentTimeMillis() < end && (!tasks(NetworkFixture.nma).isEmpty() || runningByStructure.containsKey(s))) {
            Thread.sleep(20);
        }
        assertCollected("the finished computation's result is kept", ref);
    }
}
