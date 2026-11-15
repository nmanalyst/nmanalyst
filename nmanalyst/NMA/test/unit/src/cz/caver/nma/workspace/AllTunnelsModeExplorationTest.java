package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataItem;
import cz.caver.nma.NMADataset;
import cz.caver.nma.model.ModeExploration;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.TunnelChartResult;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.vecmath.Vector4f;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.util.Lookup;

import static org.junit.Assert.assertEquals;

/**
 * With "Apply to all tunnels of the active tunnel's set" on, a trajectory recomputes every tunnel of that set; the
 * structure's ModeExploration must keep the active tunnel's own reference snapshot, not take the one of the set's tunnel
 * processed last, and the SNMV chart of the active tunnel, computed before, must read the same sphere ids after the
 * trajectory. On outp: the case study's tunnel (active) and a part of it in one set, the chart, then mode 7's trajectory.
 * Lines start with "MEXPL|".
 */
public class AllTunnelsModeExplorationTest {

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
    @SuppressWarnings("unchecked")
    public static void uninstall() throws Exception {
        nma.setTrajToAllTunnels(false);
        for (Structure x : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(x);
        }
        ((Map<Structure, List<TunnelResult>>) TunnelSetsSharingCaverIdTest.field(tunnels, "tunnelResults")).clear();
        tunnels.getActiveTunnelResults().clear();
        tunnels.clearActiveTunnels();
        ((Map<?, ?>) TunnelSetsSharingCaverIdTest.field(nma, "activeTunnelResultStructSetMap")).clear();
        RoundTrip.clearSession();
        NetworkFixture.uninstall();
    }

    static String spheres(TunnelSnapshot ts) {
        return ts == null ? "none" : AllStructureTunnelsTrajectoryTest.spheres(ts);
    }

    @Test
    @SuppressWarnings("unchecked")
    public void theActiveTunnelKeepsItsReferenceInTheExploration() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outp(), "outp");
        Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, s));
        NMAResult result = NetworkFixture.modes(s);
        List<String> names = NetworkFixture.chosenChains(s);
        nma.getInitialPositionMapByStruct(s, 0);
        nma.addActiveModeTrajectorySet(s, new ModeTrajectory.Builder(s, null).chains(s.getChains().stream()
                .filter(c -> names.contains(c.getIdentifier())).collect(Collectors.toList())).amplitude(5f).build());
        RoundTrip.structures.setActiveStructure(s);
        List<Vector4f> study = ReferenceNetData.caseStudyTunnel(s).getTunnelSnapshotById(0).getSpheres();
        Tunnel active = AllStructureTunnelsTrajectoryTest.tunnelOf(60, "tun_cl_025_1", study);
        Tunnel other = AllStructureTunnelsTrajectoryTest.tunnelOf(2, "tun_cl_002_1", new ArrayList<>(study.subList(10, 35)));
        String own = spheres(active.getTunnelSnapshots().get(0));
        String others = spheres(other.getTunnelSnapshots().get(0));
        TunnelResult set = AllStructureTunnelsTrajectoryTest.setOf(s, 1, active, other);
        tunnels.addTunnelResult(s, set);
        tunnels.addActiveTunnelResult(set);
        ((Map<Structure, LinkedHashSet<TunnelResult>>) TunnelSetsSharingCaverIdTest.field(nma, "activeTunnelResultStructSetMap"))
                .put(s, new LinkedHashSet<>(Arrays.asList(set)));
        nma.setActiveTunnel(active, true);
        tunnels.addActiveTunnel(active);
        // the active tunnel's SNMV chart, as the chart window computes it
        nma.setAmplitude2SliderValue(ChartStopTest.SNMV_AMPLITUDE);
        nma.setModeSliderValue(ChartStopTest.MODE_RANGE);
        nma.testModeExploration(s, false);
        ChartStopTest.settle(nma.computeLocalSpheresChart(result, active, false, false, false, false, false));
        Field f = NMAController.class.getDeclaredField("chartCacheManager");
        f.setAccessible(true);
        Object cache = f.get(nma);
        java.lang.reflect.Method snmv = cache.getClass().getMethod("getSnmvDatasetsMap");
        snmv.setAccessible(true);
        Map<TunnelChartResult, NMADataset> datasets = (Map<TunnelChartResult, NMADataset>) snmv.invoke(cache);
        NMADataset chart = null;
        for (Map.Entry<TunnelChartResult, NMADataset> e : datasets.entrySet()) {
            if (e.getKey().getTunnel() == active) {
                chart = e.getValue();
            }
        }
        List<NMADataItem> items = new ArrayList<>();
        for (Object o : chart.getDataItems()) {
            items.add((NMADataItem) o);
        }
        List<Double> idsBefore = new ArrayList<>();
        for (NMADataItem item : items) {
            idsBefore.add(item.getSphereId(s));
        }
        ModeExploration expl = nma.getLatestModeExploration(s, false).get();
        String before = spheres(expl.getCurrentInitialTunnelSnapshot());
        int ends = AllStructureTunnelsTrajectoryTest.lines(RUN_END);
        nma.setTrajToAllTunnels(true);
        nma.setActiveModeByStruct(s, NetworkFixture.mode(result, 7), false);
        nma.computeTraj(s);
        long end = System.currentTimeMillis() + 300_000;
        while (AllStructureTunnelsTrajectoryTest.lines(RUN_END) < ends + 1 && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        Field tasks = NMAController.class.getDeclaredField("activeTrajectoryTasks");
        tasks.setAccessible(true);
        java.util.Collection<?> running = ((Map<?, ?>) tasks.get(nma)).keySet();
        long until = System.currentTimeMillis() + 120_000;
        while (!running.isEmpty() && System.currentTimeMillis() < until) {
            Thread.sleep(20);
        }
        Thread.sleep(1000);
        javax.swing.SwingUtilities.invokeAndWait(() -> {
        });
        String after = spheres(nma.getLatestModeExploration(s, false).get().getCurrentInitialTunnelSnapshot());
        List<Double> idsAfter = new ArrayList<>();
        for (NMADataItem item : items) {
            idsAfter.add(item.getSphereId(s));
        }
        int changed = 0;
        for (int i = 0; i < items.size(); i++) {
            changed += idsBefore.get(i).equals(idsAfter.get(i)) ? 0 : 1;
        }
        System.out.println("MEXPL|the exploration's reference snapshot before the trajectory: the active tunnel's own "
                + before.equals(own) + "; after: the active tunnel's own " + after.equals(own) + ", the other tunnel's "
                + after.equals(others));
        System.out.println("MEXPL|the chart's " + items.size() + " items: sphere ids changed by the trajectory " + changed
                + "; first ids before " + idsBefore.subList(0, Math.min(8, idsBefore.size())) + ", after "
                + idsAfter.subList(0, Math.min(8, idsAfter.size())));
        assertEquals("the exploration keeps the active tunnel's own reference snapshot", own, after);
        assertEquals("the chart's sphere ids are those of before the trajectory", idsBefore, idsAfter);
    }
}
