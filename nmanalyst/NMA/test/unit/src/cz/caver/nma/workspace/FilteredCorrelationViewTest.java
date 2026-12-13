package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.nma.NMAController;
import cz.caver.nma.gui.correlation.CorrelationDataItem;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.gui.correlation.CorrelationPlot;
import cz.caver.nma.model.NMAResult;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import org.jfree.data.Range;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertTrue;

/**
 * The correlation chart's filtered view (T62): every cell shows the pair its two axis labels name, as the full view
 * does. For outp with the selection A:66 to 68 and A:175 to 177, and for 1BL8's chains A and B with A:33 to 35 and
 * B:33 to 35: the correlations computed and the filter applied as the window's button applies it, the filtered view
 * drawn off screen, and each cell's colour read at its centre against the colour the plot gives the dataset's own item
 * for the pair its labels name (the row its y label, the column its x label). An earlier measurement showed the view drawing
 * every cell's mirrored pair under these labels. With FILTERED_VIEW_PICTURES set to a folder, the drawing is also
 * written there as a PNG.
 */
public class FilteredCorrelationViewTest {

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    private static String name(Residue r) {
        return r.getChain().getIdentifier() + ":" + r.getSequenceNumber();
    }

    @Test
    public void outpCellsShowTheirLabelledPairs() throws Exception {
        RoundTrip.clearSession();
        Structure outp = NetworkFixture.open(NetworkFixture.outp(), "filtered_outp");
        try {
            List<String> chains = NetworkFixture.chosenChains(outp);
            List<Residue> aa = outp.getChains().stream().filter(c -> chains.contains(c.getIdentifier())).findFirst().get()
                    .getAminoAcidResidues();
            check("outp", outp, chains, Arrays.asList(aa.get(66), aa.get(67), aa.get(68), aa.get(175), aa.get(176), aa.get(177)));
        } finally {
            NetworkFixture.close(outp);
            RoundTrip.clearSession();
        }
    }

    @Test
    public void bl8ChainsABCellsShowTheirLabelledPairs() throws Exception {
        RoundTrip.clearSession();
        Structure bl8 = NetworkFixture.open(NetworkFixture.bl8(), "filtered_1bl8", "A", "B");
        try {
            List<Residue> selected = new ArrayList<>();
            for (Chain c : bl8.getChains()) {
                if (c.getIdentifier().equals("A") || c.getIdentifier().equals("B")) {
                    List<Residue> x = c.getAminoAcidResidues();
                    selected.addAll(Arrays.asList(x.get(10), x.get(11), x.get(12)));
                }
            }
            check("1bl8_AB", bl8, Arrays.asList("A", "B"), selected);
        } finally {
            NetworkFixture.close(bl8);
            RoundTrip.clearSession();
        }
    }

