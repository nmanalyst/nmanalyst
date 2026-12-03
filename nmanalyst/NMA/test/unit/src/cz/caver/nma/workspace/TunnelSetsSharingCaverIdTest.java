package cz.caver.nma.workspace;

import com.caversoft.loader.LoaderController;
import com.caversoft.sites.Site;
import com.caversoft.sites.SiteSource;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataItem;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.TunnelChartResult;
import cz.caver.nma.GateScanTable;
import cz.caver.nma.StorableGateScanProvenance;
import cz.caver.nma.StorableGateScanRow;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector4f;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.util.Lookup;

import static org.junit.Assert.assertTrue;

/**
 * One structure with two tunnel sets whose tunnels share a CAVER id (60, as seven of outp's sets do): the SNMV chart,
 * the CNMV chart and the gate table made for one set's tunnel, the workspace saved with the loader, the NMA part and
 * the tunnels as the application saves them, and reopened. After the reopen each chart and the table must be on the
 * tunnel of the set it was made for (its set, CAVER id and spheres), and a chart of each set's tunnel must come back as
 * that tunnel's own. Cases: the charted set added first or second; charts on one set or on both; the two tunnels of
 * other names or of one name. Lines start with "SETS|".
 */
public class TunnelSetsSharingCaverIdTest {

