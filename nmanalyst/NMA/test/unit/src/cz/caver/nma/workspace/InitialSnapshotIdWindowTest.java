package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import cz.caver.nma.NMAController;
import cz.caver.nma.batch.AllAtomGateEstimator;
import cz.caver.nma.gui.correlation.CorrelationDataItem;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector3f;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * After the first trajectory of a session is shown, and before any new request, the computations that read the
 * shared initial snapshot id take the positions the modes were computed on, as in a fresh session: the id is the
 * shown frames' zero-coefficient frame, not the request-time 0 (the -A frame). On outp: a structure with no trajectory
 * (fresh) against one after its first trajectory (mode 7), the same computations on each.
 */
public class InitialSnapshotIdWindowTest {

    private static final String RUN_END = "Runnable execution finished";
    private static NMAController nma;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        nma = NetworkFixture.nma;
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    private static void record(String line) {
        System.out.println("WINDOW|" + line);
    }

    private static int lines(String fragment) {
        String all = RoundTrip.linesWith(fragment);
        return all.isEmpty() ? 0 : all.split("\n").length;
    }

    private static void waitForRun(int ends) throws Exception {
        long end = System.currentTimeMillis() + 300_000;
        while (lines(RUN_END) < ends + 1 && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        assertTrue("the trajectory run did not end", lines(RUN_END) >= ends + 1);
        Field f = NMAController.class.getDeclaredField("activeTrajectoryTasks");
        f.setAccessible(true);
        Collection<?> running = ((Map<?, ?>) f.get(nma)).keySet();
        long until = System.currentTimeMillis() + 120_000;
        while (!running.isEmpty() && System.currentTimeMillis() < until) {
            Thread.sleep(20);
        }
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    /** What the computations that read the shared id give on one structure. */
    private static final class Results {

        int id;
        List<Vector3f> atId = new ArrayList<>();
        List<Double> eigenvalues;
        List<List<Vector3f>> modes = new ArrayList<>();
        Map<String, Float> correlations = new HashMap<>();
        List<Vector3f> gateReference = new ArrayList<>();
        List<List<Vector3f>> sweep;
    }

    private static List<Vector3f> copy(List<Vector3f> in) {
        List<Vector3f> out = new ArrayList<>(in.size());
        for (Vector3f v : in) {
            out.add(v == null ? null : new Vector3f(v));
        }
        return out;
    }

    private static Results compute(Structure s, NMAResult result) throws Exception {
        Results r = new Results();
        r.id = nma.getActiveInitialStructureSnapshotIdByStruct(s);
        // the input every reader takes: the positions at the shared id (Suggest, the SNMV and CNMV charts read them)
        r.atId = copy(s.getAtomPositions().getSnapshot(r.id));
        // a new NMA (NMAController.compNormalModes reads its C-alpha positions at the id)
        NMAResult again = nma.compNormalModes(s);
        r.eigenvalues = new ArrayList<>(again.getNMAs().getEigenvalues());
        for (int number = 7; number <= 12; number++) {
            r.modes.add(copy(NetworkFixture.mode(again, number).getModeArrayList()));
        }
        // the correlations of the structure's modes (compCorrs reads the positions at the id)
        CorrelationDataset dataset = NetworkFixture.correlations(result, NetworkFixture.chosenChains(s));
        for (CorrelationDataItem item : dataset.getDataItems()) {
            r.correlations.put(item.getDataItemID(), item.getCorrelation());
        }
        // the gate ranking's all-atom reference (SignScanBatch.computeGateRanking passes the id)
        Map<Atom, Vector3f> reference = AllAtomGateEstimator.buildAllAtomReference(s, r.id, nma);
        for (Atom a : s.getAtoms()) {
            Vector3f p = reference.get(a);
            r.gateReference.add(p == null ? null : new Vector3f(p));
        }
        // a sweep no request owns (the gate ranking's and the batches' kind), last: it writes the shared id at its start
        List<String> names = NetworkFixture.chosenChains(s);
        ModeTrajectory free = new ModeTrajectory.Builder(s, null).chains(s.getChains().stream()
                .filter(c -> names.contains(c.getIdentifier())).collect(Collectors.toList())).amplitude(5f).build();
        LinkedHashSet<NMA> eight = new LinkedHashSet<>();
        eight.add(NetworkFixture.mode(result, 8));
        r.sweep = new ArrayList<>();
        for (List<Vector3f> frame : free.compTrajectoryUnified(eight, null).getSnapshots()) {
            r.sweep.add(copy(frame));
        }
        return r;
    }

    private static double dist(Vector3f a, Vector3f b) {
        if (a == null || b == null) {
            return a == b ? 0 : Double.POSITIVE_INFINITY;
        }
        double dx = a.x - b.x, dy = a.y - b.y, dz = a.z - b.z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static double largest(List<Vector3f> a, List<Vector3f> b) {
        if (a.size() != b.size()) {
            return Double.NaN;
        }
        double largest = 0;
        for (int i = 0; i < a.size(); i++) {
            largest = Math.max(largest, dist(a.get(i), b.get(i)));
        }
        return largest;
    }

    /** A mode's vectors are equal up to their sign: the smaller of the two differences. */
    private static double largestUpToSign(List<Vector3f> a, List<Vector3f> b) {
        List<Vector3f> negated = new ArrayList<>(b.size());
        for (Vector3f v : b) {
            Vector3f n = new Vector3f(v);
            n.negate();
            negated.add(n);
        }
        return Math.min(largest(a, b), largest(a, negated));
    }

    private static boolean bitEqual(List<Vector3f> a, List<Vector3f> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            Vector3f p = a.get(i), q = b.get(i);
            if (p == null || q == null) {
                if (p != q) {
                    return false;
                }
                continue;
            }
            if (Float.floatToIntBits(p.x) != Float.floatToIntBits(q.x) || Float.floatToIntBits(p.y) != Float.floatToIntBits(q.y)
                    || Float.floatToIntBits(p.z) != Float.floatToIntBits(q.z)) {
                return false;
            }
        }
        return true;
    }

    private static final Map<Structure, NMAResult> RESULTS = new HashMap<>();

    private static Structure prepared(String name) throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outp(), name);
        NMAResult result = NetworkFixture.modes(s);
        RESULTS.put(s, result);
        List<String> names = NetworkFixture.chosenChains(s);
        nma.getInitialPositionMapByStruct(s, 0);
        nma.addActiveModeTrajectorySet(s, new ModeTrajectory.Builder(s, null).chains(s.getChains().stream()
                .filter(c -> names.contains(c.getIdentifier())).collect(Collectors.toList())).amplitude(5f).build());
        return s;
    }

