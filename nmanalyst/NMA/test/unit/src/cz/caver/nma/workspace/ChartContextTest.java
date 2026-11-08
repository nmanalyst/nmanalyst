package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.NMADataItem;
import cz.caver.nma.NMADataType;
import cz.caver.nma.computation.SafePoints;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.IDataset;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.tascalate.concurrent.Promise;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * A stopped chart leaves what is shown, and what is cached, as it was (round BZ apply 102 B2c-2, steps 3 and 4).
 * <p>
 * On outp with its modes and the case study's tunnel (as ChartStopTest), a chart request is held at its safe point
 * (snmv.mode, cnmv.combination), stopped by its bar's Cancel, then released. A stopped SNMV of one structure leaves the
 * chart shown for another structure; a stopped CNMV leaves the structure's earlier cached chart for the tunnel, shown as
 * before; a CNMV that is shown replaces its structure's earlier variants for the tunnel, as it always did.
 *
 * @author Pierre Bedoucha
 */
public class ChartContextTest {

    static final String SNMV_BAR = "Computing Single Normal Mode View.";
    static final String CNMV_BAR = "Computing Normal Mode combination.";

    private final List<Structure> opened = new ArrayList<>();

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.nma.setDataset(NMADataType.NMA, null);
        NetworkFixture.nma.setDataset(NMADataType.COMBINE, null);
        NetworkFixture.uninstall();
    }

    @After
    public void close() throws Exception {
        SafePoints.clear();
        ChartStopTest.waitForCharts();
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(s);
        }
        opened.clear();
        ChartStopTest.waitForCharts();
    }

    // ---------------------------------------------------------------- step 3

    /** Structure B's SNMV chart is shown; A's SNMV is stopped mid-run: B's chart stays shown. */
    @Test
    public void aStoppedSnmvLeavesAnotherStructuresChart() throws Exception {
        Prepared b = prepare("ctx_b");
        ChartStopTest.settle(snmv(b, 5f));
        IDataset<?> shownB = NetworkFixture.nma.getDataset(NMADataType.NMA);
        assertTrue("B's chart is shown", ownedBy(shownB, b.structure));
        Prepared a = prepare("ctx_a");
        // B stays the selected structure, its chart shown
        RoundTrip.structures.setActiveStructure(b.structure);
        SafePoints.Hold held = SafePoints.hold("snmv.mode", a.structure.getName());
        Promise<?> stopped;
        try {
            stopped = snmv(a, 5f);
            assertTrue("A's SNMV reached its first mode", held.awaitReached(300));
            cancelBar(SNMV_BAR);
        } finally {
            held.release();
        }
        ChartStopTest.settle(stopped);
        IDataset<?> shown = NetworkFixture.nma.getDataset(NMADataType.NMA);
        assertSame("B's chart is still the one shown", shownB, shown);
        assertTrue("its items are B's, all of them (" + (shown == null ? 0 : shown.getDataItems().size()) + ")",
                ownedBy(shown, b.structure) && shown.getDataItems().size() == shownB.getDataItems().size());
    }

    // ---------------------------------------------------------------- step 4

    /** A CNMV at amplitude 5 is shown and cached; one at amplitude 6 is stopped mid-run: the first stays cached and shown. */
    @Test
    public void bAStoppedCnmvLeavesTheEarlierVariants() throws Exception {
        Prepared p = prepare("ctx_c");
        ChartStopTest.settle(cnmv(p, 5f));
        IDataset<?> first = cachedAt(p.structure, 5f);
        assertNotNull("the first variant is cached", first);
        assertSame("the first variant is shown", first, NetworkFixture.nma.getDataset(NMADataType.COMBINE));
        SafePoints.Hold held = SafePoints.hold("cnmv.combination", p.structure.getName());
        Promise<?> stopped;
        try {
            stopped = cnmv(p, 6f);
            assertTrue("the second CNMV reached its first combination", held.awaitReached(300));
            cancelBar(CNMV_BAR);
        } finally {
            held.release();
        }
        ChartStopTest.settle(stopped);
        assertSame("the first variant is still cached", first, cachedAt(p.structure, 5f));
        assertEquals("no chart of the stopped request is cached", null, cachedAt(p.structure, 6f));
        assertSame("the first variant is still the one shown", first, NetworkFixture.nma.getDataset(NMADataType.COMBINE));
    }

    /** A CNMV that is shown replaces the structure's earlier variants for the tunnel, in the step that shows it. */
    @Test
    public void cAShownCnmvReplacesTheEarlierVariants() throws Exception {
        Prepared p = prepare("ctx_d");
        ChartStopTest.settle(cnmv(p, 5f));
        assertNotNull("the first variant is cached", cachedAt(p.structure, 5f));
        ChartStopTest.settle(cnmv(p, 6f));
        IDataset<?> second = cachedAt(p.structure, 6f);
        assertNotNull("the second variant is cached", second);
        assertEquals("the first variant is gone", null, cachedAt(p.structure, 5f));
        assertSame("the second variant is shown", second, NetworkFixture.nma.getDataset(NMADataType.COMBINE));
    }

    // ---------------------------------------------------------------- the fixture

    static final class Prepared {
        Structure structure;
        NMAResult result;
        Tunnel tunnel;
    }

    /** outp with its modes, the case study's tunnel active, its modes 7 to 12 combined, the structure selected. */
    Prepared prepare(String name) throws Exception {
        Prepared p = new Prepared();
        p.structure = NetworkFixture.open(NetworkFixture.outp(), name);
        opened.add(p.structure);
        org.openide.util.Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, p.structure));
        p.result = NetworkFixture.modes(p.structure);
        NetworkFixture.nma.getInitialPositionMapByStruct(p.structure, 0);
        RoundTrip.structures.setActiveStructure(p.structure);
        p.tunnel = ReferenceNetData.caseStudyTunnel(p.structure);
        p.tunnel.setTunnelResult(new com.caversoft.tunnel.model.TunnelResult());
        NetworkFixture.nma.setActiveTunnel(p.tunnel, true);
        List<NMA> six = new ArrayList<>();
        for (int m = 7; m <= 12; m++) {
            six.add(NetworkFixture.mode(p.result, m));
        }
        NetworkFixture.nma.addModeInActiveCombinationOrCreate(p.structure, six);
        return p;
    }

    static Promise<?> snmv(Prepared p, float amplitude) {
        NetworkFixture.nma.setAmplitude2SliderValue(amplitude);
        NetworkFixture.nma.setModeSliderValue(ChartStopTest.MODE_RANGE);
        NetworkFixture.nma.testModeExploration(p.structure, false);
        return NetworkFixture.nma.computeLocalSpheresChart(p.result, p.tunnel, false, false, false, false, false);
    }

    static Promise<?> cnmv(Prepared p, float amplitude) {
        NetworkFixture.nma.setCnmvChartAmplitude(amplitude);
        NetworkFixture.nma.setModeSliderValue(ChartStopTest.MODE_RANGE);
        NetworkFixture.nma.testModeExploration(p.structure, true);
        return NetworkFixture.nma.computeCompositionChart_2(p.result, p.tunnel);
    }

    static boolean ownedBy(IDataset<?> d, Structure s) {
        if (d == null || d.getDataItems() == null || d.getDataItems().isEmpty()) {
            return false;
        }
        for (IDataItem_OLD i : d.getDataItems()) {
            if (!(i instanceof NMADataItem) || ((NMADataItem) i).getMode() == null
                    || !s.equals(((NMADataItem) i).getMode().getStructure())) {
                return false;
            }
        }
        return true;
    }

    /** The structure's cached CNMV chart at the amplitude, or null. */
    @SuppressWarnings("unchecked")
    static IDataset<?> cachedAt(Structure s, float amplitude) throws Exception {
        Field f = cz.caver.nma.NMAController.class.getDeclaredField("chartCacheManager");
        f.setAccessible(true);
        Object m = f.get(NetworkFixture.nma);
        Method get = m.getClass().getDeclaredMethod("getCnmvDatasetsMap");
        get.setAccessible(true);
        for (Map.Entry<cz.caver.nma.model.TunnelChartResult, ? extends IDataset<?>> e
                : ((Map<cz.caver.nma.model.TunnelChartResult, ? extends IDataset<?>>) get.invoke(m)).entrySet()) {
            if (s.equals(e.getKey().getStructure()) && Float.compare((float) e.getKey().getAmplitude(), amplitude) == 0
                    && e.getValue() != null && !e.getValue().getDataItems().isEmpty()) {
                return e.getValue();
            }
        }
        return null;
    }

    /** The progress bar's Cancel, as a click on its cross: the platform's progress model's handle with the text. */
    static void cancelBar(String text) throws Exception {
        Class<?> controllerClass = Class.forName("org.netbeans.modules.progress.spi.Controller");
        Object controller = controllerClass.getMethod("getDefault").invoke(null);
        long end = System.currentTimeMillis() + 10_000;
        while (System.currentTimeMillis() < end) {
            controllerClass.getMethod("runNow").invoke(controller);
            Object model = controllerClass.getMethod("getModel").invoke(controller);
            Object[] handles = (Object[]) model.getClass().getMethod("getHandles").invoke(model);
            for (Object h : handles) {
                if (text.equals(h.getClass().getMethod("getDisplayName").invoke(h))) {
                    h.getClass().getMethod("requestCancel").invoke(h);
                    return;
                }
            }
            Thread.sleep(20);
        }
        fail("no progress bar \"" + text + "\"");
    }
}
