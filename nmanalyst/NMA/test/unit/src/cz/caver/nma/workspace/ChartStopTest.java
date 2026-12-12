package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.GateScanTable;
import cz.caver.nma.NMADataItem;
import cz.caver.nma.NMADataType;
import cz.caver.nma.computation.ComputationHandle;
import cz.caver.nma.computation.ComputationRegistry;
import cz.caver.nma.computation.SafePoints;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.IDataset;
import java.awt.Dialog;
import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector4f;
import net.tascalate.concurrent.Promise;
import org.apache.commons.lang3.tuple.Pair;
import org.junit.After;
import org.junit.Assume;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestName;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * The SNMV and CNMV charts stop when no longer wanted, and a chart is shown only for its own request, with its own
 * labels (round BZ apply 102 B2c).
 * <p>
 * Each test starts a real chart computation on outp, with its normal modes and the case study's tunnel (ReferenceNetData:
 * its spheres), the fixture's modes 7 to {@link #MODE_RANGE} for the SNMV and the combination of its modes 7 to 12 (64
 * sign combinations) for the CNMV. It
 * finds the worker from outside by its stack, inside SNMV's per-mode function (processModeForLocalSpheresChart) or
 * CNMV's combination loop (computeCombination), raises one trigger as the application raises it, and checks what the
 * B2c brief asks: the worker ends, its stop seen (its "Stopped" line); nothing displayed, stored or cached for it; no
 * exception; the chart permit back to 1 and never above; the state COMPLETED only after a finished run; a superseded
 * run ends before the new one works (S3) and only the new one's chart is shown, with its labels. A chart's labels are
 * the request's own: its tunnel, amplitude and modes, read from the displayed items, the displayed chart's record and,
 * for the CNMV, the structure's column list. "The bar's Cancel" is the progress bar's own Cancel, found by its text in
 * the platform's progress model. Every check is made and listed, one row per test in the file named by -Dchart.out or
 * CHART_OUT (or chart_out/chart.tsv), and a test fails with the list of those that did not hold.
 *
 * @author Pierre Bedoucha
 */
public class ChartStopTest {

    /** The SNMV's mode range: modes 7 to 26, twenty modes. */
    static final int MODE_RANGE = 26;
    static final float SNMV_AMPLITUDE = 3f;
    static final float SNMV_AMPLITUDE_B = 4f;
    static final float CNMV_AMPLITUDE = 6f;
    static final String SNMV_BAR = "Computing Single Normal Mode View.";
    static final String CNMV_BAR = "Computing Normal Mode combination.";
    static final String SNMV_SHOWN = "createAndDisplayDataset: Successfully set dataset";
    static final String CNMV_SHOWN = "CNMV: Successfully displayed dataset for ";

    private static final List<String> FAILURES = new CopyOnWriteArrayList<>();
    /** While x7's NMA window lives in this JVM: its 3D calls' failures are not counted (no rendered structure here). */
    private static volatile boolean windowGuest;
    /** Dialogs a headless JVM cannot show (HeadlessException): counted, not failures. */
    private static final List<String> DIALOGS = new CopyOnWriteArrayList<>();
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
    private static Thread closer;
    private static PrintWriter out;
    private static File savedWorkspace;
    /** The clean runs' charts, each request run alone: their data, bit for bit. */
    private static String referenceSnmv;
    private static String referenceCnmv;

    /**
     * A test that may hang runs alone (the B2c rule): CHART_STOP_ONLY names the tests to run, CHART_STOP_SKIP those to
     * leave, each a comma-separated list of method names. Unset, every test runs.
     */
    @Rule
    public final TestName name = new TestName();

    private final List<Structure> opened = new ArrayList<>();
    private final List<String> checks = new ArrayList<>();
    private final List<String> failed = new ArrayList<>();
    /** The holds this test set (B2d's tests): each released at the test's end, reached or not. */
    private final List<SafePoints.Hold> holds = new ArrayList<>();
    /** The SNMV window this test showed (h tests): no longer found by its id once the test ends. */
    private boolean snmvWindowShown;

    /** A hold at the point for the subject, released at the test's end whatever happens. */
    private SafePoints.Hold heldAt(String point, String subject) {
        SafePoints.Hold h = SafePoints.hold(point, subject);
        holds.add(h);
        return h;
    }

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        Logger.getLogger("").addHandler(SEVERE);
        previousHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            java.io.StringWriter trace = new java.io.StringWriter();
            e.printStackTrace(new java.io.PrintWriter(trace));
            if (e instanceof java.awt.HeadlessException) {
                DIALOGS.add(t.getName() + ": " + e);
            } else if (firstOwnFrame(trace.toString()).contains("at cz.caver.gui.utilities.HeapNotificationManager.")) {
                // the platform's heap notice, run once when the window system is ready, fails in a test JVM (no user
                // folder); run inside a kept chart's dialog its trace names the controller's frame: not this class's fault
                System.err.println("the platform's heap notice failed in this test JVM (not counted)");
            } else if (windowGuest && firstOwnFrame(trace.toString()).contains("at cz.caver.renderer.RenderManager.")) {
                // the NMA window made by x7 toggles the 3D vectors on a combination change: no structure is rendered in
                // a test JVM (no 3D view), so the render manager has none to change
                System.err.println("the NMA window's 3D call failed in this test JVM, no rendered structure (not counted)");
            } else if (trace.toString().contains("at cz.caver.nma.") || trace.toString().contains("at cz.visitlab.core.controller.")) {
                FAILURES.add("uncaught in " + t.getName() + ": " + e);
            }
            System.err.print(trace);
        });
        closer = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    for (java.awt.Window w : java.awt.Window.getWindows()) {
                        if (w instanceof Dialog && w.isShowing() && "NMA Computation".equals(((Dialog) w).getTitle())) {
                            SwingUtilities.invokeAndWait(() -> ModalDriver.press((Dialog) w, "Yes"));
                        } else if (w instanceof Dialog && w.isShowing() && ((Dialog) w).getTitle() != null
                                && ((Dialog) w).getTitle().contains("Changed During Computation")) {
                            // the title and the text, its lines joined by " / " (one line of the chart output)
                            DIALOGS.add(((Dialog) w).getTitle() + " | " + dialogText((Dialog) w).replace("\n", " / "));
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
        }, "chart-dialog-closer");
        closer.setDaemon(true);
        closer.start();
        String path = System.getProperty("chart.out") != null ? System.getProperty("chart.out") : System.getenv("CHART_OUT");
        out = new PrintWriter(new FileWriter(path != null ? path : new File(RoundTrip.folder("chart_out"), "chart.tsv").getPath(), true), true);

        // a small saved workspace for the load trigger
        Structure small = NetworkFixture.open(NetworkFixture.t3r(), "chart_saved", "A");
        NetworkFixture.modes(small);
        savedWorkspace = new File(RoundTrip.folder("chart_load"), "saved.cws");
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

        // the clean runs, each alone: the SNMV, then the CNMV, on one structure
        ChartStopTest t = new ChartStopTest();
        try {
            Prepared p = t.prepare("chart_ref");
            long a = System.currentTimeMillis();
            Promise<?> s = snmv(p, p.tunnel, SNMV_AMPLITUDE);
            settle(s);
            referenceSnmv = fingerprint(cached(p.structure, false));
            long b = System.currentTimeMillis();
            Promise<?> c = cnmv(p, p.tunnel);
            settle(c);
            referenceCnmv = fingerprint(cached(p.structure, true));
            long e = System.currentTimeMillis();
            out.println("reference\tSNMV " + (b - a) + " ms, " + referenceSnmv + "\tCNMV " + (e - b) + " ms, " + referenceCnmv);
        } finally {
            t.release();
        }
        assertTrue("the clean SNMV gave a chart", referenceSnmv != null && !referenceSnmv.startsWith("0 "));
        assertTrue("the clean CNMV gave a chart", referenceCnmv != null && !referenceCnmv.startsWith("0 "));
    }

    /** The first frame of the application's own code (cz.) in a printed trace, or an empty text. */
    private static String firstOwnFrame(String trace) {
        for (String line : trace.split("\n")) {
            if (line.trim().startsWith("at cz.")) {
                return line.trim();
            }
        }
        return "";
    }

    /** The message of the dialog's option pane, or an empty text. */
    private static String dialogText(java.awt.Container c) {
        for (java.awt.Component k : c.getComponents()) {
            if (k instanceof javax.swing.JOptionPane) {
                return String.valueOf(((javax.swing.JOptionPane) k).getMessage());
            }
            if (k instanceof java.awt.Container) {
                String t = dialogText((java.awt.Container) k);
                if (!t.isEmpty()) {
                    return t;
                }
            }
        }
        return "";
    }

    /**
     * The dialogs of the title the closer recorded, waited for (20 s at most) until there is one: it opens in a step the
     * screen runs after the worker's end.
     */
    private static List<String> dialogsTitled(String title) throws Exception {
        long end = System.currentTimeMillis() + 20_000;
        List<String> found = new ArrayList<>();
        while (System.currentTimeMillis() < end) {
            found.clear();
            for (String d : DIALOGS) {
                if (d.startsWith(title + " | ")) {
                    found.add(d);
                }
            }
            if (!found.isEmpty()) {
                // a second one would follow the first within the same screen steps
                Thread.sleep(300);
                found.clear();
                for (String d : DIALOGS) {
                    if (d.startsWith(title + " | ")) {
                        found.add(d);
                    }
                }
                return found;
            }
            Thread.sleep(50);
        }
        return found;
    }

    /** No dialog of a selection change, looked for 3 s after the chart's end (its screen steps have run by then). */
    private void noDialog() throws Exception {
        Thread.sleep(3000);
        int n = 0;
        String first = null;
        for (String d : DIALOGS) {
            if (d.contains("Changed During Computation")) {
                n++;
                first = first == null ? d : first;
            }
        }
        check("no dialog of a selection change (" + n + " found" + (first == null ? "" : ", the first: " + first) + ")", n == 0);
    }

    /** The rule's dialog: one of the title, its text holding each fragment. */
    private void dialogOnce(String title, String... fragments) throws Exception {
        List<String> d = dialogsTitled(title);
        boolean all = d.size() == 1;
        for (String f : fragments) {
            all &= d.size() == 1 && d.get(0).contains(f);
        }
        check("one dialog \"" + title + "\" naming " + Arrays.asList(fragments) + " (" + d.size() + " found"
                + (d.isEmpty() ? "" : ", the first: " + d.get(0)) + ")", all);
    }

    /** The rule's dialog of the title holds none of the fragments (one dialog found, as dialogOnce checks). */
    private void dialogLacks(String title, String... fragments) throws Exception {
        List<String> d = dialogsTitled(title);
        for (String f : fragments) {
            check("the dialog \"" + title + "\" does not say \"" + f + "\"", d.size() == 1 && !d.get(0).contains(f));
        }
    }

    /** The cache entry of the structure's chart for the tunnel at the amplitude (and the modes, CNMV), or null. */
    private static Map.Entry<cz.caver.nma.model.TunnelChartResult, ? extends IDataset<?>> cachedEntry(Structure s, Tunnel t,
            boolean combined, float amplitude, Set<Integer> modes) throws Exception {
        for (Map.Entry<cz.caver.nma.model.TunnelChartResult, ? extends IDataset<?>> e : cache(combined).entrySet()) {
            if (s.equals(e.getKey().getStructure()) && e.getKey().getTunnel() != null
                    && e.getKey().getTunnel().getInternalId() == t.getInternalId()
                    && Float.compare((float) e.getKey().getAmplitude(), amplitude) == 0
                    && (modes == null || new TreeSet<>(e.getKey().getActiveModeIndices()).equals(modes))
                    && e.getValue() != null && !e.getValue().getDataItems().isEmpty()) {
                return e;
            }
        }
        return null;
    }

    @AfterClass
    public static void uninstall() throws Exception {
        if (closer != null) {
            closer.interrupt();
        }
        Logger.getLogger("").removeHandler(SEVERE);
        Thread.setDefaultUncaughtExceptionHandler(previousHandler);
        if (out != null) {
            out.close();
        }
        // the fluctuation windows this class built, closed and off the shared controllers (apply 223, A15)
        FluctuationWindows.closeAll();
        NetworkFixture.nma.setDataset(NMADataType.NMA, null);
        NetworkFixture.nma.setDataset(NMADataType.COMBINE, null);
        NetworkFixture.uninstall();
    }

    @Before
    public void clean() {
        String only = System.getenv("CHART_STOP_ONLY");
        String skip = System.getenv("CHART_STOP_SKIP");
        Assume.assumeTrue("not named in CHART_STOP_ONLY", only == null || Arrays.asList(only.split(",")).contains(name.getMethodName()));
        Assume.assumeTrue("named in CHART_STOP_SKIP", skip == null || !Arrays.asList(skip.split(",")).contains(name.getMethodName()));
        FAILURES.clear();
        DIALOGS.clear();
        SafePoints.clear();
    }

    @After
    public void release() throws Exception {
        try {
            // a hold reached and not released (a test that failed while it held a worker) lets its worker go
            for (SafePoints.Hold h : holds) {
                h.release();
            }
            holds.clear();
            SafePoints.clear();
            waitForCharts();
            for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
                NetworkFixture.close(s);
            }
            opened.clear();
            waitForCharts();
        } finally {
            // the watched SNMV window is no longer found, whatever failed above (no later test meets it)
            if (snmvWindowShown) {
                RoundTrip.WindowsOfATest.show(null, null);
                snmvWindowShown = false;
            }
        }
    }

    // ---------------------------------------------------------------- a, the structure removed mid-run

    /** SNMV, its structure removed mid-run. */
    @Test
    public void a1SnmvStructureRemoved() throws Exception {
        Prepared p = prepare("chart_a1");
        // the first request held at its first mode until the trigger is raised: stopped inside its loop on any machine
        SafePoints.Hold held = heldAt("snmv.mode", p.structure.getName());
        Run r = startSnmv(p);
        assertTrue("the first SNMV reached a mode", held.awaitReached(300));
        trigger(r, () -> NetworkFixture.close(p.structure));
        held.release();
        stoppedChecks(p, r, false);
        finish("a1 SNMV, structure removed", r);
    }

    /** CNMV, its structure removed mid-run. */
    @Test
    public void a2CnmvStructureRemoved() throws Exception {
        Prepared p = prepare("chart_a2");
        // the first request held at its first combination until the trigger is raised: stopped inside its loop on any machine
        SafePoints.Hold held = heldAt("cnmv.combination", p.structure.getName());
        Run r = startCnmvHeld(p, held);
        trigger(r, () -> NetworkFixture.close(p.structure));
        held.release();
        stoppedChecks(p, r, true);
        finish("a2 CNMV, structure removed", r);
    }

    // ---------------------------------------------------------------- b, a superseding request mid-run

    /** SNMV: a second request (another amplitude) while the first runs. */
    @Test
    public void b1SnmvSuperseded() throws Exception {
        Prepared p = prepare("chart_b1");
        // the first request held at its first mode until the second is made: superseded inside its loop on any machine
        SafePoints.Hold held = heldAt("snmv.mode", p.structure.getName());
        Run r = startSnmv(p);
        assertTrue("the first SNMV reached a mode", held.awaitReached(300));
        int shown = lines(SNMV_SHOWN + " with", p.structure.getName());
        Promise<?> second = triggerWith(r, () -> snmv(p, p.tunnel, SNMV_AMPLITUDE_B));
        held.release();
        // sampled until no worker of the computation is left: the first's and the second's
        r.watchOverlap = true;
        r.watch();
        settle(second);
        waitForCharts();
        check("the first worker ended before the second worked (S3; most at once " + r.mostAtOnce
                + (r.overlapSeen == null ? "" : ", seen:" + r.overlapSeen) + ")", r.mostAtOnce <= 1);
        stopLine(p, r, "SNMV");
        int nowShown = lines(SNMV_SHOWN + " with", p.structure.getName()) - shown;
        check("one chart shown, the second request's (" + nowShown + " shown)", nowShown == 1);
        Shown s = shown(p.structure, false);
        check("the chart shown has the second request's labels: " + s, s != null && s.labelsAre(p.tunnel, SNMV_AMPLITUDE_B, null));
        check("its record names the second request: " + record(p.structure, p.tunnel, false),
                recordIs(p.structure, p.tunnel, false, SNMV_AMPLITUDE_B, null));
        check("the cache holds no chart of the first request", cachedAt(p.structure, false, SNMV_AMPLITUDE) == null);
        quiet();
        permits("after");
        finish("b1 SNMV, superseded", r);
    }

    /** CNMV: a second request (another amplitude) while the first runs. */
    @Test
    public void b2CnmvSuperseded() throws Exception {
        Prepared p = prepare("chart_b2");
        // the first request held at its first combination until the second is made: superseded inside its loop on any machine
        SafePoints.Hold held = heldAt("cnmv.combination", p.structure.getName());
        Run r = startCnmvHeld(p, held);
        int shown = lines(CNMV_SHOWN, p.structure.getName());
        Promise<?> second = triggerWith(r, () -> {
            NetworkFixture.nma.setCnmvChartAmplitude(CNMV_AMPLITUDE + 1);
            NetworkFixture.nma.testModeExploration(p.structure, true);
            return NetworkFixture.nma.computeCompositionChart_2(p.result, p.tunnel);
        });
        held.release();
        // sampled until no worker of the computation is left: the first's and the second's
        r.watchOverlap = true;
        r.watch();
        settle(second);
        // a queued request starts when the first ends
        waitForShown(CNMV_SHOWN, p.structure.getName(), shown + 1);
        waitForCharts();
        check("the first worker ended before the second worked (S3; most at once " + r.mostAtOnce
                + (r.overlapSeen == null ? "" : ", seen:" + r.overlapSeen) + ")", r.mostAtOnce <= 1);
        stopLine(p, r, "CNMV");
        int nowShown = lines(CNMV_SHOWN, p.structure.getName()) - shown;
        check("one chart shown, the second request's (" + nowShown + " shown)", nowShown == 1);
        Shown s = shown(p.structure, true);
        check("the chart shown has the second request's labels: " + s,
                s != null && s.labelsAre(p.tunnel, scaled(CNMV_AMPLITUDE + 1, 6), p.combined));
        check("its record names the second request: " + record(p.structure, p.tunnel, true),
                recordIs(p.structure, p.tunnel, true, CNMV_AMPLITUDE + 1, p.combined));
        check("the cache holds no chart of the first request", cachedAt(p.structure, true, CNMV_AMPLITUDE) == null);
        quiet();
        finish("b2 CNMV, superseded", r);
    }

    // ---------------------------------------------------------------- c, quit and a workspace load mid-run

    @Test
    public void c1SnmvQuit() throws Exception {
        Prepared p = prepare("chart_c1");
        // the first request held at its first mode until the trigger is raised: stopped inside its loop on any machine
        SafePoints.Hold held = heldAt("snmv.mode", p.structure.getName());
        Run r = startSnmv(p);
        assertTrue("the first SNMV reached a mode", held.awaitReached(300));
        trigger(r, () -> quit());
        held.release();
        stoppedChecks(p, r, false);
        finish("c1 SNMV, quit", r);
    }

    @Test
    public void c2CnmvQuit() throws Exception {
        Prepared p = prepare("chart_c2");
        // the first request held at its first combination until the trigger is raised: stopped inside its loop on any machine
        SafePoints.Hold held = heldAt("cnmv.combination", p.structure.getName());
        Run r = startCnmvHeld(p, held);
        trigger(r, () -> quit());
        held.release();
        stoppedChecks(p, r, true);
        finish("c2 CNMV, quit", r);
    }

    @Test
    public void c3SnmvWorkspaceLoad() throws Exception {
        Prepared p = prepare("chart_c3");
        // the first request held at its first mode until the trigger is raised: stopped inside its loop on any machine
        SafePoints.Hold held = heldAt("snmv.mode", p.structure.getName());
        Run r = startSnmv(p);
        assertTrue("the first SNMV reached a mode", held.awaitReached(300));
        trigger(r, () -> {
            load();
        });
        held.release();
        stoppedChecks(p, r, false);
        finish("c3 SNMV, workspace load", r);
    }

    @Test
    public void c4CnmvWorkspaceLoad() throws Exception {
        Prepared p = prepare("chart_c4");
        // the first request held at its first combination until the trigger is raised: stopped inside its loop on any machine
        SafePoints.Hold held = heldAt("cnmv.combination", p.structure.getName());
        Run r = startCnmvHeld(p, held);
        trigger(r, () -> {
            load();
        });
        held.release();
        stoppedChecks(p, r, true);
        finish("c4 CNMV, workspace load", r);
    }

    // ---------------------------------------------------------------- d, the bar's Cancel

    /** SNMV's bar Cancel while a CNMV of the same structure runs: the SNMV stops, the CNMV gives its chart. */
    @Test
    public void d1SnmvBarCancel() throws Exception {
        Prepared p = prepare("chart_d1");
        Promise<?> other = cnmv(p, p.tunnel);
        // the first request held at its first mode until the trigger is raised: stopped inside its loop on any machine
        SafePoints.Hold held = heldAt("snmv.mode", p.structure.getName());
        Run r = startSnmv(p);
        assertTrue("the first SNMV reached a mode", held.awaitReached(300));
        int cnmvShown = lines(CNMV_SHOWN, p.structure.getName());
        trigger(r, () -> cancelBar(SNMV_BAR));
        held.release();
        stoppedChecks(p, r, false);
        settle(other);
        check("the CNMV of the same structure ran on to its chart", cachedAt(p.structure, true, CNMV_AMPLITUDE) != null);
        finish("d1 SNMV, bar Cancel", r);
    }

    /**
     * CNMV's bar Cancel while another structure's CNMV conformer trajectory runs (a task of the controller the CNMV ran on
     * at the tip): the CNMV stops, the trajectory applies.
     */
    @Test
    public void d2CnmvBarCancel() throws Exception {
        Prepared other = prepare("chart_d2t", NetworkFixture.t3r());
        trajectory(other);
        columnSelected(other);
        SafePoints.Hold held = SafePoints.hold("sweep.coefficient", other.structure.getName());
        int applied = lines("Chart trajectory modifications applied successfully", null);
        assertTrue("the other structure's CNMV conformer request started", NetworkFixture.nma.computeCombineTrajFromChart() != null);
        assertTrue("the other structure's trajectory reached its sweep", held.awaitReached(300));
        ComputationHandle trajectoryHandle = handle(other.structure, "Trajectory");
        Prepared p = prepare("chart_d2");
        Run r = startCnmv(p);
        int otherStopped = StopWorkTest.stopLines(other.structure.getName(), "trajectory");
        try {
            trigger(r, () -> cancelBar(CNMV_BAR));
            r.watch();
            check("the other structure's trajectory was not stopped", trajectoryHandle != null && !trajectoryHandle.isCancelled());
        } finally {
            held.release();
        }
        waitUntil(() -> lines("Chart trajectory modifications applied successfully", null) > applied
                || StopWorkTest.stopLines(other.structure.getName(), "trajectory") > otherStopped, 300);
        check("the other structure's trajectory applied", lines("Chart trajectory modifications applied successfully", null) > applied);
        stoppedChecks(p, r, true);
        finish("d2 CNMV, bar Cancel", r);
    }

    // ---------------------------------------------------------------- e, the permit and the state

    /** The SNMV's cached branch: a second identical request shows the cached chart, and the permit stays 1. */
    @Test
    public void e1SnmvCachedBranchPermit() throws Exception {
        Prepared p = prepare("chart_e1");
        Run r = new Run(p, false);
        settle(snmv(p, p.tunnel, SNMV_AMPLITUDE));
        permits("after the first run");
        check("the state COMPLETED after the run that finished", "COMPLETED".equals(state(p.structure, false, SNMV_AMPLITUDE)));
        settle(snmv(p, p.tunnel, SNMV_AMPLITUDE));
        permits("after the cached request");
        settle(snmv(p, p.tunnel, SNMV_AMPLITUDE));
        permits("after a second cached request");
        quiet();
        finish("e1 SNMV, cached branch", r);
    }

    /**
     * A chart served from the cache while the same structure's SNMV still runs, then the old worker ends (apply 246's
     * review, F10): T1's chart computed; T2 made active and its request held mid-run; T1 made active again and the window's
     * Compute serves T1's chart from the cache, which supersedes T2's request; then T2's worker ends. T1's chart stays shown,
     * the window as after a shown chart.
     */
    @Test
    public void e2SnmvCachedChartThenTheOldWorkerEnds() throws Exception {
        Prepared p = prepare("chart_e2");
        Tunnel second = secondTunnel(p);
        WatchedSnmvPanel panel = showSnmvWindow();
        settle(snmv(p, p.tunnel, SNMV_AMPLITUDE));
        waitForCharts();
        IDataset<?> first = cachedFor(p.structure, p.tunnel, false, SNMV_AMPLITUDE);
        check("T1's chart computed and cached", first != null);
        NetworkFixture.nma.setActiveTunnel(second, true);
        waitForCharts();
        SafePoints.Hold held = heldAt("snmv.mode", p.structure.getName());
        Run r = new Run(p, false);
        r.promise = snmv(p, second, SNMV_AMPLITUDE);
        r.find();
        assertTrue("T2's SNMV reached a mode", held.awaitReached(300));
        Promise<?> fromCache = triggerWith(r, () -> {
            NetworkFixture.nma.setActiveTunnel(p.tunnel, true);
            return snmv(p, p.tunnel, SNMV_AMPLITUDE);
        });
        fromCache.get(60, TimeUnit.SECONDS);
        waitUntil(() -> NetworkFixture.nma.getDataset(NMADataType.NMA) == first, 60);
        SwingUtilities.invokeAndWait(() -> {
        });
        check("T1's chart served from the cache and shown", NetworkFixture.nma.getDataset(NMADataType.NMA) == first);
        check("T2's worker still running when T1's chart is shown", r.alive());
        held.release();
        r.watch();
        waitForCharts();
        check("T2's worker ended (" + (r.endAt < 0 ? "not within two minutes" : (r.endAt - r.triggerAt) + " ms after the request") + ")",
                r.endAt >= 0);
        Shown s = shown(p.structure, false);
        check("T1's chart still shown after T2's worker ended: " + s, NetworkFixture.nma.getDataset(NMADataType.NMA) == first);
        windowAsAfterAShownChart("after T2's worker ended", panel);
        String[] text = new String[1];
        SwingUtilities.invokeAndWait(() -> text[0] = panel.chart.getPlot().getNoDataMessage());
        check("no \"Computation was cancelled\" text on the SNMV plot (" + text[0] + ")", !"Computation was cancelled".equals(text[0]));
        quiet();
        permits("after");
        finish("e2 SNMV, a chart from the cache, then the old worker ends", r);
    }

    // ---------------------------------------------------------------- f, SNMV and CNMV together

    /** SNMV and CNMV of one structure at once: each chart equals, bit for bit, the same request run alone. */
    @Test
    public void f1SnmvAndCnmvTogether() throws Exception {
        Prepared p = prepare("chart_f1");
        Run r = new Run(p, false);
        Promise<?> s = snmv(p, p.tunnel, SNMV_AMPLITUDE);
        Promise<?> c = cnmv(p, p.tunnel);
        settle(s);
        settle(c);
        waitForCharts();
        String snmv = fingerprint(cached(p.structure, false));
        String cnmv = fingerprint(cached(p.structure, true));
        check("the SNMV equals the same request run alone (" + snmv + " against " + referenceSnmv + ")", referenceSnmv.equals(snmv));
        check("the CNMV equals the same request run alone (" + cnmv + " against " + referenceCnmv + ")", referenceCnmv.equals(cnmv));
        quiet();
        permits("after");
        finish("f1 SNMV and CNMV together", r);
    }

    // ---------------------------------------------------------------- g, stopped, then the same request

    @Test
    public void g1SnmvStoppedThenSame() throws Exception {
        Prepared p = prepare("chart_g1");
        // the first request held at its first mode until the trigger is raised: stopped inside its loop on any machine
        SafePoints.Hold held = heldAt("snmv.mode", p.structure.getName());
        Run r = startSnmv(p);
        assertTrue("the first SNMV reached a mode", held.awaitReached(300));
        trigger(r, () -> cancelBar(SNMV_BAR));
        held.release();
        waitForCharts();
        check("the stopped run left no chart in the cache", cachedAt(p.structure, false, SNMV_AMPLITUDE) == null);
        check("the stopped run's state is not COMPLETED (" + state(p.structure, false, SNMV_AMPLITUDE) + ")",
                !"COMPLETED".equals(state(p.structure, false, SNMV_AMPLITUDE)));
        settle(snmv(p, p.tunnel, SNMV_AMPLITUDE));
        waitForCharts();
        String again = fingerprint(cached(p.structure, false));
        check("the same request equals a clean run (" + again + ")", referenceSnmv.equals(again));
        Shown s = shown(p.structure, false);
        check("its chart shown with its labels: " + s, s != null && s.labelsAre(p.tunnel, SNMV_AMPLITUDE, null)
                && referenceSnmv.equals(fingerprint(s.items)));
        quiet();
        permits("after");
        finish("g1 SNMV, stopped then the same request", r);
    }

    @Test
    public void g2CnmvStoppedThenSame() throws Exception {
        Prepared p = prepare("chart_g2");
        // the first request held at its first combination until the trigger is raised: stopped inside its loop on any machine
        SafePoints.Hold held = heldAt("cnmv.combination", p.structure.getName());
        Run r = startCnmvHeld(p, held);
        trigger(r, () -> cancelBar(CNMV_BAR));
        held.release();
        waitForCharts();
        check("the stopped run left no chart in the cache", cachedAt(p.structure, true, CNMV_AMPLITUDE) == null);
        check("the stopped run's state is not COMPLETED (" + state(p.structure, true, CNMV_AMPLITUDE) + ")",
                !"COMPLETED".equals(state(p.structure, true, CNMV_AMPLITUDE)));
        settle(cnmv(p, p.tunnel));
        waitForCharts();
        String again = fingerprint(cached(p.structure, true));
        check("the same request equals a clean run (" + again + ")", referenceCnmv.equals(again));
        Shown s = shown(p.structure, true);
        check("its chart shown with its labels: " + s, s != null && s.labelsAre(p.tunnel, scaled(CNMV_AMPLITUDE, 6), p.combined)
                && referenceCnmv.equals(fingerprint(s.items)));
        quiet();
        finish("g2 CNMV, stopped then the same request", r);
    }

    // ---------------------------------------------------------------- h, the selection changed before the chart ends

    /**
     * SNMV for tunnel T1; T2 made active mid-run: its chart is not shown, and T1's cache entry keeps it with T1's labels,
     * as the SNMV path does (its tunnel-change guard; the dialog "Tunnel Changed During Computation").
     */
    @Test
    public void h1SnmvTunnelChanged() throws Exception {
        Prepared p = prepare("chart_h1");
        Tunnel second = secondTunnel(p);
        WatchedSnmvPanel panel = showSnmvWindow();
        // the first request held at its first mode until the change is made: the change comes mid-run on any machine
        SafePoints.Hold held = heldAt("snmv.mode", p.structure.getName());
        Run r = startSnmv(p);
        assertTrue("the first SNMV reached a mode", held.awaitReached(300));
        trigger(r, () -> {
            NetworkFixture.nma.setActiveTunnel(second, true);
        });
        held.release();
        r.watch();
        waitForCharts();
        ownLabelsOrNone(p, false, p.tunnel, SNMV_AMPLITUDE, null, second);
        IDataset<?> kept = cachedAt(p.structure, false, SNMV_AMPLITUDE);
        checks.add("(cached for the request's tunnel, not shown: " + (kept == null ? "no" : kept.getDataItems().size() + " items") + ")");
        // what the SNMV path does once T2 is active: the request's chart not shown, kept in T1's entry with T1's labels
        Shown s = shown(p.structure, false);
        check("no chart of the structure shown once T2 is active: " + s, s == null);
        IDataset<?> forT1 = cachedFor(p.structure, p.tunnel, false, SNMV_AMPLITUDE);
        check("T1's cache entry has T1's labels (" + (forT1 == null ? "no entry" : forT1.getDataItems().size() + " items") + ")",
                forT1 != null && new Shown(itemsOf(forT1)).labelsAre(p.tunnel, SNMV_AMPLITUDE, null));
        dialogOnce("Tunnel Changed During Computation", "The active tunnel of " + p.structure.getName() + " changed",
                "Single Normal Mode Visualization",
                "Computation was performed for tunnel: " + p.tunnel.getName(), "Current active tunnel is: " + second.getName(),
                "The current tunnel does not have computed data yet.");
        dialogLacks("Tunnel Changed During Computation", "Please wait for workspace loading", "remains displayed");
        afterKept("SNMV", panel);
        // the window's Compute after the dialog: the current tunnel's chart computed and shown
        settle(snmv(p, second, SNMV_AMPLITUDE));
        waitForCharts();
        Shown again = shown(p.structure, false);
        check("Compute after the dialog shows T2's chart: " + again, again != null && again.labelsAre(second, SNMV_AMPLITUDE, null));
        windowAsAfterAShownChart("SNMV after Compute", panel);
        quiet();
        permits("after");
        finish("h1 SNMV, tunnel changed", r);
    }

    /**
     * SNMV on 1T3R's two chains; chain B unticked mid-run. The chain boxes choose the chains of the next modes computation;
     * the chart is the current modes' chart, computed for chains A and B, so it is not a change of the chart's own
     * selection: the request's chart is shown, its record names its chains, it equals a clean run's on the same two
     * chains, and no dialog opens.
     */
    @Test
    public void h2SnmvChainsChanged() throws Exception {
        Prepared ref = prepareTwoChains("chart_h2_ref");
        settle(snmv(ref, ref.tunnel, SNMV_AMPLITUDE));
        waitForCharts();
        String clean = fingerprint(cached(ref.structure, false));
        Prepared p = prepareTwoChains("chart_h2");
        List<String> chains = NetworkFixture.chosenChains(p.structure);
        check("both chains chosen " + chains, chains.size() == 2);
        // the first request held at its first mode until the change is made: the change comes mid-run on any machine
        SafePoints.Hold held = heldAt("snmv.mode", p.structure.getName());
        Run r = startSnmv(p);
        assertTrue("the first SNMV reached a mode", held.awaitReached(300));
        trigger(r, () -> {
            Set<Integer> onlyFirst = new HashSet<>(Collections.singletonList(0));
            NetworkFixture.nma.setActiveSelectedChainCompSelListIndicesByStruct(p.structure, onlyFirst, true);
        });
        held.release();
        r.watch();
        waitForCharts();
        List<String> now = NetworkFixture.chosenChains(p.structure);
        check("the selection changed to one chain " + now, now.size() == 1);
        Object shownRecord = record(p.structure, p.tunnel, false);
        List<String> recorded = shownRecord == null ? null : ((cz.caver.nma.model.TunnelChartResult) shownRecord).getChainIds();
        check("the chart's record names the request's chains " + chains + " (" + recorded + ")",
                recorded != null && new TreeSet<>(recorded).equals(new TreeSet<>(chains)));
        Shown s = shown(p.structure, false);
        check("the request's chart shown, a clean run's on the same two chains: " + s, s != null && clean.equals(fingerprint(s.items)));
        noDialog();
        quiet();
        permits("after");
        finish("h2 SNMV, chains changed", r);
    }

    /**
     * 1T3R (two chains) with chains A and B chosen and a tunnel of its own made active: ten spheres of 2 A from the
     * middle of the two Asp 25 CG atoms to the middle of the two Ile 50 CA atoms (the flaps), lined by both chains.
     */
    private Prepared prepareTwoChains(String name) throws Exception {
        Prepared p = prepare(name, NetworkFixture.t3r(), "A", "B");
        p.tunnel = siteTunnel(p.structure);
        NetworkFixture.nma.setActiveTunnel(p.tunnel, true);
        assertTrue("the tunnel is active", NetworkFixture.nma.getActiveTunnelByStruct(p.structure) == p.tunnel);
        return p;
    }

    /** 1T3R's site tunnel: ten spheres of 2 A from the middle of the two Asp 25 CG atoms to that of the two Ile 50 CA atoms. */
    private static Tunnel siteTunnel(Structure s) {
        javax.vecmath.Vector3f from = midpoint(s, 25, "ASP", "CG");
        javax.vecmath.Vector3f to = midpoint(s, 50, "ILE", "CA");
        List<Vector4f> spheres = new ArrayList<>();
        for (int k = 0; k < 10; k++) {
            float f = k / 9f;
            spheres.add(new Vector4f(from.x + f * (to.x - from.x), from.y + f * (to.y - from.y), from.z + f * (to.z - from.z), 2f));
        }
        Tunnel t = NetworkFixture.tunnel(s, "tun_1t3r_site", spheres);
        t.setTunnelResult(new com.caversoft.tunnel.model.TunnelResult());
        return t;
    }

    /**
     * 1T3R as the chain choice leaves it, through ChainChoiceUnchangedTest's Compute Modes (the NMA window's calls): chain
     * A's modes computed, then chains A and B's, both kept; the [A, B] modes the latest, the requests' modes; the site
     * tunnel active; modes 7 to 12 combined.
     */
    private Prepared prepareKeptChains(String name) throws Exception {
        return prepareKeptChains(name, false);
    }

    /** prepareKeptChains, with the window's fluctuation half after each Compute Modes when asked (computeModesAsTheWindow). */
    private Prepared prepareKeptChains(String name, boolean fluctuations) throws Exception {
        Prepared p = new Prepared();
        p.structure = NetworkFixture.open(NetworkFixture.t3r(), name, "A");
        opened.add(p.structure);
        org.openide.util.Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, p.structure));
        RoundTrip.structures.setActiveStructure(p.structure);
        assertTrue("Compute Modes for chain A computed", computeModes(p.structure, fluctuations));
        p.keptA = NetworkFixture.latest().get(p.structure);
        ChainChoiceUnchangedTest.boxes(p.structure, 0, 1);
        assertTrue("Compute Modes for chains A and B computed", computeModes(p.structure, fluctuations));
        p.result = NetworkFixture.latest().get(p.structure);
        assertTrue("chain A's modes kept", p.keptA != null && p.keptA != p.result
                && NetworkFixture.nma.hasValidNormalModes(p.structure, Collections.singletonList("A")));
        NetworkFixture.nma.getInitialPositionMapByStruct(p.structure, 0);
        p.tunnel = siteTunnel(p.structure);
        NetworkFixture.nma.setActiveTunnel(p.tunnel, true);
        assertTrue("the tunnel is active", NetworkFixture.nma.getActiveTunnelByStruct(p.structure) == p.tunnel);
        List<NMA> six = new ArrayList<>();
        for (int m = 7; m <= 12; m++) {
            six.add(NetworkFixture.mode(p.result, m));
        }
        NetworkFixture.nma.addModeInActiveCombinationOrCreate(p.structure, six);
        p.combined = numbers(six);
        return p;
    }

    /** Chain A chosen alone and Compute Modes: chain A's kept modes taken from the memoization cache, nothing computed. */
    private void chainAAgain(Prepared p) throws Exception {
        chainAAgain(p, false);
    }

    private void chainAAgain(Prepared p, boolean fluctuations) throws Exception {
        ChainChoiceUnchangedTest.boxes(p.structure, 0);
        check("Compute Modes for chain A again took its kept modes", !computeModes(p.structure, fluctuations));
    }

    /** Back to chains A and B and Compute Modes: their kept modes taken from the memoization cache, the latest again. */
    private void backToBothChains(Prepared p) throws Exception {
        backToBothChains(p, false);
    }

    private void backToBothChains(Prepared p, boolean fluctuations) throws Exception {
        ChainChoiceUnchangedTest.boxes(p.structure, 0, 1);
        check("Compute Modes for chains A and B again took their kept modes", !computeModes(p.structure, fluctuations));
        check("the [A, B] modes the latest again", NetworkFixture.latest().get(p.structure) == p.result);
        waitForCharts();
    }

    /**
     * Compute Modes: ChainChoiceUnchangedTest's (the NMA window's calls, its fluctuation half left out), then, when asked,
     * the window's fluctuation half (NMATopComponent's handleCachedFluctuations and restoreFluctuationChainState): kept
     * modes taken back restore their chain set's kept fluctuations, as a new map of the structure; modes computed get
     * their fluctuations computed, which keeps them under the chain set. Returns whether modes were computed.
     */
    private static boolean computeModes(Structure s, boolean fluctuations) throws Exception {
        boolean computed = ChainChoiceUnchangedTest.computeModes(s);
        if (!fluctuations) {
            return computed;
        }
        cz.caver.nma.NMAController nma = NetworkFixture.nma;
        List<String> current = nma.getActiveChainCompSelectionByStruct(s);
        if (!computed && nma.hasValidFluctuations(s, current)) {
            java.util.concurrent.ConcurrentHashMap<NMA, Map<com.caversoft.structure.primary.Residue, Double>> kept
                    = nma.getCachedFluctuations(s, current);
            List<Chain> chains = s.getChains().stream().filter(c -> current.contains(c.getIdentifier())).collect(Collectors.toList());
            SwingUtilities.invokeAndWait(() -> {
                nma.setTempComputedForChainListByStruct(s, current);
                nma.setActiveChainFluctuationsListByStruct(s, chains, false);
                nma.restoreCachedFluctuations(s, kept);
            });
        } else {
            nma.computeFluctuations(NetworkFixture.latest().get(s)).get(300, TimeUnit.SECONDS);
        }
        return computed;
    }

    /**
     * The rule for a chart whose modes changed mid-run: the kept [A] modes the latest; no chart of the structure shown; its
     * request's cache entry, under chains A and B, holding its chart with its labels, every item from the [A, B] modes; its
     * key done and no displayed-chart record; for CNMV, the structure's column list not set from it.
     */
    private void modesKeptNotShown(Prepared p, boolean combined, float amplitude, Set<Integer> modes) throws Exception {
        String what = combined ? "CNMV: " : "SNMV: ";
        check(what + "the kept [A] modes the latest", NetworkFixture.latest().get(p.structure) == p.keptA);
        Shown s = shown(p.structure, combined);
        check(what + "no chart of the structure shown once the [A] modes are back: " + s, s == null);
        Map.Entry<cz.caver.nma.model.TunnelChartResult, ? extends IDataset<?>> kept = cachedEntry(p.structure, p.tunnel,
                combined, amplitude, modes);
        float itemAmplitude = combined ? scaled(amplitude, modes.size()) : amplitude;
        check(what + "the request's cache entry holds its chart with its labels ("
                + (kept == null ? "no entry" : kept.getValue().getDataItems().size() + " items") + ")",
                kept != null && new Shown(itemsOf(kept.getValue())).labelsAre(p.tunnel, itemAmplitude, modes));
        check(what + "under the request's chains A and B (" + (kept == null ? "no entry" : ChainChoiceUnchangedTest.label(kept.getKey().getChainIds())) + ")",
                kept != null && "A+B".equals(ChainChoiceUnchangedTest.label(kept.getKey().getChainIds())));
        check(what + "every item from the [A, B] modes", kept != null && allFrom(itemsOf(kept.getValue()), p.result));
        String st = state(p.structure, combined, amplitude);
        check(what + "its key done (" + st + ")", "COMPLETED".equals(st));
        check(what + "no displayed-chart record: " + record(p.structure, p.tunnel, combined), record(p.structure, p.tunnel, combined) == null);
        if (combined) {
            List<NMACombination> columns = cz.caver.nma.NMAController.getNMACombinationListByStruct(p.structure);
            check(what + "the structure's column list not set from it (" + (columns == null ? "none" : columns.size() + " columns") + ")",
                    columns == null || columns.isEmpty());
        }
    }

    /** Every item's mode (SNMV) or every mode of its column (CNMV) one of the result's mode objects. */
    private static boolean allFrom(List<NMADataItem> items, NMAResult result) {
        Set<NMA> own = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        own.addAll(result.getNMAs().getNMAList());
        for (NMADataItem i : items) {
            if (i.getModeCombination() != null) {
                for (NMA m : i.getModeCombination().getNmaSet()) {
                    if (!own.contains(m)) {
                        return false;
                    }
                }
            } else if (i.getMode() == null || !own.contains(i.getMode())) {
                return false;
            }
        }
        return !items.isEmpty();
    }

    /**
     * The modes dialog's text for prepareKeptChains' structure, word for word: for CNMV (modes given) a second way back,
     * the request's modes chosen again; then the last line.
     */
    private static String modesText(Prepared p, String chart, String modes, String last) {
        return "The normal modes of " + p.structure.getName() + " changed during the " + chart + " computation.\n\n"
                + "Computation was performed for the modes of chains: A, B\n"
                + "Current modes are of chains: A\n\n"
                + "The computed results have been cached and will be available when you:\n"
                + "  • Select chains A, B and compute the normal modes again"
                + (modes == null ? "" : "\n  • Select modes " + modes + " again")
                + "\n\n" + last;
    }

    /** The rule's dialog: one of the title, its text the one given, word for word (its lines joined as the closer joins them). */
    private void dialogIs(String title, String text) throws Exception {
        List<String> d = dialogsTitled(title);
        String want = title + " | " + text.replace("\n", " / ");
        check("one dialog \"" + title + "\" with its text (" + d.size() + " found" + (d.isEmpty() ? "" : ", the first: " + d.get(0)) + ")",
                d.size() == 1 && d.get(0).equals(want));
    }

    /** The middle of the named atom of the residue of that number and name in each chain (two chains). */
    private static javax.vecmath.Vector3f midpoint(Structure s, int number, String residue, String atom) {
        javax.vecmath.Vector3f sum = new javax.vecmath.Vector3f();
        int n = 0;
        for (Chain c : s.getChains()) {
            for (com.caversoft.structure.primary.Residue r : c.getResidues()) {
                if (r.getSequenceNumber() == number && residue.equals(r.getIdentifier())) {
                    for (com.caversoft.structure.primary.Atom a : r.getAtoms()) {
                        if (atom.equals(a.getName())) {
                            sum.add(a.getPosition(0));
                            n++;
                        }
                    }
                }
            }
        }
        assertTrue(residue + " " + number + " " + atom + " found in two chains (" + n + ")", n == 2);
        sum.scale(1f / n);
        return sum;
    }

    /**
     * CNMV for modes 7 to 12; mode 13 added to the combination mid-run: the chart is not shown, it is kept in the cache under
     * its request's key with its labels, the structure's column list is not set from it, and one dialog names the modes.
     */
    @Test
    public void h3CnmvCombinationChanged() throws Exception {
        Prepared p = prepare("chart_h3");
        // the first request held at its first combination until the change is made: the change comes mid-run on any machine
        SafePoints.Hold held = heldAt("cnmv.combination", p.structure.getName());
        Run r = startCnmvHeld(p, held);
        trigger(r, () -> {
            NetworkFixture.nma.addModeInActiveCombinationOrCreate(p.structure,
                    Collections.singletonList(NetworkFixture.mode(p.result, 13)));
        });
        held.release();
        r.watch();
        waitForCharts();
        ownLabelsOrNone(p, true, p.tunnel, CNMV_AMPLITUDE, p.combined, null);
        Map.Entry<cz.caver.nma.model.TunnelChartResult, ? extends IDataset<?>> kept = cachedEntry(p.structure, p.tunnel, true,
                CNMV_AMPLITUDE, p.combined);
        keptNotShown(p, "the combination changed");
        dialogOnce("Combination Changed During Computation",
                "The active mode combination of " + p.structure.getName() + " changed",
                "Computation was performed for modes: 7, 8, 9, 10, 11, 12",
                "Current active modes are: 7, 8, 9, 10, 11, 12, 13",
                "The current combination does not have computed data yet.");
        dialogLacks("Combination Changed During Computation", "Please wait for workspace loading", "remains displayed");
        afterKept("CNMV", null);
        // back to modes 7 to 12, and the window's Compute: the kept chart shown at once, its columns the structure's
        NetworkFixture.nma.removeActiveCombination(p.structure, true);
        List<NMA> six = new ArrayList<>();
        for (int m = 7; m <= 12; m++) {
            six.add(NetworkFixture.mode(p.result, m));
        }
        NetworkFixture.nma.addModeInActiveCombinationOrCreate(p.structure, six);
        waitForCharts();
        backShowsTheKeptChart("CNMV, back to modes 7 to 12: ", p, true, CNMV_AMPLITUDE, kept);
        quiet();
        finish("h3 CNMV, combination changed", r);
    }

    /**
     * The window's Compute once the earlier selection is chosen again: the chart the request kept shown at once, with no
     * new computation (no worker at the first safe point within 5 s), and, for CNMV, the kept chart's own columns the
     * structure's.
     */
    private void backShowsTheKeptChart(String what, Prepared p, boolean combined, float amplitude,
            Map.Entry<cz.caver.nma.model.TunnelChartResult, ? extends IDataset<?>> kept) throws Exception {
        SafePoints.Hold again = heldAt(combined ? "cnmv.combination" : "snmv.mode", p.structure.getName());
        Promise<?> back = combined ? cnmv(p, p.tunnel) : snmv(p, p.tunnel, amplitude);
        boolean computed = again.awaitReached(5);
        again.release();
        settle(back);
        waitForCharts();
        Shown s = shown(p.structure, combined);
        check(what + "no new computation", !computed);
        check(what + "the kept chart shown: " + s,
                kept != null && s != null && fingerprint(s.items).equals(fingerprint(itemsOf(kept.getValue()))));
        if (combined && kept != null) {
            Set<NMACombination> own = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
            for (NMADataItem i : itemsOf(kept.getValue())) {
                if (i.getModeCombination() != null) {
                    own.add(i.getModeCombination());
                }
            }
            List<NMACombination> columns = cz.caver.nma.NMAController.getNMACombinationListByStruct(p.structure);
            boolean same = columns != null && columns.size() == own.size();
            for (NMACombination c : columns == null ? Collections.<NMACombination>emptyList() : columns) {
                same &= own.contains(c);
            }
            check(what + "the structure's column list is the kept chart's ("
                    + (columns == null ? "none" : columns.size() + " columns") + ", the chart's " + own.size() + ")", same);
        }
    }

    /**
     * The rule (apply 245) for a CNMV whose selection changed mid-run: no chart of the structure shown, its request's cache
     * entry (T1, its modes) holding its chart with its labels, and the structure's column list not set from it.
     */
    private void keptNotShown(Prepared p, String change) throws Exception {
        Shown s = shown(p.structure, true);
        check("no chart of the structure shown once " + change + ": " + s, s == null);
        Map.Entry<cz.caver.nma.model.TunnelChartResult, ? extends IDataset<?>> kept = cachedEntry(p.structure, p.tunnel, true,
                CNMV_AMPLITUDE, p.combined);
        check("the request's cache entry holds its chart with its labels ("
                + (kept == null ? "no entry" : kept.getValue().getDataItems().size() + " items") + ")",
                kept != null && new Shown(itemsOf(kept.getValue())).labelsAre(p.tunnel, scaled(CNMV_AMPLITUDE, p.combined.size()), p.combined));
        List<NMACombination> columns = cz.caver.nma.NMAController.getNMACombinationListByStruct(p.structure);
        check("the structure's column list not set from it (" + (columns == null ? "none" : columns.size() + " columns") + ")",
                columns == null || columns.isEmpty());
    }

    /**
     * CNMV for tunnel T1; T2 made active mid-run: the chart is not shown, it is kept in the cache under its request's key
     * with T1's labels, the structure's column list is not set from it, and one dialog names the tunnels.
     */
    @Test
    public void h4CnmvTunnelChanged() throws Exception {
        Prepared p = prepare("chart_h4");
        Tunnel second = secondTunnel(p);
        // the first request held at its first combination until the change is made: the change comes mid-run on any machine
        SafePoints.Hold held = heldAt("cnmv.combination", p.structure.getName());
        Run r = startCnmvHeld(p, held);
        trigger(r, () -> {
            NetworkFixture.nma.setActiveTunnel(second, true);
        });
        held.release();
        r.watch();
        waitForCharts();
        ownLabelsOrNone(p, true, p.tunnel, CNMV_AMPLITUDE, p.combined, second);
        keptNotShown(p, "T2 is active");
        dialogOnce("Tunnel Changed During Computation", "The active tunnel of " + p.structure.getName() + " changed",
                "Combined Normal Mode Visualization",
                "Computation was performed for tunnel: " + p.tunnel.getName(), "Current active tunnel is: " + second.getName(),
                "The current tunnel does not have computed data yet.");
        dialogLacks("Tunnel Changed During Computation", "Please wait for workspace loading", "remains displayed");
        afterKept("CNMV", null);
        // the window's Compute after the dialog: the current tunnel's chart computed and shown
        settle(cnmv(p, second));
        waitForCharts();
        Shown again = shown(p.structure, true);
        check("Compute after the dialog shows T2's chart: " + again,
                again != null && again.labelsAre(second, scaled(CNMV_AMPLITUDE, p.combined.size()), p.combined));
        quiet();
        finish("h4 CNMV, tunnel changed", r);
    }

    /**
     * The cache kept (R103): after the tunnel changed mid-run, going back to the earlier tunnel and asking for the chart
     * again shows the chart the request kept, with no new computation; for SNMV, then CNMV, on one structure.
     */
    @Test
    public void h5BackToTheEarlierTunnelShowsTheKeptChart() throws Exception {
        Prepared p = prepare("chart_h5");
        Tunnel second = secondTunnel(p);
        Run r = null;
        for (boolean combined : new boolean[]{false, true}) {
            String what = combined ? "CNMV: " : "SNMV: ";
            String point = combined ? "cnmv.combination" : "snmv.mode";
            float amplitude = combined ? CNMV_AMPLITUDE : SNMV_AMPLITUDE;
            SafePoints.Hold held = heldAt(point, p.structure.getName());
            if (combined) {
                r = startCnmvHeld(p, held);
            } else {
                r = startSnmv(p);
                assertTrue("the first SNMV reached a mode", held.awaitReached(300));
            }
            trigger(r, () -> NetworkFixture.nma.setActiveTunnel(second, true));
            held.release();
            r.watch();
            waitForCharts();
            Map.Entry<cz.caver.nma.model.TunnelChartResult, ? extends IDataset<?>> kept = cachedEntry(p.structure, p.tunnel,
                    combined, amplitude, combined ? p.combined : null);
            check(what + "the request's chart kept in the cache (" + (kept == null ? "no entry" : kept.getValue().getDataItems().size() + " items") + ")",
                    kept != null);
            // back to T1, and the window's Compute again
            NetworkFixture.nma.setActiveTunnel(p.tunnel, true);
            waitForCharts();
            SafePoints.Hold again = heldAt(point, p.structure.getName());
            Promise<?> back = combined ? cnmv(p, p.tunnel) : snmv(p, p.tunnel, amplitude);
            boolean computed = again.awaitReached(5);
            again.release();
            settle(back);
            waitForCharts();
            Shown s = shown(p.structure, combined);
            check(what + "no new computation after going back", !computed);
            check(what + "the kept chart shown after going back: " + s,
                    kept != null && s != null && fingerprint(s.items).equals(fingerprint(itemsOf(kept.getValue()))));
            if (combined && kept != null) {
                // its columns are the structure's again: the chart's own column objects, each once
                Set<NMACombination> own = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
                for (NMADataItem i : itemsOf(kept.getValue())) {
                    if (i.getModeCombination() != null) {
                        own.add(i.getModeCombination());
                    }
                }
                List<NMACombination> columns = cz.caver.nma.NMAController.getNMACombinationListByStruct(p.structure);
                boolean same = columns != null && columns.size() == own.size();
                for (NMACombination c : columns == null ? Collections.<NMACombination>emptyList() : columns) {
                    same &= own.contains(c);
                }
                check(what + "the structure's column list is the kept chart's after going back ("
                        + (columns == null ? "none" : columns.size() + " columns") + ", the chart's " + own.size() + ")", same);
            }
        }
        quiet();
        finish("h5 back to the earlier tunnel, SNMV and CNMV", r);
    }

    /**
     * An earlier chart still shown: the structure's chart for T2 on screen, then a request for T1, and T2 made active
     * again mid-run; for SNMV, then CNMV. The kept chart's end leaves the window as a shown chart's end does: T2's chart
     * still shown, the SNMV cursors on and no "Rendering" text, no chart bar open; the dialog says the current tunnel's
     * chart remains displayed; the window's Compute then shows T2's chart.
     */
    @Test
    public void h6EarlierChartStillShownAfterAKeptChart() throws Exception {
        Prepared p = prepare("chart_h6");
        Tunnel second = secondTunnel(p);
        WatchedSnmvPanel panel = showSnmvWindow();
        Run r = null;
        for (boolean combined : new boolean[]{false, true}) {
            String what = combined ? "CNMV" : "SNMV";
            float amplitude = combined ? CNMV_AMPLITUDE : SNMV_AMPLITUDE;
            Set<Integer> modes = combined ? p.combined : null;
            float itemAmplitude = combined ? scaled(amplitude, p.combined.size()) : amplitude;
            // T2's chart computed and shown
            NetworkFixture.nma.setActiveTunnel(second, true);
            waitForCharts();
            settle(combined ? cnmv(p, second) : snmv(p, second, amplitude));
            waitForCharts();
            Shown before = shown(p.structure, combined);
            check(what + ": T2's chart shown first: " + before, before != null && before.labelsAre(second, itemAmplitude, modes));
            // T1 made active, its request, and T2 made active again mid-run
            NetworkFixture.nma.setActiveTunnel(p.tunnel, true);
            waitForCharts();
            DIALOGS.clear();
            SafePoints.Hold held = heldAt(combined ? "cnmv.combination" : "snmv.mode", p.structure.getName());
            if (combined) {
                r = startCnmvHeld(p, held);
            } else {
                r = startSnmv(p);
                assertTrue("the SNMV for T1 reached a mode", held.awaitReached(300));
            }
            trigger(r, () -> NetworkFixture.nma.setActiveTunnel(second, true));
            held.release();
            r.watch();
            waitForCharts();
            Shown after = shown(p.structure, combined);
            check(what + ": T2's chart still shown after the kept chart: " + after,
                    after != null && after.labelsAre(second, itemAmplitude, modes));
            dialogOnce("Tunnel Changed During Computation", "The active tunnel of " + p.structure.getName() + " changed",
                    "Computation was performed for tunnel: " + p.tunnel.getName(), "Current active tunnel is: " + second.getName(),
                    "The current tunnel's chart remains displayed.");
            dialogLacks("Tunnel Changed During Computation", "Please wait for workspace loading", "does not have computed data yet");
            afterKept(what, combined ? null : panel);
            // the window's Compute after the dialog: T2's chart, from the cache, shown
            settle(combined ? cnmv(p, second) : snmv(p, second, amplitude));
            waitForCharts();
            Shown again = shown(p.structure, combined);
            check(what + ": Compute after the dialog shows T2's chart: " + again,
                    again != null && again.labelsAre(second, itemAmplitude, modes));
        }
        quiet();
        finish("h6 an earlier chart still shown, SNMV and CNMV", r);
    }

    /**
     * Another structure's chart on screen when a kept chart's dialog opens: SNMV for one structure, its tunnel changed
     * mid-run and then the other structure selected, its chart shown. The dialog names the structure of the kept chart and
     * says nothing of the chart on screen.
     */
    @Test
    public void h7AnotherStructuresChartOnScreen() throws Exception {
        Prepared other = prepare("chart_h7_other");
        settle(snmv(other, other.tunnel, SNMV_AMPLITUDE));
        waitForCharts();
        IDataset<?> otherChart = NetworkFixture.nma.getDataset(NMADataType.NMA);
        check("the other structure's chart shown first", shown(other.structure, false) != null);
        Prepared p = prepare("chart_h7");
        Tunnel second = secondTunnel(p);
        WatchedSnmvPanel panel = showSnmvWindow();
        SafePoints.Hold held = heldAt("snmv.mode", p.structure.getName());
        Run r = startSnmv(p);
        assertTrue("the SNMV reached a mode", held.awaitReached(300));
        trigger(r, () -> {
            NetworkFixture.nma.setActiveTunnel(second, true);
            // the other structure selected, its chart on screen
            RoundTrip.structures.setActiveStructure(other.structure);
            SwingUtilities.invokeAndWait(() -> NetworkFixture.nma.setDataset(NMADataType.NMA, otherChart));
        });
        held.release();
        r.watch();
        waitForCharts();
        check("the other structure's chart on screen when the dialog opens", shown(other.structure, false) != null);
        dialogOnce("Tunnel Changed During Computation", "The active tunnel of " + p.structure.getName() + " changed",
                "Computation was performed for tunnel: " + p.tunnel.getName(), "Current active tunnel is: " + second.getName());
        dialogLacks("Tunnel Changed During Computation", "remains displayed", "does not have computed data yet",
                "Please wait for workspace loading");
        afterKept("SNMV", panel);
        quiet();
        finish("h7 another structure's chart on screen", r);
    }

    /**
     * The three dialogs' texts, from the controller's text builder: each names the structure; the waiting sentence only
     * while a workspace load runs; the last line speaks of the structure's own chart, or of no chart, and says nothing
     * of another structure's chart.
     */
    @Test
    public void h8KeptChartDialogTexts() throws Exception {
        Method text = cz.caver.nma.NMAController.class.getDeclaredMethod("selectionChangedText", String.class, String.class,
                String.class, String.class, String.class, String.class, boolean.class);
        text.setAccessible(true);
        String wait = "Please wait for workspace loading to complete";
        for (String what : new String[]{"tunnel", "combination"}) {
            String own = what.equals("tunnel") ? "The current tunnel's chart remains displayed."
                    : "The current combination's chart remains displayed.";
            String none = what.equals("tunnel") ? "The current tunnel does not have computed data yet."
                    : "The current combination does not have computed data yet.";
            String other = what.equals("tunnel") ? "The chart of tunnel 'c' remains displayed." : "The chart of modes c remains displayed.";
            String first = what.equals("tunnel") ? "The active tunnel of outp changed during the Single Normal Mode"
                    : "The active mode combination of outp changed during the Single Normal Mode";
            for (boolean loading : new boolean[]{false, true}) {
                // on screen: the structure's chart of the current selection ("b"), of another one ("c"), no chart, another
                // structure's chart ("")
                for (String shownFor : new String[]{"b", "c", null, ""}) {
                    String t = (String) text.invoke(null, what, "Single Normal Mode Visualization", "outp", "a", "b",
                            shownFor, loading);
                    String c = what + ", " + (loading ? "a load running" : "no load") + ", "
                            + (shownFor == null ? "no chart" : shownFor.isEmpty() ? "another structure's chart"
                                    : shownFor.equals("b") ? "its current chart" : "its chart of another selection") + ": ";
                    check(c + "names the structure", t.contains(first));
                    boolean last = shownFor == null ? t.contains(none) && !t.contains(own) && !t.contains(other)
                            : shownFor.isEmpty() ? !t.contains(own) && !t.contains(none) && !t.contains(other)
                            : shownFor.equals("b") ? t.contains(own) && !t.contains(none) && !t.contains(other)
                            : t.contains(other) && !t.contains(own) && !t.contains(none);
                    check(c + "the last line", last);
                    check(c + "the waiting sentence only while a load runs and the current selection's chart is not shown",
                            t.contains(wait) == (loading && !"b".equals(shownFor)));
                }
            }
        }
        finish("h8 the dialogs' texts", null);
    }

    /**
     * The structure's own chart of other modes on screen at a combination's kept chart (review F4): CNMV for modes 7 to 11
     * shown, then a request for 7 to 12 and mode 13 added mid-run. The chart on screen is not the current combination's:
     * it stays, and the dialog names its modes and does not call it the current combination's.
     */
    @Test
    public void h9OtherModesChartOnScreenAtACombinationChange() throws Exception {
        Prepared p = prepare("chart_h9");
        NetworkFixture.nma.removeActiveCombination(p.structure, true);
        List<NMA> five = new ArrayList<>();
        for (int m = 7; m <= 11; m++) {
            five.add(NetworkFixture.mode(p.result, m));
        }
        NetworkFixture.nma.addModeInActiveCombinationOrCreate(p.structure, five);
        settle(cnmv(p, p.tunnel));
        waitForCharts();
        Shown before = shown(p.structure, true);
        check("the chart of modes 7 to 11 shown first: " + before,
                before != null && before.labelsAre(p.tunnel, scaled(CNMV_AMPLITUDE, five.size()), numbers(five)));
        // mode 12 added: the request for 7 to 12; mode 13 added mid-run
        NetworkFixture.nma.addModeInActiveCombinationOrCreate(p.structure, Collections.singletonList(NetworkFixture.mode(p.result, 12)));
        waitForCharts();
        DIALOGS.clear();
        SafePoints.Hold held = heldAt("cnmv.combination", p.structure.getName());
        Run r = startCnmvHeld(p, held);
        trigger(r, () -> NetworkFixture.nma.addModeInActiveCombinationOrCreate(p.structure,
                Collections.singletonList(NetworkFixture.mode(p.result, 13))));
        held.release();
        r.watch();
        waitForCharts();
        Shown after = shown(p.structure, true);
        check("the chart of modes 7 to 11 still on screen: " + after,
                after != null && after.labelsAre(p.tunnel, scaled(CNMV_AMPLITUDE, five.size()), numbers(five)));
        dialogOnce("Combination Changed During Computation",
                "The active mode combination of " + p.structure.getName() + " changed",
                "Computation was performed for modes: 7, 8, 9, 10, 11, 12",
                "Current active modes are: 7, 8, 9, 10, 11, 12, 13",
                "The chart of modes 7, 8, 9, 10, 11 remains displayed.");
        dialogLacks("Combination Changed During Computation", "The current combination's chart remains displayed.",
                "does not have computed data yet", "Please wait for workspace loading");
        afterKept("CNMV", null);
        quiet();
        finish("h9 another combination's chart on screen", r);
    }

    /**
     * The modes changed mid-run (apply 247's probe): SNMV on 1T3R's [A, B] modes; chain A chosen alone mid-run and Compute
     * Modes, which takes chain A's kept modes from the memoization cache. The chart is not shown, it is kept under its
     * request's key (chains A and B) with its labels, one dialog says the modes changed; back to [A, B] (Compute Modes takes
     * them from the cache) and the window's Compute shows the kept chart with no new computation.
     */
    @Test
    public void h10SnmvModesChangedToKeptModes() throws Exception {
        Prepared p = prepareKeptChains("chart_h10");
        WatchedSnmvPanel panel = showSnmvWindow();
        SafePoints.Hold held = heldAt("snmv.mode", p.structure.getName());
        Run r = startSnmv(p);
        assertTrue("the SNMV reached a mode", held.awaitReached(300));
        trigger(r, () -> chainAAgain(p));
        held.release();
        r.watch();
        waitForCharts();
        modesKeptNotShown(p, false, SNMV_AMPLITUDE, null);
        dialogIs("Modes Changed During Computation", modesText(p, "Single Normal Mode Visualization", null,
                "The current modes do not have computed data yet."));
        afterKept("SNMV", panel);
        Map.Entry<cz.caver.nma.model.TunnelChartResult, ? extends IDataset<?>> kept = cachedEntry(p.structure, p.tunnel, false,
                SNMV_AMPLITUDE, null);
        backToBothChains(p);
        backShowsTheKeptChart("SNMV, back to the [A, B] modes: ", p, false, SNMV_AMPLITUDE, kept);
        quiet();
        permits("after");
        finish("h10 SNMV, the kept modes of other chains taken mid-run", r);
    }

    /** The same for CNMV: its chart kept, not shown, its columns not set, the dialog; back to [A, B], Compute shows it. */
    @Test
    public void h11CnmvModesChangedToKeptModes() throws Exception {
        Prepared p = prepareKeptChains("chart_h11");
        SafePoints.Hold held = heldAt("cnmv.combination", p.structure.getName());
        Run r = startCnmvHeld(p, held);
        trigger(r, () -> chainAAgain(p));
        held.release();
        r.watch();
        waitForCharts();
        modesKeptNotShown(p, true, CNMV_AMPLITUDE, p.combined);
        dialogIs("Modes Changed During Computation", modesText(p, "Combined Normal Mode Visualization",
                "7, 8, 9, 10, 11, 12", "The current modes do not have computed data yet."));
        afterKept("CNMV", null);
        Map.Entry<cz.caver.nma.model.TunnelChartResult, ? extends IDataset<?>> kept = cachedEntry(p.structure, p.tunnel, true,
                CNMV_AMPLITUDE, p.combined);
        backToBothChains(p);
        // the chain switch left no combination (as the application does): modes 7 to 12 chosen again, as the dialog says
        NetworkFixture.nma.removeActiveCombination(p.structure, true);
        List<NMA> six = new ArrayList<>();
        for (int m = 7; m <= 12; m++) {
            six.add(NetworkFixture.mode(p.result, m));
        }
        NetworkFixture.nma.addModeInActiveCombinationOrCreate(p.structure, six);
        waitForCharts();
        backShowsTheKeptChart("CNMV, back to the [A, B] modes: ", p, true, CNMV_AMPLITUDE, kept);
        quiet();
        finish("h11 CNMV, the kept modes of other chains taken mid-run", r);
    }

    /**
     * An SNMV that ends after another structure was selected (apply 246's review, F1): its chart is cached under its key
     * and its key done, not shown, and no dialog opens; the other structure's chart stays on screen with its own text and
     * cursors; back to the structure, the window's Compute shows the kept chart with no computation.
     */
    @Test
    public void h12SnmvEndsAfterAnotherStructureSelected() throws Exception {
        Prepared other = prepare("chart_h12_other");
        settle(snmv(other, other.tunnel, SNMV_AMPLITUDE));
        waitForCharts();
        IDataset<?> otherChart = NetworkFixture.nma.getDataset(NMADataType.NMA);
        check("the other structure's chart shown first", shown(other.structure, false) != null);
        Prepared p = prepare("chart_h12");
        WatchedSnmvPanel panel = showSnmvWindow();
        SafePoints.Hold held = heldAt("snmv.mode", p.structure.getName());
        Run r = startSnmv(p);
        assertTrue("the SNMV reached a mode", held.awaitReached(300));
        trigger(r, () -> {
            // the other structure selected, its chart on screen
            RoundTrip.structures.setActiveStructure(other.structure);
            SwingUtilities.invokeAndWait(() -> NetworkFixture.nma.setDataset(NMADataType.NMA, otherChart));
        });
        held.release();
        r.watch();
        waitForCharts();
        check("the other structure's chart still on screen, the same", NetworkFixture.nma.getDataset(NMADataType.NMA) == otherChart);
        check("no chart of the structure shown", shown(p.structure, false) == null);
        Map.Entry<cz.caver.nma.model.TunnelChartResult, ? extends IDataset<?>> kept = cachedEntry(p.structure, p.tunnel, false,
                SNMV_AMPLITUDE, null);
        check("its chart cached under its key with its labels (" + (kept == null ? "no entry" : kept.getValue().getDataItems().size() + " items") + ")",
                kept != null && new Shown(itemsOf(kept.getValue())).labelsAre(p.tunnel, SNMV_AMPLITUDE, null));
        String st = state(p.structure, false, SNMV_AMPLITUDE);
        check("its key done (" + st + ")", "COMPLETED".equals(st));
        noDialog();
        afterKept("SNMV", panel);
        // back to the structure, and the window's Compute
        RoundTrip.structures.setActiveStructure(p.structure);
        waitForCharts();
        backShowsTheKeptChart("SNMV, back to the structure: ", p, false, SNMV_AMPLITUDE, kept);
        quiet();
        permits("after");
        finish("h12 SNMV ends after another structure was selected", r);
    }

    /**
     * The modes dialog's texts, from the controller's text builder: each names the structure and the way back (for CNMV
     * the request's modes chosen again too); the last line speaks of the structure's own chart, the current modes' or
     * other modes', or of no chart, and says nothing of another structure's chart; the waiting sentence only while a
     * workspace load runs and the current modes' chart is not shown.
     */
    @Test
    public void h13ModesChangedDialogTexts() throws Exception {
        Method text = cz.caver.nma.NMAController.class.getDeclaredMethod("modesChangedText", String.class, String.class,
                String.class, String.class, String.class, String.class, boolean.class);
        text.setAccessible(true);
        String wait = "Please wait for workspace loading to complete";
        String own = "The current modes' chart remains displayed.";
        String none = "The current modes do not have computed data yet.";
        String other = "The chart of the modes of chains c remains displayed.";
        for (String modes : new String[]{null, "7, 8"}) {
            for (boolean loading : new boolean[]{false, true}) {
                // on screen: the structure's chart of the current modes ("b"), of other modes ("c"), no chart, another
                // structure's chart ("")
                for (String shownFor : new String[]{"b", "c", null, ""}) {
                    String t = (String) text.invoke(null, "Single Normal Mode Visualization", "outp", "a", "b", modes,
                            shownFor, loading);
                    String c = (modes == null ? "SNMV" : "CNMV") + ", " + (loading ? "a load running" : "no load") + ", "
                            + (shownFor == null ? "no chart" : shownFor.isEmpty() ? "another structure's chart"
                                    : shownFor.equals("b") ? "its current modes' chart" : "its chart of other modes") + ": ";
                    check(c + "names the structure", t.startsWith("The normal modes of outp changed during the Single Normal Mode"));
                    check(c + "the way back", t.contains("\n  • Select chains a and compute the normal modes again")
                            && t.contains("Select modes 7, 8 again") == (modes != null));
                    boolean last = shownFor == null ? t.contains(none) && !t.contains(own) && !t.contains(other)
                            : shownFor.isEmpty() ? !t.contains(own) && !t.contains(none) && !t.contains(other)
                            : shownFor.equals("b") ? t.contains(own) && !t.contains(none) && !t.contains(other)
                            : t.contains(other) && !t.contains(own) && !t.contains(none);
                    check(c + "the last line", last);
                    check(c + "the waiting sentence only while a load runs and the current modes' chart is not shown",
                            t.contains(wait) == (loading && !"b".equals(shownFor)));
                }
            }
        }
        finish("h13 the modes dialog's texts", null);
    }

    /**
     * New modes published and not yet followed (apply 248's review, finding 2: computeNormalModesAsync's end puts the
     * latest modes before followNewModes stops the structure's work): an SNMV on 1T3R's [A, B] modes reaching its display
     * step then. Modes that are no kept chain set's are followNewModes' to stop and drop: the chart is shown as before
     * this round, and no modes dialog opens.
     */
    @Test
    public void h14SnmvFreshModesNotYetFollowed() throws Exception {
        Prepared p = prepareKeptChains("chart_h14");
        SafePoints.Hold held = heldAt("snmv.mode", p.structure.getName());
        Run r = startSnmv(p);
        assertTrue("the SNMV reached a mode", held.awaitReached(300));
        NMAResult[] fresh = new NMAResult[1];
        trigger(r, () -> {
            // chain A's modes computed again and put as the latest, as that end does before followNewModes
            ChainChoiceUnchangedTest.boxes(p.structure, 0);
            fresh[0] = NetworkFixture.nma.compNormalModes(p.structure);
            NetworkFixture.latest().put(p.structure, fresh[0]);
        });
        held.release();
        r.watch();
        waitForCharts();
        check("the fresh modes are new objects, of chain A alone", fresh[0] != null && fresh[0] != p.keptA && fresh[0] != p.result
                && fresh[0].getNMAs().getNMAList().size() == p.keptA.getNMAs().getNMAList().size());
        Shown s = shown(p.structure, false);
        check("the request's chart shown as before (followNewModes' to stop): " + s,
                s != null && s.labelsAre(p.tunnel, SNMV_AMPLITUDE, null));
        noDialog();
        quiet();
        permits("after");
        finish("h14 SNMV, fresh modes not yet followed", r);
    }

    /**
     * The tunnel and the modes both changed mid-run (apply 248's review, finding 3): SNMV on [A, B] for the site tunnel; a
     * second tunnel made active and chain A's kept modes taken. The chart is kept under its request's key (the site
     * tunnel, chains A and B), and the one dialog is the modes dialog, as CNMV's: the chains come first.
     */
    @Test
    public void h15SnmvTunnelAndModesChanged() throws Exception {
        Prepared p = prepareKeptChains("chart_h15");
        List<Vector4f> spheres = new ArrayList<>();
        for (Vector4f v : p.tunnel.getTunnelSnapshotById(0).getSpheres().subList(0, 5)) {
            spheres.add(new Vector4f(v));
        }
        Tunnel second = NetworkFixture.tunnel(p.structure, "tun_1t3r_second", spheres);
        second.setTunnelResult(p.tunnel.getTunnelResult());
        SafePoints.Hold held = heldAt("snmv.mode", p.structure.getName());
        Run r = startSnmv(p);
        assertTrue("the SNMV reached a mode", held.awaitReached(300));
        trigger(r, () -> {
            NetworkFixture.nma.setActiveTunnel(second, true);
            chainAAgain(p);
        });
        held.release();
        r.watch();
        waitForCharts();
        modesKeptNotShown(p, false, SNMV_AMPLITUDE, null);
        dialogIs("Modes Changed During Computation", modesText(p, "Single Normal Mode Visualization", null,
                "The current modes do not have computed data yet."));
        int tunnelDialogs = 0;
        for (String d : DIALOGS) {
            tunnelDialogs += d.startsWith("Tunnel Changed During Computation") ? 1 : 0;
        }
        check("no tunnel dialog (" + tunnelDialogs + ")", tunnelDialogs == 0);
        quiet();
        permits("after");
        finish("h15 SNMV, the tunnel and the modes changed", r);
    }

    // ---------------------------------------------------------------- v, a kept chart's values against a clean one's

    /**
     * A chart's numbers, bit for bit: per item the fingerprint's (its mode or column, signs, sphere, amplitude, its three
     * sphere maps), its four keyed maps (overlap, radius, radius change, fluctuation), its four direct values and its
     * overlap total (and whether it has one); sorted, digested, the item count first.
     */
    static String values(List<NMADataItem> items) {
        List<String> rows = new ArrayList<>();
        for (NMADataItem i : items) {
            StringBuilder b = new StringBuilder(fingerprint(Collections.singletonList(i)));
            for (Map<String, Double> m : Arrays.asList(i.getSphereOStringMap(), i.getSphereRStringMap(), i.getSphereDStringMap(),
                    i.getSphereFStringMap())) {
                List<String> e = new ArrayList<>();
                if (m != null) {
                    for (Map.Entry<String, Double> x : m.entrySet()) {
                        e.add(x.getKey() + "=" + (x.getValue() == null ? "null" : Long.toHexString(Double.doubleToLongBits(x.getValue()))));
                    }
                }
                Collections.sort(e);
                b.append('|').append(e);
            }
            for (double v : new double[]{i.getDirectOverlap(), i.getDirectRadius(), i.getDirectRadiusChange(), i.getDirectFluctuation(),
                i.getSphereOverlapTotal()}) {
                b.append('|').append(Long.toHexString(Double.doubleToLongBits(v)));
            }
            b.append('|').append(i.hasOverlapTotal());
            rows.add(b.toString());
        }
        return rows.size() + " " + sha16(String.join("\n", sorted(rows)));
    }

    private static List<String> sorted(List<String> rows) {
        List<String> s = new ArrayList<>(rows);
        Collections.sort(s);
        return s;
    }

    /** The first 16 hex digits of the text's SHA-256. */
    private static String sha16(String text) {
        try {
            StringBuilder h = new StringBuilder();
            for (byte x : MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8))) {
                h.append(String.format("%02x", x));
            }
            return h.substring(0, 16);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** The items holding a fluctuation other than 0 (keyed or direct). */
    static int withFluctuation(List<NMADataItem> items) {
        int n = 0;
        for (NMADataItem i : items) {
            boolean f = i.getDirectFluctuation() != 0d;
            for (Double v : i.getSphereFStringMap() == null ? Collections.<Double>emptyList() : i.getSphereFStringMap().values()) {
                f |= v != null && v != 0d;
            }
            n += f ? 1 : 0;
        }
        return n;
    }

    /**
     * The maps a chart's worker writes before its display step that the chart reads, for the structure and its request's
     * tunnel: the tunnel's atom positions (posInitTunnelMapByTunnel, written once per tunnel) and each of the tunnel's
     * spheres' residues (the structure's sphere-residue map, written at each mode's step); digested by chain, residue, atom
     * and coordinates, so that two structures opened from one file compare.
     */
    @SuppressWarnings("unchecked")
    static String workerMaps(Structure s, Tunnel t) throws Exception {
        List<String> rows = new ArrayList<>();
        Map<Tunnel, Map<com.caversoft.structure.primary.Atom, javax.vecmath.Vector3f>> byTunnel
                = (Map<Tunnel, Map<com.caversoft.structure.primary.Atom, javax.vecmath.Vector3f>>) field(NetworkFixture.nma, "posInitTunnelMapByTunnel");
        Map<com.caversoft.structure.primary.Atom, javax.vecmath.Vector3f> positions = byTunnel.get(t);
        for (Map.Entry<com.caversoft.structure.primary.Atom, javax.vecmath.Vector3f> e
                : positions == null ? Collections.<com.caversoft.structure.primary.Atom, javax.vecmath.Vector3f>emptyMap().entrySet() : positions.entrySet()) {
            com.caversoft.structure.primary.Atom a = e.getKey();
            rows.add("P|" + a.getResidue().getChain().getIdentifier() + "|" + a.getResidue().getSequenceNumber() + "|" + a.getName()
                    + "|" + bits(new Vector4f(e.getValue().x, e.getValue().y, e.getValue().z, 0f)));
        }
        Map<Vector4f, Set<com.caversoft.structure.primary.Residue>> residues = NetworkFixture.nma.getSphereResidueMap(s);
        for (Vector4f sphere : t.getTunnelSnapshotById(0).getSpheres()) {
            List<String> r = new ArrayList<>();
            for (com.caversoft.structure.primary.Residue res : residues == null || residues.get(sphere) == null
                    ? Collections.<com.caversoft.structure.primary.Residue>emptySet() : residues.get(sphere)) {
                r.add(res.getChain().getIdentifier() + res.getSequenceNumber());
            }
            Collections.sort(r);
            rows.add("S|" + bits(sphere) + "|" + r);
        }
        return rows.size() + " " + sha16(String.join("\n", sorted(rows)));
    }

    /** The structure's one chart in the cache for the tunnel at the amplitude (and the modes, CNMV): its items. */
    private static List<NMADataItem> keptItems(Structure s, Tunnel t, boolean combined, float amplitude, Set<Integer> modes) throws Exception {
        Map.Entry<cz.caver.nma.model.TunnelChartResult, ? extends IDataset<?>> e = cachedEntry(s, t, combined, amplitude, modes);
        return e == null ? Collections.<NMADataItem>emptyList() : itemsOf(e.getValue());
    }

    /** The value checks: the kept chart's and the served chart's numbers equal the clean chart's, and the worker's maps. */
    private void valuesEqual(String what, String clean, List<NMADataItem> kept, List<NMADataItem> served, String cleanMaps,
            String maps) {
        String k = values(kept);
        String s = values(served);
        check(what + ": the kept chart's numbers equal the clean chart's, F included (" + k + " against " + clean + ", F in "
                + withFluctuation(kept) + " of " + kept.size() + " items)", !kept.isEmpty() && clean.equals(k));
        check(what + ": the chart served from the cache equals the clean chart (" + s + ")", !served.isEmpty() && clean.equals(s));
        // served from the cache, not computed again: the kept chart's own items (apply 249's review, F6)
        Set<NMADataItem> keptOwn = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        keptOwn.addAll(kept);
        check(what + ": the chart served is the kept chart's own items", !served.isEmpty() && keptOwn.containsAll(served));
        check(what + ": the worker's maps equal the clean run's (" + maps + " against " + cleanMaps + ")", cleanMaps.equals(maps));
    }

    /**
     * Values, the modes path, SNMV (1T3R, the window's fluctuation half): a clean [A, B] chart on one structure; on
     * another, the same request with chain A's kept modes and fluctuations taken back mid-run, then [A, B] taken back and
     * the chart served from the cache: its numbers, the F values included, equal the clean chart's, bit for bit.
     */
    @Test
    public void v1SnmvModesPathValues() throws Exception {
        Prepared ref = prepareKeptChains("chart_v1_ref", true);
        settle(snmv(ref, ref.tunnel, SNMV_AMPLITUDE));
        waitForCharts();
        List<NMADataItem> cleanItems = cached(ref.structure, false);
        String clean = values(cleanItems);
        String cleanMaps = workerMaps(ref.structure, ref.tunnel);
        check("the clean chart holds F values (" + withFluctuation(cleanItems) + " of " + cleanItems.size() + " items)",
                withFluctuation(cleanItems) > 0);
        Prepared p = prepareKeptChains("chart_v1", true);
        SafePoints.Hold held = heldAt("snmv.mode", p.structure.getName());
        Run r = startSnmv(p);
        assertTrue("the SNMV reached a mode", held.awaitReached(300));
        trigger(r, () -> chainAAgain(p, true));
        held.release();
        r.watch();
        waitForCharts();
        List<NMADataItem> kept = keptItems(p.structure, p.tunnel, false, SNMV_AMPLITUDE, null);
        String maps = workerMaps(p.structure, p.tunnel);
        backToBothChains(p, true);
        settle(snmv(p, p.tunnel, SNMV_AMPLITUDE));
        Shown s = shown(p.structure, false);
        valuesEqual("modes, SNMV", clean, kept, s == null ? Collections.<NMADataItem>emptyList() : s.items, cleanMaps, maps);
        quiet();
        finish("v1 SNMV values, the modes path", r);
    }

    /** Values, the modes path, CNMV: the same, its modes 7 to 12 chosen again before Compute. */
    @Test
    public void v2CnmvModesPathValues() throws Exception {
        Prepared ref = prepareKeptChains("chart_v2_ref", true);
        settle(cnmv(ref, ref.tunnel));
        waitForCharts();
        List<NMADataItem> cleanItems = cached(ref.structure, true);
        String clean = values(cleanItems);
        String cleanMaps = workerMaps(ref.structure, ref.tunnel);
        check("the clean chart holds F values (" + withFluctuation(cleanItems) + " of " + cleanItems.size() + " items)",
                withFluctuation(cleanItems) > 0);
        Prepared p = prepareKeptChains("chart_v2", true);
        SafePoints.Hold held = heldAt("cnmv.combination", p.structure.getName());
        Run r = startCnmvHeld(p, held);
        trigger(r, () -> chainAAgain(p, true));
        held.release();
        r.watch();
        waitForCharts();
        List<NMADataItem> kept = keptItems(p.structure, p.tunnel, true, CNMV_AMPLITUDE, p.combined);
        String maps = workerMaps(p.structure, p.tunnel);
        backToBothChains(p, true);
        NetworkFixture.nma.removeActiveCombination(p.structure, true);
        List<NMA> six = new ArrayList<>();
        for (int m = 7; m <= 12; m++) {
            six.add(NetworkFixture.mode(p.result, m));
        }
        NetworkFixture.nma.addModeInActiveCombinationOrCreate(p.structure, six);
        waitForCharts();
        settle(cnmv(p, p.tunnel));
        Shown s = shown(p.structure, true);
        valuesEqual("modes, CNMV", clean, kept, s == null ? Collections.<NMADataItem>emptyList() : s.items, cleanMaps, maps);
        quiet();
        finish("v2 CNMV values, the modes path", r);
    }

    /**
     * Values, the structure path, SNMV (outp): another structure's clean chart; this structure's same request ends after
     * that other structure was selected, is kept, and is served once the structure is selected again: equal to the clean.
     */
    @Test
    public void v3SnmvStructurePathValues() throws Exception {
        Prepared other = prepare("chart_v3_other");
        settle(snmv(other, other.tunnel, SNMV_AMPLITUDE));
        waitForCharts();
        List<NMADataItem> cleanItems = cached(other.structure, false);
        String clean = values(cleanItems);
        String cleanMaps = workerMaps(other.structure, other.tunnel);
        IDataset<?> otherChart = NetworkFixture.nma.getDataset(NMADataType.NMA);
        Prepared p = prepare("chart_v3");
        SafePoints.Hold held = heldAt("snmv.mode", p.structure.getName());
        Run r = startSnmv(p);
        assertTrue("the SNMV reached a mode", held.awaitReached(300));
        trigger(r, () -> {
            RoundTrip.structures.setActiveStructure(other.structure);
            SwingUtilities.invokeAndWait(() -> NetworkFixture.nma.setDataset(NMADataType.NMA, otherChart));
        });
        held.release();
        r.watch();
        waitForCharts();
        List<NMADataItem> kept = keptItems(p.structure, p.tunnel, false, SNMV_AMPLITUDE, null);
        String maps = workerMaps(p.structure, p.tunnel);
        RoundTrip.structures.setActiveStructure(p.structure);
        waitForCharts();
        settle(snmv(p, p.tunnel, SNMV_AMPLITUDE));
        Shown s = shown(p.structure, false);
        valuesEqual("structure, SNMV", clean, kept, s == null ? Collections.<NMADataItem>emptyList() : s.items, cleanMaps, maps);
        quiet();
        finish("v3 SNMV values, the structure path", r);
    }

    /** Values, the tunnel path, SNMV (outp): T2 made active mid-run, the T1 chart kept, then T1 again and served. */
    @Test
    public void v4SnmvTunnelPathValues() throws Exception {
        Prepared ref = prepare("chart_v4_ref");
        settle(snmv(ref, ref.tunnel, SNMV_AMPLITUDE));
        waitForCharts();
        String clean = values(cached(ref.structure, false));
        String cleanMaps = workerMaps(ref.structure, ref.tunnel);
        Prepared p = prepare("chart_v4");
        Tunnel second = secondTunnel(p);
        SafePoints.Hold held = heldAt("snmv.mode", p.structure.getName());
        Run r = startSnmv(p);
        assertTrue("the SNMV reached a mode", held.awaitReached(300));
        trigger(r, () -> NetworkFixture.nma.setActiveTunnel(second, true));
        held.release();
        r.watch();
        waitForCharts();
        List<NMADataItem> kept = keptItems(p.structure, p.tunnel, false, SNMV_AMPLITUDE, null);
        String maps = workerMaps(p.structure, p.tunnel);
        NetworkFixture.nma.setActiveTunnel(p.tunnel, true);
        waitForCharts();
        settle(snmv(p, p.tunnel, SNMV_AMPLITUDE));
        Shown s = shown(p.structure, false);
        valuesEqual("tunnel, SNMV", clean, kept, s == null ? Collections.<NMADataItem>emptyList() : s.items, cleanMaps, maps);
        quiet();
        finish("v4 SNMV values, the tunnel path", r);
    }

    /**
     * Values, the tunnel path, CNMV (outp): the same. Each structure first has T1's SNMV chart: made active again, a
     * tunnel whose CNMV chart is cached and SNMV chart is not repaints a null SNMV dataset on the screen's thread
     * (applyDatasetForTunnelContext, an older fault, listed).
     */
    @Test
    public void v5CnmvTunnelPathValues() throws Exception {
        Prepared ref = prepare("chart_v5_ref");
        settle(snmv(ref, ref.tunnel, SNMV_AMPLITUDE));
        settle(cnmv(ref, ref.tunnel));
        waitForCharts();
        String clean = values(cached(ref.structure, true));
        String cleanMaps = workerMaps(ref.structure, ref.tunnel);
        Prepared p = prepare("chart_v5");
        settle(snmv(p, p.tunnel, SNMV_AMPLITUDE));
        waitForCharts();
        Tunnel second = secondTunnel(p);
        SafePoints.Hold held = heldAt("cnmv.combination", p.structure.getName());
        Run r = startCnmvHeld(p, held);
        trigger(r, () -> NetworkFixture.nma.setActiveTunnel(second, true));
        held.release();
        r.watch();
        waitForCharts();
        List<NMADataItem> kept = keptItems(p.structure, p.tunnel, true, CNMV_AMPLITUDE, p.combined);
        String maps = workerMaps(p.structure, p.tunnel);
        NetworkFixture.nma.setActiveTunnel(p.tunnel, true);
        waitForCharts();
        settle(cnmv(p, p.tunnel));
        Shown s = shown(p.structure, true);
        valuesEqual("tunnel, CNMV", clean, kept, s == null ? Collections.<NMADataItem>emptyList() : s.items, cleanMaps, maps);
        quiet();
        finish("v5 CNMV values, the tunnel path", r);
    }

    /** Values, the combination path, CNMV (outp): mode 13 added mid-run, the 7 to 12 chart kept, then 7 to 12 again and served. */
    @Test
    public void v6CnmvCombinationPathValues() throws Exception {
        Prepared ref = prepare("chart_v6_ref");
        settle(cnmv(ref, ref.tunnel));
        waitForCharts();
        String clean = values(cached(ref.structure, true));
        String cleanMaps = workerMaps(ref.structure, ref.tunnel);
        Prepared p = prepare("chart_v6");
        SafePoints.Hold held = heldAt("cnmv.combination", p.structure.getName());
        Run r = startCnmvHeld(p, held);
        trigger(r, () -> NetworkFixture.nma.addModeInActiveCombinationOrCreate(p.structure,
                Collections.singletonList(NetworkFixture.mode(p.result, 13))));
        held.release();
        r.watch();
        waitForCharts();
        List<NMADataItem> kept = keptItems(p.structure, p.tunnel, true, CNMV_AMPLITUDE, p.combined);
        String maps = workerMaps(p.structure, p.tunnel);
        NetworkFixture.nma.removeActiveCombination(p.structure, true);
        List<NMA> six = new ArrayList<>();
        for (int m = 7; m <= 12; m++) {
            six.add(NetworkFixture.mode(p.result, m));
        }
        NetworkFixture.nma.addModeInActiveCombinationOrCreate(p.structure, six);
        waitForCharts();
        settle(cnmv(p, p.tunnel));
        Shown s = shown(p.structure, true);
        valuesEqual("combination, CNMV", clean, kept, s == null ? Collections.<NMADataItem>emptyList() : s.items, cleanMaps, maps);
        quiet();
        finish("v6 CNMV values, the combination path", r);
    }

    /** The SNMV window's Compute for the given modes (snmv's calls, another NMA result than the fixture's). */
    static Promise<?> snmvFor(Prepared p, NMAResult modes) {
        NetworkFixture.nma.setAmplitude2SliderValue(SNMV_AMPLITUDE);
        NetworkFixture.nma.setModeSliderValue(MODE_RANGE);
        NetworkFixture.nma.testModeExploration(p.structure, false);
        return NetworkFixture.nma.computeLocalSpheresChart(modes, p.tunnel, false, false, false, false, false);
    }

    /**
     * The review's F1 (apply 249): the request made after Compute Modes took chain A's kept modes back and before the window
     * restored their fluctuations (the structure's map still the [A, B] set's when the request is made: the window's chain
     * state set, restoreCachedFluctuations not yet run); the [A] fluctuations restored mid-run. The [A] chart's numbers, F
     * included, equal a clean [A] chart's on another structure.
     */
    @Test
    public void v8SnmvRequestBeforeItsFluctuationsAreRestored() throws Exception {
        Prepared ref = prepareKeptChains("chart_v8_ref", true);
        chainAAgain(ref, true);
        settle(snmvFor(ref, ref.keptA));
        waitForCharts();
        List<NMADataItem> cleanItems = cached(ref.structure, false);
        String clean = values(cleanItems);
        check("the clean [A] chart holds F values (" + withFluctuation(cleanItems) + " of " + cleanItems.size() + " items)",
                withFluctuation(cleanItems) > 0);
        Prepared p = prepareKeptChains("chart_v8", true);
        chainAAgain(p, false);
        List<String> chainA = Collections.singletonList("A");
        java.util.concurrent.ConcurrentHashMap<NMA, Map<com.caversoft.structure.primary.Residue, Double>> keptA
                = NetworkFixture.nma.getCachedFluctuations(p.structure, chainA);
        check("chain A's fluctuations kept", keptA != null && !keptA.isEmpty());
        List<Chain> chains = p.structure.getChains().stream().filter(c -> chainA.contains(c.getIdentifier())).collect(Collectors.toList());
        SwingUtilities.invokeAndWait(() -> {
            NetworkFixture.nma.setTempComputedForChainListByStruct(p.structure, chainA);
            NetworkFixture.nma.setActiveChainFluctuationsListByStruct(p.structure, chains, false);
        });
        SafePoints.Hold held = heldAt("snmv.mode", p.structure.getName());
        Run r = new Run(p, false);
        r.promise = snmvFor(p, p.keptA);
        r.find();
        assertTrue("the SNMV reached a mode", held.awaitReached(300));
        trigger(r, () -> SwingUtilities.invokeAndWait(() -> NetworkFixture.nma.restoreCachedFluctuations(p.structure, keptA)));
        held.release();
        r.watch();
        waitForCharts();
        Shown s = shown(p.structure, false);
        List<NMADataItem> items = s == null ? Collections.<NMADataItem>emptyList() : s.items;
        check("the [A] chart's numbers equal the clean [A] chart's, F included (" + values(items) + " against " + clean
                + ", F in " + withFluctuation(items) + " of " + items.size() + " items)", !items.isEmpty() && clean.equals(values(items)));
        quiet();
        permits("after");
        finish("v8 SNMV, the request before its fluctuations are restored", r);
    }

    /**
     * The review's F2 (apply 249): the structure's fluctuation map empty when an [A, B] SNMV is requested, and chain A's kept
     * modes and fluctuations taken back before its first step. The [A, B] chart leaves the structure's fluctuations chain A's
     * (no [A, B] fluctuations computed into the structure's map), and its own numbers equal a clean [A, B] chart's.
     */
    @Test
    public void v9SnmvEmptyMapAtTheRequestThenAChainSwitch() throws Exception {
        Prepared ref = prepareKeptChains("chart_v9_ref", true);
        settle(snmv(ref, ref.tunnel, SNMV_AMPLITUDE));
        waitForCharts();
        String clean = values(cached(ref.structure, false));
        Prepared p = prepareKeptChains("chart_v9", true);
        SwingUtilities.invokeAndWait(() -> NetworkFixture.nma.clearRawFluctuationData(p.structure));
        SafePoints.Hold held = heldAt("snmv.mode", p.structure.getName());
        Run r = startSnmv(p);
        assertTrue("the SNMV reached a mode", held.awaitReached(300));
        trigger(r, () -> chainAAgain(p, true));
        held.release();
        r.watch();
        waitForCharts();
        Set<NMA> own = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        own.addAll(p.keptA.getNMAs().getNMAList());
        Map<NMA, Map<com.caversoft.structure.primary.Residue, Double>> now = NetworkFixture.nma.getFluctMapRawByMode(p.structure);
        int others = 0;
        for (NMA m : now.keySet()) {
            others += own.contains(m) ? 0 : 1;
        }
        check("the structure's fluctuations still chain A's (" + now.size() + " modes, " + others + " of other modes)",
                !now.isEmpty() && others == 0);
        List<NMADataItem> kept = keptItems(p.structure, p.tunnel, false, SNMV_AMPLITUDE, null);
        check("the [A, B] chart's numbers equal the clean [A, B] chart's (" + values(kept) + " against " + clean + ", F in "
                + withFluctuation(kept) + " of " + kept.size() + " items)", !kept.isEmpty() && clean.equals(values(kept)));
        quiet();
        permits("after");
        finish("v9 SNMV, an empty map at the request, then a chain switch", r);
    }

    // ---------------------------------------------------------------- w, the chain set as a chart's context (apply 251)

    /** Modes 7 to 12 of the given modes made the structure's active combination (a chain switch leaves none). */
    private static void sixOf(Prepared p, NMAResult modes) {
        NetworkFixture.nma.removeActiveCombination(p.structure, true);
        List<NMA> six = new ArrayList<>();
        for (int m = 7; m <= 12; m++) {
            six.add(NetworkFixture.mode(modes, m));
        }
        NetworkFixture.nma.addModeInActiveCombinationOrCreate(p.structure, six);
    }

    /** A clean [A, B] CNMV on its own structure: its numbers. */
    private String cleanCnmv(String name) throws Exception {
        Prepared ref = prepareKeptChains(name, true);
        settle(cnmv(ref, ref.tunnel));
        return values(cached(ref.structure, true));
    }

    /** V1 (apply 250's P1a): an SNMV on [A]; [A, B]'s kept modes taken back; an [A, B] CNMV with no change mid-run. */
    @Test
    public void w1CnmvAfterAnSnmvOfOtherChains() throws Exception {
        String clean = cleanCnmv("chart_w1_ref");
        Prepared p = prepareKeptChains("chart_w1", true);
        chainAAgain(p, true);
        settle(snmvFor(p, p.keptA));
        backToBothChains(p, true);
        sixOf(p, p.result);
        settle(cnmv(p, p.tunnel));
        Shown s = shown(p.structure, true);
        List<NMADataItem> items = s == null ? Collections.<NMADataItem>emptyList() : s.items;
        check("the [A, B] CNMV equals a clean one (" + values(items) + " against " + clean + ")", !items.isEmpty() && clean.equals(values(items)));
        quiet();
        finish("w1 CNMV after an SNMV of other chains", null);
    }

    /** V1 (apply 250's P1b): an [A, B] CNMV; [A]'s kept modes taken back and SNMV's exploration step mid-run; served back. */
    @Test
    public void w2CnmvWithTheExplorationsChainsChangedMidRun() throws Exception {
        String clean = cleanCnmv("chart_w2_ref");
        Prepared p = prepareKeptChains("chart_w2", true);
        SafePoints.Hold held = heldAt("cnmv.combination", p.structure.getName());
        Run r = startCnmvHeld(p, held);
        trigger(r, () -> {
            chainAAgain(p, true);
            NetworkFixture.nma.testModeExploration(p.structure, false);
        });
        held.release();
        r.watch();
        waitForCharts();
        backToBothChains(p, true);
        sixOf(p, p.result);
        settle(cnmv(p, p.tunnel));
        Shown s = shown(p.structure, true);
        List<NMADataItem> items = s == null ? Collections.<NMADataItem>emptyList() : s.items;
        check("the kept [A, B] CNMV served equals a clean one (" + values(items) + " against " + clean + ")",
                !items.isEmpty() && clean.equals(values(items)));
        quiet();
        finish("w2 CNMV, the exploration's chains changed mid-run", r);
    }

    /** V1 with a fresh Compute Modes: [A] computed, an SNMV on [A], then [A, B] computed fresh and an [A, B] CNMV. */
    @Test
    public void w3CnmvAfterAFreshComputationOfOtherChains() throws Exception {
        String clean = cleanCnmv("chart_w3_ref");
        Prepared p = new Prepared();
        p.structure = NetworkFixture.open(NetworkFixture.t3r(), "chart_w3", "A");
        opened.add(p.structure);
        org.openide.util.Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, p.structure));
        RoundTrip.structures.setActiveStructure(p.structure);
        assertTrue(computeModes(p.structure, true));
        p.keptA = NetworkFixture.latest().get(p.structure);
        NetworkFixture.nma.getInitialPositionMapByStruct(p.structure, 0);
        p.tunnel = siteTunnel(p.structure);
        NetworkFixture.nma.setActiveTunnel(p.tunnel, true);
        settle(snmvFor(p, p.keptA));
        ChainChoiceUnchangedTest.boxes(p.structure, 0, 1);
        check("Compute Modes for [A, B] computed fresh", computeModes(p.structure, true));
        p.result = NetworkFixture.latest().get(p.structure);
        waitForCharts();
        sixOf(p, p.result);
        settle(cnmv(p, p.tunnel));
        Shown s = shown(p.structure, true);
        List<NMADataItem> items = s == null ? Collections.<NMADataItem>emptyList() : s.items;
        check("the [A, B] CNMV equals a clean one (" + values(items) + " against " + clean + ")", !items.isEmpty() && clean.equals(values(items)));
        quiet();
        finish("w3 CNMV after a fresh computation of other chains", null);
    }

    /**
     * V2: the rebuild's masses built for [A] by an [A] chart, [A] the latest modes computed ([A, B] computed first, then
     * [A], whose computation drops the masses); [A, B] taken back and charted: chain B's masses, a clean chart.
     */
    @Test
    public void w4MassesOfTheRequestsChainSet() throws Exception {
        Prepared ref = prepareKeptChains("chart_w4_ref", true);
        settle(snmvFor(ref, ref.result));
        String clean = values(cached(ref.structure, false));
        Prepared p = new Prepared();
        p.structure = NetworkFixture.open(NetworkFixture.t3r(), "chart_w4", "A", "B");
        opened.add(p.structure);
        org.openide.util.Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, p.structure));
        RoundTrip.structures.setActiveStructure(p.structure);
        ChainChoiceUnchangedTest.boxes(p.structure, 0, 1);
        assertTrue("Compute Modes for chains A and B computed", computeModes(p.structure, true));
        p.result = NetworkFixture.latest().get(p.structure);
        NetworkFixture.nma.getInitialPositionMapByStruct(p.structure, 0);
        p.tunnel = siteTunnel(p.structure);
        NetworkFixture.nma.setActiveTunnel(p.tunnel, true);
        ChainChoiceUnchangedTest.boxes(p.structure, 0);
        assertTrue("Compute Modes for chain A computed", computeModes(p.structure, true));
        p.keptA = NetworkFixture.latest().get(p.structure);
        settle(snmvFor(p, p.keptA));
        backToBothChains(p, true);
        settle(snmvFor(p, p.result));
        Shown s = shown(p.structure, false);
        List<NMADataItem> items = s == null ? Collections.<NMADataItem>emptyList() : s.items;
        int chainB = 0;
        for (com.caversoft.structure.primary.Residue res : NetworkFixture.nma.getMassesDataByStruct(p.structure, Arrays.asList("A", "B")).keySet()) {
            chainB += "B".equals(res.getChain().getIdentifier()) ? 1 : 0;
        }
        check("the masses of chains A and B hold chain B's residues (" + chainB + ")", chainB > 0);
        check("the [A, B] SNMV equals a clean one (" + values(items) + " against " + clean + ")", !items.isEmpty() && clean.equals(values(items)));
        quiet();
        finish("w4 the masses of the request's chain set", null);
    }

    /** V3 (apply 250's P4): chain A's kept modes taken back while an [A, B] fluctuation computation runs: kept maps clean. */
    @Test
    public void w5FluctuationsKeptUnderTheirOwnChains() throws Exception {
        Prepared ref = prepareKeptChains("chart_w5_ref", true);
        String refA = fluctuationDigest(NetworkFixture.nma.getCachedFluctuations(ref.structure, Collections.singletonList("A")));
        String refAB = fluctuationDigest(NetworkFixture.nma.getCachedFluctuations(ref.structure, Arrays.asList("A", "B")));
        Prepared p = prepareKeptChains("chart_w5", true);
        SwingUtilities.invokeAndWait(() -> NetworkFixture.nma.clearRawFluctuationData(p.structure));
        // the [A, B] entry prepareKeptChains kept: the run's own must replace it
        Object keptBefore = NetworkFixture.nma.getCachedFluctuations(p.structure, Arrays.asList("A", "B"));
        SafePoints.Hold held = heldAt("fluctuations.compute", p.structure.getName());
        Promise<Void> run = NetworkFixture.nma.computeFluctuations(p.result);
        try {
            assertTrue("the fluctuations reached their start", held.awaitReached(300));
            chainAAgain(p, true);
        } finally {
            held.release();
        }
        try {
            run.get(300, TimeUnit.SECONDS);
        } catch (Exception ended) {
            checks.add("(the computation ended with " + ended + ")");
        }
        waitForCharts();
        String nowA = fluctuationDigest(NetworkFixture.nma.getCachedFluctuations(p.structure, Collections.singletonList("A")));
        String nowAB = fluctuationDigest(NetworkFixture.nma.getCachedFluctuations(p.structure, Arrays.asList("A", "B")));
        check("chain A's kept fluctuations equal a clean run's (" + nowA + " against " + refA + ")", refA.equals(nowA));
        check("chains A and B's kept fluctuations equal a clean run's (" + nowAB + " against " + refAB + ")", refAB.equals(nowAB));
        Object keptAfter = NetworkFixture.nma.getCachedFluctuations(p.structure, Arrays.asList("A", "B"));
        check("chains A and B's kept fluctuations put by the run (" + (keptBefore != null) + ", "
                + (keptAfter != null && keptAfter != keptBefore) + ")", keptBefore != null && keptAfter != null && keptAfter != keptBefore);
        Set<NMA> own = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        own.addAll(p.keptA.getNMAs().getNMAList());
        int others = 0;
        for (NMA m : NetworkFixture.nma.getFluctMapRawByMode(p.structure).keySet()) {
            others += own.contains(m) ? 0 : 1;
        }
        check("the structure's fluctuations chain A's, the latest set's (" + others + " of other modes)", others == 0);
        quiet();
        finish("w5 fluctuations kept under their own chains", null);
    }

    /** A fluctuation map by mode number, chain, residue and value bits; digested. */
    private static String fluctuationDigest(Map<NMA, Map<com.caversoft.structure.primary.Residue, Double>> m) {
        if (m == null) {
            return "none";
        }
        List<String> rows = new ArrayList<>();
        for (Map.Entry<NMA, Map<com.caversoft.structure.primary.Residue, Double>> e : m.entrySet()) {
            for (Map.Entry<com.caversoft.structure.primary.Residue, Double> x : e.getValue().entrySet()) {
                rows.add(e.getKey().getNumber() + "|" + x.getKey().getChain().getIdentifier() + x.getKey().getSequenceNumber() + "|"
                        + Long.toHexString(Double.doubleToLongBits(x.getValue())));
            }
        }
        return m.size() + " modes " + sha16(String.join("\n", sorted(rows)));
    }

    /** The overlay of the structure's active combination on its tunnel, computed off the screen's thread: waited for (60 s). */
    private static Map<Integer, NMADataItem> overlay(Prepared p) throws Exception {
        NetworkFixture.nma.setCnmvChartAmplitude(CNMV_AMPLITUDE);
        NetworkFixture.nma.testModeExploration(p.structure, true);
        long end = System.currentTimeMillis() + 60_000;
        Map<Integer, NMADataItem> o = NetworkFixture.nma.getComboOverlayForTunnel(p.structure, p.tunnel);
        while (o == null && System.currentTimeMillis() < end) {
            Thread.sleep(100);
            o = NetworkFixture.nma.getComboOverlayForTunnel(p.structure, p.tunnel);
        }
        return o;
    }

    /** V6 (apply 250's P2): the overlay after [A]'s kept modes are taken back, no CNMV column selected, against a clean [A] one. */
    @Test
    public void w6OverlayOfTheTakenBackChainSet() throws Exception {
        Prepared ref = prepareKeptChains("chart_w6_ref", true);
        chainAAgain(ref, true);
        sixOf(ref, ref.keptA);
        Map<Integer, NMADataItem> clean = overlay(ref);
        String said = RoundTrip.linesWith("ombo overlay");
        checks.add("(the overlay's log: " + (said.isEmpty() ? "nothing" : said.substring(Math.max(0, said.length() - 600)).replace("\n", " / ")) + ")");
        check("a clean [A] overlay computed (" + (clean == null ? "none within 60 s" : clean.size() + " cells") + ")", clean != null);
        Prepared p = prepareKeptChains("chart_w6", true);
        sixOf(p, p.result);
        Map<Integer, NMADataItem> before = overlay(p);
        chainAAgain(p, true);
        sixOf(p, p.keptA);
        Map<Integer, NMADataItem> after = overlay(p);
        String b = before == null ? "none" : values(new ArrayList<>(before.values()));
        check("the overlay after [A] is taken back is not the [A, B] one (" + b + ")", before != null && after != null
                && !b.equals(values(new ArrayList<>(after.values()))));
        String c = clean == null ? "none" : values(new ArrayList<>(clean.values()));
        String a = after == null ? "none" : values(new ArrayList<>(after.values()));
        check("the overlay after [A] is taken back equals a clean [A] overlay (" + a + " against " + c + ")", clean != null && c.equals(a));
        waitForCharts();
        quiet();
        finish("w6 the overlay of the taken-back chain set", null);
    }

    /** V7 (apply 250's P6): T1's CNMV only, T2 made active, T1 again: T1's chart shown and no uncaught exception. */
    @Test
    public void w7TunnelAgainWithACnmvChartOnly() throws Exception {
        Prepared p = prepare("chart_w7");
        Tunnel second = secondTunnel(p);
        settle(cnmv(p, p.tunnel));
        IDataset<?> t1 = NetworkFixture.nma.getDataset(NMADataType.COMBINE);
        NetworkFixture.nma.setActiveTunnel(second, true);
        waitForCharts();
        NetworkFixture.nma.setActiveTunnel(p.tunnel, true);
        waitForCharts();
        Thread.sleep(500);
        SwingUtilities.invokeAndWait(() -> {
        });
        check("T1's CNMV chart shown again", NetworkFixture.nma.getDataset(NMADataType.COMBINE) == t1);
        quiet();
        finish("w7 the tunnel again with a CNMV chart only", null);
    }

    // ---------------------------------------------------------------- x, apply 251's review and V5 (apply 252)

    /** The log lines of fluctuation computations of the structure so far. */
    private static int fluctuationRuns(Structure s) {
        return ChainChoiceUnchangedTest.lines("Starting fluctuation computation for structure: " + s.getName());
    }

    /**
     * Apply 251's review, its tier 1: no fluctuations of the structure when an [A, B] SNMV is requested, and chain A's kept
     * modes taken back, with none, before its first step: its step computes the [A, B] modes' fluctuations once and uses
     * them though they are not made the structure's. Its numbers, F included, equal a clean [A, B] chart's.
     */
    @Test
    public void x1SnmvStepComputesTheFluctuationsOfModesNoLongerTheLatest() throws Exception {
        Prepared ref = prepareKeptChains("chart_x1_ref", true);
        settle(snmv(ref, ref.tunnel, SNMV_AMPLITUDE));
        waitForCharts();
        String clean = values(cached(ref.structure, false));
        Prepared p = prepareKeptChains("chart_x1", false);
        check("no fluctuations of the structure at the request", NetworkFixture.nma.getFluctMapRawByMode(p.structure).isEmpty());
        int before = fluctuationRuns(p.structure);
        SafePoints.Hold held = heldAt("snmv.mode", p.structure.getName());
        Run r = startSnmv(p);
        assertTrue("the SNMV reached a mode", held.awaitReached(300));
        trigger(r, () -> chainAAgain(p, false));
        held.release();
        r.watch();
        waitForCharts();
        int runs = fluctuationRuns(p.structure) - before;
        check("the [A, B] fluctuations computed once by the chart (" + runs + ")", runs == 1);
        check("the structure's fluctuations not the [A, B] ones (" + NetworkFixture.nma.getFluctMapRawByMode(p.structure).size()
                + " modes)", NetworkFixture.nma.getFluctMapRawByMode(p.structure).isEmpty());
        List<NMADataItem> kept = keptItems(p.structure, p.tunnel, false, SNMV_AMPLITUDE, null);
        check("the [A, B] chart's numbers equal the clean [A, B] chart's (" + values(kept) + " against " + clean + ", F in "
                + withFluctuation(kept) + " of " + kept.size() + " items)", !kept.isEmpty() && clean.equals(values(kept)));
        quiet();
        permits("after");
        finish("x1 SNMV, the step computes the fluctuations of modes no longer the latest", r);
    }

    /**
     * Apply 251's review, its finding 2: a fluctuation computation of the [A, B] modes ending after chain A's kept modes and
     * fluctuations were taken back marks nothing of the structure: its "complete" and "enabled" flags as the take-back
     * left them (cleared here before the end).
     */
    @Test
    public void x2FluctuationsNotMadeTheStructuresSetNoFlag() throws Exception {
        Prepared p = prepareKeptChains("chart_x2", true);
        SwingUtilities.invokeAndWait(() -> NetworkFixture.nma.clearRawFluctuationData(p.structure));
        SafePoints.Hold held = heldAt("fluctuations.compute", p.structure.getName());
        Promise<Void> run = NetworkFixture.nma.computeFluctuations(p.result);
        try {
            assertTrue("the fluctuations reached their start", held.awaitReached(300));
            chainAAgain(p, true);
            NetworkFixture.nma.getIsFluctuationEnabledStructMap().put(p.structure, false);
            setField(NetworkFixture.nma, "fluctuationsComputationComplete", p.structure, false);
        } finally {
            held.release();
        }
        try {
            run.get(300, TimeUnit.SECONDS);
        } catch (Exception ended) {
            checks.add("(the computation ended with " + ended + ")");
        }
        waitForCharts();
        Boolean complete = NetworkFixture.nma.getFluctuationsComputationCompleteByStruct(p.structure);
        Boolean enabled = NetworkFixture.nma.getIsFluctuationEnabledStructMap().get(p.structure);
        check("the structure's flags as the take-back left them (complete " + complete + ", enabled " + enabled + ")",
                Boolean.FALSE.equals(complete) && Boolean.FALSE.equals(enabled));
        quiet();
        finish("x2 fluctuations not made the structure's set no flag", null);
    }

    /**
     * Apply 251's review, its finding 3: a fluctuation computation of the [A, B] modes started after chain A's kept modes
     * were taken back is kept under the modes' own chains A and B, never under the structure's [A]: chain A's kept map as
     * it was, the [A, B] one the run's.
     */
    @Test
    public void x3FluctuationsKeptUnderTheModesOwnChains() throws Exception {
        Prepared p = prepareKeptChains("chart_x3", true);
        chainAAgain(p, true);
        String keptA = fluctuationDigest(NetworkFixture.nma.getCachedFluctuations(p.structure, Collections.singletonList("A")));
        String keptAB = fluctuationDigest(NetworkFixture.nma.getCachedFluctuations(p.structure, Arrays.asList("A", "B")));
        Object keptBefore = NetworkFixture.nma.getCachedFluctuations(p.structure, Arrays.asList("A", "B"));
        NetworkFixture.nma.computeFluctuations(p.result).get(300, TimeUnit.SECONDS);
        waitForCharts();
        String nowA = fluctuationDigest(NetworkFixture.nma.getCachedFluctuations(p.structure, Collections.singletonList("A")));
        String nowAB = fluctuationDigest(NetworkFixture.nma.getCachedFluctuations(p.structure, Arrays.asList("A", "B")));
        Object keptAfter = NetworkFixture.nma.getCachedFluctuations(p.structure, Arrays.asList("A", "B"));
        check("chain A's kept fluctuations as they were (" + nowA + " against " + keptA + ")", keptA.equals(nowA));
        check("chains A and B's kept fluctuations the run's, equal to the first (" + nowAB + " against " + keptAB + ", new "
                + (keptAfter != keptBefore) + ")", keptAB.equals(nowAB) && keptAfter != null && keptAfter != keptBefore);
        quiet();
        finish("x3 fluctuations kept under the modes' own chains", null);
    }

    /**
     * Apply 251's review, its finding 4: the overlay's key built at the CNMV amplitude and its computation held (it waits
     * for a trajectory task of the structure, as it does in the application); the exploration's amplitude halved before
     * it computes, then set back: the overlay under its key is computed at its key's amplitude, equal to a clean one.
     */
    @Test
    @SuppressWarnings("unchecked")
    public void x4OverlayComputedWithItsKeysAmplitude() throws Exception {
        Prepared ref = prepareKeptChains("chart_x4_ref", true);
        Map<Integer, NMADataItem> clean = overlay(ref);
        check("a clean overlay computed", clean != null);
        Prepared p = prepareKeptChains("chart_x4", true);
        NetworkFixture.nma.setCnmvChartAmplitude(CNMV_AMPLITUDE);
        NetworkFixture.nma.testModeExploration(p.structure, true);
        cz.caver.nma.model.ModeExploration combined = NetworkFixture.nma.getLatestModeExploration(p.structure, p.tunnel, true).orElse(null);
        check("a combined exploration at the CNMV amplitude", combined != null && combined.getAmplitude() == CNMV_AMPLITUDE);
        Map<Structure, java.util.concurrent.CompletableFuture<?>> tasks
                = (Map<Structure, java.util.concurrent.CompletableFuture<?>>) field(NetworkFixture.nma, "activeTrajectoryTasks");
        Map<?, ?> cache = (Map<?, ?>) field(NetworkFixture.nma, "comboOverlayCache");
        java.util.concurrent.CompletableFuture<Object> trajectoryTask = new java.util.concurrent.CompletableFuture<>();
        tasks.put(p.structure, trajectoryTask);
        try {
            check("no overlay at its request", NetworkFixture.nma.getComboOverlayForTunnel(p.structure, p.tunnel) == null);
            if (combined != null) {
                combined.setAmplitude(CNMV_AMPLITUDE / 2);
            }
        } finally {
            tasks.remove(p.structure);
            trajectoryTask.complete(null);
        }
        long end = System.currentTimeMillis() + 60_000;
        while (cache.isEmpty() && System.currentTimeMillis() < end) {
            Thread.sleep(100);
        }
        if (combined != null) {
            combined.setAmplitude(CNMV_AMPLITUDE);
        }
        Map<Integer, NMADataItem> o = NetworkFixture.nma.getComboOverlayForTunnel(p.structure, p.tunnel);
        while (o == null && System.currentTimeMillis() < end + 60_000) {
            Thread.sleep(100);
            o = NetworkFixture.nma.getComboOverlayForTunnel(p.structure, p.tunnel);
        }
        String c = clean == null ? "none" : values(new ArrayList<>(clean.values()));
        String a = o == null ? "none" : values(new ArrayList<>(o.values()));
        check("the overlay under its key equals a clean one (" + a + " against " + c + ")", clean != null && c.equals(a));
        waitForCharts();
        quiet();
        finish("x4 the overlay computed with its key's amplitude", null);
    }

    /**
     * Apply 251's review, its finding 5: chain A's kept modes taken back, then a combination of the [A, B] modes made
     * active: its overlay is the [A, B] modes', on their own chains, equal to a clean [A, B] overlay.
     */
    @Test
    public void x5OverlayOfACombinationOfAnotherChainSet() throws Exception {
        Prepared ref = prepareKeptChains("chart_x5_ref", true);
        Map<Integer, NMADataItem> clean = overlay(ref);
        check("a clean [A, B] overlay computed", clean != null);
        Prepared p = prepareKeptChains("chart_x5", true);
        chainAAgain(p, true);
        sixOf(p, p.result);
        Map<Integer, NMADataItem> o = overlay(p);
        String c = clean == null ? "none" : values(new ArrayList<>(clean.values()));
        String a = o == null ? "none" : values(new ArrayList<>(o.values()));
        check("the [A, B] combination's overlay equals a clean [A, B] one (" + a + " against " + c + ")", clean != null && c.equals(a));
        waitForCharts();
        quiet();
        finish("x5 the overlay of a combination of another chain set", null);
    }

    /**
     * V5 (apply 250's map, its reviewer 24): an [A, B] correlation matrix drawn to its end (its chains recorded as the
     * drawing's end records them), then chain A's kept modes taken back: the plot gives each chain's first, middle and
     * last residue the index it gave under [A, B], and resolves that index back to the residue.
     */
    @Test
    @SuppressWarnings("unchecked")
    public void x6MatrixIndicesStayOnItsOwnChains() throws Exception {
        Field theUnsafe = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        cz.caver.nma.gui.correlation.CorrelationPlot plot = (cz.caver.nma.gui.correlation.CorrelationPlot)
                ((sun.misc.Unsafe) theUnsafe.get(null)).allocateInstance(cz.caver.nma.gui.correlation.CorrelationPlot.class);
        Prepared p = prepareKeptChains("chart_x6", true);
        List<String> ab = Arrays.asList("A", "B");
        List<Chain> chains = p.structure.getChains().stream().filter(ch -> ab.contains(ch.getIdentifier())).collect(Collectors.toList());
        List<com.caversoft.structure.primary.Residue> probe = new ArrayList<>();
        for (Chain ch : chains) {
            List<com.caversoft.structure.primary.Residue> aa = ch.getAminoAcidResidues();
            probe.addAll(Arrays.asList(aa.get(0), aa.get(aa.size() / 2), aa.get(aa.size() - 1)));
        }
        Map<com.caversoft.structure.primary.Residue, Integer> before = new java.util.IdentityHashMap<>();
        for (com.caversoft.structure.primary.Residue r : probe) {
            before.put(r, plot.resolveResidueSequence(r));
        }
        ((Map<Structure, List<String>>) field(NetworkFixture.nma, "shownCorrelationChainsByStruct")).put(p.structure, new ArrayList<>(ab));
        chainAAgain(p, true);
        check("chain A the structure's set now", "A".equals(ChainChoiceUnchangedTest.label(NetworkFixture.nma.getTempComputedForChainListByStruct(p.structure))));
        StringBuilder seen = new StringBuilder();
        int wrong = 0;
        for (com.caversoft.structure.primary.Residue r : probe) {
            int i = plot.resolveResidueSequence(r);
            com.caversoft.structure.primary.Residue back = cz.caver.nma.gui.correlation.CorrelationPlot.resolveUniqueResidue(p.structure, chains, i);
            seen.append(r.getChain().getIdentifier()).append(':').append(r.getSequenceNumber()).append(' ').append(before.get(r))
                    .append('/').append(i).append(back == r ? "" : " not back").append("; ");
            wrong += i == before.get(r) && back == r ? 0 : 1;
        }
        check("each residue's [A, B] index kept and resolved back (" + wrong + " of " + probe.size() + " not: " + seen + ")", wrong == 0);
        quiet();
        finish("x6 the matrix's indices stay on its own chains", null);
    }

    /**
     * V4 (apply 251), through the NMA window: its Compute Modes for chain A of 1T3R, as its button runs it. From the start
     * of the modes computation until the modes are the structure's latest, the window's chain boxes are disabled at every
     * look: no tick can change the chains the modes are kept under while they compute.
     */
    @Test
    public void x7ChainBoxesDisabledWhileComputeModesRuns() throws Exception {
        windowGuest = true;
        java.util.concurrent.atomic.AtomicReference<Object> made = new java.util.concurrent.atomic.AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                made.set(new cz.caver.nma.gui.NMATopComponent());
            } catch (Throwable t) {
                made.set(t);
            }
        });
        if (made.get() instanceof Throwable) {
            throw new AssertionError("the NMA window could not be made", (Throwable) made.get());
        }
        cz.caver.nma.gui.NMATopComponent window = (cz.caver.nma.gui.NMATopComponent) made.get();
        try {
            Structure s = NetworkFixture.open(NetworkFixture.t3r(), "chart_x7", "A");
            opened.add(s);
            org.openide.util.Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                    .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, s));
            // on the screen's thread, as a user selects it: the live window's lists follow it there
            SwingUtilities.invokeAndWait(() -> RoundTrip.structures.setActiveStructure(s));
            javax.swing.JList<?> boxes = (javax.swing.JList<?>) field(window, "chainList");
            Method click = cz.caver.nma.gui.NMATopComponent.class.getDeclaredMethod("computeModesActionPerformed", java.awt.event.ActionEvent.class);
            click.setAccessible(true);
            java.util.concurrent.atomic.AtomicReference<Exception> failed = new java.util.concurrent.atomic.AtomicReference<>();
            SwingUtilities.invokeAndWait(() -> {
                try {
                    click.invoke(window, (Object) null);
                } catch (Exception e) {
                    failed.set(e);
                }
            });
            if (failed.get() != null) {
                throw failed.get();
            }
            long end = System.currentTimeMillis() + 300_000;
            while (NetworkFixture.nma.getActiveNMAResultStructPromiseSetMap().get(s) == null && NetworkFixture.latest().get(s) == null
                    && System.currentTimeMillis() < end) {
                Thread.sleep(10);
            }
            int looks = 0;
            int enabled = 0;
            while (NetworkFixture.latest().get(s) == null && System.currentTimeMillis() < end) {
                // a look every millisecond or so, off the screen's thread (the computation is short)
                boolean on = boxes.isEnabled();
                if (NetworkFixture.latest().get(s) == null) {
                    looks++;
                    enabled += on ? 1 : 0;
                }
                Thread.sleep(1);
            }
            check("the modes computed by the window's Compute Modes", NetworkFixture.latest().get(s) != null);
            check("the chain boxes disabled at every look while the modes computed (" + enabled + " of " + looks + " enabled)",
                    looks > 0 && enabled == 0);
            checks.add("(looks " + looks + ")");
            waitForCharts();
            quiet();
        } finally {
            cz.caver.nma.StubWindowManager.NMA_TOP_COMPONENT = null;
            BatchEndWindowTrajectoryTest.retire(window);
            SwingUtilities.invokeAndWait(() -> {
            });
            windowGuest = false;
        }
        finish("x7 the chain boxes disabled while Compute Modes runs", null);
    }

    // ---------------------------------------------------------------- y, the panes after a chain take-back (apply 252)

    /** The NMA window, made on the screen's thread; its 3D calls' failures not counted while it lives (windowGuest). */
    private static cz.caver.nma.gui.NMATopComponent window() throws Exception {
        windowGuest = true;
        java.util.concurrent.atomic.AtomicReference<Object> made = new java.util.concurrent.atomic.AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                made.set(new cz.caver.nma.gui.NMATopComponent());
            } catch (Throwable t) {
                made.set(t);
            }
        });
        if (made.get() instanceof Throwable) {
            windowGuest = false;
            throw new AssertionError("the NMA window could not be made", (Throwable) made.get());
        }
        return (cz.caver.nma.gui.NMATopComponent) made.get();
    }

    /** The window off the shared controllers, the screen's thread idle; its 3D calls' failures counted again. */
    private static void retire(cz.caver.nma.gui.NMATopComponent w) throws Exception {
        try {
            cz.caver.nma.StubWindowManager.NMA_TOP_COMPONENT = null;
            BatchEndWindowTrajectoryTest.retire(w);
            flushScreen();
        } finally {
            windowGuest = false;
        }
    }

    /**
     * The NMA window's Compute Modes with the given chain boxes ticked, as its button runs it (its ComputationOrchestrator:
     * kept modes taken back, or modes computed, then their fluctuations): returns once its panel is no longer busy and
     * the screen's thread and the chart work are idle.
     */
    private static void computeModesInTheWindow(cz.caver.nma.gui.NMATopComponent w, Structure s, Integer... ticked) throws Exception {
        computeModesInTheWindow(w, s, true, ticked);
    }

    /** computeModesInTheWindow; with charts false, no wait for the chart work (a chart held meanwhile). */
    private static void computeModesInTheWindow(cz.caver.nma.gui.NMATopComponent w, Structure s, boolean charts, Integer... ticked)
            throws Exception {
        clickComputeModes(w, s, ticked);
        waitForTheWindow(w, charts);
    }

    /** When the window's Compute Modes was last clicked (its own debounce refuses a click within 500 ms of the last). */
    private static long lastClick;

    /** The chain boxes ticked and the window's Compute Modes clicked, on the screen's thread; no wait. */
    private static void clickComputeModes(cz.caver.nma.gui.NMATopComponent w, Structure s, Integer... ticked) throws Exception {
        long since = System.currentTimeMillis() - lastClick;
        if (since < 700) {
            // a user's next click: the window refuses one within 500 ms of the last and its panel stays busy
            Thread.sleep(700 - since);
        }
        lastClick = System.currentTimeMillis();
        ChainChoiceUnchangedTest.boxes(s, ticked);
        Method click = cz.caver.nma.gui.NMATopComponent.class.getDeclaredMethod("computeModesActionPerformed", java.awt.event.ActionEvent.class);
        click.setAccessible(true);
        java.util.concurrent.atomic.AtomicReference<Exception> failed = new java.util.concurrent.atomic.AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                click.invoke(w, (Object) null);
            } catch (Exception e) {
                failed.set(e);
            }
        });
        if (failed.get() != null) {
            throw failed.get();
        }
    }

    /** Until the window's panel is no longer busy, then the screen's thread idle (and, with charts, the chart work). */
    private static void waitForTheWindow(cz.caver.nma.gui.NMATopComponent w, boolean charts) throws Exception {
        waitUntil(() -> {
            try {
                return !((Boolean) field(w, "panelBusy"));
            } catch (Exception e) {
                return false;
            }
        }, 300);
        if ((Boolean) field(w, "panelBusy")) {
            throw new AssertionError("the NMA window's Compute Modes did not end within 300 s");
        }
        flushScreen();
        if (charts) {
            waitForCharts();
            flushScreen();
        }
    }

    /**
     * P (apply 250's P3 as asserts): 1T3R's [A, B] SNMV and CNMV shown, their overlay computed, a column selected, a gate
     * table, a trajectory shown with its frames, the Suggest's results and an [A, B] correlation matrix drawn; chain A's
     * kept modes taken back by the NMA window's Compute Modes. No [A] chart is kept: no SNMV or CNMV chart of the
     * structure shown, no record of one; the overlay cleared and the column unselected; the gate table, the Suggest's
     * results, the trajectory record, its label and frames dropped (the base frame alone, the tunnel following); the
     * correlation pane's matrix chains as they were; the [A, B] charts still kept; one line names the take-back.
     */
    @Test
    @SuppressWarnings("unchecked")
    public void y1PanesAfterATakeBack() throws Exception {
        Prepared p = prepareKeptChains("chart_y1", true);
        cz.caver.nma.gui.NMATopComponent w = window();
        try {
            settle(snmvFor(p, p.result));
            settle(cnmv(p, p.tunnel));
            waitForCharts();
            check("before: the [A, B] overlay computed", overlay(p) != null);
            NetworkFixture.nma.setGateScanTableByStruct(p.structure, new GateScanTable(new cz.caver.nma.StorableGateScanProvenance(),
                    new ArrayList<>()));
            trajectoryOfComputedChains(p);
            columnSelected(p);
            conformer(p);
            columnSelected(p);
            NetworkFixture.nma.nmaCombinationMapByStruct.put(p.structure, new java.util.HashMap<>());
            ((Map<Structure, List<String>>) field(NetworkFixture.nma, "shownCorrelationChainsByStruct")).put(p.structure,
                    new ArrayList<>(Arrays.asList("A", "B")));
            // the overlay of the selected column, as the 3D view asks for it (no exploration update: that unselects it)
            Map<Integer, NMADataItem> columnOverlay = null;
            long until = System.currentTimeMillis() + 60_000;
            while (columnOverlay == null && System.currentTimeMillis() < until) {
                Thread.sleep(100);
                columnOverlay = NetworkFixture.nma.getComboOverlayForTunnel(p.structure, p.tunnel);
            }
            check("before: the selected column's overlay computed", columnOverlay != null);
            flushScreen();
            check("before: the [A, B] SNMV and CNMV charts shown", shown(p.structure, false) != null && shown(p.structure, true) != null);
            check("before: their records", record(p.structure, p.tunnel, false) != null && record(p.structure, p.tunnel, true) != null);
            check("before: a gate table", NetworkFixture.nma.getGateScanTableByStruct(p.structure) != null);
            check("before: a trajectory record and label", shownTrajectory(p.structure) != null
                    && NetworkFixture.nma.getActiveTrajectoryModes(p.structure) != null);
            check("before: a selected column", NetworkFixture.nma.getActiveCnmvPhaseSelection(p.structure) != null);
            check("before: the trajectory's frames (" + p.structure.getSnapshotCount() + ")", p.structure.getSnapshotCount() > 1);
            int said = lines("taken back for " + p.structure.getName(), null);
            computeModesInTheWindow(w, p.structure, 0);
            check("the kept [A] modes the latest", NetworkFixture.latest().get(p.structure) == p.keptA);
            check("no SNMV chart of the structure shown: " + shown(p.structure, false), shown(p.structure, false) == null);
            check("no CNMV chart of the structure shown: " + shown(p.structure, true), shown(p.structure, true) == null);
            check("no SNMV or CNMV record", record(p.structure, p.tunnel, false) == null && record(p.structure, p.tunnel, true) == null);
            check("the overlay cleared (" + ((Map<?, ?>) field(NetworkFixture.nma, "comboOverlayCache")).size() + " kept)",
                    ((Map<?, ?>) field(NetworkFixture.nma, "comboOverlayCache")).isEmpty());
            check("no selected column", NetworkFixture.nma.getActiveCnmvPhaseSelection(p.structure) == null);
            check("no gate table", NetworkFixture.nma.getGateScanTableByStruct(p.structure) == null);
            check("no Suggest's results", !NetworkFixture.nma.nmaCombinationMapByStruct.containsKey(p.structure)
                    && NetworkFixture.nma.getSuggestionResult(p.structure) == null);
            check("no trajectory record or label", shownTrajectory(p.structure) == null
                    && NetworkFixture.nma.getActiveTrajectoryModes(p.structure) == null);
            waitUntil(() -> p.tunnel.getTunnelSnapshots().size() == p.structure.getSnapshotCount(), 60);
            flushScreen();
            check("the structure shows its base frame alone (" + p.structure.getSnapshotCount() + ", tunnel "
                    + p.tunnel.getTunnelSnapshots().size() + ")", p.structure.getSnapshotCount() == 1 && p.tunnel.getTunnelSnapshots().size() == 1);
            check("the correlation pane's matrix chains as they were (" + NetworkFixture.nma.getShownCorrelationChains(p.structure) + ")",
                    "A+B".equals(ChainChoiceUnchangedTest.label(NetworkFixture.nma.getShownCorrelationChains(p.structure))));
            check("the [A, B] SNMV and CNMV charts still kept", keptChart(p.structure, p.tunnel, false, "A+B") != null
                    && keptChart(p.structure, p.tunnel, true, "A+B") != null);
            int n = lines("taken back for " + p.structure.getName(), null) - said;
            check("one line names the take-back (" + n + "): " + RoundTrip.linesWith("taken back for " + p.structure.getName()).trim(), n == 1);
        } finally {
            retire(w);
        }
        quiet();
        finish("y1 the panes after a take-back", null);
    }

    /**
     * P: [A, B]'s SNMV and CNMV computed, chain A's kept modes taken back by the window and its own charts computed; then
     * back to [A, B] and back to [A] by the window: each time the panes show that set's kept charts at once, the kept
     * objects themselves, and nothing is computed (no chart computed and shown, no fluctuations). [A]'s CNMV evicts the
     * tunnel's other CNMV variants, [A, B]'s included (the CNMV compute's own rule, older, listed): back to [A, B], its
     * CNMV pane shows no chart of the structure, never [A]'s.
     */
    @Test
    public void y2BackToAChainSetShowsItsKeptChartsAtOnce() throws Exception {
        Prepared p = prepareKeptChains("chart_y2", true);
        cz.caver.nma.gui.NMATopComponent w = window();
        try {
            settle(snmvFor(p, p.result));
            settle(cnmv(p, p.tunnel));
            waitForCharts();
            computeModesInTheWindow(w, p.structure, 0);
            check("the kept [A] modes the latest", NetworkFixture.latest().get(p.structure) == p.keptA);
            sixOf(p, p.keptA);
            settle(snmvFor(p, p.keptA));
            settle(cnmvFor(p, p.keptA));
            waitForCharts();
            IDataset<?> snmvA = keptChart(p.structure, p.tunnel, false, "A");
            IDataset<?> cnmvA = keptChart(p.structure, p.tunnel, true, "A");
            IDataset<?> snmvAB = keptChart(p.structure, p.tunnel, false, "A+B");
            IDataset<?> cnmvAB = keptChart(p.structure, p.tunnel, true, "A+B");
            check("[A]'s two charts and [A, B]'s SNMV kept (" + (snmvA != null) + ", " + (cnmvA != null) + ", " + (snmvAB != null)
                    + ")", snmvA != null && cnmvA != null && snmvAB != null);
            checks.add("([A, B]'s CNMV kept after [A]'s CNMV: " + (cnmvAB != null) + ")");
            int fluctuations = fluctuationRuns(p.structure);
            int snmvShown = lines(SNMV_SHOWN + " with", p.structure.getName());
            int cnmvShown = lines(CNMV_SHOWN, p.structure.getName());
            computeModesInTheWindow(w, p.structure, 0, 1);
            check("[A, B]: its modes the latest", NetworkFixture.latest().get(p.structure) == p.result);
            check("[A, B]: its SNMV chart shown, the kept one", snmvAB != null && NetworkFixture.nma.getDataset(NMADataType.NMA) == snmvAB);
            check("[A, B]: its CNMV chart shown if kept, else none of the structure (" + shown(p.structure, true) + ")",
                    cnmvAB != null ? NetworkFixture.nma.getDataset(NMADataType.COMBINE) == cnmvAB : shown(p.structure, true) == null);
            computeModesInTheWindow(w, p.structure, 0);
            check("[A]: its modes the latest", NetworkFixture.latest().get(p.structure) == p.keptA);
            check("[A]: its SNMV chart shown, the kept one", snmvA != null && NetworkFixture.nma.getDataset(NMADataType.NMA) == snmvA);
            // a take-back to another chain set clears the combination (the memoization's rule) and the window then combines
            // modes 7 to 33: no kept CNMV chart is of that combination, so none of the structure is shown
            NMACombination now = NetworkFixture.nma.getActiveCombinationByStruct(p.structure);
            check("[A]: the window's combination, no CNMV chart of the structure (" + (now == null ? "no" : now.getNmaSet().size())
                    + " modes combined; " + shown(p.structure, true) + ")", shown(p.structure, true) == null);
            check("no fluctuations computed (" + (fluctuationRuns(p.structure) - fluctuations) + ")", fluctuationRuns(p.structure) == fluctuations);
            check("no chart computed and shown (SNMV " + (lines(SNMV_SHOWN + " with", p.structure.getName()) - snmvShown) + ", CNMV "
                    + (lines(CNMV_SHOWN, p.structure.getName()) - cnmvShown) + ")", lines(SNMV_SHOWN + " with", p.structure.getName()) == snmvShown
                    && lines(CNMV_SHOWN, p.structure.getName()) == cnmvShown);
        } finally {
            retire(w);
        }
        quiet();
        finish("y2 back to a chain set shows its kept charts at once", null);
    }

    /**
     * P with a chart running: [A, B]'s SNMV shown; another [A, B] SNMV (amplitude B) held at its first mode while chain A's
     * kept modes are taken back by the window, then let go. It follows apply 248's rule (kept under [A, B], not shown);
     * the SNMV pane shows no chart of the structure (none of [A] is kept) instead of the old [A, B] one.
     */
    @Test
    public void y3ASnmvRunningAcrossATakeBack() throws Exception {
        Prepared p = prepareKeptChains("chart_y3", true);
        cz.caver.nma.gui.NMATopComponent w = window();
        Run r = null;
        try {
            settle(snmvFor(p, p.result));
            waitForCharts();
            check("before: the [A, B] SNMV chart shown", shown(p.structure, false) != null);
            SafePoints.Hold held = heldAt("snmv.mode", p.structure.getName());
            r = new Run(p, false);
            r.promise = snmv(p, p.tunnel, SNMV_AMPLITUDE_B);
            r.find();
            assertTrue("the second SNMV reached a mode", held.awaitReached(300));
            try {
                trigger(r, () -> computeModesInTheWindow(w, p.structure, false, 0));
            } finally {
                held.release();
            }
            r.watch();
            waitForCharts();
            flushScreen();
            check("the kept [A] modes the latest", NetworkFixture.latest().get(p.structure) == p.keptA);
            check("no SNMV chart of the structure shown: " + shown(p.structure, false), shown(p.structure, false) == null);
            Map.Entry<cz.caver.nma.model.TunnelChartResult, ? extends IDataset<?>> kept = cachedEntry(p.structure, p.tunnel, false,
                    SNMV_AMPLITUDE_B, null);
            check("the running chart kept under chains A and B (" + (kept == null ? "no entry"
                    : ChainChoiceUnchangedTest.label(kept.getKey().getChainIds())) + ")",
                    kept != null && "A+B".equals(ChainChoiceUnchangedTest.label(kept.getKey().getChainIds())));
        } finally {
            retire(w);
        }
        quiet();
        finish("y3 an SNMV running across a take-back", r);
    }

    /** The CNMV window's Compute for the given modes (cnmv's calls, another NMA result than the fixture's). */
    static Promise<?> cnmvFor(Prepared p, NMAResult modes) {
        NetworkFixture.nma.setCnmvChartAmplitude(CNMV_AMPLITUDE);
        NetworkFixture.nma.setModeSliderValue(MODE_RANGE);
        NetworkFixture.nma.testModeExploration(p.structure, true);
        return NetworkFixture.nma.computeCompositionChart_2(modes, p.tunnel);
    }

    /** The mode panel's trajectory set of the structure on the chains its modes were computed for (trajectory's way). */
    private static ModeTrajectory trajectoryOfComputedChains(Prepared p) {
        List<String> names = NetworkFixture.nma.getTempComputedForChainListByStruct(p.structure);
        List<Chain> chains = p.structure.getChains().stream().filter(c -> names.contains(c.getIdentifier()))
                .collect(Collectors.toList());
        ModeTrajectory t = new ModeTrajectory.Builder(p.structure, null).chains(chains).amplitude(5f).build();
        NetworkFixture.nma.addActiveModeTrajectorySet(p.structure, t);
        return t;
    }

    /** The cached chart of the structure on the tunnel whose key names these chains ("A", "A+B"), or null. */
    private static IDataset<?> keptChart(Structure s, Tunnel t, boolean combined, String chains) throws Exception {
        for (Map.Entry<cz.caver.nma.model.TunnelChartResult, ? extends IDataset<?>> e : cache(combined).entrySet()) {
            if (s.equals(e.getKey().getStructure()) && e.getKey().getTunnel() != null
                    && e.getKey().getTunnel().getInternalId() == t.getInternalId()
                    && chains.equals(ChainChoiceUnchangedTest.label(e.getKey().getChainIds()))
                    && e.getValue() != null && !e.getValue().getDataItems().isEmpty()) {
                return e.getValue();
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- J, the chain journey (apply 252)

    /** A clean computation's numbers for one chain set's context, on its own structure. */
    private static final class Clean {

        Prepared p;
        String snmv;
        String cnmv;
        String overlay;
        String correlations;
        String fluctuations;
        String snmvSecond;
    }

    /** 1T3R's second tunnel: six spheres of 2.5 A on the site tunnel's line. */
    private static Tunnel secondSiteTunnel(Structure s) {
        javax.vecmath.Vector3f from = midpoint(s, 25, "ASP", "CG");
        javax.vecmath.Vector3f to = midpoint(s, 50, "ILE", "CA");
        List<Vector4f> spheres = new ArrayList<>();
        for (int k = 0; k < 6; k++) {
            float f = k / 5f;
            spheres.add(new Vector4f(from.x + f * (to.x - from.x), from.y + f * (to.y - from.y), from.z + f * (to.z - from.z), 2.5f));
        }
        Tunnel t = NetworkFixture.tunnel(s, "tun_1t3r_site_b", spheres);
        t.setTunnelResult(new com.caversoft.tunnel.model.TunnelResult());
        return t;
    }

    /** A correlation matrix by its cells: row and column residues and the value's bits; digested. */
    private static String correlationDigest(cz.caver.nma.gui.correlation.CorrelationDataset d) {
        if (d == null) {
            return "none";
        }
        List<String> rows = new ArrayList<>();
        for (Object o : d.getDataItems()) {
            cz.caver.nma.gui.correlation.CorrelationDataItem i = (cz.caver.nma.gui.correlation.CorrelationDataItem) o;
            com.caversoft.structure.primary.Residue r = i.getRowResidue().getResidue();
            com.caversoft.structure.primary.Residue c = i.getColumnResidue().getResidue();
            rows.add(r.getChain().getIdentifier() + r.getSequenceNumber() + "|" + c.getChain().getIdentifier() + c.getSequenceNumber()
                    + "|" + Integer.toHexString(Float.floatToIntBits(i.getCorrelation())));
        }
        return rows.size() + " cells " + sha16(String.join("\n", sorted(rows)));
    }

    /** The values of the chart a pane shows for the structure, or "none". */
    private static String pane(Structure s, boolean combined) {
        Shown sh = shown(s, combined);
        return sh == null ? "none" : values(sh.items);
    }

    /** An overlay's values, or "none". */
    private static String overlayValues(Map<Integer, NMADataItem> o) {
        return o == null ? "none" : values(new ArrayList<>(o.values()));
    }

    /**
     * A clean computation for a chain set's context on a fresh 1T3R: its modes computed for the chains alone (A, or A
     * and B) with their fluctuations, modes 7 to 12 combined, the site tunnel: its SNMV, CNMV, overlay, correlations,
     * fluctuations, and its SNMV on the second tunnel.
     */
    private Clean cleanContext(String name, boolean both) throws Exception {
        Clean c = new Clean();
        Prepared p = new Prepared();
        p.structure = NetworkFixture.open(NetworkFixture.t3r(), name, "A");
        opened.add(p.structure);
        org.openide.util.Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, p.structure));
        RoundTrip.structures.setActiveStructure(p.structure);
        if (both) {
            ChainChoiceUnchangedTest.boxes(p.structure, 0, 1);
        }
        assertTrue("the clean modes computed", computeModes(p.structure, true));
        p.result = NetworkFixture.latest().get(p.structure);
        NetworkFixture.nma.getInitialPositionMapByStruct(p.structure, 0);
        p.tunnel = siteTunnel(p.structure);
        NetworkFixture.nma.setActiveTunnel(p.tunnel, true);
        sixOf(p, p.result);
        settle(snmvFor(p, p.result));
        settle(cnmvFor(p, p.result));
        waitForCharts();
        c.snmv = pane(p.structure, false);
        c.cnmv = pane(p.structure, true);
        c.overlay = overlayValues(overlay(p));
        c.correlations = correlationDigest(NetworkFixture.correlations(p.result, both ? Arrays.asList("A", "B") : Collections.singletonList("A")));
        c.fluctuations = fluctuationDigest(NetworkFixture.nma.getFluctMapRawByMode(p.structure));
        Tunnel second = secondSiteTunnel(p.structure);
        NetworkFixture.nma.setActiveTunnel(second, true);
        settle(snmv(p, second, SNMV_AMPLITUDE));
        waitForCharts();
        c.snmvSecond = pane(p.structure, false);
        NetworkFixture.nma.setActiveTunnel(p.tunnel, true);
        waitForCharts();
        c.p = p;
        return c;
    }

    /** One step of the journey: what each pane shows, written as a JOURNEY line, and checked against what it must show. */
    private void step(String step, Prepared p, String snmv, String cnmv, String fluctuations) throws Exception {
        flushScreen();
        String s = pane(p.structure, false);
        String c = pane(p.structure, true);
        String f = fluctuationDigest(NetworkFixture.nma.getFluctMapRawByMode(p.structure));
        NMAResult latest = NetworkFixture.latest().get(p.structure);
        String line = "JOURNEY|" + step + "|SNMV " + s + "|CNMV " + c + "|fluctuations " + f + "|latest "
                + (latest == null ? "none" : ChainChoiceUnchangedTest.label(latest.getNMAs().getComputedForChainList()))
                + "|correlation pane " + ChainChoiceUnchangedTest.label(NetworkFixture.nma.getShownCorrelationChains(p.structure));
        System.out.println(line);
        out.println(line);
        check(step + ": the SNMV pane (" + s + " against " + snmv + ")", snmv.equals(s));
        check(step + ": the CNMV pane (" + c + " against " + cnmv + ")", cnmv.equals(c));
        if (fluctuations != null) {
            check(step + ": the structure's fluctuations (" + f + " against " + fluctuations + ")", fluctuations.equals(f));
        }
    }

    /**
     * J (apply 252), the chain journey on 1T3R through the application's own paths: the NMA window's Compute Modes (modes,
     * then their fluctuations), the SNMV and CNMV windows' requests, the overlay as the 3D view asks for it, the
     * correlations' computation. [A, B] then [A] computed and charted, back to [A, B], back to [A], another tunnel,
     * another structure and back, a save and a reopen (a copy in the test home). At each step what each pane shows, and
     * every chart shown, overlay and correlation matrix equal bit for bit to a clean computation for its context.
     */
    @Test
    @SuppressWarnings("unchecked")
    public void j1ChainJourney() throws Exception {
        Clean ab = cleanContext("chart_j1_refab", true);
        Clean a = cleanContext("chart_j1_refa", false);
        Prepared p = new Prepared();
        p.structure = NetworkFixture.open(NetworkFixture.t3r(), "chart_j1", "A");
        opened.add(p.structure);
        org.openide.util.Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, p.structure));
        RoundTrip.structures.setActiveStructure(p.structure);
        Map<Structure, List<String>> drawn = (Map<Structure, List<String>>) field(NetworkFixture.nma, "shownCorrelationChainsByStruct");
        List<String> both = Arrays.asList("A", "B");
        List<String> chainA = Collections.singletonList("A");
        cz.caver.nma.gui.NMATopComponent w = window();
        try {
            // 1: [A, B] computed by the window (modes, then fluctuations); charted
            computeModesInTheWindow(w, p.structure, 0, 1);
            p.result = NetworkFixture.latest().get(p.structure);
            NetworkFixture.nma.getInitialPositionMapByStruct(p.structure, 0);
            p.tunnel = siteTunnel(p.structure);
            // selections on the screen's thread while the window lives, as a user makes them
            SwingUtilities.invokeAndWait(() -> NetworkFixture.nma.setActiveTunnel(p.tunnel, true));
            sixOf(p, p.result);
            settle(snmvFor(p, p.result));
            settle(cnmvFor(p, p.result));
            waitForCharts();
            String o = overlayValues(overlay(p));
            check("1: the overlay equals a clean [A, B] one (" + o + " against " + ab.overlay + ")", ab.overlay.equals(o));
            String corr = correlationDigest(NetworkFixture.correlations(p.result, both));
            check("1: the correlations equal clean [A, B] ones (" + corr + " against " + ab.correlations + ")", ab.correlations.equals(corr));
            drawn.put(p.structure, new ArrayList<>(both));
            step("1 [A, B] computed and charted", p, ab.snmv, ab.cnmv, ab.fluctuations);
            // 2: [A] computed by the window: new modes, so what [A, B]'s gave is dropped (its cached charts too); charted
            computeModesInTheWindow(w, p.structure, 0);
            p.keptA = NetworkFixture.latest().get(p.structure);
            check("2: [A]'s modes computed, the latest", p.keptA != null && p.keptA != p.result);
            step("2 [A] computed", p, "none", "none", a.fluctuations);
            sixOf(p, p.keptA);
            settle(snmvFor(p, p.keptA));
            settle(cnmvFor(p, p.keptA));
            waitForCharts();
            o = overlayValues(overlay(p));
            check("2: the overlay equals a clean [A] one (" + o + " against " + a.overlay + ")", a.overlay.equals(o));
            corr = correlationDigest(NetworkFixture.correlations(p.keptA, chainA));
            check("2: the correlations equal clean [A] ones (" + corr + " against " + a.correlations + ")", a.correlations.equals(corr));
            drawn.put(p.structure, new ArrayList<>(chainA));
            step("2 [A] charted", p, a.snmv, a.cnmv, a.fluctuations);
            // 3: back to [A, B] by the window: its modes and fluctuations kept, its charts gone with step 2's new modes
            computeModesInTheWindow(w, p.structure, 0, 1);
            check("3: [A, B]'s kept modes the latest", NetworkFixture.latest().get(p.structure) == p.result);
            step("3 back to [A, B]", p, "none", "none", ab.fluctuations);
            check("3: the overlay cleared", ((Map<?, ?>) field(NetworkFixture.nma, "comboOverlayCache")).isEmpty());
            // 4: back to [A] by the window: its kept SNMV at once (its CNMV once modes 7 to 12 are combined again), nothing computed
            int snmvShown = lines(SNMV_SHOWN + " with", p.structure.getName());
            int cnmvShown = lines(CNMV_SHOWN, p.structure.getName());
            int fluctuations = fluctuationRuns(p.structure);
            computeModesInTheWindow(w, p.structure, 0);
            check("4: [A]'s modes the latest", NetworkFixture.latest().get(p.structure) == p.keptA);
            step("4 back to [A]", p, a.snmv, "none", a.fluctuations);
            check("4: nothing computed (SNMV " + (lines(SNMV_SHOWN + " with", p.structure.getName()) - snmvShown) + ", CNMV "
                    + (lines(CNMV_SHOWN, p.structure.getName()) - cnmvShown) + ", fluctuations " + (fluctuationRuns(p.structure) - fluctuations)
                    + ")", lines(SNMV_SHOWN + " with", p.structure.getName()) == snmvShown
                    && lines(CNMV_SHOWN, p.structure.getName()) == cnmvShown && fluctuationRuns(p.structure) == fluctuations);
            sixOf(p, p.keptA);
            // 5: another tunnel: no chart there; its SNMV; the site tunnel again: [A]'s kept charts
            Tunnel second = secondSiteTunnel(p.structure);
            SwingUtilities.invokeAndWait(() -> NetworkFixture.nma.setActiveTunnel(second, true));
            waitForCharts();
            step("5 another tunnel", p, "none", "none", a.fluctuations);
            NetworkFixture.nma.setAmplitude2SliderValue(SNMV_AMPLITUDE);
            NetworkFixture.nma.setModeSliderValue(MODE_RANGE);
            NetworkFixture.nma.testModeExploration(p.structure, false);
            settle(NetworkFixture.nma.computeLocalSpheresChart(p.keptA, second, false, false, false, false, false));
            waitForCharts();
            step("5 its SNMV", p, a.snmvSecond, "none", a.fluctuations);
            SwingUtilities.invokeAndWait(() -> NetworkFixture.nma.setActiveTunnel(p.tunnel, true));
            waitForCharts();
            step("5 the site tunnel again", p, a.snmv, a.cnmv, a.fluctuations);
            // 6: another structure and back
            SwingUtilities.invokeAndWait(() -> RoundTrip.structures.setActiveStructure(ab.p.structure));
            waitForCharts();
            flushScreen();
            String away = "JOURNEY|6 another structure|SNMV " + pane(ab.p.structure, false) + "|CNMV " + pane(ab.p.structure, true)
                    + "|the journey's own shown: SNMV " + pane(p.structure, false) + ", CNMV " + pane(p.structure, true);
            System.out.println(away);
            out.println(away);
            SwingUtilities.invokeAndWait(() -> RoundTrip.structures.setActiveStructure(p.structure));
            waitForCharts();
            step("6 back", p, a.snmv, a.cnmv, a.fluctuations);
            // 7: a save and a reopen (a copy in the test home)
            String reopened = saveAndReopenJourney(w, a, p.keptA);
            System.out.println("JOURNEY|7 " + reopened);
            out.println("JOURNEY|7 " + reopened);
        } finally {
            retire(w);
        }
        quiet();
        finish("j1 the chain journey", null);
    }

    /**
     * J's step 7: a save and a reopen of a copy of the journey's chain state, in the test home. A chart on a test tunnel
     * makes the save refuse (apply 250, "Duplicate UUID"), so the session is closed and a fresh 1T3R walks the journey's
     * Compute Modes alone ([A, B], [A], back to [A, B], back to [A], each with its fluctuations, by the window), is saved
     * and reopened; then its SNMV and CNMV on the site tunnel. Returns what the reopen shows; checks each value against
     * the clean [A] computation and the journey's own [A] modes.
     */
    private String saveAndReopenJourney(cz.caver.nma.gui.NMATopComponent w, Clean a, NMAResult journeyA) throws Exception {
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(s);
        }
        opened.clear();
        String name = "chart_j1_copy";
        Structure c = NetworkFixture.open(NetworkFixture.t3r(), name, "A");
        opened.add(c);
        org.openide.util.Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, c));
        SwingUtilities.invokeAndWait(() -> RoundTrip.structures.setActiveStructure(c));
        computeModesInTheWindow(w, c, 0, 1);
        computeModesInTheWindow(w, c, 0);
        computeModesInTheWindow(w, c, 0, 1);
        computeModesInTheWindow(w, c, 0);
        String modesBefore = ChainChoiceUnchangedTest.eigenvalues(NetworkFixture.latest().get(c));
        File cws = new File(RoundTrip.folder("apply252_journey"), "journey.cws");
        RoundTrip.isolate();
        RoundTrip.workspace.addWorkspaceListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceDataListener(NetworkFixture.nma);
        boolean saved;
        try {
            saved = RoundTrip.workspace.save(cws, true, true);
        } finally {
            RoundTrip.workspace.removeWorkspaceListener(NetworkFixture.nma);
            RoundTrip.workspace.removeWorkspaceDataListener(NetworkFixture.nma);
        }
        NetworkFixture.close(c);
        RoundTrip.clearSession();
        int nmaLoaded = lines("(NMA load part) completed successfully", null);
        com.caversoft.structure.controller.StructureListener renderer = new com.caversoft.structure.controller.StructureListener() {
            @Override
            public void structureAdded(com.caversoft.structure.controller.StructureEvent e) {
            }

            @Override
            public void structureRemoved(com.caversoft.structure.controller.StructureEvent e) {
            }

            @Override
            public void structureChanged(com.caversoft.structure.controller.StructureEvent e) {
            }
        };
        boolean loaded = loadAsTheApplication(cws, renderer);
        long end = System.currentTimeMillis() + 180_000;
        while (System.currentTimeMillis() < end && lines("(NMA load part) completed successfully", null) < nmaLoaded + 1) {
            Thread.sleep(50);
        }
        waitForCharts();
        flushScreen();
        Structure r = RoundTrip.structure(name);
        check("7: saved " + saved + ", reopened " + loaded + ", the structure back " + (r != null), saved && loaded && r != null);
        if (r == null) {
            return "not reopened";
        }
        opened.add(r);
        org.openide.util.Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, r));
        SwingUtilities.invokeAndWait(() -> RoundTrip.structures.setActiveStructure(r));
        NMAResult back = NetworkFixture.latest().get(r);
        String chains = back == null ? "none" : ChainChoiceUnchangedTest.label(back.getNMAs().getComputedForChainList());
        check("7: the latest modes back are [A]'s (" + chains + ")", "A".equals(chains));
        check("7: their values the saved ones and the journey's [A] modes'", back != null
                && modesBefore.equals(ChainChoiceUnchangedTest.eigenvalues(back))
                && ChainChoiceUnchangedTest.eigenvalues(journeyA).equals(ChainChoiceUnchangedTest.eigenvalues(back)));
        String f = fluctuationDigest(NetworkFixture.nma.getFluctMapRawByMode(r));
        check("7: the fluctuations back equal clean [A] ones (" + f + " against " + a.fluctuations + ")", a.fluctuations.equals(f));
        if (back == null) {
            return "no modes back";
        }
        Prepared q = new Prepared();
        q.structure = r;
        q.result = back;
        NetworkFixture.nma.getInitialPositionMapByStruct(r, 0);
        q.tunnel = siteTunnel(r);
        SwingUtilities.invokeAndWait(() -> NetworkFixture.nma.setActiveTunnel(q.tunnel, true));
        sixOf(q, back);
        settle(snmvFor(q, back));
        settle(cnmvFor(q, back));
        waitForCharts();
        step("7 reopened and charted", q, a.snmv, a.cnmv, a.fluctuations);
        return "saved " + saved + ", reopened " + loaded + ", latest " + chains + ", kept [A, B] modes "
                + NetworkFixture.nma.hasValidNormalModes(r, Arrays.asList("A", "B"));
    }

    /**
     * J's second walk: a chain switch by the NMA window during each computation. An [A, B] SNMV held at its first mode
     * while [A] is taken back, then let go: no chart of the structure shown ([A] has none); back to [A, B]: that SNMV's
     * chart shown at once, equal to a clean one. A CNMV held at its first combination the same way: its chart kept,
     * equal to a clean one (back to [A, B], the window's combination of modes 7 to 33 has no CNMV chart). An [A, B]
     * fluctuation computation held at its start while [A] is taken back (the window ends it): each set's kept map equal
     * to a clean one, the structure's map [A]'s.
     */
    @Test
    public void j2ChainSwitchDuringEachComputation() throws Exception {
        Clean ab = cleanContext("chart_j2_refab", true);
        Clean a = cleanContext("chart_j2_refa", false);
        Prepared p = prepareKeptChains("chart_j2", true);
        cz.caver.nma.gui.NMATopComponent w = window();
        try {
            SafePoints.Hold held = heldAt("snmv.mode", p.structure.getName());
            Run r = new Run(p, false);
            r.promise = snmvFor(p, p.result);
            r.find();
            assertTrue("the SNMV reached a mode", held.awaitReached(300));
            try {
                trigger(r, () -> computeModesInTheWindow(w, p.structure, false, 0));
            } finally {
                held.release();
            }
            r.watch();
            waitForCharts();
            step("j2 an [A, B] SNMV across a switch to [A]", p, "none", "none", a.fluctuations);
            computeModesInTheWindow(w, p.structure, 0, 1);
            step("j2 back to [A, B]", p, ab.snmv, "none", ab.fluctuations);
            sixOf(p, p.result);
            SafePoints.Hold heldCnmv = heldAt("cnmv.combination", p.structure.getName());
            Run c = startCnmvHeld(p, heldCnmv);
            try {
                trigger(c, () -> computeModesInTheWindow(w, p.structure, false, 0));
            } finally {
                heldCnmv.release();
            }
            c.watch();
            waitForCharts();
            step("j2 an [A, B] CNMV across a switch to [A]", p, "none", "none", a.fluctuations);
            IDataset<?> kept = keptChart(p.structure, p.tunnel, true, "A+B");
            String k = kept == null ? "none" : values(itemsOf(kept));
            check("j2: the CNMV run across the switch kept under [A, B], equal to a clean one (" + k + " against " + ab.cnmv + ")",
                    ab.cnmv.equals(k));
            computeModesInTheWindow(w, p.structure, 0, 1);
            step("j2 back to [A, B] again", p, ab.snmv, "none", ab.fluctuations);
            SwingUtilities.invokeAndWait(() -> NetworkFixture.nma.clearRawFluctuationData(p.structure));
            SafePoints.Hold heldFluct = heldAt("fluctuations.compute", p.structure.getName());
            Promise<Void> run = NetworkFixture.nma.computeFluctuations(p.result);
            try {
                assertTrue("the fluctuations reached their start", heldFluct.awaitReached(300));
                clickComputeModes(w, p.structure, 0);
            } finally {
                heldFluct.release();
            }
            waitForTheWindow(w, true);
            try {
                run.get(300, TimeUnit.SECONDS);
            } catch (Exception ended) {
                checks.add("(the fluctuation computation ended with " + ended + ")");
            }
            waitForCharts();
            String keptA = fluctuationDigest(NetworkFixture.nma.getCachedFluctuations(p.structure, Collections.singletonList("A")));
            String keptAB = fluctuationDigest(NetworkFixture.nma.getCachedFluctuations(p.structure, Arrays.asList("A", "B")));
            check("j2: chain A's kept fluctuations clean (" + keptA + " against " + a.fluctuations + ")", a.fluctuations.equals(keptA));
            check("j2: chains A and B's kept fluctuations clean (" + keptAB + " against " + ab.fluctuations + ")", ab.fluctuations.equals(keptAB));
            step("j2 [A, B] fluctuations across a switch to [A]", p, "none", "none", a.fluctuations);
        } finally {
            retire(w);
        }
        quiet();
        finish("j2 a chain switch during each computation", null);
    }

    /**
     * (apply 267, B) The NMA window's Combine Chart phases readout shows a CNMV column only while it is selected, on the real
     * window: check 266's sequence (a column selected, Rank by Gate Opening's work started for the structure, the column
     * deselected as the chart's second header click deselects it, clearActiveCnmvPhaseSelection) and apply 263's (a
     * column selected, the window's Compute Trajectories, the column deselected): showing with the column's list while
     * selected, not showing after each deselect (the label keeps its last text while hidden, which check 266's walk read).
     */
    @Test
    public void b267ReadoutShowsAColumnOnlyWhileSelected() throws Exception {
        Prepared p = prepare("chart_b267");
        settle(cnmvFor(p, p.result));
        waitForCharts();
        cz.caver.nma.gui.NMATopComponent w = window();
        try {
            // the window the controller tells of a column change (its window manager's NMA window; retire unsets it)
            cz.caver.nma.StubWindowManager.NMA_TOP_COMPONENT = w;
            SwingUtilities.invokeAndWait(() -> RoundTrip.structures.setActiveStructure(p.structure));
            flushScreen();
            columnSelected(p);
            flushScreen();
            check("check 266's sequence: the readout shows the selected column (" + readout(w) + ")", readout(w).startsWith("showing"));
            cz.caver.nma.computation.ComputationHandle ranking = NetworkFixture.nma.startGateRankingWork(p.structure);
            waitForCharts();
            NetworkFixture.nma.endGateRankingWork(p.structure, ranking);
            NetworkFixture.nma.clearActiveCnmvPhaseSelection(p.structure);
            flushScreen();
            check("check 266's sequence: after the deselect the readout is not showing (" + readout(w) + ")", readout(w).startsWith("hidden"));
            columnSelected(p);
            flushScreen();
            check("apply 263's sequence: the readout shows the selected column (" + readout(w) + ")", readout(w).startsWith("showing"));
            SwingUtilities.invokeAndWait(() -> {
                javax.swing.AbstractButton b = (javax.swing.AbstractButton) fieldOrNull(w, "computeTrajectoryJButton");
                if (b != null && b.isEnabled()) {
                    b.doClick();
                }
            });
            waitForCharts();
            flushScreen();
            NetworkFixture.nma.clearActiveCnmvPhaseSelection(p.structure);
            flushScreen();
            check("apply 263's sequence: after the deselect the readout is not showing (" + readout(w) + ")", readout(w).startsWith("hidden"));
        } finally {
            retire(w);
        }
        // the review's T2-1: the gate ranking work this test started is gone at its end (rule 6: a test removes what it made)
        check("the gate ranking work started here has ended", !NetworkFixture.nma.isGateRankingRunning(p.structure));
        quiet();
        finish("b267 the readout shows a column only while it is selected", null);
    }

    /** The NMA window's phase readout: "showing" or "hidden", then its text. */
    private String readout(cz.caver.nma.gui.NMATopComponent w) throws Exception {
        java.util.concurrent.atomic.AtomicReference<String> r = new java.util.concurrent.atomic.AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            javax.swing.JLabel l = (javax.swing.JLabel) fieldOrNull(w, "cnmvPhaseReadoutLabel");
            r.set(l == null ? "no label" : (l.isVisible() ? "showing " : "hidden ") + l.getText());
        });
        return r.get();
    }

    private Object fieldOrNull(Object o, String name) {
        try {
            return field(o, name);
        } catch (Exception e) {
            return null;
        }
    }

    // ---------------------------------------------------------------- z, rc252's reviews (apply 252)

    /** Modes from..to (by number) of the given modes made the structure's active combination. */
    private static void combine(Prepared p, NMAResult modes, int from, int to) {
        NetworkFixture.nma.removeActiveCombination(p.structure, true);
        List<NMA> list = new ArrayList<>();
        for (int m = from; m <= to; m++) {
            list.add(NetworkFixture.mode(modes, m));
        }
        NetworkFixture.nma.addModeInActiveCombinationOrCreate(p.structure, list);
    }

    /** A residue map by chain, sequence number and value bits; digested. */
    private static String residueDigest(Map<com.caversoft.structure.primary.Residue, Double> m) {
        if (m == null) {
            return "none";
        }
        List<String> rows = new ArrayList<>();
        for (Map.Entry<com.caversoft.structure.primary.Residue, Double> e : m.entrySet()) {
            rows.add(e.getKey().getChain().getIdentifier() + e.getKey().getSequenceNumber() + "|"
                    + Long.toHexString(Double.doubleToLongBits(e.getValue())));
        }
        return rows.size() + " residues " + sha16(String.join("\n", sorted(rows)));
    }

    /**
     * rc252's reviews (a1, b3): no fluctuations of the [A, B] modes kept nor the structure's when an [A, B] SNMV is
     * requested; chain A's kept modes taken back before its first step, their fluctuations computed and made the
     * structure's (its map then not empty, another set's): the step computes the [A, B] modes' fluctuations itself. Its
     * numbers, F included, equal a clean [A, B] chart's.
     */
    @Test
    public void z1SnmvStepComputesItsFluctuationsBesideAnotherSetsMap() throws Exception {
        Prepared ref = prepareKeptChains("chart_z1_ref", true);
        settle(snmv(ref, ref.tunnel, SNMV_AMPLITUDE));
        waitForCharts();
        String clean = values(cached(ref.structure, false));
        Prepared p = prepareKeptChains("chart_z1", false);
        SafePoints.Hold held = heldAt("snmv.mode", p.structure.getName());
        Run r = startSnmv(p);
        assertTrue("the SNMV reached a mode", held.awaitReached(300));
        try {
            trigger(r, () -> chainAAgain(p, true));
            check("the structure's map another set's, not empty (" + NetworkFixture.nma.getFluctMapRawByMode(p.structure).size() + " modes)",
                    !NetworkFixture.nma.getFluctMapRawByMode(p.structure).isEmpty());
        } finally {
            held.release();
        }
        r.watch();
        waitForCharts();
        List<NMADataItem> kept = keptItems(p.structure, p.tunnel, false, SNMV_AMPLITUDE, null);
        check("the [A, B] chart's numbers equal the clean [A, B] chart's (" + values(kept) + " against " + clean + ", F in "
                + withFluctuation(kept) + " of " + kept.size() + " items)", !kept.isEmpty() && clean.equals(values(kept)));
        quiet();
        permits("after");
        finish("z1 SNMV, the step computes its fluctuations beside another set's map", r);
    }

    /**
     * rc252's reviews (b2): the [A, B] fluctuations read for modes 7 to 33 (as the fluctuation chart and colouring read
     * them), then chain A's kept modes and fluctuations taken back by the NMA window, modes 7 to 33 combined: the
     * fluctuations read are chain A's, equal to those read again with nothing kept from before.
     */
    @Test
    public void z2FluctuationsReadAfterATakeBackAreTheSetsOwn() throws Exception {
        Prepared p = prepareKeptChains("chart_z2", true);
        cz.caver.nma.gui.NMATopComponent w = window();
        try {
            combine(p, p.result, 7, 33);
            String before = residueDigest(NetworkFixture.nma.getFluctuationsByStruct(p.structure));
            computeModesInTheWindow(w, p.structure, 0);
            check("the kept [A] modes the latest", NetworkFixture.latest().get(p.structure) == p.keptA);
            combine(p, p.keptA, 7, 33);
            String read = residueDigest(NetworkFixture.nma.getFluctuationsByStruct(p.structure));
            ((Map<?, ?>) field(NetworkFixture.nma, "fluctMapNormalizedCache")).remove(p.structure);
            ((Map<?, ?>) field(NetworkFixture.nma, "fluctMapDisplayCache")).remove(p.structure);
            String fresh = residueDigest(NetworkFixture.nma.getFluctuationsByStruct(p.structure));
            check("the fluctuations read after the take-back are chain A's own (" + read + " against " + fresh + ")", fresh.equals(read));
            check("chain A's differ from the [A, B] ones read before (" + before + ")", !before.equals(fresh));
        } finally {
            retire(w);
        }
        quiet();
        finish("z2 fluctuations read after a take-back are the set's own", null);
    }

    /** A value put into a map field of the controller (the flags the take-back sets). */
    @SuppressWarnings("unchecked")
    private static void setField(Object o, String name, Object key, Object value) throws Exception {
        ((Map<Object, Object>) field(o, name)).put(key, value);
    }

    /**
     * A CNMV that ends after another structure was selected (apply 248's review, its "no F1 path"): nothing of it appears
     * on the other structure: its chart stays in the chart area and its column list is left as it was.
     */
    @Test
    public void v7CnmvEndsAfterAnotherStructureSelected() throws Exception {
        Prepared other = prepare("chart_v7_other");
        settle(cnmv(other, other.tunnel));
        waitForCharts();
        IDataset<?> otherChart = NetworkFixture.nma.getDataset(NMADataType.COMBINE);
        List<NMACombination> otherColumns = cz.caver.nma.NMAController.getNMACombinationListByStruct(other.structure);
        List<NMACombination> otherColumnsBefore = otherColumns == null ? null : new ArrayList<>(otherColumns);
        check("the other structure's CNMV chart shown first", shown(other.structure, true) != null);
        Prepared p = prepare("chart_v7");
        SafePoints.Hold held = heldAt("cnmv.combination", p.structure.getName());
        Run r = startCnmvHeld(p, held);
        trigger(r, () -> {
            RoundTrip.structures.setActiveStructure(other.structure);
            SwingUtilities.invokeAndWait(() -> NetworkFixture.nma.setDataset(NMADataType.COMBINE, otherChart));
        });
        held.release();
        r.watch();
        waitForCharts();
        check("the other structure's CNMV chart still on screen, the same", NetworkFixture.nma.getDataset(NMADataType.COMBINE) == otherChart);
        check("no chart of the structure shown: " + shown(p.structure, true), shown(p.structure, true) == null);
        List<NMACombination> after = cz.caver.nma.NMAController.getNMACombinationListByStruct(other.structure);
        check("the other structure's column list as it was (" + (after == null ? "none" : after.size() + " columns") + ")",
                java.util.Objects.equals(otherColumnsBefore, after == null ? null : new ArrayList<>(after)));
        // what became of the structure's own chart (a note, not a check)
        List<NMACombination> own = cz.caver.nma.NMAController.getNMACombinationListByStruct(p.structure);
        checks.add("(the structure's chart: cached " + (cachedEntry(p.structure, p.tunnel, true, CNMV_AMPLITUDE, p.combined) != null)
                + ", key " + state(p.structure, true, CNMV_AMPLITUDE) + ", its columns " + (own == null ? "none" : own.size())
                + ", stop lines " + (StopWorkTest.stopLines(p.structure.getName(), "CNMV") - r.stopLinesBefore)
                + ", shown lines " + (lines(CNMV_SHOWN, p.structure.getName()) - r.shownBefore) + ")");
        quiet();
        finish("v7 CNMV ends after another structure was selected", r);
    }

    // ---------------------------------------------------------------- the window after a kept chart

    /**
     * The SNMV window's chart panel as the controller reaches it, by the window's id: it keeps what the controller sets on
     * it, the plot's no-data text (a real SingleNMAPlot) and whether its cursors are on, and draws nothing. Window and
     * panel are allocated without their constructors: they listen to nothing and leave nothing on the controllers.
     */
    static final class WatchedSnmvPanel extends cz.caver.nma.gui.SingleNMAPanel {

        volatile boolean cursorsOn;
        volatile org.jfree.chart.JFreeChart chart;

        @Override
        public boolean disableCursors() {
            boolean was = cursorsOn;
            cursorsOn = false;
            return was;
        }

        @Override
        public void enableCursors(boolean restoreVisibility) {
            cursorsOn = true;
        }

        @Override
        public void enableCursors() {
            cursorsOn = true;
        }

        @Override
        public boolean areCursorsEnabled() {
            return cursorsOn;
        }

        @Override
        public org.jfree.chart.JFreeChart getChart() {
            return chart;
        }

        @Override
        public void forceChartRedraw() {
        }

        @Override
        public void chartChanged(org.jfree.chart.event.ChartChangeEvent event) {
        }

        @Override
        public void repaint() {
        }

        @Override
        public void revalidate() {
        }

        @Override
        public void invalidate() {
        }

        @Override
        public void validate() {
        }
    }

    /** The SNMV window around the watched panel: its own refreshes, which read its controls, do nothing. */
    static final class WatchedSnmvWindow extends cz.caver.nma.gui.SingleNMATopComponent {

        @Override
        public void syncModeOptionCombosFromController() {
        }

        @Override
        public void refreshComboBoxes(boolean refreshNmaProperty) {
        }

        @Override
        public void refresh() {
        }
    }

    /** Shows the SNMV window, found by its id until the test ends: its cursors on, its plot fresh. */
    private WatchedSnmvPanel showSnmvWindow() throws Exception {
        Field theUnsafe = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        sun.misc.Unsafe u = (sun.misc.Unsafe) theUnsafe.get(null);
        WatchedSnmvWindow window = (WatchedSnmvWindow) u.allocateInstance(WatchedSnmvWindow.class);
        WatchedSnmvPanel panel = (WatchedSnmvPanel) u.allocateInstance(WatchedSnmvPanel.class);
        panel.cursorsOn = true;
        SwingUtilities.invokeAndWait(() -> panel.chart = new org.jfree.chart.JFreeChart(new cz.caver.nma.gui.SingleNMAPlot(null)));
        Field f = cz.caver.nma.gui.SingleNMATopComponent.class.getDeclaredField("singleNMAPanel2");
        f.setAccessible(true);
        f.set(window, panel);
        RoundTrip.WindowsOfATest.show(window, cz.caver.nma.gui.SingleNMATopComponent.UNIQUE_NAME);
        snmvWindowShown = true;
        return panel;
    }

    /**
     * The computation's own open bars: for SNMV its computing bar and the display indicator (the SNMV path starts it),
     * for CNMV its computing bar (the CNMV path never starts the indicator).
     */
    private static List<String> openChartBars(boolean snmv) throws Exception {
        Class<?> controllerClass = Class.forName("org.netbeans.modules.progress.spi.Controller");
        Object controller = controllerClass.getMethod("getDefault").invoke(null);
        controllerClass.getMethod("runNow").invoke(controller);
        Object model = controllerClass.getMethod("getModel").invoke(controller);
        Object[] handles = (Object[]) model.getClass().getMethod("getHandles").invoke(model);
        List<String> open = new ArrayList<>();
        for (Object h : handles) {
            String n = String.valueOf(h.getClass().getMethod("getDisplayName").invoke(h));
            if (snmv ? n.equals(SNMV_BAR) || n.startsWith("Preparing chart") || n.startsWith("Displaying chart") : n.equals(CNMV_BAR)) {
                open.add(n);
            }
        }
        return open;
    }

    /**
     * After a kept chart's dialog, the window as after a finished computation: the computation's own bars closed (a
     * shown SNMV chart's display indicator waits for a draw that a test JVM never paints, so an earlier SNMV chart's
     * indicator may still be open while a CNMV ends: not counted for CNMV); for SNMV, the display indicator ended, its
     * cursors on and no "Rendering" text on its plot.
     */
    private void afterKept(String what, WatchedSnmvPanel panel) throws Exception {
        waitForCharts();
        boolean snmv = what.startsWith("SNMV");
        List<String> bars = openChartBars(snmv);
        check(what + ": no bar of its own open after the dialog (" + bars.size() + (bars.isEmpty() ? "" : ", the first: " + bars.get(0)) + ")",
                bars.isEmpty());
        if (snmv) {
            check(what + ": the display indicator ended", field(NetworkFixture.nma, "chartDisplayProgress") == null);
        }
        if (panel != null) {
            windowAsAfterAShownChart(what + " after the dialog", panel);
        }
    }

    /** The SNMV window as a shown chart's end leaves it: its cursors on, no "Rendering" text on its plot. */
    private void windowAsAfterAShownChart(String what, WatchedSnmvPanel panel) throws Exception {
        String[] text = new String[1];
        SwingUtilities.invokeAndWait(() -> text[0] = panel.chart.getPlot().getNoDataMessage());
        check(what + ": the SNMV cursors on", panel.cursorsOn);
        check(what + ": no \"Rendering\" text on the SNMV plot (" + text[0] + ")", text[0] == null || !text[0].startsWith("Rendering"));
    }

    // ---------------------------------------------------------------- i, the chart sweep and the screen's steps

    /** While the CNMV conformer sweep runs, a screen step that takes the structure's lock does not wait. */
    @Test
    public void i1ChartSweepHoldsNoLock() throws Exception {
        Prepared p = prepare("chart_i1");
        Run r = new Run(p, true);
        trajectory(p);
        columnSelected(p);
        SafePoints.Hold held = SafePoints.hold("sweep.coefficient", p.structure.getName());
        CountDownLatch ran = new CountDownLatch(1);
        try {
            assertTrue("the CNMV conformer request started", NetworkFixture.nma.computeCombineTrajFromChart() != null);
            assertTrue("the sweep reached its first coefficient", held.awaitReached(300));
            boolean free = RoundTrip.structures.tryLockStructureRead(p.structure);
            if (free) {
                RoundTrip.structures.unlockStructureRead(p.structure);
            }
            check("another thread can take the structure's lock while the sweep runs", free);
            SwingUtilities.invokeLater(() -> {
                RoundTrip.structures.lockStructureWrite(p.structure);
                try {
                    ran.countDown();
                } finally {
                    RoundTrip.structures.unlockStructureWrite(p.structure);
                }
            });
            boolean answered = ran.await(5, TimeUnit.SECONDS);
            check("a screen step taking the structure's write lock ran while the sweep was held (within 5 s)", answered);
        } finally {
            held.release();
        }
        assertTrue("the screen step ran once the sweep went on", ran.await(300, TimeUnit.SECONDS));
        waitUntil(() -> lines("Chart-based computation runnable finished", p.structure.getName()) > 0
                || lines("Chart-based computation runnable finished", null) > 0, 300);
        waitForCharts();
        quiet();
        finish("i1 the chart sweep holds no structure lock", r);
    }

    // ---------------------------------------------------------------- j to m, the gate ranking (B2e)

    /** The column the tests select: modes 7 to 12, alternate signs (7 +, 8 -, ...). */
    private static final String ALTERNATE = "7,-8,9,-10,11,-12";

    /**
     * j1 (check 119, finding A): a CNMV column selected, a gate ranking that finishes, then the conformer button: it sweeps
     * the selected column's own signs (it swept the ranking's last mask, the combination's leftover phases).
     */
    @Test
    public void j1RankingThenConformerSweepsTheColumn() throws Exception {
        Prepared p = prepare("rank_j1");
        trajectory(p);
        columnSelected(p);
        Ranking k = new Ranking(0).start(p);
        check("the ranking ended", k.end());
        waitForCharts();
        conformer(p);
        String label = NetworkFixture.nma.getActiveTrajectoryModes(p.structure);
        check("the conformer swept the selected column's signs " + ALTERNATE + " (" + label + ")", ALTERNATE.equals(label));
        quiet();
        finish("j1 ranking, then the conformer button", null);
    }

    /**
     * j2: after a ranking that finishes, is stopped by the bar's Cancel, is superseded, or ends with the structure's
     * removal, the combination's modes and phases, the trajectory's amplitude and the structure's CNMV column are as
     * they were before it.
     */
    @Test
    public void j2RankingLeavesTheUsersState() throws Exception {
        for (String end : new String[]{"finished", "Cancel", "superseded", "removed"}) {
            Prepared p = prepare("rank_j2_" + end.toLowerCase(java.util.Locale.ROOT));
            ModeTrajectory t = trajectory(p);
            NMACombination combination = NetworkFixture.nma.getActiveCombinationByStruct(p.structure);
            combination.setPhases(new ArrayList<>(Arrays.asList(-1f, 1f, 1f, -1f, 1f, 1f)));
            t.setConformerAmplitude(3.5f);
            columnSelected(p);
            NMACombination column = NetworkFixture.nma.getActiveCnmvPhaseSelection(p.structure);
            // a removed structure has no holders left to compare: its combination and trajectory are compared
            boolean holders = !end.equals("removed");
            String before = userState(p, t, combination, column, holders);
            Ranking k = new Ranking(end.equals("finished") ? 0 : 3).start(p);
            Ranking second = null;
            if (!end.equals("finished")) {
                k.awaitHeld();
                if (end.equals("Cancel")) {
                    k.run.cancel();
                } else if (end.equals("superseded")) {
                    second = new Ranking(0).start(p);
                } else {
                    NetworkFixture.close(p.structure);
                }
            }
            check(end + ": the ranking ended", k.end());
            if (second != null) {
                check(end + ": the second ranking ended", second.end());
            }
            waitForCharts();
            String after = userState(p, t, combination, column, holders);
            check(end + ": the user's combination, amplitude and column are as before (" + before + " | " + after + ")",
                    before.equals(after));
        }
        quiet();
        finish("j2 the ranking leaves the user's state", null);
    }

    /**
     * j3: the combination replaced mid-run (a mode added; another combination made active): the ranking stops with a
     * reason line; no table is shown or stored.
     */
    @Test
    public void j3RankingStopsWhenItsCombinationIsReplaced() throws Exception {
        for (String change : new String[]{"a mode added", "another combination"}) {
            Prepared p = prepare("rank_j3_" + (change.startsWith("a") ? "added" : "other"));
            trajectory(p);
            int reasons = StopWorkTest.stopLines(p.structure.getName(), "gate ranking");
            Ranking k = new Ranking(3).start(p);
            k.awaitHeld();
            if (change.startsWith("a")) {
                NetworkFixture.nma.addModeInActiveCombinationOrCreate(p.structure,
                        Collections.singletonList(NetworkFixture.mode(p.result, 13)));
            } else {
                java.util.LinkedHashSet<NMA> four = new java.util.LinkedHashSet<>();
                for (int m = 7; m <= 10; m++) {
                    four.add(NetworkFixture.mode(p.result, m));
                }
                NetworkFixture.nma.setActiveCombinationByStruct(p.structure, new NMACombination(
                        NetworkFixture.nma.generateNMACombinationId(), p.structure, four, java.awt.Color.CYAN), true, false);
            }
            check(change + ": the ranking ended", k.end());
            waitForCharts();
            check(change + ": no table stamped", !k.run.isStamped());
            check(change + ": no table stored", NetworkFixture.nma.getGateScanTableByStruct(p.structure) == null);
            int n = StopWorkTest.stopLines(p.structure.getName(), "gate ranking") - reasons;
            check(change + ": one stop line naming the structure (" + n + ")", n == 1);
        }
        quiet();
        finish("j3 the ranking stops when its combination is replaced", null);
    }

    /** k1 (B2c's a): the structure removed mid-run. */
    @Test
    public void k1RankingStructureRemoved() throws Exception {
        Prepared p = prepare("rank_k1");
        trajectory(p);
        Ranking k = rankingHeld(p);
        NetworkFixture.close(p.structure);
        rankingStopped(p, k, "k1");
        finish("k1 ranking, structure removed", null);
    }

    /**
     * k2 (B2c's b): a superseding request while the ranking runs: the first ends before the second starts, and only the
     * second's table is stored, made with the second's own combination (its labels).
     */
    @Test
    public void k2RankingSuperseded() throws Exception {
        Prepared p = prepare("rank_k2");
        trajectory(p);
        Ranking first = rankingHeld(p);
        // the second request ranks modes 7 to 11: its table's labels are its own
        java.util.LinkedHashSet<NMA> five = new java.util.LinkedHashSet<>();
        for (int m = 7; m <= 11; m++) {
            five.add(NetworkFixture.mode(p.result, m));
        }
        NMACombination second = new NMACombination(NetworkFixture.nma.generateNMACombinationId(), p.structure, five,
                java.awt.Color.CYAN);
        NetworkFixture.nma.setActiveCombinationByStruct(p.structure, second, true, false);
        Ranking k = new Ranking(0).start(p);
        check("the first ranking ended", first.end());
        check("the second ranking ended", k.end());
        waitForCharts();
        check("the first stamped nothing", !first.run.isStamped());
        check("the second stamped its table", k.run.isStamped());
        GateScanTable table = NetworkFixture.nma.getGateScanTableByStruct(p.structure);
        check("the stored table is the second's, modes 7 to 11 (" + (table == null ? "none" : table.getRows().size() + " rows")
                + ")", table != null && table.getRows().size() == 16);
        check("the first ended before the second's first combination (" + first.endedAt + " < " + k.firstCombinationAt
                + ")", first.endedAt > 0 && k.firstCombinationAt > 0 && first.endedAt < k.firstCombinationAt);
        check("one stop line for the first", StopWorkTest.stopLines(p.structure.getName(), "gate ranking") == 1);
        rankingState(p, "k2");
        quiet();
        finish("k2 ranking, superseded", null);
    }

    /** k3 (B2c's c): quitting mid-run. */
    @Test
    public void k3RankingQuit() throws Exception {
        Prepared p = prepare("rank_k3");
        trajectory(p);
        Ranking k = rankingHeld(p);
        quit();
        rankingStopped(p, k, "k3");
        finish("k3 ranking, quit", null);
    }

    /** k4 (B2c's c): a workspace load mid-run. */
    @Test
    public void k4RankingWorkspaceLoad() throws Exception {
        Prepared p = prepare("rank_k4");
        trajectory(p);
        Ranking k = rankingHeld(p);
        Thread loading = new Thread(() -> {
            try {
                load();
            } catch (Exception e) {
                FAILURES.add("load: " + e);
            }
        }, "rank-k4-load");
        loading.start();
        long end = System.currentTimeMillis() + 60_000;
        while (!NetworkFixture.nma.isWorkspaceLoadInProgress() && loading.isAlive() && System.currentTimeMillis() < end) {
            Thread.sleep(5);
        }
        rankingStopped(p, k, "k4");
        loading.join(300_000);
        finish("k4 ranking, workspace load", null);
    }

    /** k5 (B2c's d): the bar's Cancel stops only that ranking: another structure's ranking queued behind it runs. */
    @Test
    public void k5RankingBarCancel() throws Exception {
        Prepared p = prepare("rank_k5");
        trajectory(p);
        Prepared q = prepare("rank_k5_other");
        trajectory(q);
        RoundTrip.structures.setActiveStructure(p.structure);
        Ranking k = rankingHeld(p);
        Ranking other = new Ranking(0).start(q);
        k.run.cancel();
        rankingStopped(p, k, "k5");
        check("the other structure's ranking ended", other.end());
        check("the other structure's ranking stamped its table", other.run.isStamped()
                && NetworkFixture.nma.getGateScanTableByStruct(q.structure) != null);
        finish("k5 ranking, the bar's Cancel", null);
    }

    /**
     * l1: the two holders of a column agree. The chart's column selected as a header click selects it; then a ranking,
     * a combination change made without an event (as the cross-structure copy and SignScanChainBatch make it), or a
     * chain change: the chart shows a column only if the controller holds it for the structure (the mode panel's readout
     * and the tunnel colouring read the controller's). A change of the combination leaves no column in either.
     */
    @Test
    public void l1TheTwoHoldersOfAColumnAgree() throws Exception {
        for (String change : new String[]{"a ranking", "a change without an event", "a chain change"}) {
            Prepared p = prepare("rank_l1_" + change.length());
            trajectory(p);
            settle(cnmv(p, p.tunnel));
            NMACombination column = chartColumn(p);
            assertNotNull(change + ": a column on the chart", column);
            SwingUtilities.invokeAndWait(() -> column.setSelection(true));
            flushScreen();
            check(change + ": before, the controller holds the chart's column",
                    NetworkFixture.nma.getActiveCnmvPhaseSelection(p.structure) == column);
            if (change.equals("a ranking")) {
                check(change + ": the ranking ended", new Ranking(0).start(p).end());
            } else if (change.equals("a change without an event")) {
                java.util.LinkedHashSet<NMA> four = new java.util.LinkedHashSet<>();
                for (int m = 7; m <= 10; m++) {
                    four.add(NetworkFixture.mode(p.result, m));
                }
                NetworkFixture.nma.setActiveCombinationByStruct(p.structure, new NMACombination(
                        NetworkFixture.nma.generateNMACombinationId(), p.structure, four, java.awt.Color.CYAN), false, false);
            } else {
                Field single = cz.caver.nma.NMAController.class.getDeclaredField("activeModeStructMap");
                single.setAccessible(true);
                ((Map<?, ?>) single.get(NetworkFixture.nma)).remove(p.structure);
                NetworkFixture.nma.updateActiveModeReferencesForChain(p.structure, p.result);
            }
            waitForCharts();
            flushScreen();
            Set<NMACombination> shown = chartSelected(p.structure);
            NMACombination held = NetworkFixture.nma.getActiveCnmvPhaseSelection(p.structure);
            check(change + ": the chart shows a column only if the controller holds it (chart " + shown.size()
                    + ", controller " + (held == null ? "none" : "one") + ")",
                    shown.isEmpty() || (shown.size() == 1 && shown.contains(held)));
            if (change.equals("a ranking")) {
                check(change + ": both still hold the column", shown.contains(column) && held == column);
            } else {
                check(change + ": the combination changed, so neither holds a column", shown.isEmpty() && held == null);
            }
            NetworkFixture.close(p.structure);
            waitForCharts();
        }
        quiet();
        finish("l1 the two holders of a column agree", null);
    }

    /** m1 (2g): the ranking's table on one fixture, printed bit for bit, to compare the tip's with the change's. */
    @Test
    public void m1RankingTableRegression() throws Exception {
        Prepared p = prepare("rank_m1");
        trajectory(p);
        Ranking k = new Ranking(0).start(p);
        check("the ranking ended", k.end());
        check("the ranking stamped its table", k.run.isStamped());
        out.println("RANKTABLE|" + rankingTable(NetworkFixture.nma.getGateScanTableByStruct(p.structure)));
        System.out.println("RANKTABLE|" + rankingTable(NetworkFixture.nma.getGateScanTableByStruct(p.structure)));
        quiet();
        finish("m1 the ranking's table", null);
    }

    /**
     * t63 (apply 126, T63): the gate ranking's sign twins. A fresh ranking of a prepared outp with its CNMV chart on
     * screen and the gate order on: of two columns with one gate-scan row (sign twins: one key, one opening) the one
     * whose lowest mode number has the positive sign stands first, as the paper names combinations; every other tie
     * stands by ascending signed mode list. Two runs give one order. A digest over every column's signed modes, gate
     * radius, opening and its row's rank is printed, the same whatever order the twins stand in.
     */
    @Test
    public void t63SignTwinsPositiveLowestModeFirst() throws Exception {
        List<String> orders = new ArrayList<>();
        for (int run = 0; run < 2; run++) {
            Prepared p = prepare("rank_t63_" + run);
            trajectory(p);
            settle(cnmv(p, p.tunnel));
            waitForCharts();
            Ranking k = new Ranking(0).start(p);
            check("t63 run " + run + ": the ranking ended", k.end());
            waitForCharts();
            check("t63 run " + run + ": the ranking stamped its table", k.run.isStamped());
            NetworkFixture.nma.setCnmvOrderByGateOpening(true);
            GateScanTable table = NetworkFixture.nma.getGateScanTableByStruct(p.structure);
            IDataset<?> d = NetworkFixture.nma.getDataset(NMADataType.COMBINE);
            check("t63 run " + run + ": the CNMV chart is a combination dataset", d instanceof cz.caver.nma.NMACombinationDataset);
            cz.caver.nma.NMACombinationDataset cd = (cz.caver.nma.NMACombinationDataset) d;
            List<String> rowOrder = new ArrayList<>();
            List<String> columns = new ArrayList<>();
            List<String> keys = new ArrayList<>();
            List<Boolean> rowed = new ArrayList<>();
            List<String> digestLines = new ArrayList<>();
            for (Object key : cd.getColumnKeys()) {
                Object item = cd.getColumnKeyDataItem((cz.caver.visualization.properties.PropertyValue_OLD) key);
                if (!(item instanceof NMACombination)) {
                    continue;
                }
                NMACombination c = (NMACombination) item;
                List<Integer> signed = t63Signed(c);
                String folded = GateScanTable.foldedKey(c);
                cz.caver.nma.StorableGateScanRow row = table == null ? null : table.getRow(folded);
                if (row != null && !rowOrder.contains(folded)) {
                    rowOrder.add(folded);
                }
                columns.add(signed.toString());
                keys.add(folded);
                rowed.add(row != null);
                digestLines.add(signed + "|" + (row == null ? "-" : row.gateRadius + "|" + row.openingPct) + "|"
                        + (row == null ? "-" : String.valueOf(rowOrder.indexOf(folded))));
            }
            check("t63 run " + run + ": 64 columns (" + columns.size() + ")", columns.size() == 64);
            List<String> wrong = new ArrayList<>();
            for (int i = 0; i + 1 < columns.size(); i++) {
                if (keys.get(i).equals(keys.get(i + 1)) && rowed.get(i) && rowed.get(i + 1)) {
                    boolean firstPositive = columns.get(i).startsWith("[") && !columns.get(i).startsWith("[-");
                    if (!firstPositive) {
                        wrong.add(columns.get(i) + " before " + columns.get(i + 1));
                    }
                }
            }
            check("t63 run " + run + ": twins stand with the positive lowest mode first (" + wrong.size() + " not: "
                    + wrong + ")", wrong.isEmpty());
            Collections.sort(digestLines);
            out.println("T63|run " + run + "|order " + columns);
            System.out.println("T63|run " + run + "|first four " + columns.subList(0, Math.min(4, columns.size())));
            System.out.println("T63|run " + run + "|digest " + sha256(String.join("\n", digestLines)).substring(0, 16)
                    + " over " + digestLines.size() + " columns");
            orders.add(String.join(";", columns));
            NetworkFixture.nma.setCnmvOrderByGateOpening(false);
            NetworkFixture.close(p.structure);
            waitForCharts();
        }
        check("t63: two runs give one order", orders.get(0).equals(orders.get(1)));
        quiet();
        finish("t63 sign twins positive lowest mode first", null);
    }

    /** A column's modes in ascending mode number, each with its sign (its phase paired with its mode by position). */
    private static List<Integer> t63Signed(NMACombination c) {
        List<NMA> modes = new ArrayList<>(c.getNmaSet());
        List<Float> phases = c.getPhases();
        List<int[]> pairs = new ArrayList<>();
        for (int i = 0; i < modes.size(); i++) {
            Float ph = phases != null && i < phases.size() ? phases.get(i) : null;
            pairs.add(new int[]{modes.get(i).getNumber(), ph != null && !Float.isNaN(ph) && ph >= 0f ? 1 : -1});
        }
        pairs.sort(java.util.Comparator.comparingInt(x -> x[0]));
        List<Integer> signed = new ArrayList<>();
        for (int[] x : pairs) {
            signed.add(x[0] * x[1]);
        }
        return signed;
    }

    private static String sha256(String text) throws Exception {
        byte[] h = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
        StringBuilder b = new StringBuilder();
        for (byte x : h) {
            b.append(String.format("%02x", x));
        }
        return b.toString();
    }

    /**
     * n1 (B2e-2, B2e's finding A): the conformer button pressed while a gate ranking of the same structure sweeps its
     * trajectory. A trajectory keeps its running sweep's inputs, token and frames in its own fields, so two sweeps at
     * once overwrote each other's. The ranking's table equals its run alone, bit for bit, and the conformer is refused
     * with a stop line, nothing of it shown.
     */
    @Test
    public void n1ConformerDuringARankingOfTheSameStructure() throws Exception {
        Prepared p = prepare("rank_n1");
        trajectory(p);
        columnSelected(p);
        Ranking alone = new Ranking(0).start(p);
        check("the ranking alone ended", alone.end());
        waitForCharts();
        String aloneTable = rankingTable(NetworkFixture.nma.getGateScanTableByStruct(p.structure));
        String labelBefore = NetworkFixture.nma.getActiveTrajectoryModes(p.structure);
        int stops = StopWorkTest.stopLines(p.structure.getName(), "trajectory");
        SafePoints.Hold sweeping = SafePoints.hold("sweep.coefficient", p.structure.getName());
        Ranking k = new Ranking(0).start(p);
        assertTrue("the ranking's sweep is held", sweeping.awaitReached(300));
        // the conformer request, held before its screen step if it sweeps beside the ranking
        SafePoints.Hold beforeApply = SafePoints.hold("chart.before-apply", p.structure.getName());
        Promise<?> conformer = NetworkFixture.nma.computeCombineTrajFromChart();
        assertNotNull("the conformer request started", conformer);
        boolean swept = false;
        long end = System.currentTimeMillis() + 300_000;
        while (System.currentTimeMillis() < end) {
            if (StopWorkTest.stopLines(p.structure.getName(), "trajectory") > stops) {
                break;
            }
            if (beforeApply.awaitReached(0)) {
                swept = true;
                break;
            }
            Thread.sleep(20);
        }
        sweeping.release();
        check("the ranking ended", k.end());
        beforeApply.release();
        settle(conformer);
        String bothTable = rankingTable(NetworkFixture.nma.getGateScanTableByStruct(p.structure));
        check("the ranking's table equals its run alone (" + aloneTable + " | " + bothTable + ")", aloneTable.equals(bothTable));
        int stopped = StopWorkTest.stopLines(p.structure.getName(), "trajectory") - stops;
        check("the conformer was refused with one stop line (" + stopped + (swept ? "; it swept beside the ranking" : "") + ")",
                stopped == 1 && !swept);
        String label = NetworkFixture.nma.getActiveTrajectoryModes(p.structure);
        check("nothing of the refused conformer shown (label " + labelBefore + " | " + label + ")",
                java.util.Objects.equals(labelBefore, label));
        quiet();
        finish("n1 the conformer during a ranking of the same structure", null);
    }

    /** A gate ranking of the structure's active combination through submitRanking, held at a combination until released. */
    // ---------------------------------------------------------------- o, the Suggest (B2d): Combination and Modes

    static final String SUGGEST_BAR = "Computing composition suggestions";
    static final String COMPOSITION = "Suggestion-COMPOSITION_SUGGESTION";
    static final String ENHANCEMENT = "Suggestion-ENHANCEMENT_SUGGESTION";
    /** Suggest Combination held before Tier 1 and inside Tier 2's loop; Suggest Modes before its loop. */
    static final String[] SUGGEST_POINTS = {"suggest.tier1", "suggest.tier2", "suggest.modes"};

    /** o1 (B2c's a): the structure removed mid-run. */
    @Test
    public void o1SuggestStructureRemoved() throws Exception {
        for (String point : SUGGEST_POINTS) {
            Prepared p = prepare("sug_o1_" + point.substring(8));
            Suggest g = new Suggest(p, point).start(null);
            NetworkFixture.close(p.structure);
            suggestStopped(p, g, "o1 " + point);
            Map<?, ?> residues = (Map<?, ?>) field(NetworkFixture.nma, "sphereResidueMapByStruct");
            check("o1 " + point + ": no sphere residue map kept for the removed structure", !residues.containsKey(p.structure));
        }
        finish("o1 Suggest, structure removed", null);
    }

    /**
     * o2 (B2c's b): a superseding request. Suggest Combination: an Automatic request held, then a Cα-only one; Suggest
     * Modes: mode 11's held, then mode 12's. The first ends before the second works, and only the second's proposal is
     * stored, with its own inputs' labels.
     */
    @Test
    public void o2SuggestSuperseded() throws Exception {
        for (String point : new String[]{"suggest.tier1", "suggest.modes"}) {
            boolean modes = point.equals("suggest.modes");
            Prepared p = prepare("sug_o2_" + point.substring(8));
            Suggest first = new Suggest(p, point).start(null);
            if (modes) {
                NetworkFixture.nma.setActiveModeByStruct(p.structure, NetworkFixture.mode(p.result, 12), false);
            }
            Promise<Void> second = suggest(p, modes, calphaOnly());
            // two workers at work at once while the first is held, if the second does not wait for it; the sampling
            // ends once the second is seen waiting for the first's end (it cannot work beside it from there)
            long end = System.currentTimeMillis() + 3000;
            while (System.currentTimeMillis() < end) {
                first.mostAtOnce = Math.max(first.mostAtOnce, first.working());
                if (waitingForStoppedWork()) {
                    break;
                }
                Thread.sleep(2);
            }
            first.release();
            first.watchOverlap = true;
            first.watch();
            settle(second);
            String t = "o2 " + point + ": ";
            check(t + "the first worker ended before the second worked (S3; most at once " + first.mostAtOnce
                    + (first.overlapSeen == null ? "" : ", seen:" + first.overlapSeen) + ")", first.mostAtOnce <= 1);
            int n = StopWorkTest.stopLines(p.structure.getName(), "Suggest") - first.stopLinesBefore;
            check(t + "one stop line, the first's (" + n + ")", n == 1);
            if (modes) {
                check(t + "no proposal of the first request (mode 11)", NetworkFixture.nma.getEnhancementResult(p.structure,
                        p.tunnel.getInternalId(), NetworkFixture.mode(p.result, 11).getNumber()) == null);
                cz.caver.nma.EnhancementResult r = NetworkFixture.nma.getEnhancementResult(p.structure, p.tunnel.getInternalId(),
                        NetworkFixture.mode(p.result, 12).getNumber());
                check(t + "the second's proposal stored, with its own mode", r != null
                        && r.getSelectedModeNumber() == NetworkFixture.mode(p.result, 12).getNumber());
            } else {
                cz.caver.nma.SuggestionResult r = NetworkFixture.nma.getSuggestionResult(p.structure);
                check(t + "the proposal stored is the second's, Cα-only, for its tunnel ("
                        + (r == null ? "none" : r.getAlgorithmMode() + ", " + r.getTunnelName()) + ")", r != null
                        && r.getAlgorithmMode() == cz.caver.nma.computation.SuggestionSettings.AlgorithmMode.CALPHA_ONLY
                        && r.getTunnelInternalId() == p.tunnel.getInternalId());
            }
            check(t + "the first's handle is not COMPLETED (" + (first.handle == null ? "none" : first.handle.getState()) + ")",
                    first.handle != null && first.handle.getState() != ComputationHandle.State.COMPLETED);
            suggestState(p, t);
            quiet();
        }
        finish("o2 Suggest, superseded", null);
    }

    /**
     * True while a worker waits in waitForStoppedWork on a stopped computation's end (o2's second request): inside its
     * wait on the end (CompletableFuture.get), so a worker only passing through, with nothing to wait for, is not seen.
     */
    private static boolean waitingForStoppedWork() {
        for (StackTraceElement[] stack : Thread.getAllStackTraces().values()) {
            for (int i = 0; i < stack.length; i++) {
                if (stack[i].getMethodName().equals("waitForStoppedWork")
                        && stack[i].getClassName().equals("cz.caver.nma.NMAController")) {
                    for (int j = 0; j < i; j++) {
                        if (stack[j].getClassName().equals("java.util.concurrent.CompletableFuture")) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    /** o3 (B2c's c): quitting mid-run. */
    @Test
    public void o3SuggestQuit() throws Exception {
        for (String point : new String[]{"suggest.tier1", "suggest.modes"}) {
            Prepared p = prepare("sug_o3_" + point.substring(8));
            Suggest g = new Suggest(p, point).start(null);
            quit();
            suggestStopped(p, g, "o3 " + point);
        }
        finish("o3 Suggest, quit", null);
    }

    /** o4 (B2c's c): a workspace load mid-run; nothing is stored after it. */
    @Test
    public void o4SuggestWorkspaceLoad() throws Exception {
        Prepared p = prepare("sug_o4");
        Suggest g = new Suggest(p, "suggest.tier1").start(null);
        Thread loading = new Thread(() -> {
            try {
                load();
            } catch (Exception e) {
                FAILURES.add("load: " + e);
            }
        }, "sug-o4-load");
        loading.start();
        long end = System.currentTimeMillis() + 60_000;
        while (!NetworkFixture.nma.isWorkspaceLoadInProgress() && loading.isAlive() && System.currentTimeMillis() < end) {
            Thread.sleep(5);
        }
        suggestStopped(p, g, "o4");
        loading.join(300_000);
        check("o4: no proposal stored after the load: " + suggestStored(p), suggestStored(p).isEmpty());
        finish("o4 Suggest, workspace load", null);
    }

    /**
     * o5 (B2c's d): the bar's Cancel of one Suggest Combination ends that one only: another structure's Suggest Modes,
     * running beside it, gives its proposal.
     */
    @Test
    public void o5SuggestBarCancel() throws Exception {
        Prepared p = prepare("sug_o5");
        Prepared q = prepare("sug_o5_other");
        // a Suggest runs on a selected structure: both selected, as a user would select them
        RoundTrip.structures.setActiveStructure(p.structure);
        RoundTrip.structures.addActiveStructure(q.structure);
        Suggest g = new Suggest(p, "suggest.tier1").start(null);
        Suggest other = new Suggest(q, "suggest.modes").start(null);
        cancelBar(SUGGEST_BAR);
        other.release();
        settle(other.promise);
        other.watch();
        check("o5: the other structure's Suggest Modes gave its proposal", NetworkFixture.nma.getEnhancementResult(q.structure,
                q.tunnel.getInternalId(), NetworkFixture.mode(q.result, 11).getNumber()) != null);
        check("o5: the other structure's Suggest was not stopped", StopWorkTest.stopLines(q.structure.getName(), "Suggest") == 0);
        suggestStopped(p, g, "o5");
        // one structure selected for the close (the headless renderer cannot unselect one of two)
        RoundTrip.structures.clearActiveStructures();
        RoundTrip.structures.setActiveStructure(p.structure);
        finish("o5 Suggest, the bar's Cancel", null);
    }

    /**
     * o6 (B2c-4, finding F): a Cancel while the Suggest waits for the residue masses' preload ends the wait, the preload
     * still running; no interrupt.
     */
    @Test
    public void o6SuggestCancelInTheMassesWait() throws Exception {
        Prepared p = prepare("sug_o6");
        SphereMapsUsersTest.massMaps().remove(p.structure);
        Suggest g = new Suggest(p, null);
        g.stopLinesBefore = StopWorkTest.stopLines(p.structure.getName(), "Suggest");
        Map<String, Double> unread = SphereMapsUsersTest.holdPreload();
        try {
            g.promise = suggest(p, false, null);
            Thread worker = SphereMapsUsersTest.waitingForMasses(300);
            assertNotNull("the Suggest waits for the masses' preload", worker);
            g.runClass = runClassOf(worker.getStackTrace());
            g.handle = handle(p.structure, COMPOSITION);
            NetworkFixture.nma.cancelSuggestionComputation(p.structure);
            long end = System.currentTimeMillis() + 10_000;
            boolean waiting = true;
            while (waiting && System.currentTimeMillis() < end) {
                waiting = false;
                for (StackTraceElement f : worker.getStackTrace()) {
                    waiting |= f.getMethodName().equals("awaitMassPreload");
                }
                Thread.sleep(20);
            }
            check("o6: the Cancel ended the masses' wait within 10 s, the preload still running", !waiting);
        } finally {
            SphereMapsUsersTest.releasePreload(unread);
        }
        suggestStopped(p, g, "o6");
        finish("o6 Suggest, Cancel in the masses' wait", null);
    }

    /**
     * o7 (B2c-4, finding E): after a preload that failed, the Suggest stops with its reason line and ends as stopped,
     * not as a failed computation with an error report.
     */
    @Test
    public void o7SuggestFailedPreloadIsAStop() throws Exception {
        Prepared p = prepare("sug_o7");
        SphereMapsUsersTest.massMaps().remove(p.structure);
        int stops = StopWorkTest.stopLines(p.structure.getName(), "Suggest");
        java.util.concurrent.atomic.AtomicReference<Throwable> ended = new java.util.concurrent.atomic.AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);
        Map<String, Double> unread = SphereMapsUsersTest.holdPreload();
        try {
            // the preload has ended, failed: its end flag set with only part of the masses read
            SphereMapsUsersTest.preloadEnded().set(true);
            Promise<Void> s = suggest(p, false, null);
            s.whenComplete((r, t) -> {
                ended.set(t);
                done.countDown();
            });
            assertTrue("the Suggest ended", done.await(300, TimeUnit.SECONDS));
            // its worker logs its stop as it ends
            waitUntil(() -> StopWorkTest.stopLines(p.structure.getName(), "Suggest") > stops, 10);
        } finally {
            SphereMapsUsersTest.releasePreload(unread);
        }
        Throwable t = ended.get();
        // as the window reads it (SingleNMATopComponent.handleSuggestionError): a cancellation shows no error dialog
        boolean stopped = t instanceof java.util.concurrent.CancellationException
                || (t != null && t.getCause() instanceof java.util.concurrent.CancellationException);
        check("o7: the Suggest ended as stopped, not failed (" + t + ")", stopped);
        String lines = RoundTrip.linesWith("Stopped Suggest of " + p.structure.getName());
        int n = StopWorkTest.stopLines(p.structure.getName(), "Suggest") - stops;
        check("o7: one stop line naming the residue masses (" + n + ": " + lines + ")", n == 1 && lines.contains("residue masses"));
        check("o7: no proposal stored: " + suggestStored(p), suggestStored(p).isEmpty());
        check("o7: no mass map kept", !SphereMapsUsersTest.massMaps().containsKey(p.structure));
        suggestState(p, "o7: ");
        quiet();
        finish("o7 Suggest, a failed preload", null);
    }

    /** o8 (B2c's g): a Suggest stopped mid-way (in Tier 2), then the same request: equal to its clean run, bit for bit. */
    @Test
    public void o8SuggestStoppedThenSame() throws Exception {
        Prepared p = prepare("sug_o8");
        ComputationHandle[] clean = new ComputationHandle[1];
        String alone = suggestDigest(p, clean);
        check("o8: the clean run's handle is COMPLETED (" + (clean[0] == null ? "none" : clean[0].getState()) + ")",
                clean[0] != null && clean[0].getState() == ComputationHandle.State.COMPLETED);
        NetworkFixture.nma.clearSuggestionResult(p.structure, p.tunnel.getInternalId());
        Suggest g = new Suggest(p, "suggest.tier2").start(null);
        NetworkFixture.nma.cancelSuggestionComputation(p.structure);
        suggestStopped(p, g, "o8");
        String again = suggestDigest(p, null);
        check("o8: the same request after the stopped one equals its clean run (" + alone + ", " + again + ")", alone.equals(again));
        finish("o8 Suggest, stopped then the same", null);
    }

    /**
     * o9 (B2c's h): a proposal requested for one tunnel and finished after the user made another tunnel active is stored
     * only under its own tunnel, with its own labels, or not at all; nothing under the new tunnel.
     */
    @Test
    public void o9SuggestTunnelChanged() throws Exception {
        for (String point : new String[]{"suggest.tier1", "suggest.modes"}) {
            boolean modes = point.equals("suggest.modes");
            Prepared p = prepare("sug_o9_" + point.substring(8));
            Tunnel second = secondTunnel(p);
            Suggest g = new Suggest(p, point).start(null);
            NetworkFixture.nma.setActiveTunnel(second, true);
            g.release();
            settle(g.promise);
            g.watch();
            String t = "o9 " + point + ": ";
            if (modes) {
                int mode = NetworkFixture.mode(p.result, 11).getNumber();
                check(t + "nothing under the new tunnel", NetworkFixture.nma.getEnhancementResult(p.structure, second.getInternalId(), mode) == null);
                cz.caver.nma.EnhancementResult r = NetworkFixture.nma.getEnhancementResult(p.structure, p.tunnel.getInternalId(), mode);
                check(t + "under its own tunnel, its own labels or none", r == null || r.getTunnelInternalId() == p.tunnel.getInternalId());
                check(t + "a discarded run keeps no proposals (" + NetworkFixture.nma.getNmaCombinationMapByStruct(p.structure) + ")",
                        r != null || !NetworkFixture.nma.nmaCombinationMapByStruct.containsKey(p.structure));
            } else {
                check(t + "nothing under the new tunnel", NetworkFixture.nma.getSuggestionResult(p.structure, second.getInternalId()) == null);
                cz.caver.nma.SuggestionResult r = NetworkFixture.nma.getSuggestionResult(p.structure, p.tunnel.getInternalId());
                check(t + "under its own tunnel, its own labels or none (" + (r == null ? "none" : r.getTunnelName()) + ")",
                        r == null || (r.getTunnelInternalId() == p.tunnel.getInternalId() && r.getTunnelName().equals(p.tunnel.getName())));
            }
            suggestState(p, t);
            quiet();
        }
        finish("o9 Suggest, tunnel changed", null);
    }

    /** A Suggest request (Combination, Automatic unless settings are given; or Modes, mode 11 selected), as the window asks. */
    static Promise<Void> suggest(Prepared p, boolean modes, cz.caver.nma.computation.SuggestionSettings settings) {
        NetworkFixture.nma.setAmplitude2SliderValue(5f);
        NetworkFixture.nma.setModeSliderValue(MODE_RANGE);
        NetworkFixture.nma.testModeExploration(p.structure, false);
        if (modes) {
            // the modes in vibrational form, as an earlier chart leaves them in the application (Suggest Modes does not
            // convert them itself, and gives an empty ranking for raw modes)
            NetworkFixture.nma.ensureModesVibrational(p.result.getNMAs().getNMAList(), p.result.getNMAs());
            if (NetworkFixture.nma.getActiveModeByStruct(p.structure) == null) {
                NetworkFixture.nma.setActiveModeByStruct(p.structure, NetworkFixture.mode(p.result, 11), false);
            }
            List<String> names = NetworkFixture.chosenChains(p.structure);
            List<Chain> chains = p.structure.getChains().stream().filter(c -> names.contains(c.getIdentifier()))
                    .collect(Collectors.toList());
            return NetworkFixture.nma.suggestEnhanceChartTunnelSecure(p.result, chains, p.tunnel);
        }
        return NetworkFixture.nma.suggestCompositionChartTunnelSecure(p.result, p.tunnel, settings != null ? settings
                : new cz.caver.nma.computation.SuggestionSettings.Builder()
                        .algorithmMode(cz.caver.nma.computation.SuggestionSettings.AlgorithmMode.AUTOMATIC).build());
    }

    private static cz.caver.nma.computation.SuggestionSettings calphaOnly() {
        return new cz.caver.nma.computation.SuggestionSettings.Builder()
                .algorithmMode(cz.caver.nma.computation.SuggestionSettings.AlgorithmMode.CALPHA_ONLY).build();
    }

    /** A clean Suggest Combination to its end: its ranking's modes and scores (bits), digested; its handle given back. */
    private String suggestDigest(Prepared p, ComputationHandle[] handleOut) throws Exception {
        Promise<Void> s = suggest(p, false, null);
        if (handleOut != null) {
            handleOut[0] = handle(p.structure, COMPOSITION);
        }
        s.get(300, TimeUnit.SECONDS);
        cz.caver.nma.SuggestionResult r = NetworkFixture.nma.getSuggestionResult(p.structure);
        assertNotNull("the Suggest's result", r);
        StringBuilder b = new StringBuilder();
        for (Map.Entry<NMA, Double> e : r.getRankedModesAsLinkedHashMap().entrySet()) {
            b.append(e.getKey().getNumber()).append('=').append(Long.toHexString(Double.doubleToLongBits(e.getValue()))).append(' ');
        }
        return r.getRankedModesAsLinkedHashMap().size() + " " + digest(b.toString());
    }

    private static String digest(String text) throws Exception {
        byte[] d = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
        StringBuilder h = new StringBuilder();
        for (int i = 0; i < 8; i++) {
            h.append(String.format("%02x", d[i]));
        }
        return h.toString();
    }

    /** What the structure's Suggests have stored: results, rankings, proposals; empty when none. */
    private static List<String> suggestStored(Prepared p) throws Exception {
        List<String> stored = new ArrayList<>();
        Map<?, ?> results = (Map<?, ?>) field(NetworkFixture.nma, "suggestionResultsByStructAndTunnel");
        Map<?, ?> mine = (Map<?, ?>) results.get(p.structure);
        if (mine != null && !mine.isEmpty()) {
            stored.add("suggestion results " + mine.keySet());
        }
        Map<?, ?> enhancements = (Map<?, ?>) field(NetworkFixture.nma, "enhancementResultsByContext");
        for (Object v : enhancements.values()) {
            if (((cz.caver.nma.EnhancementResult) v).getStructure() == p.structure) {
                stored.add("an enhancement result");
            }
        }
        if (((Map<?, ?>) field(NetworkFixture.nma, "returnSortedMapSingleModeByStruct")).containsKey(p.structure)) {
            stored.add("a Suggest Modes ranking");
        }
        if (NetworkFixture.nma.nmaCombinationMapByStruct.containsKey(p.structure)) {
            stored.add("Suggest Modes proposals");
        }
        return stored;
    }

    /** What a stopped Suggest must show: its worker ended, one stop line, nothing stored, no exception, its state back. */
    private void suggestStopped(Prepared p, Suggest g, String label) throws Exception {
        g.release();
        if (g.promise != null) {
            try {
                g.promise.get(300, TimeUnit.SECONDS);
            } catch (Exception endedOtherwise) {
                // a stopped Suggest's promise
            }
        }
        g.watch();
        waitForCharts();
        String t = label + ": ";
        check(t + "the worker ended", g.endAt >= 0);
        int n = StopWorkTest.stopLines(p.structure.getName(), "Suggest") - g.stopLinesBefore;
        check(t + "one line \"Stopped Suggest of " + p.structure.getName() + "\" (" + n + ")", n == 1);
        check(t + "nothing stored: " + suggestStored(p), suggestStored(p).isEmpty());
        check(t + "its handle is not COMPLETED (" + (g.handle == null ? "none" : g.handle.getState()) + ")",
                g.handle == null || g.handle.getState() != ComputationHandle.State.COMPLETED);
        suggestState(p, t);
        quiet();
    }

    /** B2c's e for the Suggest: no Suggest handle left, none tracked, the chart permit and the maps' lock free. */
    private void suggestState(Prepared p, String t) throws Exception {
        check(t + "no Suggest handle left", handle(p.structure, COMPOSITION) == null && handle(p.structure, ENHANCEMENT) == null);
        int tracked = NetworkFixture.nma.getSuggestionManager().getActiveComputationCount();
        check(t + "the Suggest manager tracks none (" + tracked + ")", tracked == 0);
        permits("after " + t);
        java.util.concurrent.locks.ReentrantLock maps = (java.util.concurrent.locks.ReentrantLock) field(NetworkFixture.nma, "sphereMapsLock");
        check(t + "the sphere maps' lock is free", !maps.isLocked());
    }

    /** The class of the Suggest's worker (the controller's anonymous runnable) on this stack, below the frame given. */
    private static String runClassOf(StackTraceElement[] stack) {
        for (StackTraceElement e : stack) {
            if (e.getClassName().startsWith("cz.caver.nma.NMAController$") && e.getMethodName().equals("run")) {
                return e.getClassName();
            }
        }
        return null;
    }

    /** A Suggest request, held at a safe point of its own loop and watched from outside by its worker's stack. */
    private final class Suggest {

        final Prepared p;
        final String point;
        final boolean modes;
        Promise<Void> promise;
        SafePoints.Hold hold;
        String runClass;
        ComputationHandle handle;
        int stopLinesBefore;
        long endAt = -1;
        boolean watchOverlap;
        int mostAtOnce;
        String overlapSeen;
        /** The held worker, and its work's end: counted by working() until that end, not while it logs after it. */
        Thread worker;
        java.util.concurrent.CompletableFuture<?> workEnded;

        Suggest(Prepared p, String point) {
            this.p = p;
            this.point = point;
            this.modes = "suggest.modes".equals(point);
        }

        /** Starts the request with its hold set and waits until its worker is held there. */
        Suggest start(cz.caver.nma.computation.SuggestionSettings settings) throws Exception {
            stopLinesBefore = StopWorkTest.stopLines(p.structure.getName(), "Suggest");
            hold = heldAt(point, p.structure.getName());
            promise = suggest(p, modes, settings);
            long until = System.currentTimeMillis() + 300_000;
            boolean reached = false;
            while (!reached && System.currentTimeMillis() < until) {
                reached = hold.awaitReached(1);
                if (!reached && promise.isDone()) {
                    String outcome;
                    try {
                        promise.get();
                        outcome = "ended normally";
                    } catch (Exception e) {
                        outcome = "ended with " + e + (e.getCause() != null ? " caused by " + e.getCause() : "");
                    }
                    fail("the Suggest of " + p.structure.getName() + " " + outcome + " before " + point + "; its lines: "
                            + RoundTrip.linesWith("uggestion") + RoundTrip.linesWith("ancel"));
                }
            }
            assertTrue("the Suggest of " + p.structure.getName() + " reached " + point, reached);
            for (Map.Entry<Thread, StackTraceElement[]> held : Thread.getAllStackTraces().entrySet()) {
                StackTraceElement[] stack = held.getValue();
                for (int i = 0; i < stack.length && runClass == null; i++) {
                    if (stack[i].getClassName().equals(SafePoints.class.getName()) && stack[i].getMethodName().equals("pass")) {
                        String c = runClassOf(stack);
                        boolean mine = false;
                        for (StackTraceElement e : stack) {
                            mine |= e.getMethodName().equals(modes ? "computeSuggestOverlapMode" : "run");
                        }
                        runClass = mine ? c : null;
                        worker = mine ? held.getKey() : null;
                    }
                }
            }
            assertNotNull("the held Suggest's worker", runClass);
            handle = handle(p.structure, modes ? ENHANCEMENT : COMPOSITION);
            workEnded = workEnded();
            return this;
        }

        /** The held request's RunningWork.ended: completed last by NMAController.endWork, waited on by the next worker. */
        private java.util.concurrent.CompletableFuture<?> workEnded() throws Exception {
            Field works = cz.caver.nma.NMAController.class.getDeclaredField(modes ? "enhancementSuggestWorkByStruct"
                    : "compositionSuggestWorkByStruct");
            works.setAccessible(true);
            Object work = ((Map<?, ?>) works.get(NetworkFixture.nma)).get(p.structure);
            assertNotNull("the held Suggest's work", work);
            Field ended = work.getClass().getDeclaredField("ended");
            ended.setAccessible(true);
            return (java.util.concurrent.CompletableFuture<?>) ended.get(work);
        }

        void release() {
            if (hold != null) {
                hold.release();
            }
        }

        /** The worker threads at work now (as Run.working counts them): in run(), less those waiting for a stopped one. */
        int working() {
            int n = 0;
            StringBuilder seen = new StringBuilder();
            for (Map.Entry<Thread, StackTraceElement[]> t : Thread.getAllStackTraces().entrySet()) {
                if (t.getKey() == worker && workEnded != null && workEnded.isDone()) {
                    // the held worker after its work's end: only its log lines are left (apply 125: it was counted
                    // while one of them waited on the test's long log list, beside the next worker at work)
                    continue;
                }
                StackTraceElement[] stack = t.getValue();
                int run = -1;
                boolean waiting = false;
                for (int i = 0; i < stack.length; i++) {
                    StackTraceElement e = stack[i];
                    if (run < 0 && e.getClassName().equals(runClass) && e.getMethodName().equals("run")) {
                        run = i;
                    }
                    waiting |= e.getMethodName().equals("waitForStoppedWork");
                }
                boolean atWork = false;
                for (int i = 0; i < run; i++) {
                    // the worker's started flag, checked before its wait, is not work (B2g: a sample there counted a
                    // second worker not yet in waitForStoppedWork as working beside the held first)
                    String c = stack[i].getClassName();
                    atWork |= !stack[i].getMethodName().startsWith("access$") && !c.startsWith("java.util.concurrent.atomic.")
                            && !c.equals("sun.misc.Unsafe");
                }
                if (run >= 0 && atWork && !waiting) {
                    n++;
                    seen.append(" | ").append(t.getKey().getName()).append(": ").append(StopWorkTest.Worker.top(stack, 6));
                }
            }
            if (n > 1 && overlapSeen == null) {
                overlapSeen = seen.toString();
            }
            return n;
        }

        boolean alive() {
            for (StackTraceElement[] stack : Thread.getAllStackTraces().values()) {
                for (StackTraceElement e : stack) {
                    if (e.getClassName().startsWith(runClass) && e.getMethodName().equals("run")) {
                        return true;
                    }
                }
            }
            return false;
        }

        /** Until no thread is inside the worker's class (two minutes at most). */
        void watch() throws Exception {
            long end = System.currentTimeMillis() + 120_000;
            while (System.currentTimeMillis() < end) {
                if (watchOverlap) {
                    mostAtOnce = Math.max(mostAtOnce, working());
                }
                if (!alive()) {
                    endAt = System.currentTimeMillis();
                    return;
                }
                Thread.sleep(2);
            }
        }
    }

    // ---------------------------------------------------------------- q, the correlations (B2d): S4, the rendering, the labels

    /**
     * q1 (S4): a correlation request for other chains while one runs ends the running one with a stop line; the new one
     * runs, and its matrix is the one kept. A request for the same chains while one runs is turned away, as before.
     */
    @Test
    public void q1CorrelationsForOtherChainsReplaceTheRunningOnes() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.bl8(), "corr_q1", "A", "B", "C", "D");
        opened.add(s);
        RoundTrip.structures.setActiveStructure(s);
        NMAResult four = NetworkFixture.modes(s);
        List<String> all = NetworkFixture.chosenChains(s);
        assertTrue("modes for A to D", NetworkFixture.nma.getNMAResultForChains(s, all).isPresent());
        NetworkFixture.choose(s, "A", "B");
        NMAResult two = NetworkFixture.modes(s);
        List<String> ab = NetworkFixture.chosenChains(s);
        assertTrue("modes for A and B, and still for A to D", NetworkFixture.nma.getNMAResultForChains(s, ab).isPresent()
                && NetworkFixture.nma.getNMAResultForChains(s, all).isPresent());
        // the reference matrices are computed at the end: compCorrs keeps what it computes, and a request finding it
        // kept computes nothing
        int stops = StopWorkTest.stopLines(s.getName(), "correlations");

        SafePoints.Hold hold = heldAt("correlations.compute", s.getName());
        Promise<List<Pair<Structure, CorrelationDataset>>> first = correlations(s, all);
        assertTrue("the request for A to D reached its computation", hold.awaitReached(300));
        Promise<List<Pair<Structure, CorrelationDataset>>> second = correlations(s, ab);
        hold.release();
        List<Pair<Structure, CorrelationDataset>> firstDone = ended(first);
        List<Pair<Structure, CorrelationDataset>> secondDone = ended(second);
        waitForCharts();
        int n = StopWorkTest.stopLines(s.getName(), "correlations") - stops;
        check("q1: the running request ended with one stop line (" + n + ")", n == 1);
        check("q1: the running request gave nothing (" + firstDone.size() + ")", firstDone.isEmpty());
        int secondItems = secondDone.size() == 1 ? secondDone.get(0).getRight().getDataItems().size() : -1;
        check("q1: kept for A and B", NetworkFixture.nma.hasCorrelationCacheForChains(s, ab));
        boolean keptForAll = NetworkFixture.nma.hasCorrelationCacheForChains(s, all);
        check("q1: nothing kept for A to D", !keptForAll);

        // the same chains while one runs: turned away; the running one runs on (only when A to D is not kept, else
        // the request computes nothing)
        List<Pair<Structure, CorrelationDataset>> thirdDone = new ArrayList<>();
        if (!keptForAll) {
            Thread.sleep(400);
            SafePoints.Hold again = heldAt("correlations.compute", s.getName());
            Promise<List<Pair<Structure, CorrelationDataset>>> third = correlations(s, all);
            assertTrue("the request for A to D reached its computation", again.awaitReached(300));
            List<Pair<Structure, CorrelationDataset>> fourthDone = ended(correlations(s, all));
            again.release();
            thirdDone = ended(third);
            waitForCharts();
            check("q1: the same chains again were turned away", fourthDone.isEmpty());
            check("q1: no other stop line", StopWorkTest.stopLines(s.getName(), "correlations") - stops == 1);
        }
        check("q1: no correlation task left", !correlationTaskHeld(s));
        // the references, each request's matrix computed alone
        int abItems = NetworkFixture.correlations(two, ab).getDataItems().size();
        int allItems = NetworkFixture.correlations(four, all).getDataItems().size();
        check("q1: the request for A and B ran and gave its matrix (" + secondItems + " items of " + abItems + ")",
                secondItems == abItems);
        check("q1: the running request for A to D ran on and gave its matrix", thirdDone.size() == 1
                && thirdDone.get(0).getRight().getDataItems().size() == allItems);
        quiet();
        finish("q1 correlations for other chains", null);
    }

    /**
     * q2 (B2a's B2f): the correlation matrix's drawing, held before its first batch, stops for its structure's removal,
     * quitting, a workspace load and its bar's Cancel: its job ends without drawing on, with a stop line; no image is
     * saved and its state is not complete. After the load a new drawing runs to its end.
     */
    @Test
    public void q2CorrelationRenderingStops() throws Exception {
        for (String trigger : new String[]{"removal", "quit", "load", "Cancel"}) {
            Structure s = NetworkFixture.open(NetworkFixture.outp(), "corr_q2_" + trigger.toLowerCase());
            // T58 b (apply 123): a stop is not a failure: no "Rendering failed" and no ERROR state written for it
            Records failedLines = new Records("Rendering failed for structure: " + s.getName(),
                    "State for " + s.getName() + " transitioned to ERROR.");
            opened.add(s);
            RoundTrip.structures.setActiveStructure(s);
            NMAResult r = NetworkFixture.modes(s);
            Rendering g = new Rendering(s, r);
            int stops = StopWorkTest.stopLines(s.getName(), "correlation rendering");
            SafePoints.Hold hold = heldAt("correlation.render", s.getName());
            g.request();
            assertTrue("the drawing of " + s.getName() + " reached its first batch", hold.awaitReached(300));
            String job = g.jobClass();
            Thread loading = null;
            String t = "q2 " + trigger + ": ";
            try {
                switch (trigger) {
                    case "removal":
                        NetworkFixture.close(s);
                        break;
                    case "quit":
                        quit();
                        break;
                    case "load":
                        loading = new Thread(() -> {
                            try {
                                load();
                            } catch (Exception e) {
                                FAILURES.add("load: " + e);
                            }
                        }, "corr-q2-load");
                        loading.start();
                        long end = System.currentTimeMillis() + 60_000;
                        while (!NetworkFixture.nma.isWorkspaceLoadInProgress() && loading.isAlive() && System.currentTimeMillis() < end) {
                            Thread.sleep(5);
                        }
                        break;
                    default:
                        // the drawing's progress bar's Cancel (RenderingProgressManager calls the state's cancel)
                        g.state.cancelRendering();
                }
            } finally {
                hold.release();
            }
            waitUntil(() -> !threadIn(job), 120);
            check(t + "the job ended", !threadIn(job));
            if (loading != null) {
                loading.join(300_000);
            }
            waitForCharts();
            check(t + "it stopped before drawing on (" + g.state.getCompletionPercentage() + "%)", g.state.getCompletionPercentage() < 95);
            int n = StopWorkTest.stopLines(s.getName(), "correlation rendering") - stops;
            check(t + "one line \"Stopped correlation rendering of " + s.getName() + "\" (" + n + ")", n == 1);
            check(t + "no image saved (" + g.image() + ")", !g.image().exists());
            check(t + "its state is not COMPLETED (" + g.state.getStatus() + ")",
                    g.state.getStatus() != cz.caver.nma.gui.correlation.StructureRenderingState.RenderingStatus.COMPLETED);
            if (trigger.equals("removal")) {
                check(t + "no buffer kept for the removed structure", g.state.getBuffer() == null);
            }
            check(t + "no rendering handle left", handle(s, "Rendering") == null);
            failedLines.close();
            check(t + "no \"Rendering failed\" line (" + failedLines.count("Rendering failed") + ")", failedLines.count("Rendering failed") == 0);
            check(t + "no ERROR state line (" + failedLines.count("transitioned to ERROR") + ")", failedLines.count("transitioned to ERROR") == 0);
            NetworkFixture.nma.removeListener(g.plot);
            quiet();
            if (trigger.equals("load")) {
                Structure after = NetworkFixture.open(NetworkFixture.outp(), "corr_q2_after");
                opened.add(after);
                RoundTrip.structures.setActiveStructure(after);
                Rendering h = new Rendering(after, NetworkFixture.modes(after));
                h.request();
                waitUntil(() -> h.state.getStatus() == cz.caver.nma.gui.correlation.StructureRenderingState.RenderingStatus.COMPLETED, 120);
                SwingUtilities.invokeAndWait(() -> {
                });
                check(t + "after the load, a new drawing runs to its end (" + h.state.getStatus() + ", "
                        + h.state.getCompletionPercentage() + "%)", h.state.getStatus() == cz.caver.nma.gui.correlation.StructureRenderingState.RenderingStatus.COMPLETED);
                NetworkFixture.nma.removeListener(h.plot);
            }
        }
        finish("q2 correlation rendering, stopped", null);
    }

    /**
     * q4 (T58 b, apply 123): a correlation drawing that really fails (its plot cannot be had) still says so: one
     * "Rendering failed" line and one ERROR state line, its state ERROR. Guards the stop's change from hiding failures.
     */
    @Test
    public void q4ACorrelationDrawingThatFailsSaysSo() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outp(), "corr_q4_fails");
        opened.add(s);
        RoundTrip.structures.setActiveStructure(s);
        Rendering g = new Rendering(s, NetworkFixture.modes(s));
        Field source = cz.caver.nma.NMAController.class.getDeclaredField("correlationPlotSource");
        source.setAccessible(true);
        source.set(NetworkFixture.nma, (java.util.function.Supplier<cz.caver.nma.gui.correlation.CorrelationPlot>) () -> {
            throw new IllegalStateException("a drawing that fails (q4)");
        });
        try (Records r = new Records("Rendering failed for structure: " + s.getName(), "State for " + s.getName() + " transitioned to ERROR.")) {
            g.request();
            waitUntil(() -> r.seen.size() >= 2, 60);
            waitForCharts();
            check("q4: one \"Rendering failed\" line (" + r.count("Rendering failed") + ")", r.count("Rendering failed") == 1);
            check("q4: one ERROR state line (" + r.count("transitioned to ERROR") + ")", r.count("transitioned to ERROR") == 1);
            check("q4: its state ERROR (" + g.state.getStatus() + ")",
                    g.state.getStatus() == cz.caver.nma.gui.correlation.StructureRenderingState.RenderingStatus.ERROR);
        } finally {
            source.set(NetworkFixture.nma, (java.util.function.Supplier<cz.caver.nma.gui.correlation.CorrelationPlot>) () -> g.plot);
            NetworkFixture.nma.removeListener(g.plot);
        }
        finish("q4 a correlation drawing that fails says so", null);
    }

    /** The work unit a running progress bar with the text is at (the platform's handle's currentUnit), or -1. */
    private static int barUnit(String text) throws Exception {
        Class<?> controllerClass = Class.forName("org.netbeans.modules.progress.spi.Controller");
        Object controller = controllerClass.getMethod("getDefault").invoke(null);
        controllerClass.getMethod("runNow").invoke(controller);
        Object model = controllerClass.getMethod("getModel").invoke(controller);
        for (Object h : (Object[]) model.getClass().getMethod("getHandles").invoke(model)) {
            if (text.equals(h.getClass().getMethod("getDisplayName").invoke(h))) {
                for (Class<?> c = h.getClass(); c != null; c = c.getSuperclass()) {
                    try {
                        Field f = c.getDeclaredField("currentUnit");
                        f.setAccessible(true);
                        return f.getInt(h);
                    } catch (NoSuchFieldException up) {
                        // its superclass
                    }
                }
            }
        }
        return -1;
    }

    /**
     * q5 (T60 1, apply 125): the correlation batch's bar is never reported backwards. Three structures, the second
     * skipped (no normal modes for its chains) and held between its count and its report (a test hook); the first's
     * computation ends meanwhile and reports the higher count. The second's report must then not go below it: the
     * platform throws on a decrease, and the skip runs in the request's own loop, so the third would never be computed.
     */
    @Test
    public void q5TheCorrelationBatchBarNeverGoesBackwards() throws Exception {
        Structure a = NetworkFixture.open(NetworkFixture.outp(), "corr_q5_a");
        opened.add(a);
        NMAResult ra = NetworkFixture.modes(a);
        Structure b = NetworkFixture.open(NetworkFixture.t3r(), "corr_q5_b", "A");
        opened.add(b);
        Structure c = NetworkFixture.open(NetworkFixture.outp(), "corr_q5_c");
        opened.add(c);
        NMAResult rc = NetworkFixture.modes(c);
        // all three selected (the batch skips as invalid a structure that is not), each with its renderable, as the
        // application's renderer makes it (its removal of an active structure reads it)
        renderable(a);
        renderable(b);
        renderable(c);
        select(a, b, c);
        Map<Structure, List<String>> request = new java.util.LinkedHashMap<>();
        request.put(a, ra.getNMAs().getComputedForChainList());
        request.put(b, Arrays.asList("A"));
        request.put(c, rc.getNMAs().getComputedForChainList());
        String bar = "Computing correlations for 3 structures";
        SafePoints.Hold skip = heldAt("correlations.batch-skip", b.getName());
        java.util.concurrent.atomic.AtomicReference<Throwable> thrown = new java.util.concurrent.atomic.AtomicReference<>();
        java.util.concurrent.atomic.AtomicReference<Promise<?>> promise = new java.util.concurrent.atomic.AtomicReference<>();
        Thread requester = new Thread(() -> {
            try {
                promise.set(NetworkFixture.nma.computeCorrelationsForChains(request, null));
            } catch (Throwable t) {
                thrown.set(t);
            }
        }, "corr-q5-request");
        requester.start();
        check("q5: the second structure's skip reached its hold", skip.awaitReached(120));
        waitUntil(() -> {
            try {
                return barUnit(bar) >= 2;
            } catch (Exception e) {
                return false;
            }
        }, 300);
        int unit = barUnit(bar);
        check("q5: the first structure's end reported its count first (" + unit + ")", unit >= 2);
        skip.release();
        requester.join(300_000);
        check("q5: the request's loop ended without an exception (" + thrown.get() + ")", thrown.get() == null);
        settle(promise.get());
        waitForCharts();
        int third = lines("Successfully computed correlations for structure: " + c.getName(), null);
        check("q5: the third structure computed (" + third + ")", third >= 1);
        quiet();
        finish("q5 the correlation batch bar never goes backwards", null);
    }

    /**
     * v1 (T60 2, apply 125): a workspace load ends without the WARNING "Attempted to end workspace loading but it was not
     * active" (its post-load step ended a context that only a test starts).
     */
    @Test
    public void v1ALoadEndsWithoutTheLoadingContextWarning() throws Exception {
        try (Records r = new Records("Attempted to end workspace loading but it was not active", "Batch selection application complete")) {
            assertTrue("loaded", load());
            waitUntil(() -> r.count("Batch selection application complete") > 0, 120);
            waitForCharts();
            check("v1: the load's post-load step ended (" + r.count("Batch selection application complete") + ")",
                    r.count("Batch selection application complete") > 0);
            int warned = r.count("Attempted to end workspace loading");
            check("v1: no such WARNING (" + warned + ")", warned == 0);
        }
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            opened.add(s);
        }
        quiet();
        finish("v1 a load ends without the loading context's WARNING", null);
    }

    /**
     * q6 (T60 3, apply 125): a correlation cell resolves to the residue whose pair it shows. On 1BL8, its four chains
     * computed together: each chain's first, middle and last residue, its index as the plot gives it
     * (resolveResidueSequence), resolved back (resolveUniqueResidue) to itself. On outp (one chain): every residue back
     * to itself, the chain's last one (A:406, index 407) included; and every other index's residue as it was before:
     * the list with index 407 written as it resolved then (A:1) has that list's digest, fd6678d9efe32451.
     */
    @Test
    public void q6ACorrelationCellResolvesToItsResidue() throws Exception {
        Field theUnsafe = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        cz.caver.nma.gui.correlation.CorrelationPlot plot = (cz.caver.nma.gui.correlation.CorrelationPlot)
                ((sun.misc.Unsafe) theUnsafe.get(null)).allocateInstance(cz.caver.nma.gui.correlation.CorrelationPlot.class);
        Structure s = NetworkFixture.open(NetworkFixture.bl8(), "corr_q6", "A", "B", "C", "D");
        opened.add(s);
        NetworkFixture.nma.setTempComputedForChainListByStruct(s, Arrays.asList("A", "B", "C", "D"));
        List<Chain> chains = s.getChains().stream().filter(ch -> Arrays.asList("A", "B", "C", "D").contains(ch.getIdentifier()))
                .collect(Collectors.toList());
        StringBuilder seen = new StringBuilder();
        for (Chain ch : chains) {
            List<com.caversoft.structure.primary.Residue> aa = ch.getAminoAcidResidues();
            for (com.caversoft.structure.primary.Residue r : Arrays.asList(aa.get(0), aa.get(aa.size() / 2), aa.get(aa.size() - 1))) {
                int i = plot.resolveResidueSequence(r);
                com.caversoft.structure.primary.Residue back = cz.caver.nma.gui.correlation.CorrelationPlot.resolveUniqueResidue(s, chains, i);
                String want = ch.getIdentifier() + ":" + r.getSequenceNumber();
                String got = back == null ? "none" : back.getChain().getIdentifier() + ":" + back.getSequenceNumber();
                seen.append(want).append(" (").append(i).append(") -> ").append(got).append("; ");
                check("q6 1BL8: " + want + " (index " + i + ") resolves to itself (" + got + ")", back == r);
            }
        }
        out.println("CELLRESOLVE|1BL8 " + seen);
        System.out.println("CELLRESOLVE|1BL8 " + seen);
        Structure o = NetworkFixture.open(NetworkFixture.outp(), "corr_q6_outp");
        opened.add(o);
        List<String> chosen = NetworkFixture.chosenChains(o);
        NetworkFixture.nma.setTempComputedForChainListByStruct(o, chosen);
        List<Chain> ochains = o.getChains().stream().filter(ch -> chosen.contains(ch.getIdentifier())).collect(Collectors.toList());
        int n = 0;
        int itself = 0;
        int residues = 0;
        List<String> notBack = new ArrayList<>();
        StringBuilder all = new StringBuilder();
        for (Chain ch : ochains) {
            for (com.caversoft.structure.primary.Residue r : ch.getAminoAcidResidues()) {
                residues++;
                com.caversoft.structure.primary.Residue back = cz.caver.nma.gui.correlation.CorrelationPlot.resolveUniqueResidue(o, ochains,
                        plot.resolveResidueSequence(r));
                if (back == r) {
                    itself++;
                } else {
                    notBack.add(ch.getIdentifier() + ":" + r.getSequenceNumber() + " (index " + plot.resolveResidueSequence(r) + ") -> "
                            + (back == null ? "none" : back.getChain().getIdentifier() + ":" + back.getSequenceNumber()));
                }
            }
        }
        for (int i = 1; i <= residues + 2; i++) {
            com.caversoft.structure.primary.Residue x = cz.caver.nma.gui.correlation.CorrelationPlot.resolveUniqueResidue(o, ochains, i);
            all.append(i).append('=').append(x == null ? "none" : x.getChain().getIdentifier() + ":" + x.getSequenceNumber()).append(';');
            n++;
        }
        String digest = digestText(all.toString());
        // the list as it was when index 407 resolved to A:1: every other index unchanged
        String before = digestText(all.toString().replace(";407=A:406;", ";407=A:1;"));
        check("q6 outp: every residue resolves back to itself, its last included (" + itself + " of " + residues
                + "; not back: " + notBack + ")", itself == residues && notBack.isEmpty());
        check("q6 outp: every other index resolves as before (digest " + before + " of the list with index 407 as"
                + " before, fd6678d9efe32451 expected)", "fd6678d9efe32451".equals(before));
        out.println("CELLRESOLVE|outp " + digest + " over " + n + " indices, " + itself + " of " + residues + " residues back to themselves"
                + (notBack.isEmpty() ? "" : "; not back: " + notBack));
        System.out.println("CELLRESOLVE|outp " + digest + " over " + n + " indices, " + itself + " of " + residues + " residues back to themselves"
                + (notBack.isEmpty() ? "" : "; not back: " + notBack));
        quiet();
        finish("q6 a correlation cell resolves to its residue", null);
    }

    /**
     * q3 (T39): the correlation window's axis labels and its "Computed for Chain(s)" label, after the live chains change
     * while a matrix is shown, name the shown matrix's own chains.
     */
    @Test
    public void q3CorrelationLabelsNameTheShownMatrixsChains() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.bl8(), "corr_q3", "A", "B", "C", "D");
        opened.add(s);
        RoundTrip.structures.setActiveStructure(s);
        NMAResult r = NetworkFixture.modes(s);
        Rendering g = new Rendering(s, r);
        g.request();
        waitUntil(() -> g.state.getStatus() == cz.caver.nma.gui.correlation.StructureRenderingState.RenderingStatus.COMPLETED, 120);
        SwingUtilities.invokeAndWait(() -> {
        });
        assertTrue("the matrix of A to D is shown", g.state.getStatus() == cz.caver.nma.gui.correlation.StructureRenderingState.RenderingStatus.COMPLETED);
        // the live chains change while the matrix is shown: modes computed for chains A and B (S5's C2 and C3)
        NetworkFixture.choose(s, "A", "B");
        NetworkFixture.modes(s);
        assertTrue("the live chains are A and B", NetworkFixture.nma.getTempComputedForChainListByStruct(s).equals(Arrays.asList("A", "B")));
        java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(600, 600, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g2 = image.createGraphics();
        Method draw = cz.caver.nma.gui.correlation.CorrelationPlot.class.getDeclaredMethod("drawBufferAndLegend",
                java.awt.Graphics2D.class, java.awt.geom.Rectangle2D.class, Structure.class);
        draw.setAccessible(true);
        draw.invoke(g.plot, g2, new java.awt.geom.Rectangle2D.Double(0, 0, 600, 600), s);
        g2.dispose();
        List<String> axis = new ArrayList<>();
        for (Object c : (List<?>) field(g.plot, "allChainsFiltered")) {
            axis.add(((Chain) c).getIdentifier());
        }
        check("q3: the axis labels name the shown matrix's chains A to D (" + axis + ")", axis.equals(Arrays.asList("A", "B", "C", "D")));
        cz.caver.nma.gui.correlation.CorrelationTopComponent[] window = new cz.caver.nma.gui.correlation.CorrelationTopComponent[1];
        Throwable[] made = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                window[0] = new cz.caver.nma.gui.correlation.CorrelationTopComponent();
                window[0].refreshGUI();
            } catch (Throwable e) {
                made[0] = e;
            }
        });
        try {
            assertTrue("the correlation window made headless: " + made[0], made[0] == null);
            SwingUtilities.invokeAndWait(() -> {
            });
            String label = ((javax.swing.JLabel) field(window[0], "computedForChainsjLabel")).getText();
            check("q3: the \"Computed for Chain(s)\" label names A to D (" + label + ")", "A, B, C, D".equals(label));
        } finally {
            // the headless window and plot stop listening, as a closed window would
            if (window[0] != null) {
                SwingUtilities.invokeAndWait(() -> window[0].componentClosed());
                RoundTrip.structures.removeStructureListener(window[0]);
                RoundTrip.structures.removeStructureActivityListener(window[0]);
                NetworkFixture.nma.removeListener(window[0]);
                cz.caver.controller.selection.SelectionController.getDefault().removeSelectionListener(window[0]);
                cz.caver.controller.selection.SelectionController.getDefault().removeSelectionActivityListener(window[0]);
            }
            NetworkFixture.nma.removeListener(g.plot);
        }
        quiet();
        finish("q3 correlation labels", null);
    }

    private static Promise<List<Pair<Structure, CorrelationDataset>>> correlations(Structure s, List<String> chains) {
        Map<Structure, List<String>> m = new java.util.HashMap<>();
        m.put(s, chains);
        return NetworkFixture.nma.computeCorrelationsForChains(m, () -> {
        });
    }

    /** The request's results at its end (five minutes at most); none when it ended cancelled. */
    private static List<Pair<Structure, CorrelationDataset>> ended(Promise<List<Pair<Structure, CorrelationDataset>>> p) throws Exception {
        try {
            List<Pair<Structure, CorrelationDataset>> l = p.get(300, TimeUnit.SECONDS);
            return l == null ? new ArrayList<>() : l;
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.CancellationException stopped) {
            return new ArrayList<>();
        }
    }

    private static boolean correlationTaskHeld(Structure s) throws Exception {
        Object manager = field(NetworkFixture.nma, "correlationManager");
        Map<?, ?> active = (Map<?, ?>) field(manager, "activeTasks");
        return active.containsKey(s);
    }

    private static boolean threadIn(String cls) {
        for (StackTraceElement[] stack : Thread.getAllStackTraces().values()) {
            for (StackTraceElement e : stack) {
                if (e.getClassName().equals(cls)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** A correlation matrix of the structure drawn as the window's plot draws it, headless (the plot set as the job's). */
    private static final class Rendering {

        final Structure s;
        final List<String> chains;
        final CorrelationDataset dataset;
        final cz.caver.nma.gui.correlation.CorrelationPlot plot;
        final cz.caver.nma.gui.correlation.CorrelationRenderingManager manager;
        final cz.caver.nma.gui.correlation.StructureRenderingState state;

        Rendering(Structure s, NMAResult r) throws Exception {
            this.s = s;
            chains = NetworkFixture.chosenChains(s);
            dataset = NetworkFixture.correlations(r, chains);
            // known as the structure's matrix, as its publish makes it known (the plot finds a cell's dataset there)
            NetworkFixture.nma.getDatasetCorrelationNMAResultMap().put(dataset, r);
            plot = new cz.caver.nma.gui.correlation.CorrelationPlot(dataset);
            Field source = cz.caver.nma.NMAController.class.getDeclaredField("correlationPlotSource");
            source.setAccessible(true);
            source.set(NetworkFixture.nma, (java.util.function.Supplier<cz.caver.nma.gui.correlation.CorrelationPlot>) () -> plot);
            manager = plot.getRenderingManager();
            state = manager.getState(s);
            state.setComputedChains(chains);
            if (image().exists()) {
                assertTrue("an old image removed", image().delete());
            }
        }

        /** The paint's request, on the screen thread. */
        void request() throws Exception {
            SwingUtilities.invokeAndWait(() -> NetworkFixture.nma.requestCorrelationRender(s, dataset, manager));
        }

        /** The class of the job held at its safe point (the drawing runnable). */
        String jobClass() {
            for (StackTraceElement[] stack : Thread.getAllStackTraces().values()) {
                for (int i = 0; i < stack.length; i++) {
                    if (stack[i].getClassName().equals(SafePoints.class.getName())) {
                        String c = runClassOf(stack);
                        if (c != null) {
                            return c;
                        }
                    }
                }
            }
            fail("no drawing job held");
            return null;
        }

        File image() throws Exception {
            // the picture's file is named after the drawn dataset's fingerprint since apply 165
            Method name = state.getClass().getDeclaredMethod("getBufferFileName", String.class);
            Method fingerprint = state.getClass().getDeclaredMethod("fingerprintOf", CorrelationDataset.class);
            name.setAccessible(true);
            fingerprint.setAccessible(true);
            return new File(new File(System.getProperty("java.io.tmpdir"), "correlation_buffers"),
                    (String) name.invoke(state, fingerprint.invoke(null, dataset)));
        }
    }

    // ---------------------------------------------------------------- r, Mustang's alignment (B2m)

    static final String ALIGN_BAR = "Apply Mustang Multiple Structure Alignment.";

    /** r1 (a): the bar's Cancel while Mustang runs, another structure's fluctuations computing beside it. */
    @Test
    public void r1AlignmentBarCancel() throws Exception {
        Prepared other = prepare("aln_r1_other");
        Structure[] pair = alignmentPair("aln_r1");
        Aligned g = new Aligned("r1", pair);
        SafePoints.Hold flucts = heldAt("fluctuations.compute", other.structure.getName());
        Promise<?> fluctuations = NetworkFixture.nma.computeFluctuations(other.result);
        assertTrue("the other structure's fluctuations reached their computation", flucts.awaitReached(300));
        g.request(pair);
        int fluctStops = StopWorkTest.stopLines(other.structure.getName(), "fluctuations");
        cancelBar(ALIGN_BAR);
        // the other structure's fluctuations let go first: the checks below wait for every task of the controller
        flucts.release();
        settle(fluctuations);
        g.stoppedChecks("r1", 1);
        check("r1: the other structure's fluctuations went on to their profile",
                NetworkFixture.nma.getFluctuationsByStruct(other.structure) != null
                && StopWorkTest.stopLines(other.structure.getName(), "fluctuations") == fluctStops);
        g.finishState("r1");
        finish("r1 alignment, the bar's Cancel", null);
    }

    /** r2 (b): one of the aligned structures removed mid-run; nothing applied to the one that remains. */
    @Test
    public void r2AlignmentStructureRemoved() throws Exception {
        Structure[] pair = alignmentPair("aln_r2");
        Aligned g = new Aligned("r2", pair);
        g.request(pair);
        RoundTrip.structures.clearActiveStructures();
        RoundTrip.structures.setActiveStructure(pair[0]);
        NetworkFixture.close(pair[1]);
        g.stoppedChecks("r2", 1);
        g.finishState("r2");
        finish("r2 alignment, a structure removed", null);
    }

    /** r3 (c): a superseding request (the pair in the other order): the first ends before the second starts. */
    @Test
    public void r3AlignmentSuperseded() throws Exception {
        Structure[] pair = alignmentPair("aln_r3");
        Aligned g = new Aligned("r3", pair);
        g.request(pair);
        Structure[] reversed = {pair[1], pair[0]};
        Promise<?> second = NetworkFixture.nma.applyMustangMultipleStructureAlignment(Arrays.asList(reversed));
        boolean secondStarted = g.standIn.awaitStarted(2, 60);
        boolean firstAliveThen = g.standIn.alive(1);
        if (g.standIn.alive(1)) {
            // the first was not stopped: let it end, as it would
            g.standIn.release(1, "run");
        }
        assertTrue("the second request's Mustang started", secondStarted);
        g.standIn.release(2, "run");
        settle(second);
        g.awaitEnded(1);
        g.awaitEnded(2);
        waitForCharts();
        check("r3: the first's Mustang had ended when the second's started", !firstAliveThen);
        int n = StopWorkTest.stopLines(pair[0].getName(), "alignment");
        check("r3: one stop line, the first's (" + n + ")", n == 1);
        Object reference = field(NetworkFixture.nma, "referenceStructure");
        Map.Entry<List<Structure>, ?> kept = NetworkFixture.nma.getMustangWrapperMapByStructList();
        check("r3: the alignment applied is the second's (reference " + (reference == null ? "none" : ((Structure) reference).getName()) + ")",
                reference == pair[1] && kept != null && kept.getKey().get(0) == pair[1]);
        check("r3: the structure aligned to the reference moved", !g.before.get(pair[0]).equals(transforms(pair[0])));
        g.finishState("r3");
        finish("r3 alignment, superseded", null);
    }

    /** r4 (d): quitting mid-run. */
    @Test
    public void r4AlignmentQuit() throws Exception {
        Structure[] pair = alignmentPair("aln_r4");
        Aligned g = new Aligned("r4", pair);
        g.request(pair);
        quit();
        g.stoppedChecks("r4", 1);
        g.finishState("r4");
        finish("r4 alignment, quit", null);
    }

    /** r5 (d): a workspace load mid-run. */
    @Test
    public void r5AlignmentWorkspaceLoad() throws Exception {
        Structure[] pair = alignmentPair("aln_r5");
        Aligned g = new Aligned("r5", pair);
        g.request(pair);
        Thread loading = new Thread(() -> {
            try {
                load();
            } catch (Exception e) {
                FAILURES.add("load: " + e);
            }
        }, "aln-r5-load");
        loading.start();
        long end = System.currentTimeMillis() + 60_000;
        while (!NetworkFixture.nma.isWorkspaceLoadInProgress() && loading.isAlive() && System.currentTimeMillis() < end) {
            Thread.sleep(5);
        }
        g.stoppedChecks("r5", 1);
        loading.join(300_000);
        g.finishState("r5");
        finish("r5 alignment, workspace load", null);
    }

    /**
     * r6 (f): no structure lock while Mustang runs (a screen step's read lock is taken at once), and the alignment
     * applied in its own step under the structures' locks.
     */
    @Test
    public void r6AlignmentLocks() throws Exception {
        Structure[] pair = alignmentPair("aln_r6");
        Aligned g = new Aligned("r6", pair);
        g.request(pair);
        boolean[] taken = new boolean[1];
        SwingUtilities.invokeAndWait(() -> {
            taken[0] = RoundTrip.structures.tryLockStructureRead(pair[0]);
            if (taken[0]) {
                RoundTrip.structures.unlockStructureRead(pair[0]);
            }
        });
        check("r6: while Mustang runs, a screen step takes a structure's lock at once", taken[0]);
        SafePoints.Hold apply = heldAt("alignment.apply", pair[0].getName());
        g.standIn.release(1, "run");
        assertTrue("the alignment reached its apply step", apply.awaitReached(300));
        check("r6: the apply step holds both structures' locks (" + readLocks(pair[0]) + ", " + readLocks(pair[1]) + ")",
                readLocks(pair[0]) > 0 && readLocks(pair[1]) > 0);
        apply.release();
        settle(g.promise);
        g.awaitEnded(1);
        waitForCharts();
        check("r6: no lock left after it (" + readLocks(pair[0]) + ", " + readLocks(pair[1]) + ")",
                readLocks(pair[0]) == 0 && readLocks(pair[1]) == 0);
        check("r6: the alignment was applied", !g.before.get(pair[1]).equals(transforms(pair[1])));
        g.finishState("r6");
        finish("r6 alignment, locks", null);
    }

    /** r7 (g): an input changed mid-run (the second structure's alignment file, as its reference frame changes). */
    @Test
    public void r7AlignmentInputChanged() throws Exception {
        Structure[] pair = alignmentPair("aln_r7");
        // the second structure has two frames, each its own file (as an MD or imported structure has)
        File other = NetworkFixture.onlyChain(NetworkFixture.t3r(), "aln_r7_b2", 'B');
        List<File> sources = new ArrayList<>(pair[1].getSources());
        sources.add(other);
        pair[1].setSources(sources);
        @SuppressWarnings("unchecked")
        Map<Structure, Integer> frames = (Map<Structure, Integer>) field(NetworkFixture.nma, "activeInitialStructureSnapshotIdMapByStruct");
        frames.put(pair[1], 0);
        Aligned g = new Aligned("r7", pair);
        g.request(pair);
        frames.put(pair[1], 1);
        g.standIn.release(1, "run");
        settle(g.promise);
        g.awaitEnded(1);
        waitForCharts();
        check("r7: nothing applied to the first structure", g.before.get(pair[0]).equals(transforms(pair[0])));
        check("r7: nothing applied to the second", g.before.get(pair[1]).equals(transforms(pair[1])));
        g.finishState("r7");
        finish("r7 alignment, an input changed", null);
    }

    /**
     * r10 (B2-2, B2g's F2): the second structure's alignment file changed while the apply waits for the structures'
     * locks (a write step holds one): checked again once the locks are held, nothing is applied and one line says why.
     */
    @Test
    public void r10AlignmentInputChangedDuringTheLockWait() throws Exception {
        Structure[] pair = alignmentPair("aln_r10");
        File other = NetworkFixture.onlyChain(NetworkFixture.t3r(), "aln_r10_b2", 'B');
        List<File> sources = new ArrayList<>(pair[1].getSources());
        sources.add(other);
        pair[1].setSources(sources);
        @SuppressWarnings("unchecked")
        Map<Structure, Integer> frames = (Map<Structure, Integer>) field(NetworkFixture.nma, "activeInitialStructureSnapshotIdMapByStruct");
        frames.put(pair[1], 0);
        String why = "was not applied: a structure's file changed during the run";
        int whyBefore = lines(why, null);
        Aligned g = new Aligned("r10", pair);
        g.request(pair);
        boolean waited;
        RoundTrip.structures.lockStructureWrite(pair[1]);
        try {
            g.standIn.release(1, "run");
            waitUntil(() -> inMethod("lockStructuresForApply"), 300);
            waited = inMethod("lockStructuresForApply");
            frames.put(pair[1], 1);
        } finally {
            RoundTrip.structures.unlockStructureWrite(pair[1]);
        }
        check("r10: the apply waited for the locks", waited);
        settle(g.promise);
        g.awaitEnded(1);
        waitForCharts();
        check("r10: nothing applied to the first structure", g.before.get(pair[0]).equals(transforms(pair[0])));
        check("r10: nothing applied to the second", g.before.get(pair[1]).equals(transforms(pair[1])));
        int n = lines(why, null) - whyBefore;
        check("r10: one line saying why (" + n + ")", n == 1);
        g.finishState("r10");
        finish("r10 alignment, an input changed during the wait for its locks", null);
    }

    /** True while a thread is inside a method of that name. */
    private static boolean inMethod(String method) {
        for (StackTraceElement[] stack : Thread.getAllStackTraces().values()) {
            for (StackTraceElement e : stack) {
                if (e.getMethodName().equals(method)) {
                    return true;
                }
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- r11 to r16, the Align control (T53, apply 122)

    /** A structure's aligned state: the controller's own per structure (apply 122), at the tip its one global flag. */
    private static boolean aligned(Structure s) throws Exception {
        try {
            return (Boolean) cz.caver.nma.NMAController.class.getMethod("isAligned", Structure.class).invoke(NetworkFixture.nma, s);
        } catch (NoSuchMethodException tip) {
            return (Boolean) cz.caver.nma.NMAController.class.getMethod("isAlignStructuresToggleButtonState").invoke(NetworkFixture.nma);
        }
    }

    /** Whether the fluctuation chart draws its aligned view (apply 122), at the tip the view flag it reads. */
    private static boolean drawsAlignedView() throws Exception {
        try {
            return (Boolean) cz.caver.nma.NMAController.class.getMethod("drawsAlignedView").invoke(NetworkFixture.nma);
        } catch (NoSuchMethodException tip) {
            return NetworkFixture.nma.isStructuralAlignmentToggle();
        }
    }

    /** A fluctuation window, its listeners registered with the controllers, as r9 makes it. */
    private static cz.caver.nma.gui.fluctuation.FluctuationTopComponent fluctuationWindow() throws Exception {
        try {
            // at the tip only: the block a structure's addition lifts, as the application's window does on structureAdded
            cz.caver.nma.NMAController.class.getMethod("setIsAlignmentButtonActivable", boolean.class).invoke(NetworkFixture.nma, true);
        } catch (NoSuchMethodException noBlock) {
            // after T53 there is no block
        }
        java.util.concurrent.atomic.AtomicReference<cz.caver.nma.gui.fluctuation.FluctuationTopComponent> w
                = new java.util.concurrent.atomic.AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> w.set(FluctuationWindows.track(new cz.caver.nma.gui.fluctuation.FluctuationTopComponent())));
        flushScreen();
        return w.get();
    }

    /** The window's controls as it sets them (its setGUIEnabled, as after a request's end or a selection change). */
    private static void refresh(cz.caver.nma.gui.fluctuation.FluctuationTopComponent w) throws Exception {
        Method m = cz.caver.nma.gui.fluctuation.FluctuationTopComponent.class.getDeclaredMethod("setGUIEnabled", boolean.class);
        m.setAccessible(true);
        java.util.concurrent.atomic.AtomicReference<Exception> failed = new java.util.concurrent.atomic.AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                m.invoke(w, true);
            } catch (Exception e) {
                failed.set(e);
            }
        });
        if (failed.get() != null) {
            throw failed.get();
        }
    }

    private static javax.swing.JButton alignButton(cz.caver.nma.gui.fluctuation.FluctuationTopComponent w) throws Exception {
        return (javax.swing.JButton) field(w, "alignStructuresJButton");
    }

    private static javax.swing.JToggleButton viewToggle(cz.caver.nma.gui.fluctuation.FluctuationTopComponent w) throws Exception {
        return (javax.swing.JToggleButton) field(w, "structuralAlignmentToggleButton");
    }

    /** The structures selected, as a user selects them in the structure list. */
    private static void select(Structure... structures) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            RoundTrip.structures.clearActiveStructures();
            RoundTrip.structures.setActiveStructure(structures[0]);
            for (int i = 1; i < structures.length; i++) {
                RoundTrip.structures.addActiveStructure(structures[i]);
            }
        });
        flushScreen();
    }

    /** The window's Align pressed, the stand-in's run let go into the real Mustang, its apply step reached, its end. */
    private boolean pressAndApply(cz.caver.nma.gui.fluctuation.FluctuationTopComponent w, Aligned g, int run, Structure first)
            throws Exception {
        SafePoints.Hold apply = heldAt("alignment.apply", first.getName());
        SwingUtilities.invokeAndWait(alignButton(w)::doClick);
        if (!g.standIn.awaitStarted(run, 30)) {
            return false;
        }
        g.standIn.release(run, "run");
        boolean reached = apply.awaitReached(180);
        apply.release();
        g.awaitEnded(run);
        waitForCharts();
        flushScreen();
        return reached;
    }

    private Structure third(String name, char chain) throws Exception {
        Structure c = NetworkFixture.open(NetworkFixture.onlyChain(NetworkFixture.t3r(), name, chain), name);
        opened.add(c);
        renderable(c);
        return c;
    }

    /**
     * r11 (T53 a, T57): two structures aligned, then Align pressed again on the same selection: enabled, computed,
     * applied; the first alignment ended (one line) and the second applied from their own placements, so each is where
     * the first put it, bit for bit.
     */
    @Test
    public void r11AlignPressedTwice() throws Exception {
        Structure[] pair = alignmentPair("aln_r11");
        Aligned g = new Aligned("r11", pair);
        cz.caver.nma.gui.fluctuation.FluctuationTopComponent w = fluctuationWindow();
        try {
            refresh(w);
            check("r11: Align enabled with two selected", alignButton(w).isEnabled());
            check("r11: the first alignment computed and applied", pressAndApply(w, g, 1, pair[0]));
            check("r11: both aligned", aligned(pair[0]) && aligned(pair[1]));
            List<javax.vecmath.Point3f> first0 = placement(pair[0]);
            List<javax.vecmath.Point3f> first1 = placement(pair[1]);
            int ended = endedLines();
            refresh(w);
            check("r11: Align enabled again for the same selection", alignButton(w).isEnabled());
            check("r11: a second alignment computed and applied", pressAndApply(w, g, 2, pair[0]));
            check("r11: both still aligned", aligned(pair[0]) && aligned(pair[1]));
            check("r11: the first alignment ended, one line (" + (endedLines() - ended) + ")", endedLines() - ended == 1);
            String c0 = compared(first0, placement(pair[0]));
            String c1 = compared(first1, placement(pair[1]));
            check("r11: each where the first alignment put it (" + c0 + "; " + c1 + ")", "equal".equals(c0) && "equal".equals(c1));
        } finally {
            detach(w);
        }
        g.finishState("r11");
        finish("r11 Align pressed twice", null);
    }

    /**
     * r12 (T53 b, T57): A and B aligned, then B and C: enabled and applied; B and C aligned and superimposed (each where
     * the B and C alignment puts it on fresh structures, bit for bit), A back at its own placement and not aligned; no
     * pair kept.
     */
    @Test
    public void r12ThreeStructuresTwoByTwo() throws Exception {
        Structure[] pair = alignmentPair("aln_r12");
        Structure c = third("aln_r12_c", 'A');
        File fa = pair[0].getSources().get(0);
        File fb = pair[1].getSources().get(0);
        File fc = c.getSources().get(0);
        Map<File, List<javax.vecmath.Point3f>> fresh = freshPlacements(fa);
        Map<File, List<javax.vecmath.Point3f>> bc = alignedFresh(fb, fc);
        select(pair[0], pair[1]);
        Aligned g = new Aligned("r12", pair);
        cz.caver.nma.gui.fluctuation.FluctuationTopComponent w = fluctuationWindow();
        try {
            check("r12: A and B aligned", pressAndApply(w, g, 1, pair[0]));
            select(pair[1], c);
            refresh(w);
            check("r12: Align enabled for B and C", alignButton(w).isEnabled());
            check("r12: B and C computed and applied", pressAndApply(w, g, 2, pair[1]));
            check("r12: B and C aligned, A not (" + aligned(pair[0]) + ", " + aligned(pair[1]) + ", " + aligned(c) + ")",
                    !aligned(pair[0]) && aligned(pair[1]) && aligned(c));
            String cb = compared(bc.get(fb), placement(pair[1]));
            String cc = compared(bc.get(fc), placement(c));
            String ca = compared(fresh.get(fa), placement(pair[0]));
            check("r12: B and C superimposed as their alignment puts them (" + cb + "; " + cc + ")", "equal".equals(cb) && "equal".equals(cc));
            check("r12: A at its own placement (" + ca + ")", "equal".equals(ca));
            List<String> pairs = new ArrayList<>();
            for (Field f : cz.caver.nma.NMAController.class.getDeclaredFields()) {
                String t = f.getGenericType().getTypeName();
                if (f.getName().toLowerCase(java.util.Locale.ROOT).contains("align") && t.contains("Pair")) {
                    pairs.add(f.getName());
                }
            }
            check("r12: no alignment field keeps a pair " + pairs, pairs.isEmpty());
        } finally {
            detach(w);
        }
        g.finishState("r12");
        finish("r12 three structures aligned two by two", null);
    }

    /**
     * r13 (T53 c): the state is set by the apply step only: a stopped alignment (a structure removed) and a refused one
     * (a structure busy) leave it as it was; a removed structure's state goes with it; the button stays usable.
     */
    @Test
    public void r13AlignedStateByTheApplyOnly() throws Exception {
        Structure[] pair = alignmentPair("aln_r13");
        Structure c = third("aln_r13_c", 'A');
        Structure d = third("aln_r13_d", 'B');
        select(pair[0], pair[1]);
        Aligned g = new Aligned("r13", pair);
        cz.caver.nma.gui.fluctuation.FluctuationTopComponent w = fluctuationWindow();
        try {
            check("r13: A and B aligned", pressAndApply(w, g, 1, pair[0]));
            check("r13: C not aligned before its request", !aligned(c));
            select(pair[1], c);
            refresh(w);
            SwingUtilities.invokeAndWait(alignButton(w)::doClick);
            boolean started = g.standIn.awaitStarted(2, 30);
            check("r13: B and C requested", started);
            if (started) {
                RoundTrip.structures.clearActiveStructures();
                RoundTrip.structures.setActiveStructure(pair[0]);
                NetworkFixture.close(c);
                if (!g.standIn.awaitGone(2, 30)) {
                    g.standIn.release(2, "run");
                    g.standIn.awaitGone(2, 120);
                }
                waitForCharts();
            }
            flushScreen();
            check("r13: a stopped alignment leaves A and B aligned", aligned(pair[0]) && aligned(pair[1]));
            check("r13: and the removed C not aligned (" + aligned(c) + ")", !aligned(c));
            // refused: a structure busy (a write step holds its lock) when Align is pressed
            select(d, pair[0]);
            refresh(w);
            boolean dBefore = aligned(d);
            RoundTrip.structures.lockStructureWrite(d);
            try {
                SwingUtilities.invokeAndWait(alignButton(w)::doClick);
            } finally {
                RoundTrip.structures.unlockStructureWrite(d);
            }
            flushScreen();
            check("r13: a refused alignment leaves D as it was (" + dBefore + " | " + aligned(d) + ")", aligned(d) == dBefore);
            check("r13: no Mustang started for the refused press", !g.standIn.awaitStarted(3, 5));
            RoundTrip.structures.clearActiveStructures();
            RoundTrip.structures.setActiveStructure(d);
            Map<File, List<javax.vecmath.Point3f>> freshA = freshPlacements(pair[0].getSources().get(0));
            int ended = endedLines();
            NetworkFixture.close(pair[1]);
            flushScreen();
            check("r13: the removed B's state went with it (" + aligned(pair[1]) + ")", !aligned(pair[1]));
            // T57 rule 3: the removal ends the alignment: A not aligned, back at its own placement, one line
            String ca = compared(freshA.get(pair[0].getSources().get(0)), placement(pair[0]));
            check("r13: B's removal ended the alignment: A not aligned (" + aligned(pair[0]) + ")", !aligned(pair[0]));
            check("r13: A back at its own placement (" + ca + ")", "equal".equals(ca));
            check("r13: one line of the ended alignment (" + (endedLines() - ended) + ")", endedLines() - ended == 1);
            select(pair[0], d);
            refresh(w);
            check("r13: Align usable for the others", alignButton(w).isEnabled());
        } finally {
            detach(w);
        }
        g.finishState("r13");
        finish("r13 the aligned state by the apply only", null);
    }

    /** Reopens the workspace as this class's c3 and c4 load one: the NMA controller listening to the workspace. */
    private static boolean loadAsTheApplication(File cws, com.caversoft.structure.controller.StructureListener renderer)
            throws Exception {
        RoundTrip.isolate();
        // after isolate, which drops the session's structure listeners: the renderer's, then the controller's
        RoundTrip.structures.addStructureListener(renderer);
        RoundTrip.structures.addStructureListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceDataListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceStateListener(NetworkFixture.nma);
        try {
            java.util.concurrent.ExecutorService loader = java.util.concurrent.Executors.newSingleThreadExecutor();
            try {
                return loader.submit(() -> RoundTrip.workspace.load(cws)).get(300, TimeUnit.SECONDS);
            } finally {
                loader.shutdown();
            }
        } finally {
            RoundTrip.structures.removeStructureListener(NetworkFixture.nma);
            RoundTrip.structures.removeStructureListener(renderer);
            RoundTrip.workspace.removeWorkspaceListener(NetworkFixture.nma);
            RoundTrip.workspace.removeWorkspaceDataListener(NetworkFixture.nma);
            RoundTrip.workspace.removeWorkspaceStateListener(NetworkFixture.nma);
        }
    }

    /**
     * One save and reopen in the test home (T53 d, e): a pair with fluctuations (a save keeps the view flag only for a
     * structure that has them), aligned or not, the view on or off. Returns what the reopen shows: transforms re-applied,
     * each structure's aligned state, the view flag, and what the chart draws.
     */
    private String saveAndReopen(String tag, boolean align, boolean viewOn) throws Exception {
        Structure[] pair = alignmentPair(tag);
        for (Structure s : pair) {
            NMAResult r = NetworkFixture.modes(s);
            NetworkFixture.nma.computeFluctuationsSequentially(s, r);
            NetworkFixture.nma.setFluctuationBooleanStructMap(s, true);
        }
        if (align) {
            setStandIn(null);
            settle(NetworkFixture.nma.applyMustangMultipleStructureAlignment(Arrays.asList(pair)));
            waitForCharts();
        }
        Map<String, String> before = new java.util.HashMap<>();
        for (Structure s : pair) {
            before.put(s.getName(), transforms(s));
        }
        NetworkFixture.nma.setIsStructuralAlignmentToggle(viewOn);
        File cws = new File(RoundTrip.folder("apply122_align/" + tag), tag + ".cws");
        // saved as this class saves its c3 and c4 workspace: the NMA controller listening to the workspace
        RoundTrip.isolate();
        RoundTrip.workspace.addWorkspaceListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceDataListener(NetworkFixture.nma);
        try {
            assertTrue(tag + ": saved", RoundTrip.workspace.save(cws, true, true));
        } finally {
            RoundTrip.workspace.removeWorkspaceListener(NetworkFixture.nma);
            RoundTrip.workspace.removeWorkspaceDataListener(NetworkFixture.nma);
        }
        for (Structure s : pair) {
            NetworkFixture.close(s);
        }
        RoundTrip.clearSession();
        int applied = lines("Applying reference-based alignment", null);
        int nmaLoaded = lines("(NMA load part) completed successfully", null);
        // the renderer makes a structure's renderable as it is added, as the application's does
        com.caversoft.structure.controller.StructureListener renderer = new com.caversoft.structure.controller.StructureListener() {
            @Override
            public void structureAdded(com.caversoft.structure.controller.StructureEvent e) {
                for (Structure s : RoundTrip.structures.getStructures()) {
                    try {
                        renderable(s);
                    } catch (Exception ignored) {
                        // none made: transforms read "none"
                    }
                }
            }

            @Override
            public void structureRemoved(com.caversoft.structure.controller.StructureEvent e) {
            }

            @Override
            public void structureChanged(com.caversoft.structure.controller.StructureEvent e) {
            }
        };
        StringBuilder out = new StringBuilder();
        try {
            assertTrue(tag + ": reopened", loadAsTheApplication(cws, renderer));
            long end = System.currentTimeMillis() + 180_000;
            while (System.currentTimeMillis() < end && (RoundTrip.structures.getStructures().size() < 2
                    || lines("(NMA load part) completed successfully", null) < nmaLoaded + 2
                    || (align && lines("Applying reference-based alignment", null) == applied))) {
                Thread.sleep(50);
            }
            waitForCharts();
            flushScreen();
            List<Structure> loaded = new ArrayList<>(RoundTrip.structures.getStructures());
            boolean reapplied = true;
            for (Structure s : loaded) {
                reapplied &= before.get(s.getName()) != null && before.get(s.getName()).equals(transforms(s));
                opened.add(s);
            }
            out.append("transforms ").append(align ? (reapplied ? "re-applied" : "NOT re-applied") : "as before")
                    .append(", aligned");
            for (Structure s : loaded) {
                out.append(' ').append(aligned(s));
            }
            out.append(", view ").append(NetworkFixture.nma.isStructuralAlignmentToggle());
            select(loaded.toArray(new Structure[0]));
            out.append(", chart draws the aligned view ").append(drawsAlignedView());
        } finally {
            RoundTrip.structures.removeStructureListener(renderer);
        }
        return out.toString();
    }

    /** The session's structures removed as the application removes them: the controller told of each (apply 123). */
    private static void closeAsTheApplication() throws Exception {
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(s);
        }
        RoundTrip.clearSession();
    }

    /**
     * r14 (T53 d): the load by a real save and reopen. Saved aligned with the view on: re-applied, aligned, view on (as
     * today). Saved aligned with the view off: re-applied, aligned, view off (today: not aligned). Saved without an
     * alignment, the view on: not aligned, the view as saved.
     */
    @Test
    public void r14AlignmentSavedAndReopened() throws Exception {
        String on = saveAndReopen("aln_r14_on", true, true);
        check("r14: saved aligned, view on: " + on, on.startsWith("transforms re-applied, aligned true true, view true"));
        closeAsTheApplication();
        String off = saveAndReopen("aln_r14_off", true, false);
        check("r14: saved aligned, view off: " + off, off.startsWith("transforms re-applied, aligned true true, view false"));
        closeAsTheApplication();
        String none = saveAndReopen("aln_r14_none", false, true);
        check("r14: saved without an alignment, view on: " + none, none.startsWith("transforms as before, aligned false false, view true"));
        out.println("ALIGNREOPEN|" + on + " || " + off + " || " + none);
        System.out.println("ALIGNREOPEN|" + on + " || " + off + " || " + none);
        quiet();
        finish("r14 an alignment saved and reopened", null);
    }

    /**
     * r15 (T53 e): reopening the window keeps the view flag as the user set it (an aligned pair, the view off), and the
     * aligned view is offered only when the shown structures are aligned; what the chart draws otherwise.
     */
    @Test
    public void r15TheViewIsAPreference() throws Exception {
        Structure[] pair = alignmentPair("aln_r15");
        Structure c = third("aln_r15_c", 'A');
        // a save keeps the view flag only for a structure with fluctuations (T56 C's save below)
        NMAResult fluctuations = NetworkFixture.modes(c);
        NetworkFixture.nma.computeFluctuationsSequentially(c, fluctuations);
        NetworkFixture.nma.setFluctuationBooleanStructMap(c, true);
        setStandIn(null);
        settle(NetworkFixture.nma.applyMustangMultipleStructureAlignment(Arrays.asList(pair)));
        waitForCharts();
        NetworkFixture.nma.setIsStructuralAlignmentToggle(false);
        cz.caver.nma.gui.fluctuation.FluctuationTopComponent w = fluctuationWindow();
        try {
            Method componentOpened = cz.caver.nma.gui.fluctuation.FluctuationTopComponent.class.getDeclaredMethod("componentOpened");
            componentOpened.setAccessible(true);
            SwingUtilities.invokeAndWait(() -> {
                try {
                    componentOpened.invoke(w);
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
            flushScreen();
            check("r15: reopening the window keeps the view off (" + NetworkFixture.nma.isStructuralAlignmentToggle() + ")",
                    !NetworkFixture.nma.isStructuralAlignmentToggle());
            select(pair[0], pair[1]);
            refresh(w);
            check("r15: the aligned view offered for the aligned pair", viewToggle(w).isEnabled());
            NetworkFixture.nma.setIsStructuralAlignmentToggle(true);
            select(pair[0], c);
            refresh(w);
            boolean offered = viewToggle(w).isEnabled() && !viewToggle(w).isSelected();
            boolean draws = drawsAlignedView();
            out.println("ALIGNVIEW|A and C (C not aligned), the view on: toggle enabled " + viewToggle(w).isEnabled()
                    + ", selected " + viewToggle(w).isSelected() + ", the chart draws the aligned view " + draws);
            check("r15: with a structure not aligned shown, the chart does not draw the aligned view (" + draws + ")", !draws);
            NetworkFixture.nma.setIsStructuralAlignmentToggle(false);
            refresh(w);
            check("r15: and the aligned view is not offered (" + viewToggle(w).isEnabled() + ")", !viewToggle(w).isEnabled());

            // T56 C (apply 123): the toggle shows what the chart draws, the preference kept meanwhile
            NetworkFixture.nma.setIsStructuralAlignmentToggle(true);
            select(pair[0], c);
            SwingUtilities.invokeAndWait(() -> {
                try {
                    componentOpened.invoke(w);
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
            refresh(w);
            check("r15 C: the preference on, a shown structure not aligned: the toggle unpressed (" + viewToggle(w).isSelected() + ")",
                    !viewToggle(w).isSelected());
            check("r15 C: and disabled (" + viewToggle(w).isEnabled() + ")", !viewToggle(w).isEnabled());
            check("r15 C: the chart unaligned", !drawsAlignedView());
            check("r15 C: the preference kept", NetworkFixture.nma.isStructuralAlignmentToggle());
            select(pair[0], pair[1]);
            refresh(w);
            check("r15 C: the shown structures aligned: the toggle pressed (" + viewToggle(w).isSelected() + ")", viewToggle(w).isSelected());
            check("r15 C: and the aligned view drawn", drawsAlignedView());
            check("r15 C: and enabled (" + viewToggle(w).isEnabled() + ")", viewToggle(w).isEnabled());
            select(pair[0], c);
            refresh(w);
            check("r15 C: unaligned again before the save: the toggle unpressed (" + viewToggle(w).isSelected() + ")", !viewToggle(w).isSelected());
        } finally {
            detach(w);
        }
        // a save made in the unaligned state stores the preference (on), and a reopen keeps it
        try {
            File cws = new File(RoundTrip.folder("apply123_r15"), "r15.cws");
            saveSession(cws);
            int withModes = 0;
            for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
                withModes += NetworkFixture.nma.getLatestCompletedNMAResultByStructure(s).isPresent() ? 1 : 0;
                NetworkFixture.close(s);
            }
            RoundTrip.clearSession();
            NetworkFixture.nma.setIsStructuralAlignmentToggle(false);
            int nmaLoaded = lines("(NMA load part) completed successfully", null);
            assertTrue("r15: reopened", loadAsTheApplication(cws, renderer()));
            awaitReopened(nmaLoaded, withModes);
            for (Structure s : RoundTrip.structures.getStructures()) {
                opened.add(s);
            }
            check("r15 C: the preference saved in the unaligned state and kept by the reopen ("
                    + NetworkFixture.nma.isStructuralAlignmentToggle() + ")", NetworkFixture.nma.isStructuralAlignmentToggle());
        } finally {
            NetworkFixture.nma.setIsStructuralAlignmentToggle(false);
        }
        quiet();
        finish("r15 the view is a preference", null);
    }

    /**
     * r16 (T53 f): an aligned pair's fluctuations and the alignment's gap map, the aligned view's inputs, digested
     * (compared across runs, tip against the change; r8 digests the transforms).
     */
    @Test
    public void r16AlignedChartInputs() throws Exception {
        Structure[] pair = alignmentPair("aln_r16");
        for (Structure s : pair) {
            NMAResult r = NetworkFixture.modes(s);
            NetworkFixture.nma.computeFluctuationsSequentially(s, r);
        }
        setStandIn(null);
        settle(NetworkFixture.nma.applyMustangMultipleStructureAlignment(Arrays.asList(pair)));
        waitForCharts();
        StringBuilder b = new StringBuilder();
        for (Structure s : pair) {
            b.append(s.getName()).append(" gaps ").append(NetworkFixture.nma.getReturnAlignment().get(s)).append(" flucts");
            Map<String, String> byMode = new java.util.TreeMap<>();
            Map<NMA, Map<com.caversoft.structure.primary.Residue, Double>> flucts = NetworkFixture.nma.getFluctMapRawByMode(s);
            for (Map.Entry<NMA, Map<com.caversoft.structure.primary.Residue, Double>> e
                    : (flucts == null ? new java.util.HashMap<NMA, Map<com.caversoft.structure.primary.Residue, Double>>() : flucts).entrySet()) {
                Map<String, String> byResidue = new java.util.TreeMap<>();
                for (Map.Entry<com.caversoft.structure.primary.Residue, Double> v : e.getValue().entrySet()) {
                    com.caversoft.structure.primary.Residue r = v.getKey();
                    byResidue.put(String.format("%s%06d", r.getChain() == null ? "" : r.getChain().getIdentifier(), r.getSequenceNumber()),
                            Long.toHexString(Double.doubleToLongBits(v.getValue())));
                }
                byMode.put(String.format("%05d", e.getKey().getNumber()), byResidue.toString());
            }
            b.append(byMode).append('\n');
        }
        String d = digestText(b.toString());
        out.println("ALIGNFLUCT|r16 " + d);
        System.out.println("ALIGNFLUCT|r16 " + d);
        check("r16: both structures in the alignment's map", NetworkFixture.nma.getReturnAlignment().containsKey(pair[0])
                && NetworkFixture.nma.getReturnAlignment().containsKey(pair[1]));
        quiet();
        finish("r16 the aligned chart's inputs", null);
    }

    // ---------------------------------------------------------------- r17 and r18, one alignment at a time (T56, T57)

    /**
     * Each atom's frame-0 position where the scene puts the structure: its renderable's centering translation, then its
     * rotation (stored transposed), then its translation, as CenteringUtils.getStructureViewMatrix places a structure;
     * the scene centre and the camera, the same for every structure, left out (apply 123).
     */
    private static List<javax.vecmath.Point3f> placement(Structure s) throws Exception {
        renderable(s);
        cz.caver.renderer.RenderManager rm = org.openide.util.Lookup.getDefault().lookup(cz.caver.renderer.RenderManager.class);
        cz.caver.renderer.renderable.RenderableStructure rs = rm.getRenderableStructure(s);
        javax.vecmath.Matrix4f t = new javax.vecmath.Matrix4f();
        t.setIdentity();
        t.setTranslation(rs.getTranslation());
        javax.vecmath.Matrix4f c = new javax.vecmath.Matrix4f();
        c.setIdentity();
        c.setTranslation(rs.getCenteringTranslation());
        javax.vecmath.Matrix4f r = new javax.vecmath.Matrix4f(rs.getRotation());
        r.transpose();
        javax.vecmath.Matrix4f m = new javax.vecmath.Matrix4f();
        m.setIdentity();
        m.mul(t);
        m.mul(r);
        m.mul(c);
        List<javax.vecmath.Point3f> out = new ArrayList<>();
        for (com.caversoft.structure.primary.Atom a : s.getAtoms()) {
            javax.vecmath.Vector3f p = a.getPosition(0);
            javax.vecmath.Point3f q = new javax.vecmath.Point3f(p.x, p.y, p.z);
            m.transform(q);
            out.add(q);
        }
        return out;
    }

    /** Two placements: "equal" bit for bit, or how many atoms differ and the largest distance. */
    private static String compared(List<javax.vecmath.Point3f> a, List<javax.vecmath.Point3f> b) {
        if (a == null || b == null || a.size() != b.size()) {
            return "not comparable";
        }
        int differ = 0;
        double worst = 0;
        for (int i = 0; i < a.size(); i++) {
            javax.vecmath.Point3f p = a.get(i);
            javax.vecmath.Point3f q = b.get(i);
            if (Float.floatToIntBits(p.x) != Float.floatToIntBits(q.x) || Float.floatToIntBits(p.y) != Float.floatToIntBits(q.y)
                    || Float.floatToIntBits(p.z) != Float.floatToIntBits(q.z)) {
                differ++;
                worst = Math.max(worst, p.distance(q));
            }
        }
        return differ == 0 ? "equal" : String.format(java.util.Locale.ROOT, "%d atoms differ, largest %.4f A", differ, worst);
    }

    private Structure openForReopen(File f, String name) throws Exception {
        Structure s = NetworkFixture.open(f, name);
        opened.add(s);
        renderable(s);
        NetworkFixture.modes(s);
        return s;
    }

    private static void alignNow(Structure... structures) throws Exception {
        setStandIn(null);
        settle(NetworkFixture.nma.applyMustangMultipleStructureAlignment(Arrays.asList(structures)));
        waitForCharts();
    }

    /** T57's rule 4 lines so far: an alignment ended, its structures and the reason named. */
    private static int endedLines() {
        int n = 0;
        for (String line : new ArrayList<>(RoundTrip.log.lines)) {
            n += line.contains("The alignment of ") && line.contains(" ended: ") ? 1 : 0;
        }
        return n;
    }

    /** Each file's structure freshly loaded, alone: its placement. */
    private static Map<File, List<javax.vecmath.Point3f>> freshPlacements(File... files) throws Exception {
        Map<File, List<javax.vecmath.Point3f>> out = new java.util.LinkedHashMap<>();
        for (File f : files) {
            Structure s = NetworkFixture.open(f, "fresh_" + f.getName().replace(".pdb", ""));
            renderable(s);
            out.put(f, placement(s));
            NetworkFixture.close(s);
        }
        return out;
    }

    /** The request applied to its structures freshly loaded from the same files, in the same order: their placements. */
    private static Map<File, List<javax.vecmath.Point3f>> alignedFresh(File... files) throws Exception {
        List<Structure> fresh = new ArrayList<>();
        for (File f : files) {
            Structure s = NetworkFixture.open(f, "fresh_" + f.getName().replace(".pdb", ""));
            renderable(s);
            fresh.add(s);
        }
        alignNow(fresh.toArray(new Structure[0]));
        Map<File, List<javax.vecmath.Point3f>> out = new java.util.LinkedHashMap<>();
        for (int k = 0; k < files.length; k++) {
            out.put(files[k], placement(fresh.get(k)));
        }
        for (Structure s : fresh) {
            NetworkFixture.close(s);
        }
        return out;
    }

    /** Waits for a reopen's NMA parts and its alignment's re-apply, then for the controller and the screen. */
    private static void awaitReopened(int nmaLoadedBefore, int withModes) throws Exception {
        long end = System.currentTimeMillis() + 180_000;
        while (System.currentTimeMillis() < end && lines("(NMA load part) completed successfully", null) < nmaLoadedBefore + withModes) {
            Thread.sleep(50);
        }
        waitForCharts();
        flushScreen();
    }

    /** The renderer's part a test JVM lacks: a structure's renderable made as it is added, as the application's is. */
    private static com.caversoft.structure.controller.StructureListener renderer() {
        return new com.caversoft.structure.controller.StructureListener() {
            @Override
            public void structureAdded(com.caversoft.structure.controller.StructureEvent e) {
                for (Structure s : RoundTrip.structures.getStructures()) {
                    try {
                        renderable(s);
                    } catch (Exception ignored) {
                        // none made
                    }
                }
            }

            @Override
            public void structureRemoved(com.caversoft.structure.controller.StructureEvent e) {
            }

            @Override
            public void structureChanged(com.caversoft.structure.controller.StructureEvent e) {
            }
        };
    }

    /** The session saved as this class saves its workspaces (the NMA controller listening). */
    private static void saveSession(File cws) throws Exception {
        RoundTrip.isolate();
        RoundTrip.workspace.addWorkspaceListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceDataListener(NetworkFixture.nma);
        try {
            assertTrue(cws.getName() + ": saved", RoundTrip.workspace.save(cws, true, true));
        } finally {
            RoundTrip.workspace.removeWorkspaceListener(NetworkFixture.nma);
            RoundTrip.workspace.removeWorkspaceDataListener(NetworkFixture.nma);
        }
    }

    /**
     * One case of T57: (1) on screen now, each member of the current alignment (members) where the same request puts it on
     * freshly loaded structures (current), every other structure where its fresh load puts it (fresh), bit for bit, and
     * aligned exactly when a member; (3) the rule 4 lines since the case began; then a real save and reopen in the test
     * home, (2) each structure's placement and aligned state after it as at the save. Returns the case's table row.
     */
    private String t57Case(String tag, Map<File, List<javax.vecmath.Point3f>> fresh, Map<File, List<javax.vecmath.Point3f>> current,
            List<Structure> members, int endedSince, int endedExpected) throws Exception {
        StringBuilder row = new StringBuilder(tag);
        Map<String, List<javax.vecmath.Point3f>> atSave = new java.util.LinkedHashMap<>();
        Map<String, Boolean> alignedAtSave = new java.util.LinkedHashMap<>();
        int withModes = 0;
        for (Structure s : RoundTrip.structures.getStructures()) {
            boolean member = members.contains(s);
            File f = s.getSources().get(0);
            List<javax.vecmath.Point3f> now = placement(s);
            String c = compared(member ? current.get(f) : fresh.get(f), now);
            boolean a = aligned(s);
            check("r17 " + tag + ": " + s.getName() + (member ? " where the alignment puts it on fresh structures (" : " at its own placement (")
                    + c + ")", "equal".equals(c));
            check("r17 " + tag + ": " + s.getName() + " aligned " + a + ", a member " + member, a == member);
            row.append(" | ").append(s.getName()).append(member ? " member: " : ": ").append(c).append(", aligned ").append(a);
            atSave.put(s.getName(), now);
            alignedAtSave.put(s.getName(), a);
            withModes += NetworkFixture.nma.getLatestCompletedNMAResultByStructure(s).isPresent() ? 1 : 0;
        }
        int ended = endedLines() - endedSince;
        check("r17 " + tag + ": " + endedExpected + " line(s) of an ended alignment (" + ended + ")", ended == endedExpected);
        row.append(" | ended lines ").append(ended);
        File cws = new File(RoundTrip.folder("apply123_t57/" + tag), tag + ".cws");
        // a save that stores an alignment: its reopen is read after the re-apply's end
        int reapplied = NetworkFixture.nma.getMustangWrapperMapByStructList() != null ? RoundTrip.alignmentEnds() : -1;
        saveSession(cws);
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(s);
        }
        RoundTrip.clearSession();
        int nmaLoaded = lines("(NMA load part) completed successfully", null);
        assertTrue(tag + ": reopened", loadAsTheApplication(cws, renderer()));
        awaitReopened(nmaLoaded, withModes);
        RoundTrip.awaitAlignmentReapplied(reapplied);
        row.append(" || reopened:");
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            opened.add(s);
            String c = compared(atSave.get(s.getName()), placement(s));
            boolean a = aligned(s);
            check("r17 " + tag + ": " + s.getName() + " after the reopen where the save showed it (" + c + ")", "equal".equals(c));
            check("r17 " + tag + ": " + s.getName() + " aligned after the reopen as at the save (" + alignedAtSave.get(s.getName())
                    + " -> " + a + ")", Boolean.valueOf(a).equals(alignedAtSave.get(s.getName())));
            row.append(" ").append(s.getName()).append(": ").append(c).append(", aligned ").append(a).append(';');
        }
        out.println("T57|" + row);
        System.out.println("T57|" + row);
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(s);
        }
        RoundTrip.clearSession();
        return row.toString();
    }

    /**
     * r17 (T57, T56 A, apply 123): one alignment at a time. A new alignment's apply first ends the earlier one (its
     * structures back at their own placement), a removal ends the alignment it belongs to, a stopped or refused request
     * ends nothing; a reopen shows each structure where the save showed it. The eleven cases a to m, each by placements.
     */
    @Test
    public void r17OneAlignmentAtATime() throws Exception {
        RoundTrip.clearSession();
        File fa = NetworkFixture.onlyChain(NetworkFixture.t3r(), "aln_r17_a", 'A');
        File fb = NetworkFixture.onlyChain(NetworkFixture.t3r(), "aln_r17_b", 'B');
        File fc = NetworkFixture.onlyChain(NetworkFixture.t3r(), "aln_r17_c", 'A');
        File fd = NetworkFixture.onlyChain(NetworkFixture.t3r(), "aln_r17_d", 'B');
        Map<File, List<javax.vecmath.Point3f>> fresh = freshPlacements(fa, fb, fc, fd);
        Map<File, List<javax.vecmath.Point3f>> ab = alignedFresh(fa, fb);
        Map<File, List<javax.vecmath.Point3f>> bc = alignedFresh(fb, fc);
        Map<File, List<javax.vecmath.Point3f>> cd = alignedFresh(fc, fd);
        String probe = "fresh A against A as the reference of A and B: " + compared(fresh.get(fa), ab.get(fa));
        out.println("PLACEMENT|" + probe);
        System.out.println("PLACEMENT|" + probe);

        int since = endedLines();
        Structure a = openForReopen(fa, "aln_r17_a");
        Structure b = openForReopen(fb, "aln_r17_b");
        alignNow(a, b);
        t57Case("a_A_B_aligned", fresh, ab, Arrays.asList(a, b), since, 0);

        since = endedLines();
        a = openForReopen(fa, "aln_r17_a");
        b = openForReopen(fb, "aln_r17_b");
        alignNow(a, b);
        NetworkFixture.close(b);
        t57Case("b_B_removed", fresh, null, Collections.emptyList(), since, 1);

        since = endedLines();
        a = openForReopen(fa, "aln_r17_a");
        b = openForReopen(fb, "aln_r17_b");
        alignNow(a, b);
        NetworkFixture.close(a);
        NetworkFixture.close(b);
        openForReopen(fa, "aln_r17_a");
        openForReopen(fb, "aln_r17_b");
        t57Case("c_same_files_again", fresh, null, Collections.emptyList(), since, 1);

        since = endedLines();
        a = openForReopen(fa, "aln_r17_a");
        b = openForReopen(fb, "aln_r17_b");
        alignNow(a, b);
        NetworkFixture.close(a);
        NetworkFixture.close(b);
        openForReopen(fc, "aln_r17_c");
        openForReopen(fd, "aln_r17_d");
        t57Case("d_two_others", fresh, null, Collections.emptyList(), since, 1);

        since = endedLines();
        a = openForReopen(fa, "aln_r17_a");
        b = openForReopen(fb, "aln_r17_b");
        alignNow(a, b);
        openForReopen(fc, "aln_r17_c");
        t57Case("e_C_added", fresh, ab, Arrays.asList(a, b), since, 0);

        since = endedLines();
        a = openForReopen(fa, "aln_r17_a");
        b = openForReopen(fb, "aln_r17_b");
        alignNow(a, b);
        NetworkFixture.close(a);
        t57Case("g_reference_removed", fresh, null, Collections.emptyList(), since, 1);

        since = endedLines();
        a = openForReopen(fa, "aln_r17_a");
        b = openForReopen(fb, "aln_r17_b");
        Structure c = openForReopen(fc, "aln_r17_c");
        alignNow(a, b, c);
        NetworkFixture.close(c);
        t57Case("h_one_of_three_removed", fresh, null, Collections.emptyList(), since, 1);

        since = endedLines();
        a = openForReopen(fa, "aln_r17_a");
        b = openForReopen(fb, "aln_r17_b");
        c = openForReopen(fc, "aln_r17_c");
        alignNow(a, b);
        alignNow(b, c);
        t57Case("j_A_B_then_B_C", fresh, bc, Arrays.asList(b, c), since, 1);

        since = endedLines();
        a = openForReopen(fa, "aln_r17_a");
        b = openForReopen(fb, "aln_r17_b");
        alignNow(a, b);
        alignNow(a, b);
        t57Case("k_A_B_twice", fresh, ab, Arrays.asList(a, b), since, 1);

        since = endedLines();
        a = openForReopen(fa, "aln_r17_a");
        b = openForReopen(fb, "aln_r17_b");
        c = openForReopen(fc, "aln_r17_c");
        Structure d = openForReopen(fd, "aln_r17_d");
        alignNow(a, b);
        alignNow(c, d);
        t57Case("l_A_B_then_C_D", fresh, cd, Arrays.asList(c, d), since, 1);

        // m: A and B aligned; a request for B and C stopped by its bar's Cancel; one for B and E refused (E's file changed
        // during the run); E then removed: A and B as they were, nothing ended
        since = endedLines();
        a = openForReopen(fa, "aln_r17_a");
        b = openForReopen(fb, "aln_r17_b");
        c = openForReopen(fc, "aln_r17_c");
        alignNow(a, b);
        StandIn held = new StandIn("r17_m");
        setStandIn(held.script.getAbsolutePath());
        Promise<?> stopped = NetworkFixture.nma.applyMustangMultipleStructureAlignment(Arrays.asList(b, c));
        check("r17 m: the request for B and C started", held.awaitStarted(1, 60));
        cancelBar(ALIGN_BAR);
        if (!held.awaitGone(1, 30)) {
            held.release(1, "run");
            held.awaitGone(1, 120);
        }
        settle(stopped);
        waitForCharts();
        Structure e = openForReopen(NetworkFixture.onlyChain(NetworkFixture.t3r(), "aln_r17_e", 'A'), "aln_r17_e");
        List<File> sources = new ArrayList<>(e.getSources());
        sources.add(NetworkFixture.onlyChain(NetworkFixture.t3r(), "aln_r17_e2", 'B'));
        e.setSources(sources);
        @SuppressWarnings("unchecked")
        Map<Structure, Integer> frames = (Map<Structure, Integer>) field(NetworkFixture.nma, "activeInitialStructureSnapshotIdMapByStruct");
        frames.put(e, 0);
        int refusedBefore = lines("was not applied: a structure's file changed during the run", null);
        Promise<?> refused = NetworkFixture.nma.applyMustangMultipleStructureAlignment(Arrays.asList(b, e));
        check("r17 m: the request for B and E started", held.awaitStarted(2, 60));
        frames.put(e, 1);
        held.release(2, "run");
        held.awaitGone(2, 120);
        settle(refused);
        waitForCharts();
        check("r17 m: the request for B and E refused, one line", lines("was not applied: a structure's file changed during the run", null)
                - refusedBefore == 1);
        setStandIn(null);
        NetworkFixture.close(e);
        t57Case("m_stopped_and_refused", fresh, ab, Arrays.asList(a, b), since, 0);
        quiet();
        finish("r17 one alignment at a time", null);
    }

    /** A field of the controller set, as an older version's session left it (r18 forges e464d053f's saves). */
    private static void setControllerField(String name, Object value) throws Exception {
        Field f = cz.caver.nma.NMAController.class.getDeclaredField(name);
        f.setAccessible(true);
        f.set(NetworkFixture.nma, value);
    }

    /**
     * r18 (T57 rule 5, apply 123): a stored alignment whose listed structures and the loaded ones do not match one to
     * one is not re-applied: nobody aligned, each structure where the save showed it, one line saying why. The session
     * an older version saved in cases g and h (its kept alignment outliving a removed structure) is forged here by
     * putting the kept alignment back after the removal.
     */
    @Test
    public void r18TheLoadReappliesOnlyAOneToOneMatch() throws Exception {
        RoundTrip.clearSession();
        File fa = NetworkFixture.onlyChain(NetworkFixture.t3r(), "aln_r18_a", 'A');
        File fb = NetworkFixture.onlyChain(NetworkFixture.t3r(), "aln_r18_b", 'B');
        File fc = NetworkFixture.onlyChain(NetworkFixture.t3r(), "aln_r18_c", 'A');
        for (String tag : new String[]{"g", "h"}) {
            Structure a = openForReopen(fa, "aln_r18_a");
            Structure b = openForReopen(fb, "aln_r18_b");
            Structure c = tag.equals("h") ? openForReopen(fc, "aln_r18_c") : null;
            if (c == null) {
                alignNow(a, b);
            } else {
                alignNow(a, b, c);
            }
            Object kept = field(NetworkFixture.nma, "mustangWrapperMapByStructList");
            @SuppressWarnings("unchecked")
            Map<Structure, List<String>> gaps = new java.util.HashMap<>((Map<Structure, List<String>>) field(NetworkFixture.nma, "returnAlignment"));
            NetworkFixture.close(c == null ? a : c);
            setControllerField("mustangWrapperMapByStructList", kept);
            setControllerField("returnAlignment", gaps);
            Map<String, List<javax.vecmath.Point3f>> atSave = new java.util.LinkedHashMap<>();
            int withModes = 0;
            for (Structure s : RoundTrip.structures.getStructures()) {
                atSave.put(s.getName(), placement(s));
                withModes += NetworkFixture.nma.getLatestCompletedNMAResultByStructure(s).isPresent() ? 1 : 0;
            }
            File cws = new File(RoundTrip.folder("apply123_r18/" + tag), tag + ".cws");
            saveSession(cws);
            for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
                NetworkFixture.close(s);
            }
            RoundTrip.clearSession();
            int nmaLoaded = lines("(NMA load part) completed successfully", null);
            int why = lines("was not re-applied", null);
            int applied = lines("Applying reference-based alignment", null);
            int reapplied = RoundTrip.alignmentEnds();
            assertTrue(tag + ": reopened", loadAsTheApplication(cws, renderer()));
            awaitReopened(nmaLoaded, withModes);
            RoundTrip.awaitAlignmentReapplied(reapplied);
            StringBuilder row = new StringBuilder("r18 " + tag + ":");
            for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
                opened.add(s);
                String cmp = compared(atSave.get(s.getName()), placement(s));
                check("r18 " + tag + ": " + s.getName() + " not aligned after the reopen", !aligned(s));
                check("r18 " + tag + ": " + s.getName() + " where the save showed it (" + cmp + ")", "equal".equals(cmp));
                row.append(' ').append(s.getName()).append(": ").append(cmp).append(", aligned ").append(aligned(s)).append(';');
            }
            int n = lines("was not re-applied", null) - why;
            check("r18 " + tag + ": one line saying why (" + n + "): " + RoundTrip.linesWith("was not re-applied").trim(), n == 1);
            check("r18 " + tag + ": nothing re-applied", lines("Applying reference-based alignment", null) == applied);
            row.append(" lines ").append(n);
            out.println("T57|" + row);
            System.out.println("T57|" + row);
            for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
                NetworkFixture.close(s);
            }
            RoundTrip.clearSession();
        }
        quiet();
        finish("r18 the load re-applies only a one-to-one match", null);
    }

    /** The JDK log's records whose message holds one of the fragments, kept while installed on the root logger (apply 123). */
    private static final class Records extends Handler implements AutoCloseable {

        final List<String> seen = new CopyOnWriteArrayList<>();
        private final String[] fragments;

        Records(String... fragments) {
            this.fragments = fragments;
            Logger.getLogger("").addHandler(this);
        }

        @Override
        public void publish(LogRecord r) {
            String m = r.getMessage();
            if (m == null) {
                return;
            }
            for (String f : fragments) {
                if (m.contains(f)) {
                    seen.add(m);
                    return;
                }
            }
        }

        int count(String fragment) {
            int n = 0;
            for (String m : seen) {
                n += m.contains(fragment) ? 1 : 0;
            }
            return n;
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
            Logger.getLogger("").removeHandler(this);
        }
    }

    /** r8 (h): one real alignment of the pair, to its end: the applied transforms, digested (compared across runs). */
    @Test
    public void r8AlignmentRegression() throws Exception {
        Structure[] pair = alignmentPair("aln_r8");
        Map<Structure, String> before = new java.util.HashMap<>();
        for (Structure s : pair) {
            before.put(s, transforms(s));
        }
        setStandIn(null);
        Promise<?> p = NetworkFixture.nma.applyMustangMultipleStructureAlignment(Arrays.asList(pair));
        settle(p);
        waitForCharts();
        String after = transforms(pair[0]) + " | " + transforms(pair[1]);
        System.out.println("ALIGN|r8 " + digestText(after) + " " + after);
        check("r8: the alignment was applied (the second structure moved)", !before.get(pair[1]).equals(transforms(pair[1])));
        check("r8: no Mustang process left", mustangProcesses().isEmpty());
        quiet();
        finish("r8 alignment, regression", null);
    }

    /** 1T3R's chains A and B, each its own file and structure, both selected. */
    /**
     * r9 (5a, B2m's finding): the window's Align pressed, then the alignment stopped by one of its structures' removal:
     * the controller's Align state and the window's Align toggle are as before the press (the press flipped the state,
     * and it stayed flipped after the stop).
     */
    @Test
    public void r9AlignToggleAfterAStop() throws Exception {
        Structure[] pair = alignmentPair("aln_r9");
        Aligned g = new Aligned("r9", pair);
        boolean before = aligned(pair[0]) || aligned(pair[1]);
        java.util.concurrent.atomic.AtomicReference<cz.caver.nma.gui.fluctuation.FluctuationTopComponent> window
                = new java.util.concurrent.atomic.AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> window.set(FluctuationWindows.track(new cz.caver.nma.gui.fluctuation.FluctuationTopComponent())));
        try {
            flushScreen();
            javax.swing.JButton align = (javax.swing.JButton) field(window.get(), "alignStructuresJButton");
            SwingUtilities.invokeAndWait(align::doClick);
            assertTrue("Mustang started for the window's request", g.standIn.awaitStarted(1, 60));
            RoundTrip.structures.clearActiveStructures();
            RoundTrip.structures.setActiveStructure(pair[0]);
            NetworkFixture.close(pair[1]);
            g.stoppedChecks("r9", 1);
            flushScreen();
            boolean state = aligned(pair[0]) || aligned(pair[1]);
            boolean shown = ((javax.swing.JToggleButton) field(window.get(), "structuralAlignmentToggleButton")).isSelected();
            check("r9: the structures' aligned state is as before the press (" + before + " | " + state + ")", state == before);
            check("r9: the window's toggle shows the view as set (" + shown + ")", shown == NetworkFixture.nma.isStructuralAlignmentToggle());
        } finally {
            detach(window.get());
        }
        g.finishState("r9");
        finish("r9 the Align toggle after a stopped alignment", null);
    }

    /** The window's listeners taken off the controllers it registered with (it has no close step that does). */
    @SuppressWarnings("unchecked")
    private static void detach(cz.caver.nma.gui.fluctuation.FluctuationTopComponent w) throws Exception {
        if (w == null) {
            return;
        }
        com.caversoft.structure.controller.StructureController structures
                = (com.caversoft.structure.controller.StructureController) field(w, "structureController");
        structures.removeStructureListener(w);
        structures.removeStructureActivityListener(w);
        ((List<Object>) field(structures, "structureModificationListeners")).remove(w);
        ((cz.caver.controller.selection.SelectionController) field(w, "selectionController")).removeSelectionListener(w);
        ((cz.caver.nma.NMAController) field(w, "nmaController")).removeListener(w);
        ((cz.caver.workspace.WorkspaceController) field(w, "workspaceController")).removeWorkspaceStateListener(w);
        // and its fluctuation panel's own registrations, so that no panel of a test reacts in a later one (apply 123: a
        // left panel read the active structures on the screen thread while r5's load changed them)
        cz.caver.nma.gui.fluctuation.FluctuationPanel panel = w.getFluctuationPanel();
        if (panel != null) {
            structures.removeStructureListener(panel);
            structures.removeStructureActivityListener(panel);
            cz.caver.controller.selection.SelectionController selections
                    = (cz.caver.controller.selection.SelectionController) field(panel, "selectionController");
            if (selections != null) {
                selections.removeSelectionListener(panel);
                selections.removeSelectionActivityListener(panel);
                selections.removeSelectionChangeListener(panel);
            }
            ((cz.caver.nma.NMAController) field(panel, "nmaController")).removeListener(panel);
            cz.caver.workspace.WorkspaceController wc = org.openide.util.Lookup.getDefault().lookup(cz.caver.workspace.WorkspaceController.class);
            if (wc != null) {
                wc.removeWorkspaceStateListener(panel);
            }
            Object colors = field(panel, "structureColorController");
            if (colors != null) {
                for (Method m : colors.getClass().getMethods()) {
                    if (m.getName().equals("removeColorListener") && m.getParameterCount() == 1) {
                        m.invoke(colors, panel);
                    }
                }
            }
        }
    }

    private Structure[] alignmentPair(String name) throws Exception {
        Structure a = NetworkFixture.open(NetworkFixture.onlyChain(NetworkFixture.t3r(), name + "_a", 'A'), name + "_a");
        Structure b = NetworkFixture.open(NetworkFixture.onlyChain(NetworkFixture.t3r(), name + "_b", 'B'), name + "_b");
        opened.add(a);
        opened.add(b);
        RoundTrip.structures.setActiveStructure(a);
        RoundTrip.structures.addActiveStructure(b);
        renderable(a);
        renderable(b);
        return new Structure[]{a, b};
    }

    /** The structure's renderable in the renderer (the application's renderer makes it as the structure is added). */
    @SuppressWarnings("unchecked")
    private static void renderable(Structure s) throws Exception {
        cz.caver.renderer.RenderManager rm = org.openide.util.Lookup.getDefault().lookup(cz.caver.renderer.RenderManager.class);
        assertNotNull("the renderer", rm);
        Field f = cz.caver.renderer.RenderManager.class.getDeclaredField("renderableStructures");
        f.setAccessible(true);
        Map<Structure, cz.caver.renderer.renderable.RenderableStructure> map = (Map<Structure, cz.caver.renderer.renderable.RenderableStructure>) f.get(rm);
        if (!map.containsKey(s)) {
            map.put(s, new cz.caver.renderer.renderable.RenderableStructure(s));
        }
    }

    /** A structure's render transforms (rotation, translation, centering), as bits. */
    private static String transforms(Structure s) {
        cz.caver.renderer.RenderManager rm = org.openide.util.Lookup.getDefault().lookup(cz.caver.renderer.RenderManager.class);
        cz.caver.renderer.renderable.RenderableStructure rs = rm == null ? null : rm.getRenderableStructure(s);
        if (rs == null) {
            return "none";
        }
        StringBuilder b = new StringBuilder();
        javax.vecmath.Matrix4f r = rs.getRotation();
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 4; j++) {
                b.append(Integer.toHexString(Float.floatToIntBits(r.getElement(i, j)))).append(',');
            }
        }
        for (javax.vecmath.Vector3f v : new javax.vecmath.Vector3f[]{rs.getTranslation(), rs.getCenteringTranslation()}) {
            b.append(v == null ? "null" : Integer.toHexString(Float.floatToIntBits(v.x)) + "," + Integer.toHexString(Float.floatToIntBits(v.y))
                    + "," + Integer.toHexString(Float.floatToIntBits(v.z))).append(';');
        }
        return b.toString();
    }

    private static String digestText(String text) throws Exception {
        byte[] d = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
        StringBuilder h = new StringBuilder();
        for (int i = 0; i < 8; i++) {
            h.append(String.format("%02x", d[i]));
        }
        return h.toString();
    }

    /** The structure's read locks held now (StructureController's lock of it). */
    private static int readLocks(Structure s) throws Exception {
        Map<?, ?> locks = (Map<?, ?>) field(RoundTrip.structures, "locks");
        java.util.concurrent.locks.ReentrantReadWriteLock l = (java.util.concurrent.locks.ReentrantReadWriteLock) locks.get(s);
        return l == null ? -1 : l.getReadLockCount();
    }

    /** MustangWrapper's executable for this test: a stand-in's path, or null for the real Mustang. */
    private static void setStandIn(String path) throws Exception {
        Field f = Class.forName("cz.caver.nma.MustangWrapper").getDeclaredField("executableForTest");
        f.setAccessible(true);
        f.set(null, path);
    }

    /** Mustang and stand-in processes now running (their pid and command), from ps. */
    static List<String> mustangProcesses() throws Exception {
        Process ps = new ProcessBuilder("ps", "-axo", "pid=,command=").redirectErrorStream(true).start();
        List<String> found = new ArrayList<>();
        try (java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(ps.getInputStream(), StandardCharsets.UTF_8))) {
            for (String line; (line = in.readLine()) != null;) {
                // the process's own executable (or the shell running the stand-in), not a command line that names it
                String[] words = line.trim().split("\\s+");
                boolean mustang = words.length > 1 && words[1].endsWith("/mustang-3.2.4");
                boolean standIn = words.length > 1 && (words[1].endsWith("/mustang-standin.sh")
                        || (words[1].endsWith("bash") && words.length > 2 && words[2].endsWith("/mustang-standin.sh")));
                if (mustang || standIn) {
                    found.add(line.trim());
                }
            }
        }
        ps.waitFor();
        return found;
    }

    /** One structure's (or pair's) alignment through a stand-in, watched from outside. */
    private final class Aligned {

        final StandIn standIn;
        final Structure[] pair;
        final Map<Structure, String> before = new java.util.HashMap<>();
        Promise<?> promise;
        int stopLinesBefore;

        Aligned(String name, Structure[] pair) throws Exception {
            this.pair = pair;
            standIn = new StandIn(name);
            setStandIn(standIn.script.getAbsolutePath());
            for (Structure s : pair) {
                before.put(s, transforms(s));
            }
            stopLinesBefore = StopWorkTest.stopLines(pair[0].getName(), "alignment");
        }

        /** The window's request (applyMustangMultipleStructureAlignment); waits until its Mustang has started. */
        void request(Structure[] structures) throws Exception {
            promise = NetworkFixture.nma.applyMustangMultipleStructureAlignment(Arrays.asList(structures));
            assertTrue("Mustang started for " + structures[0].getName(), standIn.awaitStarted(1, 60));
        }

        void awaitEnded(int run) throws Exception {
            standIn.awaitGone(run, 120);
        }

        /** What a stopped alignment must show: its Mustang ended by the stop, its worker ended, nothing applied. */
        void stoppedChecks(String t, int run) throws Exception {
            boolean ended = standIn.awaitGone(run, 10);
            check(t + ": the stop ended its Mustang (within 10 s)", ended);
            if (!ended) {
                // not stopped: let it run to its end, as it would
                standIn.release(run, "run");
                standIn.awaitGone(run, 120);
            }
            settle(promise);
            waitForCharts();
            int n = StopWorkTest.stopLines(pair[0].getName(), "alignment") - stopLinesBefore;
            check(t + ": one line \"Stopped alignment of " + pair[0].getName() + "\" (" + n + ")", n == 1);
            for (Structure s : pair) {
                if (RoundTrip.structures.getStructures().contains(s)) {
                    check(t + ": nothing applied to " + s.getName(), before.get(s).equals(transforms(s)));
                }
            }
            quiet();
        }

        /** B2c's e for the alignment: no Mustang process, no handle, the wrapper not kept for a stopped run, permits. */
        void finishState(String t) throws Exception {
            List<String> left = mustangProcesses();
            check(t + ": no Mustang or stand-in process left " + left, left.isEmpty());
            for (Structure s : pair) {
                check(t + ": no alignment handle left for " + s.getName(), handle(s, "Alignment") == null);
            }
            permits("after " + t);
            setStandIn(null);
        }
    }

    /**
     * A stand-in for Mustang in the test home: each run takes its own folder (run1, run2, ...), records its pid and its
     * start, then waits for the test's word on its FIFO: "run" runs the real Mustang with its arguments, anything else
     * ends it.
     */
    private static final class StandIn {

        final File dir;
        final File script;

        StandIn(String name) throws Exception {
            dir = RoundTrip.folder("mustang_" + name);
            script = new File(dir, "mustang-standin.sh");
            File real = new File(NetworkFixture.suite(), "cz.caver.nma/lib/mustang/mustang-3.2.4");
            assertTrue("the real Mustang " + real, real.canExecute());
            String text = "#!/bin/bash\n"
                    + "D='" + dir.getAbsolutePath() + "'\n"
                    + "n=1\n"
                    + "while ! mkdir \"$D/run$n\" 2>/dev/null; do n=$((n+1)); done\n"
                    + "R=\"$D/run$n\"\n"
                    + "mkfifo \"$R/release.fifo\"\n"
                    + "echo $$ > \"$R/pid\"\n"
                    + ": > \"$R/started\"\n"
                    + "read -r word < \"$R/release.fifo\"\n"
                    + "if [ \"$word\" = run ]; then exec '" + real.getAbsolutePath() + "' \"$@\"; fi\n"
                    + "exit 3\n";
            java.nio.file.Files.write(script.toPath(), text.getBytes(StandardCharsets.UTF_8));
            assertTrue("the stand-in is executable", script.setExecutable(true));
        }

        File run(int n) {
            return new File(dir, "run" + n);
        }

        boolean awaitStarted(int n, int seconds) throws Exception {
            File started = new File(run(n), "started");
            long end = System.currentTimeMillis() + seconds * 1000L;
            while (!started.exists() && System.currentTimeMillis() < end) {
                Thread.sleep(10);
            }
            return started.exists();
        }

        String pid(int n) throws Exception {
            File f = new File(run(n), "pid");
            return f.exists() ? new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).trim() : null;
        }

        boolean alive(int n) throws Exception {
            String pid = pid(n);
            return pid != null && new ProcessBuilder("kill", "-0", pid).start().waitFor() == 0;
        }

        boolean awaitGone(int n, int seconds) throws Exception {
            long end = System.currentTimeMillis() + seconds * 1000L;
            while (alive(n) && System.currentTimeMillis() < end) {
                Thread.sleep(20);
            }
            return !alive(n);
        }

        /** The word to a run still waiting on its FIFO (nothing when it has ended). */
        void release(int n, String word) throws Exception {
            if (!alive(n)) {
                return;
            }
            File fifo = new File(run(n), "release.fifo");
            Thread writer = new Thread(() -> {
                try (java.io.FileOutputStream out = new java.io.FileOutputStream(fifo)) {
                    out.write((word + "\n").getBytes(StandardCharsets.UTF_8));
                } catch (java.io.IOException gone) {
                    // the run ended before reading
                }
            }, "stand-in-release");
            writer.setDaemon(true);
            writer.start();
            writer.join(10_000);
        }
    }

    // ---------------------------------------------------------------- s, the sign-scan batches (B2g)

    /** The column the batch tests select over modes 7, 8 and 9 (alternate signs): a batch of four combinations. */
    private static final String THREE_ALTERNATE = "7,-8,9";

    /**
     * s1 (3a finished, 3b, 3e): a batch of three modes to its end, a CNMV column selected: the combination's modes and
     * phases, the trajectory's amplitude and the column are as before it (they were the last mask's signs and the
     * batch's amplitude, the column cleared); the conformer button then sweeps the column's own signs; and every file
     * the batch wrote, digested, to compare the tip's with the change's.
     */
    @Test
    public void s1BatchToItsEnd() throws Exception {
        Prepared p = prepare("batch_s1");
        ModeTrajectory t = batchReady(p);
        NMACombination combination = NetworkFixture.nma.getActiveCombinationByStruct(p.structure);
        NMACombination column = NetworkFixture.nma.getActiveCnmvPhaseSelection(p.structure);
        String before = userState(p, t, combination, column, true);
        Batch b = new Batch("s1", p).start(null);
        check("the batch ended", b.end());
        waitForCharts();
        check("the batch completed (" + b.log.count("SIGNSCAN_END passed=4 failed=0") + " end line)",
                b.log.count("SIGNSCAN_END passed=4 failed=0") == 1);
        check("four whole folders, none in part " + b.folders(), b.wholeFolders() == 4 && b.partFolders() == 0);
        String after = userState(p, t, combination, column, true);
        check("the user's combination, amplitude and column are as before (" + before + " | " + after + ")",
                before.equals(after));
        String files = b.digest();
        out.println("BATCHFILES|" + files);
        System.out.println("BATCHFILES|" + files);
        conformer(p);
        String label = NetworkFixture.nma.getActiveTrajectoryModes(p.structure);
        check("the conformer swept the selected column's signs " + THREE_ALTERNATE + " (" + label + ")",
                THREE_ALTERNATE.equals(label));
        quiet();
        finish("s1 a batch to its end", null);
    }

    /**
     * s2 (3c): the verification's Cancel in its first run's second combination, before its sweep: the run ends there,
     * with one stop line and no "aborted" or SEVERE line; the first combination's folder is whole and no other is
     * written; the manifest says stopped, no run reads as complete; the user's state is as before.
     */
    @Test
    public void s2VerificationCancelMidMask() throws Exception {
        Prepared p = prepare("batch_s2");
        ModeTrajectory t = batchReady(p);
        NMACombination combination = NetworkFixture.nma.getActiveCombinationByStruct(p.structure);
        NMACombination column = NetworkFixture.nma.getActiveCnmvPhaseSelection(p.structure);
        String before = userState(p, t, combination, column, true);
        Batch b = new Batch("s2", p).verification("SIGNSCAN_AMPLITUDE mask=1");
        b.awaitHeld();
        b.run.cancel();
        batchStopped(b, "s2", 1, true);
        String manifest = b.manifest("wp6_manifest.json");
        check("the manifest says stopped, no run complete (" + manifest.length() + " chars)",
                manifest.contains("\"all_runs_completed\": false") && manifest.contains("\"stopped\": ")
                && !manifest.contains("\"completed\": true"));
        check("one run begun (" + b.log.count("WP6VERIFY_RUN_BEGIN") + ")", b.log.count("WP6VERIFY_RUN_BEGIN") == 1);
        String after = userState(p, t, combination, column, true);
        check("the user's combination, amplitude and column are as before (" + before + " | " + after + ")",
                before.equals(after));
        finish("s2 the verification's Cancel mid-mask", null);
    }

    /** s3 (3d): the structure removed in the batch's second combination. */
    @Test
    public void s3BatchStructureRemoved() throws Exception {
        Prepared p = prepare("batch_s3");
        ModeTrajectory t = batchReady(p);
        NMACombination combination = NetworkFixture.nma.getActiveCombinationByStruct(p.structure);
        String before = userState(p, t, combination, null, false);
        Batch b = new Batch("s3", p).start("SIGNSCAN_AMPLITUDE mask=1");
        b.awaitHeld();
        NetworkFixture.close(p.structure);
        batchStopped(b, "s3", 1, false);
        String after = userState(p, t, combination, null, false);
        check("the combination and amplitude are as before (" + before + " | " + after + ")", before.equals(after));
        finish("s3 a batch, structure removed", null);
    }

    /** s4 (3d): quitting in the batch's second combination. */
    @Test
    public void s4BatchQuit() throws Exception {
        Prepared p = prepare("batch_s4");
        ModeTrajectory t = batchReady(p);
        NMACombination combination = NetworkFixture.nma.getActiveCombinationByStruct(p.structure);
        NMACombination column = NetworkFixture.nma.getActiveCnmvPhaseSelection(p.structure);
        String before = userState(p, t, combination, column, true);
        Batch b = new Batch("s4", p).start("SIGNSCAN_AMPLITUDE mask=1");
        b.awaitHeld();
        quit();
        batchStopped(b, "s4", 1, true);
        String after = userState(p, t, combination, column, true);
        check("the user's combination, amplitude and column are as before (" + before + " | " + after + ")",
                before.equals(after));
        finish("s4 a batch, quit", null);
    }

    /** s5 (3d): a workspace load in the batch's second combination. */
    @Test
    public void s5BatchWorkspaceLoad() throws Exception {
        Prepared p = prepare("batch_s5");
        ModeTrajectory t = batchReady(p);
        NMACombination combination = NetworkFixture.nma.getActiveCombinationByStruct(p.structure);
        String before = userState(p, t, combination, null, false);
        Batch b = new Batch("s5", p).start("SIGNSCAN_AMPLITUDE mask=1");
        b.awaitHeld();
        Thread loading = new Thread(() -> {
            try {
                load();
            } catch (Exception e) {
                FAILURES.add("load: " + e);
            }
        }, "batch-s5-load");
        loading.start();
        long end = System.currentTimeMillis() + 60_000;
        while (!NetworkFixture.nma.isWorkspaceLoadInProgress() && loading.isAlive() && System.currentTimeMillis() < end) {
            Thread.sleep(5);
        }
        batchStopped(b, "s5", 1, false);
        loading.join(300_000);
        String after = userState(p, t, combination, null, false);
        check("the combination and amplitude are as before (" + before + " | " + after + ")", before.equals(after));
        finish("s5 a batch, workspace load", null);
    }

    /**
     * s6 (3c): the Cancel while the first combination's files are written: no folder under a combination's name ever
     * holds part of its set (the folder was there, filling, under its own name), and after the stop no folder and no
     * temporary one is left.
     */
    @Test
    public void s6BatchCancelInTheExport() throws Exception {
        Prepared p = prepare("batch_s6");
        batchReady(p);
        SafePoints.Hold export = heldAt("batch.export", p.structure.getName());
        Batch b = new Batch("s6", p).start(null);
        assertTrue("the batch's export is held", export.awaitReached(300));
        check("while its files are written, no folder under a combination's name holds part of its set "
                + b.folders(), b.namedPart() == 0);
        b.run.cancel();
        export.release();
        batchStopped(b, "s6", 0, true);
        finish("s6 the Cancel in a batch's export", null);
    }

    /** A structure ready for a batch: its trajectory, modes 7 to 9 combined (phases -, +, +), amplitude 3.5, a column. */
    private static ModeTrajectory batchReady(Prepared p) throws Exception {
        ModeTrajectory t = trajectory(p);
        java.util.LinkedHashSet<NMA> three = new java.util.LinkedHashSet<>();
        for (int m = 7; m <= 9; m++) {
            three.add(NetworkFixture.mode(p.result, m));
        }
        NMACombination combination = new NMACombination(NetworkFixture.nma.generateNMACombinationId(), p.structure, three,
                java.awt.Color.CYAN);
        NetworkFixture.nma.setActiveCombinationByStruct(p.structure, combination, true, false);
        waitForCharts();
        combination.setPhases(new ArrayList<>(Arrays.asList(-1f, 1f, 1f)));
        t.setConformerAmplitude(3.5f);
        columnSelected(p);
        return t;
    }

    /**
     * s7 (T47, apply 97 B2-2): while a batch runs on the structure, the mode panel's trajectory button is disabled, and
     * enabled again at its end; after the batch, finished or stopped by its bar's Cancel, the structure shows again the
     * trajectory it showed before it, frames bit for bit, with its label and record, its tunnel's frames with it; and a
     * structure that showed none shows none again, its one frame as before.
     */
    @Test
    public void s7ABatchLeavesTheTrajectoryAsItWas() throws Exception {
        Prepared p = prepare("batch_s7");
        batchReady(p);
        conformer(p);
        String frames = frames(p.structure);
        String label = NetworkFixture.nma.getActiveTrajectoryModes(p.structure);
        Object record = shownTrajectory(p.structure);
        String tunnel = tunnelFrames(p.tunnel);
        Object panel = modePanel();
        if (NetworkFixture.nma.getActiveChainListByStruct(p.structure) == null) {
            // the chains the mode panel's list selects, as its selection sets them
            List<String> names = NetworkFixture.chosenChains(p.structure);
            NetworkFixture.nma.setActiveChainListByStruct(p.structure, p.structure.getChains().stream()
                    .filter(c -> names.contains(c.getIdentifier())).collect(Collectors.toList()));
        }
        check("before: a trajectory shown (" + frames + ", " + label + ")", label != null && record != null);
        check("before: the mode panel's trajectory button enabled", trajectoryButton(panel, p.structure));
        Batch b = new Batch("s7", p).start("SIGNSCAN_AMPLITUDE mask=1");
        b.awaitHeld();
        check("during: the batch's frames on the structure", !frames.equals(frames(p.structure)));
        check("during: the mode panel's trajectory button disabled", !trajectoryButton(panel, p.structure));
        check("the batch ended", b.end());
        waitForCharts();
        flushScreen();
        check("after: the button enabled again", trajectoryButton(panel, p.structure));
        shownAsBefore(p, "after a finished batch", frames, label, record, tunnel);
        Batch c = new Batch("s7_cancel", p).start("SIGNSCAN_AMPLITUDE mask=1");
        c.awaitHeld();
        c.run.cancel();
        check("the stopped batch ended", c.end());
        waitForCharts();
        flushScreen();
        check("after a stopped batch: the button enabled again", trajectoryButton(panel, p.structure));
        shownAsBefore(p, "after a stopped batch", frames, label, record, tunnel);

        Prepared q = prepare("batch_s7_none");
        batchReady(q);
        String one = frames(q.structure);
        check("before: no trajectory shown (" + one + ")", q.structure.getSnapshotCount() == 1
                && NetworkFixture.nma.getActiveTrajectoryModes(q.structure) == null && shownTrajectory(q.structure) == null);
        Batch d = new Batch("s7_none", q).start(null);
        check("the batch ended", d.end());
        waitForCharts();
        flushScreen();
        check("after: its one frame as before (" + one + " | " + frames(q.structure) + ")", one.equals(frames(q.structure)));
        check("after: no label (" + NetworkFixture.nma.getActiveTrajectoryModes(q.structure) + ") and no record",
                NetworkFixture.nma.getActiveTrajectoryModes(q.structure) == null && shownTrajectory(q.structure) == null);
        check("after: the tunnel's frames as many as the structure's (" + q.tunnel.getTunnelSnapshots().size() + ")",
                q.tunnel.getTunnelSnapshots().size() == q.structure.getSnapshotCount());
        quiet();
        finish("s7 a batch leaves the trajectory as it was", null);
    }

    private void shownAsBefore(Prepared p, String when, String frames, String label, Object record, String tunnel) throws Exception {
        check(when + ": the frames as before, bit for bit (" + frames + " | " + frames(p.structure) + ")",
                frames.equals(frames(p.structure)));
        check(when + ": the label as before (" + label + " | " + NetworkFixture.nma.getActiveTrajectoryModes(p.structure) + ")",
                label.equals(NetworkFixture.nma.getActiveTrajectoryModes(p.structure)));
        check(when + ": the record as before", shownTrajectory(p.structure) == record);
        check(when + ": the tunnel's frames as before (" + tunnel + " | " + tunnelFrames(p.tunnel) + ")",
                tunnel.equals(tunnelFrames(p.tunnel)));
    }

    /** The tunnel's frames: each snapshot's spheres, bit for bit: their count and a digest. */
    private static String tunnelFrames(Tunnel t) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        int n = 0;
        for (Object o : t.getTunnelSnapshots()) {
            com.caversoft.tunnel.model.TunnelSnapshot ts = (com.caversoft.tunnel.model.TunnelSnapshot) o;
            n++;
            for (Vector4f v : ts.getSpheres()) {
                md.update(bits(v).getBytes(StandardCharsets.UTF_8));
            }
            md.update((byte) '|');
        }
        StringBuilder hex = new StringBuilder(n + " snapshots ");
        byte[] d = md.digest();
        for (int i = 0; i < 8; i++) {
            hex.append(String.format("%02x", d[i]));
        }
        return hex.toString();
    }

    /** The mode panel, allocated without its constructor: only its trajectory controls are read. */
    private static Object modePanel() throws Exception {
        Field theUnsafe = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        Object w = ((sun.misc.Unsafe) theUnsafe.get(null)).allocateInstance(cz.caver.nma.gui.NMATopComponent.class);
        Object[][] fields = {{"nmaController", NetworkFixture.nma}, {"computeTrajectoryJButton", new javax.swing.JButton()},
            {"nmaSlider", new javax.swing.JSlider()}, {"chainList", new javax.swing.JList<String>()},
            {"amplitude", new javax.swing.JLabel()}, {"isTrajMinimized", new javax.swing.JCheckBox()},
            {"trajToAllTunnelsCheckBox", new javax.swing.JCheckBox()}, {"jButton1", new javax.swing.JButton()},
            {"advancedSettingsCheckBox", new javax.swing.JCheckBox()}, {"testListSel", new javax.swing.JList<NMA>()}};
        for (Object[] f : fields) {
            Field field = cz.caver.nma.gui.NMATopComponent.class.getDeclaredField((String) f[0]);
            field.setAccessible(true);
            field.set(w, f[1]);
        }
        return w;
    }

    /** The mode panel's trajectory button for the structure, as the panel sets it (setTrajectoryGUIEnabled). */
    private static boolean trajectoryButton(Object panel, Structure s) throws Exception {
        Method set = cz.caver.nma.gui.NMATopComponent.class.getDeclaredMethod("setTrajectoryGUIEnabled", boolean.class, Structure.class);
        set.setAccessible(true);
        java.util.concurrent.atomic.AtomicReference<Exception> failed = new java.util.concurrent.atomic.AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                set.invoke(panel, true, s);
            } catch (Exception e) {
                failed.set(e);
            }
        });
        if (failed.get() != null) {
            throw failed.get();
        }
        return ((javax.swing.JButton) field(panel, "computeTrajectoryJButton")).isEnabled();
    }

    /**
     * s8 (B2-2): a batch run again into the same root replaces each combination's folder whole, by renames (the old one
     * set aside, the new one in, the old one removed), never file by file: no file of the old folder is left in it, and
     * nothing set aside stays; a stop between the renames leaves the old folder whole under its name.
     */
    @Test
    public void s8ABatchReplacesAFolderWhole() throws Exception {
        Prepared p = prepare("batch_s8");
        batchReady(p);
        Batch first = new Batch("s8", p).start(null);
        check("the first batch ended", first.end());
        waitForCharts();
        List<File> folders = first.combinationFolders();
        check("four folders " + first.folders(), folders.size() == 4 && first.partFolders() == 0);
        for (File f : folders) {
            java.nio.file.Files.write(new File(f, "old.marker").toPath(), "the old folder".getBytes(StandardCharsets.UTF_8));
        }
        Batch again = new Batch("s8", p).start(null);
        check("the second batch ended", again.end());
        waitForCharts();
        int markers = 0;
        for (File f : folders) {
            markers += new File(f, "old.marker").exists() ? 1 : 0;
        }
        check("each folder replaced whole: no file of the old one left (" + markers + " of 4 kept one)", markers == 0);
        check("nothing set aside or partial left " + aside(again.root) + " " + again.folders(),
                aside(again.root).isEmpty() && again.partFolders() == 0);

        List<String> old = new ArrayList<>();
        for (File f : folders) {
            java.nio.file.Files.write(new File(f, "old.marker").toPath(), "the old folder".getBytes(StandardCharsets.UTF_8));
            old.add(folderDigest(f));
        }
        SafePoints.Hold between = heldAt("batch.replace", p.structure.getName());
        Batch stopped = new Batch("s8", p).start(null);
        boolean reached = false;
        while (!reached && !stopped.task.isFinished()) {
            reached = between.awaitReached(1);
        }
        check("the batch reached a folder's replace", reached);
        stopped.run.cancel();
        between.release();
        check("the stopped batch ended", stopped.end());
        waitForCharts();
        List<String> now = new ArrayList<>();
        for (File f : folders) {
            now.add(folderDigest(f));
        }
        check("every old folder whole under its name (" + old + " | " + now + ")", old.equals(now));
        // the old folders hold the marker as well (18 files): no temporary folder is what is counted here
        long temporary = stopped.combinationFolders().stream().filter(f -> f.getName().endsWith(".partial")).count();
        check("nothing set aside or temporary left " + aside(stopped.root) + " " + stopped.folders(),
                aside(stopped.root).isEmpty() && temporary == 0);
        quiet();
        finish("s8 a batch replaces a folder whole", null);
    }

    /** The folders under the root set aside by a replace (named "." + label + ".old"). */
    private static List<File> aside(File root) {
        List<File> found = new ArrayList<>();
        java.util.Deque<File> todo = new java.util.ArrayDeque<>();
        todo.add(root);
        while (!todo.isEmpty()) {
            File[] kids = todo.poll().listFiles();
            for (File f : kids == null ? new File[0] : kids) {
                if (f.isDirectory() && f.getName().endsWith(".old")) {
                    found.add(f);
                } else if (f.isDirectory()) {
                    todo.add(f);
                }
            }
        }
        return found;
    }

    /** A folder's files, names and bytes: their count and a digest. */
    private static String folderDigest(File folder) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        File[] files = folder.listFiles();
        List<File> sorted = new ArrayList<>(Arrays.asList(files == null ? new File[0] : files));
        Collections.sort(sorted);
        for (File f : sorted) {
            md.update(f.getName().getBytes(StandardCharsets.UTF_8));
            if (f.isFile()) {
                md.update(java.nio.file.Files.readAllBytes(f.toPath()));
            }
        }
        StringBuilder hex = new StringBuilder(sorted.size() + " files ");
        byte[] d = md.digest();
        for (int i = 0; i < 6; i++) {
            hex.append(String.format("%02x", d[i]));
        }
        return hex.toString();
    }

    /** What a stopped batch must show: its worker ended, one stop line, no end line, folders whole, no work left. */
    private void batchStopped(Batch b, String test, int whole, boolean kept) throws Exception {
        check(test + ": the worker ended", b.end());
        waitForCharts();
        int n = StopWorkTest.stopLines(b.p.structure.getName(), "sign-scan batch") - b.stopLinesBefore;
        check(test + ": one stop line \"Stopped sign-scan batch of " + b.p.structure.getName() + "\" (" + n + ")", n == 1);
        check(test + ": no end line (" + b.log.count("SIGNSCAN_END") + ")", b.log.count("SIGNSCAN_END") == 0);
        check(test + ": " + whole + " whole folder(s), none in part, no temporary one " + b.folders(),
                b.wholeFolders() == whole && b.partFolders() == 0);
        check(test + ": no gate-scan table stored", NetworkFixture.nma.getGateScanTableByStruct(b.p.structure) == null);
        check(test + ": no sign-scan handle left", handle(b.p.structure, "SignScan") == null);
        permits("after " + test);
        java.util.concurrent.locks.ReentrantLock maps = (java.util.concurrent.locks.ReentrantLock) field(NetworkFixture.nma, "sphereMapsLock");
        check(test + ": the sphere maps' lock is free", !maps.isLocked());
        if (kept) {
            boolean free = RoundTrip.structures.tryLockStructureRead(b.p.structure);
            if (free) {
                RoundTrip.structures.unlockStructureRead(b.p.structure);
            }
            check(test + ": no structure lock left", free);
        }
        quiet();
    }

    /** The batch's own log (NMAnalyst.SignScan), kept by a test; the line with a fragment holds its worker. */
    private static final class BatchLog extends Handler {

        final List<String> lines = new CopyOnWriteArrayList<>();
        final CountDownLatch held = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        volatile String holdOn;

        @Override
        public void publish(LogRecord r) {
            String m = r.getMessage();
            if (m == null) {
                return;
            }
            lines.add(m);
            String h = holdOn;
            if (h != null && m.contains(h)) {
                holdOn = null;
                held.countDown();
                try {
                    release.await(300, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }

        int count(String fragment) {
            int n = 0;
            for (String l : lines) {
                n += l.contains(fragment) ? 1 : 0;
            }
            return n;
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    }

    /** A batch request of the test, with its own run (its Cancel), its log and its root in the test home. */
    private static final class Batch {

        final cz.caver.nma.batch.SignScanBatch.BatchRun run = new cz.caver.nma.batch.SignScanBatch.BatchRun();
        final BatchLog log = new BatchLog();
        final Prepared p;
        final File root;
        final int stopLinesBefore;
        org.openide.util.RequestProcessor.Task task;

        Batch(String name, Prepared p) {
            this.p = p;
            this.root = new File(RoundTrip.folder("b2g_batches"), name);
            this.stopLinesBefore = StopWorkTest.stopLines(p.structure.getName(), "sign-scan batch");
        }

        /** The phase-scan batch (runBatch), at the fixed amplitude, held at the line with the fragment if one. */
        Batch start(String holdOn) {
            log.holdOn = holdOn;
            Logger.getLogger("NMAnalyst.SignScan").addHandler(log);
            task = cz.caver.nma.batch.SignScanBatch.submit(root, null, run);
            return this;
        }

        /** The verification triple (its three runs through runBatch), held as start is. */
        Batch verification(String holdOn) {
            log.holdOn = holdOn;
            Logger.getLogger("NMAnalyst.SignScan").addHandler(log);
            task = cz.caver.nma.batch.SignScanVerificationBatch.submit(root, run);
            return this;
        }

        void awaitHeld() throws InterruptedException {
            assertTrue("the batch reached its held line", log.held.await(300, TimeUnit.SECONDS));
        }

        /** Lets it go on; true when its worker ended within ten minutes. */
        boolean end() throws InterruptedException {
            log.release.countDown();
            boolean ended = task.waitFinished(600_000);
            Logger.getLogger("NMAnalyst.SignScan").removeHandler(log);
            return ended;
        }

        /** Every combination folder (comb_*) and temporary one under the root, with its file count. */
        List<File> combinationFolders() {
            List<File> found = new ArrayList<>();
            java.util.Deque<File> todo = new java.util.ArrayDeque<>();
            todo.add(root);
            while (!todo.isEmpty()) {
                File[] kids = todo.poll().listFiles();
                for (File f : kids == null ? new File[0] : kids) {
                    if (f.isDirectory() && (f.getName().startsWith("comb_") || f.getName().endsWith(".partial"))) {
                        found.add(f);
                    } else if (f.isDirectory()) {
                        todo.add(f);
                    }
                }
            }
            return found;
        }

        String folders() {
            StringBuilder s = new StringBuilder("[");
            for (File f : combinationFolders()) {
                String[] files = f.list();
                s.append(f.getName()).append('=').append(files == null ? 0 : files.length).append(' ');
            }
            return s.append(']').toString();
        }

        int wholeFolders() {
            int n = 0;
            for (File f : combinationFolders()) {
                String[] files = f.list();
                n += f.getName().startsWith("comb_") && files != null && files.length == 17 ? 1 : 0;
            }
            return n;
        }

        /** Folders under a combination's name holding part of its set, and temporary ones. */
        int partFolders() {
            return combinationFolders().size() - wholeFolders();
        }

        /** Folders under a combination's name (comb_*) holding part of its set (a temporary one not counted). */
        int namedPart() {
            int n = 0;
            for (File f : combinationFolders()) {
                String[] files = f.list();
                n += f.getName().startsWith("comb_") && (files == null || files.length != 17) ? 1 : 0;
            }
            return n;
        }

        String manifest(String name) throws Exception {
            File m = new File(root, name);
            return m.isFile() ? new String(java.nio.file.Files.readAllBytes(m.toPath()), StandardCharsets.UTF_8) : "";
        }

        /** Every file under the root, by its path there, each digested; the whole set digested. */
        String digest() throws Exception {
            List<String> rows = new ArrayList<>();
            try (java.util.stream.Stream<java.nio.file.Path> all = java.nio.file.Files.walk(root.toPath())) {
                for (java.nio.file.Path f : all.filter(java.nio.file.Files::isRegularFile).collect(Collectors.toList())) {
                    MessageDigest md = MessageDigest.getInstance("SHA-256");
                    StringBuilder hex = new StringBuilder();
                    for (byte x : md.digest(java.nio.file.Files.readAllBytes(f))) {
                        hex.append(String.format("%02x", x));
                    }
                    rows.add(root.toPath().relativize(f) + " " + hex);
                }
            }
            Collections.sort(rows);
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            StringBuilder hex = new StringBuilder();
            for (byte x : md.digest(String.join("\n", rows).getBytes(StandardCharsets.UTF_8))) {
                hex.append(String.format("%02x", x));
            }
            return rows.size() + " files " + hex;
        }
    }

    private static final class Ranking {

        final cz.caver.nma.batch.SignScanBatch.RankingRun run = new cz.caver.nma.batch.SignScanBatch.RankingRun();
        final CountDownLatch held = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final java.util.concurrent.atomic.AtomicInteger combinations = new java.util.concurrent.atomic.AtomicInteger();
        final int holdAt;
        org.openide.util.RequestProcessor.Task task;
        /** When its worker reached its first combination, and when its task ended (System.nanoTime). */
        volatile long firstCombinationAt = -1;
        volatile long endedAt = -1;

        Ranking(int holdAt) {
            this.holdAt = holdAt;
        }

        Ranking start(Prepared p) {
            NMACombination comb = NetworkFixture.nma.getActiveCombinationByStruct(p.structure);
            task = cz.caver.nma.batch.SignScanBatch.submitRanking(NetworkFixture.nma, p.structure, p.tunnel, comb, message -> {
                if (combinations.incrementAndGet() == 1) {
                    firstCombinationAt = System.nanoTime();
                }
                if (combinations.get() == holdAt) {
                    held.countDown();
                    try {
                        release.await(300, TimeUnit.SECONDS);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
            }, run);
            task.addTaskListener(ended -> endedAt = System.nanoTime());
            return this;
        }

        void awaitHeld() throws InterruptedException {
            assertTrue("the ranking reached combination " + holdAt, held.await(300, TimeUnit.SECONDS));
        }

        /** Lets it go on; true when its worker ended within five minutes. */
        boolean end() throws InterruptedException {
            release.countDown();
            return task.waitFinished(300_000);
        }
    }

    private Ranking rankingHeld(Prepared p) throws Exception {
        Ranking k = new Ranking(3).start(p);
        k.awaitHeld();
        return k;
    }

    /** What a stopped ranking must show: its worker ended, its stop line, nothing stamped or stored, no work left. */
    private void rankingStopped(Prepared p, Ranking k, String test) throws Exception {
        int before = StopWorkTest.stopLines(p.structure.getName(), "gate ranking");
        check(test + ": the worker ended", k.end());
        waitForCharts();
        int n = StopWorkTest.stopLines(p.structure.getName(), "gate ranking") - before;
        check(test + ": one stop line \"Stopped gate ranking of " + p.structure.getName() + "\" (" + n + ")", n == 1);
        check(test + ": nothing stamped", !k.run.isStamped());
        check(test + ": no table stored", NetworkFixture.nma.getGateScanTableByStruct(p.structure) == null);
        rankingState(p, test);
        quiet();
    }

    /** B2c's e for the ranking: no ranking work or handle left, the chart permit and the maps' lock free. */
    private void rankingState(Prepared p, String test) throws Exception {
        check(test + ": no gate-ranking handle left", handle(p.structure, "GateRanking") == null);
        permits("after " + test);
        java.util.concurrent.locks.ReentrantLock maps = (java.util.concurrent.locks.ReentrantLock) field(NetworkFixture.nma, "sphereMapsLock");
        check(test + ": the sphere maps' lock is free", !maps.isLocked());
    }

    /** The conformer button (computeCombineTrajFromChart) to its end. */
    private static void conformer(Prepared p) throws Exception {
        int ends = lines("Chart-based computation runnable finished", null);
        assertTrue("the conformer request started", NetworkFixture.nma.computeCombineTrajFromChart() != null);
        waitUntil(() -> lines("Chart-based computation runnable finished", null) > ends, 300);
        waitForCharts();
    }

    /** The user's own state the ranking must leave: the combination's modes and phases, the amplitude, the column. */
    private static String userState(Prepared p, ModeTrajectory t, NMACombination combination, NMACombination column,
            boolean holders) {
        StringBuilder s = new StringBuilder();
        for (NMA m : combination.getNmaSet()) {
            s.append(m.getNumber() + 1).append(',');
        }
        s.append(" phases ").append(combination.getPhases()).append(" amplitude ").append(t.getConformerAmplitude());
        if (holders) {
            s.append(" active ").append(NetworkFixture.nma.getActiveCombinationByStruct(p.structure) == combination)
                    .append(" column ").append(NetworkFixture.nma.getActiveCnmvPhaseSelection(p.structure) == column);
        }
        return s.toString();
    }

    /** A column of the CNMV chart on screen (its column key, with its phases). */
    private static NMACombination chartColumn(Prepared p) {
        IDataset<?> d = NetworkFixture.nma.getDataset(NMADataType.COMBINE);
        if (d == null) {
            return null;
        }
        for (Object o : d.getDataItems()) {
            NMACombination c = ((NMADataItem) o).getModeCombination();
            if (c != null && c.getPhases() != null && !c.getPhases().isEmpty() && p.structure.equals(c.getStructure())) {
                return c;
            }
        }
        return null;
    }

    /** The columns the chart on screen shows selected for the structure. */
    private static Set<NMACombination> chartSelected(Structure s) {
        Set<NMACombination> selected = new HashSet<>();
        IDataset<?> d = NetworkFixture.nma.getDataset(NMADataType.COMBINE);
        if (d != null) {
            for (Object o : d.getDataItems()) {
                NMACombination c = ((NMADataItem) o).getModeCombination();
                if (c != null && c.isSelected() && s.equals(c.getStructure())) {
                    selected.add(c);
                }
            }
        }
        return selected;
    }

    private static void flushScreen() throws Exception {
        for (int i = 0; i < 3; i++) {
            SwingUtilities.invokeAndWait(() -> {
            });
        }
    }

    /** A gate-scan table, every field of every row, bit for bit. */
    private static String rankingTable(cz.caver.nma.GateScanTable table) throws Exception {
        if (table == null) {
            return "no table";
        }
        List<String> rows = new ArrayList<>();
        for (Object row : table.getRows()) {
            StringBuilder r = new StringBuilder();
            for (Field f : row.getClass().getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
                    continue;
                }
                f.setAccessible(true);
                Object v = f.get(row);
                r.append(f.getName()).append('=').append(v instanceof Double ? Long.toHexString(Double.doubleToLongBits((Double) v))
                        : v instanceof Float ? Integer.toHexString(Float.floatToIntBits((Float) v))
                        : v instanceof float[] ? Arrays.toString((float[]) v) : v instanceof int[] ? Arrays.toString((int[]) v)
                        : String.valueOf(v)).append(';');
            }
            rows.add(r.toString());
        }
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        StringBuilder hex = new StringBuilder();
        for (byte b : md.digest(String.join("\n", rows).getBytes(StandardCharsets.UTF_8))) {
            hex.append(String.format("%02x", b));
        }
        return rows.size() + " rows " + hex;
    }

    // ---------------------------------------------------------------- t, new normal modes (T51, apply 97 B2-2)

    /**
     * Turns a mode the other way, in place: its vector (shared with its atom maps) and, when already computed, its
     * mass-weighted copy (other objects); the structure's modes then differ from what a recompute gives.
     */
    private static void negate(NMA mode) {
        for (javax.vecmath.Vector3f v : mode.getModeArrayList()) {
            v.negate();
        }
        for (javax.vecmath.Vector3f v : mode.getVibrationalArrayList()) {
            v.negate();
        }
    }

    /**
     * New modes for the structure through the application's own Compute path (computeNormalModesAsync), to their
     * publication and the callback after it; the prepared structure's result is the new one, as the windows read it.
     */
    private static NMAResult recompute(Prepared p) throws Exception {
        java.util.concurrent.CompletableFuture<NMAResult> published = new java.util.concurrent.CompletableFuture<>();
        Promise<?> computing = NetworkFixture.nma.computeNormalModesAsync(p.structure, published::complete);
        assertNotNull("the modes computation started", computing);
        try {
            computing.get(300, TimeUnit.SECONDS);
        } catch (Exception failed) {
            throw new AssertionError("the modes computation did not end with modes", failed);
        }
        NMAResult result = published.get(60, TimeUnit.SECONDS);
        // not waitForCharts: a test may hold a chart worker across the recompute
        flushScreen();
        p.result = result;
        return result;
    }

    /** One frame of the structure, every amino-acid atom, bit for bit: a digest (apply 122). */
    private static String frameDigest(Structure s, int frame) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        for (com.caversoft.structure.primary.Atom a : s.getAtoms()) {
            if (a.getResidue() == null || !a.getResidue().isAminoAcid()) {
                continue;
            }
            javax.vecmath.Vector3f v = a.getPosition(frame);
            for (float x : v == null ? new float[]{Float.NaN} : new float[]{v.x, v.y, v.z}) {
                int b = Float.floatToIntBits(x);
                md.update(new byte[]{(byte) (b >>> 24), (byte) (b >>> 16), (byte) (b >>> 8), (byte) b});
            }
        }
        StringBuilder hex = new StringBuilder();
        byte[] d = md.digest();
        for (int i = 0; i < 12; i++) {
            hex.append(String.format("%02x", d[i]));
        }
        return hex.toString();
    }

    /** The structure's frames, every amino-acid atom in every frame, bit for bit: the frame count and a digest. */
    private static String frames(Structure s) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        int count = s.getSnapshotCount();
        for (com.caversoft.structure.primary.Atom a : s.getAtoms()) {
            if (a.getResidue() == null || !a.getResidue().isAminoAcid()) {
                continue;
            }
            for (int i = 0; i < count; i++) {
                javax.vecmath.Vector3f v = a.getPosition(i);
                for (float x : v == null ? new float[]{Float.NaN} : new float[]{v.x, v.y, v.z}) {
                    int b = Float.floatToIntBits(x);
                    md.update(new byte[]{(byte) (b >>> 24), (byte) (b >>> 16), (byte) (b >>> 8), (byte) b});
                }
            }
        }
        StringBuilder hex = new StringBuilder(count + " frames ");
        for (byte x : md.digest()) {
            hex.append(String.format("%02x", x));
        }
        return hex.substring(0, Math.min(hex.length(), 32 + String.valueOf(count).length() + 8));
    }

    /** True when every mode of the combination is one of the result's own objects. */
    private static boolean ofResult(NMACombination combination, NMAResult result) {
        for (NMA m : combination.getNmaSet()) {
            boolean found = false;
            for (NMA n : result.getNMAs().getNMAList()) {
                found |= n == m;
            }
            if (!found) {
                return false;
            }
        }
        return true;
    }

    private static List<NMADataItem> itemsOf(IDataset<?> d) {
        List<NMADataItem> items = new ArrayList<>();
        if (d != null) {
            for (Object o : d.getDataItems()) {
                items.add((NMADataItem) o);
            }
        }
        return items;
    }

    private static Object shownTrajectory(Structure s) throws Exception {
        return ((Map<?, ?>) field(NetworkFixture.nma, "shownTrajectoryByStruct")).get(s);
    }

    /**
     * t1 (T51 a, b): after new modes are published, the combination holds the new result's mode objects; an SNMV and a
     * CNMV with the keys they had before are computed anew, not served from the cache; and that CNMV equals, bit for
     * bit, the same request on a structure that only ever had the new modes.
     */
    @Test
    public void t1TheCombinationAndTheChartsFollowNewModes() throws Exception {
        Prepared p = prepare("rc_t1");
        negate(NetworkFixture.mode(p.result, 8));
        settle(snmv(p, p.tunnel, SNMV_AMPLITUDE));
        IDataset<?> snmvBefore = cachedAt(p.structure, false, SNMV_AMPLITUDE);
        settle(cnmv(p, p.tunnel));
        IDataset<?> cnmvBefore = cachedAt(p.structure, true, CNMV_AMPLITUDE);
        check("both charts cached before the recompute", snmvBefore != null && cnmvBefore != null);
        NMAResult fresh = recompute(p);
        NMACombination combination = NetworkFixture.nma.getActiveCombinationByStruct(p.structure);
        check("the combination holds the new result's mode objects", combination != null && ofResult(combination, fresh));
        settle(snmv(p, p.tunnel, SNMV_AMPLITUDE));
        settle(cnmv(p, p.tunnel));
        waitForCharts();
        IDataset<?> snmvAfter = cachedAt(p.structure, false, SNMV_AMPLITUDE);
        IDataset<?> cnmvAfter = cachedAt(p.structure, true, CNMV_AMPLITUDE);
        check("the SNMV computed anew, not served from the cache", snmvAfter != null && snmvAfter != snmvBefore);
        check("the CNMV computed anew, not served from the cache", cnmvAfter != null && cnmvAfter != cnmvBefore);
        String after = fingerprint(itemsOf(cnmvAfter));
        List<Float> phases = new ArrayList<>(combination.getPhases());
        Prepared q = prepare("rc_t1_only_new");
        if (!phases.isEmpty()) {
            NetworkFixture.nma.getActiveCombinationByStruct(q.structure).setPhases(phases);
        }
        settle(cnmv(q, q.tunnel));
        String only = fingerprint(itemsOf(cachedAt(q.structure, true, CNMV_AMPLITUDE)));
        check("the CNMV equals the same request on a structure that only had the new modes, phases " + phases + " ("
                + after + " | " + only + ")", after.equals(only));
        quiet();
        finish("t1 the combination and the charts follow new modes", null);
    }

    /**
     * t2 (T51 c): what the old modes gave is neither shown nor kept: the shown SNMV and CNMV charts and their records,
     * the gate table, the trajectory record and its label, the selected column; one line names the structure and
     * what was dropped.
     */
    @Test
    public void t2WhatTheOldModesGaveIsDropped() throws Exception {
        Prepared p = prepare("rc_t2");
        trajectory(p);
        negate(NetworkFixture.mode(p.result, 8));
        settle(snmv(p, p.tunnel, SNMV_AMPLITUDE));
        settle(cnmv(p, p.tunnel));
        waitForCharts();
        NetworkFixture.nma.setGateScanTableByStruct(p.structure, new GateScanTable(new cz.caver.nma.StorableGateScanProvenance(),
                new ArrayList<>()));
        columnSelected(p);
        conformer(p);
        columnSelected(p);
        flushScreen();
        check("before: the SNMV and CNMV charts shown", shown(p.structure, false) != null && shown(p.structure, true) != null);
        check("before: their records", record(p.structure, p.tunnel, false) != null && record(p.structure, p.tunnel, true) != null);
        check("before: a gate table", NetworkFixture.nma.getGateScanTableByStruct(p.structure) != null);
        check("before: a trajectory record and label", shownTrajectory(p.structure) != null
                && NetworkFixture.nma.getActiveTrajectoryModes(p.structure) != null);
        check("before: a selected column", NetworkFixture.nma.getActiveCnmvPhaseSelection(p.structure) != null);
        int baseId = NetworkFixture.nma.getActiveInitialStructureSnapshotIdByStruct(p.structure);
        String base = frameDigest(p.structure, baseId);
        check("before: the trajectory's frames on screen (" + p.structure.getSnapshotCount() + ", tunnel "
                + p.tunnel.getTunnelSnapshots().size() + ")", p.structure.getSnapshotCount() > 1);
        int drops = lines("New normal modes of " + p.structure.getName() + ": dropped", null);
        recompute(p);
        waitForCharts();
        flushScreen();
        check("no SNMV chart of the structure shown: " + shown(p.structure, false), shown(p.structure, false) == null);
        check("no CNMV chart of the structure shown: " + shown(p.structure, true), shown(p.structure, true) == null);
        check("no SNMV record", record(p.structure, p.tunnel, false) == null);
        check("no CNMV record", record(p.structure, p.tunnel, true) == null);
        check("nothing cached", cachedAt(p.structure, false, SNMV_AMPLITUDE) == null && cachedAt(p.structure, true, CNMV_AMPLITUDE) == null);
        check("no gate table", NetworkFixture.nma.getGateScanTableByStruct(p.structure) == null);
        check("no trajectory record", shownTrajectory(p.structure) == null);
        check("no trajectory label (" + NetworkFixture.nma.getActiveTrajectoryModes(p.structure) + ")",
                NetworkFixture.nma.getActiveTrajectoryModes(p.structure) == null);
        check("no selected column", NetworkFixture.nma.getActiveCnmvPhaseSelection(p.structure) == null);
        // apply 122, B2-2's F1: the old frames go, the structure shows its base frame alone and the tunnel follows
        waitUntil(() -> p.tunnel.getTunnelSnapshots().size() == p.structure.getSnapshotCount(), 60);
        flushScreen();
        check("the structure shows one frame (" + p.structure.getSnapshotCount() + ")", p.structure.getSnapshotCount() == 1);
        check("that frame is the base frame, bit for bit (" + base + " | " + frameDigest(p.structure, 0) + ")",
                p.structure.getSnapshotCount() == 1 && base.equals(frameDigest(p.structure, 0)));
        check("the tunnel's frames follow (" + p.tunnel.getTunnelSnapshots().size() + ")", p.tunnel.getTunnelSnapshots().size() == 1);
        check("the base frame id is 0 (" + NetworkFixture.nma.getActiveInitialStructureSnapshotIdByStruct(p.structure) + ")",
                NetworkFixture.nma.getActiveInitialStructureSnapshotIdByStruct(p.structure) == 0);
        int n = lines("New normal modes of " + p.structure.getName() + ": dropped", null) - drops;
        check("one line naming the structure and what was dropped (" + n + "): "
                + RoundTrip.linesWith("New normal modes of " + p.structure.getName()).trim(), n == 1);
        quiet();
        finish("t2 what the old modes gave is dropped", null);
    }

    /**
     * t5 (apply 123, step 6): the tunnel's fix after a drop (d2e61065e) applies only while its drop is the structure's
     * latest request. Held before it runs, a trajectory then requested and shown with its own tunnel frames, the drop's
     * fix let go: it does not run (a fix of the dropped trajectory over a later one's frames, which could overlap that
     * one's own fix), and the tunnel keeps the later trajectory's frames.
     */
    @Test
    public void t5TheDropsTunnelFixYieldsToALaterTrajectory() throws Exception {
        Prepared p = prepare("rc_t5");
        trajectory(p);
        // the recompute then gives other modes than these (as t2's): a drop
        negate(NetworkFixture.mode(p.result, 8));
        conformer(p);
        flushScreen();
        check("before: the trajectory's frames on screen (" + p.structure.getSnapshotCount() + ")", p.structure.getSnapshotCount() > 1);
        SafePoints.Hold drop = heldAt("trajectory.drop-tunnel-fix", p.structure.getName());
        recompute(p);
        check("the drop's tunnel fix reached its hold", drop.awaitReached(60));
        // a later trajectory, requested and shown with its own tunnel frames (not waitForCharts: the held fix is a task
        // of the shared pool, which it would wait out)
        trajectory(p);
        int ends = lines("Chart-based computation runnable finished", null);
        assertTrue("the later conformer request started", NetworkFixture.nma.computeCombineTrajFromChart() != null);
        waitUntil(() -> lines("Chart-based computation runnable finished", null) > ends, 300);
        waitUntil(() -> p.structure.getSnapshotCount() > 1 && p.tunnel.getTunnelSnapshots().size() == p.structure.getSnapshotCount(), 120);
        flushScreen();
        int framesShown = p.structure.getSnapshotCount();
        String afterTrajectory = tunnelFrames(p.tunnel);
        check("the later trajectory shown, its tunnel's frames with it (" + framesShown + ", " + afterTrajectory + ")",
                framesShown > 1 && p.tunnel.getTunnelSnapshots().size() == framesShown);
        int fixes = lines("fixTunnelSnapshotOnTrajectory started for " + p.structure.getName(), null);
        drop.release();
        waitForCharts();
        flushScreen();
        int late = lines("fixTunnelSnapshotOnTrajectory started for " + p.structure.getName(), null) - fixes;
        check("the drop's fix did not run after the later trajectory (" + late + " started)", late == 0);
        check("the tunnel keeps the later trajectory's frames (" + afterTrajectory + " | " + tunnelFrames(p.tunnel) + ")",
                afterTrajectory.equals(tunnelFrames(p.tunnel)));
        check("the structure keeps its frames (" + p.structure.getSnapshotCount() + ")", p.structure.getSnapshotCount() == framesShown);
        quiet();
        finish("t5 the drop's tunnel fix yields to a later trajectory", null);
    }

    /**
     * u1 (T58 a, apply 123): a trajectory's sweep reports its progress within its bar's work units: the platform's
     * progress handle writes no "Cannot process more work than scheduled" record (with its IllegalArgumentException)
     * for the conformer trajectory (computeCombineTrajFromChart) or the mode panel's (computeTraj).
     */
    @Test
    public void u1TrajectoryProgressWithinItsUnits() throws Exception {
        try (Records r = new Records("Cannot process more work than scheduled")) {
            Prepared p = prepare("u1_progress");
            trajectory(p);
            conformer(p);
            int conformerRecords = r.seen.size();
            NetworkFixture.nma.setActiveModeByStruct(p.structure, NetworkFixture.mode(p.result, 7), false);
            settle(NetworkFixture.nma.computeTraj(p.structure));
            waitForCharts();
            flushScreen();
            check("the trajectories ran (" + p.structure.getSnapshotCount() + " frames)", p.structure.getSnapshotCount() > 1);
            check("no record beyond a bar's units: conformer " + conformerRecords + ", mode trajectory " + (r.seen.size() - conformerRecords)
                    + (r.seen.isEmpty() ? "" : ": " + r.seen.get(0)), r.seen.isEmpty());
        }
        quiet();
        finish("u1 trajectory progress within its units", null);
    }

    /** The SNMV's mode range for u2: more modes than one batch of the SNMV holds (twice the processors at most). */
    static final int U2_MODE_RANGE = 60;

    /**
     * u2 (T60 1, apply 125): an SNMV over more modes than one batch holds reports its progress within its bar's work
     * units: no "Cannot process more work than scheduled" record (each with an IllegalArgumentException).
     */
    @Test
    public void u2SnmvProgressWithinItsUnits() throws Exception {
        Prepared p = prepare("u2_snmv");
        try (Records r = new Records("Cannot process more work than scheduled", "Processing modes ")) {
            NetworkFixture.nma.setAmplitude2SliderValue(SNMV_AMPLITUDE);
            NetworkFixture.nma.setModeSliderValue(U2_MODE_RANGE);
            NetworkFixture.nma.testModeExploration(p.structure, false);
            settle(NetworkFixture.nma.computeLocalSpheresChart(p.result, p.tunnel, false, false, false, false, false));
            waitForCharts();
            int batches = r.count("Processing modes ");
            int past = r.count("Cannot process more work than scheduled");
            check("the SNMV ran in more than one batch (" + batches + ")", batches > 1);
            String first = r.seen.stream().filter(m -> m.contains("Cannot process more work")).findFirst().orElse("");
            check("no record beyond its bar's units (" + past + (past == 0 ? "" : ": " + first) + ")", past == 0);
        }
        quiet();
        finish("u2 SNMV progress within its units", null);
    }

    /** t3 (T51 f): modes computed again equal bit for bit keep everything, and no drop is said. Guards the choice. */
    @Test
    public void t3ModesEqualBitForBitKeepEverything() throws Exception {
        Prepared p = prepare("rc_t3");
        settle(cnmv(p, p.tunnel));
        waitForCharts();
        IDataset<?> cnmvBefore = cachedAt(p.structure, true, CNMV_AMPLITUDE);
        Object recordBefore = record(p.structure, p.tunnel, true);
        int drops = lines("New normal modes of " + p.structure.getName() + ": dropped", null);
        NMAResult fresh = recompute(p);
        waitForCharts();
        check("the CNMV chart still shown", shown(p.structure, true) != null);
        check("its record kept", recordBefore != null && record(p.structure, p.tunnel, true) == recordBefore);
        check("the cached CNMV kept", cnmvBefore != null && cachedAt(p.structure, true, CNMV_AMPLITUDE) == cnmvBefore);
        check("the combination holds the new result's mode objects",
                ofResult(NetworkFixture.nma.getActiveCombinationByStruct(p.structure), fresh));
        check("no drop said", lines("New normal modes of " + p.structure.getName() + ": dropped", null) == drops);
        quiet();
        finish("t3 modes equal bit for bit keep everything", null);
    }

    /**
     * t4 (T51 d): a mode that only turned (its new vector opposite to the old one) has its phase turned too, so the
     * combination's trajectory after the recompute has the frames it had before, bit for bit; the label shows the new
     * signed numbers and one line gives the old and the new name. A mode changed otherwise keeps its phase, and the
     * line says which.
     */
    @Test
    public void t4TheCombinationsSignsFollowTheModes() throws Exception {
        Prepared p = prepare("rc_t4");
        trajectory(p);
        negate(NetworkFixture.mode(p.result, 8));
        NetworkFixture.nma.getActiveCombinationByStruct(p.structure).setPhases(new ArrayList<>(Arrays.asList(1f, -1f, 1f, -1f, 1f, -1f)));
        conformer(p);
        String before = frames(p.structure);
        String labelBefore = NetworkFixture.nma.getActiveTrajectoryModes(p.structure);
        String follows = "The combination of " + p.structure.getName() + " follows its new normal modes";
        int names = lines(follows, null);
        recompute(p);
        NMACombination after = NetworkFixture.nma.getActiveCombinationByStruct(p.structure);
        check("the phase of mode 8 turned with it (" + after.getPhases() + ")",
                new ArrayList<>(Arrays.asList(1f, 1f, 1f, -1f, 1f, -1f)).equals(after.getPhases()));
        conformer(p);
        String again = frames(p.structure);
        String label = NetworkFixture.nma.getActiveTrajectoryModes(p.structure);
        check("the trajectory has the frames it had before, bit for bit (" + before + " | " + again + ")", before.equals(again));
        check("the label shows the new signed numbers (" + labelBefore + " | " + label + ")", "7,8,9,-10,11,-12".equals(label));
        String line = RoundTrip.linesWith(follows).trim();
        check("one line with the old and the new name: " + line, lines(follows, null) - names == 1
                && line.contains("[7, -8, 9, -10, 11, -12] is now [7, 8, 9, -10, 11, -12]") && line.contains("[8] turned"));

        // a mode changed otherwise (another mode's vector, not only turned) keeps its phase, and the line says which
        Prepared q = prepare("rc_t4_other");
        NMA ten = NetworkFixture.mode(q.result, 10);
        List<javax.vecmath.Vector3f> thirteen = NetworkFixture.mode(q.result, 13).getModeArrayList();
        for (int i = 0; i < ten.getModeArrayList().size(); i++) {
            ten.getModeArrayList().get(i).set(thirteen.get(i));
        }
        NetworkFixture.nma.getActiveCombinationByStruct(q.structure).setPhases(new ArrayList<>(Arrays.asList(1f, -1f, 1f, -1f, 1f, -1f)));
        String otherFollows = "The combination of " + q.structure.getName() + " follows its new normal modes";
        recompute(q);
        List<Float> kept = NetworkFixture.nma.getActiveCombinationByStruct(q.structure).getPhases();
        check("the phase of mode 10, changed otherwise, kept (" + kept + ")",
                new ArrayList<>(Arrays.asList(1f, -1f, 1f, -1f, 1f, -1f)).equals(kept));
        String otherLine = RoundTrip.linesWith(otherFollows).trim();
        check("the line says mode 10 changed otherwise: " + otherLine, otherLine.contains("[10] changed otherwise"));
        quiet();
        finish("t4 the combination's signs follow the modes", null);
    }

    /** t5 (T51 e): an SNMV of the structure running when its new modes are published stops and shows nothing. */
    @Test
    public void t5AnSnmvRunningWhenNewModesArePublished() throws Exception {
        Prepared p = prepare("rc_t5");
        negate(NetworkFixture.mode(p.result, 8));
        SafePoints.Hold held = heldAt("snmv.mode", p.structure.getName());
        Run r = startSnmv(p);
        assertTrue("the SNMV reached a mode", held.awaitReached(300));
        trigger(r, () -> recompute(p));
        held.release();
        stoppedChecks(p, r, false);
        finish("t5 an SNMV running when new modes are published", r);
    }

    /** t6 (T51 e): the conformer's trajectory of the structure, running when its new modes are published, stops. */
    @Test
    public void t6ATrajectoryRunningWhenNewModesArePublished() throws Exception {
        Prepared p = prepare("rc_t6");
        trajectory(p);
        negate(NetworkFixture.mode(p.result, 8));
        String before = frames(p.structure);
        int stops = StopWorkTest.stopLines(p.structure.getName(), "trajectory");
        int ends = lines("Chart-based computation runnable finished", null);
        SafePoints.Hold held = heldAt("chart.before-apply", p.structure.getName());
        assertNotNull("the conformer request started", NetworkFixture.nma.computeCombineTrajFromChart());
        assertTrue("the conformer reached its apply", held.awaitReached(300));
        recompute(p);
        held.release();
        waitUntil(() -> lines("Chart-based computation runnable finished", null) > ends, 300);
        waitForCharts();
        flushScreen();
        int n = StopWorkTest.stopLines(p.structure.getName(), "trajectory") - stops;
        check("one stop line \"Stopped trajectory of " + p.structure.getName() + "\" (" + n + ")", n == 1);
        check("its frames not shown (" + before + " | " + frames(p.structure) + ")", before.equals(frames(p.structure)));
        check("no trajectory label (" + NetworkFixture.nma.getActiveTrajectoryModes(p.structure) + ")",
                NetworkFixture.nma.getActiveTrajectoryModes(p.structure) == null);
        check("no trajectory record", shownTrajectory(p.structure) == null);
        quiet();
        finish("t6 a trajectory running when new modes are published", null);
    }

    // ---------------------------------------------------------------- the fixture

    /** A structure with its modes, the case study's tunnel active, its modes 7 to 12 combined, the structure selected. */
    private static final class Prepared {
        Structure structure;
        NMAResult result;
        Tunnel tunnel;
        /** The combined modes' numbers. */
        Set<Integer> combined;
        /** Chain A's modes, kept beside the [A, B] modes (prepareKeptChains). */
        NMAResult keptA;
    }

    private Prepared prepare(String name) throws Exception {
        return prepare(name, NetworkFixture.outp());
    }

    private Prepared prepare(String name, File pdb, String... chains) throws Exception {
        Prepared p = new Prepared();
        p.structure = NetworkFixture.open(pdb, name, chains);
        opened.add(p.structure);
        // the selection controller hears the structure, as in the application (the lining residues' selection needs it)
        org.openide.util.Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, p.structure));
        p.result = NetworkFixture.modes(p.structure);
        NetworkFixture.nma.getInitialPositionMapByStruct(p.structure, 0);
        RoundTrip.structures.setActiveStructure(p.structure);
        if (pdb.equals(NetworkFixture.outp())) {
            p.tunnel = ReferenceNetData.caseStudyTunnel(p.structure);
            // a run's tunnel belongs to a result (Tunnel.equals reads it)
            p.tunnel.setTunnelResult(new com.caversoft.tunnel.model.TunnelResult());
            NetworkFixture.nma.setActiveTunnel(p.tunnel, true);
            assertTrue("the tunnel is active", NetworkFixture.nma.getActiveTunnelByStruct(p.structure) == p.tunnel);
        }
        List<NMA> six = new ArrayList<>();
        for (int m = 7; m <= 12; m++) {
            six.add(NetworkFixture.mode(p.result, m));
        }
        NetworkFixture.nma.addModeInActiveCombinationOrCreate(p.structure, six);
        p.combined = numbers(six);
        return p;
    }

    /** A second tunnel of the structure: the case study's first 20 spheres, new objects. */
    private static Tunnel secondTunnel(Prepared p) {
        List<Vector4f> spheres = new ArrayList<>();
        for (Vector4f v : p.tunnel.getTunnelSnapshotById(0).getSpheres().subList(0, 20)) {
            spheres.add(new Vector4f(v));
        }
        Tunnel second = NetworkFixture.tunnel(p.structure, "tun_b2c_second", spheres);
        second.setTunnelResult(p.tunnel.getTunnelResult());
        return second;
    }

    /** The mode panel's trajectory set of the structure, as TrajectoryStopTest prepares it. */
    private static ModeTrajectory trajectory(Prepared p) {
        List<String> names = NetworkFixture.chosenChains(p.structure);
        List<Chain> chains = p.structure.getChains().stream().filter(c -> names.contains(c.getIdentifier()))
                .collect(Collectors.toList());
        ModeTrajectory t = new ModeTrajectory.Builder(p.structure, null).chains(chains).amplitude(5f).build();
        NetworkFixture.nma.addActiveModeTrajectorySet(p.structure, t);
        return t;
    }

    /** A CNMV column of the structure's combination selected (alternate signs), as a click on its header selects it. */
    private static void columnSelected(Prepared p) {
        NMACombination combination = NetworkFixture.nma.getActiveCombinationByStruct(p.structure);
        NMACombination column = new NMACombination(-1, p.structure, new java.util.LinkedHashSet<>(combination.getNmaSet()),
                java.awt.Color.GRAY);
        List<Float> phases = new ArrayList<>();
        for (int k = 0; k < combination.getNmaSet().size(); k++) {
            phases.add(k % 2 == 0 ? 1f : -1f);
        }
        column.setPhases(phases);
        NetworkFixture.nma.setActiveCnmvPhaseSelection(column);
    }

    /** The SNMV window's Compute, as the window asks: the amplitude and mode range set, the exploration updated. */
    static Promise<?> snmv(Prepared p, Tunnel tunnel, float amplitude) {
        NetworkFixture.nma.setAmplitude2SliderValue(amplitude);
        NetworkFixture.nma.setModeSliderValue(MODE_RANGE);
        NetworkFixture.nma.testModeExploration(p.structure, false);
        return NetworkFixture.nma.computeLocalSpheresChart(p.result, tunnel, false, false, false, false, false);
    }

    /** The CNMV window's Compute. */
    static Promise<?> cnmv(Prepared p, Tunnel tunnel) {
        NetworkFixture.nma.setCnmvChartAmplitude(CNMV_AMPLITUDE);
        NetworkFixture.nma.setModeSliderValue(MODE_RANGE);
        NetworkFixture.nma.testModeExploration(p.structure, true);
        return NetworkFixture.nma.computeCompositionChart_2(p.result, tunnel);
    }

    private Run startSnmv(Prepared p) throws Exception {
        Run r = new Run(p, false);
        r.promise = snmv(p, p.tunnel, SNMV_AMPLITUDE);
        r.find();
        return r;
    }

    private Run startCnmv(Prepared p) throws Exception {
        Run r = new Run(p, true);
        r.promise = cnmv(p, p.tunnel);
        r.find();
        return r;
    }

    /** The CNMV held at its first combination (the hold set before the request), its worker found at the safe point. */
    private Run startCnmvHeld(Prepared p, SafePoints.Hold held) throws Exception {
        Run r = new Run(p, true);
        r.promise = cnmv(p, p.tunnel);
        assertTrue("the first CNMV reached a combination", held.awaitReached(300));
        r.find(SafePoints.class.getName(), "pass");
        return r;
    }

    /** A chart computation's run, watched from outside by its worker's stack. */
    private final class Run {

        final Prepared p;
        final boolean combined;
        Promise<?> promise;
        /** The worker's class: the anonymous runnable whose run() is the computation. */
        String runClass;
        long triggerAt = -1;
        long endAt = -1;
        int stopLinesBefore;
        int shownBefore;
        boolean watchOverlap;
        int mostAtOnce;
        int mostPermits = -1;

        Run(Prepared p, boolean combined) {
            this.p = p;
            this.combined = combined;
        }

        /** Waits (a minute at most) for the worker inside its per-mode function or its combination loop. */
        void find() throws Exception {
            find(null, combined ? "computeCombination" : "processModeForLocalSpheresChart");
        }

        /** Waits (a minute at most) for the worker inside the frame, of the class when one is given. */
        void find(String frameClass, String frame) throws Exception {
            long end = System.currentTimeMillis() + 60_000;
            while (runClass == null && System.currentTimeMillis() < end) {
                for (StackTraceElement[] stack : Thread.getAllStackTraces().values()) {
                    for (int i = 0; i < stack.length; i++) {
                        if (stack[i].getMethodName().equals(frame) && (frameClass == null || stack[i].getClassName().equals(frameClass))) {
                            for (int j = i + 1; j < stack.length && runClass == null; j++) {
                                String c = stack[j].getClassName();
                                if (c.startsWith("cz.caver.nma.NMAController$") && (combined
                                        ? stack[j].getMethodName().equals("run") : stack[j].getMethodName().startsWith("lambda$"))) {
                                    runClass = c;
                                }
                            }
                        }
                    }
                }
                if (runClass == null) {
                    Thread.sleep(1);
                }
            }
            assertNotNull("no " + (combined ? "CNMV" : "SNMV") + " worker in " + frame, runClass);
            stopLinesBefore = StopWorkTest.stopLines(p.structure.getName(), combined ? "CNMV" : "SNMV");
            shownBefore = lines(combined ? CNMV_SHOWN : SNMV_SHOWN + " with", p.structure.getName());
        }

        /**
         * The worker threads at work now: those inside the computation's run() with a call of their own under way, less
         * those waiting for a stopped one or for the permit. A thread still in run()'s own first statements, or in a
         * synthetic accessor on its way into a wait, is not yet at work.
         */
        int working() {
            int n = 0;
            StringBuilder seen = new StringBuilder();
            for (Map.Entry<Thread, StackTraceElement[]> t : Thread.getAllStackTraces().entrySet()) {
                StackTraceElement[] stack = t.getValue();
                int run = -1;
                boolean waiting = false;
                for (int i = 0; i < stack.length; i++) {
                    StackTraceElement e = stack[i];
                    if (run < 0 && e.getClassName().equals(runClass) && e.getMethodName().equals("run")) {
                        run = i;
                    }
                    waiting |= e.getMethodName().equals("waitForStoppedWork") || e.getMethodName().equals("waitForChartPermit");
                }
                boolean atWork = false;
                for (int i = 0; i < run; i++) {
                    atWork |= !stack[i].getMethodName().startsWith("access$");
                }
                if (run >= 0 && atWork && !waiting) {
                    n++;
                    seen.append(" | ").append(t.getKey().getName()).append(": ").append(StopWorkTest.Worker.top(stack, 6));
                }
            }
            if (n > 1 && overlapSeen == null) {
                overlapSeen = seen.toString();
            }
            return n;
        }

        /** The working threads' top frames the first time two were seen at once. */
        String overlapSeen;

        boolean alive() {
            for (StackTraceElement[] stack : Thread.getAllStackTraces().values()) {
                for (StackTraceElement e : stack) {
                    if (e.getClassName().equals(runClass)) {
                        return true;
                    }
                }
            }
            return false;
        }

        /** Until no thread is inside the worker's class (two minutes at most). */
        void watch() throws Exception {
            long end = System.currentTimeMillis() + 120_000;
            while (System.currentTimeMillis() < end) {
                int permits = permitCount();
                mostPermits = Math.max(mostPermits, permits);
                if (watchOverlap) {
                    mostAtOnce = Math.max(mostAtOnce, working());
                }
                if (!alive()) {
                    endAt = System.currentTimeMillis();
                    return;
                }
                Thread.sleep(2);
            }
        }
    }

    private interface Trigger<T> {

        T raise() throws Exception;
    }

    /** Raises the trigger now (the worker is inside its loop) and returns its result. */
    private <T> T triggerWith(Run r, Trigger<T> trigger) throws Exception {
        r.triggerAt = System.currentTimeMillis();
        T result = trigger.raise();
        return result;
    }

    private void trigger(Run r, VoidTrigger trigger) throws Exception {
        r.triggerAt = System.currentTimeMillis();
        trigger.raise();
    }

    private interface VoidTrigger {

        void raise() throws Exception;
    }

    /** What a stopped chart must show: its worker ended, its stop line, nothing shown, stored or cached, no exception. */
    private void stoppedChecks(Prepared p, Run r, boolean combined) throws Exception {
        r.watch();
        waitForCharts();
        check("the worker ended (" + (r.endAt < 0 ? "not within two minutes" : (r.endAt - r.triggerAt) + " ms after the trigger") + ")",
                r.endAt >= 0);
        stopLine(p, r, combined ? "CNMV" : "SNMV");
        int shown = lines(combined ? CNMV_SHOWN : SNMV_SHOWN + " with", p.structure.getName()) - r.shownBefore;
        check("no chart shown for it (" + shown + ")", shown == 0);
        Shown s = shown(p.structure, combined);
        check("no chart of the structure displayed: " + s, s == null);
        check("nothing cached for it", cachedAt(p.structure, combined, combined ? CNMV_AMPLITUDE : SNMV_AMPLITUDE) == null);
        check("no displayed-chart record for it", record(p.structure, p.tunnel, combined) == null);
        if (RoundTrip.structures.getStructures().contains(p.structure)) {
            String st = state(p.structure, combined, combined ? CNMV_AMPLITUDE : SNMV_AMPLITUDE);
            check("its state is not COMPLETED (" + st + ")", !"COMPLETED".equals(st));
        }
        quiet();
        permits("after");
        check("the permit never above 1 while it ran (" + r.mostPermits + ")", r.mostPermits <= 1);
    }

    private void stopLine(Prepared p, Run r, String computation) {
        int n = StopWorkTest.stopLines(p.structure.getName(), computation) - r.stopLinesBefore;
        check("one line \"Stopped " + computation + " of " + p.structure.getName() + "\" (" + n + ")", n == 1);
    }

    private void quiet() throws Exception {
        waitForCharts();
        check("nothing logged at SEVERE or uncaught " + FAILURES, FAILURES.isEmpty());
    }

    private void permits(String when) throws Exception {
        int n = permitCount();
        check("the chart permit is 1 " + when + " (" + n + ")", n == 1);
    }

    private void ownLabelsOrNone(Prepared p, boolean combined, Tunnel tunnel, float amplitude, Set<Integer> modes,
            Tunnel changedTo) throws Exception {
        Shown s = shown(p.structure, combined);
        float itemAmplitude = combined ? scaled(amplitude, modes.size()) : amplitude;
        check("the chart shown, if any, has its request's labels: " + s, s == null || s.labelsAre(tunnel, itemAmplitude, modes));
        Object rec = record(p.structure, tunnel, combined);
        check("its record, if any, names its request: " + rec, rec == null || recordIs(p.structure, tunnel, combined, amplitude, modes));
        if (changedTo != null) {
            check("no record of it under the new tunnel: " + record(p.structure, changedTo, combined), record(p.structure, changedTo, combined) == null);
        }
    }

    // ---------------------------------------------------------------- what is shown, stored and cached

    /** A displayed chart: its items. */
    private static final class Shown {

        final List<NMADataItem> items;

        Shown(List<NMADataItem> items) {
            this.items = items;
        }

        /** Every item computed for the tunnel (its spheres), at the amplitude, for the modes (CNMV) . */
        boolean labelsAre(Tunnel tunnel, float amplitude, Set<Integer> modes) {
            Set<Vector4f> spheres = new HashSet<>(tunnel.getTunnelSnapshotById(0).getSpheres());
            for (NMADataItem i : items) {
                if (Float.compare((float) i.getAmplitude(), amplitude) != 0 || !containsIdentical(spheres, i.getSphere())) {
                    return false;
                }
                if (modes != null && (i.getModeCombination() == null || !numbers(i.getModeCombination().getNmaSet()).equals(modes))) {
                    return false;
                }
                if (modes == null && i.getComputedForTunnelInternalId() != tunnel.getInternalId()) {
                    return false;
                }
            }
            return !items.isEmpty();
        }

        @Override
        public String toString() {
            Set<String> amplitudes = new TreeSet<>();
            Set<String> combinations = new TreeSet<>();
            for (NMADataItem i : items) {
                amplitudes.add(String.valueOf(i.getAmplitude()));
                if (i.getModeCombination() != null) {
                    combinations.add(numbers(i.getModeCombination().getNmaSet()).toString());
                }
            }
            return items.size() + " items, amplitudes " + amplitudes + (combinations.isEmpty() ? "" : ", modes " + combinations);
        }
    }

    private static boolean containsIdentical(Set<Vector4f> spheres, Vector4f sphere) {
        for (Vector4f s : spheres) {
            if (s == sphere) {
                return true;
            }
        }
        return false;
    }

    /** The chart displayed now, when its items are the structure's; null otherwise. */
    private static Shown shown(Structure s, boolean combined) {
        IDataset<? extends IDataItem_OLD> d = NetworkFixture.nma.getDataset(combined ? NMADataType.COMBINE : NMADataType.NMA);
        if (d == null || d.getDataItems() == null || d.getDataItems().isEmpty()) {
            return null;
        }
        List<NMADataItem> items = new ArrayList<>();
        for (IDataItem_OLD i : d.getDataItems()) {
            if (i instanceof NMADataItem && ((NMADataItem) i).getMode() != null && s.equals(((NMADataItem) i).getMode().getStructure())) {
                items.add((NMADataItem) i);
            }
        }
        return items.isEmpty() ? null : new Shown(items);
    }

    private static Object cacheManager() throws Exception {
        return field(NetworkFixture.nma, "chartCacheManager");
    }

    @SuppressWarnings("unchecked")
    private static Map<cz.caver.nma.model.TunnelChartResult, ? extends IDataset<?>> cache(boolean combined) throws Exception {
        Object m = cacheManager();
        Method get = m.getClass().getDeclaredMethod(combined ? "getCnmvDatasetsMap" : "getSnmvDatasetsMap");
        get.setAccessible(true);
        return (Map<cz.caver.nma.model.TunnelChartResult, ? extends IDataset<?>>) get.invoke(m);
    }

    /** The structure's cached chart at the screening amplitude, or null. */
    private static IDataset<?> cachedAt(Structure s, boolean combined, float amplitude) throws Exception {
        for (Map.Entry<cz.caver.nma.model.TunnelChartResult, ? extends IDataset<?>> e : cache(combined).entrySet()) {
            if (s.equals(e.getKey().getStructure()) && Float.compare((float) e.getKey().getAmplitude(), amplitude) == 0
                    && e.getValue() != null && !e.getValue().getDataItems().isEmpty()) {
                return e.getValue();
            }
        }
        return null;
    }

    /** The structure's cached chart for the tunnel at the amplitude, or null. */
    private static IDataset<?> cachedFor(Structure s, Tunnel t, boolean combined, float amplitude) throws Exception {
        for (Map.Entry<cz.caver.nma.model.TunnelChartResult, ? extends IDataset<?>> e : cache(combined).entrySet()) {
            if (s.equals(e.getKey().getStructure()) && e.getKey().getTunnel() != null
                    && e.getKey().getTunnel().getInternalId() == t.getInternalId()
                    && Float.compare((float) e.getKey().getAmplitude(), amplitude) == 0
                    && e.getValue() != null && !e.getValue().getDataItems().isEmpty()) {
                return e.getValue();
            }
        }
        return null;
    }

    /** The structure's one cached chart's items (a clean run's), or an empty list. */
    private static List<NMADataItem> cached(Structure s, boolean combined) throws Exception {
        List<NMADataItem> items = new ArrayList<>();
        for (Map.Entry<cz.caver.nma.model.TunnelChartResult, ? extends IDataset<?>> e : cache(combined).entrySet()) {
            if (s.equals(e.getKey().getStructure()) && e.getValue() != null) {
                for (Object i : e.getValue().getDataItems()) {
                    items.add((NMADataItem) i);
                }
            }
        }
        return items;
    }

    /** The displayed-chart record of the structure and tunnel: its key, or null. */
    @SuppressWarnings("unchecked")
    private static Object record(Structure s, Tunnel t, boolean combined) throws Exception {
        Map<Structure, Map<Integer, Object>> records = (Map<Structure, Map<Integer, Object>>) field(NetworkFixture.nma,
                combined ? "displayedCnmvRecordByStructAndTunnel" : "displayedSnmvRecordByStructAndTunnel");
        Map<Integer, Object> byTunnel = records.get(s);
        Object rec = byTunnel == null ? null : byTunnel.get(t.getInternalId());
        if (rec == null) {
            return null;
        }
        Field key = rec.getClass().getDeclaredField("key");
        key.setAccessible(true);
        return key.get(rec);
    }

    private static boolean recordIs(Structure s, Tunnel t, boolean combined, float amplitude, Set<Integer> modes) throws Exception {
        cz.caver.nma.model.TunnelChartResult key = (cz.caver.nma.model.TunnelChartResult) record(s, t, combined);
        return key != null && Float.compare((float) key.getAmplitude(), amplitude) == 0
                && (modes == null || new TreeSet<>(key.getActiveModeIndices()).equals(modes));
    }

    /** The lifecycle state of the structure's chart key at the amplitude, or "none". */
    @SuppressWarnings("unchecked")
    private static String state(Structure s, boolean combined, float amplitude) throws Exception {
        Map<cz.caver.nma.model.TunnelChartResult, Object> states = (Map<cz.caver.nma.model.TunnelChartResult, Object>) field(
                NetworkFixture.nma, "computationStateNormalModeViews");
        List<String> found = new ArrayList<>();
        for (Map.Entry<cz.caver.nma.model.TunnelChartResult, Object> e : states.entrySet()) {
            cz.caver.nma.model.TunnelChartResult k = e.getKey();
            if (s.equals(k.getStructure()) && k.getIsCombined() == combined && Float.compare((float) k.getAmplitude(), amplitude) == 0) {
                Field f = e.getValue().getClass().getDeclaredField("state");
                f.setAccessible(true);
                Object value = ((java.util.concurrent.atomic.AtomicReference<?>) f.get(e.getValue())).get();
                found.add(value instanceof Enum ? ((Enum<?>) value).name() : String.valueOf(value));
            }
        }
        return found.isEmpty() ? "none" : String.join(",", found);
    }

    private static int permitCount() throws Exception {
        return ((Semaphore) field(NetworkFixture.nma, "sphereChartComputationLimiter")).availablePermits();
    }

    /** The chart's data, bit for bit: one line per item, sorted, digested; with the item count first. */
    static String fingerprint(List<NMADataItem> items) {
        List<String> rows = new ArrayList<>();
        for (NMADataItem i : items) {
            StringBuilder b = new StringBuilder();
            b.append(i.getMode() == null ? -1 : i.getMode().getNumber()).append('|');
            if (i.getModeCombination() != null) {
                b.append(numbers(i.getModeCombination().getNmaSet())).append(i.getModeCombination().getPhases()).append('|');
            }
            Vector4f s = i.getSphere();
            b.append(bits(s)).append('|').append(Long.toHexString(Double.doubleToLongBits(i.getAmplitude()))).append('|');
            for (Map<Vector4f, Double> m : Arrays.asList(i.getSphereR(), i.getSphereD(), i.getSphereO())) {
                List<String> e = new ArrayList<>();
                if (m != null) {
                    for (Map.Entry<Vector4f, Double> x : m.entrySet()) {
                        e.add(bits(x.getKey()) + "=" + (x.getValue() == null ? "null" : Long.toHexString(Double.doubleToLongBits(x.getValue()))));
                    }
                }
                Collections.sort(e);
                b.append(e).append('|');
            }
            rows.add(b.toString());
        }
        Collections.sort(rows);
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            for (String r : rows) {
                md.update(r.getBytes(StandardCharsets.UTF_8));
                md.update((byte) '\n');
            }
            StringBuilder h = new StringBuilder();
            for (byte x : md.digest()) {
                h.append(String.format("%02x", x));
            }
            return rows.size() + " " + h.substring(0, 16);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String bits(Vector4f v) {
        return v == null ? "null" : Integer.toHexString(Float.floatToIntBits(v.x)) + "," + Integer.toHexString(Float.floatToIntBits(v.y))
                + "," + Integer.toHexString(Float.floatToIntBits(v.z)) + "," + Integer.toHexString(Float.floatToIntBits(v.w));
    }

    static Set<Integer> numbers(Collection<NMA> modes) {
        Set<Integer> n = new TreeSet<>();
        for (NMA m : modes) {
            n.add(m.getNumber());
        }
        return n;
    }

    /** The CNMV's per-mode coefficient: the amplitude over the square root of the mode count. */
    static float scaled(float amplitude, int modes) {
        return (float) (amplitude / Math.sqrt(modes));
    }

    // ---------------------------------------------------------------- triggers, as the application raises them

    /** The application quitting: the NMA module's installer asked to close. */
    private static void quit() {
        cz.caver.nma.Installer installer = new cz.caver.nma.Installer();
        if (installer.closing()) {
            installer.close();
        }
    }

    /** A workspace load on its own thread, the controller listening as in the application. */
    private static boolean load() throws Exception {
        RoundTrip.isolate();
        RoundTrip.structures.addStructureListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceDataListener(NetworkFixture.nma);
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

    /**
     * The progress bar's Cancel: the platform's progress model's handle with the text, its cancel requested, as a click
     * on the bar's cross does.
     */
    private static void cancelBar(String text) throws Exception {
        Class<?> controllerClass = Class.forName("org.netbeans.modules.progress.spi.Controller");
        Object controller = controllerClass.getMethod("getDefault").invoke(null);
        long end = System.currentTimeMillis() + 10_000;
        while (System.currentTimeMillis() < end) {
            controllerClass.getMethod("runNow").invoke(controller);
            Object model = controllerClass.getMethod("getModel").invoke(controller);
            Object[] handles = (Object[]) model.getClass().getMethod("getHandles").invoke(model);
            for (Object h : handles) {
                if (text.equals(h.getClass().getMethod("getDisplayName").invoke(h))) {
                    h.getClass().getMethod("requestCancel").invoke(h);
                    return;
                }
            }
            Thread.sleep(20);
        }
        fail("no progress bar \"" + text + "\"");
    }

    // ---------------------------------------------------------------- waits and helpers

    private static ComputationHandle handle(Structure s, String type) throws Exception {
        for (ComputationHandle h : ((ComputationRegistry) field(NetworkFixture.nma, "computationRegistry")).getComputationsForStructure(s)) {
            if (h.getType().equals(type) && !h.isEnded()) {
                return h;
            }
        }
        return null;
    }

    /** The promise's end (five minutes at most), then the charts' display steps. */
    static void settle(Promise<?> p) throws Exception {
        if (p != null) {
            String by = new Throwable().getStackTrace()[1].getMethodName() + (p.isDone() ? "|ended when handed over" : "|ended later");
            try {
                p.get(300, TimeUnit.SECONDS);
                System.out.println("SETTLE|" + by + "|done");
            } catch (Exception endedOtherwise) { // a cancelled or failed promise: its end and by what are printed, its work waited for below
                Throwable c = endedOtherwise instanceof java.util.concurrent.ExecutionException && endedOtherwise.getCause() != null ? endedOtherwise.getCause() : endedOtherwise;
                System.out.println("SETTLE|" + by + "|" + (p.isCancelled() || c instanceof java.util.concurrent.CancellationException ? "stopped" : c instanceof java.util.concurrent.TimeoutException ? "not ended in 300 s" : "failed") + "|" + c + "|"
                        + java.util.Arrays.stream(c.getStackTrace()).filter(f -> f.getClassName().startsWith("cz.") || f.getClassName().startsWith("net.tascalate")).limit(8).map(String::valueOf).collect(java.util.stream.Collectors.joining(" < ")));
            }
        }
        waitForCharts();
    }

    /**
     * Until no chart worker runs (two minutes at most), the shared pool is quiet and the screen's queue is done. A worker
     * or task still running at the two minutes fails the test: it returned as if the charts had ended (B2c-4, step 2d:
     * only SphereMapsUsersTest i reached it, waiting for its own held Suggest).
     */
    static void waitForCharts() throws Exception {
        long end = System.currentTimeMillis() + 120_000;
        boolean running = true;
        while (running && System.currentTimeMillis() < end) {
            running = false;
            for (StackTraceElement[] stack : Thread.getAllStackTraces().values()) {
                for (StackTraceElement e : stack) {
                    running |= e.getMethodName().equals("processModeForLocalSpheresChart") || e.getMethodName().equals("computeCombination")
                            || e.getMethodName().equals("computeCompositionChart_2") || e.getMethodName().equals("createAndDisplaySNMVDataset");
                }
            }
            for (Object task : tasks(NetworkFixture.nma)) {
                running |= !((java.util.concurrent.Future<?>) task).isDone();
            }
            for (Object task : tasks(field(NetworkFixture.nma, "snmvControler"))) {
                running |= !((java.util.concurrent.Future<?>) task).isDone();
            }
            if (!running) {
                break;
            }
            Thread.sleep(50);
        }
        assertFalse("a chart worker or a controller task still runs after waitForCharts' two minutes", running);
        ForkJoinPool.commonPool().awaitQuiescence(60, TimeUnit.SECONDS);
        // the replay of a queued request waits 100 ms on a timer
        Thread.sleep(300);
        SwingUtilities.invokeAndWait(() -> {
        });
        SwingUtilities.invokeAndWait(() -> {
        });
        ForkJoinPool.commonPool().awaitQuiescence(60, TimeUnit.SECONDS);
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    private static void waitForShown(String fragment, String name, int count) throws Exception {
        waitUntil(() -> lines(fragment, name) >= count, 300);
    }

    private static void waitUntil(BooleanSupplier condition, int seconds) throws Exception {
        long end = System.currentTimeMillis() + seconds * 1000L;
        while (!condition.getAsBoolean() && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
    }

    /** The log's lines with the fragment (and the name, when given). */
    static int lines(String fragment, String name) {
        String all = RoundTrip.linesWith(fragment);
        if (all.isEmpty()) {
            return 0;
        }
        int n = 0;
        for (String line : all.split("\n")) {
            n += name == null || line.contains(name) ? 1 : 0;
        }
        return n;
    }

    private static Set<?> tasks(Object controller) throws Exception {
        Field f = cz.visitlab.core.controller.AbstractController.class.getDeclaredField("tasks");
        f.setAccessible(true);
        return (Set<?>) f.get(controller);
    }

    private static Object field(Object target, String name) throws Exception {
        Class<?> c = target.getClass();
        while (c != null) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(target);
            } catch (NoSuchFieldException up) {
                c = c.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name);
    }

    private void check(String what, boolean held) {
        checks.add((held ? "ok " : "NO ") + what);
        if (!held) {
            failed.add(what);
        }
    }

    private void finish(String test, Run r) {
        String ms = r == null || r.endAt < 0 || r.triggerAt < 0 ? "-" : String.valueOf(r.endAt - r.triggerAt);
        out.println(test + "\t" + (failed.isEmpty() ? "GREEN" : "RED") + "\t" + ms + "\t" + String.join("; ", checks)
                + (DIALOGS.isEmpty() ? "" : "\tdialogs: " + DIALOGS));
        if (!failed.isEmpty()) {
            fail(test + ": " + failed);
        }
    }

}
