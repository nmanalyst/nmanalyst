package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.nma.NMAConfiguration;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataItem;
import cz.caver.nma.NMADataset;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.TunnelChartResult;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector4f;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.util.Lookup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * A swept tunnel's reference after a reopen whose frames are not saved (above the atom limit) and are rebuilt from the
 * record: the load may resolve the reference while the structure still shows one frame. On outp, the case study's tunnel
 * (active) and a part of it in one set; mode 7's trajectory sweeps the active tunnel (and, with "Apply to all tunnels of
 * the active tunnel's set" on, the part too); a save that keeps no frames; the reopen; the swept tunnel made active; a
 * trajectory of mode 8, or of mode 7 again; then that tunnel's SNMV chart. The same steps without the save and the
 * reopen give the oracle. Two more cases read the reference before any trajectory: the active tunnel made active and its
 * SNMV chart computed at once after the reopen, once with its frames rebuilt and once with its frames saved (outp is
 * under the atom limit, the usual workflow). Asserted: the tunnel's snapshot at frame 4 (a zero-coefficient frame) holds the spheres it had
 * before any trajectory; its 17 snapshots equal the oracle's; its SNMV chart's values equal the oracle's. Both within
 * TOLERANCE: the reopened modes are read back from the workspace's text file, written with 6 decimals, so the reopened
 * frames differ from the oracle's by about 1e-5 A at most, while a sweep from a wrong reference (snapshot 0, the -A end
 * of mode 7) moves spheres by tenths of an angstrom. Three more cases read, after the reopen with its frames rebuilt and
 * before any trajectory, the other readers of that reference instead of the SNMV chart: the active tunnel's CNMV chart,
 * the gate-opening ranking's table and the lining residues (the combination of modes 7 to 12 chosen just before, in both runs); each
 * equal to the oracle's, numbers within TOLERANCE for the same reason. Lines start with "Q1REF|".
 */
public class RebuiltReopenReferenceTest {

    /** A, and the SNMV chart's values in their own units: see the class comment. */
    static final double TOLERANCE = 1e-3;
    private static NMAController nma;
    private static TunnelController tunnels;

    @BeforeClass
    public static void install() throws Exception {
        OtherTunnelsTableTest.install();
        nma = NetworkFixture.nma;
        tunnels = Lookup.getDefault().lookup(TunnelController.class);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        OtherTunnelsTableTest.uninstall();
    }

    @After
    public void clean() throws Exception {
        new OtherTunnelsTableTest().clean();
    }

    static void line(String s) {
        System.out.println("Q1REF|" + s);
    }

    /** What one run of the steps left: the tunnel's spheres before any trajectory, its frames and its SNMV chart. */
    static final class Outcome {

        String own;
        Map<Integer, String> frames;
        List<double[]> snmv;
        List<String> read;
    }

    @Test
    public void theActiveTunnel_mode8() throws Exception {
        compare(false, 8, true);
    }

    @Test
    public void theActiveTunnel_mode7Again() throws Exception {
        compare(false, 7, true);
    }

    @Test
    public void aTunnelSweptByTheAllTunnelsTrajectory_mode8() throws Exception {
        compare(true, 8, true);
    }

    @Test
    public void aTunnelSweptByTheAllTunnelsTrajectory_mode7Again() throws Exception {
        compare(true, 7, true);
    }

    /** The reference read before any trajectory after the reopen: the SNMV chart computed at once (frames rebuilt). */
    @Test
    public void theActiveTunnel_chartBeforeAnyTrajectory() throws Exception {
        compare(false, null, true);
    }

    /** The same after a reopen whose frames were saved (outp is under the atom limit): the usual workflow. */
    @Test
    public void theActiveTunnel_chartBeforeAnyTrajectory_framesSaved() throws Exception {
        compare(false, null, false);
    }

    /** The active tunnel's CNMV chart, computed at once after a reopen whose frames are rebuilt. */
    @Test
    public void theActiveTunnel_cnmvChartBeforeAnyTrajectory() throws Exception {
        compareReader("cnmv");
    }

    /** The gate-opening ranking's table, computed at once after a reopen whose frames are rebuilt. */
    @Test
    public void theActiveTunnel_gateRankingBeforeAnyTrajectory() throws Exception {
        compareReader("ranking");
    }

    /** The active tunnel's lining residues, selected at once after a reopen whose frames are rebuilt. */
    @Test
    public void theActiveTunnel_liningResiduesBeforeAnyTrajectory() throws Exception {
        compareReader("lining");
    }

