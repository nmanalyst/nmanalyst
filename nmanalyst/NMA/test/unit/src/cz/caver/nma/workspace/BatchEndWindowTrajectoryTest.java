package cz.caver.nma.workspace;

import com.caversoft.sites.Site;
import com.caversoft.sites.SiteSource;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.nma.NMAController;
import cz.caver.nma.StubWindowManager;
import cz.caver.nma.computation.ComputationHandle;
import cz.caver.nma.gui.NMATopComponent;
import cz.caver.nma.model.ModeTrajectory;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector4f;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;

/**
 * A sign-scan batch's end puts back what the structure showed at its start, its tunnel's frames included, with the NMA
 * window open as in the application: there the window answers NMAController.getTopCompModeTrajectory with a trajectory it
 * builds for its selected structure, which holds no frames. On outp with the case study's tunnel active, mode 7's
 * trajectory shown, a batch started and ended with no combination: structure and tunnel as before. Lines start with
 * "BATCHWIN|".
 */
public class BatchEndWindowTrajectoryTest {

    private static NMATopComponent window;

    @BeforeClass
    public static void install() throws Exception {
        BatchEndKeepsTrajectoryTest.install();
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
    }

    @AfterClass
    public static void uninstall() throws Exception {
        StubWindowManager.NMA_TOP_COMPONENT = null;
        retire(window);
        BatchEndKeepsTrajectoryTest.uninstall();
    }

    /**
     * A window made by a test class leaves the controllers it registered with (its init), so that no later class of the
     * JVM drives a window left with an empty model (a structure made active then throws in its list update).
     */
    static void retire(NMATopComponent w) {
        if (w == null) {
            return;
        }
        com.caversoft.structure.controller.StructureController sc = Lookup.getDefault().lookup(com.caversoft.structure.controller.StructureController.class);
        if (sc != null) {
            sc.removeStructureActivityListener(w);
            sc.removeStructureListener(w);
        }
        NetworkFixture.nma.removeListener(w);
        com.caversoft.tunnel.controller.TunnelController tc = Lookup.getDefault().lookup(com.caversoft.tunnel.controller.TunnelController.class);
        if (tc != null) {
            tc.removeTunnelEventListener(w);
        }
        cz.caver.workspace.WorkspaceController wc = Lookup.getDefault().lookup(cz.caver.workspace.WorkspaceController.class);
        if (wc != null) {
            wc.removeWorkspaceStateListener(w);
            wc.removeWorkspaceStateListener(w);
        }
    }

    @After
    public void release() throws Exception {
        StubWindowManager.NMA_TOP_COMPONENT = null;
        for (Structure x : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(x);
        }
        RoundTrip.clearSession();
    }

