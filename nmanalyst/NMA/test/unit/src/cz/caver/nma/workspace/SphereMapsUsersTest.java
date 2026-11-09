package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.nma.GateScanTable;
import cz.caver.nma.NMADataItem;
import cz.caver.nma.NMADataType;
import cz.caver.nma.SuggestionResult;
import cz.caver.nma.computation.SafePoints;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.IDataset;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;
import javax.swing.SwingUtilities;
import net.tascalate.concurrent.Promise;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * The shared sphere maps' other users take turns with the charts (round BZ apply 102 B2c-2, step 2), as B2c's f1 showed
 * for an SNMV beside a CNMV: an SNMV, and a CNMV, run at the same time as each of a trajectory writing its tunnel frames,
 * a gate ranking, the clear the gate ranking and the sign-scan batch make (clearSphereComputationMaps), and a Suggest
 * ranking. Each result (the chart, the frames, the ranking's table, the Suggest's scores) must equal, bit for bit, the
 * same request run alone.
 * <p>
 * The chart (structure A, outp with the case study's tunnel) is held inside its step on the shared maps, at the
 * structure's first fluctuation computation ("fluctuations.compute", which every chart's first sphere reaches on a fresh
 * structure). The other path then runs on structure B, a second outp with its own copy of the tunnel, whose spheres
 * equal A's, so both write the same keys of the maps. Once the other path has ended, or waits for the maps' lock, the
 * chart goes on, and both results are compared with their runs alone: the other path's on B before, the chart's on A
 * itself after, its cached chart dropped first. A's own run, not another structure's: the CNMV sums a column's modes in
 * the HashMap order of their internal ids, so two structures' charts of one request can differ in their last bits.
 * <p>
 * B2c-2 CONTINUE adds the maps' last gaps: the Suggest's reads after its step (i), the CNMV overlay's step from its clear
 * to its last read (j), a click on a sphere on the screen thread (k), and a chart's wait for its masses before its step
 * (l).
 *
 * @author Pierre Bedoucha
 */
public class SphereMapsUsersTest {