    /** One reader of the reference after a rebuilt reopen and no trajectory, against the same steps without them. */
    void compareReader(String reader) throws Exception {
        String tag = "q1-active-none-" + reader;
        Outcome oracle = steps(tag, false, null, false, true, reader);
        clean();
        Outcome got = steps(tag, false, null, true, true, reader);
        double most = 0;
        String first = null;
        for (int i = 0; i < Math.max(oracle.read.size(), got.read.size()); i++) {
            String a = i < oracle.read.size() ? oracle.read.get(i) : "none";
            String b = i < got.read.size() ? got.read.get(i) : "none";
            double d = apart(a, b);
            most = Math.max(most, d);
            if (d > TOLERANCE && first == null) {
                first = "row " + i + ": oracle " + a + " | reopened " + b;
            }
        }
        line(tag + "|" + reader + " rows oracle " + oracle.read.size() + ", reopened " + got.read.size()
                + ", largest difference " + fmt(most) + (first == null ? "" : "; first beyond " + TOLERANCE + ": " + first));
        assertTrue(tag + ": oracle has rows", !oracle.read.isEmpty());
        assertEquals(tag + ": rows", oracle.read.size(), got.read.size());
        assertTrue(tag + ": within " + TOLERANCE + " of the oracle's, largest " + fmt(most) + (first == null ? "" : "; " + first),
                most <= TOLERANCE);
    }

    /** Two rows' largest numeric difference; infinite when a word differs or the rows' shapes differ. */
    static double apart(String a, String b) {
        String[] x = a.split(" ");
        String[] y = b.split(" ");
        if (x.length != y.length) {
            return Double.POSITIVE_INFINITY;
        }
        double most = 0;
        for (int i = 0; i < x.length; i++) {
            if (x[i].equals(y[i])) {
                continue;
            }
            try {
                most = Math.max(most, Math.abs(Double.parseDouble(x[i]) - Double.parseDouble(y[i])));
            } catch (NumberFormatException word) {
                return Double.POSITIVE_INFINITY;
            }
        }
        return most;
    }

    /** The reader's result as rows of words and numbers (6 decimals). */
    @SuppressWarnings("unchecked")
    static List<String> read(String reader, Structure s, NMAResult result, Tunnel t) throws Exception {
        List<String> rows = new ArrayList<>();
        int from = RoundTrip.log.lines.size();
        if (!"lining".equals(reader)) {
            // the mode 7 trajectory made mode 7 the active mode: the combination is chosen now, as a user would
            nma.addModeInActiveCombinationOrCreate(s, TunnelSetsSharingCaverIdTest.six(result));
        }
        if ("cnmv".equals(reader)) {
            nma.setCnmvChartAmplitude(ChartStopTest.CNMV_AMPLITUDE);
            nma.setModeSliderValue(ChartStopTest.MODE_RANGE);
            nma.testModeExploration(s, true);
            ChartStopTest.settle(nma.computeCompositionChart_2(result, t));
            Field f = NMAController.class.getDeclaredField("chartCacheManager");
            f.setAccessible(true);
            Object cache = f.get(nma);
            java.lang.reflect.Method map = cache.getClass().getMethod("getCnmvDatasetsMap");
            map.setAccessible(true);
            for (Map.Entry<TunnelChartResult, NMADataset> e : ((Map<TunnelChartResult, NMADataset>) map.invoke(cache)).entrySet()) {
                for (Object o : e.getKey().getTunnel() == t ? e.getValue().getDataItems() : new ArrayList<>()) {
                    NMADataItem item = (NMADataItem) o;
                    rows.add(item.getSphereId(s) + " " + fmt(item.getRmsd()) + " " + fmt(item.getSphereOverlap()) + " "
                            + fmt(item.getSphereRadius()) + " " + fmt(item.getSphereRadiusChange()) + " " + fmt(item.getSphereFluctuation()));
                }
            }
        } else if ("ranking".equals(reader)) {
            nma.setGateScanTableByStruct(s, null);
            Class<?> batch = Class.forName("cz.caver.nma.batch.SignScanBatch");
            java.lang.reflect.Constructor<?> newRun = Class.forName("cz.caver.nma.batch.SignScanBatch$RankingRun").getDeclaredConstructor();
            newRun.setAccessible(true);
            LocaleWritersTest.declared(batch, "computeGateRanking").invoke(null, nma, s, t, nma.getActiveCombinationByStruct(s),
                    null, newRun.newInstance());
            cz.caver.nma.GateScanTable table = nma.getGateScanTableByStruct(s);
            for (cz.caver.nma.StorableGateScanRow r : table == null ? new ArrayList<cz.caver.nma.StorableGateScanRow>() : table.getRows()) {
                rows.add(r.key + " " + num(r.peakCoeff) + " " + num(r.gateRadius) + " " + num(r.openingPct) + " " + r.constraintAtom
                        + " " + r.inLining + " " + r.windowEdge + " " + r.cleanInWindow + " " + r.run);
            }
        } else {
            // selectActiveTunnelLiningResidues's own computation (NMAController 11507): its selection that follows needs
            // the renderer, which a test JVM has not, so the residues are read as it reads them, with its reference
            nma.testModeExploration(s, false);
            Tunnel explored = nma.getOrCreateModeExploration(s, false).getTunnel();
            for (com.caversoft.structure.primary.Residue r : new cz.caver.asymmetric.search.LiningResidues().getResidues(t.getStructure(),
                    t, nma.getActiveInitialTunnelSnapshotIdByTunnel(explored))) {
                rows.add(r.getChain().getIdentifier() + ":" + r.getSequenceNumber());
            }
            java.util.Collections.sort(rows);
            line(reader + "|the explored tunnel is the active one: " + (explored == t) + ", reference "
                    + nma.getActiveInitialTunnelSnapshotIdByTunnel(explored));
        }
        for (String l : new ArrayList<>(RoundTrip.log.lines.subList(from, RoundTrip.log.lines.size()))) {
            if (l.startsWith("WARN") || l.startsWith("ERROR") || l.startsWith("FATAL")) {
                line(reader + "|log|" + l);
            }
        }
        return rows;
    }

