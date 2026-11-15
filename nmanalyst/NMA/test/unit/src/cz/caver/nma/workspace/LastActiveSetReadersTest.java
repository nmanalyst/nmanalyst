package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMAResult;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector4f;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.util.Lookup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

/**
 * The readers of a structure's last active tunnel set other than "Apply to all tunnels of the active tunnel's set",
 * each with the active tunnel's set not the last active set (two sets, the active tunnel in the first; after a
 * workspace load the last active set is the last one loaded). Guards, green: fixTunnelSnapshotOnTrajectory never takes
 * its last-set fallback while the active tunnel has a snapshot; a set added outside a load becomes both the last active
 * set and the active tunnel's set before the snapshot remover reads it; findActiveTunnelForStructure resolves one active
 * tunnel whatever its set, and two of one set to none whatever the last set. Lines start with "LASTSET|"; the lines
 * marked "record" print what the option-off trajectory does to the sets' other tunnels, and what the finder gives for
 * active tunnels of two sets, neither the last (not asserted).
 */
public class LastActiveSetReadersTest {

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
        System.out.println("LASTSET|" + line);
    }

    @SuppressWarnings("unchecked")
    static Map<Structure, LinkedHashSet<TunnelResult>> activeSets() throws Exception {
        return (Map<Structure, LinkedHashSet<TunnelResult>>) TunnelSetsSharingCaverIdTest.field(nma,
                "activeTunnelResultStructSetMap");
    }

    @SuppressWarnings("unchecked")
    static Map<Structure, Tunnel> boundTunnels() throws Exception {
        return (Map<Structure, Tunnel>) TunnelSetsSharingCaverIdTest.field(nma, "activeTunnelByStruct");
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
        assertEquals("the trajectory run did not end", true, AllStructureTunnelsTrajectoryTest.lines(RUN_END) >= ends + 1);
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

    static List<Vector4f> study(Structure s) throws Exception {
        return ReferenceNetData.caseStudyTunnel(s).getTunnelSnapshotById(0).getSpheres();
    }

    static List<Vector4f> part(List<Vector4f> all, int from, int to) {
        return new ArrayList<>(all.subList(from, to));
    }

    /** The sets added to the tunnel controller (no event) and made the structure's active sets in this order. */
    static void sets(Structure s, TunnelResult... rs) throws Exception {
        for (TunnelResult r : rs) {
            tunnels.addTunnelResult(s, r);
            tunnels.addActiveTunnelResult(r);
        }
        activeSets().put(s, new LinkedHashSet<>(Arrays.asList(rs)));
    }

    static String ids(Tunnel t) {
        List<Integer> ids = new ArrayList<>();
        for (TunnelSnapshot ts : t.getTunnelSnapshots()) {
            ids.add(ts.getSnapshotId());
        }
        return ids.toString();
    }

    @After
    public void clean() throws Exception {
        nma.setTrajToAllTunnels(false);
        for (Structure x : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(x);
        }
        @SuppressWarnings("unchecked")
        Map<Structure, List<TunnelResult>> results = (Map<Structure, List<TunnelResult>>)
                TunnelSetsSharingCaverIdTest.field(tunnels, "tunnelResults");
        results.clear();
        tunnels.getActiveTunnelResults().clear();
        tunnels.clearActiveTunnels();
        activeSets().clear();
        RoundTrip.clearSession();
    }

    /**
     * fixTunnelSnapshotOnTrajectory's last-set branch (other tunnels' ids shifted from the active tunnel's mid id) runs
     * only when no reference snapshot is found; an active tunnel with no snapshot returns before, and one with a
     * snapshot takes its first as the last resort, so the branch is not reached. With the box unticked and the active
     * tunnel in the first of two sets: no "from scratch" line. Recorded: the option-off placement of the other tunnels
     * (recenterTunnelTrajectory's last set), for the active tunnel's set and for the last set.
     */
    @Test
    public void a_trajectoryWithTheActiveTunnelInTheFirstSet() throws Exception {
        NMAResult[] r = new NMAResult[1];
        Structure s = prepared(r);
        List<Vector4f> study = study(s);
        Tunnel a1 = AllStructureTunnelsTrajectoryTest.tunnelOf(60, "tun_cl_025_1", part(study, 0, study.size()));
        Tunnel a2 = AllStructureTunnelsTrajectoryTest.tunnelOf(2, "tun_cl_002_1", part(study, 10, 35));
        Tunnel b1 = AllStructureTunnelsTrajectoryTest.tunnelOf(1, "tun_cl_001_1", part(study, 0, 20));
        Tunnel b2 = AllStructureTunnelsTrajectoryTest.tunnelOf(3, "tun_cl_003_1", part(study, 5, 30));
        TunnelResult set1 = AllStructureTunnelsTrajectoryTest.setOf(s, 1, a1, a2);
        TunnelResult set2 = AllStructureTunnelsTrajectoryTest.setOf(s, 2, b1, b2);
        sets(s, set1, set2);
        nma.setActiveTunnel(a1, true);
        tunnels.addActiveTunnel(a1);
        nma.setTrajToAllTunnels(false);
        int logFrom = RoundTrip.log.lines.size();
        int ends = AllStructureTunnelsTrajectoryTest.lines(RUN_END);
        nma.setActiveModeByStruct(s, NetworkFixture.mode(r[0], 7), false);
        nma.computeTraj(s);
        waitForRun(ends);
        List<String> all = new ArrayList<>(RoundTrip.log.lines.subList(logFrom, RoundTrip.log.lines.size()));
        int fromScratch = 0;
        int fixes = 0;
        for (String l : all) {
            if (l.contains("Attempting full tunnel trajectory computation from scratch")) {
                fromScratch++;
            }
            if (l.contains("fixTunnelSnapshotOnTrajectory started for " + s.getName())) {
                fixes++;
            }
        }
        int frames = s.getSnapshotCount();
        int mid = nma.getActiveInitialStructureSnapshotIdByStruct(s);
        record("a|structure frames " + frames + ", zero-coefficient frame " + mid + "; active " + a1.getName() + " of "
                + set1.getName() + "; last active set " + nma.getLatestActiveTunnelResultByStruct(s).getName()
                + "; tunnel fixes " + fixes + "; from scratch " + fromScratch);
        for (Tunnel t : Arrays.asList(a1, a2, b1, b2)) {
            record("a|record|" + t.getTunnelResult().getName() + " " + t.getName() + " snapshots "
                    + t.getTunnelSnapshotCount() + " ids " + ids(t));
        }
        assertEquals("the last-set branch of fixTunnelSnapshotOnTrajectory ran", 0, fromScratch);
    }

    /**
     * With the option off, the active tunnel follows the trajectory and every other tunnel of the structure's active sets,
     * its own set's and the others', is placed at the undeformed frames (shown, and saved, where the protein is
     * undeformed). The active tunnel is in the first set, so the last active set is the other.
     */
    @Test
    public void d_theOptionOffPlacesEveryActiveSet() throws Exception {
        NMAResult[] r = new NMAResult[1];
        Structure s = prepared(r);
        List<Vector4f> study = study(s);
        Tunnel a1 = AllStructureTunnelsTrajectoryTest.tunnelOf(60, "tun_cl_025_1", part(study, 0, study.size()));
        Tunnel a2 = AllStructureTunnelsTrajectoryTest.tunnelOf(2, "tun_cl_002_1", part(study, 10, 35));
        Tunnel b1 = AllStructureTunnelsTrajectoryTest.tunnelOf(1, "tun_cl_001_1", part(study, 0, 20));
        Tunnel b2 = AllStructureTunnelsTrajectoryTest.tunnelOf(3, "tun_cl_003_1", part(study, 5, 30));
        TunnelResult set1 = AllStructureTunnelsTrajectoryTest.setOf(s, 1, a1, a2);
        TunnelResult set2 = AllStructureTunnelsTrajectoryTest.setOf(s, 2, b1, b2);
        sets(s, set1, set2);
        nma.setActiveTunnel(a1, true);
        tunnels.addActiveTunnel(a1);
        nma.setTrajToAllTunnels(false);
        int ends = AllStructureTunnelsTrajectoryTest.lines(RUN_END);
        nma.setActiveModeByStruct(s, NetworkFixture.mode(r[0], 7), false);
        nma.computeTraj(s);
        waitForRun(ends);
        int mid = nma.getActiveInitialStructureSnapshotIdByStruct(s);
        for (Tunnel t : Arrays.asList(a1, a2, b1, b2)) {
            record("d|" + t.getTunnelResult().getName() + " " + t.getName() + " snapshots " + t.getTunnelSnapshotCount() + " ids "
                    + ids(t) + "; last active set " + nma.getLatestActiveTunnelResultByStruct(s).getName() + "; zero frame " + mid);
        }
        assertEquals(a2.getName() + ", of the active tunnel's set, placed at the undeformed frames", true,
                a2.getTunnelSnapshotCount() > 1 && ids(a2).contains(String.valueOf(mid)));
        for (Tunnel t : Arrays.asList(b1, b2)) {
            // after a trajectory, frame 0 is its -A end: a static tunnel of another active set is shown, and later read,
            // at the undeformed frames too, not at snapshot 0
            assertEquals(t.getName() + ", of the other active set, placed at the undeformed frames", true,
                    t.getTunnelSnapshotCount() > 1 && ids(t).contains(String.valueOf(mid)));
        }
    }

    /**
     * As d, then new normal modes other than the shown ones (mode 8 turned the other way, then Compute): the structure shows
     * its base frame alone, and every static tunnel of its active sets is placed again, at that one frame (snapshot 0),
     * not left at the old trajectory's undeformed frames, where no frame is.
     */
    @Test
    public void e_aDropPlacesTheStaticTunnelsAtTheBaseFrame() throws Exception {
        NMAResult[] r = new NMAResult[1];
        Structure s = prepared(r);
        List<Vector4f> study = study(s);
        Tunnel a1 = AllStructureTunnelsTrajectoryTest.tunnelOf(60, "tun_cl_025_1", part(study, 0, study.size()));
        Tunnel a2 = AllStructureTunnelsTrajectoryTest.tunnelOf(2, "tun_cl_002_1", part(study, 10, 35));
        Tunnel b1 = AllStructureTunnelsTrajectoryTest.tunnelOf(1, "tun_cl_001_1", part(study, 0, 20));
        Tunnel b2 = AllStructureTunnelsTrajectoryTest.tunnelOf(3, "tun_cl_003_1", part(study, 5, 30));
        TunnelResult set1 = AllStructureTunnelsTrajectoryTest.setOf(s, 1, a1, a2);
        TunnelResult set2 = AllStructureTunnelsTrajectoryTest.setOf(s, 2, b1, b2);
        sets(s, set1, set2);
        nma.setActiveTunnel(a1, true);
        tunnels.addActiveTunnel(a1);
        nma.setTrajToAllTunnels(false);
        int ends = AllStructureTunnelsTrajectoryTest.lines(RUN_END);
        nma.setActiveModeByStruct(s, NetworkFixture.mode(r[0], 7), false);
        nma.computeTraj(s);
        waitForRun(ends);
        for (javax.vecmath.Vector3f v : NetworkFixture.mode(r[0], 8).getModeArrayList()) {
            v.negate();
        }
        for (javax.vecmath.Vector3f v : NetworkFixture.mode(r[0], 8).getVibrationalArrayList()) {
            v.negate();
        }
        int fixes = AllStructureTunnelsTrajectoryTest.lines("fixTunnelSnapshotOnTrajectory started for " + s.getName());
        java.util.concurrent.CompletableFuture<Object> published = new java.util.concurrent.CompletableFuture<>();
        nma.computeNormalModesAsync(s, published::complete).get(300, java.util.concurrent.TimeUnit.SECONDS);
        published.get(60, java.util.concurrent.TimeUnit.SECONDS);
        long until = System.currentTimeMillis() + 60_000;
        while (System.currentTimeMillis() < until
                && AllStructureTunnelsTrajectoryTest.lines("fixTunnelSnapshotOnTrajectory started for " + s.getName()) == fixes) {
            Thread.sleep(50);
        }
        Thread.sleep(3000);
        SwingUtilities.invokeAndWait(() -> {
        });
        for (Tunnel t : Arrays.asList(a1, a2, b1, b2)) {
            record("e|" + t.getTunnelResult().getName() + " " + t.getName() + " snapshots " + t.getTunnelSnapshotCount() + " ids "
                    + ids(t) + "; structure frames " + s.getSnapshotCount());
        }
        assertEquals("the drop leaves the base frame alone", 1, s.getSnapshotCount());
        for (Tunnel t : Arrays.asList(a2, b1, b2)) {
            assertEquals(t.getName() + ", a static tunnel, placed at the one frame", "[0]", ids(t));
        }
    }

    /** New normal modes other than the shown ones (mode 8 turned the other way, then Compute), the drop's fix awaited. */
    static void drop(Structure s, NMAResult[] r) throws Exception {
        for (javax.vecmath.Vector3f v : NetworkFixture.mode(r[0], 8).getModeArrayList()) {
            v.negate();
        }
        for (javax.vecmath.Vector3f v : NetworkFixture.mode(r[0], 8).getVibrationalArrayList()) {
            v.negate();
        }
        int fixes = AllStructureTunnelsTrajectoryTest.lines("fixTunnelSnapshotOnTrajectory started for " + s.getName());
        java.util.concurrent.CompletableFuture<Object> published = new java.util.concurrent.CompletableFuture<>();
        nma.computeNormalModesAsync(s, published::complete).get(300, java.util.concurrent.TimeUnit.SECONDS);
        published.get(60, java.util.concurrent.TimeUnit.SECONDS);
        long until = System.currentTimeMillis() + 60_000;
        while (System.currentTimeMillis() < until
                && AllStructureTunnelsTrajectoryTest.lines("fixTunnelSnapshotOnTrajectory started for " + s.getName()) == fixes) {
            Thread.sleep(50);
        }
        Thread.sleep(3000);
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    /** The spheres of a tunnel's snapshot, as text. */
    static String spheres(TunnelSnapshot ts) {
        StringBuilder b = new StringBuilder();
        for (Vector4f v : ts.getSpheres()) {
            b.append(v.x).append(' ').append(v.y).append(' ').append(v.z).append(' ').append(v.w).append(';');
        }
        return b.toString();
    }

    /**
     * f: a trajectory with "Apply to all tunnels of the active tunnel's set" on (every tunnel of that set follows it),
     * then the option off and new modes: the structure shows its base frame alone, and the set's other tunnel shows its
     * own undeformed geometry at that frame (snapshot 0), not the old modes' deformed frames.
     */
    @Test
    public void f_aDropAfterAnAllTunnelsTrajectoryLeavesTheUndeformedTunnels() throws Exception {
        NMAResult[] r = new NMAResult[1];
        Structure s = prepared(r);
        List<Vector4f> study = study(s);
        Tunnel a1 = AllStructureTunnelsTrajectoryTest.tunnelOf(60, "tun_cl_025_1", part(study, 0, study.size()));
        Tunnel a2 = AllStructureTunnelsTrajectoryTest.tunnelOf(2, "tun_cl_002_1", part(study, 10, 35));
        String a2Own = spheres(a2.getTunnelSnapshots().get(0));
        TunnelResult set1 = AllStructureTunnelsTrajectoryTest.setOf(s, 1, a1, a2);
        sets(s, set1);
        nma.setActiveTunnel(a1, true);
        tunnels.addActiveTunnel(a1);
        nma.setTrajToAllTunnels(true);
        int ends = AllStructureTunnelsTrajectoryTest.lines(RUN_END);
        nma.setActiveModeByStruct(s, NetworkFixture.mode(r[0], 7), false);
        nma.computeTraj(s);
        waitForRun(ends);
        record("f|after the all-tunnels trajectory: " + a2.getName() + " snapshots " + a2.getTunnelSnapshotCount() + " ids " + ids(a2));
        nma.setTrajToAllTunnels(false);
        drop(s, r);
        TunnelSnapshot at0 = a2.getTunnelSnapshotById(0);
        record("f|after the drop: structure frames " + s.getSnapshotCount() + "; " + a2.getName() + " ids " + ids(a2)
                + "; its own spheres at 0 " + (at0 != null && spheres(at0).equals(a2Own)));
        assertEquals("the drop leaves the base frame alone", 1, s.getSnapshotCount());
        assertEquals(a2.getName() + " at the one frame", "[0]", ids(a2));
        assertEquals(a2.getName() + "'s own undeformed geometry at that frame", a2Own, spheres(at0));
    }

    /**
     * g: a trajectory with the option off (the active set's other tunnel placed at the undeformed frames), then the option
     * on and new modes: that tunnel is at the one frame left (snapshot 0).
     */
    @Test
    public void g_aDropWithTheOptionOnLeavesAPlacedTunnelAtTheBaseFrame() throws Exception {
        NMAResult[] r = new NMAResult[1];
        Structure s = prepared(r);
        List<Vector4f> study = study(s);
        Tunnel a1 = AllStructureTunnelsTrajectoryTest.tunnelOf(60, "tun_cl_025_1", part(study, 0, study.size()));
        Tunnel a2 = AllStructureTunnelsTrajectoryTest.tunnelOf(2, "tun_cl_002_1", part(study, 10, 35));
        TunnelResult set1 = AllStructureTunnelsTrajectoryTest.setOf(s, 1, a1, a2);
        sets(s, set1);
        nma.setActiveTunnel(a1, true);
        tunnels.addActiveTunnel(a1);
        nma.setTrajToAllTunnels(false);
        int ends = AllStructureTunnelsTrajectoryTest.lines(RUN_END);
        nma.setActiveModeByStruct(s, NetworkFixture.mode(r[0], 7), false);
        nma.computeTraj(s);
        waitForRun(ends);
        record("g|after the trajectory, option off: " + a2.getName() + " ids " + ids(a2));
        nma.setTrajToAllTunnels(true);
        drop(s, r);
        record("g|after the drop, option on: structure frames " + s.getSnapshotCount() + "; " + a2.getName() + " ids " + ids(a2));
        assertEquals("the drop leaves the base frame alone", 1, s.getSnapshotCount());
        assertEquals(a2.getName() + " at the one frame", "[0]", ids(a2));
    }

    /** The own geometry of the second tunnel made by afterAnAllTunnelsTrajectory, read before its trajectory. */
    static String ownOfA2;

    /** The active set's two tunnels, the case study's (active) and a part of it, after an all-tunnels trajectory of mode 7. */
    static Tunnel[] afterAnAllTunnelsTrajectory(Structure s, NMAResult[] r) throws Exception {
        List<Vector4f> study = study(s);
        Tunnel a1 = AllStructureTunnelsTrajectoryTest.tunnelOf(60, "tun_cl_025_1", part(study, 0, study.size()));
        Tunnel a2 = AllStructureTunnelsTrajectoryTest.tunnelOf(2, "tun_cl_002_1", part(study, 10, 35));
        // the other tunnel's own geometry, before any trajectory
        ownOfA2 = spheres(a2.getTunnelSnapshots().get(0));
        sets(s, AllStructureTunnelsTrajectoryTest.setOf(s, 1, a1, a2));
        nma.setActiveTunnel(a1, true);
        tunnels.addActiveTunnel(a1);
        nma.setTrajToAllTunnels(true);
        trajectoryOf(s, r, 7);
        return new Tunnel[]{a1, a2};
    }

    static void trajectoryOf(Structure s, NMAResult[] r, int mode) throws Exception {
        int ends = AllStructureTunnelsTrajectoryTest.lines(RUN_END);
        nma.setActiveModeByStruct(s, NetworkFixture.mode(r[0], mode), false);
        nma.computeTraj(s);
        waitForRun(ends);
    }

    /**
     * h: as f, then with the option still off a trajectory again: the other tunnel, which follows no trajectory with the
     * option off, is placed at the undeformed frames with its own geometry, not left at frame 0, the -A end.
     */
    @Test
    public void h_aTrajectoryAfterTheDropPlacesTheOtherTunnelAtTheUndeformedFrames() throws Exception {
        NMAResult[] r = new NMAResult[1];
        Structure s = prepared(r);
        Tunnel[] t = afterAnAllTunnelsTrajectory(s, r);
        String a2Own = ownOfA2;
        nma.setTrajToAllTunnels(false);
        drop(s, r);
        record("h|after the drop: " + t[1].getName() + " ids " + ids(t[1]));
        trajectoryOf(s, r, 7);
        TunnelSnapshot at4 = t[1].getTunnelSnapshotById(4);
        record("h|after a trajectory, option off: structure frames " + s.getSnapshotCount() + "; " + t[1].getName() + " ids "
                + ids(t[1]) + "; its own spheres at 4 " + (at4 != null && spheres(at4).equals(a2Own)));
        assertEquals(t[1].getName() + " at the undeformed frames", "[4, 12]", ids(t[1]));
        assertEquals(t[1].getName() + "'s own geometry there", a2Own, spheres(at4));
    }

    /**
     * i: an all-tunnels trajectory of mode 7, then the option off and a trajectory of mode 8: the other tunnel does not keep
     * mode 7's frames beside mode 8's structure; it is placed at the undeformed frames with its own geometry.
     */
    @Test
    public void i_withTheOptionOffTheOtherTunnelKeepsNoEarlierModesFrames() throws Exception {
        NMAResult[] r = new NMAResult[1];
        Structure s = prepared(r);
        Tunnel[] t = afterAnAllTunnelsTrajectory(s, r);
        String a2Own = ownOfA2;
        record("i|after the all-tunnels trajectory of mode 7: " + t[1].getName() + " ids " + ids(t[1]));
        nma.setTrajToAllTunnels(false);
        trajectoryOf(s, r, 8);
        TunnelSnapshot at4 = t[1].getTunnelSnapshotById(4);
        record("i|after mode 8's trajectory, option off: " + t[1].getName() + " ids " + ids(t[1]) + "; its own spheres at 4 "
                + (at4 != null && spheres(at4).equals(a2Own)));
        assertEquals(t[1].getName() + " at the undeformed frames", "[4, 12]", ids(t[1]));
        assertEquals(t[1].getName() + "'s own geometry there", a2Own, spheres(at4));
    }

    /**
     * removeAllNonMidSnapshotsFromActiveTunnel reads the last active set; it is called only from tunnelResultAdded
     * outside a workspace load (its two paths), after a new set with no active tunnel has been made the structure's
     * only active set and its first tunnel the active one. With an earlier set holding the active tunnel, a set added
     * then is both the last active set and the active tunnel's set.
     */
    @Test
    public void b_aSetAddedOutsideALoadIsTheLastSetAndHoldsTheActiveTunnel() throws Exception {
        NMAResult[] r = new NMAResult[1];
        Structure s = prepared(r);
        List<Vector4f> study = study(s);
        Tunnel a1 = AllStructureTunnelsTrajectoryTest.tunnelOf(60, "tun_cl_025_1", part(study, 0, study.size()));
        Tunnel a2 = AllStructureTunnelsTrajectoryTest.tunnelOf(2, "tun_cl_002_1", part(study, 10, 35));
        TunnelResult set1 = AllStructureTunnelsTrajectoryTest.setOf(s, 1, a1, a2);
        sets(s, set1);
        nma.setActiveTunnel(a1, true);
        tunnels.addActiveTunnel(a1);
        Tunnel x1 = AllStructureTunnelsTrajectoryTest.tunnelOf(1, "tun_cl_001_1", part(study, 0, 20));
        Tunnel x2 = AllStructureTunnelsTrajectoryTest.tunnelOf(3, "tun_cl_003_1", part(study, 5, 30));
        TunnelResult added = AllStructureTunnelsTrajectoryTest.setOf(s, 2, x1, x2);
        tunnels.addTunnelResult(s, added);
        String activeOfTheAdded = tunnels.getActiveTunnels(added).toString();
        nma.tunnelResultAdded(new TunnelEvent(tunnels, s, added, null, null));
        Tunnel active = nma.getActiveTunnelByStruct(s);
        TunnelResult last = nma.getLatestActiveTunnelResultByStruct(s);
        record("b|active tunnels of the added set before the event " + activeOfTheAdded + "; after: last active set "
                + (last != null ? last.getName() : "none") + ", active tunnel " + (active != null ? active.getName() + " of "
                + active.getTunnelResult().getName() : "none") + "; " + a1.getName() + " ids " + ids(a1) + ", "
                + a2.getName() + " ids " + ids(a2));
        assertSame("the added set is the last active set", added, last);
        assertSame("the active tunnel is of the added set", added, active.getTunnelResult());
        assertEquals(a1.getName() + "'s snapshots", "[0]", ids(a1));
        assertEquals(a2.getName() + "'s snapshots", "[0]", ids(a2));
    }

    /**
     * findActiveTunnelForStructure reads the last active set only when no tunnel is bound and several are active: one
     * active tunnel is resolved whatever its set; two active tunnels of one set resolve to none whether that set is
     * the last or not (several tunnels of one set). Recorded: one active tunnel in each of two sets, neither the last.
     */
    @Test
    public void c_theFinderWithActiveTunnelsOutsideTheLastSet() throws Exception {
        NMAResult[] r = new NMAResult[1];
        Structure s = prepared(r);
        List<Vector4f> study = study(s);
        Tunnel a1 = AllStructureTunnelsTrajectoryTest.tunnelOf(60, "tun_cl_025_1", part(study, 0, study.size()));
        Tunnel a2 = AllStructureTunnelsTrajectoryTest.tunnelOf(2, "tun_cl_002_1", part(study, 10, 35));
        Tunnel b1 = AllStructureTunnelsTrajectoryTest.tunnelOf(1, "tun_cl_001_1", part(study, 0, 20));
        Tunnel c1 = AllStructureTunnelsTrajectoryTest.tunnelOf(4, "tun_cl_004_1", part(study, 5, 30));
        TunnelResult set1 = AllStructureTunnelsTrajectoryTest.setOf(s, 1, a1, a2);
        TunnelResult set2 = AllStructureTunnelsTrajectoryTest.setOf(s, 2, b1);
        TunnelResult set3 = AllStructureTunnelsTrajectoryTest.setOf(s, 3, c1);
        sets(s, set1, set3, set2);
        boundTunnels().remove(s);
        Method find = NMAController.class.getDeclaredMethod("findActiveTunnelForStructure", Structure.class);
        find.setAccessible(true);

        tunnels.clearActiveTunnels();
        tunnels.addActiveTunnel(a1);
        Tunnel one = (Tunnel) find.invoke(nma, s);
        record("c|active " + a1.getName() + " of " + set1.getName() + ", last set " + set2.getName() + ": "
                + (one != null ? one.getName() : "none"));
        assertSame("one active tunnel of the first set", a1, one);

        tunnels.addActiveTunnel(a2);
        Tunnel twoNotLast = (Tunnel) find.invoke(nma, s);
        activeSets().put(s, new LinkedHashSet<>(Arrays.asList(set3, set2, set1)));
        Tunnel twoLast = (Tunnel) find.invoke(nma, s);
        record("c|active " + a1.getName() + " and " + a2.getName() + " of " + set1.getName() + ": last set " + set2.getName()
                + " gives " + (twoNotLast != null ? twoNotLast.getName() : "none") + ", last set " + set1.getName()
                + " gives " + (twoLast != null ? twoLast.getName() : "none"));
        assertNull("two active tunnels of one set, that set not the last", twoNotLast);
        assertNull("two active tunnels of one set, that set the last", twoLast);

        tunnels.clearActiveTunnels();
        tunnels.addActiveTunnel(a1);
        tunnels.addActiveTunnel(c1);
        activeSets().put(s, new LinkedHashSet<>(Arrays.asList(set1, set3, set2)));
        Tunnel spreadNotLast = (Tunnel) find.invoke(nma, s);
        activeSets().put(s, new LinkedHashSet<>(Arrays.asList(set3, set2, set1)));
        Tunnel spreadFirstLast = (Tunnel) find.invoke(nma, s);
        record("c|record|active " + a1.getName() + " of " + set1.getName() + " and " + c1.getName() + " of " + set3.getName()
                + ": last set " + set2.getName() + " gives " + (spreadNotLast != null ? spreadNotLast.getName() : "none")
                + ", last set " + set1.getName() + " gives " + (spreadFirstLast != null ? spreadFirstLast.getName() : "none"));
    }
}
