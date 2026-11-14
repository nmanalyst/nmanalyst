package cz.caver.nma.workspace;

import com.caversoft.loader.LoaderController;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.model.NMAResult;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector4f;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.util.Lookup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * A workspace saved with no structure selected (outp with its modes, an SNMV and a CNMV chart on its active tunnel)
 * reopens with no exception, its CNMV chart kept in the cache with its values, and the chart shown once the structure
 * is selected. Before, the CNMV load compared the selected structure, null, with the structure
 * (NMAController.java:44132) and threw a NullPointerException. Lines start with "NOSEL|".
 */
public class ReopenWithNoStructureSelectedTest {

    private static List<Object> members;
    private static TunnelController tunnels;
    private static NMAController nma;
    private static Thread closer;
    private static final List<String> SEVERE = new CopyOnWriteArrayList<>();
    private static final Handler SEVERE_HANDLER = new Handler() {
        @Override
        public void publish(LogRecord r) {
            if (r.getLevel().intValue() >= Level.SEVERE.intValue()) {
                SEVERE.add(r.getMessage() + (r.getThrown() != null ? ": " + r.getThrown() : ""));
            }
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    };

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
                            System.out.println("NOSEL|dialog answered: " + ((java.awt.Dialog) w).getTitle());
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
        }, "nosel-dialog-closer");
        closer.setDaemon(true);
        closer.start();
        Logger.getLogger("").addHandler(SEVERE_HANDLER);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        Logger.getLogger("").removeHandler(SEVERE_HANDLER);
        if (closer != null) {
            closer.interrupt();
        }
        NetworkFixture.uninstall();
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

    @SuppressWarnings("unchecked")
    static void forgetTheTunnels() throws Exception {
        ((Map<Structure, List<TunnelResult>>) TunnelSetsSharingCaverIdTest.field(tunnels, "tunnelResults")).clear();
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
                    out.add(all.get(i).length() > 220 ? all.get(i).substring(0, 220) : all.get(i));
                    break;
                }
            }
        }
        return out;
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

    /** Per tunnel of the structure, the fingerprint of its cached chart(s). */
    @SuppressWarnings("unchecked")
    static List<String> charts(Structure s, boolean combined) throws Exception {
        Object m = TunnelSetsSharingCaverIdTest.field(nma, "chartCacheManager");
        java.lang.reflect.Method get = m.getClass().getDeclaredMethod(combined ? "getCnmvDatasetsMap" : "getSnmvDatasetsMap");
        get.setAccessible(true);
        Map<cz.caver.nma.model.TunnelChartResult, Object> cache = (Map<cz.caver.nma.model.TunnelChartResult, Object>) get.invoke(m);
        List<String> out = new ArrayList<>();
        for (Map.Entry<cz.caver.nma.model.TunnelChartResult, Object> e : cache.entrySet()) {
            if (!s.equals(e.getKey().getStructure()) || e.getValue() == null) {
                continue;
            }
            List<cz.caver.nma.NMADataItem> items = new ArrayList<>();
            for (Object i : ((cz.caver.nma.NMADataset) e.getValue()).getDataItems()) {
                items.add((cz.caver.nma.NMADataItem) i);
            }
            out.add(e.getKey().getTunnel().getName() + " -> " + ChartStopTest.fingerprint(items));
        }
        java.util.Collections.sort(out);
        return out;
    }

    /** The structure's CNMV chart on screen: the COMBINE dataset's structure, by its items' combinations. */
    static String combineShown() {
        cz.caver.nma.NMADataset d = nma.getDataset(NMADataType.COMBINE);
        if (d == null || d.getDataItems().isEmpty()) {
            return "none";
        }
        Object first = d.getDataItems().get(0);
        cz.caver.nma.NMADataItem item = (cz.caver.nma.NMADataItem) first;
        return item.getModeCombination() == null ? "no combination" : item.getModeCombination().getStructure().getName();
    }

    @Test
    public void aWorkspaceSavedWithNoStructureSelectedReopensAndShowsItsCnmvOnSelection() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outp(), "outp");
        Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, s));
        NMAResult result = NetworkFixture.modes(s);
        nma.getInitialPositionMapByStruct(s, 0);
        RoundTrip.structures.setActiveStructure(s);
        nma.addModeInActiveCombinationOrCreate(s, TunnelSetsSharingCaverIdTest.six(result));
        List<Vector4f> study = ReferenceNetData.caseStudyTunnel(s).getTunnelSnapshotById(0).getSpheres();
        Tunnel t = TunnelSetsSharingCaverIdTest.tunnelOf("tun_cl_025_1", study);
        TunnelResult set = TunnelSetsSharingCaverIdTest.setOf(s, 1, "SET#1", t);
        tunnels.addTunnelResult(s, set);
        tunnels.addActiveTunnelResult(set);
        compute(s, result, t);
        tunnels.addActiveTunnel(t);
        List<String> cnmvBefore = charts(s, true);
        SwingUtilities.invokeAndWait(() -> RoundTrip.structures.clearActiveStructures());
        System.out.println("NOSEL|before save|selected " + nma.getSelectedStructure() + "|CNMV " + cnmvBefore);

        File cws = new File(RoundTrip.folder("nosel"), "nosel.cws");
        boolean saved = withMembers(() -> RoundTrip.workspace.save(cws, true, true));
        for (Structure x : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(x);
        }
        forgetTheTunnels();
        RoundTrip.clearSession();
        SEVERE.clear();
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
        List<String> errors = linesSince(logAtLoad, "NullPointerException", "Error loading CNMV", "Error loading SNMV",
                "The asynchronous task failed");
        List<String> severe = new ArrayList<>(SEVERE);
        System.out.println("NOSEL|saved " + saved + ", loaded " + loaded + ", structure back " + (r != null) + ", selected after load "
                + nma.getSelectedStructure());
        System.out.println("NOSEL|load errors " + errors.size() + " " + errors);
        System.out.println("NOSEL|severe " + severe.size() + " " + severe);
        List<String> cnmvAfter = r == null ? new ArrayList<>() : charts(r, true);
        System.out.println("NOSEL|after reopen|CNMV cached " + cnmvAfter + "|shown " + combineShown());

        String shown = "none";
        if (r != null) {
            SwingUtilities.invokeAndWait(() -> RoundTrip.structures.setActiveStructure(r));
            long until = System.currentTimeMillis() + 60_000;
            while (System.currentTimeMillis() < until && !"outp".equals(combineShown())) {
                Thread.sleep(100);
                SwingUtilities.invokeAndWait(() -> {
                });
            }
            shown = combineShown();
        }
        System.out.println("NOSEL|after selecting outp|CNMV shown for " + shown);
        for (Structure x : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(x);
        }
        forgetTheTunnels();
        RoundTrip.clearSession();

        assertTrue("saved and reopened", saved && loaded && r != null);
        assertEquals("no exception at the reopen", new ArrayList<String>(), errors);
        assertEquals("the CNMV chart kept with its values", cnmvBefore, cnmvAfter);
        assertEquals("the CNMV chart shown once the structure is selected", "outp", shown);
    }
}