    @Test
    public void afterAFirstTrajectoryTheReadersTakeTheNmaPositions() throws Exception {
        Structure fresh = prepared("window_fresh");
        NMAResult freshResult = RESULTS.get(fresh);
        List<Vector3f> reference = copy(fresh.getAtomPositions().getSnapshot(0));
        Results f = compute(fresh, freshResult);
        NetworkFixture.close(fresh);

        Structure shown = prepared("window_shown");
        NMAResult shownResult = RESULTS.get(shown);
        int ends = lines(RUN_END);
        nma.setActiveModeByStruct(shown, NetworkFixture.mode(shownResult, 7), false);
        nma.computeTraj(shown);
        waitForRun(ends);
        int idAfterShown = nma.getActiveInitialStructureSnapshotIdByStruct(shown);
        double frameFromReference = idAfterShown < shown.getSnapshotCount()
                ? largest(copy(shown.getAtomPositions().getSnapshot(idAfterShown)), reference) : Double.NaN;
        Results w = compute(shown, shownResult);
        NetworkFixture.close(shown);

        double eigen = 0;
        for (int i = 0; i < Math.min(f.eigenvalues.size(), w.eigenvalues.size()); i++) {
            eigen = Math.max(eigen, Math.abs(f.eigenvalues.get(i) - w.eigenvalues.get(i)));
        }
        double modes = 0;
        boolean modesBitEqual = true;
        for (int i = 0; i < f.modes.size(); i++) {
            modes = Math.max(modes, largestUpToSign(f.modes.get(i), w.modes.get(i)));
            modesBitEqual &= bitEqual(f.modes.get(i), w.modes.get(i));
        }
        double correlations = 0;
        for (Map.Entry<String, Float> e : f.correlations.entrySet()) {
            Float other = w.correlations.get(e.getKey());
            correlations = Math.max(correlations, other == null ? Double.POSITIVE_INFINITY : Math.abs(e.getValue() - other));
        }
        double sweep = 0;
        boolean sweepBitEqual = f.sweep.size() == w.sweep.size();
        for (int i = 0; i < Math.min(f.sweep.size(), w.sweep.size()); i++) {
            sweep = Math.max(sweep, largest(f.sweep.get(i), w.sweep.get(i)));
            sweepBitEqual &= bitEqual(f.sweep.get(i), w.sweep.get(i));
        }
        boolean eigenBitEqual = f.eigenvalues.equals(w.eigenvalues);
        record("id after the first trajectory: " + idAfterShown + " (frames " + w.sweep.size() + "); its frame from the"
                + String.format(" NMA's positions: %.6f A", frameFromReference));
        record(String.format("positions at the id (Suggest, SNMV, CNMV, ... read them): largest %.6f A, bit-equal %s",
                largest(f.atId, w.atId), bitEqual(f.atId, w.atId)));
        record(String.format("a new NMA: eigenvalues largest %.3e (of %d), bit-equal %s; modes 7-12 largest %.3e (up to sign),"
                + " bit-equal %s", eigen, f.eigenvalues.size(), eigenBitEqual, modes, modesBitEqual));
        record(String.format("correlations: largest %.3e over %d pairs", correlations, f.correlations.size()));
        record(String.format("gate ranking's all-atom reference: largest %.6f A, bit-equal %s",
                largest(f.gateReference, w.gateReference), bitEqual(f.gateReference, w.gateReference)));
        record(String.format("a sweep no request owns (mode 8): largest %.6f A, bit-equal %s", sweep, sweepBitEqual));

        assertEquals("the shared id after a first trajectory is its zero-coefficient frame", 4, idAfterShown);
        assertTrue("that frame holds the NMA's positions: " + frameFromReference, frameFromReference <= 0.001);
        assertTrue("the positions at the id are the fresh session's", largest(f.atId, w.atId) <= 0.001);
        assertTrue("a new NMA is the fresh session's: eigenvalues " + eigen, eigenBitEqual);
        assertTrue("a new NMA is the fresh session's: modes " + modes, modesBitEqual);
        assertEquals("the correlations are the fresh session's", 0.0, correlations, 0.0);
        assertTrue("the gate ranking's reference is the fresh session's",
                largest(f.gateReference, w.gateReference) <= 0.001);
        assertTrue("a sweep no request owns is the fresh session's: " + sweep, sweepBitEqual);
    }
}
