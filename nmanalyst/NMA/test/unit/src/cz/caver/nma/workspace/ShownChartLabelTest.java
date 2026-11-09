package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.GateScanLookup;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataItem;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMADataset;
import cz.caver.nma.computation.SafePoints;
import cz.caver.nma.computation.SuggestionSettings;
import cz.caver.nma.gui.SimpleDataItemNMALabelShape;
import cz.caver.nma.gui.SingleNMATopComponent;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.properties.PropertyValue_OLD;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector4f;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * The SNMV window's "Computed for" label names the tunnel of the chart on screen, read from that chart's record (round
 * BZ apply 102 B2c-2, step 5).
 * <p>
 * On outp with its modes, two tunnels each get their SNMV chart; each chart is then shown in turn, by making its tunnel
 * active, as a user does. The label must name the shown chart's tunnel each time, whatever order the structure's
 * explorations are kept in; follow a replaced chart without a refresh of the window; and name no tunnel when no chart is
 * shown. The window is the real one, allocated without its constructor, with the fields the label reads set.
 * <p>
 * B2c-3 (T39) adds the SNMV header's colours and order and the CNMV gate readouts: each is read over a shown chart,
 * then the window's tunnel list makes another tunnel active and keeps the chart; each must read as before.
 * <p>
 * B2c-4 (finding 7) adds a cached chart the repair path shows without a record: the label names it from its cache key.
 *
 * @author Pierre Bedoucha
 */
public class ShownChartLabelTest {

    private static final String NONE = "\u2014";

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

    @Test
    public void theLabelNamesTheShownChartsTunnel() throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest().prepare("label_p");
        ChartContextTest.Prepared q = second(p);
        ChartStopTest.settle(ChartContextTest.snmv(p, 5f));
        NetworkFixture.nma.setActiveTunnel(q.tunnel, true);
        drain();
        ChartStopTest.settle(ChartContextTest.snmv(q, 5f));
        drain();
        SingleNMATopComponent w = window();
        List<String> failed = new ArrayList<>();

        // each tunnel's chart shown in turn: the label names the tunnel of the chart on screen
        for (Tunnel t : Arrays.asList(p.tunnel, q.tunnel, p.tunnel)) {
            NetworkFixture.nma.setActiveTunnel(t, true);
            drain();
            assertEquals("the chart on screen is " + t.getName() + "'s", t.getInternalId(), shownTunnelId());
            String text = label(w);
            if (!text.contains("<b>" + t.getName() + "</b>")) {
                failed.add("with " + t.getName() + "'s chart shown, the label reads " + text);
            }
        }

        // the chart replaced: the window's replacement handler refreshes the label, with no other refresh
        setText(w, "stale");
        NetworkFixture.nma.setActiveTunnel(q.tunnel, true);
        drain();
        assertEquals("the chart on screen is " + q.tunnel.getName() + "'s", q.tunnel.getInternalId(), shownTunnelId());
        w.onDatasetReplaced(NMADataType.NMA, NetworkFixture.nma.getDataset(NMADataType.NMA));
        drain();
        String replaced = text(w);
        if (!replaced.contains("<b>" + q.tunnel.getName() + "</b>")) {
            failed.add("after the chart's replacement, the label reads " + replaced);
        }

