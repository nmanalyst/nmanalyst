package cz.caver.nma.workspace;

import com.caversoft.loader.LoaderController;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.NMAResult;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.vecmath.Vector4f;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.util.Lookup;

import static org.junit.Assert.assertTrue;

/**
 * A structure's SNMV and CNMV charts are not saved when its active tunnel's current chart has not been computed (the
 * cache holds charts of another tunnel of the structure); the save then writes one WARN log line per chart naming the
 * structure, the tunnel and the chart. What is saved does not change. Lines start with "NOTSAVED|".
 */
public class ChartsNotSavedLineTest {

    private static NMAController nma;
    private static TunnelController tunnels;
    private static List<Object> members;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.installColouring(AsyncTrackingTest.RecordingDialogs.class);
        nma = NetworkFixture.nma;
        tunnels = Lookup.getDefault().lookup(TunnelController.class);
        members = TestWorkspace.registerAsTheApplicationDoes(RoundTrip.workspace, LoaderController.class,
                NMAController.class, TunnelController.class);
    }

    @AfterClass
    @SuppressWarnings("unchecked")
    public static void uninstall() throws Exception {
        for (Structure x : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(x);
        }
        // the tunnel set made here leaves the tunnel controller, as a later class's reopen would otherwise meet it
        ((Map<Structure, List<TunnelResult>>) TunnelSetsSharingCaverIdTest.field(tunnels, "tunnelResults")).clear();
        tunnels.getActiveTunnelResults().clear();
        tunnels.clearActiveTunnels();
        RoundTrip.clearSession();
        NetworkFixture.uninstall();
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

    @SuppressWarnings("unchecked")
    static boolean save(File cws) throws Exception {
        RoundTrip.isolate();
        RoundTrip.workspace.removeWorkspaceListener(RoundTrip.loader);
        RoundTrip.workspace.removeWorkspaceDataListener(RoundTrip.loader);
        ((List<com.caversoft.tunnel.controller.TunnelListener>) TunnelSetsSharingCaverIdTest.field(tunnels, "tunnelEventListeners"))
                .removeIf(l -> l != nma);
        TestWorkspace.registerMembers(RoundTrip.workspace, members);
        try {
            return RoundTrip.workspace.save(cws, true, true);
        } finally {
            RoundTrip.isolate();
            RoundTrip.workspace.addWorkspaceListener(RoundTrip.loader);
            RoundTrip.workspace.addWorkspaceDataListener(RoundTrip.loader);
        }
    }

    @Test
    public void chartsLeftOutOfASaveAreNamedInTheLog() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outp(), "outp");
        Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, s));
        NMAResult result = NetworkFixture.modes(s);
        nma.getInitialPositionMapByStruct(s, 0);
        RoundTrip.structures.setActiveStructure(s);
        nma.addModeInActiveCombinationOrCreate(s, TunnelSetsSharingCaverIdTest.six(result));
        List<Vector4f> study = ReferenceNetData.caseStudyTunnel(s).getTunnelSnapshotById(0).getSpheres();
        Tunnel charted = AllStructureTunnelsTrajectoryTest.tunnelOf(60, "tun_cl_025_1", study);
        Tunnel other = AllStructureTunnelsTrajectoryTest.tunnelOf(1, "tun_cl_001_1", new ArrayList<>(study.subList(0, 20)));
        TunnelResult set = AllStructureTunnelsTrajectoryTest.setOf(s, 1, charted, other);
        tunnels.addTunnelResult(s, set);
        tunnels.addActiveTunnelResult(set);
        compute(s, result, charted);
        // the other tunnel made active, its charts never computed
        nma.setActiveTunnel(other, true);
        tunnels.clearActiveTunnels();
        tunnels.addActiveTunnel(other);
        int from = RoundTrip.log.lines.size();
        File cws = new File(RoundTrip.folder("notsaved"), "notsaved.cws");
        boolean saved = save(cws);
        List<String> warns = new ArrayList<>();
        for (String l : new ArrayList<>(RoundTrip.log.lines.subList(from, RoundTrip.log.lines.size()))) {
            if (l.startsWith("WARN") && l.contains("not saved")) {
                warns.add(l);
            }
            if (l.contains("Saving SingleNMAChart") || l.contains("Saving CombineNMAChart") || l.contains("not saved")) {
                System.out.println("NOTSAVED|log|" + l);
            }
        }
        System.out.println("NOTSAVED|saved " + saved + "|warn lines " + warns);
        assertTrue("the workspace was saved", saved);
        for (String chart : new String[]{"SNMV", "CNMV"}) {
            boolean named = false;
            for (String w : warns) {
                named |= w.contains(s.getName()) && w.contains(other.getName()) && w.contains(chart);
            }
            assertTrue("one WARN line names " + s.getName() + ", " + other.getName() + " and the " + chart + " chart: " + warns, named);
        }
    }
}
