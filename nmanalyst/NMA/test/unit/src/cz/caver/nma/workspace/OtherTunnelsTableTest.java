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
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMAResult;
import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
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
 * The tunnels other than the active one, by a table of cases (checks/N2_table.md of the round that wrote it), by the
 * rule of the undeformed frames: a tunnel that follows has one snapshot per frame of the structure, its own deformed
 * geometry for that frame; a tunnel that does not follow is on screen at the undeformed frames only (the frames whose
 * coefficient in the shown record is 0: 4 and 12 of 17), with its own reference spheres, and at no other frame. With
 * the option off only the active tunnel follows; with it on, the active tunnel and every tunnel of its set that has its
 * own undeformed snapshot, a placed one included; a tunnel of another active set never follows. After new modes drop a
 * trajectory, the structure has one frame and every tunnel shows its own reference spheres on it. One scenario per
 * event, option and place of the computed tunnel: the outp structure, set A (the active tunnel's at the event) and set
 * O (another active set); before the event, trajectories of mode 7 make placed and computed tunnels, and a never-placed
 * tunnel is added to each set. A follower is compared at each frame with its own recomputation (a copy holding only its
 * reference spheres, sent through the same computation on the shown trajectory); a non-follower's ids must be the
 * undeformed frames and its spheres there its reference. Lines start with "M2ROW|": scenario, row
 * (event-option-kind-place, or "active"), tunnel, GREEN or RED, what was read.
 */
public class OtherTunnelsTableTest {

    private static final String RUN_END = "Runnable execution finished";
    private static NMAController nma;
    private static TunnelController tunnels;
    private static List<Object> members;
    private static Thread closer;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.installColouring(AsyncTrackingTest.RecordingDialogs.class);
        nma = NetworkFixture.nma;
        tunnels = Lookup.getDefault().lookup(TunnelController.class);
        members = TestWorkspace.registerAsTheApplicationDoes(RoundTrip.workspace, LoaderController.class,
                NMAController.class, TunnelController.class);
        closer = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    for (java.awt.Window w : java.awt.Window.getWindows()) {
                        if (w instanceof java.awt.Dialog && w.isShowing()) {
                            System.out.println("M2ROW|dialog closed: " + ((java.awt.Dialog) w).getTitle());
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
        }, "m2-dialog-closer");
        closer.setDaemon(true);
        closer.start();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        nma.setTrajToAllTunnels(false);
        if (closer != null) {
            closer.interrupt();
        }
        NetworkFixture.uninstall();
    }

    @After
    public void clean() throws Exception {
        nma.setTrajToAllTunnels(false);
        for (Structure x : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(x);
        }
        forgetTheTunnels();
        tunnels.clearActiveTunnels();
        activeSets().clear();
        RoundTrip.clearSession();
    }

    @SuppressWarnings("unchecked")
    static Map<Structure, LinkedHashSet<TunnelResult>> activeSets() throws Exception {
        return (Map<Structure, LinkedHashSet<TunnelResult>>) TunnelSetsSharingCaverIdTest.field(nma,
                "activeTunnelResultStructSetMap");
    }

    /** The sets added to the tunnel controller (no event) and made the structure's active sets in this order. */
    static void sets(Structure s, TunnelResult... rs) throws Exception {
        for (TunnelResult r : rs) {
            tunnels.addTunnelResult(s, r);
            tunnels.addActiveTunnelResult(r);
        }
        activeSets().put(s, new LinkedHashSet<>(Arrays.asList(rs)));
    }

    @SuppressWarnings("unchecked")
    static void forgetTheTunnels() throws Exception {
        ((Map<Structure, List<TunnelResult>>) TunnelSetsSharingCaverIdTest.field(tunnels, "tunnelResults")).clear();
        tunnels.getActiveTunnelResults().clear();
    }

    static void record(String line) {
        System.out.println("M2ROW|" + line);
    }

    static Structure prepared(NMAResult[] out) throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outp(), "outp");
        Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, s));
        out[0] = NetworkFixture.modes(s);
        List<String> names = NetworkFixture.chosenChains(s);
        nma.getInitialPositionMapByStruct(s, 0);
        nma.addActiveModeTrajectorySet(s, new ModeTrajectory.Builder(s, null).chains(s.getChains().stream()
                .filter(c -> names.contains(c.getIdentifier())).collect(Collectors.toList())).amplitude(5f).build());
        RoundTrip.structures.setActiveStructure(s);
        return s;
    }

    static void waitForRun(int ends) throws Exception {
        long end = System.currentTimeMillis() + 300_000;
        while (AllStructureTunnelsTrajectoryTest.lines(RUN_END) < ends + 1 && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        assertTrue("the trajectory run did not end", AllStructureTunnelsTrajectoryTest.lines(RUN_END) >= ends + 1);
        java.lang.reflect.Field f = NMAController.class.getDeclaredField("activeTrajectoryTasks");
        f.setAccessible(true);
        java.util.Collection<?> running = ((Map<?, ?>) f.get(nma)).keySet();
        long until = System.currentTimeMillis() + 120_000;
        while (!running.isEmpty() && System.currentTimeMillis() < until) {
            Thread.sleep(20);
        }
        Thread.sleep(1000);
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    static void trajectory(Structure s, NMAResult result, int mode) throws Exception {
        int ends = AllStructureTunnelsTrajectoryTest.lines(RUN_END);
        nma.setActiveModeByStruct(s, NetworkFixture.mode(result, mode), false);
        nma.computeTraj(s);
        waitForRun(ends);
    }

    /** New normal modes other than the shown ones (mode 8 turned the other way, then Compute), the drop's fix awaited. */
    static void drop(Structure s, NMAResult result) throws Exception {
        for (javax.vecmath.Vector3f v : NetworkFixture.mode(result, 8).getModeArrayList()) {
            v.negate();
        }
        for (javax.vecmath.Vector3f v : NetworkFixture.mode(result, 8).getVibrationalArrayList()) {
            v.negate();
        }
        int fixes = AllStructureTunnelsTrajectoryTest.lines("fixTunnelSnapshotOnTrajectory started for " + s.getName());
        java.util.concurrent.CompletableFuture<Object> published = new java.util.concurrent.CompletableFuture<>();
        nma.computeNormalModesAsync(s, published::complete).get(300, TimeUnit.SECONDS);
        published.get(60, TimeUnit.SECONDS);
        long until = System.currentTimeMillis() + 60_000;
        while (System.currentTimeMillis() < until
                && AllStructureTunnelsTrajectoryTest.lines("fixTunnelSnapshotOnTrajectory started for " + s.getName()) == fixes) {
            Thread.sleep(50);
        }
        Thread.sleep(3000);
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    static void activate(Tunnel t) throws Exception {
        tunnels.clearActiveTunnels();
        nma.setActiveTunnel(t, true);
        tunnels.addActiveTunnel(t);
    }

    static String sph(List<Vector4f> spheres) {
        StringBuilder sb = new StringBuilder();
        for (Vector4f v : spheres) {
            sb.append(String.format(Locale.ROOT, "%.4f %.4f %.4f %.4f;", v.x, v.y, v.z, v.w));
        }
        return sb.toString();
    }

    /** id to spheres, sorted by id. */
    static Map<Integer, String> frames(Tunnel t) {
        Map<Integer, String> m = new TreeMap<>();
        for (TunnelSnapshot ts : new ArrayList<>(t.getTunnelSnapshots())) {
            m.put(ts.getSnapshotId(), sph(ts.getSpheres()));
        }
        return m;
    }

    static String kind(Tunnel t) {
        NMAController.TunnelTrajectoryProvenance p = nma.getTunnelTrajectoryProvenance(t);
        int n = t.getTunnelSnapshotCount();
        if (p == NMAController.TunnelTrajectoryProvenance.PLACED_AT_UNDEFORMED) {
            return "K2";
        }
        if (p == NMAController.TunnelTrajectoryProvenance.COMPUTED_BY_MODE_TRAJ) {
            return "K3";
        }
        return n == 1 ? "K1" : "X" + n;
    }

    /** The frames of a copy holding only the reference spheres, sent through the same computation on the shown trajectory. */
    static Map<Integer, String> recomputed(Structure s, String name, List<Vector4f> reference, int serial) throws Exception {
        Tunnel copy = AllStructureTunnelsTrajectoryTest.tunnelOf(9000 + serial, "oracle_" + name, reference);
        TunnelResult scratch = new TunnelResult(900 + serial, new Site(s, SiteSource.PDB), new HashSet<String>());
        scratch.addTunnel(copy);
        nma.setActiveInitialTunnelSnapshotId(copy);
        ModeTrajectory shown = nma.getLatestActiveModeTrajectoryByStruct(s);
        nma.addTunnelSnapshsotFromTrajectory(shown, copy, false);
        if (copy.getTunnelSnapshotCount() > s.getSnapshotCount()) {
            Method dup = NMAController.class.getDeclaredMethod("duplicatingLastTunnelSnapshotForTrajectory", Tunnel.class);
            dup.setAccessible(true);
            dup.invoke(nma, copy);
        }
        SwingUtilities.invokeAndWait(() -> {
        });
        return frames(copy);
    }

    static List<Vector4f> part(List<Vector4f> all, int from, int to) {
        return new ArrayList<>(all.subList(from, to));
    }

    @SuppressWarnings("unchecked")
    static boolean withMembers(java.util.concurrent.Callable<Boolean> step) throws Exception {
        RoundTrip.isolate();
        RoundTrip.workspace.removeWorkspaceListener(RoundTrip.loader);
        RoundTrip.workspace.removeWorkspaceDataListener(RoundTrip.loader);
        ((List<TunnelListener>) TunnelSetsSharingCaverIdTest.field(tunnels, "tunnelEventListeners")).removeIf(l -> l != nma);
        TestWorkspace.registerMembers(RoundTrip.workspace, members);
        RoundTrip.structures.addStructureListener(nma);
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

    /** Saved, closed and reopened; the structure back, or an assertion error. */
    static Structure saveAndReopen(String tag) throws Exception {
        File cws = new File(RoundTrip.folder("m2/" + tag), tag + ".cws");
        boolean saved = withMembers(() -> RoundTrip.workspace.save(cws, true, true));
        for (Structure x : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(x);
        }
        forgetTheTunnels();
        RoundTrip.clearSession();
        int nmaLoaded = AllStructureTunnelsTrajectoryTest.lines("(NMA load part) completed successfully");
        boolean loaded = withMembers(() -> {
            ExecutorService loader = Executors.newSingleThreadExecutor();
            try {
                return loader.submit(() -> RoundTrip.workspace.load(cws)).get(300, TimeUnit.SECONDS);
            } finally {
                loader.shutdown();
            }
        });
        long end = System.currentTimeMillis() + 240_000;
        while (System.currentTimeMillis() < end
                && AllStructureTunnelsTrajectoryTest.lines("(NMA load part) completed successfully") < nmaLoaded + 1) {
            Thread.sleep(50);
        }
        ChartStopTest.waitForCharts();
        Thread.sleep(2000);
        SwingUtilities.invokeAndWait(() -> {
        });
        Structure back = RoundTrip.structure("outp");
        assertTrue(tag + ": saved " + saved + ", reopened " + loaded, saved && loaded && back != null);
        return back;
    }

    static Tunnel byName(Structure s, String name) {
        List<TunnelResult> rs = tunnels.getTunnelResults(s);
        for (TunnelResult r : rs == null ? new ArrayList<TunnelResult>() : rs) {
            for (Tunnel t : r.getTunnels()) {
                if (name.equals(t.getName())) {
                    return t;
                }
            }
        }
        return null;
    }

    /**
     * One scenario. event: E1, E2, E3a, E3b, E4, E5, E6; on: the option at the event (E3a and E3b fix it); computedInA:
     * the tunnel computed before the event is in the active tunnel's set (else in the other set).
     */
    void scenario(String event, boolean on, boolean computedInA) throws Exception {
        String tag = event + "-" + (on ? "on" : "off") + "-" + (computedInA ? "SA" : "SO");
        NMAResult[] r = new NMAResult[1];
        Structure s = prepared(r);
        List<Vector4f> study = LastActiveSetReadersTest.study(s);
        Tunnel a0 = AllStructureTunnelsTrajectoryTest.tunnelOf(60, "tun_cl_025_1", part(study, 0, study.size()));
        Tunnel a2 = AllStructureTunnelsTrajectoryTest.tunnelOf(2, "tun_cl_002_1", part(study, 10, 35));
        Tunnel a3 = AllStructureTunnelsTrajectoryTest.tunnelOf(1, "tun_cl_001_1", part(study, 0, 20));
        Tunnel o2 = AllStructureTunnelsTrajectoryTest.tunnelOf(3, "tun_cl_003_1", part(study, 5, 30));
        Tunnel o3 = AllStructureTunnelsTrajectoryTest.tunnelOf(4, "tun_cl_004_1", part(study, 2, 22));
        Tunnel a1 = AllStructureTunnelsTrajectoryTest.tunnelOf(5, "tun_cl_005_1", part(study, 8, 28));
        Tunnel o1 = AllStructureTunnelsTrajectoryTest.tunnelOf(6, "tun_cl_006_1", part(study, 12, 32));
        Map<String, List<Vector4f>> reference = new LinkedHashMap<>();
        Map<String, String> place = new LinkedHashMap<>();
        for (Tunnel t : Arrays.asList(a0, a1, a2, a3)) {
            reference.put(t.getName(), part(t.getTunnelSnapshots().get(0).getSpheres(), 0, t.getTunnelSnapshots().get(0).getSpheres().size()));
            place.put(t.getName(), "A");
        }
        for (Tunnel t : Arrays.asList(o1, o2, o3)) {
            reference.put(t.getName(), part(t.getTunnelSnapshots().get(0).getSpheres(), 0, t.getTunnelSnapshots().get(0).getSpheres().size()));
            place.put(t.getName(), "O");
        }
        TunnelResult setA = AllStructureTunnelsTrajectoryTest.setOf(s, 1, a0, a2, a3);
        TunnelResult setO = AllStructureTunnelsTrajectoryTest.setOf(s, 2, o2, o3);
        sets(s, setA, setO);
        boolean optionAtEvent = "E3a".equals(event) || (!"E3b".equals(event) && on);
        if (!"E1".equals(event)) {
            // the placed and computed tunnels: a trajectory with the option off, the computed one active
            nma.setTrajToAllTunnels(false);
            activate(computedInA ? a3 : o3);
            trajectory(s, r[0], 7);
            if ("E3a".equals(event)) {
                nma.setTrajToAllTunnels(true);
            } else if ("E3b".equals(event) || on) {
                // the trajectory before the event is one with the option on, the active tunnel in the computed tunnel's set: the
                // other set's tunnels are then placed and its own computed (SO: set A placed, set O computed)
                activate(computedInA ? a0 : o3);
                nma.setTrajToAllTunnels(true);
                trajectory(s, r[0], 7);
                if ("E3b".equals(event)) {
                    nma.setTrajToAllTunnels(false);
                }
            }
        }
        activate(a0);
        setA.addTunnel(a1);
        setO.addTunnel(o1);
        nma.setTrajToAllTunnels(optionAtEvent);
        Map<String, String> kindBefore = new LinkedHashMap<>();
        for (Tunnel t : Arrays.asList(a0, a1, a2, a3, o1, o2, o3)) {
            kindBefore.put(t.getName(), kind(t));
        }
        record(tag + "|kinds before the event " + kindBefore);
        switch (event) {
            case "E1":
                trajectory(s, r[0], 7);
                break;
            case "E4":
                drop(s, r[0]);
                break;
            case "E5":
                drop(s, r[0]);
                trajectory(s, r[0], 7);
                break;
            case "E6": {
                Structure back = saveAndReopen(tag);
                s = back;
                List<TunnelResult> sets = tunnels.getTunnelResults(back);
                Tunnel active = byName(back, a0.getName());
                Tunnel other = byName(back, o2.getName());
                assertTrue(tag + ": the tunnels came back", sets != null && active != null && other != null);
                activeSets().put(back, new LinkedHashSet<>(Arrays.asList(active.getTunnelResult(), other.getTunnelResult())));
                for (TunnelResult tr : sets) {
                    tunnels.addActiveTunnelResult(tr);
                }
                activate(active);
                nma.setTrajToAllTunnels(optionAtEvent);
                List<String> afterReopen = new ArrayList<>();
                for (String name : reference.keySet()) {
                    Tunnel t = byName(back, name);
                    afterReopen.add(name + " " + (t == null ? "missing" : kind(t) + " ids " + frames(t).keySet()));
                }
                record(tag + "|after the reopen: " + afterReopen);
                trajectory(back, nma.getLatestCompletedNMAResultByStructure(back).get(), 8);
                break;
            }
            default:
                trajectory(s, r[0], 8);
        }
        int n = s.getSnapshotCount();
        Tunnel activeNow = nma.getActiveTunnelByStruct(s);
        // the undeformed frames, read from the shown record: the frames whose coefficient is 0 (one frame after the drop)
        List<Integer> undeformed = new ArrayList<>();
        cz.caver.nma.ShownTrajectory shownRecord = nma.getShownTrajectory(s);
        if (n == 1) {
            undeformed.add(0);
        } else if (shownRecord != null) {
            for (int i = 0; i < shownRecord.coefficients.size(); i++) {
                if (shownRecord.coefficients.get(i) == 0f) {
                    undeformed.add(i);
                }
            }
        }
        record(tag + "|frames " + n + ", undeformed " + undeformed);
        assertTrue(tag + ": the undeformed frames read from the record", n == 1 || undeformed.size() == 2);
        List<String> red = new ArrayList<>();
        int serial = 0;
        for (Map.Entry<String, List<Vector4f>> e : reference.entrySet()) {
            String name = e.getKey();
            Tunnel t = byName(s, name);
            String want;
            boolean isActive = t != null && t == activeNow;
            String row = isActive ? "active" : event + "-" + (optionAtEvent ? "on" : "off") + "-" + kindBefore.get(name) + "-" + place.get(name);
            List<String> faults = new ArrayList<>();
            Map<Integer, String> got = t == null ? new TreeMap<Integer, String>() : frames(t);
            boolean follows = !"E4".equals(event) && (isActive || (optionAtEvent && "A".equals(place.get(name))));
            List<Integer> wantIds = new ArrayList<>();
            if (follows) {
                for (int i = 0; i < n; i++) {
                    wantIds.add(i);
                }
            } else {
                wantIds.addAll(undeformed);
            }
            if (t == null) {
                faults.add("the tunnel is not in the structure's sets");
            } else if (!new ArrayList<>(got.keySet()).equals(wantIds)) {
                faults.add("ids " + got.keySet() + " for " + n + " frames, wanted " + wantIds);
            }
            String ref = sph(e.getValue());
            if (t != null) {
                if (follows) {
                    want = "follows";
                    Map<Integer, String> oracle = recomputed(s, name, e.getValue(), serial++);
                    int differ = 0;
                    int first = -1;
                    for (int i = 0; i < n; i++) {
                        if (oracle.get(i) == null || !oracle.get(i).equals(got.get(i))) {
                            differ++;
                            first = first < 0 ? i : first;
                        }
                    }
                    if (differ > 0) {
                        faults.add(differ + " of " + n + " frames not its own recomputation (first " + first + "; recomputation ids "
                                + oracle.keySet() + ")");
                    }
                } else {
                    want = "E4".equals(event) ? "one frame, reference" : "reference at the undeformed frames only";
                    int differ = 0;
                    int first = -1;
                    for (int i : wantIds) {
                        if (!ref.equals(got.get(i))) {
                            differ++;
                            first = first < 0 ? i : first;
                        }
                    }
                    if (differ > 0) {
                        faults.add(differ + " of " + wantIds.size() + " undeformed frames not its reference spheres (first " + first + ")");
                    }
                }
            } else {
                want = "-";
            }
            record(tag + "|" + row + "|" + name + "|" + (faults.isEmpty() ? "GREEN" : "RED") + "|wanted " + want + "; frames " + n
                    + "; ids " + got.keySet() + (faults.isEmpty() ? "" : "; " + faults));
            if (!faults.isEmpty()) {
                red.add(row + " " + name + ": " + faults);
            }
        }
        record(tag + "|red " + red.size());
        assertTrue(tag + ": " + red, red.isEmpty());
    }

    /** M6-8's check of one moment: every tunnel a trajectory made holds a reference among its own snapshots. */
    static void referencesHeld(String moment, Structure s, List<String> faults) {
        for (TunnelResult r : tunnels.getTunnelResults(s)) {
            for (Tunnel t : r.getTunnels()) {
                boolean made = nma.getTunnelTrajectoryProvenance(t) == NMAController.TunnelTrajectoryProvenance.COMPUTED_BY_MODE_TRAJ
                        || (t.isSnapshotsFromTrajectorySweep() && t.getTunnelSnapshotCount() > 1);
                java.util.OptionalInt ref = nma.getActiveInitialTunnelSnapshotIdByTunnelOptional(t);
                boolean held = ref.isPresent() && t.getTunnelSnapshotById(ref.getAsInt()) != null;
                record("m68|" + moment + "|" + t.getName() + " " + nma.getTunnelTrajectoryProvenance(t) + " swept "
                        + t.isSnapshotsFromTrajectorySweep() + " ids " + frames(t).keySet() + " reference "
                        + (ref.isPresent() ? ref.getAsInt() : "none") + (made ? (held ? " held" : " NOT HELD") : ""));
                if (made && !held) {
                    faults.add(moment + ": " + t.getName() + " made by a trajectory, no reference among its snapshots");
                }
            }
        }
    }

    /**
     * M6-8 (the table's K4 rows): can a tunnel a trajectory computed be left with no reference held, or one not among its
     * snapshots, so that a later trajectory places it from snapshot 0, the -A end? Every way found: computed with the
     * option off and then made not active; computed by an all-tunnels trajectory; the drop and a trajectory after it;
     * saved and reopened; a trajectory after the reopen. At each, every tunnel a trajectory made holds a reference among
     * its own snapshots.
     */
    @Test
    public void m68_aComputedTunnelAlwaysHoldsItsReference() throws Exception {
        NMAResult[] r = new NMAResult[1];
        Structure s = prepared(r);
        List<Vector4f> study = LastActiveSetReadersTest.study(s);
        Tunnel a0 = AllStructureTunnelsTrajectoryTest.tunnelOf(60, "tun_cl_025_1", part(study, 0, study.size()));
        Tunnel a3 = AllStructureTunnelsTrajectoryTest.tunnelOf(1, "tun_cl_001_1", part(study, 0, 20));
        Tunnel o3 = AllStructureTunnelsTrajectoryTest.tunnelOf(4, "tun_cl_004_1", part(study, 2, 22));
        TunnelResult setA = AllStructureTunnelsTrajectoryTest.setOf(s, 1, a0, a3);
        TunnelResult setO = AllStructureTunnelsTrajectoryTest.setOf(s, 2, o3);
        sets(s, setA, setO);
        List<String> faults = new ArrayList<>();
        nma.setTrajToAllTunnels(false);
        activate(a3);
        trajectory(s, r[0], 7);
        referencesHeld("a3 computed, option off", s, faults);
        activate(o3);
        trajectory(s, r[0], 9);
        referencesHeld("o3 computed, a3 no longer active", s, faults);
        activate(a0);
        nma.setTrajToAllTunnels(true);
        trajectory(s, r[0], 7);
        referencesHeld("all tunnels of a0's set computed", s, faults);
        nma.setTrajToAllTunnels(false);
        drop(s, r[0]);
        referencesHeld("after the drop", s, faults);
        trajectory(s, r[0], 7);
        referencesHeld("a trajectory after the drop", s, faults);
        Structure back = saveAndReopen("m68");
        Tunnel active = byName(back, a0.getName());
        Tunnel other = byName(back, o3.getName());
        assertTrue("m68: the tunnels came back", active != null && other != null);
        activeSets().put(back, new LinkedHashSet<>(Arrays.asList(active.getTunnelResult(), other.getTunnelResult())));
        for (TunnelResult tr : tunnels.getTunnelResults(back)) {
            tunnels.addActiveTunnelResult(tr);
        }
        referencesHeld("after the reopen", back, faults);
        activate(active);
        trajectory(back, nma.getLatestCompletedNMAResultByStructure(back).get(), 8);
        referencesHeld("a trajectory after the reopen", back, faults);
        record("m68|faults " + faults.size() + " " + faults);
        assertTrue("m68: " + faults, faults.isEmpty());
    }

    /**
     * R6-1: a second tunnel set added and made active (setFirstTunnelActiveFromTunnelResult, as tunnelResultAdded calls it)
     * leaves the structure's active-set entry holding that set alone; then a tunnel of the first set made active, a
     * trajectory with the option off, and new modes (the drop): every tunnel of both sets is at the one frame left, with
     * its own reference spheres.
     */
    @Test
    public void e4_off_aSecondSetMadeActiveLast() throws Exception {
        NMAResult[] r = new NMAResult[1];
        Structure s = prepared(r);
        List<Vector4f> study = LastActiveSetReadersTest.study(s);
        Tunnel a0 = AllStructureTunnelsTrajectoryTest.tunnelOf(60, "tun_cl_025_1", part(study, 0, study.size()));
        Tunnel a2 = AllStructureTunnelsTrajectoryTest.tunnelOf(2, "tun_cl_002_1", part(study, 10, 35));
        Tunnel o2 = AllStructureTunnelsTrajectoryTest.tunnelOf(3, "tun_cl_003_1", part(study, 5, 30));
        String a2Own = sph(a2.getTunnelSnapshots().get(0).getSpheres());
        String o2Own = sph(o2.getTunnelSnapshots().get(0).getSpheres());
        TunnelResult setA = AllStructureTunnelsTrajectoryTest.setOf(s, 1, a0, a2);
        TunnelResult setO = AllStructureTunnelsTrajectoryTest.setOf(s, 2, o2);
        sets(s, setA, setO);
        Method first = NMAController.class.getDeclaredMethod("setFirstTunnelActiveFromTunnelResult", TunnelResult.class);
        first.setAccessible(true);
        first.invoke(nma, setO);
        record("r61|the structure's active-set entry after the second set's activation: " + activeSets().get(s).size()
                + " set(s), the first one in it " + activeSets().get(s).contains(setA));
        nma.setTrajToAllTunnels(false);
        activate(a0);
        trajectory(s, r[0], 7);
        record("r61|after the trajectory: " + a2.getName() + " ids " + frames(a2).keySet() + ", " + o2.getName() + " ids "
                + frames(o2).keySet());
        drop(s, r[0]);
        record("r61|after the drop: frames " + s.getSnapshotCount() + "; " + a2.getName() + " ids " + frames(a2).keySet() + ", "
                + o2.getName() + " ids " + frames(o2).keySet() + ", " + a0.getName() + " ids " + frames(a0).keySet());
        assertTrue("r61: one frame", s.getSnapshotCount() == 1);
        assertTrue("r61: " + a2.getName() + " at the one frame with its reference spheres: ids " + frames(a2).keySet(),
                frames(a2).keySet().equals(new java.util.TreeSet<>(Arrays.asList(0))) && a2Own.equals(frames(a2).get(0)));
        assertTrue("r61: " + o2.getName() + " at the one frame with its reference spheres: ids " + frames(o2).keySet(),
                frames(o2).keySet().equals(new java.util.TreeSet<>(Arrays.asList(0))) && o2Own.equals(frames(o2).get(0)));
    }

    /**
     * R6-4: a reopen whose frames are not saved (above the atom limit) and are rebuilt from the record; the load
     * re-resolves the tunnels' references while the structure may still show one frame. Then a tunnel of the active set
     * that an all-tunnels trajectory computed, not active, meets a trajectory with the option off: it is placed at the
     * undeformed frames with its own reference spheres, never from snapshot 0, the -A end.
     */
    @Test
    public void e6_off_rebuiltReopen() throws Exception {
        NMAResult[] r = new NMAResult[1];
        Structure s = prepared(r);
        List<Vector4f> study = LastActiveSetReadersTest.study(s);
        Tunnel a0 = AllStructureTunnelsTrajectoryTest.tunnelOf(60, "tun_cl_025_1", part(study, 0, study.size()));
        Tunnel a3 = AllStructureTunnelsTrajectoryTest.tunnelOf(1, "tun_cl_001_1", part(study, 0, 20));
        String a3Own = sph(a3.getTunnelSnapshots().get(0).getSpheres());
        TunnelResult setA = AllStructureTunnelsTrajectoryTest.setOf(s, 1, a0, a3);
        sets(s, setA);
        activate(a0);
        nma.setTrajToAllTunnels(true);
        trajectory(s, r[0], 7);
        nma.setTrajToAllTunnels(false);
        record("r64|before the save: " + a3.getName() + " " + kind(a3) + " ids " + frames(a3).keySet().size() + " reference "
                + nma.getActiveInitialTunnelSnapshotIdByTunnelOptional(a3));
        cz.caver.nma.NMAConfiguration configuration = cz.caver.nma.NMAConfiguration.getDefault();
        Object threshold = configuration.getParameter("TRAJECTORY_ATOM_THRESHOLD");
        configuration.setParameter("TRAJECTORY_ATOM_THRESHOLD", 1000);
        Structure back;
        try {
            back = saveAndReopen("r64");
        } finally {
            configuration.setParameter("TRAJECTORY_ATOM_THRESHOLD", threshold);
        }
        long until = System.currentTimeMillis() + 180_000;
        while (back.getSnapshotCount() == 1 && System.currentTimeMillis() < until) {
            Thread.sleep(100);
        }
        Thread.sleep(2000);
        SwingUtilities.invokeAndWait(() -> {
        });
        Tunnel active = byName(back, a0.getName());
        Tunnel other = byName(back, a3.getName());
        assertTrue("r64: the tunnels came back", active != null && other != null);
        record("r64|after the reopen: frames " + back.getSnapshotCount() + "; " + other.getName() + " "
                + nma.getTunnelTrajectoryProvenance(other) + " swept " + other.isSnapshotsFromTrajectorySweep() + " ids "
                + frames(other).keySet().size() + " reference " + nma.getActiveInitialTunnelSnapshotIdByTunnelOptional(other));
        activeSets().put(back, new LinkedHashSet<>(Arrays.asList(active.getTunnelResult())));
        tunnels.addActiveTunnelResult(active.getTunnelResult());
        activate(active);
        trajectory(back, nma.getLatestCompletedNMAResultByStructure(back).get(), 8);
        List<Integer> undeformed = new ArrayList<>();
        cz.caver.nma.ShownTrajectory shownRecord = nma.getShownTrajectory(back);
        for (int i = 0; shownRecord != null && i < shownRecord.coefficients.size(); i++) {
            if (shownRecord.coefficients.get(i) == 0f) {
                undeformed.add(i);
            }
        }
        Map<Integer, String> got = frames(other);
        record("r64|after the trajectory: frames " + back.getSnapshotCount() + ", undeformed " + undeformed + "; " + other.getName()
                + " ids " + got.keySet() + ", its reference spheres at them " + (!got.isEmpty() && got.values().stream()
                .allMatch(a3Own::equals)));
        assertEquals("r64: " + other.getName() + " at the undeformed frames", undeformed, new ArrayList<>(got.keySet()));
        for (Integer i : undeformed) {
            assertEquals("r64: " + other.getName() + "'s own reference spheres at frame " + i, a3Own, got.get(i));
        }
    }

    @Test
    public void e1_off() throws Exception {
        scenario("E1", false, true);
    }

    @Test
    public void e1_on() throws Exception {
        scenario("E1", true, true);
    }

    @Test
    public void e2_off_sa() throws Exception {
        scenario("E2", false, true);
    }

    @Test
    public void e2_off_so() throws Exception {
        scenario("E2", false, false);
    }

    @Test
    public void e2_on_sa() throws Exception {
        scenario("E2", true, true);
    }

    @Test
    public void e2_on_so() throws Exception {
        scenario("E2", true, false);
    }

    @Test
    public void e3a_sa() throws Exception {
        scenario("E3a", true, true);
    }

    @Test
    public void e3a_so() throws Exception {
        scenario("E3a", true, false);
    }

    @Test
    public void e3b_sa() throws Exception {
        scenario("E3b", false, true);
    }

    @Test
    public void e3b_so() throws Exception {
        scenario("E3b", false, false);
    }

    @Test
    public void e4_off_sa() throws Exception {
        scenario("E4", false, true);
    }

    @Test
    public void e4_off_so() throws Exception {
        scenario("E4", false, false);
    }

    @Test
    public void e4_on_sa() throws Exception {
        scenario("E4", true, true);
    }

    @Test
    public void e4_on_so() throws Exception {
        scenario("E4", true, false);
    }

    @Test
    public void e5_off_sa() throws Exception {
        scenario("E5", false, true);
    }

    @Test
    public void e5_off_so() throws Exception {
        scenario("E5", false, false);
    }

    @Test
    public void e5_on_sa() throws Exception {
        scenario("E5", true, true);
    }

    @Test
    public void e5_on_so() throws Exception {
        scenario("E5", true, false);
    }

    @Test
    public void e6_off_sa() throws Exception {
        scenario("E6", false, true);
    }

    @Test
    public void e6_off_so() throws Exception {
        scenario("E6", false, false);
    }

    @Test
    public void e6_on_sa() throws Exception {
        scenario("E6", true, true);
    }

    @Test
    public void e6_on_so() throws Exception {
        scenario("E6", true, false);
    }
}