    static String num(Double d) {
        return d == null ? "null" : fmt(d);
    }

    /** mode: the trajectory computed after the tunnel is made active (null: none); rebuilt: the save keeps no frames. */
    void compare(boolean sweptByAll, Integer mode, boolean rebuilt) throws Exception {
        String tag = "q1-" + (sweptByAll ? "part" : "active") + (mode == null ? "-none" : "-m" + mode)
                + (rebuilt ? "" : "-saved");
        Outcome oracle = steps(tag, sweptByAll, mode, false, rebuilt);
        clean();
        Outcome got = steps(tag, sweptByAll, mode, true, rebuilt);
        double framesMax = largest(oracle.frames, got.frames);
        double chartMax = largestRow(oracle.snmv, got.snmv);
        line(tag + "|frame 4 holds the spheres of before any trajectory: oracle " + oracle.own.equals(oracle.frames.get(4))
                + ", reopened " + got.own.equals(got.frames.get(4)) + "; ids oracle " + oracle.frames.keySet().size()
                + ", reopened " + got.frames.keySet().size() + "; largest sphere difference " + fmt(framesMax)
                + "; SNMV rows oracle " + oracle.snmv.size() + ", reopened " + got.snmv.size() + ", largest difference "
                + fmt(chartMax));
        String[] columns = {"mode", "sphere id", "RMSD", "overlap", "radius", "radius change", "fluctuation"};
        int shown = 0;
        int differing = 0;
        for (int i = 0; i < Math.min(oracle.snmv.size(), got.snmv.size()); i++) {
            for (int k = 0; k < columns.length; k++) {
                double a = oracle.snmv.get(i)[k];
                double b = got.snmv.get(i)[k];
                if (!(Math.abs(a - b) <= TOLERANCE) && !(Double.isNaN(a) && Double.isNaN(b))) {
                    differing++;
                    if (shown++ < 6) {
                        line(tag + "|SNMV row " + i + " (mode " + (int) oracle.snmv.get(i)[0] + ", sphere id "
                                + fmt(oracle.snmv.get(i)[1]) + "): " + columns[k] + " oracle " + fmt(a) + ", reopened " + fmt(b));
                    }
                }
            }
        }
        if (differing > 0) {
            line(tag + "|SNMV values differing beyond " + TOLERANCE + ": " + differing);
        }
        if (!got.own.equals(got.frames.get(4))) {
            line(tag + "|frame 4 reopened: " + first(got.frames.get(4)) + "; before any trajectory: " + first(got.own));
        }
        assertEquals(tag + ": frame 4 holds the spheres the tunnel had before any trajectory", got.own, got.frames.get(4));
        assertEquals(tag + ": the snapshot ids", oracle.frames.keySet(), got.frames.keySet());
        assertTrue(tag + ": the 17 snapshots within " + TOLERANCE + " of the oracle's, largest " + fmt(framesMax),
                framesMax <= TOLERANCE);
        assertEquals(tag + ": the SNMV chart's rows", oracle.snmv.size(), got.snmv.size());
        assertTrue(tag + ": the SNMV chart's values within " + TOLERANCE + " of the oracle's, largest " + fmt(chartMax),
                chartMax <= TOLERANCE);
    }

