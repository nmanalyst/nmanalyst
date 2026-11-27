package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.EnhancementResult;
import cz.caver.nma.NMADataItem;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMADataset;
import cz.caver.nma.SuggestionResult;
import cz.caver.nma.computation.SafePoints;
import cz.caver.nma.computation.SuggestionSettings;
import cz.caver.nma.model.NMA;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.properties.PropertyValue_OLD;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector4f;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Every rank and order an SNMV chart shows is its own tunnel's: the mode rank each cell carries (its tooltip's "Normal
 * mode rank", the NMA_RANK property) as well as the column order and the header.
 * <p>
 * On outp with its modes, the first tunnel's chart is put on screen, then the window's tunnel list makes a second
 * tunnel active and keeps the chart, as a user does. Each cell's mode rank must then be the shown chart's tunnel's value
 * for its mode, and the column order must follow that tunnel's ranking: with the Suggest's ranking, both tunnels ranked,
 * each by its own Suggest; with Suggest Modes', the first tunnel ranked for mode 11 and the second not ranked.
 *
 * @author Pierre Bedoucha
 */
public class ShownChartRankTest {

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.nma.setDataset(NMADataType.NMA, null);
        NetworkFixture.uninstall();
    }

    @After
    public void close() throws Exception {
        SafePoints.clear();
        ChartStopTest.waitForCharts();
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(s);
        }
        ChartStopTest.waitForCharts();
    }

    /** The Suggest's ranking (average overlap): the shown chart's cells carry its tunnel's ranks, not the active one's. */
    @Test
    public void theCellsCarryTheShownChartsSuggestRanking() throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest().prepare("rank_p");
        ChartContextTest.Prepared q = second(p);
        suggest(q);
        suggest(p);
        ChartStopTest.settle(ChartContextTest.snmv(p, 5f));
        drain();
        assertEquals("p's chart is on screen", p.tunnel.getInternalId(), shownTunnelId());
        NetworkFixture.nma.setSorting(true);
        NetworkFixture.nma.setSortingByAverageOverlap(true);
        LinkedHashMap<NMA, Double> own = ranking(p);
        assertDiffer(own, ranking(q));

        switchTunnelKeepingChart(q.tunnel);
        assertEquals("p's chart is still on screen", p.tunnel.getInternalId(), shownTunnelId());
        assertEquals(new ArrayList<String>(), wrongRanks(own));
        assertEquals("the column order follows p's ranking", byRanking(own), columnOrder());
    }

    /** Suggest Modes (the enhancement ranking): the shown chart's cells carry its tunnel's ranks, not the active one's. */
    @Test
    public void theCellsCarryTheShownChartsEnhancementRanking() throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest().prepare("enh_p");
        ChartContextTest.Prepared q = second(p);
        NMA eleven = NetworkFixture.mode(p.result, 11);
        enhance(p, eleven);
        assertEquals("q's tunnel has no Suggest Modes ranking", null, enhancement(q, eleven));
        ChartStopTest.settle(ChartContextTest.snmv(p, 5f));
        drain();
        assertEquals("p's chart is on screen", p.tunnel.getInternalId(), shownTunnelId());
        NetworkFixture.nma.setSorting(true);
        NetworkFixture.nma.setSortingByAverageOverlap(false);
        LinkedHashMap<NMA, Double> own = enhancement(p, eleven);
        assertTrue("p's tunnel is ranked", own != null && !own.isEmpty());

        switchTunnelKeepingChart(q.tunnel);
        assertEquals("p's chart is still on screen", p.tunnel.getInternalId(), shownTunnelId());
        assertEquals(new ArrayList<String>(), wrongRanks(own));
        assertEquals("the column order follows p's ranking", byRanking(own), columnOrder());
    }

    // ---------------------------------------------------------------- the fixture

    /** Each cell of the shown chart whose mode rank is not the given ranking's value for its mode (0 for none). */
    private static List<String> wrongRanks(Map<NMA, Double> own) throws Exception {
        GenericProperty rank = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.NMA_RANK);
        List<String> wrong = new ArrayList<>();
        List<String> readings = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            for (IDataItem_OLD i : NetworkFixture.nma.getDataset(NMADataType.NMA).getDataItems()) {
                NMADataItem item = (NMADataItem) i;
                double shown = item.getPropertyValue(rank).doubleValue();
                Double expected = own.get(item.getMode());
                if (Double.compare(shown, expected == null ? 0d : expected) != 0 && wrong.size() < 5) {
                    wrong.add("mode " + (item.getMode().getNumber() + 1) + " shows rank " + shown + ", its chart's tunnel's is "
                            + expected);
                }
                readings.add(item.getToolTipText());
            }
        });
        assertTrue("the cells' tooltips name the mode rank", readings.stream().allMatch(t -> t.contains(rank.getName())));
        return wrong;
    }

    /** The modes of the shown chart's columns, in their order. */
    private static List<Integer> columnOrder() {
        NMADataset d = (NMADataset) NetworkFixture.nma.getDataset(NMADataType.NMA);
        List<Integer> order = new ArrayList<>();
        for (PropertyValue_OLD key : d.getColumnKeys()) {
            IDataItem_OLD item = d.getColumnKeyDataItem(key);
            if (item instanceof NMA) {
                order.add(((NMA) item).getNumber() + 1);
            }
        }
        return order;
    }

    /** The shown chart's modes ordered by the ranking, by the size of the score (the chart's own rule). */
    private static List<Integer> byRanking(Map<NMA, Double> own) {
        List<NMA> modes = new ArrayList<>();
        for (IDataItem_OLD i : NetworkFixture.nma.getDataset(NMADataType.NMA).getDataItems()) {
            NMA m = ((NMADataItem) i).getMode();
            if (!modes.contains(m)) {
                modes.add(m);
            }
        }
        modes.sort((a, b) -> Double.compare(own.containsKey(b) ? Math.abs(own.get(b)) : Double.POSITIVE_INFINITY,
                own.containsKey(a) ? Math.abs(own.get(a)) : Double.POSITIVE_INFINITY));
        return modes.stream().map(m -> m.getNumber() + 1).collect(Collectors.toList());
    }

    private static void assertDiffer(Map<NMA, Double> a, Map<NMA, Double> b) {
        assertTrue("both tunnels are ranked", a != null && !a.isEmpty() && b != null && !b.isEmpty());
        boolean differ = false;
        for (Map.Entry<NMA, Double> e : a.entrySet()) {
            differ |= !e.getValue().equals(b.get(e.getKey()));
        }
        assertTrue("the two tunnels' rankings differ, so a rank names its tunnel", differ);
    }

    /** A Suggest (C-alpha only, quick) of the prepared structure's modes on the tunnel, made active for it. */
    private static void suggest(ChartContextTest.Prepared t) throws Exception {
        NetworkFixture.nma.setActiveTunnel(t.tunnel, true);
        drain();
        NetworkFixture.nma.setAmplitude2SliderValue(5f);
        NetworkFixture.nma.setModeSliderValue(ChartStopTest.MODE_RANGE);
        NetworkFixture.nma.testModeExploration(t.structure, false);
        NetworkFixture.nma.suggestCompositionChartTunnelSecure(t.result, t.tunnel, new SuggestionSettings.Builder()
                .algorithmMode(SuggestionSettings.AlgorithmMode.CALPHA_ONLY).build()).get(300, TimeUnit.SECONDS);
        assertNotNull(t.tunnel.getName() + " is ranked", NetworkFixture.nma.getSuggestionResult(t.structure, t.tunnel.getInternalId()));
    }

    /** Suggest Modes for the mode on the tunnel, made active for it, the modes in vibrational form (as ModeSumOrderTest). */
    private static void enhance(ChartContextTest.Prepared t, NMA mode) throws Exception {
        NetworkFixture.nma.ensureModesVibrational(t.result.getNMAs().getNMAList(), t.result.getNMAs());
        NetworkFixture.nma.setActiveTunnel(t.tunnel, true);
        drain();
        NetworkFixture.nma.setActiveModeByStruct(t.structure, mode, false);
        NetworkFixture.nma.setAmplitude2SliderValue(5f);
        NetworkFixture.nma.setModeSliderValue(ChartStopTest.MODE_RANGE);
        NetworkFixture.nma.testModeExploration(t.structure, false);
        List<String> names = NetworkFixture.chosenChains(t.structure);
        List<Chain> chains = t.structure.getChains().stream().filter(c -> names.contains(c.getIdentifier())).collect(Collectors.toList());
        NetworkFixture.nma.suggestEnhanceChartTunnelSecure(t.result, chains, t.tunnel).get(300, TimeUnit.SECONDS);
        assertNotNull(t.tunnel.getName() + " has Suggest Modes' ranking", enhancement(t, mode));
    }

    private static LinkedHashMap<NMA, Double> ranking(ChartContextTest.Prepared t) {
        SuggestionResult r = NetworkFixture.nma.getSuggestionResult(t.structure, t.tunnel.getInternalId());
        return r == null ? null : r.getRankedModesAsLinkedHashMap();
    }

    private static LinkedHashMap<NMA, Double> enhancement(ChartContextTest.Prepared t, NMA mode) {
        EnhancementResult r = NetworkFixture.nma.getEnhancementResult(t.structure, t.tunnel.getInternalId(), mode.getNumber());
        return r == null ? null : r.getRankedModesAsLinkedHashMap();
    }

    /** The same structure and modes with a second tunnel: the case study's first 20 spheres, new objects. */
    private static ChartContextTest.Prepared second(ChartContextTest.Prepared p) {
        List<Vector4f> spheres = new ArrayList<>();
        for (Vector4f v : p.tunnel.getTunnelSnapshotById(0).getSpheres().subList(0, 20)) {
            spheres.add(new Vector4f(v));
        }
        ChartContextTest.Prepared q = new ChartContextTest.Prepared();
        q.structure = p.structure;
        q.result = p.result;
        q.tunnel = NetworkFixture.tunnel(p.structure, "tun_rank_second", spheres);
        q.tunnel.setTunnelResult(p.tunnel.getTunnelResult());
        return q;
    }

    /** The window's tunnel list makes the tunnel active: the active tunnel changes, the chart on screen stays. */
    private static void switchTunnelKeepingChart(Tunnel t) throws Exception {
        NetworkFixture.nma.setUpdatingTunnelsFromUI(true);
        try {
            NetworkFixture.nma.setActiveTunnel(t, true);
        } finally {
            NetworkFixture.nma.setUpdatingTunnelsFromUI(false);
        }
        drain();
    }

    /** The tunnel the shown SNMV chart's items were computed for, or -1. */
    private static int shownTunnelId() {
        IDataset<?> d = NetworkFixture.nma.getDataset(NMADataType.NMA);
        if (d == null || d.getDataItems() == null || d.getDataItems().isEmpty()) {
            return -1;
        }
        IDataItem_OLD first = d.getDataItems().get(0);
        return first instanceof NMADataItem ? ((NMADataItem) first).getComputedForTunnelInternalId() : -1;
    }

    /** The screen's queue, twice, and the charts' workers. */
    private static void drain() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
        });
        ChartStopTest.waitForCharts();
        SwingUtilities.invokeAndWait(() -> {
        });
    }
}
