package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.SuggestionComputationManager;
import cz.caver.nma.SuggestionResult;
import cz.caver.nma.computation.SafePoints;
import cz.caver.nma.computation.SphereRange;
import cz.caver.nma.computation.SphereRangeRefusedException;
import cz.caver.nma.computation.SuggestionSettings;
import cz.caver.nma.model.NMA;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector4f;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * The Suggest over a range of spheres, by the controller, on the case-study structure and tunnel (56 spheres), in the
 * C-alpha tier (quick): the whole tunnel given as a range ranks bit for bit as the default; a range's score is the mean
 * of its spheres' own scores; a range that does not fit the tunnel, holds no wall atom or meets a sphere repeated
 * outside it is refused with a message and nothing is stored; a range ranking is kept beside the whole tunnel's, each
 * under its own key, and the tunnel's lookups serve the one last computed, with its range; a stopped range run stores
 * nothing; no refused range reaches the platform's task runner or a SEVERE record. The Full side-chain and Automatic
 * paths are in {@link SuggestSphereRangeFullTest} (fast tier).
 */
public class SuggestSphereRangeTest {

    static final SuggestionSettings CALPHA = SuggestionSettings.calphaOnly();

    /** Every record at SEVERE or above, from any logger, while this class runs (apply 212). */
    static final List<LogRecord> SEVERE = new CopyOnWriteArrayList<>();
    static final Handler SEVERE_RECORDS = new Handler() {
        @Override
        public void publish(LogRecord r) {
            if (r.getLevel().intValue() >= Level.SEVERE.intValue()) {
                SEVERE.add(r);
            }
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    };

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        Logger.getLogger("").addHandler(SEVERE_RECORDS);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        Logger.getLogger("").removeHandler(SEVERE_RECORDS);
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

    @Test
    public void theWholeTunnelAsARangeRanksAsTheDefaultInTheCalphaTier() throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest().prepare("range_whole");
        SuggestionResult whole = suggest(p, CALPHA);
        int n = spheres(p.tunnel);
        assertEquals("the case study's tunnel", 56, n);
        SuggestionResult asRange = suggest(p, with(CALPHA, SphereRange.of(0, n - 1)));
        assertBitForBit(whole, asRange);
    }

