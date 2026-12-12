package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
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
import cz.caver.visualization.properties.GenericProperty;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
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
            // A's CNMV to its end: its promise, then its own cache entry. Not waitForCharts, which waits for every
            // controller task and so waited out its two minutes, twice, for B's held Suggest (B2c-4, finding E)
            ChartContextTest.cnmv(a, 5f).get(300, TimeUnit.SECONDS);
            long end = System.currentTimeMillis() + 300_000;
            while (cached(a.structure, true) == null && System.currentTimeMillis() < end) {
                Thread.sleep(20);
            }
            assertNotNull("A's CNMV is cached", cached(a.structure, true));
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

    /**
     * (B2c-3, T41, finding B) B's CNMV overlay is built with B's own exploration: with A selected, and with A and B both
     * selected, it equals B's overlay with B alone selected (it used the selected structure's exploration, or none).
     */
    @Test
    public void mOverlayUsesItsOwnStructuresExploration() throws Exception {
        only("ex");
        ChartContextTest.Prepared b = prepare("maps_ex_b");
        ChartStopTest.settle(ChartContextTest.cnmv(b, 5f));
        ChartStopTest.waitForCharts();
        // A prepared before B's column is selected (preparing A changes A's combination). A is outp moved 0.5 A along
        // x, so that A's exploration differs from B's: two copies of one file have equal atoms (by id) and positions,
        // and either exploration would give B's numbers
        ChartContextTest.Prepared a = prepareFrom("maps_ex_a", NetworkFixture.edited(NetworkFixture.outp(), "outp_shifted_x",
                lines -> lines.stream().map(l -> (l.startsWith("ATOM") || l.startsWith("HETATM")) && l.length() >= 38
                ? l.substring(0, 30) + String.format(java.util.Locale.ROOT, "%8.3f", Double.parseDouble(l.substring(30, 38).trim()) + 0.5)
                + l.substring(38) : l).collect(Collectors.toList())));
        RoundTrip.structures.setActiveStructure(b.structure);
        columnSelected(b);
        List<String> alone = overlayRows(b);
        List<String> failed = new ArrayList<>();
        RoundTrip.structures.setActiveStructure(a.structure);
        compare("with A selected", alone, overlayRowsOrNone(b), failed);
        try {
            RoundTrip.structures.addActiveStructure(b.structure);
            compare("with A and B selected", alone, overlayRowsOrNone(b), failed);
        } finally {
            // one structure selected for the close (the headless renderer cannot unselect one of two)
            RoundTrip.structures.clearActiveStructures();
            RoundTrip.structures.setActiveStructure(b.structure);
        }
        assertEquals("B's overlay against B's alone", new ArrayList<String>(), failed);
    }

    /**
     * (B2c-3, T41, finding C) A change of A's combination leaves B's selected CNMV column, and B's overlay, as they were
     * (one column selection served every structure, and any structure's combination change cleared it).
     */
    @Test
    public void nAnotherStructuresCombinationKeepsThisStructuresColumn() throws Exception {
        only("co");
        ChartContextTest.Prepared b = prepare("maps_co_b");
        ChartStopTest.settle(ChartContextTest.cnmv(b, 5f));
        ChartStopTest.waitForCharts();
        ChartContextTest.Prepared a = prepare("maps_co_a");
        RoundTrip.structures.setActiveStructure(b.structure);
        columnSelected(b);
        String column = phases(NetworkFixture.nma.getActiveCnmvPhaseSelection());
        List<String> before = overlayRows(b);
        // A's combination changes, with its event, as a new selection on A makes it
        LinkedHashSet<NMA> fewer = new LinkedHashSet<>();
        for (int m = 7; m <= 10; m++) {
            fewer.add(NetworkFixture.mode(a.result, m));
        }
        NetworkFixture.nma.setActiveCombinationByStruct(a.structure, new NMACombination(
                NetworkFixture.nma.generateNMACombinationId(), a.structure, fewer, java.awt.Color.CYAN), true, false);
        javax.swing.SwingUtilities.invokeAndWait(() -> {
        });
        List<String> failed = new ArrayList<>();
        String after = phases(NetworkFixture.nma.getActiveCnmvPhaseSelection());
        if (!column.equals(after)) {
            failed.add("B's selected column was " + column + ", is " + after);
        }
        compare("B's overlay", before, overlayRowsOrNone(b), failed);
        assertEquals("after A's combination changed", new ArrayList<String>(), failed);
    }

    /**
     * (B2c-4, finding F) B's Suggest, stopped while it waits for the residue masses' preload (held, half of its masses
     * read): its Cancel, and its worker interrupted as an executor's shutdownNow interrupts its workers (no Cancel or
     * superseding request interrupts a worker in this code: their stop is the token). The stopped wait computes and
     * keeps no mass map; once the preload has ended, the same Suggest equals its run alone, bit for bit, and B's mass
     * map holds every mass of its run alone.
     */
    @Test
    public void oARequestStoppedInTheMassesWaitKeepsNoMassMap() throws Exception {
        only("ma");
        ChartContextTest.Prepared b = prepare("maps_ma_o");
        String alone = runOther("suggest-automatic", b, null);
        Map<Residue, Double> complete = new HashMap<>(NetworkFixture.nma.getMassesDataByStruct(b.structure));
        List<String> failed = new ArrayList<>();
        massMaps().remove(b.structure);
        NetworkFixture.nma.clearSuggestionResult(b.structure, b.tunnel.getInternalId());
        Map<String, Double> unread = holdPreload();
        try {
            Future<String> other = OTHER.submit(() -> runOther("suggest-automatic", b, null));
            Thread worker = waitingForMasses(300);
            assertNotNull("B's Suggest waits for the masses' preload", worker);
            NetworkFixture.nma.cancelSuggestionComputation(b.structure);
            worker.interrupt();
            assertTrue("B's stopped Suggest ended", leftNma(worker, 300));
            try {
                other.get(300, TimeUnit.SECONDS);
            } catch (java.util.concurrent.ExecutionException stopped) {
                // a stopped Suggest gives no result
            }
            Map<Residue, Double> kept = massMaps().get(b.structure);
            if (kept != null) {
                failed.add("a mass map of B kept from the stopped wait: " + kept.size() + " masses, against "
                        + complete.size());
            }
        } finally {
            releasePreload(unread);
        }
        NetworkFixture.nma.clearSuggestionResult(b.structure, b.tunnel.getInternalId());
        String again = runOther("suggest-automatic", b, null);
        if (!alone.equals(again)) {
            failed.add("B's Suggest after the stopped one differs from its run alone");
        }
        Map<Residue, Double> now = NetworkFixture.nma.getMassesDataByStruct(b.structure);
        if (!complete.equals(now)) {
            failed.add("B's mass map: " + now.size() + " masses, against " + complete.size() + " in its run alone");
        }
        assertEquals("after a Suggest stopped in the masses' wait", new ArrayList<String>(), failed);
    }

    /**
     * (B2c-4, finding F) After a preload that failed (it ended, its finally ending the waits, with half of its masses
     * read), A's SNMV, which reads A's masses in its step, stops with a reason line naming A; no mass map of A is kept
     * and no chart of A is computed from part of its masses.
     */
    @Test
    public void pAFailedPreloadStopsARequestWithAReason() throws Exception {
        only("ma");
        ChartContextTest.Prepared a = prepare("maps_ma_p");
        List<String> failed = new ArrayList<>();
        massMaps().remove(a.structure);
        dropCachedCharts(a.structure);
        int reasons = ChartStopTest.lines("residue masses", a.structure.getName());
        Map<String, Double> unread = holdPreload();
        try {
            // the preload has ended, failed: its finally sets the end flag with only part of the masses read
            preloadEnded().set(true);
            ChartStopTest.settle(ChartContextTest.snmv(a, 5f));
            Map<Residue, Double> kept = massMaps().get(a.structure);
            if (kept != null) {
                failed.add("a mass map of A kept from a failed preload: " + kept.size() + " masses");
            }
            if (cached(a.structure, false) != null) {
                failed.add("a chart of A computed from part of its masses");
            }
            if (ChartStopTest.lines("residue masses", a.structure.getName()) <= reasons) {
                failed.add("no reason line naming A and its residue masses");
            }
        } finally {
            releasePreload(unread);
        }
        assertEquals("after a failed preload", new ArrayList<String>(), failed);
    }

    /** The structures' mass maps (NMAController.myMassValuesMapByStruct). */
    @SuppressWarnings("unchecked")
    static Map<Structure, Map<Residue, Double>> massMaps() throws Exception {
        Field f = cz.caver.nma.NMAController.class.getDeclaredField("myMassValuesMapByStruct");
        f.setAccessible(true);
        return (Map<Structure, Map<Residue, Double>>) f.get(NetworkFixture.nma);
    }

    /** The preload's masses (NMAController.RESIDUE_MASS_CACHE). */
    @SuppressWarnings("unchecked")
    static Map<String, Double> preloadedMasses() throws Exception {
        Field f = cz.caver.nma.NMAController.class.getDeclaredField("RESIDUE_MASS_CACHE");
        f.setAccessible(true);
        return (Map<String, Double>) f.get(null);
    }

    /** The preload's end flag (NMAController.MASS_DATA_LOADED), which NetworkFixture sets as the preload's thread does. */
    static AtomicBoolean preloadEnded() throws Exception {
        Field f = cz.caver.nma.NMAController.class.getDeclaredField("MASS_DATA_LOADED");
        f.setAccessible(true);
        return (AtomicBoolean) f.get(null);
    }

    /**
     * The preload held as running, half of its masses read (the first half of its residue names): its end flag unset,
     * the other half's masses taken out and returned.
     */
    static Map<String, Double> holdPreload() throws Exception {
        preloadEnded().set(false);
        Map<String, Double> cache = preloadedMasses();
        List<String> names = new ArrayList<>(new TreeSet<>(cache.keySet()));
        Map<String, Double> unread = new TreeMap<>();
        for (String name : names.subList(names.size() / 2, names.size())) {
            unread.put(name, cache.remove(name));
        }
        assertTrue("the preload's masses were all read before the hold: " + names, names.size() >= 20);
        return unread;
    }

    /** The preload ends, all its masses read: the rest put back, then its end flag, in the preload's own order. */
    static void releasePreload(Map<String, Double> unread) throws Exception {
        preloadedMasses().putAll(unread);
        preloadEnded().set(true);
    }

    /** The thread that waits in the masses' preload wait (awaitMassPreload), within the seconds; null if none came. */
    static Thread waitingForMasses(long seconds) throws Exception {
        long end = System.currentTimeMillis() + seconds * 1000L;
        while (System.currentTimeMillis() < end) {
            for (Map.Entry<Thread, StackTraceElement[]> e : Thread.getAllStackTraces().entrySet()) {
                for (StackTraceElement f : e.getValue()) {
                    if (f.getMethodName().equals("awaitMassPreload")) {
                        System.out.println("MASSWAIT|" + e.getKey().getName() + " " + Arrays.toString(e.getValue()));
                        return e.getKey();
                    }
                }
            }
            Thread.sleep(20);
        }
        return null;
    }

    /** True when the thread runs no code of NMA any more (its task has ended) within the seconds. */
    private static boolean leftNma(Thread worker, long seconds) throws Exception {
        long end = System.currentTimeMillis() + seconds * 1000L;
        while (System.currentTimeMillis() < end) {
            boolean inNma = false;
            for (StackTraceElement f : worker.getStackTrace()) {
                inNma |= f.getClassName().startsWith("cz.caver.nma.");
            }
            if (!inNma) {
                return true;
            }
            Thread.sleep(20);
        }
        return false;
    }

    /**
     * (B2e, 2f) The overlay with a column of another order than the combination (B2c-4's by-mode helper): it equals the
     * overlay of the same signs in the combination's own order, and differs from the all-positive overlay.
     */
    @Test
    public void qOverlayOfAColumnOfAnotherOrder() throws Exception {
        only("oo");
        ChartContextTest.Prepared b = prepare("maps_oo_b");
        ChartStopTest.settle(ChartContextTest.cnmv(b, 5f));
        ChartStopTest.waitForCharts();
        RoundTrip.structures.setActiveStructure(b.structure);
        List<NMA> modes = new ArrayList<>(NetworkFixture.nma.getActiveCombinationByStruct(b.structure).getNmaSet());
        List<Float> signs = Arrays.asList(1f, -1f, -1f, 1f, 1f, -1f);
        NMACombination own = new NMACombination(-1, b.structure, new LinkedHashSet<>(modes), java.awt.Color.GRAY);
        own.setPhases(new ArrayList<>(signs));
        List<NMA> reversedModes = new ArrayList<>(modes);
        Collections.reverse(reversedModes);
        List<Float> reversedSigns = new ArrayList<>(signs);
        Collections.reverse(reversedSigns);
        NMACombination other = new NMACombination(-1, b.structure, new LinkedHashSet<>(reversedModes), java.awt.Color.GRAY);
        other.setPhases(reversedSigns);
        List<String> failed = new ArrayList<>();
        NetworkFixture.nma.setActiveCnmvPhaseSelection(own);
        List<String> ownRows = overlayRowsOrNone(b);
        NetworkFixture.nma.setActiveCnmvPhaseSelection(other);
        List<String> otherRows = overlayRowsOrNone(b);
        NetworkFixture.nma.clearActiveCnmvPhaseSelection(b.structure);
        List<String> allPositive = overlayRowsOrNone(b);
        compare("the overlay of the column in another order", ownRows, otherRows, failed);
        if (ownRows.equals(allPositive)) {
            failed.add("the column's overlay equals the all-positive one: the comparison cannot see the signs");
        }
        assertEquals("the overlay of a column of another order", new ArrayList<String>(), failed);
    }

    /**
     * (apply 264, A) With no CNMV column selected, the overlay takes the combination's own signs, as Compute Trajectories
     * does: modes 11 and 14, the column [11, -14]'s signs written onto the combination as a column's trajectory writes
     * them (requestInputs, then showRequestInputs), the column then deselected. The overlay equals, bit for bit, the one
     * with the column [11, -14] selected, and differs from the all-positive one.
     */
    @Test
    public void rOverlayWithNoColumnTakesTheCombinationsOwnSigns() throws Exception {
        only("os");
        ChartContextTest.Prepared b = prepare("maps_os_b");
        ChartStopTest.settle(ChartContextTest.cnmv(b, 5f));
        ChartStopTest.waitForCharts();
        RoundTrip.structures.setActiveStructure(b.structure);
        NMACombination combination = elevenAndFourteen(b);
        List<String> allPositive = overlayRows(b);
        NetworkFixture.nma.setActiveCnmvPhaseSelection(signed(b, combination, 1f, -1f));
        List<String> withColumn = overlayRows(b);
        signsAsAColumnTrajectoryWritesThem(b, combination);
        NetworkFixture.nma.clearActiveCnmvPhaseSelection(b.structure);
        List<String> failed = new ArrayList<>();
        if (NetworkFixture.nma.getActiveCnmvPhaseSelection(b.structure) != null) {
            failed.add("a column is still selected");
        }
        if (!"+-".equals(signs(combination.getPhases()))) {
            failed.add("the combination's own signs are " + combination.getPhases() + ", not + and -");
        }
        compare("no column, the combination's own signs, against the column [11, -14]", withColumn, overlayRowsOrNone(b), failed);
        if (withColumn.equals(allPositive)) {
            failed.add("the column's overlay equals the all-positive one: the comparison cannot see the signs");
        }
        assertEquals("the overlay with no column", new ArrayList<String>(), failed);
    }

    /**
     * (apply 264, A) A fresh combination of modes 11 and 14 (no signs stored), and the same with its signs stored all
     * positive: the overlay equals, bit for bit, today's all-positive overlay (the one with the column [11, 14] selected).
     */
    @Test
    public void sFreshCombinationsOverlayIsAllPositive() throws Exception {
        only("of");
        ChartContextTest.Prepared b = prepare("maps_of_b");
        ChartStopTest.settle(ChartContextTest.cnmv(b, 5f));
        ChartStopTest.waitForCharts();
        RoundTrip.structures.setActiveStructure(b.structure);
        NMACombination combination = elevenAndFourteen(b);
        List<String> failed = new ArrayList<>();
        if (!combination.getPhases().isEmpty()) {
            failed.add("the fresh combination stores signs " + combination.getPhases());
        }
        List<String> fresh = overlayRowsOrNone(b);
        combination.setPhases(new ArrayList<>(Arrays.asList(3.535534f, 3.535534f)));
        List<String> storedPositive = overlayRowsOrNone(b);
        NetworkFixture.nma.setActiveCnmvPhaseSelection(signed(b, combination, 1f, 1f));
        List<String> positiveColumn = overlayRows(b);
        NetworkFixture.nma.setActiveCnmvPhaseSelection(signed(b, combination, 1f, -1f));
        List<String> mixedColumn = overlayRows(b);
        NetworkFixture.nma.clearActiveCnmvPhaseSelection(b.structure);
        compare("a fresh combination, against the column [11, 14]", positiveColumn, fresh, failed);
        compare("signs stored all positive, against the column [11, 14]", positiveColumn, storedPositive, failed);
        if (positiveColumn.equals(mixedColumn)) {
            failed.add("the columns [11, 14] and [11, -14] give one overlay: the comparison cannot see the signs");
        }
        assertEquals("the overlay of a fresh combination", new ArrayList<String>(), failed);
    }

    /**
     * (apply 264, A) The overlay's cache: asked twice for one combination and its signs, it computes once; once the
     * combination's own signs change (with no column selected), the overlay cached for the old signs is never served:
     * the one served is computed again, equals the overlay of the new signs and differs from the old one.
     */
    @Test
    public void tOverlayCacheFollowsTheCombinationsOwnSigns() throws Exception {
        only("oc");
        ChartContextTest.Prepared b = prepare("maps_oc_b");
        ChartStopTest.settle(ChartContextTest.cnmv(b, 5f));
        ChartStopTest.waitForCharts();
        RoundTrip.structures.setActiveStructure(b.structure);
        NMACombination combination = elevenAndFourteen(b);
        NetworkFixture.nma.invalidateComboOverlay();
        String computed = "Triggering lightweight combo overlay computation";
        int before = ChartStopTest.lines(computed, null);
        Map<Integer, NMADataItem> first = cachedOverlay(b);
        Map<Integer, NMADataItem> second = NetworkFixture.nma.getComboOverlayForTunnel(b.structure, b.tunnel);
        List<String> failed = new ArrayList<>();
        if (first == null) {
            failed.add("no overlay in 60 s");
        }
        if (second != first) {
            failed.add("asked again, the overlay was not the cached one");
        }
        if (ChartStopTest.lines(computed, null) - before != 1) {
            failed.add("asked twice, the overlay was computed " + (ChartStopTest.lines(computed, null) - before) + " times");
        }
        combination.setPhases(new ArrayList<>(Arrays.asList(3.535534f, -3.535534f)));
        Map<Integer, NMADataItem> served = NetworkFixture.nma.getComboOverlayForTunnel(b.structure, b.tunnel);
        if (served != null && served == first) {
            failed.add("the overlay cached for the signs + + was served for the signs + -");
        }
        Map<Integer, NMADataItem> again = cachedOverlay(b);
        if (again == null || again == first) {
            failed.add("the overlay for the signs + - was not computed (" + (again == null ? "none" : "the old one") + ")");
        } else {
            compare("the overlay served for + -, against the overlay of + -", overlayRows(b), rowsOf(again), failed);
            // and the cached path against the column [11, -14]'s overlay (review F7: only the direct path was compared)
            NetworkFixture.nma.setActiveCnmvPhaseSelection(signed(b, combination, 1f, -1f));
            List<String> column = overlayRows(b);
            NetworkFixture.nma.clearActiveCnmvPhaseSelection(b.structure);
            compare("the overlay served for + -, against the column [11, -14]'s", column, rowsOf(again), failed);
            if (rowsOf(again).equals(rowsOf(first))) {
                failed.add("the overlays of + + and + - are equal: the comparison cannot see the signs");
            }
        }
        assertEquals("the overlay's cache", new ArrayList<String>(), failed);
    }

    /**
     * (apply 264, B) A tunnel takes its own structure's colour property: structures A and B, A selected, B's property
     * sphere fluctuation and A's sphere overlap: B's tunnel is coloured with B's property (its overlay's items, its range).
     */
    @Test
    public void uTunnelColouringTakesItsOwnStructuresProperty() throws Exception {
        only("bp");
        ChartContextTest.Prepared b = prepare("maps_bp_b");
        ChartContextTest.Prepared a = prepare("maps_bp_a");
        GenericProperty fluctuation = property(cz.caver.nma.properties.NMAPropertyID.SPHERE_FLUCTUATION);
        GenericProperty overlap = property(cz.caver.nma.properties.NMAPropertyID.SPHERE_OVERLAP);
        NetworkFixture.nma.setSelGenericPropCombinedByStruct(b.structure, fluctuation);
        NetworkFixture.nma.setSelGenericPropCombinedByStruct(a.structure, overlap);
        NetworkFixture.nma.invalidateComboOverlay();
        Map<Integer, NMADataItem> bItems = cachedOverlay(b);
        assertNotNull("B's overlay", bItems);
        org.jfree.data.Range bRange = selfRange(bItems, fluctuation);
        RoundTrip.structures.setActiveStructure(a.structure);
        List<String> failed = new ArrayList<>();
        compare("B's colours with A selected, against B's items in B's property", expectedColours(b, bItems, fluctuation, bRange),
                colours(b), failed);
        if (expectedColours(b, bItems, fluctuation, bRange).equals(expectedColours(b, bItems, overlap, bRange))) {
            failed.add("the two properties give one colouring: the comparison cannot see the property");
        }
        assertEquals("B's colour property", new ArrayList<String>(), failed);
    }

    /**
     * (apply 264, B) A tunnel's colour range is its own structure's overlay's range, whichever overlay was computed last:
     * B's overlay (modes 11 and 14) computed, then A's (modes 7 to 12), A selected: B's tunnel keeps B's range.
     */
    @Test
    public void vTunnelColouringTakesItsOwnOverlaysRange() throws Exception {
        only("br");
        ChartContextTest.Prepared b = prepare("maps_br_b");
        ChartContextTest.Prepared a = prepare("maps_br_a");
        GenericProperty fluctuation = property(cz.caver.nma.properties.NMAPropertyID.SPHERE_FLUCTUATION);
        NetworkFixture.nma.setSelGenericPropCombinedByStruct(b.structure, fluctuation);
        NetworkFixture.nma.setSelGenericPropCombinedByStruct(a.structure, fluctuation);
        RoundTrip.structures.setActiveStructure(b.structure);
        elevenAndFourteen(b);
        NetworkFixture.nma.invalidateComboOverlay();
        Map<Integer, NMADataItem> bItems = cachedOverlay(b);
        assertNotNull("B's overlay", bItems);
        org.jfree.data.Range bRange = selfRange(bItems, fluctuation);
        RoundTrip.structures.setActiveStructure(a.structure);
        Map<Integer, NMADataItem> aItems = cachedOverlay(a);
        assertNotNull("A's overlay, computed last", aItems);
        org.jfree.data.Range last = selfRange(aItems, fluctuation);
        List<String> failed = new ArrayList<>();
        if (bRange == null || bRange.equals(last)) {
            failed.add("B's range " + bRange + " and A's " + last + ": the comparison cannot see the range");
        }
        compare("B's colours after A's overlay, against B's items in B's range", expectedColours(b, bItems, fluctuation, bRange),
                colours(b), failed);
        assertEquals("B's colour range", new ArrayList<String>(), failed);
    }

    /**
     * (apply 264, B) The CNMV chart's cell is read only when the chart on screen is the tunnel's own structure's: a column
     * selected on B while A's CNMV is on screen colours B's tunnel from B's own overlay with B's column's signs (A is outp
     * moved 0.5 A along x, so A's chart differs from B's); with B's own CNMV on screen, from B's chart's cell as today.
     */
    @Test
    public void wTunnelColouringReadsOnlyItsOwnStructuresChart() throws Exception {
        only("bd");
        ChartContextTest.Prepared b = prepare("maps_bd_b");
        ChartContextTest.Prepared a = prepareFrom("maps_bd_a", NetworkFixture.edited(NetworkFixture.outp(), "outp_shifted_x_bd",
                lines -> lines.stream().map(l -> (l.startsWith("ATOM") || l.startsWith("HETATM")) && l.length() >= 38
                ? l.substring(0, 30) + String.format(java.util.Locale.ROOT, "%8.3f", Double.parseDouble(l.substring(30, 38).trim()) + 0.5)
                + l.substring(38) : l).collect(Collectors.toList())));
        GenericProperty fluctuation = property(cz.caver.nma.properties.NMAPropertyID.SPHERE_FLUCTUATION);
        NetworkFixture.nma.setSelGenericPropCombinedByStruct(b.structure, fluctuation);
        NetworkFixture.nma.setSelGenericPropCombinedByStruct(a.structure, fluctuation);
        RoundTrip.structures.setActiveStructure(a.structure);
        ChartStopTest.settle(ChartContextTest.cnmv(a, 5f));
        ChartStopTest.waitForCharts();
        List<String> failed = new ArrayList<>();
        if (!a.structure.equals(chartStructure())) {
            failed.add("A's CNMV is not the chart on screen");
        }
        columnSelected(b);
        NetworkFixture.nma.invalidateComboOverlay();
        Map<Integer, NMADataItem> bItems = cachedOverlay(b);
        assertNotNull("B's overlay with its column", bItems);
        org.jfree.data.Range bRange = selfRange(bItems, fluctuation);
        compare("B's colours with A's chart on screen, against B's own overlay", expectedColours(b, bItems, fluctuation, bRange),
                colours(b), failed);
        // B's own CNMV on screen: B's colours from its cells, as today
        RoundTrip.structures.setActiveStructure(b.structure);
        ChartStopTest.settle(ChartContextTest.cnmv(b, 5f));
        ChartStopTest.waitForCharts();
        if (!b.structure.equals(chartStructure())) {
            failed.add("B's CNMV is not the chart on screen");
        } else {
            columnSelected(b);
            assertNotNull("B's overlay with its column", cachedOverlay(b));
            compare("B's colours with its own chart on screen, against its cells", cellColours(b, fluctuation), colours(b), failed);
        }
        assertEquals("the chart B's tunnel is coloured from", new ArrayList<String>(), failed);
    }

    /**
     * (apply 264, B) One structure: its tunnel draws as before the colouring was made per structure, bit for bit: with no
     * column (its overlay, its property, its range), and with a column while its own CNMV is on screen (the chart's cells).
     */
    @Test
    public void xOneStructuresTunnelColouringAsBefore() throws Exception {
        only("b1");
        ChartContextTest.Prepared b = prepare("maps_b1_b");
        GenericProperty fluctuation = property(cz.caver.nma.properties.NMAPropertyID.SPHERE_FLUCTUATION);
        NetworkFixture.nma.setSelGenericPropCombinedByStruct(b.structure, fluctuation);
        RoundTrip.structures.setActiveStructure(b.structure);
        NetworkFixture.nma.invalidateComboOverlay();
        Map<Integer, NMADataItem> items = cachedOverlay(b);
        assertNotNull("the overlay", items);
        List<String> failed = new ArrayList<>();
        // its items in its property and its own range, both taken here, not from the getters the strategy reads (review F7)
        compare("no column", expectedColours(b, items, fluctuation, selfRange(items, fluctuation)), colours(b), failed);
        ChartStopTest.settle(ChartContextTest.cnmv(b, 5f));
        ChartStopTest.waitForCharts();
        columnSelected(b);
        assertNotNull("the overlay with the column", cachedOverlay(b));
        compare("a column, its chart on screen", cellColours(b, fluctuation), colours(b), failed);
        assertEquals("one structure's colouring", new ArrayList<String>(), failed);
    }

    /** As ChartContextTest.prepare, from the given PDB: its modes, the case study's tunnel active, its modes 7 to 12 combined. */
    private static ChartContextTest.Prepared prepareFrom(String name, java.io.File pdb) throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest.Prepared();
        p.structure = NetworkFixture.open(pdb, name);
        org.openide.util.Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, p.structure));
        p.result = NetworkFixture.modes(p.structure);
        NetworkFixture.nma.getInitialPositionMapByStruct(p.structure, 0);
        RoundTrip.structures.setActiveStructure(p.structure);
        p.tunnel = ReferenceNetData.caseStudyTunnel(p.structure);
        p.tunnel.setTunnelResult(new com.caversoft.tunnel.model.TunnelResult());
        NetworkFixture.nma.setActiveTunnel(p.tunnel, true);
        List<NMA> six = new ArrayList<>();
        for (int m = 7; m <= 12; m++) {
            six.add(NetworkFixture.mode(p.result, m));
        }
        NetworkFixture.nma.addModeInActiveCombinationOrCreate(p.structure, six);
        return p;
    }

    private static String phases(NMACombination column) {
        return column == null ? "none" : column.getStructure().getName() + " " + column.getPhases();
    }

    private static void compare(String what, List<String> expected, List<String> got, List<String> failed) {
        if (!expected.equals(got)) {
            printDifference(what.replace(' ', '_'), expected, got);
            failed.add(what + ": " + (got.size() == 1 && got.get(0).startsWith("no overlay") ? got.get(0)
                    : got.size() + " items, not equal"));
        }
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
        List<String> rows = overlayRowsOrNone(b);
        assertTrue("B's overlay", !(rows.size() == 1 && rows.get(0).startsWith("no overlay")));
        return rows;
    }

    /** B's overlay's rows, or one row "no overlay" when it gives none. */
    @SuppressWarnings("unchecked")
    private static List<String> overlayRowsOrNone(ChartContextTest.Prepared b) throws Exception {
        Method m = cz.caver.nma.NMAController.class.getDeclaredMethod("computeComboOverlaySync", Structure.class, Tunnel.class);
        m.setAccessible(true);
        Map<Integer, NMADataItem> items = (Map<Integer, NMADataItem>) m.invoke(NetworkFixture.nma, b.structure, b.tunnel);
        if (items == null || items.isEmpty()) {
            return Collections.singletonList("no overlay");
        }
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

    /**
     * (apply 264, review F1) An overlay served from the cache is coloured in its own range: the combination's own signs
     * + -, then + +, then + - again (the first overlay served from the cache): the structure's range is the first
     * overlay's own, not the range of the overlay computed last, and its tunnel's colours follow.
     */
    @Test
    public void yCachedOverlayIsColouredInItsOwnRange() throws Exception {
        only("cr");
        ChartContextTest.Prepared b = prepare("maps_cr_b");
        ChartStopTest.settle(ChartContextTest.cnmv(b, 5f));
        ChartStopTest.waitForCharts();
        RoundTrip.structures.setActiveStructure(b.structure);
        // the radius change, which follows the signs (a sphere's fluctuation does not: both overlays had one range)
        GenericProperty radiusChange = property(cz.caver.nma.properties.NMAPropertyID.SPHERE_RADIUS_CHANGE);
        NetworkFixture.nma.setSelGenericPropCombinedByStruct(b.structure, radiusChange);
        NMACombination combination = elevenAndFourteen(b);
        NetworkFixture.nma.invalidateComboOverlay();
        combination.setPhases(new ArrayList<>(Arrays.asList(3.535534f, -3.535534f)));
        Map<Integer, NMADataItem> mixed = cachedOverlay(b);
        combination.setPhases(new ArrayList<>(Arrays.asList(3.535534f, 3.535534f)));
        Map<Integer, NMADataItem> positive = cachedOverlay(b);
        assertTrue("both overlays computed", mixed != null && positive != null && mixed != positive);
        combination.setPhases(new ArrayList<>(Arrays.asList(3.535534f, -3.535534f)));
        Map<Integer, NMADataItem> again = cachedOverlay(b);
        List<String> failed = new ArrayList<>();
        if (again != mixed) {
            failed.add("the + - overlay was not served from the cache");
        }
        org.jfree.data.Range own = selfRange(mixed, radiusChange);
        if (own == null || own.equals(selfRange(positive, radiusChange))) {
            failed.add("the two overlays' ranges are equal (" + own + "): the comparison cannot see the range");
        }
        if (!java.util.Objects.equals(own, NetworkFixture.nma.getComboOverlayRange(b.structure))) {
            failed.add("the structure's range " + NetworkFixture.nma.getComboOverlayRange(b.structure) + ", not its overlay's " + own);
        }
        compare("the cached overlay's colours, against its items in its own range", expectedColours(b, mixed, radiusChange, own),
                colours(b), failed);
        assertEquals("a cached overlay's range", new ArrayList<String>(), failed);
    }

    /**
     * (apply 264, review F2) A missing phase counts +1 for its own mode only, as ModeTrajectory.buildSignMap counts it:
     * modes 11 and 14 with phases [none, -], no column: the overlay equals the column [11, -14]'s, bit for bit.
     */
    @Test
    public void zAMissingPhaseCountsPlusForItsModeOnly() throws Exception {
        only("op");
        ChartContextTest.Prepared b = prepare("maps_op_b");
        ChartStopTest.settle(ChartContextTest.cnmv(b, 5f));
        ChartStopTest.waitForCharts();
        RoundTrip.structures.setActiveStructure(b.structure);
        NMACombination combination = elevenAndFourteen(b);
        NetworkFixture.nma.setActiveCnmvPhaseSelection(signed(b, combination, 1f, -1f));
        List<String> column = overlayRows(b);
        NetworkFixture.nma.clearActiveCnmvPhaseSelection(b.structure);
        combination.setPhases(new ArrayList<>(Arrays.asList(null, -3.535534f)));
        List<String> failed = new ArrayList<>();
        compare("phases [none, -], against the column [11, -14]", column, overlayRowsOrNone(b), failed);
        assertEquals("a missing phase", new ArrayList<String>(), failed);
    }

    /**
     * (apply 264, review F3) A removed structure's overlays and range go with it (the per-structure clear left them for
     * the next global one): its overlay computed, the structure closed, no cache key or range of it is left.
     */
    @Test
    public void zaRemovedStructuresOverlayGoesWithIt() throws Exception {
        only("rm");
        ChartContextTest.Prepared b = prepare("maps_rm_b");
        NetworkFixture.nma.invalidateComboOverlay();
        assertNotNull("the overlay", cachedOverlay(b));
        String prefix = System.identityHashCode(b.structure) + "_";
        List<String> failed = new ArrayList<>();
        if (overlayKeys(prefix) == 0) {
            failed.add("no cache key of the structure before its removal: the check cannot see one");
        }
        NetworkFixture.close(b.structure);
        ChartStopTest.waitForCharts();
        if (overlayKeys(prefix) != 0) {
            failed.add(overlayKeys(prefix) + " cache keys of the removed structure left");
        }
        if (NetworkFixture.nma.getComboOverlayRange(b.structure) != null) {
            failed.add("the removed structure's range left");
        }
        assertEquals("a removed structure's overlay", new ArrayList<String>(), failed);
    }

    /** The overlay cache's keys that begin with the prefix. */
    private static int overlayKeys(String prefix) throws Exception {
        Field f = cz.caver.nma.NMAController.class.getDeclaredField("comboOverlayCache");
        f.setAccessible(true);
        int n = 0;
        for (Object k : ((Map<?, ?>) f.get(NetworkFixture.nma)).keySet()) {
            n += String.valueOf(k).startsWith(prefix) ? 1 : 0;
        }
        return n;
    }

    /** The structure's active combination made modes 11 and 14 (no signs stored), with its event, as a selection makes it. */
    private static NMACombination elevenAndFourteen(ChartContextTest.Prepared p) throws Exception {
        LinkedHashSet<NMA> two = new LinkedHashSet<>(Arrays.asList(NetworkFixture.mode(p.result, 11), NetworkFixture.mode(p.result, 14)));
        NetworkFixture.nma.setActiveCombinationByStruct(p.structure, new NMACombination(
                NetworkFixture.nma.generateNMACombinationId(), p.structure, two, java.awt.Color.CYAN), true, false);
        SwingUtilities.invokeAndWait(() -> {
        });
        NMACombination c = NetworkFixture.nma.getActiveCombinationByStruct(p.structure);
        assertTrue("the combination is modes 11 and 14", c != null && new ArrayList<>(c.getNmaSet()).equals(new ArrayList<>(two)));
        return c;
    }

    /** A CNMV column of the combination's modes with the given signs, as the chart builds it (amplitude 5 over root M). */
    private static NMACombination signed(ChartContextTest.Prepared p, NMACombination combination, float... signs) {
        NMACombination column = new NMACombination(-1, p.structure, new LinkedHashSet<>(combination.getNmaSet()), java.awt.Color.GRAY);
        List<Float> phases = new ArrayList<>();
        for (float s : signs) {
            phases.add(s * (float) (5.0 / Math.sqrt(signs.length)));
        }
        column.setPhases(phases);
        return column;
    }

    /** The selected column's signs written onto the combination as a column's trajectory writes them: its request's
     * inputs (requestInputs, the column fitting the combination), then shown on the screen's thread (showRequestInputs). */
    private static void signsAsAColumnTrajectoryWritesThem(ChartContextTest.Prepared p, NMACombination combination) throws Exception {
        Method request = cz.caver.nma.NMAController.class.getDeclaredMethod("requestInputs", Structure.class, NMACombination.class,
                boolean.class);
        request.setAccessible(true);
        Object inputs = request.invoke(NetworkFixture.nma, p.structure, combination, true);
        Method show = cz.caver.nma.NMAController.class.getDeclaredMethod("showRequestInputs", Structure.class, NMACombination.class,
                boolean.class, ModeTrajectory.RequestInputs.class);
        show.setAccessible(true);
        SwingUtilities.invokeAndWait(() -> {
            try {
                show.invoke(NetworkFixture.nma, p.structure, combination, true, inputs);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
    }

    /** The signs of a list of phases, + or - each, a missing or zero phase +. */
    private static String signs(List<Float> phases) {
        StringBuilder s = new StringBuilder();
        for (Float p : phases) {
            s.append(p != null && p < 0 ? '-' : '+');
        }
        return s.toString();
    }

    /** The structure's overlay as the 3D view asks for it (computed off the screen's thread, then cached): waited for, 60 s. */
    private static Map<Integer, NMADataItem> cachedOverlay(ChartContextTest.Prepared p) throws Exception {
        long end = System.currentTimeMillis() + 60_000;
        Map<Integer, NMADataItem> o = NetworkFixture.nma.getComboOverlayForTunnel(p.structure, p.tunnel);
        while (o == null && System.currentTimeMillis() < end) {
            Thread.sleep(100);
            o = NetworkFixture.nma.getComboOverlayForTunnel(p.structure, p.tunnel);
        }
        return o;
    }

    /** An overlay's items as rows: sphere index, then R, D, O, OTotal and F, as bits. */
    private static List<String> rowsOf(Map<Integer, NMADataItem> items) {
        List<String> rows = new ArrayList<>();
        for (Map.Entry<Integer, NMADataItem> e : new TreeMap<>(items).entrySet()) {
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

    private static GenericProperty property(cz.caver.nma.properties.NMAPropertyID id) {
        return (GenericProperty) cz.caver.visualization.properties.PropertyController_OLD.getDefault().getProperty(id);
    }

    /** An overlay's own range in the property, as its computation takes it when no chart of its structure gives one. */
    private static org.jfree.data.Range selfRange(Map<Integer, NMADataItem> items, GenericProperty prop) {
        double min = Double.MAX_VALUE;
        double max = Double.MIN_VALUE;
        for (NMADataItem item : items.values()) {
            double v = item.getPropertyValue(prop).doubleValue();
            if (!Double.isNaN(v) && !Double.isInfinite(v)) {
                min = Math.min(min, v);
                max = Math.max(max, v);
            }
        }
        return min < max ? new org.jfree.data.Range(min, max) : null;
    }

    /** The NMA tunnel colouring, as Installer registers it. */
    private static cz.caver.nma.renderer.TunnelNMAColoringStrategy strategy() {
        com.caversoft.tunnel.color.TunnelColorController c = org.openide.util.Lookup.getDefault()
                .lookup(com.caversoft.tunnel.color.TunnelColorController.class);
        assertNotNull("the tunnel colour controller", c);
        return new cz.caver.nma.renderer.TunnelNMAColoringStrategy(c, c.GEOMETRIC_COLORING_TYPE, false);
    }

    private static List<javax.vecmath.Vector4f> spheres(ChartContextTest.Prepared p) {
        return p.tunnel.getTunnelSnapshotById(p.structure.getCurrentKeyframe()).getSpheres();
    }

    private static String bits(com.caversoft.color.Color c) {
        return Integer.toHexString(Float.floatToIntBits(c.getR())) + "," + Integer.toHexString(Float.floatToIntBits(c.getG())) + ","
                + Integer.toHexString(Float.floatToIntBits(c.getB())) + "," + Integer.toHexString(Float.floatToIntBits(c.getA()));
    }

    /** The colour the NMA strategy gives each sphere of the structure's tunnel, as bits; its overlay cached first. */
    private static List<String> colours(ChartContextTest.Prepared p) throws Exception {
        assertNotNull("the tunnel's overlay is cached", NetworkFixture.nma.getComboOverlayForTunnel(p.structure, p.tunnel));
        cz.caver.nma.renderer.TunnelNMAColoringStrategy s = strategy();
        List<String> rows = new ArrayList<>();
        List<javax.vecmath.Vector4f> spheres = spheres(p);
        for (int i = 0; i < spheres.size(); i++) {
            rows.add(i + "|" + bits(s.getColor(spheres.get(i), p.tunnel, null)));
        }
        return rows;
    }

    /** Each sphere's overlay item coloured in the property and range given (the default colour where there is none). */
    private static List<String> expectedColours(ChartContextTest.Prepared p, Map<Integer, NMADataItem> items, GenericProperty prop,
            org.jfree.data.Range range) {
        List<String> rows = new ArrayList<>();
        for (int i = 0; i < spheres(p).size(); i++) {
            NMADataItem item = items.get(i);
            rows.add(i + "|" + bits(item == null || prop == null || range == null ? com.caversoft.color.Color.DEFAULT_COLOR
                    : item.getColor(prop, range)));
        }
        return rows;
    }

    /** Each sphere's cell of the CNMV chart on screen in the structure's selected column, coloured in the chart's range. */
    private static List<String> cellColours(ChartContextTest.Prepared p, GenericProperty prop) throws Exception {
        cz.caver.nma.NMADataset d = (cz.caver.nma.NMADataset) NetworkFixture.nma.getDataset(NMADataType.COMBINE);
        Method key = cz.caver.nma.renderer.TunnelNMAColoringStrategy.class.getDeclaredMethod("buildCnmvColumnKey", NMACombination.class);
        key.setAccessible(true);
        Object columnKey = key.invoke(strategy(), NetworkFixture.nma.getActiveCnmvPhaseSelection(p.structure));
        org.jfree.data.Range range = d.getPropertyValuesRange(
                cz.caver.visualization.properties.PropertyController_OLD.getDefault().getIdentifier(prop), false);
        List<String> rows = new ArrayList<>();
        for (int i = 0; i < spheres(p).size(); i++) {
            NMADataItem item = d.getPair(new cz.caver.visualization.properties.PropertyValue_OLD((double) i),
                    (cz.caver.visualization.properties.PropertyValue_OLD) columnKey);
            rows.add(i + "|" + (item == null ? "no cell" : bits(item.getColor(prop, range))));
        }
        return rows;
    }

    /** The structure of the CNMV chart on screen, or null. */
    private static Structure chartStructure() {
        IDataset<? extends IDataItem_OLD> d = NetworkFixture.nma.getDataset(NMADataType.COMBINE);
        if (d == null || d.getDataItems() == null || d.getDataItems().isEmpty()) {
            return null;
        }
        NMADataItem first = (NMADataItem) d.getDataItems().get(0);
        return first.getModeCombination() == null ? null : first.getModeCombination().getStructure();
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

    /**
     * (apply 265, C) An overlay that ends after its structure's removal puts nothing of it back: B's overlay held at
     * "overlay.maps" while B is closed on another thread (the removal takes B's pending overlay away meanwhile), then let
     * go, and its thread waited for: no field of the overlay (its cache, its ranges, its pending computations) holds B,
     * and no key of them begins with B's identity hash (apply 264's range map held B as a key, and the late overlay
     * stored its result and ranges again). That B can then be collected is not asserted: holders outside this change
     * keep a removed structure (apply 265's report).
     */
    @Test
    public void zeLateOverlayPutsNoRemovedStructureBack() throws Exception {
        only("gc");
        ChartContextTest.Prepared b = prepare("maps_gc_b");
        RoundTrip.structures.setActiveStructure(b.structure);
        NetworkFixture.nma.invalidateComboOverlay();
        String prefix = System.identityHashCode(b.structure) + "_";
        Structure s = b.structure;
        SafePoints.Hold held = SafePoints.hold("overlay.maps", s.getName());
        Future<?> close = null;
        try {
            assertTrue("the overlay is computed, not served", NetworkFixture.nma.getComboOverlayForTunnel(s, b.tunnel) == null);
            assertTrue("the overlay reached its maps", held.awaitReached(300));
            close = OTHER.submit(() -> {
                NetworkFixture.close(s);
                return null;
            });
            long end = System.currentTimeMillis() + 120_000;
            while (keysWithPrefix("pendingComboOverlays", prefix) > 0 && System.currentTimeMillis() < end) {
                Thread.sleep(20);
            }
            assertEquals("the removal took the structure's pending overlay away", 0, keysWithPrefix("pendingComboOverlays", prefix));
        } finally {
            held.release();
        }
        close.get(300, TimeUnit.SECONDS);
        for (Thread t : Thread.getAllStackTraces().keySet()) {
            if (("ComboOverlay-" + s.getName()).equals(t.getName())) {
                t.join(300_000);
            }
        }
        ChartStopTest.waitForCharts();
        List<String> failed = new ArrayList<>();
        for (String h : holders(s).split(", ")) {
            if (h.startsWith("comboOverlay") || h.startsWith("pendingComboOverlays")) {
                failed.add(h + " holds the removed B");
            }
        }
        for (String field : new String[]{"comboOverlayCache", "comboOverlayRangeByKey", "comboOverlayRangeByStruct",
            "pendingComboOverlays"}) {
            int n = keysWithPrefix(field, prefix);
            if (n > 0) {
                failed.add(n + " keys of the removed B in " + field);
            }
        }
        assertEquals("the overlay after its structure's removal", new ArrayList<String>(), failed);
    }

    /**
     * (apply 265, C) The overlay is still computed once for one structure, combination and signs: asked twice, the second
     * answer is the first overlay, with one computation, and the structure's range is that overlay's own.
     */
    @Test
    public void zfOneStructuresOverlayIsComputedOnce() throws Exception {
        only("o1");
        ChartContextTest.Prepared b = prepare("maps_o1_b");
        RoundTrip.structures.setActiveStructure(b.structure);
        GenericProperty radiusChange = property(cz.caver.nma.properties.NMAPropertyID.SPHERE_RADIUS_CHANGE);
        NetworkFixture.nma.setSelGenericPropCombinedByStruct(b.structure, radiusChange);
        elevenAndFourteen(b).setPhases(new ArrayList<>(Arrays.asList(3.535534f, -3.535534f)));
        NetworkFixture.nma.invalidateComboOverlay();
        String computed = "Triggering lightweight combo overlay computation";
        int before = ChartStopTest.lines(computed, null);
        Map<Integer, NMADataItem> first = cachedOverlay(b);
        Map<Integer, NMADataItem> second = NetworkFixture.nma.getComboOverlayForTunnel(b.structure, b.tunnel);
        List<String> failed = new ArrayList<>();
        if (first == null) {
            failed.add("no overlay in 60 s");
        } else {
            if (second != first) {
                failed.add("asked again, the overlay was not the one computed first");
            }
            if (!java.util.Objects.equals(selfRange(first, radiusChange), NetworkFixture.nma.getComboOverlayRange(b.structure))) {
                failed.add("the structure's range " + NetworkFixture.nma.getComboOverlayRange(b.structure) + ", not its overlay's "
                        + selfRange(first, radiusChange));
            }
        }
        if (ChartStopTest.lines(computed, null) - before != 1) {
            failed.add("asked twice, the overlay was computed " + (ChartStopTest.lines(computed, null) - before) + " times");
        }
        assertEquals("one overlay for one structure and its signs", new ArrayList<String>(), failed);
    }

    /**
     * (apply 265, C) No map of the overlay holds a structure: B's overlay computed and served from the cache (which
     * makes its range the structure's again), no field of the controller whose name begins with comboOverlay, nor the
     * overlay's pending computations, holds B as a key, a value or an element (apply 264's range map held B as a key).
     */
    @Test
    public void zgOverlayMapsHoldNoStructure() throws Exception {
        only("ok");
        ChartContextTest.Prepared b = prepare("maps_ok_b");
        RoundTrip.structures.setActiveStructure(b.structure);
        NetworkFixture.nma.invalidateComboOverlay();
        Map<Integer, NMADataItem> first = cachedOverlay(b);
        assertNotNull("B's overlay", first);
        assertTrue("served from the cache", NetworkFixture.nma.getComboOverlayForTunnel(b.structure, b.tunnel) == first);
        List<String> failed = new ArrayList<>();
        if (NetworkFixture.nma.getComboOverlayRange(b.structure) == null) {
            failed.add("B has no overlay range: the check cannot see the range map");
        }
        for (String h : holders(b.structure).split(", ")) {
            if (h.startsWith("comboOverlay") || h.startsWith("pendingComboOverlays")) {
                failed.add(h + " holds B");
            }
        }
        assertEquals("the overlay's maps", new ArrayList<String>(), failed);
    }

    /** The keys (or elements) of the controller's map or set field that begin with the prefix. */
    private static int keysWithPrefix(String field, String prefix) throws Exception {
        Field f = cz.caver.nma.NMAController.class.getDeclaredField(field);
        f.setAccessible(true);
        Object v = f.get(NetworkFixture.nma);
        java.util.Collection<?> keys = v instanceof Map ? ((Map<?, ?>) v).keySet() : (java.util.Collection<?>) v;
        int n = 0;
        for (Object k : new ArrayList<>(keys)) {
            n += String.valueOf(k).startsWith(prefix) ? 1 : 0;
        }
        return n;
    }

    /** The controller's map and collection fields that hold the structure as a key, a value or an element. */
    private static String holders(Structure s) throws Exception {
        List<String> names = new ArrayList<>();
        for (Field f : cz.caver.nma.NMAController.class.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers())) {
                continue;
            }
            f.setAccessible(true);
            Object v = f.get(NetworkFixture.nma);
            boolean held = false;
            try {
                if (v instanceof Map) {
                    for (Map.Entry<?, ?> e : new ArrayList<>(((Map<?, ?>) v).entrySet())) {
                        held |= e.getKey() == s || e.getValue() == s;
                    }
                } else if (v instanceof java.util.Collection) {
                    for (Object o : new ArrayList<>((java.util.Collection<?>) v)) {
                        held |= o == s;
                    }
                }
            } catch (RuntimeException e) {
                names.add(f.getName() + " (not read: " + e + ")");
            }
            if (held) {
                names.add(f.getName());
            }
        }
        return names.isEmpty() ? "none (another holder)" : String.join(", ", names);
    }

    /**
     * (apply 265, D; apply 264's review F8) The single-mode colouring takes its own structure's colour property: B's SNMV
     * chart on screen with A and B both selected (the controller then names no selected structure, and refuses no chart),
     * B with one active mode, B's property sphere fluctuation and A's sphere overlap: B's tunnel is coloured from B's cells
     * in B's property (the selected structure's property was read: with two selected, none, so sphere overlap).
     */
    @Test
    public void zbSingleModeColouringTakesItsOwnStructuresProperty() throws Exception {
        only("sp");
        ChartContextTest.Prepared b = prepare("maps_sp_b");
        ChartContextTest.Prepared a = prepare("maps_sp_a");
        GenericProperty fluctuation = property(cz.caver.nma.properties.NMAPropertyID.SPHERE_FLUCTUATION);
        GenericProperty overlap = property(cz.caver.nma.properties.NMAPropertyID.SPHERE_OVERLAP);
        NetworkFixture.nma.setSelGenericPropByStruct(b.structure, fluctuation);
        NetworkFixture.nma.setSelGenericPropByStruct(a.structure, overlap);
        cz.caver.nma.NMADataset bChart = singleModeShown(b);
        assertNotNull("B's SNMV chart on screen", bChart);
        List<String> failed = new ArrayList<>();
        try {
            RoundTrip.structures.addActiveStructure(a.structure);
            ChartStopTest.waitForCharts();
            if (NetworkFixture.nma.getSelectedStructure() != null) {
                failed.add("one structure is still the selected one: " + NetworkFixture.nma.getSelectedStructure().getName());
            }
            if (NetworkFixture.nma.getDataset(NMADataType.NMA) != bChart) {
                // B's chart shown again (with two structures selected the controller refuses none)
                SwingUtilities.invokeAndWait(() -> NetworkFixture.nma.setDataset(NMADataType.NMA, bChart));
            }
            List<String> got = singleColours(b);
            if (NetworkFixture.nma.getDataset(NMADataType.NMA) != bChart) {
                failed.add("B's SNMV chart is not the chart on screen");
            }
            compare("B's colours with A and B selected, against B's cells in B's property", singleCells(b, bChart, fluctuation),
                    got, failed);
            if (singleCells(b, bChart, fluctuation).equals(singleCells(b, bChart, overlap))) {
                failed.add("the two properties give one colouring: the comparison cannot see the property");
            }
        } finally {
            // one structure selected for the close (the headless renderer cannot unselect one of two)
            RoundTrip.structures.clearActiveStructures();
            RoundTrip.structures.setActiveStructure(b.structure);
        }
        assertEquals("B's single-mode colour property", new ArrayList<String>(), failed);
    }

    /**
     * (apply 265, D; apply 264's review F8) The SNMV chart's cell is read only when the chart on screen is the tunnel's own
     * structure's: B with one active mode while A's SNMV is on screen (A is outp moved 0.5 A along x): B's tunnel takes
     * no colour from A's chart (the default colour, as with no chart); with B's own SNMV on screen, B's cells as today.
     */
    @Test
    public void zcSingleModeColouringReadsOnlyItsOwnStructuresChart() throws Exception {
        only("sd");
        ChartContextTest.Prepared b = prepare("maps_sd_b");
        ChartContextTest.Prepared a = prepareFrom("maps_sd_a", NetworkFixture.edited(NetworkFixture.outp(), "outp_shifted_x_sd",
                lines -> lines.stream().map(l -> (l.startsWith("ATOM") || l.startsWith("HETATM")) && l.length() >= 38
                ? l.substring(0, 30) + String.format(java.util.Locale.ROOT, "%8.3f", Double.parseDouble(l.substring(30, 38).trim()) + 0.5)
                + l.substring(38) : l).collect(Collectors.toList())));
        GenericProperty fluctuation = property(cz.caver.nma.properties.NMAPropertyID.SPHERE_FLUCTUATION);
        NetworkFixture.nma.setSelGenericPropByStruct(b.structure, fluctuation);
        NetworkFixture.nma.setSelGenericPropByStruct(a.structure, fluctuation);
        oneActiveMode(b);
        cz.caver.nma.NMADataset aChart = singleModeShown(a);
        List<String> failed = new ArrayList<>();
        if (aChart == null) {
            failed.add("A's SNMV is not the chart on screen");
        } else {
            // what B's tunnel took from A's chart before (A's cells at B's spheres and B's mode, in the selected A's property)
            if (singleCellsAt(b, aChart, fluctuation).equals(defaults(b))) {
                failed.add("A's chart gives B's spheres no colour: the comparison cannot see it");
            }
            compare("B's colours with A's SNMV on screen: none from A's chart", defaults(b), singleColours(b), failed);
        }
        cz.caver.nma.NMADataset bChart = singleModeShown(b);
        if (bChart == null) {
            failed.add("B's SNMV is not the chart on screen");
        } else {
            compare("B's colours with its own SNMV on screen, against its cells", singleCells(b, bChart, fluctuation),
                    singleColours(b), failed);
        }
        assertEquals("the SNMV chart B's tunnel is coloured from", new ArrayList<String>(), failed);
    }

    /**
     * (apply 265, D) One structure: its tunnel's single-mode colouring as before the colouring was made per structure,
     * bit for bit: its SNMV on screen, one active mode, its property: each sphere its chart cell in that property and the
     * chart's range.
     */
    @Test
    public void zdOneStructuresSingleModeColouringAsBefore() throws Exception {
        only("s1");
        ChartContextTest.Prepared b = prepare("maps_s1_b");
        GenericProperty fluctuation = property(cz.caver.nma.properties.NMAPropertyID.SPHERE_FLUCTUATION);
        NetworkFixture.nma.setSelGenericPropByStruct(b.structure, fluctuation);
        cz.caver.nma.NMADataset chart = singleModeShown(b);
        assertNotNull("its SNMV chart on screen", chart);
        List<String> failed = new ArrayList<>();
        List<String> cells = singleCells(b, chart, fluctuation);
        if (cells.equals(defaults(b))) {
            failed.add("its cells give no colour: the comparison cannot see them");
        }
        compare("one structure, its SNMV on screen", cells, singleColours(b), failed);
        assertEquals("one structure's single-mode colouring", new ArrayList<String>(), failed);
    }

    /** Mode 11 made the structure's one active mode (its combination dropped, as a click on one mode drops it). */
    private static NMA oneActiveMode(ChartContextTest.Prepared p) throws Exception {
        NMA mode = NetworkFixture.mode(p.result, 11);
        SwingUtilities.invokeAndWait(() -> NetworkFixture.nma.setActiveModeByStruct(p.structure, mode, false));
        assertTrue("one active mode, no combination", NetworkFixture.nma.getActiveCombinationByStruct(p.structure) == null
                && NetworkFixture.nma.getActiveModeByStruct(p.structure) == mode);
        return mode;
    }

    /** The structure selected, its SNMV computed and shown, mode 11 its one active mode: the SNMV chart on screen when
     * it is the structure's, else null. */
    private static cz.caver.nma.NMADataset singleModeShown(ChartContextTest.Prepared p) throws Exception {
        SwingUtilities.invokeAndWait(() -> RoundTrip.structures.setActiveStructure(p.structure));
        ChartStopTest.settle(ChartContextTest.snmv(p, 5f));
        ChartStopTest.waitForCharts();
        oneActiveMode(p);
        cz.caver.nma.NMADataset shown = (cz.caver.nma.NMADataset) NetworkFixture.nma.getDataset(NMADataType.NMA);
        return ChartContextTest.ownedBy(shown, p.structure) ? shown : null;
    }

    /** The colour the NMA strategy gives each sphere of the structure's tunnel, as bits (no overlay asked for). */
    private static List<String> singleColours(ChartContextTest.Prepared p) throws Exception {
        cz.caver.nma.renderer.TunnelNMAColoringStrategy s = strategy();
        List<String> rows = new ArrayList<>();
        List<javax.vecmath.Vector4f> spheres = spheres(p);
        for (int i = 0; i < spheres.size(); i++) {
            rows.add(i + "|" + bits(s.getColor(spheres.get(i), p.tunnel, null)));
        }
        return rows;
    }

    /** Each sphere's cell of the SNMV chart in the structure's active mode, in the property and the chart's range (the
     * default colour where there is no cell): the colouring of a chart of the structure's own. */
    private static List<String> singleCells(ChartContextTest.Prepared p, cz.caver.nma.NMADataset chart, GenericProperty prop) {
        return singleCellsAt(p, chart, prop);
    }

    /** As singleCells, for any chart: the cell at the structure's sphere index and its active mode's number. */
    private static List<String> singleCellsAt(ChartContextTest.Prepared p, cz.caver.nma.NMADataset chart, GenericProperty prop) {
        NMA mode = NetworkFixture.nma.getActiveModeByStruct(p.structure);
        org.jfree.data.Range range = chart.getPropertyValuesRange(
                cz.caver.visualization.properties.PropertyController_OLD.getDefault().getIdentifier(prop), false);
        List<String> rows = new ArrayList<>();
        for (int i = 0; i < spheres(p).size(); i++) {
            NMADataItem item = chart.getPair(new cz.caver.visualization.properties.PropertyValue_OLD((double) i),
                    new cz.caver.visualization.properties.PropertyValue_OLD((double) mode.getNumber()));
            rows.add(i + "|" + bits(item == null ? com.caversoft.color.Color.DEFAULT_COLOR : item.getColor(prop, range)));
        }
        return rows;
    }

    /** The default colour for each sphere of the structure's tunnel. */
    private static List<String> defaults(ChartContextTest.Prepared p) {
        List<String> rows = new ArrayList<>();
        for (int i = 0; i < spheres(p).size(); i++) {
            rows.add(i + "|" + bits(com.caversoft.color.Color.DEFAULT_COLOR));
        }
        return rows;
    }

    /**
     * (apply 265, review C1) A cached overlay's range does not come back after an invalidate that runs between the cache
     * hit's read of the range and its write of the structure's range: the range map by key is replaced for the test by
     * one whose read of B's key runs B's invalidate first (as another thread would at that moment); after the hit, B has
     * no range and no range key.
     */
    @Test
    public void zhCacheHitPutsNoRangeBackAfterAnInvalidate() throws Exception {
        only("ch");
        ChartContextTest.Prepared b = prepare("maps_ch_b");
        RoundTrip.structures.setActiveStructure(b.structure);
        NetworkFixture.nma.invalidateComboOverlay();
        Map<Integer, NMADataItem> first = cachedOverlay(b);
        assertNotNull("B's overlay", first);
        String prefix = System.identityHashCode(b.structure) + "_";
        Field f = cz.caver.nma.NMAController.class.getDeclaredField("comboOverlayRangeByKey");
        f.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<String, org.jfree.data.Range> original = (Map<String, org.jfree.data.Range>) f.get(NetworkFixture.nma);
        AtomicBoolean fired = new AtomicBoolean();
        Structure s = b.structure;
        Map<String, org.jfree.data.Range> hooked = new java.util.concurrent.ConcurrentHashMap<String, org.jfree.data.Range>(original) {
            @Override
            public org.jfree.data.Range get(Object k) {
                org.jfree.data.Range r = super.get(k);
                if (String.valueOf(k).startsWith(prefix) && fired.compareAndSet(false, true)) {
                    NetworkFixture.nma.invalidateComboOverlay(s);
                }
                return r;
            }
        };
        List<String> failed = new ArrayList<>();
        f.set(NetworkFixture.nma, hooked);
        try {
            NetworkFixture.nma.getComboOverlayForTunnel(b.structure, b.tunnel);
        } finally {
            f.set(NetworkFixture.nma, original);
        }
        if (!fired.get()) {
            failed.add("the cache hit read no range of B: the test cannot see the window");
        }
        if (NetworkFixture.nma.getComboOverlayRange(b.structure) != null) {
            failed.add("B's range came back after the invalidate: " + NetworkFixture.nma.getComboOverlayRange(b.structure));
        }
        if (keysWithPrefix("comboOverlayRangeByStruct", prefix) != 0) {
            failed.add("a range key of B is left");
        }
        assertEquals("a cache hit beside an invalidate", new ArrayList<String>(), failed);
    }

    /**
     * (apply 265, review C2) An overlay that waited for its structure's trajectory goes on with its own token: a trajectory
     * task held open for B, B's overlay asked for (it waits), the pending map replaced for the test by one whose
     * putIfAbsent of B's key runs B's invalidate first (as another thread would between a re-trigger's two steps), the
     * trajectory then ended: the overlay goes on without a second put of its key, and is computed and stored; had a
     * second put come, nothing of B may be stored after the invalidate it let through.
     */
    @Test
    public void ziOverlayAfterATrajectoryGoesOnWithItsToken() throws Exception {
        only("ct");
        ChartContextTest.Prepared b = prepare("maps_ct_b");
        RoundTrip.structures.setActiveStructure(b.structure);
        NetworkFixture.nma.invalidateComboOverlay();
        String prefix = System.identityHashCode(b.structure) + "_";
        Structure s = b.structure;
        Field tf = cz.caver.nma.NMAController.class.getDeclaredField("activeTrajectoryTasks");
        tf.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<Structure, java.util.concurrent.CompletableFuture<?>> tasks
                = (Map<Structure, java.util.concurrent.CompletableFuture<?>>) tf.get(NetworkFixture.nma);
        java.util.concurrent.CompletableFuture<Void> trajectory = new java.util.concurrent.CompletableFuture<>();
        Field pf = cz.caver.nma.NMAController.class.getDeclaredField("pendingComboOverlays");
        pf.setAccessible(true);
        Object original = pf.get(NetworkFixture.nma);
        AtomicBoolean fired = new AtomicBoolean();
        List<String> failed = new ArrayList<>();
        tasks.put(s, trajectory);
        try {
            assertTrue("the overlay waits for the trajectory", NetworkFixture.nma.getComboOverlayForTunnel(s, b.tunnel) == null);
            assertEquals("its key pending", 1, keysWithPrefix("pendingComboOverlays", prefix));
            @SuppressWarnings("unchecked")
            Map<String, Object> hooked = new java.util.concurrent.ConcurrentHashMap<String, Object>((Map<String, Object>) original) {
                @Override
                public Object putIfAbsent(String k, Object v) {
                    if (k.startsWith(prefix) && fired.compareAndSet(false, true)) {
                        NetworkFixture.nma.invalidateComboOverlay(s);
                    }
                    return super.putIfAbsent(k, v);
                }
            };
            pf.set(NetworkFixture.nma, hooked);
            tasks.remove(s, trajectory);
            trajectory.complete(null);
            long end = System.currentTimeMillis() + 120_000;
            while (keysWithPrefix("pendingComboOverlays", prefix) > 0 && System.currentTimeMillis() < end) {
                Thread.sleep(50);
            }
            for (Thread t : Thread.getAllStackTraces().keySet()) {
                if (("ComboOverlay-" + s.getName()).equals(t.getName())) {
                    t.join(300_000);
                }
            }
            if (fired.get()) {
                failed.add("the overlay put its key a second time after the trajectory (an invalidate could come between)");
                for (String field : new String[]{"comboOverlayCache", "comboOverlayRangeByKey", "comboOverlayRangeByStruct"}) {
                    int n = keysWithPrefix(field, prefix);
                    if (n > 0) {
                        failed.add(n + " keys of B in " + field + " stored after the invalidate");
                    }
                }
            } else if (keysWithPrefix("comboOverlayCache", prefix) != 1) {
                failed.add("the overlay did not go on after the trajectory (" + keysWithPrefix("comboOverlayCache", prefix)
                        + " cached)");
            }
        } finally {
            pf.set(NetworkFixture.nma, original);
            tasks.remove(s, trajectory);
            trajectory.complete(null);
        }
        assertEquals("an overlay after a trajectory", new ArrayList<String>(), failed);
    }

    /**
     * (apply 267, A) A Single NMA chart colours only the tunnel it was computed for: B's chart for its first tunnel, B with
     * one active mode, a second tunnel of B (the case study's tunnel 1): the second tunnel takes no cell of that chart (the
     * default colour, as a tunnel with no chart); the first colours from the chart's cells, as before.
     */
    @Test
    public void zmSingleModeChartColoursOnlyItsOwnTunnel() throws Exception {
        only("st");
        ChartContextTest.Prepared b = prepare("maps_st_b");
        GenericProperty fluctuation = property(cz.caver.nma.properties.NMAPropertyID.SPHERE_FLUCTUATION);
        NetworkFixture.nma.setSelGenericPropByStruct(b.structure, fluctuation);
        cz.caver.nma.NMADataset chart = singleModeShown(b);
        assertNotNull("B's SNMV chart on screen", chart);
        ChartContextTest.Prepared second = secondTunnel(b);
        List<String> failed = new ArrayList<>();
        if (singleCellsAt(second, chart, fluctuation).equals(defaults(second))) {
            failed.add("the first tunnel's chart gives the second tunnel's spheres no colour: the comparison cannot see it");
        }
        compare("the second tunnel, the first tunnel's chart on screen: no cell of it", defaults(second), singleColours(second),
                failed);
        compare("the first tunnel, its own chart", singleCells(b, chart, fluctuation), singleColours(b), failed);
        assertEquals("a Single NMA chart and a second tunnel", new ArrayList<String>(), failed);
    }

    /**
     * (apply 267, A) A Combine NMA chart's column colours only the tunnel the chart was computed for: B's CNMV for its first
     * tunnel on screen, a column selected, a second tunnel of B: the second tunnel takes its own overlay with the column's
     * signs (as a structure with no chart of its own on screen); the first colours from the chart's cells, as before.
     */
    @Test
    public void znCombinedChartColumnColoursOnlyItsOwnTunnel() throws Exception {
        only("cu");
        ChartContextTest.Prepared b = prepare("maps_cu_b");
        GenericProperty fluctuation = property(cz.caver.nma.properties.NMAPropertyID.SPHERE_FLUCTUATION);
        NetworkFixture.nma.setSelGenericPropCombinedByStruct(b.structure, fluctuation);
        RoundTrip.structures.setActiveStructure(b.structure);
        ChartStopTest.settle(ChartContextTest.cnmv(b, 5f));
        ChartStopTest.waitForCharts();
        List<String> failed = new ArrayList<>();
        if (!b.structure.equals(chartStructure())) {
            failed.add("B's CNMV is not the chart on screen");
        }
        columnSelected(b);
        assertNotNull("the first tunnel's overlay with the column", cachedOverlay(b));
        ChartContextTest.Prepared second = secondTunnel(b);
        Map<Integer, NMADataItem> own = cachedOverlay(second);
        assertNotNull("the second tunnel's own overlay with the column", own);
        List<String> got = colours(second);
        org.jfree.data.Range range = NetworkFixture.nma.getComboOverlayRange(b.structure);
        List<String> expected = expectedColours(second, own, fluctuation, range);
        if (expected.equals(cellColours(second, fluctuation))) {
            failed.add("the first tunnel's cells give the second tunnel its own overlay's colours: the comparison cannot see it");
        }
        compare("the second tunnel, the first tunnel's CNMV on screen: its own overlay with the column", expected, got, failed);
        compare("the first tunnel, its own chart's cells", cellColours(b, fluctuation), colours(b), failed);
        assertEquals("a Combine NMA column and a second tunnel", new ArrayList<String>(), failed);
    }

    /**
     * (apply 267, the review's T1-1) A Combine NMA chart kept on screen after the active tunnel changed colours only the
     * tunnel it was computed for: B's CNMV for its first tunnel, a column selected, then the second tunnel made active as
     * the window's tunnel list makes it (the chart stays on screen): the first tunnel keeps the chart's cells, the second
     * takes its own overlay with the column's signs. A computed CNMV chart's cells name no tunnel.
     */
    @Test
    public void zoKeptCombinedChartColoursItsOwnTunnelAfterATunnelSwitch() throws Exception {
        only("cv");
        ChartContextTest.Prepared b = prepare("maps_cv_b");
        GenericProperty fluctuation = property(cz.caver.nma.properties.NMAPropertyID.SPHERE_FLUCTUATION);
        NetworkFixture.nma.setSelGenericPropCombinedByStruct(b.structure, fluctuation);
        RoundTrip.structures.setActiveStructure(b.structure);
        ChartStopTest.settle(ChartContextTest.cnmv(b, 5f));
        ChartStopTest.waitForCharts();
        List<String> failed = new ArrayList<>();
        columnSelected(b);
        assertNotNull("the first tunnel's overlay with the column", cachedOverlay(b));
        ChartContextTest.Prepared second = secondTunnel(b);
        NetworkFixture.nma.setUpdatingTunnelsFromUI(true);
        try {
            NetworkFixture.nma.setActiveTunnel(second.tunnel, true);
        } finally {
            NetworkFixture.nma.setUpdatingTunnelsFromUI(false);
        }
        SwingUtilities.invokeAndWait(() -> {
        });
        ChartStopTest.waitForCharts();
        if (NetworkFixture.nma.getActiveTunnelByStruct(b.structure) != second.tunnel) {
            failed.add("the second tunnel is not the active one: the test cannot see the switch");
        }
        if (!b.structure.equals(chartStructure())) {
            failed.add("B's CNMV is no longer the chart on screen: the test cannot see a kept chart");
        }
        Map<Integer, NMADataItem> own = cachedOverlay(second);
        assertNotNull("the second tunnel's own overlay with the column", own);
        org.jfree.data.Range range = NetworkFixture.nma.getComboOverlayRange(b.structure);
        compare("the second tunnel, active now, the first tunnel's CNMV kept on screen: its own overlay",
                expectedColours(second, own, fluctuation, range), colours(second), failed);
        compare("the first tunnel, no longer active, its own chart's cells", cellColours(b, fluctuation), colours(b), failed);
        assertEquals("a kept Combine NMA chart after a tunnel switch", new ArrayList<String>(), failed);
    }

    /**
     * (apply 267, the review's T2-2) A tunnel that belongs to no run's result colours without an exception (Tunnel.equals
     * reads the result): zn's chart and column, the first tunnel's result taken away for the calls, given back after:
     * its spheres take the chart's cells.
     */
    @Test
    public void zpTunnelWithoutAResultColoursWithoutAnException() throws Exception {
        only("cw");
        ChartContextTest.Prepared b = prepare("maps_cw_b");
        GenericProperty fluctuation = property(cz.caver.nma.properties.NMAPropertyID.SPHERE_FLUCTUATION);
        NetworkFixture.nma.setSelGenericPropCombinedByStruct(b.structure, fluctuation);
        RoundTrip.structures.setActiveStructure(b.structure);
        ChartStopTest.settle(ChartContextTest.cnmv(b, 5f));
        ChartStopTest.waitForCharts();
        List<String> failed = new ArrayList<>();
        columnSelected(b);
        assertNotNull("the first tunnel's overlay with the column", cachedOverlay(b));
        List<String> expected = cellColours(b, fluctuation);
        cz.caver.nma.renderer.TunnelNMAColoringStrategy s = strategy();
        List<javax.vecmath.Vector4f> spheres = spheres(b);
        List<String> got = new ArrayList<>();
        com.caversoft.tunnel.model.TunnelResult result = b.tunnel.getTunnelResult();
        b.tunnel.setTunnelResult(null);
        try {
            for (int i = 0; i < spheres.size(); i++) {
                got.add(i + "|" + bits(s.getColor(spheres.get(i), b.tunnel, null)));
            }
        } catch (RuntimeException e) {
            got.add("an exception: " + e);
        } finally {
            b.tunnel.setTunnelResult(result);
        }
        compare("the first tunnel without a result, its chart's cells", expected, got, failed);
        assertEquals("a tunnel without a result", new ArrayList<String>(), failed);
    }

    /** A second tunnel of the structure: the case study's tunnel 1, from its profile in the frozen case study's table. */
    @SuppressWarnings("unchecked")
    private static ChartContextTest.Prepared secondTunnel(ChartContextTest.Prepared p) throws Exception {
        java.io.File profiles = new java.io.File(NetworkFixture.suite(),
                "NMA/test/txte_case_study/data/frozen/out_20260815230618_outp/analysis/tunnel_profiles.csv");
        Method read = cz.caver.nma.batch.AllAtomGateEstimatorOracleTest.class.getDeclaredMethod("readProfile", java.io.File.class,
                int.class);
        read.setAccessible(true);
        List<javax.vecmath.Vector4f> spheres = (List<javax.vecmath.Vector4f>) read.invoke(null, profiles, 1);
        ChartContextTest.Prepared q = new ChartContextTest.Prepared();
        q.structure = p.structure;
        q.result = p.result;
        q.tunnel = NetworkFixture.tunnel(p.structure, "tun_cl_001_1", spheres);
        q.tunnel.setTunnelResult(new com.caversoft.tunnel.model.TunnelResult());
        assertTrue("two tunnels of one structure", q.tunnel.getInternalId() != p.tunnel.getInternalId() && !spheres.isEmpty());
        return q;
    }

}
