package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAsCorrelationChartResult;
import cz.visitlab.core.controller.AbstractController;
import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import net.tascalate.concurrent.Promise;
import org.apache.commons.lang3.tuple.Pair;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestWatcher;
import org.junit.runner.Description;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * A computation no longer wanted stops its work. Each test starts a real computation,
 * waits until its worker is inside the call it cannot leave before its next safe point, raises one trigger, and checks:
 * the worker ends within BOUND_MS of leaving that call; nothing is stored for it; nothing is logged at SEVERE and no
 * exception goes uncaught; what it held is released; the next computation runs and gives the normal result. The
 * must-not-stop tests check that a computation the trigger is not about runs on to its normal result. Every check is
 * made and listed (one row per test in the file named by -Dstop.out), and the test fails with the list of those that
 * did not hold. RED today where the work runs on after its trigger.
 */
public class StopWorkTest {

    /**
     * A stop can land just after the last check before an uncut call (the modes' eigendecomposition, the correlations'
     * covariance products), which the work then finishes. So the bound counts from the end of the first uncut call that
     * ends after the stop reached the token, or from the stop itself when the worker is in no uncut call; the next
     * token check comes within half a second of that.
     */
    static final long BOUND_MS = 500;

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
    private static PrintWriter out;
    private static Thread answerer;

    /** The normal results, from one undisturbed run of each computation on outp. */
    private static int referenceModes;
    private static List<Double> referenceEigen;
    private static int referenceCorrelationItems;
    private static int referenceFluctuations;
    private static File savedWorkspace;

    /** A failed test's own log lines (its structures are named stop_<first two letters of the test>), for the reason. */
    @Rule
    public final TestWatcher logs = new TestWatcher() {
        @Override
        protected void failed(Throwable e, Description d) {
            String dir = System.getProperty("stop.logs");
            if (dir == null) {
                return;
            }
            try (PrintWriter w = new PrintWriter(new FileWriter(new File(dir, d.getMethodName() + ".log"), true))) {
                w.println("# " + e);
                w.println(RoundTrip.linesWith("stop_" + d.getMethodName().substring(0, 2)));
            } catch (Exception ignored) {
                // the dump is for reading only
            }
        }
    };

