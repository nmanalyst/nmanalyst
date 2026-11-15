package cz.caver.nma.workspace;

import com.caversoft.sites.Site;
import com.caversoft.sites.SiteSource;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMAResult;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.stream.Collectors;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector4f;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.util.Lookup;

import static org.junit.Assert.assertTrue;

/**
 * "Apply to all tunnels of the active tunnel's set (slower)": with the box ticked and a trajectory computed on outp,
 * every tunnel of the set that holds the active tunnel follows the trajectory (one snapshot per frame, its own
 * undeformed spheres at the zero-coefficient frame), wherever that set stands among the structure's sets; a tunnel of
 * another set follows none and is on screen at the undeformed frames only, with its own reference spheres; a tunnel of
 * the set that cannot follow (no undeformed snapshot known without a guess)
 * stays as it was, and one status line and one log line name it, with no ERROR line per tunnel. Cases: two sets with
 * the active tunnel in the last one or in the first one, one set, and one set with a tunnel that cannot follow. Lines
 * start with "ALLTUN|".
 */
public class AllStructureTunnelsTrajectoryTest {

    private static final String RUN_END = "Runnable execution finished";
    private static NMAController nma;
    private static TunnelController tunnels;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.installColouring(AsyncTrackingTest.RecordingDialogs.class);
        nma = NetworkFixture.nma;
        tunnels = Lookup.getDefault().lookup(TunnelController.class);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        nma.setTrajToAllTunnels(false);
        NetworkFixture.uninstall();
    }

    static void record(String line) {
        System.out.println("ALLTUN|" + line);
    }

    static int lines(String fragment) {
        String all = RoundTrip.linesWith(fragment);
        return all.isEmpty() ? 0 : all.split("\n").length;
    }

    static void waitForRun(int ends) throws Exception {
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
        Thread.sleep(1000);
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    static Tunnel tunnelOf(int id, String name, List<Vector4f> spheres) {
        TunnelSnapshot snapshot = new TunnelSnapshot(1, 0);
        for (Vector4f v : spheres) {
            snapshot.addSphere(new Vector4f(v));
        }
        Tunnel t = new Tunnel(id);
        t.setName(name);
        t.addTunnelSnapshot(snapshot);
        return t;
    }

    static TunnelResult setOf(Structure s, int id, Tunnel... ts) {
        TunnelResult r = new TunnelResult(id, new Site(s, SiteSource.PDB), new HashSet<String>());
        for (Tunnel t : ts) {
            r.addTunnel(t);
        }
        return r;
    }

    /** A tunnel's snapshots: their ids and spheres, digested. */
    static String snapshots(Tunnel t) {
        StringBuilder sb = new StringBuilder();
        List<TunnelSnapshot> snaps = new ArrayList<>(t.getTunnelSnapshots());
        snaps.sort(java.util.Comparator.comparingInt(TunnelSnapshot::getSnapshotId));
        for (TunnelSnapshot ts : snaps) {
            sb.append(ts.getSnapshotId()).append(':').append(spheres(ts)).append('\n');
        }
        return snaps.size() + " " + TunnelSetsSharingCaverIdTest.sha(sb.toString());
    }

    static String spheres(TunnelSnapshot ts) {
        if (ts == null) {
            return "none";
        }
        StringBuilder sb = new StringBuilder();
        for (Vector4f v : ts.getSpheres()) {
            sb.append(String.format(java.util.Locale.ROOT, "%.4f %.4f %.4f %.4f\n", v.x, v.y, v.z, v.w));
        }
        return TunnelSetsSharingCaverIdTest.sha(sb.toString());
    }

    /** One case: the sets in order of activation; the active tunnel; the box ticked; mode 7's trajectory computed. */
    void run(String tag, List<TunnelResult> sets, Tunnel active, Structure s, NMAResult result) throws Exception {
        run(tag, sets, active, s, result, new ArrayList<String>());
    }

    /** As above; cannotFollow names the tunnels of the active tunnel's set that must stay as they were. */
    void run(String tag, List<TunnelResult> sets, Tunnel active, Structure s, NMAResult result, List<String> cannotFollow)
            throws Exception {
        run(tag, sets, active, s, result, cannotFollow, null);
    }

    /** As above; before is run once the sets and the active tunnel are in place, before the trajectory. */
    void run(String tag, List<TunnelResult> sets, Tunnel active, Structure s, NMAResult result, List<String> cannotFollow,
            Runnable before) throws Exception {
        for (TunnelResult r : sets) {
            tunnels.addTunnelResult(s, r);
            tunnels.addActiveTunnelResult(r);
        }
        @SuppressWarnings("unchecked")
        Map<Structure, LinkedHashSet<TunnelResult>> activeSets = (Map<Structure, LinkedHashSet<TunnelResult>>)
                TunnelSetsSharingCaverIdTest.field(nma, "activeTunnelResultStructSetMap");
        activeSets.put(s, new LinkedHashSet<>(sets));
        nma.setActiveTunnel(active, true);
        tunnels.addActiveTunnel(active);
        nma.setTrajToAllTunnels(true);
        java.util.Map<Tunnel, String> own = new java.util.LinkedHashMap<>();
        java.util.Map<Tunnel, String> asBefore = new java.util.LinkedHashMap<>();
        for (TunnelResult r : sets) {
            for (Tunnel t : r.getTunnels()) {
                own.put(t, spheres(t.getTunnelSnapshots().get(0)));
                asBefore.put(t, snapshots(t));
            }
        }
        if (before != null) {
            before.run();
        }
        int messages = AsyncTrackingTest.RecordingDialogs.MESSAGES.size();
        int logFrom = RoundTrip.log.lines.size();
        int ends = lines(RUN_END);
        nma.setActiveModeByStruct(s, NetworkFixture.mode(result, 7), false);
        nma.computeTraj(s);
        waitForRun(ends);
        int frames = s.getSnapshotCount();
        // the structure's zero-coefficient frame, as the application records it after a trajectory
        int mid = nma.getActiveInitialStructureSnapshotIdByStruct(s);
        record(tag + "|structure frames " + frames + ", zero-coefficient frame " + mid + "; active tunnel " + active.getName()
                + " of " + active.getTunnelResult().getName() + "; NMA's last active set "
                + nma.getLatestActiveTunnelResultByStruct(s).getName());
        List<String> faults = new ArrayList<>();
        List<String> all = new ArrayList<>(RoundTrip.log.lines.subList(logFrom, RoundTrip.log.lines.size()));
        for (Map.Entry<Tunnel, String> e : own.entrySet()) {
            Tunnel t = e.getKey();
            OptionalInt ref = nma.getActiveInitialTunnelSnapshotIdByTunnelOptional(t);
            TunnelSnapshot atMid = t.getTunnelSnapshotById(mid);
            boolean ownAtMid = atMid != null && spheres(atMid).equals(e.getValue());
            List<String> ids = new ArrayList<>();
            for (TunnelSnapshot ts : t.getTunnelSnapshots()) {
                ids.add(String.valueOf(ts.getSnapshotId()));
            }
            int skipped = 0;
            List<String> sources = new ArrayList<>();
            for (String l : all) {
                if (l.contains("No initial/mid snapshot ID set for tunnel " + t.getName() + ".")) {
                    skipped++;
                }
                if (l.contains("activeInitialTunnelSnapshotIdMap.put: tunnel=" + t.getName() + " ")) {
                    sources.add(l.substring(l.indexOf("new=")));
                }
                if (l.contains("tunnel " + t.getName() + " ") && (l.contains("Name-based matching failed")
                        || l.contains("Non-aligned, computed mid ID") || l.contains("using first snapshot ID"))) {
                    sources.add("GUESS: " + l.substring(l.indexOf("setActiveInitialTunnelSnapshotId")));
                }
            }
            record(tag + "|" + t.getTunnelResult().getName() + " " + t.getName() + " (id " + t.getId() + ")|snapshots "
                    + t.getTunnelSnapshotCount() + " ids " + ids + "|reference id " + (ref.isPresent() ? ref.getAsInt() : "none")
                    + "|own spheres at frame " + mid + " " + ownAtMid + "|ERROR skipped " + skipped + "|reference set by "
                    + sources);
            String who = t.getTunnelResult().getName() + " " + t.getName();
            boolean ofTheActiveSet = t.getTunnelResult() == active.getTunnelResult();
            if (skipped > 0) {
                faults.add(who + ": an ERROR line (" + skipped + ")");
            }
            if (ofTheActiveSet && !cannotFollow.contains(t.getName())) {
                if (t.getTunnelSnapshotCount() != frames) {
                    faults.add(who + ": " + t.getTunnelSnapshotCount() + " snapshots for " + frames + " frames");
                }
                if (!ownAtMid) {
                    faults.add(who + ": not its own spheres at the zero-coefficient frame");
                }
            } else if (ofTheActiveSet) {
                if (!snapshots(t).equals(asBefore.get(t))) {
                    faults.add(who + ": cannot follow, and was changed");
                }
            } else {
                // of another set: on screen at the undeformed frames only (the record's zero-coefficient frames), with its own
                // reference spheres
                List<String> undeformed = new ArrayList<>();
                List<Float> coefficients = nma.getShownTrajectory(s).coefficients;
                for (int i = 0; i < coefficients.size(); i++) {
                    if (coefficients.get(i) == 0f) {
                        undeformed.add(String.valueOf(i));
                    }
                }
                List<String> sorted = new ArrayList<>(ids);
                sorted.sort(java.util.Comparator.comparingInt(Integer::parseInt));
                boolean ownThere = true;
                for (String id : undeformed) {
                    ownThere &= spheres(t.getTunnelSnapshotById(Integer.parseInt(id))).equals(e.getValue());
                }
                if (!sorted.equals(undeformed) || !ownThere) {
                    faults.add(who + ": of another set, not on screen at the undeformed frames " + undeformed
                            + " only with its own reference spheres (ids " + sorted + ", own spheres there " + ownThere + ")");
                }
            }
        }
        List<String> told = new ArrayList<>(AsyncTrackingTest.RecordingDialogs.MESSAGES.subList(messages,
                AsyncTrackingTest.RecordingDialogs.MESSAGES.size()));
        List<String> applied = new ArrayList<>();
        for (String l : all) {
            if (l.contains("Trajectory applied to ")) {
                applied.add(l.substring(l.indexOf("Trajectory applied to ")));
            }
        }
        String status = org.openide.awt.StatusDisplayer.getDefault().getStatusText();
        record(tag + "|messages to the user " + told + "|status line '" + status + "'|log " + applied);
        int ofTheSet = active.getTunnelResult().getTunnels().size();
        String expected = "Trajectory applied to " + (ofTheSet - cannotFollow.size()) + " of " + ofTheSet + " tunnels of "
                + active.getTunnelResult().getName() + " of " + s.getName()
                + (cannotFollow.isEmpty() ? "." : "; " + cannotFollow.size() + " stay static: " + String.join(", ", cannotFollow) + ".");
        if (applied.size() != 1 || !applied.get(0).equals(expected)) {
            faults.add("one log line '" + expected + "' wanted, read " + applied);
        }
        record(tag + "|faults " + faults.size() + " " + faults);
        nma.setTrajToAllTunnels(false);
        for (Structure x : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(x);
        }
        @SuppressWarnings("unchecked")
        Map<Structure, List<TunnelResult>> results = (Map<Structure, List<TunnelResult>>)
                TunnelSetsSharingCaverIdTest.field(tunnels, "tunnelResults");
        results.clear();
        tunnels.getActiveTunnelResults().clear();
        activeSets.clear();
        RoundTrip.clearSession();
        assertTrue(tag + ": " + faults, faults.isEmpty());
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

    static List<Vector4f> part(List<Vector4f> all, int from, int to) {
        return new ArrayList<>(all.subList(from, to));
    }

    @Test
    public void a_twoSetsActiveTunnelInTheLastSet() throws Exception {
        NMAResult[] r = new NMAResult[1];
        Structure s = prepared(r);
        List<Vector4f> study = ReferenceNetData.caseStudyTunnel(s).getTunnelSnapshotById(0).getSpheres();
        Tunnel a1 = tunnelOf(1, "tun_cl_001_1", part(study, 0, 20));
        Tunnel a2 = tunnelOf(2, "tun_cl_002_1", part(study, 10, 35));
        Tunnel b1 = tunnelOf(60, "tun_cl_025_1", part(study, 0, study.size()));
        Tunnel b2 = tunnelOf(3, "tun_cl_003_1", part(study, 5, 30));
        run("a", Arrays.asList(setOf(s, 1, a1, a2), setOf(s, 2, b1, b2)), b1, s, r[0]);
    }

    @Test
    public void b_twoSetsActiveTunnelInTheFirstSet() throws Exception {
        NMAResult[] r = new NMAResult[1];
        Structure s = prepared(r);
        List<Vector4f> study = ReferenceNetData.caseStudyTunnel(s).getTunnelSnapshotById(0).getSpheres();
        Tunnel a1 = tunnelOf(60, "tun_cl_025_1", part(study, 0, study.size()));
        Tunnel a2 = tunnelOf(2, "tun_cl_002_1", part(study, 10, 35));
        Tunnel b1 = tunnelOf(1, "tun_cl_001_1", part(study, 0, 20));
        Tunnel b2 = tunnelOf(3, "tun_cl_003_1", part(study, 5, 30));
        run("b", Arrays.asList(setOf(s, 1, a1, a2), setOf(s, 2, b1, b2)), a1, s, r[0]);
    }

    @Test
    public void c_oneSet() throws Exception {
        NMAResult[] r = new NMAResult[1];
        Structure s = prepared(r);
        List<Vector4f> study = ReferenceNetData.caseStudyTunnel(s).getTunnelSnapshotById(0).getSpheres();
        Tunnel b1 = tunnelOf(60, "tun_cl_025_1", part(study, 0, study.size()));
        Tunnel b2 = tunnelOf(3, "tun_cl_003_1", part(study, 5, 30));
        run("c", Arrays.asList(setOf(s, 1, b1, b2)), b1, s, r[0]);
    }

    @Test
    public void d_oneSetWithATunnelThatCannotFollow() throws Exception {
        NMAResult[] r = new NMAResult[1];
        Structure s = prepared(r);
        List<Vector4f> study = ReferenceNetData.caseStudyTunnel(s).getTunnelSnapshotById(0).getSpheres();
        Tunnel b1 = tunnelOf(60, "tun_cl_025_1", part(study, 0, study.size()));
        Tunnel b2 = tunnelOf(3, "tun_cl_003_1", part(study, 5, 30));
        // three snapshots of no known undeformed one: not the structure's frames, and none named as its rest state
        Tunnel b3 = tunnelOf(9, "tun_cl_009_1", part(study, 0, 12));
        for (int k = 1; k <= 2; k++) {
            TunnelSnapshot extra = new TunnelSnapshot(k + 1, k);
            for (Vector4f v : part(study, 0, 12)) {
                extra.addSphere(new Vector4f(v.x + k, v.y, v.z, v.w));
            }
            b3.addTunnelSnapshot(extra);
        }
        run("d", Arrays.asList(setOf(s, 1, b1, b2, b3)), b1, s, r[0], Arrays.asList("tun_cl_009_1"));
    }

    /**
     * As d, with the tunnel that cannot follow given a reference by an earlier path (a click on it makes it active and
     * sets its reference by setActiveInitialTunnelSnapshotId's cases, here its first snapshot): it still has no
     * undeformed snapshot known without a guess, so it stays as it was and is named.
     */
    @Test
    public void e_aTunnelWithAGuessedReferenceStillCannotFollow() throws Exception {
        NMAResult[] r = new NMAResult[1];
        Structure s = prepared(r);
        List<Vector4f> study = ReferenceNetData.caseStudyTunnel(s).getTunnelSnapshotById(0).getSpheres();
        Tunnel b1 = tunnelOf(60, "tun_cl_025_1", part(study, 0, study.size()));
        Tunnel b2 = tunnelOf(3, "tun_cl_003_1", part(study, 5, 30));
        Tunnel b3 = tunnelOf(9, "tun_cl_009_1", part(study, 0, 12));
        for (int k = 1; k <= 2; k++) {
            TunnelSnapshot extra = new TunnelSnapshot(k + 1, k);
            for (Vector4f v : part(study, 0, 12)) {
                extra.addSphere(new Vector4f(v.x + k, v.y, v.z, v.w));
            }
            b3.addTunnelSnapshot(extra);
        }
        run("e", Arrays.asList(setOf(s, 1, b1, b2, b3)), b1, s, r[0], Arrays.asList("tun_cl_009_1"), () -> {
            nma.setActiveInitialTunnelSnapshotId(b3);
            OptionalInt guessed = nma.getActiveInitialTunnelSnapshotIdByTunnelOptional(b3);
            record("e|before the trajectory, " + b3.getName() + "'s reference by an earlier path: "
                    + (guessed.isPresent() ? guessed.getAsInt() : "none"));
        });
    }
}