    Outcome steps(String tag, boolean sweptByAll, Integer mode, boolean reopen, boolean rebuilt) throws Exception {
        return steps(tag, sweptByAll, mode, reopen, rebuilt, null);
    }

    /** reader: null for the frames and the SNMV chart, or the one reader read in their place (see read). */
    Outcome steps(String tag, boolean sweptByAll, Integer mode, boolean reopen, boolean rebuilt, String reader) throws Exception {
        String path = tag + (reopen ? "|reopened" : "|oracle");
        NMAResult[] r = new NMAResult[1];
        Structure s = OtherTunnelsTableTest.prepared(r);
        List<Vector4f> study = LastActiveSetReadersTest.study(s);
        Tunnel a0 = AllStructureTunnelsTrajectoryTest.tunnelOf(60, "tun_cl_025_1", OtherTunnelsTableTest.part(study, 0, study.size()));
        Tunnel a3 = AllStructureTunnelsTrajectoryTest.tunnelOf(1, "tun_cl_001_1", OtherTunnelsTableTest.part(study, 0, 20));
        Tunnel subject = sweptByAll ? a3 : a0;
        Outcome out = new Outcome();
        out.own = OtherTunnelsTableTest.sph(subject.getTunnelSnapshots().get(0).getSpheres());
        TunnelResult set = AllStructureTunnelsTrajectoryTest.setOf(s, 1, a0, a3);
        OtherTunnelsTableTest.sets(s, set);
        OtherTunnelsTableTest.activate(a0);
        nma.setTrajToAllTunnels(sweptByAll);
        OtherTunnelsTableTest.trajectory(s, r[0], 7);
        nma.setTrajToAllTunnels(false);
        line(path + "|after mode 7: " + subject.getName() + " " + OtherTunnelsTableTest.kind(subject) + ", "
                + subject.getTunnelSnapshotCount() + " snapshots, reference "
                + nma.getActiveInitialTunnelSnapshotIdByTunnelOptional(subject));
        Structure at = s;
        NMAResult result = r[0];
        Tunnel t = subject;
        if (reopen) {
            NMAConfiguration configuration = NMAConfiguration.getDefault();
            Object threshold = configuration.getParameter("TRAJECTORY_ATOM_THRESHOLD");
            String puts = "activeInitialTunnelSnapshotIdMap.put: tunnel=" + subject.getName() + " ";
            int putsBefore = count(puts);
            configuration.setParameter("TRAJECTORY_ATOM_THRESHOLD", rebuilt ? 1000 : threshold);
            try {
                at = OtherTunnelsTableTest.saveAndReopen(tag);
            } finally {
                configuration.setParameter("TRAJECTORY_ATOM_THRESHOLD", threshold);
            }
            long until = System.currentTimeMillis() + 180_000;
            while (at.getSnapshotCount() == 1 && System.currentTimeMillis() < until) {
                Thread.sleep(100);
            }
            Thread.sleep(2000);
            SwingUtilities.invokeAndWait(() -> {
            });
            t = OtherTunnelsTableTest.byName(at, subject.getName());
            assertTrue(path + ": the tunnel came back", t != null);
            String[] all = RoundTrip.linesWith(puts).split("\n");
            for (int i = putsBefore; i < all.length; i++) {
                line(path + "|reference put during the reopen: " + all[i].substring(all[i].indexOf("previous=")));
            }
            line(path + "|after the reopen: frames " + at.getSnapshotCount() + "; " + t.getName() + " "
                    + nma.getTunnelTrajectoryProvenance(t) + " swept " + t.isSnapshotsFromTrajectorySweep() + ", "
                    + t.getTunnelSnapshotCount() + " snapshots, reference " + nma.getActiveInitialTunnelSnapshotIdByTunnelOptional(t));
            OtherTunnelsTableTest.activeSets().put(at, new LinkedHashSet<>(Arrays.asList(t.getTunnelResult())));
            tunnels.addActiveTunnelResult(t.getTunnelResult());
            result = nma.getLatestCompletedNMAResultByStructure(at).get();
        }
        OtherTunnelsTableTest.activate(t);
        line(path + "|made active: reference " + nma.getActiveInitialTunnelSnapshotIdByTunnelOptional(t));
        if (mode != null) {
            OtherTunnelsTableTest.trajectory(at, result, mode);
        }
        if (reader != null) {
            out.read = read(reader, at, result, t);
            line(path + "|" + reader + " rows " + out.read.size() + (out.read.isEmpty() ? "" : ", first " + out.read.get(0)));
            return out;
        }
        out.frames = OtherTunnelsTableTest.frames(t);
        line(path + "|after " + (mode == null ? "no trajectory" : "mode " + mode) + ": frames " + at.getSnapshotCount() + ", " + t.getName() + " ids "
                + out.frames.keySet().size() + ", reference " + nma.getActiveInitialTunnelSnapshotIdByTunnelOptional(t)
                + ", frame 4 holds its spheres of before any trajectory " + out.own.equals(out.frames.get(4)));
        out.snmv = snmv(at, result, t);
        line(path + "|SNMV rows " + out.snmv.size());
        return out;
    }