    /**
     * The filtered matrix drawn through its chart into a picture at scale 1 and at scale 2, in three states: a filter;
     * Reset, then another filter of the same size with no residue in common; a changed plot size. Each picture drawn with
     * what the plot keeps between paints equals the picture drawn after the plot was made to keep nothing, pixel for
     * pixel. With KEPT_IMAGE_PICTURES set to a folder, the fresh pictures are written there (to set them beside the
     * drawing of a build before the plot kept anything).
     */
    @Test
    @SuppressWarnings("unchecked")
    public void keptFilteredCellsEqualAFreshDrawing() throws Exception {
        RoundTrip.clearSession();
        Structure outp = NetworkFixture.open(NetworkFixture.outp(), "kept_outp");
        SelectionController sc = SelectionController.getDefault();
        List<GlobalSelection> made = new ArrayList<>();
        try {
            NMAController nma = NetworkFixture.nma;
            NMAResult result = NetworkFixture.modes(outp);
            SwingUtilities.invokeAndWait(() -> {
                RoundTrip.structures.clearActiveStructures();
                RoundTrip.structures.setActiveStructure(outp);
            });
            List<String> chains = NetworkFixture.chosenChains(outp);
            nma.setTempComputedForChainListByStruct(outp, chains);
            ChartStopTest.settle(nma.computeCorrelations(Collections.singleton(outp), null));
            ChartStopTest.waitForCharts();
            CorrelationDataset dataset = nma.getPrecomputedCorrelationDatasetByStruct(result.getNMAs(), outp, chains);
            assertTrue("a correlation dataset", dataset != null && !dataset.isEmpty());
            CorrelationPlot plot = new CorrelationPlot(dataset);
            org.jfree.chart.JFreeChart chart = new org.jfree.chart.JFreeChart(plot);
            nma.getDatasetCorrelationNMAResultMap().put(dataset, result);
            cz.caver.renderer.RenderManager rm = org.openide.util.Lookup.getDefault().lookup(cz.caver.renderer.RenderManager.class);
            Field rf = cz.caver.renderer.RenderManager.class.getDeclaredField("renderableStructures");
            rf.setAccessible(true);
            Map<Structure, cz.caver.renderer.renderable.RenderableStructure> renderables
                    = (Map<Structure, cz.caver.renderer.renderable.RenderableStructure>) rf.get(rm);
            if (sc.getStructureSelections(outp) == null) {
                sc.structureAdded(new com.caversoft.structure.controller.StructureEvent(FilteredCorrelationViewTest.class, outp));
            }
            renderables.putIfAbsent(outp, new cz.caver.renderer.renderable.RenderableStructure(outp));
            List<Residue> aa = outp.getChains().stream().filter(c -> chains.contains(c.getIdentifier())).findFirst().get()
                    .getAminoAcidResidues();
            List<String> unequal = new ArrayList<>();
            int[][] sizes = {{800, 700}, {800, 700}, {763, 677}};
            for (int state = 0; state < 3; state++) {
                if (state < 2) {
                    if (state == 1) {
                        nma.resetFilteredCorrelationChart(outp, dataset);
                    }
                    GlobalSelection selection = new GlobalSelection(sc.generateSelectionId(), "kept " + state);
                    for (Residue x : aa.subList(30 + 90 * state, 50 + 90 * state)) {
                        selection.select(x);
                    }
                    made.add(selection);
                    SwingUtilities.invokeAndWait(() -> {
                        for (GlobalSelection g : new ArrayList<>(sc.getActiveSelections())) {
                            sc.deactivateSelection(g);
                        }
                        sc.addSelection(selection.getName(), selection, true);
                    });
                    ChartStopTest.settle(nma.filterCorrelationChart(outp));
                    ChartStopTest.waitForCharts();
                    assertTrue("state " + state + ": filtered with 20 residues", Boolean.TRUE.equals(nma.getIsCorrelationMatrixFilteredMapByStruct().get(outp))
                            && nma.getFilteredResiduesCorrMatrixByStructMap().get(outp).size() == 20);
                }
                int w = sizes[state][0], h = sizes[state][1];
                BufferedImage[] kept = {paint(chart, w, h, 1), paint(chart, w, h, 1), paint(chart, w, h, 2), paint(chart, w, h, 2)};
                keepNothing(plot);
                BufferedImage fresh1 = paint(chart, w, h, 1);
                keepNothing(plot);
                BufferedImage fresh2 = paint(chart, w, h, 2);
                BufferedImage[] fresh = {fresh1, fresh1, fresh2, fresh2};
                for (int k = 0; k < 4; k++) {
                    int[] d = differ(kept[k], fresh[k]);
                    System.out.println("KEPT|state " + state + "|scale " + (k < 2 ? 1 : 2) + "|paint " + (k % 2 + 1) + "|" + d[0] + " pixels differ, largest " + d[1]);
                    if (d[0] > 0) {
                        unequal.add("state " + state + " scale " + (k < 2 ? 1 : 2) + " paint " + (k % 2 + 1) + ": " + d[0] + " pixels, largest " + d[1]);
                    }
                }
                // the cells against each cell's own fill on the plot's background, as the matrix drew them before it
                // kept anything (the band of the text over the matrix and the axis lines left out; no selection active, whose outlines
                // are drawn over the cells)
                SwingUtilities.invokeAndWait(() -> {
                    for (GlobalSelection g : new ArrayList<>(sc.getActiveSelections())) {
                        sc.deactivateSelection(g);
                    }
                });
                for (int scale = 1; scale <= 2; scale++) {
                    BufferedImage drawn = paint(chart, w, h, scale);
                    int[] d = unlikeOwnFills(drawn, plot, dataset, chart, scale);
                    System.out.println("FILLS|state " + state + "|scale " + scale + "|" + d[0] + " pixels differ, largest " + d[1]);
                    if (d[0] > 0) {
                        unequal.add("state " + state + " scale " + scale + " against the cells' own fills: " + d[0] + " pixels, largest " + d[1]);
                    }
                }
                String folder = System.getenv("KEPT_IMAGE_PICTURES");
                if (folder != null && !folder.isEmpty()) {
                    ImageIO.write(fresh1, "png", new File(folder, "state" + state + "_scale1.png"));
                    ImageIO.write(fresh2, "png", new File(folder, "state" + state + "_scale2.png"));
                }
            }
            assertTrue("every picture drawn with the kept cells equals a fresh drawing: " + unequal, unequal.isEmpty());
        } finally {
            SwingUtilities.invokeAndWait(() -> {
                for (GlobalSelection g : made) {
                    sc.removeSelection(g);
                }
            });
            NetworkFixture.close(outp);
            RoundTrip.clearSession();
        }
    }

