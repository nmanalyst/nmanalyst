package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.gui.correlation.CorrelationPanel;
import cz.caver.nma.gui.correlation.CorrelationPlot;
import cz.caver.nma.gui.correlation.StructureRenderingState;
import cz.caver.nma.model.NMAResult;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * The selection's marks on the unfiltered correlation matrix (Figure 10, Pierre's choice of 21 November 2026): every
 * selected block is outlined with 1 pixel, with one and with several active selections; a cell inside a block shows the
 * matrix's own colour; the axes' marks keep their 4 pixels. Read on outp's matrix, rendered to its end, drawn at 4
 * pixels a cell with and without the selections: the pixels that differ are the marks.
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class CorrelationSelectionOutlineTest {

    private static final int CELL = 4;
    private static Structure s;
    private static CorrelationDataset dataset;
    private static CorrelationPlot plot;
    private static File image;
    private static boolean imageBefore;
    private static Object sourceBefore;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        NMAController nma = NetworkFixture.nma;
        s = NetworkFixture.open(NetworkFixture.outp(), "outline_outp");
        NMAResult result = NetworkFixture.modes(s);
        List<String> chains = NetworkFixture.chosenChains(s);
        SwingUtilities.invokeAndWait(() -> {
            RoundTrip.structures.clearActiveStructures();
            RoundTrip.structures.setActiveStructure(s);
        });
        nma.setTempComputedForChainListByStruct(s, chains);
        ChartStopTest.settle(nma.computeCorrelations(Collections.singleton(s), null));
        ChartStopTest.waitForCharts();
        dataset = nma.getPrecomputedCorrelationDatasetByStruct(result.getNMAs(), s, chains);
        assertTrue("a correlation dataset", dataset != null && !dataset.isEmpty());
        nma.getDatasetCorrelationNMAResultMap().put(dataset, result);
        SelectionController sc = SelectionController.getDefault();
        if (sc.getStructureSelections(s) == null) {
            sc.structureAdded(new com.caversoft.structure.controller.StructureEvent(CorrelationSelectionOutlineTest.class, s));
        }
        // the renderer knows the structure, as in the application (a selection added reaches it)
        cz.caver.renderer.RenderManager rm = org.openide.util.Lookup.getDefault().lookup(cz.caver.renderer.RenderManager.class);
        Field rf = cz.caver.renderer.RenderManager.class.getDeclaredField("renderableStructures");
        rf.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<Structure, cz.caver.renderer.renderable.RenderableStructure> renderables
                = (Map<Structure, cz.caver.renderer.renderable.RenderableStructure>) rf.get(rm);
        if (!renderables.containsKey(s)) {
            renderables.put(s, new cz.caver.renderer.renderable.RenderableStructure(s));
        }
        nma.setDataset(NMADataType.CORRELATION, dataset);
        AtomicReference<CorrelationPanel> panel = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> panel.set(new CorrelationPanel()));
        plot = panel.get().getPlotFromPanel();
        if (plot.getDataset() != dataset) {
            plot.setDataset(dataset);
        }
        // the controller's render draws through the plot its source gives, as ChartStopTest's renders do
        Field source = NMAController.class.getDeclaredField("correlationPlotSource");
        source.setAccessible(true);
        sourceBefore = source.get(nma);
        source.set(nma, (java.util.function.Supplier<CorrelationPlot>) () -> plot);
        StructureRenderingState state = plot.getRenderingManager().getState(s);
        state.setComputedChains(chains);
        // the picture's file is named after the drawn dataset's fingerprint since apply 165
        Method name = StructureRenderingState.class.getDeclaredMethod("getBufferFileName", String.class);
        Method fingerprint = StructureRenderingState.class.getDeclaredMethod("fingerprintOf", CorrelationDataset.class);
        name.setAccessible(true);
        fingerprint.setAccessible(true);
        image = new File(new File(System.getProperty("java.io.tmpdir"), "correlation_buffers"),
                (String) name.invoke(state, fingerprint.invoke(null, dataset)));
        imageBefore = image.exists();
        SwingUtilities.invokeAndWait(() -> nma.requestCorrelationRender(s, dataset, plot.getRenderingManager()));
        long end = System.currentTimeMillis() + 120_000L;
        while (!state.hasCompletedBuffer() && System.currentTimeMillis() < end) {
            Thread.sleep(50);
        }
        assertTrue("the matrix rendered to its end", state.hasCompletedBuffer());
    }

    @AfterClass
    public static void uninstall() throws Exception {
        try {
            removeSelections();
            NetworkFixture.close(s);
            Field rf = cz.caver.renderer.RenderManager.class.getDeclaredField("renderableStructures");
            rf.setAccessible(true);
            ((Map<?, ?>) rf.get(org.openide.util.Lookup.getDefault().lookup(cz.caver.renderer.RenderManager.class))).remove(s);
            if (!imageBefore && image != null && image.exists()) {
                image.delete(); // the rendered matrix's copy on disk this class made
            }
            Field source = NMAController.class.getDeclaredField("correlationPlotSource");
            source.setAccessible(true);
            source.set(NetworkFixture.nma, sourceBefore);
        } finally {
            NetworkFixture.uninstall();
        }
    }

    private static void removeSelections() throws Exception {
        SelectionController sc = SelectionController.getDefault();
        SwingUtilities.invokeAndWait(() -> {
            for (GlobalSelection g : new ArrayList<>(sc.getSelections())) {
                sc.removeSelection(g);
            }
        });
    }

    /** One active selection more, holding the matrix's residues from index first to last (axis order). */
    private static void select(String label, int first, int last) throws Exception {
        SelectionController sc = SelectionController.getDefault();
        GlobalSelection g = new GlobalSelection(sc.generateSelectionId(), "outline " + label);
        draw(false); // the axis list is made by a draw
        List<Residue> axis = new ArrayList<>(plot.getAllResidues());
        for (int i = first; i <= last; i++) {
            g.select(axis.get(i));
        }
        SwingUtilities.invokeAndWait(() -> sc.addSelection(g.getName(), g, true));
    }

    private static BufferedImage draw(boolean selections) throws Exception {
        int n = plot.getAllResidues().isEmpty() ? 500 : plot.getAllResidues().size();
        BufferedImage img = new BufferedImage(CELL * n + 160, CELL * n + 80, BufferedImage.TYPE_INT_RGB);
        Method axes = CorrelationPlot.class.getDeclaredMethod("drawBufferAndLegend", Graphics2D.class, Rectangle2D.class, Structure.class);
        Method sel = CorrelationPlot.class.getDeclaredMethod("drawSelections", Graphics2D.class, Rectangle2D.class, Structure.class);
        axes.setAccessible(true);
        sel.setAccessible(true);
        AtomicReference<Exception> failed = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            Graphics2D g = img.createGraphics();
            g.setColor(java.awt.Color.WHITE);
            g.fillRect(0, 0, img.getWidth(), img.getHeight());
            Rectangle2D area = new Rectangle2D.Double(0, 0, img.getWidth(), img.getHeight());
            try {
                axes.invoke(plot, g, area, s);
                if (selections) {
                    sel.invoke(plot, g, area, s);
                }
            } catch (Exception e) {
                failed.set(e);
            }
            g.dispose();
        });
        if (failed.get() != null) {
            throw failed.get();
        }
        return img;
    }

    private static double field(String name) throws Exception {
        Field f = CorrelationPlot.class.getDeclaredField(name);
        f.setAccessible(true);
        return ((Number) f.get(plot)).doubleValue();
    }

    /** What the marks of the block of residues first..last (against itself) look like, read from the two drawings. */
    private static String readBlock(int first, int last) throws Exception {
        draw(false); // the axis list and the data area at this size
        BufferedImage without = draw(false), with = draw(true);
        Rectangle2D da = plot.getDataArea();
        int n = plot.getAllResidues().size();
        double sx = da.getWidth() / n, sy = da.getHeight() / n;
        int minX = (int) (da.getX() + first * sx), maxX = (int) (da.getX() + (last + 1) * sx);
        int maxY = (int) (da.getMaxY() - first * sy), minY = (int) (da.getMaxY() - (last + 1) * sy);
        int midX = (minX + maxX) / 2, midY = (minY + maxY) / 2;
        int top = 0, left = 0;
        for (int y = minY - 6; y <= minY + 6; y++) {
            top += without.getRGB(midX, y) != with.getRGB(midX, y) ? 1 : 0;
        }
        for (int x = minX - 6; x <= minX + 6; x++) {
            left += without.getRGB(x, midY) != with.getRGB(x, midY) ? 1 : 0;
        }
        int xAxisY = (int) field("lastXAxisY"), yAxisX = (int) field("lastYAxisX");
        int xMark = 0, yMark = 0;
        for (int y = xAxisY - 6; y <= xAxisY + 6; y++) {
            xMark += without.getRGB(midX, y) != with.getRGB(midX, y) ? 1 : 0;
        }
        for (int x = yAxisX - 6; x <= yAxisX + 6; x++) {
            yMark += without.getRGB(x, midY) != with.getRGB(x, midY) ? 1 : 0;
        }
        int covered = 0, cells = 0;
        for (int c = first; c <= last; c++) {
            for (int r = first; r <= last; r++) {
                int x = (int) (da.getX() + (c + 0.5) * sx), y = (int) (da.getMaxY() - (r + 0.5) * sy);
                cells++;
                covered += without.getRGB(x, y) != with.getRGB(x, y) ? 1 : 0;
            }
        }
        return "outline top " + top + " left " + left + "; axis marks x " + xMark + " y " + yMark
                + "; cell centres inside the block changed " + covered + " of " + cells;
    }

    @Test
    public void a_oneActiveSelection() throws Exception {
        removeSelections();
        select("one", 100, 119);
        String read = readBlock(100, 119);
        System.out.println("OUTLINE|one active selection|" + read);
        assertEquals("one active selection: " + read,
                "outline top 1 left 1; axis marks x 2 y 2; cell centres inside the block changed 0 of 400", read);
    }

    @Test
    public void b_twoActiveSelections() throws Exception {
        removeSelections();
        select("first", 100, 119);
        select("second", 200, 219);
        String read = readBlock(100, 119);
        System.out.println("OUTLINE|two active selections|" + read);
        assertEquals("two active selections: " + read,
                "outline top 1 left 1; axis marks x 2 y 2; cell centres inside the block changed 0 of 400", read);
        removeSelections();
    }
}
