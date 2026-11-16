package cz.caver.nma.workspace;

import com.caversoft.loader.LoaderController;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.nma.NMAController;
import cz.caver.nma.ShownTrajectory;
import cz.caver.nma.StubWindowManager;
import cz.caver.nma.computation.SafePoints;
import cz.caver.nma.gui.NMATopComponent;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMAResult;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector4f;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.util.Lookup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * M6-3: a workspace with two structures, each with a tunnel set, opened with the NMA window on the other structure. outp
 * shows mode 7's trajectory with its active tunnel (17 snapshots); outp_b, a copy of outp, has its own tunnel set and no
 * trajectory (one frame). Saved with the window open on outp_b; reopened with the window open, outp_b made the selected
 * structure while the load is held at its start. After the reopen each tunnel is its own structure's, as saved, and each
 * trajectory's record is its own structure's; the load's mapping of outp's tunnel names no other structure's frame
 * count, in its log line or in a dialog. Lines start with "TWOWIN|".
 */
public class TwoStructuresWindowLoadTest {

    private static NMATopComponent window;
    private static List<Object> members;
    private static TunnelController tunnels;
    private static final List<String> DIALOGS = new CopyOnWriteArrayList<>();
    private static Thread closer;

    @BeforeClass
    public static void install() throws Exception {
        BatchEndKeepsTrajectoryTest.install();
        tunnels = Lookup.getDefault().lookup(TunnelController.class);
        members = TestWorkspace.registerAsTheApplicationDoes(RoundTrip.workspace, LoaderController.class,
                NMAController.class, TunnelController.class);
        AtomicReference<Object> made = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                made.set(new NMATopComponent());
            } catch (Throwable t) {
                made.set(t);
            }
        });
        if (made.get() instanceof Throwable) {
            throw new AssertionError("the NMA window could not be made", (Throwable) made.get());
        }
        window = (NMATopComponent) made.get();
        closer = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    for (java.awt.Window w : java.awt.Window.getWindows()) {
                        if (w instanceof java.awt.Dialog && w.isShowing()) {
                            String title = ((java.awt.Dialog) w).getTitle();
                            DIALOGS.add(title);
                            record("dialog closed: " + title);
                            SwingUtilities.invokeAndWait(w::dispose);
                        }
                    }
                    Thread.sleep(50);
                } catch (InterruptedException stop) {
                    return;
                } catch (Exception again) {
                    // look again
                }
            }
        }, "twowin-dialog-closer");
        closer.setDaemon(true);
        closer.start();
    }

    @AfterClass
    @SuppressWarnings("unchecked")
    public static void uninstall() throws Exception {
        if (closer != null) {
            closer.interrupt();
        }
        StubWindowManager.NMA_TOP_COMPONENT = null;
        for (Structure x : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(x);
        }
        ((Map<?, ?>) TunnelSetsSharingCaverIdTest.field(tunnels, "tunnelResults")).clear();
        tunnels.getActiveTunnelResults().clear();
        tunnels.clearActiveTunnels();
        RoundTrip.clearSession();
        BatchEndWindowTrajectoryTest.retire(window);
        BatchEndKeepsTrajectoryTest.uninstall();
    }

    static void record(String line) {
        System.out.println("TWOWIN|" + line);
    }

    @SuppressWarnings("unchecked")
    static boolean withMembers(java.util.concurrent.Callable<Boolean> step) throws Exception {
        RoundTrip.isolate();
        RoundTrip.workspace.removeWorkspaceListener(RoundTrip.loader);
        RoundTrip.workspace.removeWorkspaceDataListener(RoundTrip.loader);
        ((List<com.caversoft.tunnel.controller.TunnelListener>) TunnelSetsSharingCaverIdTest.field(tunnels, "tunnelEventListeners"))
                .removeIf(l -> l != NetworkFixture.nma);
        TestWorkspace.registerMembers(RoundTrip.workspace, members);
        RoundTrip.structures.addStructureListener(NetworkFixture.nma);
        cz.caver.controller.selection.SelectionController selection
                = Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class);
        RoundTrip.structures.addStructureListener(selection);
        try {
            return step.call();
        } finally {
            RoundTrip.structures.removeStructureListener(selection);
            RoundTrip.structures.removeStructureListener(NetworkFixture.nma);
            RoundTrip.isolate();
            RoundTrip.workspace.addWorkspaceListener(RoundTrip.loader);
            RoundTrip.workspace.addWorkspaceDataListener(RoundTrip.loader);
        }
    }

    static Map<Integer, String> snapshots(Tunnel t) {
        Map<Integer, String> m = new TreeMap<>();
        for (TunnelSnapshot ts : new ArrayList<>(t.getTunnelSnapshots())) {
            StringBuilder sb = new StringBuilder();
            for (Vector4f v : ts.getSpheres()) {
                sb.append(String.format(Locale.ROOT, "%.4f %.4f %.4f %.4f;", v.x, v.y, v.z, v.w));
            }
            m.put(ts.getSnapshotId(), sb.toString());
        }
        return m;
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

    /** outp_b: a copy of outp with its modes, its chains, a panel trajectory set and its own tunnel set (active); no trajectory. */
    static Tunnel other(Structure b) throws Exception {
        NMAController nma = NetworkFixture.nma;
        Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, b));
        NetworkFixture.modes(b);
        List<String> names = NetworkFixture.chosenChains(b);
        nma.getInitialPositionMapByStruct(b, 0);
        nma.setActiveChainListByStruct(b, b.getChains().stream().filter(c -> names.contains(c.getIdentifier()))
                .collect(Collectors.toList()));
        nma.addActiveModeTrajectorySet(b, new ModeTrajectory.Builder(b, null).chains(b.getChains().stream()
                .filter(c -> names.contains(c.getIdentifier())).collect(Collectors.toList())).amplitude(5f).build());
        List<Vector4f> study = ReferenceNetData.caseStudyTunnel(b).getTunnelSnapshotById(0).getSpheres();
        Tunnel t = TunnelSetsSharingCaverIdTest.tunnelOf("tun_cl_025_1", study);
        TunnelResult set = TunnelSetsSharingCaverIdTest.setOf(b, 1, "SET#1", t);
        tunnels.addTunnelResult(b, set);
        tunnels.addActiveTunnelResult(set);
        nma.setActiveTunnel(t, true);
        tunnels.addActiveTunnel(t);
        return t;
    }

    @Test
    public void eachTunnelAndRecordStaysItsOwnStructuresWithTheWindowOnTheOther() throws Exception {
        NMAController nma = NetworkFixture.nma;
        BatchEndKeepsTrajectoryTest.Prepared p = BatchEndWindowTrajectoryTest.prepared("outp");
        TunnelResult setA = p.tunnel.getTunnelResult();
        setA.setName("SET#1");
        tunnels.addTunnelResult(p.s, setA);
        tunnels.addActiveTunnelResult(setA);
        tunnels.addActiveTunnel(p.tunnel);
        assertTrue(BatchEndKeepsTrajectoryTest.trajectory(p, 7, 300_000));
        BatchEndKeepsTrajectoryTest.waitQuiet(60_000);
        Structure b = NetworkFixture.open(NetworkFixture.outp(), "outp_b");
        Tunnel tb = other(b);
        Map<Integer, String> outpTunnel = snapshots(p.tunnel);
        Map<Integer, String> otherTunnel = snapshots(tb);
        ShownTrajectory outpRecord = nma.getShownTrajectory(p.s);
        record("before the save: outp frames " + p.s.getSnapshotCount() + ", its tunnel ids " + outpTunnel.keySet()
                + ", its record " + (outpRecord == null ? "none" : outpRecord.frameCount + " frames, modes " + outpRecord.modes)
                + "; outp_b frames " + b.getSnapshotCount() + ", its tunnel ids " + otherTunnel.keySet() + ", its record "
                + nma.getShownTrajectory(b));
        // the window open on the other structure
        StubWindowManager.NMA_TOP_COMPONENT = window;
        BatchEndWindowTrajectoryTest.select(b);
        BatchEndKeepsTrajectoryTest.waitQuiet(30_000);
        File cws = new File(RoundTrip.folder("twowin"), "twowin.cws");
        boolean saved = withMembers(() -> RoundTrip.workspace.save(cws, true, true));
        for (Structure x : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(x);
        }
        ((Map<?, ?>) TunnelSetsSharingCaverIdTest.field(tunnels, "tunnelResults")).clear();
        tunnels.getActiveTunnelResults().clear();
        tunnels.clearActiveTunnels();
        RoundTrip.clearSession();
        int from = RoundTrip.log.lines.size();
        int nmaLoaded = AllStructureTunnelsTrajectoryTest.lines("(NMA load part) completed successfully");
        String exit = "processTrajectory EXIT: outp";
        int exits = AllStructureTunnelsTrajectoryTest.lines(exit);
        DIALOGS.clear();
        // the window stays open through the reopen; the load held at its start while outp_b is made the selected structure
        SafePoints.Hold hold = SafePoints.hold("workspace.load", "NMA");
        ExecutorService loader = Executors.newSingleThreadExecutor();
        Future<Boolean> loading;
        boolean loaded;
        try {
            loading = loader.submit(() -> withMembers(() -> RoundTrip.workspace.load(cws)));
            boolean reached = hold.awaitReached(300);
            Structure heldB = RoundTrip.structure("outp_b");
            record("the load held: " + reached + "; structures " + RoundTrip.structures.getStructures().stream()
                    .map(Structure::getName).collect(Collectors.toList()));
            if (heldB != null) {
                BatchEndWindowTrajectoryTest.select(heldB);
            }
            hold.release();
            loaded = loading.get(300, TimeUnit.SECONDS);
        } finally {
            hold.release();
            loader.shutdown();
        }
        long end = System.currentTimeMillis() + 240_000;
        while (System.currentTimeMillis() < end && (AllStructureTunnelsTrajectoryTest.lines("(NMA load part) completed successfully") < nmaLoaded + 1
                || AllStructureTunnelsTrajectoryTest.lines(exit) < exits + 1)) {
            Thread.sleep(50);
        }
        BatchEndKeepsTrajectoryTest.waitQuiet(60_000);
        Thread.sleep(2000);
        SwingUtilities.invokeAndWait(() -> {
        });
        Structure a2 = RoundTrip.structure("outp");
        Structure b2 = RoundTrip.structure("outp_b");
        assertTrue("saved " + saved + ", reopened " + loaded, saved && loaded && a2 != null && b2 != null);
        Tunnel ta2 = byName(a2, p.tunnel.getName());
        Tunnel tb2 = byName(b2, tb.getName());
        ShownTrajectory recordA = nma.getShownTrajectory(a2);
        ShownTrajectory recordB = nma.getShownTrajectory(b2);
        Structure selected = nma.getSelectedStructure();
        List<String> mapping = new ArrayList<>();
        for (String l : new ArrayList<>(RoundTrip.log.lines.subList(from, RoundTrip.log.lines.size()))) {
            if (l.contains("Workspace Load: Mismatch") || l.contains("applyPendingWorkspaceTunnelSnapshots") && l.contains("ENTRY")
                    || l.contains("has been mapped to structure")) {
                mapping.add(l.trim());
            }
        }
        record("after the reopen: selected " + (selected == null ? "none" : selected.getName()) + "; outp frames "
                + a2.getSnapshotCount() + ", its tunnel " + (ta2 == null ? "missing" : "ids " + snapshots(ta2).keySet()
                + ", its structure " + ta2.getStructure().getName() + ", as saved " + snapshots(ta2).equals(outpTunnel)
                + ", reference " + nma.getActiveInitialTunnelSnapshotIdByTunnelOptional(ta2)) + ", its record "
                + (recordA == null ? "none" : recordA.frameCount + " frames, modes " + recordA.modes));
        record("after the reopen: outp_b frames " + b2.getSnapshotCount() + ", its tunnel " + (tb2 == null ? "missing"
                : "ids " + snapshots(tb2).keySet() + ", its structure " + tb2.getStructure().getName() + ", as saved "
                + snapshots(tb2).equals(otherTunnel)) + ", its record " + recordB);
        record("the mapping's lines: " + mapping);
        record("dialogs: " + DIALOGS);
        assertTrue("outp's tunnel came back", ta2 != null && ta2.getStructure() == a2);
        assertTrue("outp_b's tunnel came back", tb2 != null && tb2.getStructure() == b2);
        assertEquals("outp's tunnel as saved", outpTunnel, snapshots(ta2));
        assertEquals("outp_b's tunnel as saved", otherTunnel, snapshots(tb2));
        assertTrue("outp's record is its own", recordA != null && recordA.frameCount == a2.getSnapshotCount()
                && recordA.frameCount == outpRecord.frameCount && recordA.modes.equals(outpRecord.modes));
        assertTrue("outp_b has no record", recordB == null);
        assertTrue("no dialog: " + DIALOGS, DIALOGS.isEmpty());
        for (String l : mapping) {
            assertTrue("the mapping names no other structure's frame count: " + l, !l.contains("Mismatch"));
        }
    }
}