    /** The chart drawn into a picture of w by h at the given scale, on the event thread. */
    private static BufferedImage paint(org.jfree.chart.JFreeChart chart, int w, int h, int scale) throws Exception {
        BufferedImage picture = new BufferedImage(w * scale, h * scale, BufferedImage.TYPE_INT_ARGB);
        SwingUtilities.invokeAndWait(() -> {
            Graphics2D g = picture.createGraphics();
            g.scale(scale, scale);
            chart.draw(g, new Rectangle2D.Double(0, 0, w, h));
            g.dispose();
        });
        return picture;
    }

    /** The plot made to keep nothing between paints (a build that keeps nothing has none of these fields). */
    private static void keepNothing(CorrelationPlot plot) throws Exception {
        for (String name : new String[]{"filteredKeysDataset", "filteredKeysSet", "filteredCellsKeys", "filteredRowKeys",
            "filteredColumnKeys", "filteredCells", "filteredCellsArea", "filteredCellsScale"}) {
            try {
                Field f = CorrelationPlot.class.getDeclaredField(name);
                f.setAccessible(true);
                f.set(plot, null);
            } catch (NoSuchFieldException absent) {
                // nothing of that name kept
            }
        }
    }

    /**
     * The drawn matrix's data area against a reference: the plot's background, then each visible cell filled on it with
     * the chart's own hints at the same scale. Returns the number of pixels that differ and the largest difference,
     * below the band of the text over the matrix and 12 units in from its left and bottom edges, 3 from its right one (the axis lines and the
     * labels' glyphs reach into it).
     */
    private static int[] unlikeOwnFills(BufferedImage drawn, CorrelationPlot plot, CorrelationDataset dataset,
            org.jfree.chart.JFreeChart chart, int scale) {
        Rectangle2D da = plot.getDataArea();
        List<cz.caver.visualization.properties.PropertyValue_OLD> rows = new ArrayList<>(dataset.getRowKeys());
        List<cz.caver.visualization.properties.PropertyValue_OLD> cols = new ArrayList<>(dataset.getColumnKeys());
        Collections.reverse(rows);
        Collections.reverse(cols);
        BufferedImage ref = new BufferedImage(drawn.getWidth(), drawn.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = ref.createGraphics();
        g.setRenderingHints(chart.getRenderingHints());
        g.scale(scale, scale);
        g.setClip(da);
        g.setPaint(plot.getBackgroundPaint());
        g.fill(da);
        QuantitativeProperty_OLD z = (QuantitativeProperty_OLD) dataset.getZProperty();
        double bw = da.getWidth() / cols.size(), bh = da.getHeight() / rows.size();
        for (int i = 0; i < cols.size(); i++) {
            for (int j = 0; j < rows.size(); j++) {
                IDataItem_OLD pair = dataset.getPair(rows.get(j), cols.get(i));
                if (pair != null && pair.isVisible()) {
                    g.setColor(pair.getColor(z, new Range(-1d, 1d)).toColor());
                    g.fill(new Rectangle2D.Double(da.getX() + i * bw, da.getMaxY() - (j + 1) * bh, bw, bh));
                }
            }
        }
        g.dispose();
        int n = 0, largest = 0;
        for (int y = (int) Math.ceil((da.getY() + 40) * scale); y < (int) Math.floor((da.getMaxY() - 12) * scale); y++) {
            for (int x = (int) Math.ceil((da.getX() + 12) * scale); x < (int) Math.floor((da.getMaxX() - 3) * scale); x++) {
                int p = drawn.getRGB(x, y), q = ref.getRGB(x, y);
                if (p != q) {
                    n++;
                    for (int s = 0; s < 32; s += 8) {
                        largest = Math.max(largest, Math.abs(((p >>> s) & 255) - ((q >>> s) & 255)));
                    }
                }
            }
        }
        return new int[]{n, largest};
    }

    /** The number of pixels that differ and the largest difference of one channel. */
    private static int[] differ(BufferedImage a, BufferedImage b) {
        int n = 0, largest = 0;
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < a.getWidth(); x++) {
                int p = a.getRGB(x, y), q = b.getRGB(x, y);
                if (p != q) {
                    n++;
                    for (int s = 0; s < 32; s += 8) {
                        largest = Math.max(largest, Math.abs(((p >>> s) & 255) - ((q >>> s) & 255)));
                    }
                }
            }
        }
        return new int[]{n, largest};
    }

    @SuppressWarnings("unchecked")
    private void check(String tag, Structure s, List<String> chains, List<Residue> selected) throws Exception {
        NMAController nma = NetworkFixture.nma;
        NMAResult result = NetworkFixture.modes(s);
        SwingUtilities.invokeAndWait(() -> {
            RoundTrip.structures.clearActiveStructures();
            RoundTrip.structures.setActiveStructure(s);
        });
        nma.setTempComputedForChainListByStruct(s, chains);
        ChartStopTest.settle(nma.computeCorrelations(Collections.singleton(s), null));
        ChartStopTest.waitForCharts();
        CorrelationDataset dataset = nma.getPrecomputedCorrelationDatasetByStruct(result.getNMAs(), s, chains);
        assertTrue(tag + ": a correlation dataset", dataset != null && !dataset.isEmpty());
        CorrelationPlot plot = new CorrelationPlot(dataset);
        nma.getDatasetCorrelationNMAResultMap().put(dataset, result);

        // the selection, as the window makes one: the selection controller and the renderer know every open structure
        SelectionController sc = SelectionController.getDefault();
        cz.caver.renderer.RenderManager rm = org.openide.util.Lookup.getDefault().lookup(cz.caver.renderer.RenderManager.class);
        Field rf = cz.caver.renderer.RenderManager.class.getDeclaredField("renderableStructures");
        rf.setAccessible(true);
        Map<Structure, cz.caver.renderer.renderable.RenderableStructure> renderables
                = (Map<Structure, cz.caver.renderer.renderable.RenderableStructure>) rf.get(rm);
        for (Structure open : RoundTrip.structures.getStructures()) {
            if (sc.getStructureSelections(open) == null) {
                sc.structureAdded(new com.caversoft.structure.controller.StructureEvent(FilteredCorrelationViewTest.class, open));
            }
            if (!renderables.containsKey(open)) {
                renderables.put(open, new cz.caver.renderer.renderable.RenderableStructure(open));
            }
        }
        GlobalSelection selection = new GlobalSelection(sc.generateSelectionId(), "filtered " + tag);
        for (Residue x : selected) {
            selection.select(x);
        }
        SwingUtilities.invokeAndWait(() -> sc.addSelection("filtered " + tag, selection, true));
        try {
            ChartStopTest.settle(nma.filterCorrelationChart(s));
            ChartStopTest.waitForCharts();
            assertTrue(tag + ": the chart is filtered", Boolean.TRUE.equals(nma.getIsCorrelationMatrixFilteredMapByStruct().get(s)));

            // the filtered view drawn off screen, as the plot draws it
            int w = 800;
            int h = 700;
            BufferedImage picture = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Method draw = CorrelationPlot.class.getDeclaredMethod("drawFilteredView", Graphics2D.class, Rectangle2D.class, Structure.class);
            draw.setAccessible(true);
            AtomicReference<Exception> failed = new AtomicReference<>();
            SwingUtilities.invokeAndWait(() -> {
                Graphics2D g = picture.createGraphics();
                g.setColor(java.awt.Color.WHITE);
                g.fillRect(0, 0, w, h);
                try {
                    draw.invoke(plot, g, new Rectangle2D.Double(0, 0, w, h), s);
                } catch (Exception e) {
                    failed.set(e);
                }
                g.dispose();
            });
            assertTrue(tag + ": the filtered view drew (" + failed.get() + ")", failed.get() == null);
            String folder = System.getenv("FILTERED_VIEW_PICTURES");
            if (folder != null && !folder.isEmpty()) {
                ImageIO.write(picture, "png", new File(folder, tag + "_filtered_view.png"));
            }

            // each cell against the dataset's item for the pair its labels name
            List<Residue> labels = plot.getFilteredResiduesFiltered(s);
            assertTrue(tag + ": the labels are the selection (" + labels.size() + ")", labels.size() == selected.size());
            Map<String, IDataItem_OLD> items = new HashMap<>();
            for (CorrelationDataItem item : dataset.getDataItems()) {
                items.put(name(item.getRowResidue().getResidue()) + "|" + name(item.getColumnResidue().getResidue()), item);
            }
            QuantitativeProperty_OLD z = (QuantitativeProperty_OLD) dataset.getZProperty();
            Rectangle2D area = plot.getDataArea();
            int n = labels.size();
            double cw = area.getWidth() / n;
            double ch = area.getHeight() / n;
            List<String> wrong = new ArrayList<>();
            int cells = 0;
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    IDataItem_OLD expected = items.get(name(labels.get(j)) + "|" + name(labels.get(i)));
                    assertTrue(tag + ": an item for " + name(labels.get(j)) + "|" + name(labels.get(i)), expected != null);
                    java.awt.Color want = expected.getColor(z, new Range(-1d, 1d)).toColor();
                    int rgb = picture.getRGB((int) (area.getX() + (i + 0.5) * cw), (int) (area.getMaxY() - (j + 0.5) * ch));
                    java.awt.Color got = new java.awt.Color(rgb);
                    int d = Math.abs(got.getRed() - want.getRed()) + Math.abs(got.getGreen() - want.getGreen())
                            + Math.abs(got.getBlue() - want.getBlue());
                    cells++;
                    if (d > 6) {
                        wrong.add("column " + name(labels.get(i)) + ", row " + name(labels.get(j)));
                    }
                }
            }
            System.out.println("FILTERED|" + tag + "|" + cells + " cells, " + wrong.size() + " not showing their labelled pair");
            assertTrue(tag + ": every cell shows the pair its labels name; " + wrong.size() + " of " + cells + " do not: " + wrong,
                    wrong.isEmpty());
        } finally {
            SwingUtilities.invokeAndWait(() -> sc.removeSelection(selection));
        }
    }
}