    private final List<Structure> opened = new ArrayList<>();
    private final List<String> checks = new ArrayList<>();
    private final List<String> failed = new ArrayList<>();

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        Logger.getLogger("").addHandler(SEVERE);
        previousHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            java.io.StringWriter trace = new java.io.StringWriter();
            e.printStackTrace(new java.io.PrintWriter(trace));
            if (trace.toString().contains("at cz.caver.nma.") || trace.toString().contains("at cz.visitlab.core.controller.")) {
                FAILURES.add("uncaught in " + t.getName() + ": " + e);
            }
            System.err.print(trace);
        });
        String path = System.getProperty("stop.out");
        out = new PrintWriter(new FileWriter(path != null ? path : new File(RoundTrip.folder("stop_out"), "stop.tsv").getPath(), true), true);
        // compNormalModes asks with a JOptionPane from its worker thread at 1,000 nodes or more (1CQZ): answered Yes
        answerer = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    java.awt.Dialog d = ModalDriver.waitForTitle("NMA Computation");
                    SwingUtilities.invokeAndWait(() -> ModalDriver.press(d, "Yes"));
                    Thread.sleep(500);
                } catch (InterruptedException stop) {
                    return;
                } catch (Throwable notYet) {
                    // no dialog within the driver's wait: look again
                }
            }
        }, "stop-answerer");
        answerer.setDaemon(true);
        answerer.start();

        Structure s = NetworkFixture.open(NetworkFixture.outp(), "stop_reference");
        try {
            NMAResult r = NetworkFixture.modes(s);
            referenceModes = r.getNMAs().getNMAList().size();
            referenceEigen = new ArrayList<>(r.getNMAs().getEigenvalues());
            referenceCorrelationItems = NetworkFixture.correlations(r, NetworkFixture.chosenChains(s)).getDataItems().size();
            end(NetworkFixture.nma.computeFluctuations(r));
            referenceFluctuations = NetworkFixture.nma.getFluctuationsByStruct(s).size();
        } finally {
            NetworkFixture.close(s);
        }
        Structure small = NetworkFixture.open(NetworkFixture.t3r(), "stop_saved", "A");
        NetworkFixture.modes(small);
        savedWorkspace = new File(RoundTrip.folder("stop_load"), "saved.cws");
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
        answerer.interrupt();
        Logger.getLogger("").removeHandler(SEVERE);
        Thread.setDefaultUncaughtExceptionHandler(previousHandler);
        out.close();
        NetworkFixture.uninstall();
    }

    @Before
    public void clean() {
        FAILURES.clear();
        AsyncTrackingTest.RecordingDialogs.MESSAGES.clear();
    }

    @After
    public void release() throws Exception {
        waitForWorkers();
        for (Structure s : opened) {
            if (inSessionOnScreen(s)) {
                NetworkFixture.close(s);
            }
        }
        waitForTheEventThread();
    }

    // ---------------------------------------------------------------- the worker, watched from outside

    /** A computation's worker thread, found by its stack, and when it left its uncut call and its computation. */
    static final class Worker {

        final Thread thread;
        final String frame;
        final String uncut;
        long triggerAt = -1;
        long leftUncutAt = -1;
        long endAt = -1;
        /** When the stop reached the computation (its token cancelled): -1 when it never did. */
        long signalAt = -1;
        /** The structure whose computation's token tells when the stop reached it. */
        Structure structure;
        /** The computation's end when the thread alone cannot tell it (a later computation can run on the same thread). */
        java.util.function.BooleanSupplier ended;
        /** The calls of the computation that no check cuts: a stop that lands before one lets the worker finish it. */
        String[] uncutCalls = {};
        /** Where the bound counts from: the end of the first uncut call that ends after the stop, else the stop. */
        long boundFrom = -1;
        /** The worker's top frames after the stop, every 50 ms when they change. */
        final List<String> samples = new ArrayList<>();
        /** The registry's handle type of the computation: its handle goes when its worker ends. */
        String handleType;
        /** The JVM's pause totals (garbage collection, time at safepoints, time reaching them) at the bound's start and at the end. */
        long[] pauseAtBound;
        long[] pauseAtEnd;

        private Worker(Thread thread, String frame, String uncut) {
            this.thread = thread;
            this.frame = frame;
            this.uncut = uncut;
        }

        static boolean has(StackTraceElement[] stack, String name) {
            for (StackTraceElement e : stack) {
                if (e.getMethodName().equals(name) || e.getClassName().startsWith(name)) {
                    return true;
                }
            }
            return false;
        }

        /** Waits (at most a minute) for a thread inside the computation's frame and inside its uncut call. */
        static Worker inside(String frame, String uncut, Set<Thread> excluded) throws Exception {
            long end = System.currentTimeMillis() + 60_000;
            Thread found = null;
            while (found == null && System.currentTimeMillis() < end) {
                for (Map.Entry<Thread, StackTraceElement[]> e : Thread.getAllStackTraces().entrySet()) {
                    if (!excluded.contains(e.getKey()) && has(e.getValue(), frame)) {
                        found = e.getKey();
                        break;
                    }
                }
                if (found == null) {
                    Thread.sleep(1);
                }
            }
            assertNotNull("no worker in " + frame, found);
            while (uncut != null && System.currentTimeMillis() < end) {
                StackTraceElement[] stack = found.getStackTrace();
                if (!has(stack, frame)) {
                    fail("the worker left " + frame + " before it was seen in " + uncut);
                }
                if (has(stack, uncut)) {
                    break;
                }
                Thread.sleep(1);
            }
            Worker w = new Worker(found, frame, uncut);
            if (frame.equals("compNormalModes")) {
                w.uncutCalls = new String[]{"org.ojalgo"};
                w.handleType = "Modes";
            } else if (frame.equals("compCorrs")) {
                w.uncutCalls = new String[]{"_expected_inner_product"};
                w.handleType = "Correlations";
            } else if (frame.equals("readMMTKModes")) {
                w.handleType = "ModeLoad";
            } else if (frame.equals("computeFluctuationsSequentially")) {
                w.handleType = "Fluctuations";
            }
            return w;
        }

        /**
         * The JVM's pause totals in ms: garbage collection (the GarbageCollectorMXBeans), time at safepoints and time
         * reaching them (HotSpot's runtime bean, where the JDK exposes it; -1 where not).
         */
        static long[] pauses() {
            long gc = 0;
            for (java.lang.management.GarbageCollectorMXBean b : java.lang.management.ManagementFactory.getGarbageCollectorMXBeans()) {
                gc += Math.max(0, b.getCollectionTime());
            }
            long at = -1, reaching = -1;
            try {
                Object runtime = Class.forName("sun.management.ManagementFactoryHelper").getMethod("getHotspotRuntimeMBean").invoke(null);
                // through the public interface: the implementing class is not public
                Class<?> bean = Class.forName("sun.management.HotspotRuntimeMBean");
                at = (Long) bean.getMethod("getTotalSafepointTime").invoke(runtime);
                reaching = (Long) bean.getMethod("getSafepointSyncTime").invoke(runtime);
            } catch (Exception notThere) {
                // a JDK without HotSpot's runtime bean: garbage collection only
            }
            return new long[]{gc, at, reaching};
        }

        /** The JVM's pause time inside the bound's window: the safepoints (which hold the collections) where known, else the collections. */
        long pauseInBound() {
            if (pauseAtBound == null || pauseAtEnd == null) {
                return 0;
            }
            if (pauseAtEnd[1] >= 0 && pauseAtBound[1] >= 0) {
                return (pauseAtEnd[1] - pauseAtBound[1]) + (pauseAtEnd[2] - pauseAtBound[2]);
            }
            return pauseAtEnd[0] - pauseAtBound[0];
        }

        String pauseText() {
            if (pauseAtBound == null || pauseAtEnd == null) {
                return "-";
            }
            return "gc " + (pauseAtEnd[0] - pauseAtBound[0]) + ", at safepoints " + (pauseAtEnd[1] - pauseAtBound[1])
                    + ", reaching them " + (pauseAtEnd[2] - pauseAtBound[2]);
        }

        static String top(StackTraceElement[] stack, int n) {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < Math.min(n, stack.length); i++) {
                b.append(i == 0 ? "" : " < ").append(stack[i].getClassName().replaceAll("^.*\\.", "")).append('.')
                        .append(stack[i].getMethodName()).append(':').append(stack[i].getLineNumber());
            }
            return b.toString();
        }

        /** Waits the time inside the uncut call, failing if the worker leaves it first. */
        Worker after(long ms) throws Exception {
            long until = System.currentTimeMillis() + ms;
            while (System.currentTimeMillis() < until) {
                if (!has(thread.getStackTrace(), uncut)) {
                    fail("the worker left " + uncut + " within " + ms + " ms");
                }
                Thread.sleep(2);
            }
            return this;
        }

        /**
         * After the trigger: until the worker leaves the computation (two minutes at most). Its end is read from the
         * registry every 2 ms (no stack dump, which would itself pause the JVM); its stack is dumped every 50 ms.
         */
        void watch(Runnable whileRunning) throws Exception {
            long end = System.currentTimeMillis() + 120_000;
            boolean checked = false;
            boolean inUncutAfterStop = false;
            long lastInside = triggerAt;
            long lastDump = -1;
            String lastTop = "";
            StackTraceElement[] stack = thread.getStackTrace();
            while (System.currentTimeMillis() < end) {
                long now = System.currentTimeMillis();
                boolean dump = lastDump < 0 || now - lastDump >= 50;
                if (dump) {
                    stack = thread.getStackTrace();
                    lastDump = now;
                }
                boolean inside = ended != null ? !ended.getAsBoolean()
                        : handleType != null && structure != null ? handles(structure, handleType) > 0
                        : thread.isAlive() && has(stack, frame);
                if (signalAt < 0 && structure != null && signalled(structure)) {
                    signalAt = now;
                    pauseAtBound = pauses();
                }
                if (signalAt >= 0 && inside && dump) {
                    boolean inUncut = false;
                    for (String call : uncutCalls) {
                        inUncut |= has(stack, call);
                    }
                    if (inUncut) {
                        inUncutAfterStop = true;
                    } else if (inUncutAfterStop && boundFrom < 0) {
                        boundFrom = now;
                        pauseAtBound = pauses();
                    }
                    String tp = top(stack, 3);
                    if (!tp.equals(lastTop)) {
                        samples.add((now - signalAt) + " ms: " + tp);
                        lastTop = tp;
                    }
                }
                if (!inside) {
                    endAt = now;
                    pauseAtEnd = pauses();
                    if (signalAt < 0) {
                        // the stop reached the computation between two samples
                        signalAt = lastInside;
                    }
                    if (boundFrom < 0) {
                        boundFrom = inUncutAfterStop ? now : signalAt;
                        if (inUncutAfterStop) {
                            // the bound starts at the end: no pause inside it
                            pauseAtBound = pauseAtEnd;
                        }
                    }
                    if (pauseAtBound == null) {
                        pauseAtBound = pauseAtEnd;
                    }
                    return;
                }
                lastInside = now;
                if (!checked && whileRunning != null && now - triggerAt >= 200) {
                    whileRunning.run();
                    checked = true;
                }
                Thread.sleep(2);
            }
        }

        /** The bound's time: from its start to the worker's end, the JVM's pauses inside it taken off. */
        long afterUncut() {
            return endAt < 0 || boundFrom < 0 ? Long.MAX_VALUE : endAt - boundFrom - pauseInBound();
        }

        long grossAfterUncut() {
            return endAt < 0 || boundFrom < 0 ? Long.MAX_VALUE : endAt - boundFrom;
        }

        Worker of(Structure s) {
            structure = s;
            return this;
        }
    }

    /** True when a computation of the structure has its token cancelled (the registry's handles, ended ones gone). */
    static boolean signalled(Structure s) {
        try {
            Object registry = field(NetworkFixture.nma, cz.caver.nma.NMAController.class, "computationRegistry");
            for (cz.caver.nma.computation.ComputationHandle h
                    : ((cz.caver.nma.computation.ComputationRegistry) registry).getComputationsForStructure(s)) {
                if (h.getToken().isCancelled()) {
                    return true;
                }
            }
        } catch (Exception notThere) {
            // today's code has no registry handle for these computations
        }
        return false;
    }

    /** The registry's handles of a type for the structure: a computation's handle goes when its worker ends. */
    static int handles(Structure s, String type) {
        try {
            Object registry = field(NetworkFixture.nma, cz.caver.nma.NMAController.class, "computationRegistry");
            int n = 0;
            for (cz.caver.nma.computation.ComputationHandle h
                    : ((cz.caver.nma.computation.ComputationRegistry) registry).getComputationsForStructure(s)) {
                n += h.getType().equals(type) ? 1 : 0;
            }
            return n;
        } catch (Exception notThere) {
            return 0;
        }
    }

    /** The stop's own lines for the structure: "Stopped <computation> of <structure>: <reason>", at INFO. */
    static int stopLines(String name, String computation) {
        int n = 0;
        for (String line : RoundTrip.linesWith(name).split("\n")) {
            n += line.startsWith("INFO|Stopped " + computation + " of " + name + ":") ? 1 : 0;
        }
        return n;
    }

    // ---------------------------------------------------------------- helpers

    private Structure open(File pdb, String name, String... chains) throws Exception {
        Structure s = NetworkFixture.open(pdb, name, chains);
        opened.add(s);
        return s;
    }

    private void check(String what, boolean held) {
        checks.add((held ? "ok " : "NO ") + what);
        if (!held) {
            failed.add(what);
        }
    }

    /**
     * One row per test: name, verdict, ms from the trigger to the stop reaching the token, ms from there to the
     * worker's end, the bound's ms (from the end of the first uncut call that ends after the stop, else from the stop,
     * to the worker's end, the JVM's pauses inside it taken off), those pauses, checks; for a failed test, the worker's
     * frames after the stop.
     */
    private void finish(String test, Worker w) {
        String signalMs = w == null || w.signalAt < 0 ? "-" : String.valueOf(w.signalAt - w.triggerAt);
        String toEndMs = w == null || w.endAt < 0 || w.signalAt < 0 ? "-" : String.valueOf(w.endAt - w.signalAt);
        String boundMs = w == null ? "-" : (w.endAt < 0 ? "not ended" : String.valueOf(w.afterUncut()));
        String pauseMs = w == null ? "-" : w.pauseInBound() + " (" + w.pauseText() + "; bound gross " + w.grossAfterUncut() + ")";
        String samples = w == null || failed.isEmpty() ? "" : "\tsamples after the stop: " + String.join(" | ", w.samples.subList(0, Math.min(40, w.samples.size())));
        out.println(test + "\t" + (failed.isEmpty() ? "GREEN" : "RED") + "\t" + signalMs + "\t" + toEndMs + "\t" + boundMs + "\t" + pauseMs + "\t" + String.join("; ", checks) + samples);
        if (!failed.isEmpty()) {
            fail(test + ": " + failed + " (the stop reached the token " + signalMs + " ms after the trigger, the worker ended " + toEndMs
                    + " ms later; bound time " + boundMs + " ms)" + samples);
        }
    }

    /** The stop's own line, once (an end without a stop, as an exception on cleared state, has none). */
    private void stopLine(String name, String computation, int before) {
        int n = stopLines(name, computation) - before;
        check("one line \"Stopped " + computation + " of " + name + "\" (" + n + ")", n == 1);
    }

    private void noStopLine(String name) {
        check("no stop line for " + name, !RoundTrip.linesWith(name).contains("INFO|Stopped "));
    }

    private void stopped(Worker w) {
        check("the worker ended within " + BOUND_MS + " ms of the stop, or of the end of the uncut call it then finished, the JVM's pauses taken off (took "
                + (w.endAt < 0 ? "more than two minutes" : w.afterUncut() + " ms, pauses " + w.pauseInBound() + " ms") + ")", w.afterUncut() <= BOUND_MS);
    }

    private void quiet() throws Exception {
        waitForWorkers();
        check("nothing logged at SEVERE or uncaught " + FAILURES, FAILURES.isEmpty());
    }

    private static Set<Thread> none() {
        return Collections.<Thread>emptySet();
    }

    private static Promise<LinkedHashSet<NMAResult>> modes(Structure s) {
        return NetworkFixture.nma.computeNormalModesAsync(s, r -> {
        });
    }

    private static Promise<List<Pair<Structure, CorrelationDataset>>> correlations(Structure s) {
        Map<Structure, List<String>> chains = new HashMap<>();
        chains.put(s, NetworkFixture.chosenChains(s));
        return NetworkFixture.nma.computeCorrelationsForChains(chains, () -> {
        });
    }

    private static void waitForTheEventThread() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
        });
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    private static <T> T end(Promise<T> p) throws Exception {
        try {
            return p.get(300, TimeUnit.SECONDS);
        } finally {
            waitForTheEventThread();
        }
    }

    /** The promise's end: true when it ended cancelled (or failed with a cancellation inside), false when it gave a result. */
    private static boolean endedCancelled(Promise<?> p) throws Exception {
        try {
            p.get(300, TimeUnit.SECONDS);
            return false;
        } catch (CancellationException ex) {
            return true;
        } catch (ExecutionException ex) {
            return true;
        } finally {
            waitForTheEventThread();
        }
    }

    private static Set<?> tasks(AbstractController controller) throws Exception {
        Field f = AbstractController.class.getDeclaredField("tasks");
        f.setAccessible(true);
        return (Set<?>) f.get(controller);
    }

    private static Object field(Object target, Class<?> type, String name) throws Exception {
        Field f = type.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
    }

    /** Until no thread is inside one of the computations these tests start (two minutes at most), and the controller's tasks end. */
    private static void waitForWorkers() throws Exception {
        long end = System.currentTimeMillis() + 120_000;
        while (System.currentTimeMillis() < end) {
            boolean running = false;
            for (StackTraceElement[] stack : Thread.getAllStackTraces().values()) {
                running |= Worker.has(stack, "compNormalModes") || Worker.has(stack, "compCorrs")
                        || Worker.has(stack, "computeFluctuationsSequentially");
            }
            for (Object task : tasks(NetworkFixture.nma)) {
                running |= !((java.util.concurrent.Future<?>) task).isDone();
            }
            if (!running) {
                break;
            }
            Thread.sleep(50);
        }
        waitForTheEventThread();
    }

    private boolean modesStoredFor(Structure s) throws Exception {
        return NetworkFixture.latest().containsKey(s);
    }

    private boolean runningEntryFor(Structure s) throws Exception {
        return ((Map<?, ?>) field(NetworkFixture.nma, cz.caver.nma.NMAController.class, "activeNMAResultStructPromiseSetMap")).containsKey(s);
    }

    private static int permits() throws Exception {
        return ((Semaphore) field(NetworkFixture.nma, cz.caver.nma.NMAController.class, "largeStructureComputationLimiter")).availablePermits();
    }

    /** The normal modes: as many as the undisturbed run gave, with its eigenvalues (relative 1e-9). */
    private static boolean normal(NMAResult r) {
        List<Double> e = r.getNMAs().getEigenvalues();
        if (r.getNMAs().getNMAList().size() != referenceModes || e.size() != referenceEigen.size()) {
            return false;
        }
        for (int i = 0; i < e.size(); i++) {
            if (Math.abs(e.get(i) - referenceEigen.get(i)) > 1e-9 * Math.max(1e-12, Math.abs(referenceEigen.get(i)))) {
                return false;
            }
        }
        return true;
    }

    /** The next modes computation on the structure (or on a fresh outp when it is gone) runs and gives the normal modes. */
    private void nextModesNormal(Structure s) throws Exception {
        Structure on = s != null && inSessionOnScreen(s) ? s : open(NetworkFixture.outp(), "stop_next_" + opened.size());
        LinkedHashSet<NMAResult> set = end(modes(on));
        NMAResult r = set.iterator().next();
        check("the next modes computation ran and gave the normal modes", normal(r)
                && NetworkFixture.latest().get(on) == r);
    }

    private boolean correlationsStoredFor(Structure s) {
        for (NMAsCorrelationChartResult key : NetworkFixture.nma.precomputedCorrelationDatasetByStruct.keySet()) {
            if (key.getStructure() == s) {
                return true;
            }
        }
        return false;
    }

    private boolean correlationTaskHeldFor(Structure s) throws Exception {
        Object manager = field(NetworkFixture.nma, cz.caver.nma.NMAController.class, "correlationManager");
        Map<?, ?> active = (Map<?, ?>) field(manager, manager.getClass(), "activeTasks");
        Map<?, ?> locks = (Map<?, ?>) field(manager, manager.getClass(), "structureLocks");
        java.util.concurrent.locks.ReentrantLock lock = (java.util.concurrent.locks.ReentrantLock) locks.get(s);
        return active.containsKey(s) || (lock != null && lock.isLocked());
    }

    /** The next correlation computation on outp (the structure itself when it is still open) runs and gives the normal matrix. */
    private void nextCorrelationsNormal(Structure s) throws Exception {
        Structure on = s;
        // a request within 300 ms of the last start is turned away (CorrelationComputationManager.DEBOUNCE_DELAY_MS)
        Thread.sleep(400);
        if (on == null || !inSessionOnScreen(on)) {
            on = open(NetworkFixture.outp(), "stop_next_c" + opened.size());
            NetworkFixture.modes(on);
        }
        List<Pair<Structure, CorrelationDataset>> done = end(correlations(on));
        check("the next correlation computation ran and gave the normal matrix", done.size() == 1 && done.get(0).getLeft() == on
                && done.get(0).getRight() != null && done.get(0).getRight().getDataItems().size() == referenceCorrelationItems);
    }

    private void nextFluctuationsNormal(Structure s, NMAResult r) throws Exception {
        end(NetworkFixture.nma.computeFluctuations(r));
        Map<?, Double> f = NetworkFixture.nma.getFluctuationsByStruct(s);
        check("the next fluctuation computation ran and gave the normal profile", f != null && f.size() == referenceFluctuations);
    }

    // ---------------------------------------------------------------- triggers raised from outside, as the application raises them

    /** Remove All: StructureController.clearStructures on the event thread, with the controller listening as in the application. */
    private static void removeAll() throws Exception {
        for (Structure s : sessionOnScreen()) {
            NetworkFixture.latest().remove(s);
        }
        RoundTrip.isolate();
        RoundTrip.structures.addStructureListener(NetworkFixture.nma);
        try {
            SwingUtilities.invokeAndWait(() -> RoundTrip.structures.clearStructures());
        } finally {
            RoundTrip.structures.removeStructureListener(NetworkFixture.nma);
        }
    }

    /** The application quitting: the NMA module's installer asked to close, as the platform asks each module at exit. */
    private static void quit() {
        cz.caver.nma.Installer installer = new cz.caver.nma.Installer();
        if (installer.closing()) {
            installer.close();
        }
    }

    /** A workspace load on its own thread, the controller listening as in the application; returns whether it loaded. */
    private static boolean load() throws Exception {
        RoundTrip.isolate();
        RoundTrip.structures.addStructureListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceDataListener(NetworkFixture.nma);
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
        }
    }

    // ---------------------------------------------------------------- modes (compNormalModes), outp: the trigger inside buildH

    /** Modes, structure removed. */
    @Test
    public void m1ModesStructureRemoved() throws Exception {
        Structure s = open(NetworkFixture.outp(), "stop_m1");
        Promise<LinkedHashSet<NMAResult>> p = modes(s);
        Worker w = Worker.inside("compNormalModes", "buildH", none());
        int lines = stopLines("stop_m1", "normal modes computation");
        w.of(s);
        w.triggerAt = System.currentTimeMillis();
        NetworkFixture.close(s);
        w.watch(null);
        stopped(w);
        check("the promise ended cancelled", endedCancelled(p));
        quiet();
        stopLine("stop_m1", "normal modes computation", lines);
        check("nothing stored for the removed structure", !modesStoredFor(s));
        check("the running-computation entry released", !runningEntryFor(s));
        check("the controller's task list released", tasks(NetworkFixture.nma).isEmpty());
        nextModesNormal(null);
        finish("m1 modes, structure removed", w);
    }

    /** Modes, Remove All. */
    @Test
    public void m2ModesRemoveAll() throws Exception {
        Structure s = open(NetworkFixture.outp(), "stop_m2");
        Promise<LinkedHashSet<NMAResult>> p = modes(s);
        Worker w = Worker.inside("compNormalModes", "buildH", none());
        int lines = stopLines("stop_m2", "normal modes computation");
        w.of(s);
        w.triggerAt = System.currentTimeMillis();
        removeAll();
        w.watch(null);
        stopped(w);
        check("the promise ended cancelled", endedCancelled(p));
        quiet();
        stopLine("stop_m2", "normal modes computation", lines);
        check("nothing stored for the removed structure", !modesStoredFor(s));
        check("the running-computation entry released", !runningEntryFor(s));
        check("the controller's task list released", tasks(NetworkFixture.nma).isEmpty());
        nextModesNormal(null);
        finish("m2 modes, Remove All", w);
    }

    /**
     * Modes, workspace load; and the must-not-stop half: the loaded workspace's structure gets its saved modes (the
     * load's own computations run on).
     */
    @Test
    public void m3ModesWorkspaceLoad() throws Exception {
        Structure s = open(NetworkFixture.outp(), "stop_m3");
        Promise<LinkedHashSet<NMAResult>> p = modes(s);
        Worker w = Worker.inside("compNormalModes", "buildH", none());
        int lines = stopLines("stop_m3", "normal modes computation");
        w.of(s);
        w.triggerAt = System.currentTimeMillis();
        // the load runs while the worker is watched (load() would return only at the load's end)
        java.util.concurrent.Future<Boolean> loading = loadAsync(savedWorkspace);
        w.watch(null);
        boolean loaded = loading.get(300, TimeUnit.SECONDS);
        check("the workspace loaded", loaded);
        stopped(w);
        check("the old computation's promise ended", endedCancelled(p) || p.isDone());
        quiet();
        stopLine("stop_m3", "normal modes computation", lines);
        check("nothing stored for the replaced structure", !modesStoredFor(s));
        check("the running-computation entry released", !runningEntryFor(s));
        Structure back = structureOnScreen("stop_saved");
        if (back != null) {
            opened.add(back);
        }
        check("the loaded structure is back", back != null);
        long until = System.currentTimeMillis() + 30_000;
        while (back != null && !modesStoredFor(back) && System.currentTimeMillis() < until) {
            Thread.sleep(50);
        }
        check("must not stop: the loaded structure's own modes arrived", back != null && modesStoredFor(back));
        nextModesNormal(null);
        finish("m3 modes, workspace load", w);
    }

    /** Modes, the progress bar's Cancel. */
    @Test
    public void m4ModesCancel() throws Exception {
        Structure s = open(NetworkFixture.outp(), "stop_m4");
        Promise<LinkedHashSet<NMAResult>> p = modes(s);
        Worker w = Worker.inside("compNormalModes", "buildH", none());
        int lines = stopLines("stop_m4", "normal modes computation");
        w.of(s);
        w.triggerAt = System.currentTimeMillis();
        NetworkFixture.nma.cancelAsyncTask();
        w.watch(null);
        stopped(w);
        check("the promise ended cancelled", endedCancelled(p));
        quiet();
        stopLine("stop_m4", "normal modes computation", lines);
        check("nothing stored after Cancel", !modesStoredFor(s));
        check("the running-computation entry released", !runningEntryFor(s));
        check("the controller's task list released", tasks(NetworkFixture.nma).isEmpty());
        nextModesNormal(s);
        finish("m4 modes, progress Cancel", w);
    }

    /** Modes, a second Compute on the same structure: the first stops, the second gives the normal modes. */
    @Test
    public void m5ModesSuperseded() throws Exception {
        Structure s = open(NetworkFixture.outp(), "stop_m5");
        Promise<LinkedHashSet<NMAResult>> first = modes(s);
        Worker w = Worker.inside("compNormalModes", "buildH", none());
        int lines = stopLines("stop_m5", "normal modes computation");
        w.of(s);
        w.triggerAt = System.currentTimeMillis();
        Promise<LinkedHashSet<NMAResult>> second = modes(s);
        // the first computation's end: its handle goes (a second one may run on its thread next)
        w.ended = () -> handles(s, "Modes") <= 1;
        w.watch(null);
        stopped(w);
        check("the first promise ended cancelled", endedCancelled(first));
        LinkedHashSet<NMAResult> set = end(second);
        NMAResult r = set.iterator().next();
        quiet();
        stopLine("stop_m5", "normal modes computation", lines);
        check("the second computation gave the normal modes and is the one stored", normal(r)
                && NetworkFixture.latest().get(s) == r);
        check("the running-computation entry released", !runningEntryFor(s));
        finish("m5 modes, superseded by a second Compute", w);
    }

    /** Modes, the application quitting. */
    @Test
    public void m6ModesQuit() throws Exception {
        Structure s = open(NetworkFixture.outp(), "stop_m6");
        Promise<LinkedHashSet<NMAResult>> p = modes(s);
        Worker w = Worker.inside("compNormalModes", "buildH", none());
        int lines = stopLines("stop_m6", "normal modes computation");
        w.of(s);
        w.triggerAt = System.currentTimeMillis();
        quit();
        w.watch(null);
        stopped(w);
        check("the promise ended cancelled", endedCancelled(p));
        quiet();
        stopLine("stop_m6", "normal modes computation", lines);
        check("nothing stored after quitting", !modesStoredFor(s));
        finish("m6 modes, the application quitting", w);
    }

    /** Must not stop: one structure removed while another structure's modes run; those give the normal modes. */
    @Test
    public void m7ModesOfAnotherStructureRunOn() throws Exception {
        Structure other = open(NetworkFixture.outp(), "stop_m7_kept");
        Structure gone = open(NetworkFixture.t3r(), "stop_m7_gone", "A");
        Promise<LinkedHashSet<NMAResult>> kept = modes(other);
        Worker w = Worker.inside("compNormalModes", "buildH", none());
        w.triggerAt = System.currentTimeMillis();
        NetworkFixture.close(gone);
        boolean cancelled = endedCancelled(kept);
        check("the other structure's computation was not cancelled", !cancelled);
        quiet();
        noStopLine("stop_m7_kept");
        NMAResult r = cancelled ? null : kept.get().iterator().next();
        check("the other structure's computation gave the normal modes", r != null && normal(r)
                && NetworkFixture.latest().get(other) == r);
        finish("m7 must not stop: another structure's modes", null);
    }

    /**
     * Modes on 1CQZ (1,028 nodes, a large structure), structure removed inside buildH: today the worker runs on through
     * the 22 s decomposition; the large-structure permit must stay held while the worker runs and come back at its end.
     */
    @Test
    public void m8ModesLargeStructureRemoved() throws Exception {
        int before = permits();
        Structure s = open(NetworkFixture.cqz(), "stop_m8");
        Promise<LinkedHashSet<NMAResult>> p = modes(s);
        // 300 ms into buildH (1.4 s on 1CQZ): past its mass lookup, which a removal empties
        Worker w = Worker.inside("compNormalModes", "buildH", none()).after(300);
        int lines = stopLines("stop_m8", "normal modes computation");
        w.of(s);
        w.triggerAt = System.currentTimeMillis();
        NetworkFixture.close(s);
        final boolean[] heldWhileRunning = {true};
        w.watch(() -> {
            try {
                heldWhileRunning[0] = permits() < before;
            } catch (Exception ex) {
                heldWhileRunning[0] = false;
            }
        });
        stopped(w);
        check("the large-structure permit stayed held while the worker ran", heldWhileRunning[0]);
        check("the promise ended cancelled", endedCancelled(p));
        quiet();
        stopLine("stop_m8", "normal modes computation", lines);
        check("the large-structure permit came back", permits() == before);
        check("nothing stored for the removed structure", !modesStoredFor(s));
        nextModesNormal(null);
        finish("m8 modes on 1CQZ, structure removed", w);
    }

    // ---------------------------------------------------------------- correlations (compCorrs), outp: the trigger inside the covariance matrix (its two products)

    private Structure withModes(String name) throws Exception {
        Structure s = open(NetworkFixture.outp(), name);
        NetworkFixture.modes(s);
        return s;
    }

    /** Correlations, structure removed. */
    @Test
    public void c1CorrelationsStructureRemoved() throws Exception {
        Structure s = withModes("stop_c1");
        Promise<List<Pair<Structure, CorrelationDataset>>> p = correlations(s);
        Worker w = Worker.inside("compCorrs", "_calculate_covariance_matrix", none());
        int lines = stopLines("stop_c1", "correlations");
        w.of(s);
        w.triggerAt = System.currentTimeMillis();
        NetworkFixture.close(s);
        w.watch(null);
        stopped(w);
        boolean cancelled = endedCancelled(p);
        quiet();
        stopLine("stop_c1", "correlations", lines);
        check("the promise ended cancelled or with nothing for the removed structure", cancelled || p.get().isEmpty());
        check("nothing stored for the removed structure", !correlationsStoredFor(s));
        check("the correlation task and its structure lock released", !correlationTaskHeldFor(s));
        nextCorrelationsNormal(null);
        finish("c1 correlations, structure removed", w);
    }

    /** Correlations, workspace load. */
    @Test
    public void c2CorrelationsWorkspaceLoad() throws Exception {
        Structure s = withModes("stop_c2");
        Promise<List<Pair<Structure, CorrelationDataset>>> p = correlations(s);
        Worker w = Worker.inside("compCorrs", "_calculate_covariance_matrix", none());
        int lines = stopLines("stop_c2", "correlations");
        w.of(s);
        w.triggerAt = System.currentTimeMillis();
        // the load runs while the worker is watched (load() would return only at the load's end)
        java.util.concurrent.Future<Boolean> loading = loadAsync(savedWorkspace);
        w.watch(null);
        boolean loaded = loading.get(300, TimeUnit.SECONDS);
        check("the workspace loaded", loaded);
        stopped(w);
        boolean cancelled = endedCancelled(p);
        quiet();
        stopLine("stop_c2", "correlations", lines);
        check("the promise ended cancelled or with nothing for the replaced structure", cancelled || p.get().isEmpty());
        check("nothing stored for the replaced structure", !correlationsStoredFor(s));
        check("the correlation task and its structure lock released", !correlationTaskHeldFor(s));
        Structure back = structureOnScreen("stop_saved");
        if (back != null) {
            opened.add(back);
        }
        nextCorrelationsNormal(null);
        finish("c2 correlations, workspace load", w);
    }

    /** Correlations, the batch progress bar's Cancel (cancelCorrelationComputation). */
    @Test
    public void c3CorrelationsCancel() throws Exception {
        Structure s = withModes("stop_c3");
        Promise<List<Pair<Structure, CorrelationDataset>>> p = correlations(s);
        Worker w = Worker.inside("compCorrs", "_calculate_covariance_matrix", none());
        int lines = stopLines("stop_c3", "correlations");
        w.of(s);
        w.triggerAt = System.currentTimeMillis();
        NetworkFixture.nma.cancelCorrelationComputation();
        w.watch(null);
        stopped(w);
        boolean cancelled = endedCancelled(p);
        quiet();
        stopLine("stop_c3", "correlations", lines);
        check("the promise ended cancelled or with nothing", cancelled || p.get().isEmpty());
        check("nothing stored after Cancel", !correlationsStoredFor(s));
        check("the correlation task and its structure lock released", !correlationTaskHeldFor(s));
        nextCorrelationsNormal(s);
        finish("c3 correlations, progress Cancel", w);
    }

    /**
     * Must not stop: the same request again while the correlations run. The second is turned away as a duplicate
     * (computeCorrelationsForChains skips a structure whose computation is active, so no correlation request supersedes
     * a running one); the first runs on and gives the normal matrix.
     */
    @Test
    public void c4CorrelationsDuplicateRequestRunsOn() throws Exception {
        Structure s = withModes("stop_c4");
        Promise<List<Pair<Structure, CorrelationDataset>>> first = correlations(s);
        Worker.inside("compCorrs", "_calculate_covariance_matrix", none());
        List<Pair<Structure, CorrelationDataset>> again = end(correlations(s));
        List<Pair<Structure, CorrelationDataset>> done = end(first);
        quiet();
        noStopLine("stop_c4");
        check("the second request was turned away", again.isEmpty());
        check("the first request ran on and gave the normal matrix", done.size() == 1 && done.get(0).getRight() != null
                && done.get(0).getRight().getDataItems().size() == referenceCorrelationItems);
        check("the correlation task and its structure lock released", !correlationTaskHeldFor(s));
        finish("c4 must not stop: the same correlation request again", null);
    }

    /** Correlations, the application quitting. */
    @Test
    public void c5CorrelationsQuit() throws Exception {
        Structure s = withModes("stop_c5");
        Promise<List<Pair<Structure, CorrelationDataset>>> p = correlations(s);
        Worker w = Worker.inside("compCorrs", "_calculate_covariance_matrix", none());
        int lines = stopLines("stop_c5", "correlations");
        w.of(s);
        w.triggerAt = System.currentTimeMillis();
        quit();
        w.watch(null);
        stopped(w);
        endedCancelled(p);
        quiet();
        stopLine("stop_c5", "correlations", lines);
        check("the correlation task and its structure lock released", !correlationTaskHeldFor(s));
        finish("c5 correlations, the application quitting", w);
    }

    /** Must not stop: another structure removed while outp's correlations run; they give the normal matrix. */
    @Test
    public void c6CorrelationsOfAnotherStructureRunOn() throws Exception {
        // the structure computed is opened last, so that it is the active one: compCorrs abandons a structure that is
        // no longer in the active structure list (NMAController.java:16826)
        Structure gone = open(NetworkFixture.t3r(), "stop_c6_gone", "A");
        Structure s = withModes("stop_c6_kept");
        Promise<List<Pair<Structure, CorrelationDataset>>> p = correlations(s);
        Worker.inside("compCorrs", "_calculate_covariance_matrix", none());
        NetworkFixture.close(gone);
        List<Pair<Structure, CorrelationDataset>> done = end(p);
        quiet();
        noStopLine("stop_c6_kept");
        check("the other structure's correlations gave the normal matrix", done.size() == 1 && done.get(0).getLeft() == s
                && done.get(0).getRight() != null && done.get(0).getRight().getDataItems().size() == referenceCorrelationItems);
        finish("c6 must not stop: another structure's correlations", null);
    }

    // ---------------------------------------------------------------- fluctuations (computeFluctuations), outp: the trigger in the mode loop

    /** Fluctuations, the progress bar's Cancel: no flag says complete, the next run gives the normal profile. */
    @Test
    public void f1FluctuationsCancel() throws Exception {
        Structure s = withModes("stop_f1");
        NMAResult r = NetworkFixture.latest().get(s);
        Promise<Void> p = NetworkFixture.nma.computeFluctuations(r);
        Worker w = Worker.inside("computeFluctuationsSequentially", null, none());
        int lines = stopLines("stop_f1", "fluctuations");
        w.of(s);
        w.triggerAt = System.currentTimeMillis();
        NetworkFixture.nma.cancelAsyncTask();
        w.watch(null);
        stopped(w);
        endedCancelled(p);
        quiet();
        stopLine("stop_f1", "fluctuations", lines);
        check("the structure is not marked as having complete fluctuations",
                !Boolean.TRUE.equals(NetworkFixture.nma.getFluctuationsComputationCompleteByStruct(s)));
        nextFluctuationsNormal(s, r);
        finish("f1 fluctuations, progress Cancel", w);
    }

    /** Fluctuations, structure removed. */
    @Test
    public void f2FluctuationsStructureRemoved() throws Exception {
        Structure s = withModes("stop_f2");
        NMAResult r = NetworkFixture.latest().get(s);
        Promise<Void> p = NetworkFixture.nma.computeFluctuations(r);
        Worker w = Worker.inside("computeFluctuationsSequentially", null, none());
        int lines = stopLines("stop_f2", "fluctuations");
        w.of(s);
        w.triggerAt = System.currentTimeMillis();
        NetworkFixture.close(s);
        w.watch(null);
        stopped(w);
        endedCancelled(p);
        quiet();
        stopLine("stop_f2", "fluctuations", lines);
        check("nothing stored for the removed structure", NetworkFixture.nma.getFluctuationsComputationCompleteByStruct(s) == null
                && !NetworkFixture.nma.getFluctuationBooleanStructMap().containsKey(s));
        finish("f2 fluctuations, structure removed", w);
    }

    // ---------------------------------------------------------------- mode load (loadNormalModesAsync, Loading.readMMTKModes) at a workspace load

    /** A workspace of 1CQZ with its modes, saved once (its modes are computed here, about 25 s). */
    private static File largeWorkspace;
    private static int largeModes;
    private static List<Double> largeEigen;

    private static File largeWorkspace() throws Exception {
        if (largeWorkspace == null) {
            Structure s = NetworkFixture.open(NetworkFixture.cqz(), "stop_l_saved");
            NMAResult large = NetworkFixture.modes(s);
            largeModes = large.getNMAs().getNMAList().size();
            largeEigen = new ArrayList<>(large.getNMAs().getEigenvalues());
            File cws = new File(RoundTrip.folder("stop_large"), "large.cws");
            RoundTrip.isolate();
            RoundTrip.workspace.addWorkspaceListener(NetworkFixture.nma);
            RoundTrip.workspace.addWorkspaceDataListener(NetworkFixture.nma);
            try {
                assertTrue("the large workspace was saved", RoundTrip.workspace.save(cws, true, true));
            } finally {
                RoundTrip.workspace.removeWorkspaceListener(NetworkFixture.nma);
                RoundTrip.workspace.removeWorkspaceDataListener(NetworkFixture.nma);
            }
            NetworkFixture.close(s);
            largeWorkspace = cws;
        }
        return largeWorkspace;
    }

    /** A workspace load started on its own thread, the controller listening as in the application, until it ends. */
    private static java.util.concurrent.Future<Boolean> loadAsync(File cws) throws Exception {
        RoundTrip.isolate();
        RoundTrip.structures.addStructureListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceDataListener(NetworkFixture.nma);
        java.util.concurrent.ExecutorService loader = java.util.concurrent.Executors.newSingleThreadExecutor();
        java.util.concurrent.Future<Boolean> f = loader.submit(() -> {
            try {
                return RoundTrip.workspace.load(cws);
            } finally {
                RoundTrip.structures.removeStructureListener(NetworkFixture.nma);
                RoundTrip.workspace.removeWorkspaceListener(NetworkFixture.nma);
                RoundTrip.workspace.removeWorkspaceDataListener(NetworkFixture.nma);
            }
        });
        loader.shutdown();
        return f;
    }

    /** The structure of the session by name, read on the screen's thread, the only thread that changes the session's list. */
    private static Structure structureOnScreen(String name) {
        Structure[] found = new Structure[1];
        cz.caver.nma.OnScreen.run(() -> found[0] = RoundTrip.structure(name));
        return found[0];
    }

    /** Whether the structure is in the session, read on the screen's thread as structureOnScreen reads. */
    private static boolean inSessionOnScreen(Structure s) {
        boolean[] in = new boolean[1];
        cz.caver.nma.OnScreen.run(() -> in[0] = RoundTrip.structures.getStructures().contains(s));
        return in[0];
    }

    /** The session's structures, copied on the screen's thread as structureOnScreen reads. */
    private static List<Structure> sessionOnScreen() {
        List<Structure> copy = new ArrayList<>();
        cz.caver.nma.OnScreen.run(() -> copy.addAll(RoundTrip.structures.getStructures()));
        return copy;
    }

    private Structure loaded(String name) {
        Structure back = structureOnScreen(name);
        if (back != null) {
            opened.add(back);
        }
        return back;
    }

    /** No thread inside readMMTKModes, the loads' parse pools included, within two minutes. */
    private static void waitForModeLoads() throws Exception {
        long end = System.currentTimeMillis() + 120_000;
        while (System.currentTimeMillis() < end) {
            boolean running = false;
            for (StackTraceElement[] stack : Thread.getAllStackTraces().values()) {
                running |= Worker.has(stack, "readMMTKModes") || Worker.has(stack, "processModeValues");
            }
            if (!running) {
                return;
            }
            Thread.sleep(50);
        }
    }

    /** The next load of the large workspace runs and gives its structure the saved modes. */
    private void nextLoadNormal() throws Exception {
        java.util.concurrent.Future<Boolean> again = loadAsync(largeWorkspace());
        boolean ok = again.get(300, TimeUnit.SECONDS);
        Structure back = loaded("stop_l_saved");
        long until = System.currentTimeMillis() + 120_000;
        while (back != null && !modesStoredFor(back) && System.currentTimeMillis() < until) {
            Thread.sleep(50);
        }
        check("the next load ran and gave the structure its saved modes", ok && back != null && modesStoredFor(back)
                && NetworkFixture.latest().get(back).getNMAs().getNMAList().size() == largeModes);
    }

    /** Mode load, the loaded structure removed while its modes are read. */
    @Test
    public void l1ModeLoadStructureRemoved() throws Exception {
        java.util.concurrent.Future<Boolean> loading = loadAsync(largeWorkspace());
        Worker w = Worker.inside("readMMTKModes", null, none());
        Structure back = structureOnScreen("stop_l_saved");
        int lines = stopLines("stop_l_saved", "mode load");
        w.of(back);
        w.triggerAt = System.currentTimeMillis();
        NetworkFixture.close(back);
        w.watch(null);
        stopped(w);
        check("the workspace load ended", loading.get(300, TimeUnit.SECONDS) != null);
        waitForModeLoads();
        quiet();
        stopLine("stop_l_saved", "mode load", lines);
        check("nothing stored for the removed structure", back != null && !modesStoredFor(back));
        check("the running-computation entry released", back != null && !runningEntryFor(back));
        nextLoadNormal();
        finish("l1 mode load, structure removed", w);
    }

    /** Mode load, the progress bar's Cancel (cancelAsyncTask, which the load's mode-load bar calls). */
    @Test
    public void l2ModeLoadCancel() throws Exception {
        java.util.concurrent.Future<Boolean> loading = loadAsync(largeWorkspace());
        Worker w = Worker.inside("readMMTKModes", null, none());
        Structure back = loaded("stop_l_saved");
        int lines = stopLines("stop_l_saved", "mode load");
        w.of(back);
        w.triggerAt = System.currentTimeMillis();
        NetworkFixture.nma.cancelAsyncTask();
        w.watch(null);
        stopped(w);
        loading.get(300, TimeUnit.SECONDS);
        waitForModeLoads();
        quiet();
        stopLine("stop_l_saved", "mode load", lines);
        check("nothing stored after Cancel", back != null && !modesStoredFor(back));
        check("the running-computation entry released", back != null && !runningEntryFor(back));
        nextLoadNormal();
        finish("l2 mode load, progress Cancel", w);
    }

    /** Mode load, a second Load Workspace while the first load's modes are read (the first workspace is replaced). */
    @Test
    public void l3ModeLoadReplacedByALoad() throws Exception {
        java.util.concurrent.Future<Boolean> loading = loadAsync(largeWorkspace());
        Worker w = Worker.inside("readMMTKModes", null, none());
        Structure first = structureOnScreen("stop_l_saved");
        int lines = stopLines("stop_l_saved", "mode load");
        w.of(first);
        w.triggerAt = System.currentTimeMillis();
        // the second load runs while the worker is watched
        java.util.concurrent.Future<Boolean> secondLoad = loadAsync(savedWorkspace);
        w.watch(null);
        boolean second = secondLoad.get(300, TimeUnit.SECONDS);
        check("the second load loaded", second);
        stopped(w);
        loading.get(300, TimeUnit.SECONDS);
        waitForModeLoads();
        quiet();
        stopLine("stop_l_saved", "mode load", lines);
        check("nothing stored for the replaced structure", first != null && !modesStoredFor(first));
        check("the running-computation entry released", first != null && !runningEntryFor(first));
        loaded("stop_saved");
        nextLoadNormal();
        finish("l3 mode load, replaced by a second load", w);
    }

    /** Mode load, the application quitting. */
    @Test
    public void l4ModeLoadQuit() throws Exception {
        java.util.concurrent.Future<Boolean> loading = loadAsync(largeWorkspace());
        Worker w = Worker.inside("readMMTKModes", null, none());
        Structure back = loaded("stop_l_saved");
        int lines = stopLines("stop_l_saved", "mode load");
        w.of(back);
        w.triggerAt = System.currentTimeMillis();
        quit();
        w.watch(null);
        stopped(w);
        loading.get(300, TimeUnit.SECONDS);
        waitForModeLoads();
        quiet();
        stopLine("stop_l_saved", "mode load", lines);
        check("nothing stored after quitting", back != null && !modesStoredFor(back));
        finish("l4 mode load, the application quitting", w);
    }

    // ---------------------------------------------------------------- S2 and S3: a stopped computation's end

    /** Samples, every 50 ms (a dump of every thread pauses the JVM), how many threads are inside compNormalModes at once; keeps the most. */
    static final class SideBySide implements AutoCloseable {

        final java.util.concurrent.atomic.AtomicInteger most = new java.util.concurrent.atomic.AtomicInteger();
        private volatile boolean running = true;
        private final Thread sampler = new Thread(() -> {
            while (running) {
                int n = 0;
                for (StackTraceElement[] stack : Thread.getAllStackTraces().values()) {
                    n += Worker.has(stack, "compNormalModes") ? 1 : 0;
                }
                most.accumulateAndGet(n, Math::max);
                try {
                    Thread.sleep(50);
                } catch (InterruptedException stop) {
                    return;
                }
            }
        }, "stop-side-by-side");

        SideBySide() {
            sampler.setDaemon(true);
            sampler.start();
        }

        @Override
        public void close() throws Exception {
            running = false;
            sampler.join(5000);
        }
    }

    private static boolean sameModes(NMAResult r, int modes, List<Double> eigen) {
        List<Double> e = r.getNMAs().getEigenvalues();
        if (r.getNMAs().getNMAList().size() != modes || e.size() != eigen.size()) {
            return false;
        }
        for (int i = 0; i < e.size(); i++) {
            if (Math.abs(e.get(i) - eigen.get(i)) > 1e-9 * Math.max(1e-12, Math.abs(eigen.get(i)))) {
                return false;
            }
        }
        return true;
    }

    /** S3: a second Compute while the first is in the solver; the first ends, the second waits for it, then runs. */
    private void secondComputeWaits(File pdb, String name, int modes, List<Double> eigen, boolean large) throws Exception {
        int before = permits();
        Structure s = open(pdb, name);
        try (SideBySide sampled = new SideBySide()) {
            Promise<LinkedHashSet<NMAResult>> first = modes(s);
            Worker w = Worker.inside("compNormalModes", "org.ojalgo", none());
            int lines = stopLines(name, "normal modes computation");
            w.of(s);
            w.triggerAt = System.currentTimeMillis();
            Promise<LinkedHashSet<NMAResult>> second = modes(s);
            // the first computation's end: its handle goes (the second one may run on its thread next)
            w.ended = () -> handles(s, "Modes") <= 1;
            final int[] whileStopping = {-1};
            w.watch(() -> {
                try {
                    whileStopping[0] = permits();
                } catch (Exception ex) {
                    whileStopping[0] = -2;
                }
            });
            stopped(w);
            check("the first computation ended cancelled", endedCancelled(first));
            LinkedHashSet<NMAResult> set = end(second);
            NMAResult r = set.isEmpty() ? null : set.iterator().next();
            quiet();
            stopLine(name, "normal modes computation", lines);
            check("never two computations of the structure side by side (most at once: " + sampled.most.get() + ")",
                    sampled.most.get() <= 1);
            check("the second computation gave the reference modes and is the one stored",
                    r != null && sameModes(r, modes, eigen) && NetworkFixture.latest().get(s) == r);
            if (large) {
                check("both permits held while the first stopped (" + whileStopping[0] + " of " + before + ")",
                        whileStopping[0] == -1 || whileStopping[0] == before - 2);
            }
            check("every permit back at the end", permits() == before);
            finish(name.substring(5, 8) + " modes, a second Compute while the first stops", w);
        }
    }

    /** S3 on outp. */
    @Test
    public void m9SecondComputeWaitsForTheStoppedOne() throws Exception {
        secondComputeWaits(NetworkFixture.outp(), "stop_m9_", referenceModes, referenceEigen, false);
    }

    /** S3 on 1CQZ: the first is in the 22 s solver, so the second waits for most of it. */
    @Test
    public void m10SecondComputeWaitsForTheStoppedOneOn1CQZ() throws Exception {
        largeWorkspace();
        secondComputeWaits(NetworkFixture.cqz(), "stop_m10", largeModes, largeEigen, true);
    }

    /**
     * S2 on 1CQZ: Cancel while the computation is in the solver. Until its worker ends it shows Stopping, holds its
     * permit, and its promise's work has not ended (the window waits for that); then all of it is released.
     */
    @Test
    public void m11StoppingUntilTheWorkerEnds() throws Exception {
        int before = permits();
        Structure s = open(NetworkFixture.cqz(), "stop_m11");
        Promise<LinkedHashSet<NMAResult>> p = modes(s);
        Worker w = Worker.inside("compNormalModes", "org.ojalgo", none());
        int lines = stopLines("stop_m11", "normal modes computation");
        w.of(s);
        w.triggerAt = System.currentTimeMillis();
        NetworkFixture.nma.cancelAsyncTask();
        final boolean[] during = {true, true, true};
        final boolean[] sampled = {false};
        w.watch(() -> {
            try {
                sampled[0] = true;
                during[0] = NetworkFixture.nma.isStoppingNormalModes(s);
                during[1] = permits() == before - 1;
                during[2] = !NetworkFixture.nma.whenWorkEnded(p).isDone();
            } catch (Exception ex) {
                during[0] = false;
            }
        });
        stopped(w);
        check("the promise ended cancelled", endedCancelled(p));
        quiet();
        stopLine("stop_m11", "normal modes computation", lines);
        check("sampled while the worker ran", sampled[0]);
        check("Stopping shown while the worker ran", during[0]);
        check("the permit held while the worker ran", during[1]);
        check("the work not ended while the worker ran (the window waits)", during[2]);
        check("Stopping gone at the end", !NetworkFixture.nma.isStoppingNormalModes(s));
        check("the work ended at the end", NetworkFixture.nma.whenWorkEnded(p).isDone());
        check("the permit back at the end", permits() == before);
        check("nothing stored after Cancel", !modesStoredFor(s));
        nextModesNormal(null);
        finish("m11 modes on 1CQZ, Stopping until the worker ends", w);
    }

    // ---------------------------------------------------------------- the phase sweep: a trigger anywhere from the start to the store

    /** The handles of any type the registry still holds for the structure. */
    static int allHandles(Structure s) {
        try {
            Object registry = field(NetworkFixture.nma, cz.caver.nma.NMAController.class, "computationRegistry");
            return ((cz.caver.nma.computation.ComputationRegistry) registry).getComputationsForStructure(s).size();
        } catch (Exception notThere) {
            return 0;
        }
    }

    /** One point's checks, prefixed by the point, into the test's list. */
    private void point(String at, String what, boolean held) {
        check(at + ": " + what, held);
    }

    /** The modes on outp, the trigger (removal or Cancel) at ten points spread from the request to the store. */
    private void sweepModes(String name, boolean removal) throws Exception {
        Structure probe = open(NetworkFixture.outp(), name + "_t");
        long t0 = System.currentTimeMillis();
        end(modes(probe));
        long span = System.currentTimeMillis() - t0;
        NetworkFixture.close(probe);
        for (int k = 0; k < 10; k++) {
            String at = "point " + k + " (" + (k * span / 10) + " ms of " + span + ")";
            FAILURES.clear();
            Structure s = open(NetworkFixture.outp(), name + k);
            int lines = stopLines(name + k, "normal modes computation");
            Promise<LinkedHashSet<NMAResult>> p = modes(s);
            Thread.sleep(k * span / 10);
            boolean early = !p.isDone();
            if (removal) {
                NetworkFixture.close(s);
            } else {
                NetworkFixture.nma.cancelAsyncTask();
            }
            endedCancelled(p);
            quiet();
            point(at, "nothing logged at SEVERE or uncaught " + FAILURES, FAILURES.isEmpty());
            if (removal || early) {
                point(at, "nothing stored", !modesStoredFor(s));
                point(at, "one stop line or none, never more (" + (stopLines(name + k, "normal modes computation") - lines) + ")",
                        stopLines(name + k, "normal modes computation") - lines <= 1);
            }
            point(at, "the running entry released", !runningEntryFor(s));
            point(at, "the handles released", allHandles(s) == 0);
            point(at, "no Stopping left", !NetworkFixture.nma.isStoppingNormalModes(s));
            if (inSessionOnScreen(s)) {
                NetworkFixture.close(s);
            }
            nextModesNormal(null);
        }
    }

    @Test
    public void s1SweepModesStructureRemoved() throws Exception {
        org.junit.Assume.assumeFalse("the sweeps are off in this run", Boolean.getBoolean("stop.noSweeps"));
        sweepModes("stop_s1_", true);
        finish("s1 sweep, modes, structure removed at ten points", null);
    }

    @Test
    public void s2SweepModesCancel() throws Exception {
        org.junit.Assume.assumeFalse("the sweeps are off in this run", Boolean.getBoolean("stop.noSweeps"));
        sweepModes("stop_s2_", false);
        finish("s2 sweep, modes, progress Cancel at ten points", null);
    }

    /** The mode load of the 1CQZ workspace, its structure removed at five points from its appearance to the store. */
    @Test
    public void s3SweepModeLoadStructureRemoved() throws Exception {
        org.junit.Assume.assumeFalse("the sweeps are off in this run", Boolean.getBoolean("stop.noSweeps"));
        File cws = largeWorkspace();
        java.util.concurrent.Future<Boolean> probe = loadAsync(cws);
        Structure first = null;
        long until = System.currentTimeMillis() + 120_000;
        // polled on the screen's thread: the load changes the session's list there while this thread waits
        while ((first = structureOnScreen("stop_l_saved")) == null && System.currentTimeMillis() < until) {
            Thread.sleep(2);
        }
        long t0 = System.currentTimeMillis();
        while (first != null && !modesStoredFor(first) && System.currentTimeMillis() < until) {
            Thread.sleep(5);
        }
        long span = System.currentTimeMillis() - t0;
        probe.get(300, TimeUnit.SECONDS);
        waitForModeLoads();
        if (first != null) {
            opened.add(first);
        }
        for (int k = 0; k < 5; k++) {
            String at = "point " + k + " (" + (k * span / 5) + " ms of " + span + ")";
            FAILURES.clear();
            java.util.concurrent.Future<Boolean> loading = loadAsync(cws);
            Structure back = null;
            until = System.currentTimeMillis() + 120_000;
            while ((back = structureOnScreen("stop_l_saved")) == null || back == first) {
                if (System.currentTimeMillis() > until) {
                    break;
                }
                Thread.sleep(2);
            }
            Thread.sleep(k * span / 5);
            if (back != null && inSessionOnScreen(back)) {
                NetworkFixture.close(back);
            }
            loading.get(300, TimeUnit.SECONDS);
            waitForModeLoads();
            quiet();
            point(at, "the loaded structure appeared", back != null);
            point(at, "nothing logged at SEVERE or uncaught " + FAILURES, FAILURES.isEmpty());
            point(at, "nothing stored for the removed structure", back != null && !modesStoredFor(back));
            point(at, "the running entry released", back != null && !runningEntryFor(back));
            point(at, "the handles released", back != null && allHandles(back) == 0);
            nextLoadNormal();
            first = structureOnScreen("stop_l_saved");
        }
        finish("s3 sweep, mode load, structure removed at five points", null);
    }

    /** Correlations on outp, the structure removed at five points from the request to the store. */
    @Test
    public void s4SweepCorrelationsStructureRemoved() throws Exception {
        org.junit.Assume.assumeFalse("the sweeps are off in this run", Boolean.getBoolean("stop.noSweeps"));
        Structure probe = withModes("stop_s4_t");
        long t0 = System.currentTimeMillis();
        end(correlations(probe));
        long span = System.currentTimeMillis() - t0;
        NetworkFixture.close(probe);
        for (int k = 0; k < 5; k++) {
            String at = "point " + k + " (" + (k * span / 5) + " ms of " + span + ")";
            FAILURES.clear();
            Structure s = withModes("stop_s4_" + k);
            Promise<List<Pair<Structure, CorrelationDataset>>> p = correlations(s);
            Thread.sleep(k * span / 5);
            NetworkFixture.close(s);
            endedCancelled(p);
            quiet();
            point(at, "nothing logged at SEVERE or uncaught " + FAILURES, FAILURES.isEmpty());
            point(at, "nothing stored for the removed structure", !correlationsStoredFor(s));
            point(at, "the correlation task and its structure lock released", !correlationTaskHeldFor(s));
            point(at, "the handles released", allHandles(s) == 0);
            nextCorrelationsNormal(null);
        }
        finish("s4 sweep, correlations, structure removed at five points", null);
    }
}