        // no chart on screen: the label names no tunnel
        NetworkFixture.nma.setDataset(NMADataType.NMA, null);
        drain();
        String none = label(w);
        if (none.contains("<b>") || !none.contains(NONE)) {
            failed.add("with no chart shown, the label reads " + none);
        }
        assertEquals(new ArrayList<String>(), failed);
    }

    /**
     * (B2c-3, T39) The SNMV header's colours and column order read the ranking of the chart on screen, its own tunnel's,
     * not the active tunnel's: after the window's tunnel list makes another tunnel active and keeps the chart, the header
     * over the chart is unchanged.
     */
    @Test
    public void theSnmvHeaderReadsTheShownChartsRanking() throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest().prepare("header_p");
        ChartContextTest.Prepared q = second(p);
        // p's tunnel ranked by a Suggest (C-alpha only, quick); q's tunnel has no ranking
        NetworkFixture.nma.setAmplitude2SliderValue(5f);
        NetworkFixture.nma.setModeSliderValue(ChartStopTest.MODE_RANGE);
        NetworkFixture.nma.testModeExploration(p.structure, false);
        NetworkFixture.nma.suggestCompositionChartTunnelSecure(p.result, p.tunnel, new SuggestionSettings.Builder()
                .algorithmMode(SuggestionSettings.AlgorithmMode.CALPHA_ONLY).build()).get(300, TimeUnit.SECONDS);
        assertNotNull("p's tunnel is ranked", NetworkFixture.nma.getSuggestionResult(p.structure, p.tunnel.getInternalId()));
        ChartStopTest.settle(ChartContextTest.snmv(p, 5f));
        drain();
        assertEquals("p's chart is on screen", p.tunnel.getInternalId(), shownTunnelId());
        NetworkFixture.nma.setSorting(true);
        NetworkFixture.nma.setSortingByAverageOverlap(true);
        NetworkFixture.nma.setHeaderColorMode(NMAController.HeaderColorMode.AVG_OVERLAP);
        String before = header();
        assertTrue("the header over p's chart is ranked: " + before, before.endsWith(" ranked"));

        switchTunnelKeepingChart(q.tunnel);
        assertEquals("p's chart is still on screen", p.tunnel.getInternalId(), shownTunnelId());
        assertEquals("the header over p's chart, with q's tunnel active", before, header());
    }

    /**
     * (B2c-3, T39) The CNMV gate readouts of a column check the gate-scan table against the shown chart's own tunnel, not
     * the active tunnel's: after the window's tunnel list makes another tunnel active and keeps the chart, a column's
     * readout is unchanged.
     */
    @Test
    public void theCnmvGateReadoutsReadTheShownChartsTunnel() throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest().prepare("gate_p");
        ChartContextTest.Prepared q = second(p);
        ChartStopTest.settle(ChartContextTest.cnmv(p, 5f));
        drain();
        IDataset<?> chart = NetworkFixture.nma.getDataset(NMADataType.COMBINE);
        assertTrue("p's CNMV is on screen", chart != null && !chart.getDataItems().isEmpty());
        gateRanking(p);
        NMACombination column = null;
        for (Object o : chart.getDataItems()) {
            NMACombination c = ((NMADataItem) o).getModeCombination();
            if (c != null && GateScanLookup.resolve(c).hasRow()) {
                column = c;
                break;
            }
        }
        assertNotNull("a column of p's chart has a gate row", column);
        String before = readout(column);

        switchTunnelKeepingChart(q.tunnel);
        assertSame("p's CNMV is still on screen", chart, NetworkFixture.nma.getDataset(NMADataType.COMBINE));
        assertEquals("the column's gate readout, with q's tunnel active", before, readout(column));
    }

    /**
     * (B2c-4, finding 7) A cached SNMV chart put on screen by the repair path (verifyTunnelDatasetPresence), which
     * records nothing on purpose: with no record naming the chart, the "Computed for" label names its tunnel from the
     * cache key of the dataset on screen, and the displayed-variant records stay as they were.
     */
    @Test
    public void theLabelNamesACachedChartTheRepairPathShows() throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest().prepare("label_r");
        ChartStopTest.settle(ChartContextTest.snmv(p, 5f));
        drain();
        assertEquals("p's chart is on screen", p.tunnel.getInternalId(), shownTunnelId());
        Map<Integer, ?> records = snmvRecords(p.structure);
        assertNotNull("p's chart has its record", records.get(p.tunnel.getInternalId()));
        // the chart cached with no record naming it, then no chart on screen: the repair path's case
        records.remove(p.tunnel.getInternalId());
        Map<Integer, Object> before = new HashMap<>(records);
        NetworkFixture.nma.setDataset(NMADataType.NMA, null);
        drain();
        Method verify = NMAController.class.getDeclaredMethod("verifyTunnelDatasetPresence", Structure.class, Tunnel.class);
        verify.setAccessible(true);
        verify.invoke(NetworkFixture.nma, p.structure, p.tunnel);
        drain();
        assertEquals("the repair path put p's cached chart on screen", p.tunnel.getInternalId(), shownTunnelId());
        List<String> failed = new ArrayList<>();
        String text = label(window());
        if (!text.contains("<b>" + p.tunnel.getName() + "</b>")) {
            failed.add("over the chart the repair path showed, the label reads " + text);
        }
        if (!before.equals(new HashMap<>(snmvRecords(p.structure)))) {
            failed.add("the repair path changed the displayed-variant records");
        }
        assertEquals(new ArrayList<String>(), failed);
    }

    // ---------------------------------------------------------------- the fixture

    /** The structure's SNMV displayed-variant records by tunnel (NMAController.displayedSnmvRecordByStructAndTunnel). */
    @SuppressWarnings("unchecked")
    private static Map<Integer, ?> snmvRecords(Structure s) throws Exception {
        Map<Structure, Map<Integer, ?>> all = (Map<Structure, Map<Integer, ?>>) field(NetworkFixture.nma,
                "displayedSnmvRecordByStructAndTunnel");
        Map<Integer, ?> records = all.get(s);
        return records == null ? new HashMap<Integer, Object>() : records;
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

    /** The shown SNMV chart's header: its column order (mode numbers) and each column header's fill colour. */
    private static String header() {
        NMADataset d = (NMADataset) NetworkFixture.nma.getDataset(NMADataType.NMA);
        StringBuilder order = new StringBuilder("order");
        StringBuilder colours = new StringBuilder(" colours");
        boolean ranked = false;
        for (PropertyValue_OLD key : d.getColumnKeys()) {
            IDataItem_OLD item = d.getColumnKeyDataItem(key);
            if (!(item instanceof NMA)) {
                continue;
            }
            order.append(' ').append(((NMA) item).getNumber() + 1);
            BufferedImage image = new BufferedImage(4, 8, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            new SimpleDataItemNMALabelShape(item, new Rectangle2D.Double(0, 0, 4, 8), java.awt.Color.WHITE, false).drawImpl(g);
            g.dispose();
            int rgb = image.getRGB(2, 6) & 0xffffff;
            ranked |= rgb != 0xf0f0f0;
            colours.append(' ').append(Integer.toHexString(rgb));
        }
        return order + colours.toString() + (ranked ? " ranked" : " unranked");
    }

    /** The gate-scan readout of a column: its row's peak and window, or why there is none. */
    private static String readout(NMACombination column) {
        GateScanLookup.Result r = GateScanLookup.resolve(column);
        return GateScanLookup.tableMatchesChart(column) + " " + (r.hasRow()
                ? "row peak " + r.displayPeakCoeff() + " folded " + r.folded
                : "none: " + r.unavailableReason);
    }

    /** The structure's gate ranking on its active tunnel and combination, with the mode panel's trajectory set. */
    private static void gateRanking(ChartContextTest.Prepared p) throws Exception {
        List<String> names = NetworkFixture.chosenChains(p.structure);
        List<Chain> chains = p.structure.getChains().stream().filter(c -> names.contains(c.getIdentifier()))
                .collect(Collectors.toList());
        NetworkFixture.nma.addActiveModeTrajectorySet(p.structure,
                new ModeTrajectory.Builder(p.structure, null).chains(chains).amplitude(5f).build());
        Class<?> batch = Class.forName("cz.caver.nma.batch.SignScanBatch");
        Constructor<?> newRun = Class.forName("cz.caver.nma.batch.SignScanBatch$RankingRun").getDeclaredConstructor();
        newRun.setAccessible(true);
        LocaleWritersTest.declared(batch, "computeGateRanking").invoke(null, NetworkFixture.nma, p.structure, p.tunnel,
                NetworkFixture.nma.getActiveCombinationByStruct(p.structure), null, newRun.newInstance());
        assertNotNull("p's gate-scan table", NetworkFixture.nma.getGateScanTableByStruct(p.structure));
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
        q.tunnel = NetworkFixture.tunnel(p.structure, "tun_label_second", spheres);
        q.tunnel.setTunnelResult(p.tunnel.getTunnelResult());
        return q;
    }

    /** The SNMV window, allocated without its constructor: the controller, the structures and the label set. */
    private static SingleNMATopComponent window() throws Exception {
        Field u = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        u.setAccessible(true);
        SingleNMATopComponent w = (SingleNMATopComponent) ((sun.misc.Unsafe) u.get(null))
                .allocateInstance(SingleNMATopComponent.class);
        set(w, "nmaController", NetworkFixture.nma);
        set(w, "structureController", RoundTrip.structures);
        set(w, "computedForLabel", new JLabel());
        return w;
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

    /** The label after the window's own update, run on the screen's thread. */
    private static String label(SingleNMATopComponent w) throws Exception {
        Method m = SingleNMATopComponent.class.getDeclaredMethod("updateComputedForLabel");
        m.setAccessible(true);
        Exception[] failed = new Exception[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                m.invoke(w);
            } catch (Exception e) {
                failed[0] = e;
            }
        });
        if (failed[0] != null) {
            throw failed[0];
        }
        return text(w);
    }

    private static String text(SingleNMATopComponent w) throws Exception {
        return ((JLabel) field(w, "computedForLabel")).getText();
    }

    private static void setText(SingleNMATopComponent w, String text) throws Exception {
        JLabel l = (JLabel) field(w, "computedForLabel");
        SwingUtilities.invokeAndWait(() -> l.setText(text));
    }

    /** The screen's queue, twice, and the charts' workers. */
    private static void drain() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
        });
        ChartStopTest.waitForCharts();
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    private static Object field(Object target, String name) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