    static final int CAVER_ID = 60;
    private static List<Object> members;
    private static TunnelController tunnels;
    private static NMAController nma;
    private static final List<String> FAULTS = new CopyOnWriteArrayList<>();
    private static Thread closer;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.installColouring(AsyncTrackingTest.RecordingDialogs.class);
        nma = NetworkFixture.nma;
        tunnels = Lookup.getDefault().lookup(TunnelController.class);
        members = TestWorkspace.registerAsTheApplicationDoes(RoundTrip.workspace, LoaderController.class,
                NMAController.class, TunnelController.class);
        System.out.println("SETS|members made: " + members);
        closer = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    for (java.awt.Window w : java.awt.Window.getWindows()) {
                        if (w instanceof java.awt.Dialog && w.isShowing()) {
                            System.out.println("SETS|dialog closed: " + ((java.awt.Dialog) w).getTitle());
                            if ("NMA Computation".equals(((java.awt.Dialog) w).getTitle())) {
                                SwingUtilities.invokeAndWait(() -> ModalDriver.press((java.awt.Dialog) w, "Yes"));
                            } else {
                                SwingUtilities.invokeAndWait(w::dispose);
                            }
                        }
                    }
                    Thread.sleep(50);
                } catch (InterruptedException stop) {
                    return;
                } catch (Exception again) {
                    // look again
                }
            }
        }, "sets-dialog-closer");
        closer.setDaemon(true);
        closer.start();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        if (closer != null) {
            closer.interrupt();
        }
        NetworkFixture.uninstall();
    }

    static void record(String line) {
        System.out.println("SETS|" + line);
    }

    // ---------------------------------------------------------------- tunnels, digests, caches

    static String sha(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 6; i++) {
                sb.append(String.format("%02x", d[i]));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** The digest of a tunnel's first snapshot's spheres, at four decimals. */
    static String spheres(Tunnel t) {
        if (t == null || t.getTunnelSnapshotCount() == 0) {
            return "none";
        }
        StringBuilder sb = new StringBuilder();
        for (Vector4f v : t.getTunnelSnapshots().get(0).getSpheres()) {
            sb.append(String.format(Locale.ROOT, "%.4f %.4f %.4f %.4f\n", v.x, v.y, v.z, v.w));
        }
        return sha(sb.toString());
    }

    static String describe(Tunnel t) {
        if (t == null) {
            return "none";
        }
        return (t.getTunnelResult() == null ? "no set" : t.getTunnelResult().getName()) + " id " + t.getId() + " '"
                + t.getName() + "' spheres " + spheres(t);
    }

    static Tunnel tunnelOf(String name, List<Vector4f> spheres) {
        TunnelSnapshot snapshot = new TunnelSnapshot(1, 0);
        for (Vector4f v : spheres) {
            snapshot.addSphere(new Vector4f(v));
        }
        Tunnel t = new Tunnel(CAVER_ID);
        t.setName(name);
        t.addTunnelSnapshot(snapshot);
        return t;
    }

    static TunnelResult setOf(Structure s, int id, String name, Tunnel t) {
        TunnelResult r = new TunnelResult(id, new Site(s, SiteSource.PDB), new HashSet<String>());
        r.setName(name);
        r.addTunnel(t);
        return r;
    }

    static Object field(Object target, String name) throws Exception {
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

    @SuppressWarnings("unchecked")
    static Map<TunnelChartResult, Object> cache(boolean combined) throws Exception {
        Object m = field(nma, "chartCacheManager");
        Method get = m.getClass().getDeclaredMethod(combined ? "getCnmvDatasetsMap" : "getSnmvDatasetsMap");
        get.setAccessible(true);
        return (Map<TunnelChartResult, Object>) get.invoke(m);
    }

    /** Per tunnel of the structure, the fingerprint of its cached chart(s). */
    static List<String> charts(Structure s, boolean combined) throws Exception {
        List<String> out = new ArrayList<>();
        for (Map.Entry<TunnelChartResult, Object> e : cache(combined).entrySet()) {
            if (!s.equals(e.getKey().getStructure()) || e.getValue() == null) {
                continue;
            }
            List<NMADataItem> items = new ArrayList<>();
            for (Object i : ((cz.caver.nma.NMADataset) e.getValue()).getDataItems()) {
                items.add((NMADataItem) i);
            }
            if (items.isEmpty()) {
                // (apply 223) an empty dataset is no chart: what a computation that gave no data leaves in the cache
                continue;
            }
            out.add(describe(e.getKey().getTunnel()) + " -> " + ChartStopTest.fingerprint(items));
        }
        Collections.sort(out);
        return out;
    }

    static List<NMA> six(NMAResult result) {
        List<NMA> six = new ArrayList<>();
        for (int m = 7; m <= 12; m++) {
            six.add(NetworkFixture.mode(result, m));
        }
        return six;
    }

    static void compute(Structure s, NMAResult result, Tunnel t) throws Exception {
        nma.setActiveTunnel(t, true);
        nma.setAmplitude2SliderValue(ChartStopTest.SNMV_AMPLITUDE);
        nma.setModeSliderValue(ChartStopTest.MODE_RANGE);
        nma.testModeExploration(s, false);
        ChartStopTest.settle(nma.computeLocalSpheresChart(result, t, false, false, false, false, false));
        nma.setCnmvChartAmplitude(ChartStopTest.CNMV_AMPLITUDE);
        nma.setModeSliderValue(ChartStopTest.MODE_RANGE);
        nma.testModeExploration(s, true);
        ChartStopTest.settle(nma.computeCompositionChart_2(result, t));
    }

    /**
     * (apply 223) The tunnel's SNMV over the six rigid-body modes only (a mode range of 6): the computation gives no data
     * and leaves an empty dataset in the cache, as the application does, so that the save puts the tunnel into its SNMV
     * map with no items and writes no chart file for it. No CNMV is made for it.
     */
    static void computeWithoutData(Structure s, NMAResult result, Tunnel t) throws Exception {
        nma.setActiveTunnel(t, true);
        nma.setAmplitude2SliderValue(ChartStopTest.SNMV_AMPLITUDE);
        nma.setModeSliderValue(6);
        nma.testModeExploration(s, false);
        ChartStopTest.settle(nma.computeLocalSpheresChart(result, t, false, false, false, false, false));
        int empty = 0;
        for (Map.Entry<TunnelChartResult, Object> e : cache(false).entrySet()) {
            if (e.getKey().getTunnel() == t && e.getValue() != null
                    && ((cz.caver.nma.NMADataset) e.getValue()).getDataItems().isEmpty()) {
                empty++;
            }
        }
        record("an empty SNMV dataset in the cache for " + describe(t) + ": " + empty);
        assertTrue("the computation over the rigid-body modes leaves one empty dataset for " + describe(t), empty == 1);
    }

    static GateScanTable table(Structure s, Tunnel t) {
        StorableGateScanProvenance prov = new StorableGateScanProvenance();
        prov.structure = s.getName();
        prov.tunnelName = t.getName();
        prov.tunnelCaverId = t.getId();
        List<Integer> modes = new ArrayList<>();
        for (NMA m : nma.getActiveCombinationByStruct(s).getNmaSet()) {
            modes.add(m.getNumber() + 1);
        }
        prov.modes = modes;
        prov.gateSphereIndex = 50;
        // one row (a table without rows is ignored at a load as half-written): the all-positive column
        cz.caver.nma.model.NMACombination combination = nma.getActiveCombinationByStruct(s);
        cz.caver.nma.model.NMACombination column = new cz.caver.nma.model.NMACombination(-1, s,
                new LinkedHashSet<>(combination.getNmaSet()), java.awt.Color.GRAY);
        List<Float> phases = new ArrayList<>();
        List<Integer> signs = new ArrayList<>();
        for (int k = 0; k < combination.getNmaSet().size(); k++) {
            phases.add(1f);
            signs.add(1);
        }
        column.setPhases(phases);
        StorableGateScanRow row = new StorableGateScanRow();
        row.key = GateScanTable.foldedKey(column);
        row.phases = signs;
        row.peakCoeff = 12.5;
        row.gateRadius = 1.0;
        row.openingPct = 79.0;
        return new GateScanTable(prov, Collections.singletonList(row));
    }

    static boolean tableMatches(GateScanTable table, Structure s, Tunnel t) throws Exception {
        Method m = cz.caver.nma.NMACombinationDataset.class.getDeclaredMethod("provenanceMatches", GateScanTable.class,
                Structure.class, Tunnel.class, cz.caver.nma.model.NMACombination.class);
        m.setAccessible(true);
        return (Boolean) m.invoke(null, table, s, t, nma.getActiveCombinationByStruct(s));
    }

    // ---------------------------------------------------------------- save and reopen with the application's members

    @SuppressWarnings("unchecked")
    static boolean withMembers(java.util.concurrent.Callable<Boolean> step) throws Exception {
        RoundTrip.isolate();
        RoundTrip.workspace.removeWorkspaceListener(RoundTrip.loader);
        RoundTrip.workspace.removeWorkspaceDataListener(RoundTrip.loader);
        // the tunnel controller's listeners other than the NMA controller (the renderer a test JVM cannot build)
        ((List<TunnelListener>) field(tunnels, "tunnelEventListeners")).removeIf(l -> l != nma);
        TestWorkspace.registerMembers(RoundTrip.workspace, members);
        RoundTrip.structures.addStructureListener(nma);
        // the selection controller hears every structure added, as in the application (the CNMV restore's selections)
        cz.caver.controller.selection.SelectionController selection
                = Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class);
        RoundTrip.structures.addStructureListener(selection);
        try {
            return step.call();
        } finally {
            RoundTrip.structures.removeStructureListener(selection);
            RoundTrip.structures.removeStructureListener(nma);
            RoundTrip.isolate();
            RoundTrip.workspace.addWorkspaceListener(RoundTrip.loader);
            RoundTrip.workspace.addWorkspaceDataListener(RoundTrip.loader);
        }
    }

    @SuppressWarnings("unchecked")
    static void forgetTheTunnels() throws Exception {
        ((Map<Structure, List<TunnelResult>>) field(tunnels, "tunnelResults")).clear();
        tunnels.getActiveTunnelResults().clear();
    }

    static int lines(String fragment) {
        int n = 0;
        for (String line : new ArrayList<>(RoundTrip.log.lines)) {
            n += line.contains(fragment) ? 1 : 0;
        }
        return n;
    }

    static List<String> linesSince(int from, String... fragments) {
        List<String> out = new ArrayList<>();
        List<String> all = new ArrayList<>(RoundTrip.log.lines);
        for (int i = from; i < all.size(); i++) {
            for (String f : fragments) {
                if (all.get(i).contains(f)) {
                    out.add(all.get(i));
                    break;
                }
            }
        }
        return out;
    }

    /**
     * One case. chartedSecond: the charted set is added after the other one. bothCharted: the other set's tunnel gets
     * its own charts first. sameName: both tunnels are named tun_cl_025_1.
     */
    void reopen(String tag, boolean chartedSecond, boolean bothCharted, boolean sameName, boolean formerNames) throws Exception {
        FAULTS.clear();
        Structure s = NetworkFixture.open(NetworkFixture.outp(), "outp");
        Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, s));
        NMAResult result = NetworkFixture.modes(s);
        nma.getInitialPositionMapByStruct(s, 0);
        RoundTrip.structures.setActiveStructure(s);
        nma.addModeInActiveCombinationOrCreate(s, six(result));

        List<Vector4f> study = ReferenceNetData.caseStudyTunnel(s).getTunnelSnapshotById(0).getSpheres();
        Tunnel charted = tunnelOf("tun_cl_025_1", study);
        Tunnel other = tunnelOf(sameName ? "tun_cl_025_1" : "tun_cl_001_1", new ArrayList<>(study.subList(0, 20)));
        TunnelResult chartedSet;
        TunnelResult otherSet;
        if (chartedSecond) {
            otherSet = setOf(s, 1, "SET#1", other);
            chartedSet = setOf(s, 2, "SET#2", charted);
            tunnels.addTunnelResult(s, otherSet);
            tunnels.addTunnelResult(s, chartedSet);
        } else {
            chartedSet = setOf(s, 1, "SET#1", charted);
            otherSet = setOf(s, 2, "SET#2", other);
            tunnels.addTunnelResult(s, chartedSet);
            tunnels.addTunnelResult(s, otherSet);
        }
        tunnels.addActiveTunnelResult(otherSet);
        tunnels.addActiveTunnelResult(chartedSet);

        if (bothCharted) {
            compute(s, result, other);
        } else if (otherWithoutData) {
            computeWithoutData(s, result, other);
        }
        compute(s, result, charted);
        tunnels.addActiveTunnel(charted);
        GateScanTable made = tableForOther ? table(s, other) : table(s, charted);
        if (tableForOther) {
            // ranked for the other set's tunnel, as a ranking ties its table; the charted tunnel's chart is current
            made.setTunnel(other);
        }
        nma.setGateScanTableByStruct(s, made);
        record(tag + "|before save|charted " + describe(charted) + "|other " + describe(other) + "|NMA active "
                + describe(nma.getActiveTunnelByStruct(s)));
        List<String> snmvBefore = charts(s, false);
        List<String> cnmvBefore = charts(s, true);
        record(tag + "|before save|SNMV " + snmvBefore);
        record(tag + "|before save|CNMV " + cnmvBefore);

        File cws = new File(RoundTrip.folder("sets/" + tag), tag + ".cws");
        int logAtSave = RoundTrip.log.lines.size();
        // every status line set during the save (the save's own last line replaces an earlier one on screen)
        List<String> statusAtSave = new java.util.concurrent.CopyOnWriteArrayList<>();
        javax.swing.event.ChangeListener statusListener = e -> statusAtSave.add(org.openide.awt.StatusDisplayer.getDefault().getStatusText());
        org.openide.awt.StatusDisplayer.getDefault().addChangeListener(statusListener);
        boolean saved;
        try {
            saved = withMembers(() -> RoundTrip.workspace.save(cws, true, true));
        } finally {
            org.openide.awt.StatusDisplayer.getDefault().removeChangeListener(statusListener);
        }
        if (tableForOther) {
            boolean said = statusAtSave.stream().anyMatch(x -> x != null && x.contains("Gate-scan table") && x.contains("not saved"));
            record(tag + "|status lines at the save " + statusAtSave + "|the table's loss said " + said);
            assertTrue(tag + ": a status line says the gate table ranked for the other tunnel is not saved", said);
        }
        record(tag + "|saved " + saved + "|save lines " + linesSince(logAtSave, "Saving SingleNMAChart", "Saving CombineNMAChart",
                "Skipping already processed"));

        File toOpen = cws;
        if (formerNames) {
            // the chart files under the names release3's tip gives them (one per CAVER id, no set): as a former save
            toOpen = new File(cws.getParentFile(), tag + "-former-names.cws");
            int renamed = renameInZips(cws, toOpen, n -> n.replace("_set2_tunnel_", "_tunnel_"));
            record(tag + "|chart files given their former names: " + renamed);
        } else if (renameAfterSave != null) {
            // apply 222 (review R3): chart files given other names after the save, as the case asks
            toOpen = new File(cws.getParentFile(), tag + "-renamed.cws");
            int renamed = renameInZips(cws, toOpen, renameAfterSave);
            record(tag + "|chart files renamed after the save: " + renamed);
        }
        String keep = System.getenv("NMA_SETS_KEEP_DIR");
        if (keep != null) {
            // the saved workspace kept for a later build to open (a round's check), with what it held
            File dir = new File(keep);
            dir.mkdirs();
            java.nio.file.Files.copy(cws.toPath(), new File(dir, tag + ".cws").toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            List<String> held = new ArrayList<>();
            held.add("charted=" + spheres(charted));
            held.add("other=" + spheres(other));
            for (String x : snmvBefore) {
                held.add("snmv=" + x);
            }
            for (String x : cnmvBefore) {
                held.add("cnmv=" + x);
            }
            java.nio.file.Files.write(new File(dir, tag + ".before.txt").toPath(), held, StandardCharsets.UTF_8);
        }
        reopenAndCheck(tag, toOpen, saved, spheres(charted), spheres(other), snmvBefore, cnmvBefore);
    }

    /**
     * The session emptied, the workspace opened with the application's members, and each chart and the gate table
     * checked against what was saved (its tunnel found by its spheres' digest): FAULTS holds what is not as saved.
     */
    static void reopenAndCheck(String tag, File cws, boolean saved, String chartedDigest, String otherDigest,
            List<String> snmvBefore, List<String> cnmvBefore) throws Exception {
        FAULTS.clear();
        for (Structure x : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(x);
        }
        forgetTheTunnels();
        RoundTrip.clearSession();
        int nmaLoaded = lines("(NMA load part) completed successfully");
        int logAtLoad = RoundTrip.log.lines.size();
        boolean loaded = withMembers(() -> {
            ExecutorService loader = Executors.newSingleThreadExecutor();
            try {
                return loader.submit(() -> RoundTrip.workspace.load(cws)).get(300, TimeUnit.SECONDS);
            } finally {
                loader.shutdown();
            }
        });
        long end = System.currentTimeMillis() + 240_000;
        while (System.currentTimeMillis() < end && lines("(NMA load part) completed successfully") < nmaLoaded + 1) {
            Thread.sleep(50);
        }
        ChartStopTest.waitForCharts();
        Thread.sleep(2000);
        ChartStopTest.waitForCharts();
        SwingUtilities.invokeAndWait(() -> {
        });

        Structure r = RoundTrip.structure("outp");
        record(tag + "|loaded " + loaded + "|structure back " + (r != null));
        assertTrue(tag + ": the workspace was saved", saved);
        assertTrue(tag + ": the workspace was reopened", loaded && r != null);
        List<TunnelResult> back = tunnels.getTunnelResults(r);
        List<String> sets = new ArrayList<>();
        Tunnel chartedBack = null;
        Tunnel otherBack = null;
        for (TunnelResult tr : back == null ? Collections.<TunnelResult>emptyList() : back) {
            for (Tunnel t : tr.getTunnels()) {
                sets.add(tr.getName() + " (result id " + tr.getId() + "): " + describe(t));
                if (spheres(t).equals(chartedDigest)) {
                    chartedBack = t;
                } else if (spheres(t).equals(otherDigest)) {
                    otherBack = t;
                }
            }
        }
        List<String> order = new ArrayList<>();
        for (TunnelResult tr : tunnels.getTunnelResults()) {
            order.add(tr.getName());
        }
        record(tag + "|sets back " + sets + "|getTunnelResults() order " + order);
        Tunnel active = nma.getActiveTunnelByStruct(r);
        record(tag + "|NMA active after reopen " + describe(active));
        List<String> snmvAfter = charts(r, false);
        List<String> cnmvAfter = charts(r, true);
        record(tag + "|after reopen|SNMV " + snmvAfter);
        record(tag + "|after reopen|CNMV " + cnmvAfter);
        for (String l : linesSince(logAtLoad, "Pre-populating activeTunnelByStruct", "Display tunnel", "Final display tunnel",
                "Context-resolved SNMV", "Context-resolved CNMV", "No stored active tunnel", "Fallback-resolved",
                "Multiple tunnels share CAVER id", "gate", "Gate")) {
            record(tag + "|load log| " + l);
        }
        GateScanTable tableBack = nma.getGateScanTableByStruct(r);
        String tableTo = "none";
        if (tableBack != null) {
            tableTo = "provenance '" + tableBack.getProvenance().tunnelName + "' id " + tableBack.getProvenance().tunnelCaverId
                    + "; matches the charted set's tunnel " + (chartedBack != null && tableMatches(tableBack, r, chartedBack))
                    + ", the other set's " + (otherBack != null && tableMatches(tableBack, r, otherBack));
        }
        record(tag + "|gate table after reopen " + tableTo);

        if (noChartExpected) {
            // apply 222 (review R3): the file named without a set could be either tunnel's: neither gets a chart from
            // it, the load says so for each tunnel and kind, and the directory scan after it for each kind
            int perTunnel = linesSince(logAtLoad, "could take it").size();
            int perFile = linesSince(logAtLoad, "none of them gets a chart").size();
            record(tag + "|WARNs: for each tunnel and kind " + perTunnel + ", from the directory scan " + perFile);
            if (perTunnel != 4) {
                FAULTS.add("the load's WARNs for each tunnel and kind: " + perTunnel + ", not 4");
            }
            if (perFile != 2) {
                FAULTS.add("the directory scan's WARNs: " + perFile + ", not 2");
            }
            if (!snmvAfter.isEmpty() || !cnmvAfter.isEmpty()) {
                FAULTS.add("charts after the reopen, none expected: SNMV " + snmvAfter + ", CNMV " + cnmvAfter);
            }
        }
        // the promise: each chart on its own set's tunnel, with the values it had
        if (chartedBack == null) {
            FAULTS.add("the charted set's tunnel did not come back");
        }
        if (active == null || active != chartedBack) {
            FAULTS.add("the NMA window's tunnel after the reopen is " + describe(active) + ", not the charted set's");
        }
        for (boolean combined : new boolean[]{false, true}) {
            List<String> before = combined ? cnmvBefore : snmvBefore;
            List<String> after = combined ? cnmvAfter : snmvAfter;
            String kind = combined ? "CNMV" : "SNMV";
            for (String b : noChartExpected ? Collections.<String>emptyList() : before) {
                String tunnelPart = b.substring(b.indexOf(" id "), b.indexOf(" -> "));
                String values = b.substring(b.indexOf(" -> "));
                boolean found = false;
                for (String a : after) {
                    if (a.contains(tunnelPart) && a.endsWith(values)) {
                        found = true;
                    }
                }
                if (!found) {
                    FAULTS.add(kind + " chart of" + tunnelPart + " not back on its own tunnel with its values");
                }
            }
            for (String a : after) {
                String tunnelPart = a.substring(a.indexOf(" id "), a.indexOf(" -> "));
                String values = a.substring(a.indexOf(" -> "));
                boolean own = false;
                for (String b : before) {
                    if (b.contains(tunnelPart) && b.endsWith(values)) {
                        own = true;
                    }
                }
                if (!own) {
                    FAULTS.add(kind + " chart on" + tunnelPart + " is not that tunnel's own (" + values.trim() + ")");
                }
            }
        }
        if (tableForOther) {
            // the table ranked for the other set's tunnel is neither shown nor used for the charted one
            if (tableBack != null && chartedBack != null && tableMatches(tableBack, r, chartedBack)) {
                FAULTS.add("the gate table ranked for the other set's tunnel matches the charted set's tunnel");
            }
        } else {
            if (tableBack != null && otherBack != null && tableMatches(tableBack, r, otherBack)) {
                FAULTS.add("the gate table made for the charted set's tunnel matches the other set's tunnel");
            }
            if (tableBack == null) {
                FAULTS.add("the gate table did not come back");
            }
        }
        record(tag + "|faults " + FAULTS.size() + " " + FAULTS);
        for (Structure x : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(x);
        }
        forgetTheTunnels();
        RoundTrip.clearSession();
        assertTrue(tag + ": " + FAULTS, FAULTS.isEmpty());
    }


    @Test
    public void a_chartedSetSecond() throws Exception {
        reopen("a", true, false, false, false);
    }

    @Test
    public void b_chartedSetFirst() throws Exception {
        reopen("b", false, false, false, false);
    }

    @Test
    public void c_bothChartedSecond() throws Exception {
        reopen("c", true, true, false, false);
    }

    @Test
    public void d_bothChartedFirst() throws Exception {
        reopen("d", false, true, false, false);
    }

    @Test
    public void e_sameNameSecond() throws Exception {
        reopen("e", true, false, true, false);
    }

    @Test
    public void f_formerChartFileNamesOpenAsBefore() throws Exception {
        reopen("f", true, false, false, true);
    }

    /** Set by the cases g and h: the gate table is ranked for the other set's tunnel, not the charted one. */
    static boolean tableForOther;

    /** Set by the case i: the chart files' names changed after the save, before the reopen. */
    static java.util.function.UnaryOperator<String> renameAfterSave;

    /** Set by the case i: no chart is to come back (the file named without a set could be either tunnel's). */
    static boolean noChartExpected;

    /**
     * (apply 222, review R3) Through the load itself: charts on both sets' tunnels (CAVER id 60), the second set's own
     * files moved to another name after the save, so that its tunnel can take only the file named without a set, which
     * is the first set's. Neither tunnel gets a chart from it (the load cannot tell a former save's file from the first
     * set's own), one WARN for each tunnel and kind, one for each kind from the directory scan that follows, and no
     * chart is shown under a tunnel it was not made for.
     */
    @Test
    public void i_aLaterSetsTunnelWithoutItsFilesTakesNoChartOfTheFirstSet() throws Exception {
        renameAfterSave = n -> n.replace("_set2_tunnel_", "_set2_gone_tunnel_");
        noChartExpected = true;
        try {
            reopen("i", false, true, false, false);
        } finally {
            renameAfterSave = null;
            noChartExpected = false;
        }
    }

    /** Set by the cases j, k and l: the other set's tunnel has an empty saved SNMV dataset and no chart file. */
    static boolean otherWithoutData;

    /**
     * (apply 223, review R2) A chart on the first set's tunnel only; the later set's tunnel (CAVER id 60 too) has an
     * empty saved dataset, its computation having given no data, and so no file of its own. After the reopen the first
     * set's tunnel keeps its own chart and the later set's tunnel has none.
     */
    @Test
    public void j_theFirstSetsTunnelKeepsItsChartBesideALaterTunnelWithoutData() throws Exception {
        otherWithoutData = true;
        try {
            reopen("j", false, false, false, false);
        } finally {
            otherWithoutData = false;
        }
    }

    /**
     * (apply 223) The same with the chart on the later set's tunnel only: it keeps its own chart, and the first set's
     * tunnel, with an empty saved dataset, has none.
     */
    @Test
    public void k_theLaterSetsTunnelKeepsItsChartBesideAFirstTunnelWithoutData() throws Exception {
        otherWithoutData = true;
        try {
            reopen("k", true, false, false, false);
        } finally {
            otherWithoutData = false;
        }
    }

    /**
     * (apply 223) k as a former save (its chart files named without a set): the file named without a set is the later
     * set's tunnel's, the one tunnel whose saved dataset holds data; the first set's tunnel, whose saved dataset is
     * empty, takes nothing although the file has its name.
     */
    @Test
    public void l_aFormerSavesFileGoesToTheOneTunnelWhoseSavedDatasetHoldsData() throws Exception {
        otherWithoutData = true;
        try {
            reopen("l", true, false, false, true);
        } finally {
            otherWithoutData = false;
        }
    }

    @Test
    public void g_tableOfAnotherTunnelOfTheSameNameAndId() throws Exception {
        tableForOther = true;
        try {
            reopen("g", true, true, true, false);
        } finally {
            tableForOther = false;
        }
    }

    @Test
    public void h_tableOfAnotherTunnelOfAnotherName() throws Exception {
        tableForOther = true;
        try {
            reopen("h", true, true, false, false);
        } finally {
            tableForOther = false;
        }
    }

    /** A copy of a zip file (and of every zip inside it) with its members renamed; the count of names changed. */
    static int renameInZips(File in, File out, java.util.function.UnaryOperator<String> rename) throws Exception {
        int[] count = {0};
        java.nio.file.Files.write(out.toPath(), renameZip(java.nio.file.Files.readAllBytes(in.toPath()), rename, count));
        return count[0];
    }

    private static byte[] renameZip(byte[] zip, java.util.function.UnaryOperator<String> rename, int[] count) throws Exception {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try (java.util.zip.ZipInputStream zin = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(zip));
                java.util.zip.ZipOutputStream zo = new java.util.zip.ZipOutputStream(out)) {
            for (java.util.zip.ZipEntry e; (e = zin.getNextEntry()) != null;) {
                java.io.ByteArrayOutputStream member = new java.io.ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                for (int n; (n = zin.read(buffer)) > 0;) {
                    member.write(buffer, 0, n);
                }
                byte[] b = member.toByteArray();
                if (b.length > 4 && b[0] == 0x50 && b[1] == 0x4b && b[2] == 3 && b[3] == 4) {
                    b = renameZip(b, rename, count);
                }
                String name = rename.apply(e.getName());
                if (!name.equals(e.getName())) {
                    count[0]++;
                }
                zo.putNextEntry(new java.util.zip.ZipEntry(name));
                zo.write(b);
                zo.closeEntry();
            }
        }
        return out.toByteArray();
    }
}