    @Test
    public void aRangesScoreIsTheMeanOfItsSpheresScoresInTheCalphaTier() throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest().prepare("range_mean");
        SuggestionResult range = suggest(p, with(CALPHA, SphereRange.of(40, 44)));
        assertMeanOfSpheres(p, CALPHA, range, 40, 44);
        SuggestionResult whole = suggest(p, CALPHA);
        assertTrue("a range changes the scores", differs(whole, range));
    }

    @Test
    public void aRangeThatDoesNotFitTheTunnelIsRefusedAndNothingIsStored() throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest().prepare("range_refused");
        SuggestionResult whole = suggest(p, CALPHA);
        String message = refused(p, with(CALPHA, SphereRange.of(50, 56)));
        assertTrue(message, message.contains("spheres 50 to 56") && message.contains("0 to 55"));
        assertSame("the tunnel still shows the whole tunnel's", whole, NetworkFixture.nma.getSuggestionResult(p.structure, p.tunnel.getInternalId()));
        assertNull(kept(p.structure, p.tunnel.getInternalId(), SphereRange.of(50, 56)));
        assertTrue("logged", RoundTrip.logged("spheres 50 to 56 do not fit tunnel"));
    }

    @Test
    public void aRangeWithNoWallAtomIsRefusedNotRankedAtZero() throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest().prepare("range_empty");
        Tunnel far = withFarSpheres(p, "tun_range_far");
        String message = refused(p, with(CALPHA, SphereRange.of(56, 58)));
        assertTrue(message, message.contains("spheres 56 to 58") && message.contains("no wall atom"));
        assertNull(NetworkFixture.nma.getSuggestionResult(p.structure, far.getInternalId()));
    }

    @Test
    public void aSphereRepeatedOutsideTheRangeIsRefused() throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest().prepare("range_repeat");
        Tunnel repeated = withRepeatedSphere(p, "tun_range_repeat");
        String message = refused(p, with(CALPHA, SphereRange.of(40, 55)));
        assertTrue(message, message.contains("50") && message.contains("56") && message.contains("same sphere"));
        assertNull(NetworkFixture.nma.getSuggestionResult(p.structure, repeated.getInternalId()));
    }

    @Test
    public void aRangeRankingIsKeptBesideTheWholeTunnelsAndTheLookupsServeTheShownOne() throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest().prepare("range_keys");
        int t = p.tunnel.getInternalId();
        SuggestionResult whole = suggest(p, CALPHA);
        assertNull("the whole tunnel's carries no range", whole.getSphereRange());
        SphereRange outer = SphereRange.of(38, 55);
        SuggestionResult range = suggest(p, with(CALPHA, outer));
        assertEquals(outer, range.getSphereRange());
        // the tunnel's lookups: the range ranking, with its range
        assertSame(range, NetworkFixture.nma.getSuggestionResult(p.structure, t));
        assertSame(range, NetworkFixture.nma.getSuggestionResult(p.structure));
        assertSame(range, NetworkFixture.nma.getSuggestionResultForActiveTunnel(p.structure));
        assertEquals(range.getRankedModesAsLinkedHashMap(), NetworkFixture.nma.getRankingForShownSnmvChart(p.structure));
        assertEquals(range.getRankedModesAsLinkedHashMap(), NetworkFixture.nma.getReturnSortedMapByStruct(p.structure));
        assertEquals(outer, NetworkFixture.nma.getRankingRangeForShownSnmvChart(p.structure));
        // each key its own
        assertSame("the whole tunnel's kept, the same object", whole, kept(p.structure, t, null));
        assertSame(range, kept(p.structure, t, outer));
        assertNull(kept(p.structure, t, SphereRange.of(45, 55)));
        // the whole tunnel again: shown, and the range ranking kept
        SuggestionResult wholeAgain = suggest(p, CALPHA);
        assertSame(wholeAgain, NetworkFixture.nma.getSuggestionResult(p.structure, t));
        assertNull(NetworkFixture.nma.getRankingRangeForShownSnmvChart(p.structure));
        assertSame(range, kept(p.structure, t, outer));
        // a tunnel cleared: both go
        NetworkFixture.nma.clearSuggestionResult(p.structure, t);
        assertNull(kept(p.structure, t, null));
        assertNull(kept(p.structure, t, outer));
        assertNull(NetworkFixture.nma.getSuggestionResult(p.structure, t));
    }

    @Test
    public void aStoppedRangeRunStoresNothingUnderEitherKey() throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest().prepare("range_stop");
        int t = p.tunnel.getInternalId();
        SuggestionResult whole = suggest(p, CALPHA);
        // Automatic passes a safe point after its step on the maps: held there, stopped, released
        SuggestionSettings automatic = new SuggestionSettings.Builder()
                .algorithmMode(SuggestionSettings.AlgorithmMode.AUTOMATIC).sphereRange(SphereRange.of(38, 55)).build();
        SafePoints.Hold hold = SafePoints.hold("suggest.tier1", p.structure.getName());
        prime(p);
        net.tascalate.concurrent.Promise<Void> run = NetworkFixture.nma.suggestCompositionChartTunnelSecure(p.result, p.tunnel, automatic);
        assertTrue("the run reached its safe point", hold.awaitReached(120));
        NetworkFixture.nma.cancelSuggestionComputation(p.structure, SuggestionComputationManager.ComputationType.COMPOSITION_SUGGESTION);
        hold.release();
        try {
            run.get(120, TimeUnit.SECONDS);
        } catch (ExecutionException | java.util.concurrent.CancellationException stopped) {
            // a stop may end it either way
        }
        drain();
        assertNull("nothing under the range", kept(p.structure, t, SphereRange.of(38, 55)));
        assertSame("the whole tunnel's kept and still shown", whole, NetworkFixture.nma.getSuggestionResult(p.structure, t));
        assertSame(whole, kept(p.structure, t, null));
    }

    /**
     * (S5, F3) A range refused inside the run, the tunnel's reference snapshot shortened while the run waits before the
     * shared maps, leaves the shared sphere-atom map as the run before it left it: the run's fit check comes before its
     * first clear of the maps.
     */
    @Test
    public void aRangeRefusedInTheRunLeavesTheSphereMapsAsTheyWere() throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest().prepare("range_maps");
        suggest(p, CALPHA);
        int before = NetworkFixture.nma.getSphereAtomMap().size();
        assertTrue("the whole tunnel's run left its sphere map", before > 0);
        String message = refusedInTheRun(p);
        assertTrue("refused: " + message, message != null && message.contains("do not fit"));
        assertEquals("the shared sphere map as the run before left it", before, NetworkFixture.nma.getSphereAtomMap().size());
    }

    /**
     * (apply 212) No refused range reaches the platform's task runner or a SEVERE record. The task runner logs "The
     * asynchronous task failed" at SEVERE for a run that throws; a refusal is never thrown out of the run. Four of the
     * controller's refusals, in the C-alpha tier: before the run (a range beyond the tunnel), and inside it (the
     * reference snapshot shortened while the run waits before the shared maps; a sphere repeated outside the range; no
     * wall atom). Each fails the request with its message, logged once at WARN; meanwhile no record at SEVERE or above,
     * by any logger, and no ERROR line in the application's log over each refusal's own span. Not reached here: the refusal of a range whose tier
     * finds nothing to rank, and the Full side-chain and Automatic tiers; inside the run every refusal goes through the
     * same one catch.
     */
    @Test
    public void noRefusedRangeReachesTheTaskRunnerOrASevereRecord() throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest().prepare("range_severe");
        suggest(p, CALPHA);
        settle();
        int severeFrom = SEVERE.size();
        int logFrom = RoundTrip.log.lines.size();
        List<String> messages = new ArrayList<>();
        // the application's ERROR lines are read over each refusal's own span: making a new tunnel active logs one in
        // this harness (its renderer stand-in), which is not a refusal's
        List<String> errors = new ArrayList<>();
        int span = RoundTrip.log.lines.size();
        messages.add(refused(p, with(CALPHA, SphereRange.of(50, 56))));
        settle();
        errors.addAll(errorLinesSince(span));
        span = RoundTrip.log.lines.size();
        messages.add(refusedInTheRun(p));
        settle();
        errors.addAll(errorLinesSince(span));
        withRepeatedSphere(p, "tun_severe_repeat");
        settle();
        span = RoundTrip.log.lines.size();
        messages.add(refused(p, with(CALPHA, SphereRange.of(40, 55))));
        settle();
        errors.addAll(errorLinesSince(span));
        withFarSpheres(p, "tun_severe_far");
        settle();
        span = RoundTrip.log.lines.size();
        messages.add(refused(p, with(CALPHA, SphereRange.of(56, 58))));
        settle();
        errors.addAll(errorLinesSince(span));
        List<String> severe = new ArrayList<>();
        for (LogRecord r : SEVERE.subList(severeFrom, SEVERE.size())) {
            severe.add(r.getLoggerName() + ": " + r.getMessage() + (r.getThrown() == null ? "" : ": " + r.getThrown()));
        }
        assertEquals("records at SEVERE or above while ranges were refused", new ArrayList<String>(), severe);
        assertEquals("the application's ERROR lines while ranges were refused", new ArrayList<String>(), errors);
        List<String> notOnce = new ArrayList<>();
        for (String message : messages) {
            List<String> lines = new ArrayList<>();
            for (String line : RoundTrip.log.lines.subList(logFrom, RoundTrip.log.lines.size())) {
                if (line.contains(message)) {
                    lines.add(line);
                }
            }
            if (lines.size() != 1 || !lines.get(0).startsWith("WARN|")) {
                notOnce.add(message + ": " + lines);
            }
        }
        assertEquals("each refusal logged once, at WARN", new ArrayList<String>(), notOnce);
    }

    // ---------------------------------------------------------------- the fixture

    /** The application's ERROR lines logged since that line. */
    static List<String> errorLinesSince(int from) {
        List<String> errors = new ArrayList<>();
        for (String line : RoundTrip.log.lines.subList(from, RoundTrip.log.lines.size())) {
            if (line.startsWith("ERROR|")) {
                errors.add(line);
            }
        }
        return errors;
    }

    /** The tunnel's ranking over that range (null: the whole tunnel) as the controller's store keeps it, or null. */
    static SuggestionResult kept(Structure s, int tunnelId, SphereRange range) throws Exception {
        java.lang.reflect.Field f = cz.caver.nma.NMAController.class.getDeclaredField("suggestionResults");
        f.setAccessible(true);
        Object store = f.get(NetworkFixture.nma);
        java.lang.reflect.Method get = store.getClass().getDeclaredMethod("get", Structure.class, int.class, SphereRange.class);
        get.setAccessible(true);
        return (SuggestionResult) get.invoke(store, s, tunnelId, range);
    }

    /**
     * A range refused inside the run: spheres 50 to 55, the tunnel's reference snapshot shortened to 50 spheres while the
     * run waits at its safe point before the shared maps, given back after. @return the refusal's message
     */
    static String refusedInTheRun(ChartContextTest.Prepared p) throws Exception {
        List<Vector4f> spheres = p.tunnel.getTunnelSnapshotById(0).getSpheres();
        SafePoints.Hold hold = SafePoints.hold("suggest.maps", p.structure.getName());
        prime(p);
        net.tascalate.concurrent.Promise<Void> run = NetworkFixture.nma.suggestCompositionChartTunnelSecure(p.result, p.tunnel,
                with(CALPHA, SphereRange.of(50, 55)));
        assertTrue("the run reached its safe point", hold.awaitReached(120));
        List<Vector4f> cut = new ArrayList<>(spheres.subList(50, spheres.size()));
        spheres.subList(50, spheres.size()).clear();
        String message = null;
        try {
            hold.release();
            run.get(120, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            SphereRangeRefusedException r = SphereRangeRefusedException.in(e);
            message = r == null ? String.valueOf(e) : r.getMessage();
        } finally {
            spheres.addAll(cut);
        }
        drain();
        return message;
    }

    /**
     * A second tunnel, made active: the case study's spheres and three after them, 25 to 31 A beyond the mouth along
     * the tunnel's own direction (near enough that the sphere-atom grid stays small; far from every atom).
     */
    static Tunnel withFarSpheres(ChartContextTest.Prepared p, String name) throws Exception {
        List<Vector4f> spheres = new ArrayList<>();
        for (Vector4f v : p.tunnel.getTunnelSnapshotById(0).getSpheres()) {
            spheres.add(new Vector4f(v));
        }
        Vector4f mouth = spheres.get(55);
        Vector4f inner = spheres.get(45);
        float dx = mouth.x - inner.x, dy = mouth.y - inner.y, dz = mouth.z - inner.z;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        for (int i = 0; i < 3; i++) {
            float d = 25f + 3f * i;
            spheres.add(new Vector4f(mouth.x + dx / len * d, mouth.y + dy / len * d, mouth.z + dz / len * d, 1.0f));
        }
        return withTunnel(p, name, spheres);
    }

    /** A second tunnel, made active: the case study's spheres and sphere 50 again after them, as sphere 56. */
    static Tunnel withRepeatedSphere(ChartContextTest.Prepared p, String name) throws Exception {
        List<Vector4f> spheres = new ArrayList<>();
        for (Vector4f v : p.tunnel.getTunnelSnapshotById(0).getSpheres()) {
            spheres.add(new Vector4f(v));
        }
        spheres.add(new Vector4f(spheres.get(50)));
        return withTunnel(p, name, spheres);
    }

    /** The platform's task runner reports a failed run from the screen thread: three drained turns of it. */
    static void settle() throws Exception {
        for (int i = 0; i < 3; i++) {
            SwingUtilities.invokeAndWait(() -> {
            });
            Thread.sleep(300);
        }
    }

    static SuggestionSettings with(SuggestionSettings base, SphereRange range) {
        return new SuggestionSettings.Builder().algorithmMode(base.getAlgorithmMode()).sphereRange(range).build();
    }

    /** The Suggest's inputs as the window gives them: amplitude 5, the chart's mode range, a fresh exploration. */
    static void prime(ChartContextTest.Prepared p) {
        NetworkFixture.nma.setAmplitude2SliderValue(5f);
        NetworkFixture.nma.setModeSliderValue(ChartStopTest.MODE_RANGE);
        NetworkFixture.nma.testModeExploration(p.structure, false);
    }

    /** One Suggest on the prepared structure's active tunnel; its result, newer than the call. */
    static SuggestionResult suggest(ChartContextTest.Prepared p, SuggestionSettings settings) throws Exception {
        prime(p);
        long t0 = System.currentTimeMillis();
        NetworkFixture.nma.suggestCompositionChartTunnelSecure(p.result, NetworkFixture.nma.getActiveTunnelByStruct(p.structure),
                settings).get(600, TimeUnit.SECONDS);
        drain();
        SuggestionResult r = NetworkFixture.nma.getSuggestionResult(p.structure);
        assertNotNull("a ranking for " + settings, r);
        assertTrue("a new ranking for " + settings, r.getComputationTimestamp() >= t0);
        assertEquals(settings.getSphereRange(), r.getSphereRange());
        return r;
    }

    /** A Suggest's ranking, or null when it is refused for want of a wall atom. */
    static SuggestionResult scoredOrRefused(ChartContextTest.Prepared p, SuggestionSettings settings) throws Exception {
        prime(p);
        long t0 = System.currentTimeMillis();
        try {
            NetworkFixture.nma.suggestCompositionChartTunnelSecure(p.result, NetworkFixture.nma.getActiveTunnelByStruct(p.structure),
                    settings).get(600, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            Throwable c = e.getCause();
            while (c != null && !(c instanceof SphereRangeRefusedException)) {
                c = c.getCause();
            }
            assertTrue("refused for want of a wall atom: " + e, c != null && c.getMessage().contains("no wall atom"));
            drain();
            return null;
        }
        drain();
        SuggestionResult r = NetworkFixture.nma.getSuggestionResult(p.structure);
        assertTrue("a new ranking for " + settings, r != null && r.getComputationTimestamp() >= t0);
        return r;
    }

    /** A Suggest that must be refused: its message. */
    static String refused(ChartContextTest.Prepared p, SuggestionSettings settings) throws Exception {
        prime(p);
        try {
            NetworkFixture.nma.suggestCompositionChartTunnelSecure(p.result, NetworkFixture.nma.getActiveTunnelByStruct(p.structure),
                    settings).get(600, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            Throwable c = e.getCause();
            while (c != null && !(c instanceof SphereRangeRefusedException)) {
                c = c.getCause();
            }
            assertNotNull("refused with a message: " + e, c);
            drain();
            return c.getMessage();
        }
        fail("not refused: " + settings);
        return null;
    }

    /** A second tunnel on the prepared structure, made active. */
    static Tunnel withTunnel(ChartContextTest.Prepared p, String name, List<Vector4f> spheres) throws Exception {
        Tunnel t = NetworkFixture.tunnel(p.structure, name, spheres);
        t.setTunnelResult(p.tunnel.getTunnelResult());
        NetworkFixture.nma.setActiveTunnel(t, true);
        drain();
        return t;
    }

    static int spheres(Tunnel t) {
        return t.getTunnelSnapshotById(0).getSpheres().size();
    }

    /** The same modes in the same order with the same scores, bit for bit. */
    static void assertBitForBit(SuggestionResult a, SuggestionResult b) {
        List<Integer> orderA = new ArrayList<>();
        List<Integer> orderB = new ArrayList<>();
        List<String> differ = new ArrayList<>();
        for (Map.Entry<NMA, Double> e : a.getRankedModes().entrySet()) {
            orderA.add(e.getKey().getNumber());
        }
        Map<Integer, Double> bScores = new LinkedHashMap<>();
        for (Map.Entry<NMA, Double> e : b.getRankedModes().entrySet()) {
            orderB.add(e.getKey().getNumber());
            bScores.put(e.getKey().getNumber(), e.getValue());
        }
        assertEquals("the order", orderA, orderB);
        for (Map.Entry<NMA, Double> e : a.getRankedModes().entrySet()) {
            Double other = bScores.get(e.getKey().getNumber());
            if (other == null || Double.doubleToRawLongBits(other) != Double.doubleToRawLongBits(e.getValue())) {
                differ.add("mode " + (e.getKey().getNumber() + 1) + ": " + e.getValue() + " and " + other);
            }
        }
        assertEquals("scores that differ", new ArrayList<String>(), differ);
    }

    /** The range's score of each mode against the mean of its spheres' own one-sphere scores (refused: no wall atom). */
    static void assertMeanOfSpheres(ChartContextTest.Prepared p, SuggestionSettings base, SuggestionResult range, int first, int last)
            throws Exception {
        List<Map<Integer, Double>> singles = new ArrayList<>();
        for (int i = first; i <= last; i++) {
            // a sphere with no wall atom is refused alone: it is a sphere the range's mean leaves out
            SuggestionResult one = scoredOrRefused(p, with(base, SphereRange.of(i, i)));
            if (one != null) {
                singles.add(scores(one));
            }
        }
        assertTrue("at least two of the range's spheres score", singles.size() >= 2);
        List<String> differ = new ArrayList<>();
        for (Map.Entry<Integer, Double> e : scores(range).entrySet()) {
            double sum = 0;
            for (Map<Integer, Double> one : singles) {
                sum += one.get(e.getKey());
            }
            double mean = sum / singles.size();
            if (Math.abs(mean - e.getValue()) > 1e-12 * Math.max(1e-6, Math.abs(mean))) {
                differ.add("mode " + (e.getKey() + 1) + ": range " + e.getValue() + ", mean of spheres " + mean);
            }
        }
        assertEquals("modes whose range score is not the mean of its spheres'", new ArrayList<String>(),
                differ.subList(0, Math.min(10, differ.size())));
    }

    static Map<Integer, Double> scores(SuggestionResult r) {
        Map<Integer, Double> m = new LinkedHashMap<>();
        for (Map.Entry<NMA, Double> e : r.getRankedModes().entrySet()) {
            m.put(e.getKey().getNumber(), e.getValue());
        }
        return m;
    }

    static boolean differs(SuggestionResult a, SuggestionResult b) {
        return !scores(a).equals(scores(b));
    }

    static void drain() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
        });
        ChartStopTest.waitForCharts();
        SwingUtilities.invokeAndWait(() -> {
        });
    }
}