    /** As BatchEndKeepsTrajectoryTest.prepared, under the name given: outp, its modes, the case study's tunnel active. */
    static BatchEndKeepsTrajectoryTest.Prepared prepared(String name) throws Exception {
        NMAController nma = NetworkFixture.nma;
        BatchEndKeepsTrajectoryTest.Prepared p = new BatchEndKeepsTrajectoryTest.Prepared();
        p.s = NetworkFixture.open(NetworkFixture.outp(), name);
        Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, p.s));
        p.result = NetworkFixture.modes(p.s);
        List<String> names = NetworkFixture.chosenChains(p.s);
        nma.getInitialPositionMapByStruct(p.s, 0);
        // the chains the window builds its trajectory with, as the application sets them once modes exist
        nma.setActiveChainListByStruct(p.s, p.s.getChains().stream().filter(c -> names.contains(c.getIdentifier()))
                .collect(java.util.stream.Collectors.toList()));
        nma.addActiveModeTrajectorySet(p.s, new ModeTrajectory.Builder(p.s, null).chains(p.s.getChains().stream()
                .filter(c -> names.contains(c.getIdentifier())).collect(java.util.stream.Collectors.toList())).amplitude(5f).build());
        select(p.s);
        List<Vector4f> study = ReferenceNetData.caseStudyTunnel(p.s).getTunnelSnapshotById(0).getSpheres();
        TunnelSnapshot snapshot = new TunnelSnapshot(1, 0);
        for (Vector4f v : study) {
            snapshot.addSphere(new Vector4f(v));
        }
        p.tunnel = new Tunnel(60);
        p.tunnel.setName("tun_cl_025_1");
        p.tunnel.addTunnelSnapshot(snapshot);
        TunnelResult set = new TunnelResult(1, new Site(p.s, SiteSource.PDB), new HashSet<String>());
        set.addTunnel(p.tunnel);
        nma.setActiveTunnel(p.tunnel, true);
        return p;
    }

    static void record(String line) {
        System.out.println("BATCHWIN|" + line);
    }

    /**
     * The structure made the selected one on the screen thread, as a click makes it: a made window listens to the
     * selection and updates its Swing lists, which only the screen thread may do (off it, the list's layout raced).
     */
    static void select(Structure s) throws Exception {
        SwingUtilities.invokeAndWait(() -> RoundTrip.structures.setActiveStructure(s));
    }

    @Test
    public void aBatchEndedWithTheWindowOpenLeavesTheShownTrajectoryAndItsTunnel() throws Exception {
        NMAController nma = NetworkFixture.nma;
        BatchEndKeepsTrajectoryTest.Prepared p = prepared("outp");
        assertNotNull(BatchEndKeepsTrajectoryTest.trajectory(p, 7, 300_000) ? p : null);
        BatchEndKeepsTrajectoryTest.waitQuiet(60_000);
        String before = p.state();
        StubWindowManager.NMA_TOP_COMPONENT = window;
        assertSame("the window is the one the controller finds", window, WindowManager.getDefault().findTopComponent(NMATopComponent.UNIQUE_NAME));
        record("the window's trajectory is of " + nma.getTopCompModeTrajectory(p.s).getStructure().getName() + ", with "
                + nma.getTopCompModeTrajectory(p.s).getCurrSnapMapBySnapId().size() + " frame maps; the structure's latest "
                + (nma.getLatestActiveModeTrajectoryByStruct(p.s) == null ? "none" : nma.getLatestActiveModeTrajectoryByStruct(p.s).getCurrSnapMapBySnapId().size() + " frame maps"));
        ComputationHandle batch = nma.startSignScanWork(p.s);
        nma.endSignScanWork(p.s, batch);
        BatchEndKeepsTrajectoryTest.waitQuiet(60_000);
        String after = p.state();
        record("mode 7 shown, before the batch: " + before);
        record("after the batch's end with the window open: " + after + "; as before " + after.equals(before));
        assertEquals("after the batch's end, structure and tunnel show mode 7's trajectory as before", before, after);
    }

    /** The same with the window closed, as every other test runs: the control. */
    @Test
    public void aBatchEndedWithTheWindowClosedLeavesTheShownTrajectoryAndItsTunnel() throws Exception {
        NMAController nma = NetworkFixture.nma;
        BatchEndKeepsTrajectoryTest.Prepared p = prepared("outp");
        assertNotNull(BatchEndKeepsTrajectoryTest.trajectory(p, 7, 300_000) ? p : null);
        BatchEndKeepsTrajectoryTest.waitQuiet(60_000);
        String before = p.state();
        ComputationHandle batch = nma.startSignScanWork(p.s);
        nma.endSignScanWork(p.s, batch);
        BatchEndKeepsTrajectoryTest.waitQuiet(60_000);
        String after = p.state();
        record("window closed: before " + before + "; after " + after + "; as before " + after.equals(before));
        assertEquals("after the batch's end, structure and tunnel show mode 7's trajectory as before", before, after);
    }

    /** Two structures, the window's selection on the second while the first's batch ends: neither tunnel changes. */
    @Test
    public void aBatchEndedWhileAnotherStructureIsSelectedLeavesBothTunnels() throws Exception {
        NMAController nma = NetworkFixture.nma;
        BatchEndKeepsTrajectoryTest.Prepared p1 = prepared("outp");
        assertNotNull(BatchEndKeepsTrajectoryTest.trajectory(p1, 7, 300_000) ? p1 : null);
        BatchEndKeepsTrajectoryTest.waitQuiet(60_000);
        BatchEndKeepsTrajectoryTest.Prepared p2 = prepared("outp_two");
        assertNotNull(BatchEndKeepsTrajectoryTest.trajectory(p2, 9, 300_000) ? p2 : null);
        BatchEndKeepsTrajectoryTest.waitQuiet(60_000);
        String before1 = p1.state();
        String before2 = p2.state();
        select(p1.s);
        StubWindowManager.NMA_TOP_COMPONENT = window;
        ComputationHandle batch = nma.startSignScanWork(p1.s);
        select(p2.s);
        record("at the batch's end the window's trajectory is of " + nma.getTopCompModeTrajectory(p1.s).getStructure().getName());
        nma.endSignScanWork(p1.s, batch);
        BatchEndKeepsTrajectoryTest.waitQuiet(60_000);
        String after1 = p1.state();
        String after2 = p2.state();
        record("first structure: before " + before1 + "; after " + after1 + "; as before " + after1.equals(before1));
        record("second structure: before " + before2 + "; after " + after2 + "; as before " + after2.equals(before2));
        assertEquals("the batch's structure shows mode 7's trajectory and tunnel as before", before1, after1);
        assertEquals("the other structure's trajectory and tunnel are untouched", before2, after2);
    }
}