    private static final ExecutorService OTHER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "maps-other-path");
        t.setDaemon(true);
        return t;
    });

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        OTHER.shutdownNow();
        NetworkFixture.nma.setDataset(NMADataType.NMA, null);
        NetworkFixture.nma.setDataset(NMADataType.COMBINE, null);
        NetworkFixture.uninstall();
    }

    @After
    public void close() throws Exception {
        SafePoints.clear();
        ChartStopTest.waitForCharts();
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(s);
        }
        ChartStopTest.waitForCharts();
    }

    // ---------------------------------------------------------------- the tests

    @Test
    public void aSnmvBesideTrajectoryFrames() throws Exception {
        beside(false, "frames");
    }

    @Test
    public void bCnmvBesideTrajectoryFrames() throws Exception {
        beside(true, "frames");
    }

    @Test
    public void cSnmvBesideGateRanking() throws Exception {
        beside(false, "ranking");
    }

    @Test
    public void dCnmvBesideGateRanking() throws Exception {
        beside(true, "ranking");
    }

    @Test
    public void eSnmvBesideTheMapsClear() throws Exception {
        beside(false, "clear");
    }

    @Test
    public void fCnmvBesideTheMapsClear() throws Exception {
        beside(true, "clear");
    }

    @Test
    public void gSnmvBesideSuggest() throws Exception {
        beside(false, "suggest");
    }

    @Test
    public void hCnmvBesideSuggest() throws Exception {
        beside(true, "suggest");
    }

    /**
     * (B2c-2 CONTINUE, finding 1) B's Suggest ranking (AUTOMATIC), held after its step on the maps while A's CNMV
     * rewrites them, builds its Tier 2 context, or its Tier 3 fallback's, from its own step's copy: its scores equal its
     * own run alone.
     */
    @Test
    public void iSuggestAfterItsStepReadsItsOwnMaps() throws Exception {
        only("su");
        ChartContextTest.Prepared b = prepare("maps_su_b");
        String alone = runOther("suggest-automatic", b, null);
        assertEquals("B's Suggest, run twice alone, gives one result", alone, runOther("suggest-automatic", b, null));
        ChartContextTest.Prepared a = prepare("maps_su_a");
        SafePoints.Hold held = SafePoints.hold("suggest.tier1", b.structure.getName());
        Future<String> other;
        try {
            other = OTHER.submit(() -> runOther("suggest-automatic", b, null));
            assertTrue("B's Suggest ended its step on the maps", held.awaitReached(300));
            // A alone selected again (both unselected first: the headless renderer cannot unselect one of two), then
            // A's CNMV writes the maps' keys, which B's tunnel shares
            RoundTrip.structures.clearActiveStructures();
            RoundTrip.structures.setActiveStructure(a.structure);
            ChartStopTest.settle(ChartContextTest.cnmv(a, 5f));
            ChartStopTest.waitForCharts();
        } finally {
            held.release();
            // one structure selected for the close (the headless renderer cannot unselect one of two)
            RoundTrip.structures.clearActiveStructures();
            RoundTrip.structures.setActiveStructure(a.structure);
        }
        assertEquals("B's Suggest, A's CNMV run after its step on the maps, against its run alone", alone,
                other.get(300, TimeUnit.SECONDS));
    }

    /**
     * (finding 2) B's CNMV overlay, held between its write of the maps and its items' reads while A's CNMV takes its
     * step, holds the maps from its clear to its last read: its items, and A's chart, equal their runs alone.
     */
    @Test
    public void jOverlayHoldsTheMapsFromItsClearToItsLastRead() throws Exception {
        only("ov");
        ChartContextTest.Prepared b = prepare("maps_ov_b");
        ChartStopTest.settle(ChartContextTest.cnmv(b, 5f));
        ChartStopTest.waitForCharts();
        // A prepared before B's column is selected: a change of a combination resets the CNMV column selection, which
        // the overlay's signs come from. B is then the selected structure again: the overlay rebuilds its combination
        // with the selected structure's exploration
        ChartContextTest.Prepared a = prepare("maps_ov_a");
        RoundTrip.structures.setActiveStructure(b.structure);
        columnSelected(b);
        List<String> overlayAlone = overlayRows(b);
        assertEquals("B's overlay, run twice alone, gives one result", overlayAlone, overlayRows(b));
        SafePoints.Hold overlayHeld = SafePoints.hold("overlay.maps", b.structure.getName());
        SafePoints.Hold chartHeld = SafePoints.hold("fluctuations.compute", a.structure.getName());
        Future<List<String>> other = OTHER.submit(() -> overlayRows(b));
        Promise<?> chart = null;
        List<String> overlayBeside;
        try {
            assertTrue("B's overlay wrote the maps", overlayHeld.awaitReached(300));
            chart = ChartContextTest.cnmv(a, 5f);
            // A's step has written the maps and is held inside it, or it waits for the maps' lock
            long end = System.currentTimeMillis() + 120_000;
            while (!chartHeld.awaitReached(0) && !lockWaitedFor() && System.currentTimeMillis() < end) {
                Thread.sleep(20);
            }
            overlayHeld.release();
            overlayBeside = other.get(300, TimeUnit.SECONDS);
        } finally {
            overlayHeld.release();
            chartHeld.release();
        }
        ChartStopTest.settle(chart);
        ChartStopTest.waitForCharts();
        List<String> rowsBeside = chartRows(a.structure, true);
        dropCachedCharts(a.structure);
        ChartStopTest.settle(ChartContextTest.cnmv(a, 5f));
        List<String> rowsAlone = chartRows(a.structure, true);
        List<String> failed = new ArrayList<>();
        if (!overlayAlone.equals(overlayBeside)) {
            printDifference("ovl", overlayAlone, overlayBeside);
            failed.add("B's overlay differs from its run alone (" + overlayBeside.size() + " items against "
                    + overlayAlone.size() + ")");
        }
        if (rowsAlone.isEmpty() || !rowsAlone.equals(rowsBeside)) {
            printDifference("ov", rowsAlone, rowsBeside);
            failed.add("A's CNMV differs from its run alone (" + rowsBeside.size() + " rows against " + rowsAlone.size() + ")");
        }
        assertEquals("the overlay beside a CNMV", new ArrayList<String>(), failed);
    }

    /**
     * (finding 2) A click on a sphere, on the screen thread, while A's CNMV holds the maps inside its step: it does not
     * wait, and selects nothing from the maps in use; once they are free, the same click selects the sphere's residues.
     */
    @Test
    public void kAClickOnASphereNeitherWaitsNorReadsTheMapsInUse() throws Exception {
        only("cl");
        ChartContextTest.Prepared a = prepare("maps_cl_a");
        RoundTrip.structures.setActiveStructure(a.structure);
        NetworkFixture.nma.setPreviousStructure(a.structure);
        Double sphereId = 5d;
        NetworkFixture.nma.getActiveSphereIds().add(sphereId);
        SafePoints.Hold held = SafePoints.hold("fluctuations.compute", a.structure.getName());
        Promise<?> chart = null;
        boolean answered;
        int during;
        try {
            chart = ChartContextTest.cnmv(a, 5f);
            assertTrue("A's CNMV is inside its step on the maps", held.awaitReached(300));
            int before = ChartStopTest.lines("[SPHERE_RESIDUES]", null);
            answered = click(sphereId, 10);
            during = ChartStopTest.lines("[SPHERE_RESIDUES]", null) - before;
        } finally {
            held.release();
        }
        ChartStopTest.settle(chart);
        ChartStopTest.waitForCharts();
        int before = ChartStopTest.lines("[SPHERE_RESIDUES]", null);
        boolean answeredFree = click(sphereId, 60);
        int after = ChartStopTest.lines("[SPHERE_RESIDUES]", null) - before;
        NetworkFixture.nma.getActiveSphereIds().remove(sphereId);
        List<String> failed = new ArrayList<>();
        if (!answered) {
            failed.add("the click waited for A's step on the maps (over 10 s)");
        }
        if (during != 0) {
            failed.add("the click selected residues " + during + " time(s) from the maps A's step was using");
        }
        if (!answeredFree || after != 1) {
            failed.add("the click on free maps selected residues " + after + " time(s), not once");
        }
        assertEquals("a click on a sphere beside a CNMV step", new ArrayList<String>(), failed);
    }

    /**
     * (finding 5) Frames of B's trajectory, on the screen thread, while A's SNMV waits for its structure's masses: the
     * wait comes before A's step takes the maps, so the frames do not wait for it.
     */
    @Test
    public void lFramesOnTheScreenThreadDoNotWaitForAChartsMassWait() throws Exception {
        only("fm");
        ChartContextTest.Prepared b = prepare("maps_fm_b");
        ModeTrajectory t = (ModeTrajectory) setUp("frames", b);
        ChartContextTest.Prepared a = prepare("maps_fm_a");
        RoundTrip.structures.setActiveStructure(a.structure);
        SafePoints.Hold held = SafePoints.hold("masses.wait", a.structure.getName());
        CountDownLatch done = new CountDownLatch(1);
        Promise<?> chart = null;
        boolean answered;
        try {
            chart = ChartContextTest.snmv(a, 5f);
            assertTrue("A's SNMV waits for its masses", held.awaitReached(300));
            SwingUtilities.invokeLater(() -> {
                try {
                    NetworkFixture.nma.fixTunnelSnapshotOnTrajectory(t, b.structure, false);
                } finally {
                    done.countDown();
                }
            });
            answered = done.await(60, TimeUnit.SECONDS);
        } finally {
            held.release();
        }
        assertTrue("the frames ran once A's chart went on", done.await(300, TimeUnit.SECONDS));
        ChartStopTest.settle(chart);
        ChartStopTest.waitForCharts();
        assertTrue("the screen thread's frames waited for A's SNMV's wait for its masses (over 60 s)", answered);
    }

    /** Runs the test only when MAPS_ONLY is unset or names its tag (a comma-separated list). */
    private static void only(String tag) {
        String only = System.getenv("MAPS_ONLY");
        org.junit.Assume.assumeTrue("MAPS_ONLY=" + only, only == null || only.isEmpty() || Arrays.asList(only.split(",")).contains(tag));
    }

    /** The click on the sphere, on the screen thread; true when it ended within the wait. */
    private static boolean click(Double sphereId, long seconds) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        SwingUtilities.invokeLater(() -> {
            try {
                NetworkFixture.nma.selectActiveSphereResidues(sphereId);
            } finally {
                done.countDown();
            }
        });
        return done.await(seconds, TimeUnit.SECONDS);
    }

    /** B's CNMV overlay's items as rows, computed as its thread computes them: sphere index, then R, D, O, OTotal and
     * F, as bits. */
    @SuppressWarnings("unchecked")
    private static List<String> overlayRows(ChartContextTest.Prepared b) throws Exception {
        Method m = cz.caver.nma.NMAController.class.getDeclaredMethod("computeComboOverlaySync", Structure.class, Tunnel.class);
        m.setAccessible(true);
        Map<Integer, NMADataItem> items = (Map<Integer, NMADataItem>) m.invoke(NetworkFixture.nma, b.structure, b.tunnel);
        assertTrue("B's overlay", items != null && !items.isEmpty());
        List<String> rows = new ArrayList<>();
        for (Map.Entry<Integer, NMADataItem> e : new java.util.TreeMap<>(items).entrySet()) {
            NMADataItem i = e.getValue();
            StringBuilder r = new StringBuilder().append(e.getKey());
            for (double v : new double[]{i.getSphereRadius(), i.getSphereRadiusChange(), i.getSphereOverlap(),
                i.getSphereOverlapTotal(), i.getSphereFluctuation()}) {
                r.append('|').append(Long.toHexString(Double.doubleToLongBits(v)));
            }
            rows.add(r.toString());
        }
        return rows;
    }

    /** The chart of A held inside its maps step while the other path runs on B; both results against their runs alone. */
    private void beside(boolean combined, String path) throws Exception {
        String tag = (combined ? "c" : "s") + path.substring(0, 2);
        only(tag);
        ChartContextTest.Prepared b = prepare("maps_" + tag + "_b");
        Object state = setUp(path, b);
        String otherAlone = runOther(path, b, state);
        assertEquals("the other path, run twice alone, gives one result", otherAlone, runOther(path, b, state));
        ChartContextTest.Prepared a = prepare("maps_" + tag + "_a");
        RoundTrip.structures.setActiveStructure(a.structure);
        SafePoints.Hold held = SafePoints.hold("fluctuations.compute", a.structure.getName());
        Promise<?> chart;
        Future<String> other;
        try {
            chart = combined ? ChartContextTest.cnmv(a, 5f) : ChartContextTest.snmv(a, 5f);
            assertTrue("A's chart reached its first fluctuation computation", held.awaitReached(300));
            other = OTHER.submit(() -> runOther(path, b, state));
            // the other path has ended, or it waits for the maps' lock while A's step holds it
            long end = System.currentTimeMillis() + 120_000;
            while (!other.isDone() && !lockWaitedFor() && System.currentTimeMillis() < end) {
                Thread.sleep(20);
            }
            if (path.equals("suggest")) {
                // B was selected with A for its Suggest's start; A alone is selected again before A's chart goes on,
                // since an SNMV shows and caches only the selected structure's chart. Both are unselected at once
                // first: the headless renderer cannot unselect one of two. B's Suggest stores its result unselected
                RoundTrip.structures.clearActiveStructures();
                RoundTrip.structures.setActiveStructure(a.structure);
            }
        } finally {
            held.release();
        }
        RoundTrip.structures.setActiveStructure(a.structure);
        ChartStopTest.settle(chart);
        String otherBeside = other.get(300, TimeUnit.SECONDS);
        ChartStopTest.waitForCharts();
        List<String> rowsBeside = chartRows(a.structure, combined);
        IDataset<?> besideChart = cached(a.structure, combined);
        // A's same request alone, on A itself, its chart dropped from the cache first: the same mode objects, so the
        // CNMV sums each column's modes in the same order (its HashMap order follows the modes' internal ids, which
        // differ from one structure to another: two structures' charts can differ in their last bits)
        dropCachedCharts(a.structure);
        ChartStopTest.settle(combined ? ChartContextTest.cnmv(a, 5f) : ChartContextTest.snmv(a, 5f));
        IDataset<?> aloneChart = cached(a.structure, combined);
        assertTrue("A's request alone computed its own chart", aloneChart != null && aloneChart != besideChart
                && !aloneChart.getDataItems().isEmpty());
        List<String> rowsAlone = chartRows(a.structure, combined);
        String chartBeside = rowsBeside.size() + " " + digest(String.join("\n", rowsBeside));
        String chartAlone = rowsAlone.size() + " " + digest(String.join("\n", rowsAlone));
        List<String> failed = new ArrayList<>();
        if (!chartAlone.equals(chartBeside)) {
            printDifference(tag, rowsAlone, rowsBeside);
            failed.add("A's " + (combined ? "CNMV" : "SNMV") + " differs from the same request alone (" + chartBeside
                    + " against " + chartAlone + ")");
        }
        if (!otherAlone.equals(otherBeside)) {
            failed.add("B's " + path + " differs from its run alone (" + otherBeside + " against " + otherAlone + ")");
        }
        assertEquals(path + " beside the " + (combined ? "CNMV" : "SNMV"), new ArrayList<String>(), failed);
    }

    // ---------------------------------------------------------------- the other paths

    /** What the path needs on B before it runs: the conformer trajectory for the frames and the ranking. */
    private static Object setUp(String path, ChartContextTest.Prepared b) throws Exception {
        if (path.equals("frames") || path.equals("ranking")) {
            ModeTrajectory t = trajectory(b);
            if (path.equals("frames")) {
                // B's CNMV conformer trajectory, alone, to its end: its tunnel frames are then rebuilt by each run
                RoundTrip.structures.setActiveStructure(b.structure);
                columnSelected(b);
                int ends = ChartStopTest.lines("Chart-based computation runnable finished", null);
                assertNotNull("B's conformer trajectory started", NetworkFixture.nma.computeCombineTrajFromChart());
                long end = System.currentTimeMillis() + 300_000;
                while (ChartStopTest.lines("Chart-based computation runnable finished", null) <= ends
                        && System.currentTimeMillis() < end) {
                    Thread.sleep(20);
                }
                ChartStopTest.waitForCharts();
            }
            return t;
        }
        return null;
    }

    /** One run of the path on B; its result as text, bit for bit. */
    private static String runOther(String path, ChartContextTest.Prepared b, Object state) throws Exception {
        switch (path) {
            case "frames":
                NetworkFixture.nma.fixTunnelSnapshotOnTrajectory((ModeTrajectory) state, b.structure, false);
                return snapshots(b.tunnel);
            case "ranking": {
                Class<?> batch = Class.forName("cz.caver.nma.batch.SignScanBatch");
                Class<?> runClass = Class.forName("cz.caver.nma.batch.SignScanBatch$RankingRun");
                Constructor<?> newRun = runClass.getDeclaredConstructor();
                newRun.setAccessible(true);
                Method rank = LocaleWritersTest.declared(batch, "computeGateRanking");
                rank.invoke(null, NetworkFixture.nma, b.structure, b.tunnel, NetworkFixture.nma.getActiveCombinationByStruct(b.structure),
                        null, newRun.newInstance());
                return table(NetworkFixture.nma.getGateScanTableByStruct(b.structure));
            }
            case "clear":
                NetworkFixture.nma.clearSphereComputationMaps();
                return "cleared";
            case "suggest":
            case "suggest-automatic": {
                // the Suggest runs on a selected structure: beside A's chart, B is selected with A, as a user would
                if (!RoundTrip.structures.getActiveStructures().contains(b.structure)) {
                    RoundTrip.structures.addActiveStructure(b.structure);
                }
                NetworkFixture.nma.setAmplitude2SliderValue(5f);
                NetworkFixture.nma.setModeSliderValue(ChartStopTest.MODE_RANGE);
                NetworkFixture.nma.testModeExploration(b.structure, false);
                // the button's default (full side chains), or the settings' Automatic (tiered) choice
                Promise<Void> p = path.equals("suggest")
                        ? NetworkFixture.nma.suggestCompositionChartTunnelSecure(b.result, b.tunnel)
                        : NetworkFixture.nma.suggestCompositionChartTunnelSecure(b.result, b.tunnel,
                                new cz.caver.nma.computation.SuggestionSettings.Builder()
                                        .algorithmMode(cz.caver.nma.computation.SuggestionSettings.AlgorithmMode.AUTOMATIC).build());
                p.get(300, TimeUnit.SECONDS);
                SuggestionResult r = NetworkFixture.nma.getSuggestionResult(b.structure);
                assertNotNull("B's Suggest result", r);
                StringBuilder s = new StringBuilder();
                for (Map.Entry<NMA, Double> e : r.getRankedModesAsLinkedHashMap().entrySet()) {
                    s.append(e.getKey().getNumber()).append('=').append(Long.toHexString(Double.doubleToLongBits(e.getValue()))).append(' ');
                }
                return digest(s.toString());
            }
            default:
                throw new IllegalArgumentException(path);
        }
    }

    /** True when a thread waits for the shared sphere maps' lock. */
    private static boolean lockWaitedFor() throws Exception {
        Field f = cz.caver.nma.NMAController.class.getDeclaredField("sphereMapsLock");
        f.setAccessible(true);
        return ((ReentrantLock) f.get(NetworkFixture.nma)).hasQueuedThreads();
    }

    // ---------------------------------------------------------------- results as text

    /** The structure's cached chart, every value of every item (mode or column, sphere, R, D, O, its total, F). */
    static String chart(Structure s, boolean combined) throws Exception {
        List<String> rows = chartRows(s, combined);
        return rows.size() + " " + digest(String.join("\n", rows));
    }

    /** The structure's cached chart (CNMV at amplitude 5, or its SNMV), or null. */
    private static IDataset<?> cached(Structure s, boolean combined) throws Exception {
        return combined ? ChartContextTest.cachedAt(s, 5f) : snmvCached(s);
    }

    /** The structure's cached SNMV and CNMV charts removed, so that a request computes its chart again. */
    @SuppressWarnings("unchecked")
    private static void dropCachedCharts(Structure s) throws Exception {
        Field f = cz.caver.nma.NMAController.class.getDeclaredField("chartCacheManager");
        f.setAccessible(true);
        Object m = f.get(NetworkFixture.nma);
        for (String name : new String[]{"getSnmvDatasetsMap", "getCnmvDatasetsMap"}) {
            Method get = m.getClass().getDeclaredMethod(name);
            get.setAccessible(true);
            ((Map<cz.caver.nma.model.TunnelChartResult, ?>) get.invoke(m)).keySet().removeIf(k -> s.equals(k.getStructure()));
        }
    }

    /** The rows that differ between the run alone and beside, at most 40. */
    private static void printDifference(String tag, List<String> alone, List<String> beside) {
        java.util.Set<String> a = new java.util.TreeSet<>(alone);
        java.util.Set<String> b = new java.util.TreeSet<>(beside);
        List<String> onlyAlone = new ArrayList<>(a);
        onlyAlone.removeAll(b);
        List<String> onlyBeside = new ArrayList<>(b);
        onlyBeside.removeAll(a);
        System.out.println("MAPS_DIFF " + tag + " rows alone " + alone.size() + ", beside " + beside.size()
                + ", only alone " + onlyAlone.size() + ", only beside " + onlyBeside.size());
        for (int i = 0; i < Math.min(40, Math.max(onlyAlone.size(), onlyBeside.size())); i++) {
            System.out.println("MAPS_DIFF " + tag + " alone  " + (i < onlyAlone.size() ? onlyAlone.get(i) : "-"));
            System.out.println("MAPS_DIFF " + tag + " beside " + (i < onlyBeside.size() ? onlyBeside.get(i) : "-"));
        }
    }

    /** The chart's items as rows, sorted: mode or column signs, sphere, then R, D, O, OTotal and F, as bits. */
    static List<String> chartRows(Structure s, boolean combined) throws Exception {
        IDataset<?> d = combined ? ChartContextTest.cachedAt(s, 5f) : snmvCached(s);
        List<String> rows = new ArrayList<>();
        if (d != null) {
            for (Object o : d.getDataItems()) {
                NMADataItem i = (NMADataItem) o;
                StringBuilder r = new StringBuilder();
                r.append(i.getMode() == null ? -1 : i.getMode().getNumber()).append('|');
                if (i.getModeCombination() != null) {
                    for (Float p : i.getModeCombination().getPhases()) {
                        r.append(p > 0 ? '+' : '-');
                    }
                    r.append('|');
                }
                r.append(Integer.toHexString(Float.floatToIntBits(i.getSphere().x))).append(',')
                        .append(Integer.toHexString(Float.floatToIntBits(i.getSphere().y))).append(',')
                        .append(Integer.toHexString(Float.floatToIntBits(i.getSphere().z))).append(',')
                        .append(Integer.toHexString(Float.floatToIntBits(i.getSphere().w)));
                for (double v : new double[]{i.getSphereRadius(), i.getSphereRadiusChange(), i.getSphereOverlap(),
                    i.getSphereOverlapTotal(), i.getSphereFluctuation()}) {
                    r.append('|').append(Long.toHexString(Double.doubleToLongBits(v)));
                }
                rows.add(r.toString());
            }
        }
        Collections.sort(rows);
        return rows;
    }

    @SuppressWarnings("unchecked")
    private static IDataset<?> snmvCached(Structure s) throws Exception {
        Field f = cz.caver.nma.NMAController.class.getDeclaredField("chartCacheManager");
        f.setAccessible(true);
        Object m = f.get(NetworkFixture.nma);
        Method get = m.getClass().getDeclaredMethod("getSnmvDatasetsMap");
        get.setAccessible(true);
        for (Map.Entry<cz.caver.nma.model.TunnelChartResult, ? extends IDataset<?>> e
                : ((Map<cz.caver.nma.model.TunnelChartResult, ? extends IDataset<?>>) get.invoke(m)).entrySet()) {
            if (s.equals(e.getKey().getStructure()) && e.getValue() != null && !e.getValue().getDataItems().isEmpty()) {
                return e.getValue();
            }
        }
        return null;
    }

    /** The tunnel's snapshots by id, every sphere's bits. */
    private static String snapshots(Tunnel t) {
        List<String> rows = new ArrayList<>();
        for (TunnelSnapshot s : t.getTunnelSnapshots()) {
            StringBuilder r = new StringBuilder().append(s.getSnapshotId()).append(':');
            for (javax.vecmath.Vector4f v : s.getSpheres()) {
                r.append(Integer.toHexString(Float.floatToIntBits(v.x))).append(',').append(Integer.toHexString(Float.floatToIntBits(v.y)))
                        .append(',').append(Integer.toHexString(Float.floatToIntBits(v.z))).append(',')
                        .append(Integer.toHexString(Float.floatToIntBits(v.w))).append(' ');
            }
            rows.add(r.toString());
        }
        Collections.sort(rows);
        return rows.size() + " snapshots " + digest(String.join("\n", rows));
    }

    /** The gate table's rows, every field. */
    private static String table(GateScanTable table) throws Exception {
        if (table == null) {
            return "no table";
        }
        List<String> rows = new ArrayList<>();
        for (Object row : table.getRows()) {
            StringBuilder r = new StringBuilder();
            for (Field f : row.getClass().getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers())) {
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
        return rows.size() + " rows " + digest(String.join("\n", rows));
    }

    private static String digest(String text) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder h = new StringBuilder();
            for (int i = 0; i < 8; i++) {
                h.append(String.format("%02x", d[i]));
            }
            return h.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    // ---------------------------------------------------------------- the fixture

    private ChartContextTest.Prepared prepare(String name) throws Exception {
        return new ChartContextTest().prepare(name);
    }

    /** The mode panel's trajectory set of the structure, as ChartStopTest prepares it. */
    private static ModeTrajectory trajectory(ChartContextTest.Prepared p) {
        List<String> names = NetworkFixture.chosenChains(p.structure);
        List<Chain> chains = p.structure.getChains().stream().filter(c -> names.contains(c.getIdentifier()))
                .collect(Collectors.toList());
        ModeTrajectory t = new ModeTrajectory.Builder(p.structure, null).chains(chains).amplitude(5f).build();
        NetworkFixture.nma.addActiveModeTrajectorySet(p.structure, t);
        return t;
    }

    /** A CNMV column of the structure's combination selected (alternate signs). */
    private static void columnSelected(ChartContextTest.Prepared p) {
        NMACombination combination = NetworkFixture.nma.getActiveCombinationByStruct(p.structure);
        NMACombination column = new NMACombination(-1, p.structure, new LinkedHashSet<>(combination.getNmaSet()),
                java.awt.Color.GRAY);
        List<Float> phases = new ArrayList<>();
        for (int k = 0; k < combination.getNmaSet().size(); k++) {
            phases.add(k % 2 == 0 ? 1f : -1f);
        }
        column.setPhases(phases);
        NetworkFixture.nma.setActiveCnmvPhaseSelection(column);
    }

}