    /** The SNMV window's Compute for the active tunnel; each row: mode, sphere id, RMSD, overlap, radius, radius change, fluctuation. */
    @SuppressWarnings("unchecked")
    static List<double[]> snmv(Structure s, NMAResult result, Tunnel t) throws Exception {
        nma.setAmplitude2SliderValue(ChartStopTest.SNMV_AMPLITUDE);
        nma.setModeSliderValue(ChartStopTest.MODE_RANGE);
        nma.testModeExploration(s, false);
        ChartStopTest.settle(nma.computeLocalSpheresChart(result, t, false, false, false, false, false));
        Field f = NMAController.class.getDeclaredField("chartCacheManager");
        f.setAccessible(true);
        Object cache = f.get(nma);
        java.lang.reflect.Method map = cache.getClass().getMethod("getSnmvDatasetsMap");
        map.setAccessible(true);
        Map<TunnelChartResult, NMADataset> datasets = (Map<TunnelChartResult, NMADataset>) map.invoke(cache);
        NMADataset chart = null;
        for (Map.Entry<TunnelChartResult, NMADataset> e : datasets.entrySet()) {
            if (e.getKey().getTunnel() == t) {
                chart = e.getValue();
            }
        }
        assertTrue("the SNMV chart of " + t.getName() + " was computed", chart != null);
        List<double[]> rows = new ArrayList<>();
        for (Object o : chart.getDataItems()) {
            NMADataItem item = (NMADataItem) o;
            rows.add(new double[]{item.getMode() == null ? -1 : item.getMode().getNumber(), item.getSphereId(s),
                item.getRmsd(), item.getSphereOverlap(), item.getSphereRadius(), item.getSphereRadiusChange(),
                item.getSphereFluctuation()});
        }
        return rows;
    }

    static double largest(Map<Integer, String> a, Map<Integer, String> b) {
        double most = 0;
        for (Map.Entry<Integer, String> e : a.entrySet()) {
            String other = b.get(e.getKey());
            if (other == null) {
                return Double.POSITIVE_INFINITY;
            }
            String[] x = e.getValue().split("[; ]+");
            String[] y = other.split("[; ]+");
            if (x.length != y.length) {
                return Double.POSITIVE_INFINITY;
            }
            for (int i = 0; i < x.length; i++) {
                if (!x[i].isEmpty()) {
                    most = Math.max(most, Math.abs(Double.parseDouble(x[i]) - Double.parseDouble(y[i])));
                }
            }
        }
        return most;
    }

    static double largestRow(List<double[]> a, List<double[]> b) {
        if (a.size() != b.size()) {
            return Double.POSITIVE_INFINITY;
        }
        double most = 0;
        for (int i = 0; i < a.size(); i++) {
            for (int k = 0; k < a.get(i).length; k++) {
                double d = Math.abs(a.get(i)[k] - b.get(i)[k]);
                most = Math.max(most, Double.isNaN(d) ? (Double.isNaN(a.get(i)[k]) && Double.isNaN(b.get(i)[k]) ? 0
                        : Double.POSITIVE_INFINITY) : d);
            }
        }
        return most;
    }

    static int count(String fragment) {
        String all = RoundTrip.linesWith(fragment);
        return all.isEmpty() ? 0 : all.split("\n").length;
    }

    static String fmt(double d) {
        return String.format(Locale.ROOT, "%.6f", d);
    }

    static String first(String spheres) {
        if (spheres == null) {
            return "none";
        }
        int end = spheres.indexOf(';');
        return end < 0 ? spheres : spheres.substring(0, end);
    }
}
