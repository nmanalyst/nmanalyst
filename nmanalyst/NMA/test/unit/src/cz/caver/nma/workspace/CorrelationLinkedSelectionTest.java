package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMAExport;
import cz.caver.nma.NMADataType;
import cz.caver.nma.gui.correlation.CorrelationDataItem;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.gui.correlation.CorrelationPanel;
import cz.caver.nma.gui.correlation.CorrelationPlot;
import cz.caver.nma.gui.correlation.CorrelationTopComponent;
import cz.caver.nma.model.NMAResult;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import java.awt.Graphics2D;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
import org.jfree.data.Range;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;
import static org.junit.Assert.assertTrue;

/**
 * The correlation matrix's linked selection with the sequence view and the 3D view, one test per path and mode, on
 * outp (one chain), 1BL8 with its four chains computed, and 1BL8 fresh with chain C alone and with chains B and D.
 * Each test calls the path's own entry method (the panel's mouse methods with Ctrl, the selection controller's select
 * and invert as the sequence view calls them, the filter as the window's button applies it) and reads the selection
 * from the selection controller and the highlight from what the plot draws: in the full view the axis bars of
 * drawSelections, read as the pixels at each row's and column's centre that differ between a drawing with and without
 * drawSelections; in the filtered view, which draws no axis bar, the positions drawSelections hands to
 * drawFilteredSelection (getStructureResidues, then getSequencesFiltered). Residues are named chain:number. Every
 * test prints one line "LINK|<test>|GREEN" or "LINK|<test>|RED|expected ...|came ..." and fails when red. The
 * filtered view keeps the set it was made from when that set's selection is edited (Pierre's decision R49).
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class CorrelationLinkedSelectionTest {

    /** One fixture: a structure with its modes, correlations, panel and plot. */
    static final class Fx {
        String tag;
        Structure s;
        NMAResult result;
        List<String> chains;
        CorrelationDataset dataset;
        CorrelationPanel panel;
        CorrelationPlot plot;
    }

    private static Fx outp;
    private static Fx bl8;
    private static final List<Structure> OPENED = new ArrayList<>();

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        try {
            SelectionController sc = SelectionController.getDefault();
            SwingUtilities.invokeAndWait(() -> {
                for (GlobalSelection g : new ArrayList<>(sc.getSelections())) {
                    sc.removeSelection(g);
                }
            });
            for (Structure s : OPENED) {
                NetworkFixture.close(s);
            }
        } finally {
            NetworkFixture.uninstall();
        }
    }

    // ------------------------------------------------------------------ names

    static String name(Residue r) {
        return r == null ? "null" : r.getChain().getIdentifier() + ":" + r.getSequenceNumber();
    }

    static String names(Collection<Residue> rs) {
        List<Residue> l = new ArrayList<>(rs);
        l.sort((a, b) -> Integer.compare(a.getId(), b.getId()));
        List<String> out = new ArrayList<>();
        for (Residue r : l) {
            out.add(name(r));
        }
        return out.toString();
    }

    // ------------------------------------------------------------------ fixtures

    private static Fx outp() throws Exception {
        if (outp == null) {
            Structure s = NetworkFixture.open(NetworkFixture.outp(), "link_outp");
            OPENED.add(s);
            outp = prepare("outp", s, NetworkFixture.chosenChains(s));
        }
        reset(outp);
        return outp;
    }

    private static Fx bl8() throws Exception {
        if (bl8 == null) {
            Structure s = NetworkFixture.open(NetworkFixture.bl8(), "link_1bl8", "A", "B", "C", "D");
            OPENED.add(s);
            bl8 = prepare("1bl8", s, Arrays.asList("A", "B", "C", "D"));
        }
        reset(bl8);
        return bl8;
    }

    private static Fx prepare(String tag, Structure s, List<String> chains) throws Exception {
        return prepare(tag, s, chains, NetworkFixture.modes(s));
    }

    /** The fixture for modes the structure already holds as its latest result (computed or imported). */
    @SuppressWarnings("unchecked")
    private static Fx prepare(String tag, Structure s, List<String> chains, NMAResult result) throws Exception {
        NMAController nma = NetworkFixture.nma;
        Fx f = new Fx();
        f.tag = tag;
        f.s = s;
        f.chains = new ArrayList<>(chains);
        f.result = result;
        SwingUtilities.invokeAndWait(() -> {
            RoundTrip.structures.clearActiveStructures();
            RoundTrip.structures.setActiveStructure(s);
        });
        nma.setTempComputedForChainListByStruct(s, f.chains);
        ChartStopTest.settle(nma.computeCorrelations(Collections.singleton(s), null));
        ChartStopTest.waitForCharts();
        f.dataset = nma.getPrecomputedCorrelationDatasetByStruct(f.result.getNMAs(), s, f.chains);
        assertTrue(tag + ": a correlation dataset", f.dataset != null && !f.dataset.isEmpty());
        nma.getDatasetCorrelationNMAResultMap().put(f.dataset, f.result);

        // the selection controller and the renderer know every open structure, as in the application
        SelectionController sc = SelectionController.getDefault();
        cz.caver.renderer.RenderManager rm = org.openide.util.Lookup.getDefault().lookup(cz.caver.renderer.RenderManager.class);
        Field rf = cz.caver.renderer.RenderManager.class.getDeclaredField("renderableStructures");
        rf.setAccessible(true);
        Map<Structure, cz.caver.renderer.renderable.RenderableStructure> renderables
                = (Map<Structure, cz.caver.renderer.renderable.RenderableStructure>) rf.get(rm);
        for (Structure open : RoundTrip.structures.getStructures()) {
            if (sc.getStructureSelections(open) == null) {
                sc.structureAdded(new com.caversoft.structure.controller.StructureEvent(CorrelationLinkedSelectionTest.class, open));
            }
            if (!renderables.containsKey(open)) {
                renderables.put(open, new cz.caver.renderer.renderable.RenderableStructure(open));
            }
        }
        nma.setDataset(NMADataType.CORRELATION, f.dataset);
        SwingUtilities.invokeAndWait(() -> f.panel = new CorrelationPanel());
        f.plot = f.panel.getPlotFromPanel();
        assertTrue(tag + ": the panel has a correlation plot", f.plot != null);
        if (f.plot.getDataset() != f.dataset) {
            f.plot.setDataset(f.dataset);
        }
        return f;
    }

    /** No selection, no filter, the fixture's structure active and its chains the computed ones. */
    private static void reset(Fx f) throws Exception {
        NMAController nma = NetworkFixture.nma;
        SelectionController sc = SelectionController.getDefault();
        SwingUtilities.invokeAndWait(() -> {
            for (GlobalSelection g : new ArrayList<>(sc.getSelections())) {
                sc.removeSelection(g);
            }
            RoundTrip.structures.clearActiveStructures();
            RoundTrip.structures.setActiveStructure(f.s);
        });
        if (Boolean.TRUE.equals(nma.getIsCorrelationMatrixFilteredMapByStruct().get(f.s))) {
            SwingUtilities.invokeAndWait(() -> nma.resetFilteredCorrelationChart(f.s, f.dataset));
        }
        try {
            nma.getFilteredResiduesCorrMatrixByStructMap().remove(f.s);
        } catch (UnsupportedOperationException e) {
            // an unmodifiable view: the filter's state is then only switched off
        }
        nma.getIsCorrelationMatrixFilteredMapByStruct().put(f.s, false);
        nma.setDataset(NMADataType.CORRELATION, f.dataset);
        if (f.plot.getDataset() != f.dataset) {
            f.plot.setDataset(f.dataset);
        }
    }

    // ------------------------------------------------------------------ drawing and reading

    private static Object field(Object o, String name) throws Exception {
        for (Class<?> k = o.getClass(); k != null; k = k.getSuperclass()) {
            try {
                Field f = k.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(o);
            } catch (NoSuchFieldException e) {
                // up
            }
        }
        throw new NoSuchFieldException(name);
    }

    private static Method method(String name, Class<?>... types) throws Exception {
        Method m = CorrelationPlot.class.getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m;
    }

    /** The full view as drawBufferedView draws it once its buffer is ready (no buffer here: axes and selections). */
    private static BufferedImage drawFull(Fx f, boolean selections, int size) throws Exception {
        BufferedImage img = new BufferedImage(size + 160, size + 80, BufferedImage.TYPE_INT_RGB);
        Method axes = method("drawBufferAndLegend", Graphics2D.class, Rectangle2D.class, Structure.class);
        Method sel = method("drawSelections", Graphics2D.class, Rectangle2D.class, Structure.class);
        AtomicReference<Exception> failed = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            Graphics2D g = img.createGraphics();
            g.setColor(java.awt.Color.WHITE);
            g.fillRect(0, 0, img.getWidth(), img.getHeight());
            Rectangle2D area = new Rectangle2D.Double(0, 0, img.getWidth(), img.getHeight());
            try {
                axes.invoke(f.plot, g, area, f.s);
                if (selections) {
                    sel.invoke(f.plot, g, area, f.s);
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

    /** The filtered view as the plot draws it (drawSelections included). */
    private static BufferedImage drawFiltered(Fx f) throws Exception {
        BufferedImage img = new BufferedImage(900, 800, BufferedImage.TYPE_INT_RGB);
        Method draw = method("drawFilteredView", Graphics2D.class, Rectangle2D.class, Structure.class);
        AtomicReference<Exception> failed = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            Graphics2D g = img.createGraphics();
            g.setColor(java.awt.Color.WHITE);
            g.fillRect(0, 0, img.getWidth(), img.getHeight());
            try {
                draw.invoke(f.plot, g, new Rectangle2D.Double(0, 0, img.getWidth(), img.getHeight()), f.s);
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

    private static int fullSize(Fx f) throws Exception {
        drawFull(f, false, 400);
        return 10 * f.plot.getAllResidues().size();
    }

    /** The full view's axis list (its labels), from a drawing at the size the readings use. */
    private static List<Residue> fullAxis(Fx f) throws Exception {
        drawFull(f, false, fullSize(f));
        return new ArrayList<>(f.plot.getAllResidues());
    }

    /** The full view's highlighted columns [0] and rows [1], read from the axis bars drawSelections draws. */
    @SuppressWarnings("unchecked")
    private static Set<Residue>[] fullHighlight(Fx f) throws Exception {
        int size = fullSize(f);
        BufferedImage without = drawFull(f, false, size);
        BufferedImage with = drawFull(f, true, size);
        List<Residue> axis = new ArrayList<>(f.plot.getAllResidues());
        Rectangle2D da = f.plot.getDataArea();
        int n = axis.size();
        double sx = da.getWidth() / n;
        double sy = da.getHeight() / n;
        int xAxisY = (int) ((Double) field(f.plot, "lastXAxisY")).doubleValue();
        int yAxisX = (int) ((Double) field(f.plot, "lastYAxisX")).doubleValue();
        Set<Residue> cols = new LinkedHashSet<>();
        Set<Residue> rows = new LinkedHashSet<>();
        for (int c = 0; c < n; c++) {
            int x = (int) (da.getX() + (c + 0.5) * sx);
            if (without.getRGB(x, xAxisY) != with.getRGB(x, xAxisY)) {
                cols.add(axis.get(c));
            }
        }
        for (int r = 0; r < n; r++) {
            int y = (int) (da.getMaxY() - (r + 0.5) * sy);
            if (without.getRGB(yAxisX, y) != with.getRGB(yAxisX, y)) {
                rows.add(axis.get(r));
            }
        }
        return new Set[]{cols, rows};
    }

    /** The filtered view's highlighted rows and columns: the positions drawSelections hands to drawFilteredSelection. */
    private static Set<Residue> filteredHighlight(Fx f) throws Exception {
        drawFiltered(f);
        List<Residue> labels = f.plot.getFilteredResiduesFiltered(f.s);
        Method gsr = method("getStructureResidues", GlobalSelection.class, Structure.class);
        Method gsf = method("getSequencesFiltered", Set.class);
        Set<Residue> out = new LinkedHashSet<>();
        for (GlobalSelection sel : SelectionController.getDefault().getActiveSelections()) {
            if (sel == null || sel.isEmpty()) {
                continue;
            }
            Set<Residue> rset = (Set<Residue>) gsr.invoke(f.plot, sel, f.s);
            if (rset.isEmpty()) {
                continue;
            }
            for (Object seq : (Set<?>) gsf.invoke(f.plot, rset)) {
                int start = (Integer) field(seq, "start");
                int end = (Integer) field(seq, "end");
                for (int p = start; p <= end; p++) {
                    out.add(p >= 0 && p < labels.size() ? labels.get(p) : null);
                }
            }
        }
        return out;
    }

    /** The residues of the fixture's structure in the active selections: what the sequence view marks. */
    private static Set<Residue> selected(Fx f) {
        Set<Residue> out = new LinkedHashSet<>();
        for (GlobalSelection g : SelectionController.getDefault().getActiveSelections()) {
            Set<Residue> rs = g.getResiduesStructureAwareByStructure().get(f.s);
            if (rs != null) {
                out.addAll(rs);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ gestures

    /** The pixel at the centre of the cell (column c, row r) of the drawn view. */
    private static Point2D cell(Fx f, int n, int c, int r) {
        Rectangle2D da = f.plot.getDataArea();
        return new Point2D.Double(da.getX() + (c + 0.5) * da.getWidth() / n, da.getMaxY() - (r + 0.5) * da.getHeight() / n);
    }

    /**
     * A press with the host's selection key (Option on macOS, Ctrl elsewhere) at one cell, a drag to another (none when drags is 0, one at the same pixel when the gesture is a
     * click with a tremor), a release and, for a click, the click AWT sends: the panel's own mouse methods, on the EDT.
     * Returns what the press left: its start point and its selection.
     */
    private static String gesture(Fx f, Point2D from, Point2D to, int drags) throws Exception {
        return gestureWith(f, from, to, drags, selectionDown());
    }

    /** The same gesture with the given key held (a down mask). */
    private static String gestureWith(Fx f, Point2D from, Point2D to, int drags, int key) throws Exception {
        CorrelationPanel p = f.panel;
        AtomicReference<String> after = new AtomicReference<>();
        AtomicReference<Exception> failed = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                long t = System.currentTimeMillis();
                int down = key | InputEvent.BUTTON1_DOWN_MASK;
                p.mousePressed(new MouseEvent(p, MouseEvent.MOUSE_PRESSED, t, down, (int) from.getX(), (int) from.getY(), 1, false, MouseEvent.BUTTON1));
                Object gs = field(p, "globalSelection");
                after.set("start " + field(p, "selectionStartPoint") + ", selection " + (gs == null ? "none" : ((GlobalSelection) gs).getName()));
                for (int i = 0; i < drags; i++) {
                    p.mouseDragged(new MouseEvent(p, MouseEvent.MOUSE_DRAGGED, t + 20 + i, down, (int) to.getX(), (int) to.getY(), 0, false, MouseEvent.BUTTON1));
                }
                p.mouseReleased(new MouseEvent(p, MouseEvent.MOUSE_RELEASED, t + 60, key, (int) to.getX(), (int) to.getY(), 1, false, MouseEvent.BUTTON1));
                if (from.equals(to)) {
                    p.mouseClicked(new MouseEvent(p, MouseEvent.MOUSE_CLICKED, t + 61, key, (int) to.getX(), (int) to.getY(), 1, false, MouseEvent.BUTTON1));
                }
            } catch (Exception e) {
                failed.set(e);
            }
        });
        if (failed.get() != null) {
            throw failed.get();
        }
        return after.get();
    }

    /** As the sequence view's click does for each residue: the selection controller's select on the active selections. */
    private static void sequenceSelect(Collection<Residue> residues) throws Exception {
        SelectionController sc = SelectionController.getDefault();
        SwingUtilities.invokeAndWait(() -> {
            for (Residue r : residues) {
                sc.setProgrammaticSelection();
                sc.select(r);
            }
            sc.setSelectionsChanged();
        });
    }

    /** As the sequence view's click on a selected residue does: invert. */
    private static void sequenceInvert(Collection<Residue> residues) throws Exception {
        SelectionController sc = SelectionController.getDefault();
        SwingUtilities.invokeAndWait(() -> {
            for (Residue r : residues) {
                sc.setProgrammaticSelection();
                sc.invert(r);
            }
            sc.setSelectionsChanged();
        });
    }

    /** One active selection holding these residues, then the filter as the window's button applies it. */
    private static GlobalSelection filter(Fx f, Collection<Residue> set) throws Exception {
        NMAController nma = NetworkFixture.nma;
        SelectionController sc = SelectionController.getDefault();
        GlobalSelection selection = new GlobalSelection(sc.generateSelectionId(), "link set " + f.tag);
        for (Residue x : set) {
            selection.select(x);
        }
        SwingUtilities.invokeAndWait(() -> sc.addSelection(selection.getName(), selection, true));
        ChartStopTest.settle(nma.filterCorrelationChart(f.s));
        ChartStopTest.waitForCharts();
        SwingUtilities.invokeAndWait(() -> {
        });
        assertTrue(f.tag + ": the chart is filtered", Boolean.TRUE.equals(nma.getIsCorrelationMatrixFilteredMapByStruct().get(f.s)));
        return selection;
    }

    /** Whether the filtered view's cell (column c, row r) shows the dataset's item for the pair its labels name. */
    private static String cellShowsLabels(Fx f, BufferedImage picture, List<Residue> labels, int c, int r) {
        Map<String, IDataItem_OLD> items = new HashMap<>();
        for (CorrelationDataItem item : f.dataset.getDataItems()) {
            items.put(name(item.getRowResidue().getResidue()) + "|" + name(item.getColumnResidue().getResidue()), item);
        }
        IDataItem_OLD expected = items.get(name(labels.get(r)) + "|" + name(labels.get(c)));
        if (expected == null) {
            return "no item for row " + name(labels.get(r)) + ", column " + name(labels.get(c));
        }
        QuantitativeProperty_OLD z = (QuantitativeProperty_OLD) f.dataset.getZProperty();
        java.awt.Color want = expected.getColor(z, new Range(-1d, 1d)).toColor();
        Rectangle2D da = f.plot.getDataArea();
        int n = labels.size();
        java.awt.Color got = new java.awt.Color(picture.getRGB((int) (da.getX() + (c + 0.5) * da.getWidth() / n),
                (int) (da.getMaxY() - (r + 0.5) * da.getHeight() / n)));
        int d = Math.abs(got.getRed() - want.getRed()) + Math.abs(got.getGreen() - want.getGreen()) + Math.abs(got.getBlue() - want.getBlue());
        return d <= 6 ? null : "cell (column " + name(labels.get(c)) + ", row " + name(labels.get(r)) + ") shows another pair's colour";
    }

    // ------------------------------------------------------------------ verdicts

    private static void verdict(String test, List<String> wrong) {
        if (wrong.isEmpty()) {
            System.out.println("LINK|" + test + "|GREEN");
        } else {
            System.out.println("LINK|" + test + "|RED|" + String.join(" ; ", wrong));
        }
        assertTrue(test + ": " + wrong, wrong.isEmpty());
    }

    private static void same(List<String> wrong, String what, Collection<Residue> expected, Collection<Residue> came) {
        if (!new LinkedHashSet<>(expected).equals(new LinkedHashSet<>(came))) {
            Set<Residue> missing = new LinkedHashSet<>(expected);
            missing.removeAll(came);
            Set<Residue> extra = new LinkedHashSet<>(came);
            extra.removeAll(expected);
            wrong.add(what + ": expected " + names(expected) + "|came " + names(came) + " (missing " + names(missing)
                    + ", extra " + names(extra) + ")");
        }
    }

    private static List<Residue> span(List<Residue> axis, int from, int to) {
        return new ArrayList<>(axis.subList(Math.min(from, to), Math.max(from, to) + 1));
    }

    /** Positions of a chain's residues in an axis list. */
    private static List<Integer> positions(List<Residue> axis, String chain) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < axis.size(); i++) {
            if (axis.get(i).getChain().getIdentifier().equals(chain)) {
                out.add(i);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ the paths, full view

    /** I1: one cell clicked (Ctrl, no motion) selects the residues its row and column labels name. */
    private void fullClick(String test, Fx f, int c, int r, int drags) throws Exception {
        List<Residue> axis = fullAxis(f);
        String press = gesture(f, cell(f, axis.size(), c, r), cell(f, axis.size(), c, r), drags);
        List<String> wrong = new ArrayList<>();
        same(wrong, "selected after the click on column " + name(axis.get(c)) + ", row " + name(axis.get(r)) + " (press left "
                + press + ")", Arrays.asList(axis.get(c), axis.get(r)), selected(f));
        verdict(test, wrong);
    }

    /** I1, I2, I3: several cells dragged select their rows' and columns' residues, and those are highlighted. */
    private void fullDrag(String test, Fx f, int c1, int r1, int c2, int r2) throws Exception {
        List<Residue> axis = fullAxis(f);
        String press = gesture(f, cell(f, axis.size(), c1, r1), cell(f, axis.size(), c2, r2), 3);
        List<Residue> expected = span(axis, c1, c2);
        expected.addAll(span(axis, r1, r2));
        List<String> wrong = new ArrayList<>();
        Set<Residue> sel = selected(f);
        same(wrong, "selected after the drag (press left " + press + ")", expected, sel);
        Set<Residue>[] h = fullHighlight(f);
        same(wrong, "columns highlighted for the selection", sel, h[0]);
        same(wrong, "rows highlighted for the selection", sel, h[1]);
        if (!wrong.isEmpty()) {
            diagnose(test, f, sel);
        }
        verdict(test, wrong);
    }

    /** I2, I3: residues selected in the sequence view highlight their rows and columns, and only those. */
    private void fullSequence(String test, Fx f, List<Residue> chosen) throws Exception {
        sequenceSelect(chosen);
        List<String> wrong = new ArrayList<>();
        same(wrong, "selected by the sequence view", chosen, selected(f));
        Set<Residue>[] h = fullHighlight(f);
        same(wrong, "columns highlighted", chosen, h[0]);
        same(wrong, "rows highlighted", chosen, h[1]);
        if (!wrong.isEmpty()) {
            diagnose(test, f, chosen);
        }
        verdict(test, wrong);
    }

    /**
     * Read only, for a red full-view highlight: each residue's index (resolveResidueSequence), the residue that index
     * resolves back to (resolveUniqueResidue, as drawSelection calls it) and the chain ranges it decides the chain by.
     */
    private static void diagnose(String test, Fx f, Collection<Residue> residues) {
        NMAController nma = NetworkFixture.nma;
        List<String> computed = nma.getTempComputedForChainListByStruct(f.s);
        List<com.caversoft.structure.primary.Chain> chainList = new ArrayList<>(f.s.getChains(new java.util.HashSet<>(computed)));
        Map<String, String> ranges = new java.util.TreeMap<>();
        Map<com.caversoft.structure.primary.Chain, List<Integer>> m = nma.getSequenceIdComputedForChainMapByStruct(f.s);
        if (m != null) {
            for (Map.Entry<com.caversoft.structure.primary.Chain, List<Integer>> e : m.entrySet()) {
                ranges.put(e.getKey().getIdentifier(), String.valueOf(e.getValue()));
            }
        }
        List<String> rows = new ArrayList<>();
        for (Residue r : residues) {
            String back;
            int idx;
            try {
                idx = f.plot.resolveResidueSequence(r);
                back = name(CorrelationPlot.resolveUniqueResidue(f.s, chainList, idx));
            } catch (RuntimeException e) {
                idx = -1;
                back = "threw " + e;
            }
            rows.add(name(r) + " -> index " + idx + " -> " + back);
        }
        System.out.println("LINKDIAG|" + test + "|computed " + computed + "|chain ranges by residue id " + ranges + "|" + rows);
    }

    // ------------------------------------------------------------------ the paths, filtered view

    /** I1, I4: a drag over filtered cells selects their labels' residues, inside the set only, and those are highlighted. */
    private void filteredDrag(String test, Fx f, List<Residue> set, int c1, int r1, int c2, int r2) throws Exception {
        filter(f, set);
        BufferedImage picture = drawFiltered(f);
        List<Residue> labels = new ArrayList<>(f.plot.getFilteredResiduesFiltered(f.s));
        List<String> wrong = new ArrayList<>();
        same(wrong, "the filtered view's labels", set, labels);
        for (int[] cr : new int[][]{{c1, r1}, {c2, r2}}) {
            String w = cellShowsLabels(f, picture, labels, cr[0], cr[1]);
            if (w != null) {
                wrong.add(w);
            }
        }
        String press = gesture(f, cell(f, labels.size(), c1, r1), cell(f, labels.size(), c2, r2), 3);
        List<Residue> expected = span(labels, c1, c2);
        expected.addAll(span(labels, r1, r2));
        Set<Residue> sel = selected(f);
        same(wrong, "selected after the drag (press left " + press + ")", expected, sel);
        Set<Residue> outside = new LinkedHashSet<>(sel);
        outside.removeAll(set);
        if (!outside.isEmpty()) {
            wrong.add("selected outside the set: " + names(outside));
        }
        same(wrong, "rows and columns highlighted", sel, filteredHighlight(f));
        verdict(test, wrong);
    }

    /**
     * R48: one filtered cell clicked (Ctrl, no motion) selects the two residues its labels name, inside the set, and
     * the view keeps its rows.
     */
    private void filteredClick(String test, Fx f, List<Residue> set, int c, int r) throws Exception {
        filter(f, set);
        drawFiltered(f);
        List<Residue> labels = new ArrayList<>(f.plot.getFilteredResiduesFiltered(f.s));
        List<String> wrong = new ArrayList<>();
        same(wrong, "the filtered view's labels", set, labels);
        String press = gesture(f, cell(f, labels.size(), c, r), cell(f, labels.size(), c, r), 0);
        Set<Residue> sel = selected(f);
        same(wrong, "selected after the click on column " + name(labels.get(c)) + ", row " + name(labels.get(r))
                + " (press left " + press + ")", Arrays.asList(labels.get(c), labels.get(r)), sel);
        Set<Residue> outside = new LinkedHashSet<>(sel);
        outside.removeAll(set);
        if (!outside.isEmpty()) {
            wrong.add("selected outside the set: " + names(outside));
        }
        drawFiltered(f);
        same(wrong, "the filtered view's labels after the click", set, f.plot.getFilteredResiduesFiltered(f.s));
        same(wrong, "rows and columns highlighted", sel, filteredHighlight(f));
        verdict(test, wrong);
    }

    /**
     * I4: with the filter on, a second active selection (as the sequence view makes once the first is switched off and
     * on again) holding residues inside and outside the set: the inside ones are highlighted at their place, the
     * outside ones nothing.
     */
    private void filteredSequence(String test, Fx f, List<Residue> set, List<Residue> inside, List<Residue> outsideSet) throws Exception {
        filter(f, set);
        SelectionController sc = SelectionController.getDefault();
        GlobalSelection second = new GlobalSelection(sc.generateSelectionId(), "link second " + f.tag);
        for (Residue r : inside) {
            second.select(r);
        }
        for (Residue r : outsideSet) {
            second.select(r);
        }
        SwingUtilities.invokeAndWait(() -> sc.addSelection(second.getName(), second, true));
        List<String> wrong = new ArrayList<>();
        List<Residue> expected = new ArrayList<>(set);
        Set<Residue> h = filteredHighlight(f);
        same(wrong, "rows and columns highlighted (the set's own selection and the second one, whose outside residues "
                + names(outsideSet) + " highlight nothing)", expected, h);
        verdict(test, wrong);
    }

    /**
     * I5 as decided (R49): the set's own selection edited as a drag in the sequence view edits it; the filtered view
     * keeps the set it was made from. A residue added to the selection, outside the set, gets no row and lights up
     * nothing; a residue taken out of the selection keeps its row and column, not lit.
     */
    private void filteredEdit(String test, Fx f, List<Residue> set, List<Residue> added, List<Residue> removed) throws Exception {
        filter(f, set);
        sequenceSelect(added);
        sequenceInvert(removed);
        SwingUtilities.invokeAndWait(() -> {
        });
        List<Residue> edited = new ArrayList<>(set);
        edited.addAll(added);
        edited.removeAll(removed);
        List<Residue> lit = new ArrayList<>(set);
        lit.removeAll(removed);
        List<String> wrong = new ArrayList<>();
        same(wrong, "the set's own selection after the edit", edited, selected(f));
        drawFiltered(f);
        same(wrong, "the filtered view's labels after the edit (the set it was made from)", set,
                f.plot.getFilteredResiduesFiltered(f.s));
        same(wrong, "rows and columns highlighted after the edit (the set without the residues taken out; the added ones "
                + names(added) + " outside it light up nothing)", lit, filteredHighlight(f));
        verdict(test, wrong);
    }

    // ------------------------------------------------------------------ outp (one chain)

    /** outp's set: three stretches and a single residue. */
    private static List<Residue> outpSet(List<Residue> axis) {
        List<Residue> s = new ArrayList<>();
        s.addAll(axis.subList(20, 24));
        s.addAll(axis.subList(60, 64));
        s.addAll(axis.subList(150, 154));
        s.add(axis.get(200));
        return s;
    }

    @Test
    public void a01_outpFullClick() throws Exception {
        Fx f = outp();
        fullClick("outp full click (no motion)", f, 177, 66, 0);
    }

    @Test
    public void a02_outpFullClickTremor() throws Exception {
        Fx f = outp();
        fullClick("outp full click (one drag event at the same pixel)", f, 177, 66, 1);
    }

    @Test
    public void a03_outpFullDrag() throws Exception {
        Fx f = outp();
        fullDrag("outp full drag", f, 20, 150, 23, 153);
    }

    @Test
    public void a04_outpFullSequence() throws Exception {
        Fx f = outp();
        fullSequence("outp full sequence view", f, outpSet(fullAxis(f)));
    }

    @Test
    public void a05_outpFilteredDrag() throws Exception {
        Fx f = outp();
        List<Residue> set = outpSet(fullAxis(f));
        filteredDrag("outp filtered drag", f, set, 1, 5, 2, 6);
    }

    @Test
    public void a06_outpFilteredSequence() throws Exception {
        Fx f = outp();
        List<Residue> axis = fullAxis(f);
        List<Residue> set = outpSet(axis);
        filteredSequence("outp filtered sequence view", f, set, Arrays.asList(axis.get(61), axis.get(200)),
                Arrays.asList(axis.get(100)));
    }

    @Test
    public void a07_outpFilteredEdit() throws Exception {
        Fx f = outp();
        List<Residue> axis = fullAxis(f);
        filteredEdit("outp filtered set edited", f, outpSet(axis), Arrays.asList(axis.get(100), axis.get(101)),
                Arrays.asList(axis.get(200)));
    }

    // ------------------------------------------------------------------ 1BL8 (four chains)

    /** 1BL8's set: a stretch in A, B and C each and a single residue in D. */
    private static List<Residue> bl8Set(List<Residue> axis) {
        List<Integer> a = positions(axis, "A");
        List<Integer> b = positions(axis, "B");
        List<Integer> c = positions(axis, "C");
        List<Integer> d = positions(axis, "D");
        List<Residue> s = new ArrayList<>();
        for (int i = 10; i <= 12; i++) {
            s.add(axis.get(a.get(i)));
        }
        for (int i = 30; i <= 32; i++) {
            s.add(axis.get(b.get(i)));
        }
        for (int i = 50; i <= 52; i++) {
            s.add(axis.get(c.get(i)));
        }
        s.add(axis.get(d.get(70)));
        return s;
    }

    @Test
    public void b01_bl8FullClick() throws Exception {
        Fx f = bl8();
        List<Residue> axis = fullAxis(f);
        fullClick("1bl8 full click (no motion)", f, positions(axis, "C").get(0), positions(axis, "B").get(53), 0);
    }

    @Test
    public void b02_bl8FullClickTremor() throws Exception {
        Fx f = bl8();
        List<Residue> axis = fullAxis(f);
        fullClick("1bl8 full click (one drag event at the same pixel)", f, positions(axis, "C").get(0), positions(axis, "B").get(53), 1);
    }

    @Test
    public void b03_bl8FullDrag() throws Exception {
        Fx f = bl8();
        List<Residue> axis = fullAxis(f);
        fullDrag("1bl8 full drag", f, positions(axis, "C").get(20), positions(axis, "D").get(40),
                positions(axis, "C").get(23), positions(axis, "D").get(43));
    }

    @Test
    public void b04_bl8FullSequence() throws Exception {
        Fx f = bl8();
        fullSequence("1bl8 full sequence view", f, bl8Set(fullAxis(f)));
    }

    @Test
    public void b05_bl8FilteredDrag() throws Exception {
        Fx f = bl8();
        List<Residue> set = bl8Set(fullAxis(f));
        filteredDrag("1bl8 filtered drag", f, set, 3, 6, 4, 9);
    }

    @Test
    public void b06_bl8FilteredSequence() throws Exception {
        Fx f = bl8();
        List<Residue> axis = fullAxis(f);
        List<Residue> set = bl8Set(axis);
        filteredSequence("1bl8 filtered sequence view", f, set, Arrays.asList(set.get(4), set.get(9)),
                Arrays.asList(axis.get(positions(axis, "A").get(60))));
    }

    @Test
    public void b07_bl8FilteredEdit() throws Exception {
        Fx f = bl8();
        List<Residue> axis = fullAxis(f);
        List<Residue> set = bl8Set(axis);
        filteredEdit("1bl8 filtered set edited", f, set, Arrays.asList(axis.get(positions(axis, "B").get(60)),
                axis.get(positions(axis, "B").get(61))), Arrays.asList(set.get(set.size() - 1)));
    }

    /** I2 at the chains' ends: the first and last residue of each of the four chains. */
    @Test
    public void b08_bl8FullSequenceChainEnds() throws Exception {
        Fx f = bl8();
        List<Residue> axis = fullAxis(f);
        List<Residue> chosen = new ArrayList<>();
        for (String c : Arrays.asList("A", "B", "C", "D")) {
            List<Integer> p = positions(axis, c);
            chosen.add(axis.get(p.get(0)));
            chosen.add(axis.get(p.get(p.size() - 1)));
        }
        fullSequence("1bl8 full sequence view, chain ends", f, chosen);
    }

    /** R48: one filtered cell clicked, column in chain B and row in chain C of the set. */
    @Test
    public void b09_bl8FilteredClick() throws Exception {
        Fx f = bl8();
        List<Residue> set = bl8Set(fullAxis(f));
        filteredClick("1bl8 filtered click (no motion)", f, set, 3, 7);
    }

    /** The 3D view's way (Selector.selectElements): select on each active selection, then updateSelection. */
    @Test
    public void a08_outpFull3dView() throws Exception {
        Fx f = outp();
        List<Residue> axis = fullAxis(f);
        List<Residue> chosen = new ArrayList<>(axis.subList(300, 304));
        chosen.add(axis.get(350));
        SelectionController sc = SelectionController.getDefault();
        SwingUtilities.invokeAndWait(() -> {
            if (sc.getActiveSelections().isEmpty()) {
                sc.addSelection("Selection link");
            }
            for (GlobalSelection g : new ArrayList<>(sc.getActiveSelections())) {
                g.select(chosen);
                sc.updateSelection(g);
            }
        });
        List<String> wrong = new ArrayList<>();
        same(wrong, "selected by the 3D view's way", chosen, selected(f));
        Set<Residue>[] h = fullHighlight(f);
        same(wrong, "columns highlighted", chosen, h[0]);
        same(wrong, "rows highlighted", chosen, h[1]);
        verdict("outp full 3D view's way", wrong);
    }

    /** P7: a dragged selection standing while the filter is made from it and then reset. */
    @Test
    public void a09_outpStandingAcrossFilterAndReset() throws Exception {
        Fx f = outp();
        List<Residue> axis = fullAxis(f);
        gesture(f, cell(f, axis.size(), 40, 120), cell(f, axis.size(), 42, 122), 3);
        Set<Residue> sel = selected(f);
        List<String> wrong = new ArrayList<>();
        List<Residue> expected = span(axis, 40, 42);
        expected.addAll(span(axis, 120, 122));
        same(wrong, "selected by the drag", expected, sel);
        ChartStopTest.settle(NetworkFixture.nma.filterCorrelationChart(f.s));
        ChartStopTest.waitForCharts();
        if (!Boolean.TRUE.equals(NetworkFixture.nma.getIsCorrelationMatrixFilteredMapByStruct().get(f.s))) {
            wrong.add("the filter was not applied");
        } else {
            drawFiltered(f);
            same(wrong, "the filtered view's labels (the standing selection)", sel, f.plot.getFilteredResiduesFiltered(f.s));
            same(wrong, "highlighted in the filtered view", sel, filteredHighlight(f));
        }
        SwingUtilities.invokeAndWait(() -> NetworkFixture.nma.resetFilteredCorrelationChart(f.s, f.dataset));
        same(wrong, "selected after the reset", sel, selected(f));
        Set<Residue>[] h = fullHighlight(f);
        same(wrong, "columns highlighted after the reset", sel, h[0]);
        same(wrong, "rows highlighted after the reset", sel, h[1]);
        verdict("outp selection standing across the filter and its reset", wrong);
    }

    /** I2 at the one chain's ends: outp's first and last residue, and the cell they name dragged. */
    @Test
    public void a10_outpFullSequenceChainEnds() throws Exception {
        Fx f = outp();
        List<Residue> axis = fullAxis(f);
        fullSequence("outp full sequence view, the chain's ends", f, Arrays.asList(axis.get(0), axis.get(1),
                axis.get(axis.size() - 2), axis.get(axis.size() - 1)));
    }

    @Test
    public void a11_outpFullDragLastCell() throws Exception {
        Fx f = outp();
        List<Residue> axis = fullAxis(f);
        int n = axis.size();
        fullDrag("outp full drag on the last cell", f, n - 1, n - 1, n - 1, n - 1);
    }

    /**
     * R48: a click (Ctrl, no motion) outside the data area, on the column axis or on the legend's colour bar, selects
     * nothing, with no selection standing and with one standing, which it leaves as it was.
     */
    @Test
    public void a12_outpClickOutsideDataArea() throws Exception {
        Fx f = outp();
        List<Residue> axis = fullAxis(f);
        Rectangle2D da = f.plot.getDataArea();
        int xAxisY = (int) ((Double) field(f.plot, "lastXAxisY")).doubleValue();
        List<Point2D> outsidePoints = Arrays.asList(new Point2D.Double(da.getCenterX(), xAxisY),
                new Point2D.Double(da.getMaxX() + 20, da.getCenterY()));
        SelectionController sc = SelectionController.getDefault();
        List<String> wrong = new ArrayList<>();
        for (Point2D p : outsidePoints) {
            gesture(f, p, p, 0);
            same(wrong, "selected after a click at " + p + " with no selection standing",
                    Collections.<Residue>emptyList(), selected(f));
            if (!sc.getSelections().isEmpty()) {
                wrong.add("selections left after a click at " + p + ": " + sc.getSelections().size());
            }
        }
        List<Residue> standing = span(axis, 20, 23);
        sequenceSelect(standing);
        for (Point2D p : outsidePoints) {
            gesture(f, p, p, 0);
            same(wrong, "the standing selection after a click at " + p, standing, selected(f));
        }
        verdict("outp click outside the data area", wrong);
    }

    // ------------------------------------------------------------------ 1BL8, chain C alone and chains B and D, fresh

    private static Fx bl8onlyC;
    private static Fx bl8bd;

    @Test
    public void d01_bl8FreshChainCFullSequence() throws Exception {
        if (bl8onlyC == null) {
            Structure s = NetworkFixture.open(NetworkFixture.bl8(), "link_1bl8_onlyc", "C");
            OPENED.add(s);
            bl8onlyC = prepare("1bl8_onlyc", s, Collections.singletonList("C"));
        }
        reset(bl8onlyC);
        List<Residue> axis = fullAxis(bl8onlyC);
        List<Residue> chosen = new ArrayList<>(axis.subList(10, 13));
        chosen.addAll(axis.subList(50, 53));
        chosen.add(axis.get(0));
        chosen.add(axis.get(axis.size() - 1));
        fullSequence("1bl8 chain C alone (fresh) full sequence view", bl8onlyC, chosen);
    }

    @Test
    public void d02_bl8FreshChainsBDFullSequence() throws Exception {
        if (bl8bd == null) {
            Structure s = NetworkFixture.open(NetworkFixture.bl8(), "link_1bl8_bd", "B", "D");
            OPENED.add(s);
            bl8bd = prepare("1bl8_bd", s, Arrays.asList("B", "D"));
        }
        reset(bl8bd);
        List<Residue> axis = fullAxis(bl8bd);
        List<Residue> chosen = new ArrayList<>();
        for (String c : Arrays.asList("B", "D")) {
            List<Integer> p = positions(axis, c);
            chosen.add(axis.get(p.get(0)));
            chosen.addAll(Arrays.asList(axis.get(p.get(30)), axis.get(p.get(31))));
            chosen.add(axis.get(p.get(p.size() - 1)));
        }
        fullSequence("1bl8 chains B and D (fresh) full sequence view", bl8bd, chosen);
    }

    @Test
    public void d03_bl8FreshChainsBDFullDrag() throws Exception {
        if (bl8bd == null) {
            Structure s = NetworkFixture.open(NetworkFixture.bl8(), "link_1bl8_bd", "B", "D");
            OPENED.add(s);
            bl8bd = prepare("1bl8_bd", s, Arrays.asList("B", "D"));
        }
        reset(bl8bd);
        List<Residue> axis = fullAxis(bl8bd);
        List<Integer> d = positions(axis, "D");
        List<Integer> b = positions(axis, "B");
        fullDrag("1bl8 chains B and D (fresh) full drag", bl8bd, d.get(10), b.get(20), d.get(12), b.get(22));
    }

    // ------------------------------------------------------------------ 1BL8, chain C's modes imported after the four chains

    private static Fx bl8c;

    /**
     * 1BL8 computed for its four chains (modes and correlations), then modes computed for chain C imported onto it as
     * the NMA window's import button does (loadNormalModesAsync, no clearing before), then correlations for chain C.
     */
    private static Fx bl8c() throws Exception {
        if (bl8c == null) {
            Structure other = NetworkFixture.open(NetworkFixture.bl8(), "link_1bl8_c_modes", "C");
            File modesFile = new File(RoundTrip.folder("link/1bl8_c_modes"), "1bl8_c_nma.dat");
            try {
                NMAExport.exportNMAResult(NetworkFixture.modes(other), modesFile);
            } finally {
                NetworkFixture.close(other);
            }
            Structure s = NetworkFixture.open(NetworkFixture.bl8(), "link_1bl8c", "A", "B", "C", "D");
            OPENED.add(s);
            prepare("1bl8c_all", s, Arrays.asList("A", "B", "C", "D"));
            NMAResult[] loaded = new NMAResult[1];
            CountDownLatch done = new CountDownLatch(1);
            NetworkFixture.nma.loadNormalModesAsync(s, modesFile, r -> {
                loaded[0] = r;
                done.countDown();
            });
            assertTrue("the import of chain C's modes did not end", done.await(180, TimeUnit.SECONDS));
            assertTrue("the import gave no result", loaded[0] != null);
            NetworkFixture.latest().put(s, loaded[0]);
            bl8c = prepare("1bl8c", s, Collections.singletonList("C"), loaded[0]);
        }
        reset(bl8c);
        return bl8c;
    }

    /** After chain C's modes are imported onto 1BL8 computed for A to D: a drag selects and highlights chain C's cells. */
    @Test
    public void c01_bl8ChainCFullDrag() throws Exception {
        Fx f = bl8c();
        fullDrag("1bl8 chain C full drag", f, 20, 40, 23, 43);
    }

    /** The same fixture: residues selected in the sequence view are highlighted. */
    @Test
    public void c02_bl8ChainCFullSequence() throws Exception {
        Fx f = bl8c();
        List<Residue> axis = fullAxis(f);
        List<Residue> chosen = new ArrayList<>(axis.subList(10, 13));
        chosen.addAll(axis.subList(50, 53));
        chosen.add(axis.get(axis.size() - 1));
        fullSequence("1bl8 chain C full sequence view", f, chosen);
    }

    // ------------------------------------------------------------------ the correlation window's Reset button

    /** The correlation window, made as the application makes it, its queued updates run. */
    private static CorrelationTopComponent openWindow() throws Exception {
        AtomicReference<CorrelationTopComponent> w = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> w.set(new CorrelationTopComponent()));
        drainEdt();
        return w.get();
    }

    /** Takes the window's listeners off the controllers (closing it does not), so no later test meets it. */
    @SuppressWarnings("unchecked")
    private static void closeWindow(CorrelationTopComponent w) throws Exception {
        com.caversoft.structure.controller.StructureController st = org.openide.util.Lookup.getDefault()
                .lookup(com.caversoft.structure.controller.StructureController.class);
        SelectionController sc = SelectionController.getDefault();
        SwingUtilities.invokeAndWait(() -> {
            st.removeStructureListener(w);
            st.removeStructureActivityListener(w);
            NetworkFixture.nma.removeListener(w);
            sc.removeSelectionListener(w);
            sc.removeSelectionActivityListener(w);
            NetworkFixture.nma.setMatrixSelectionFilterJButtonState(false);
        });
        Field ml = com.caversoft.structure.controller.StructureController.class.getDeclaredField("structureModificationListeners");
        ml.setAccessible(true);
        ((List<Object>) ml.get(st)).remove(w);
    }

    private static void drainEdt() throws Exception {
        for (int i = 0; i < 5; i++) {
            SwingUtilities.invokeAndWait(() -> {
            });
        }
    }

    private static JButton button(CorrelationTopComponent w, String name) throws Exception {
        return (JButton) field(w, name);
    }

    private static boolean filtered(Fx f) {
        return Boolean.TRUE.equals(NetworkFixture.nma.getIsCorrelationMatrixFilteredMapByStruct().get(f.s));
    }

    /** Waits until the filter's state is the one named and every queued update has run (60 s at most). */
    private static void waitFiltered(Fx f, boolean on) throws Exception {
        long end = System.currentTimeMillis() + 60_000;
        while (filtered(f) != on && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        ChartStopTest.waitForCharts();
        drainEdt();
    }

    /** One active selection holding the set, then the window's filter button pressed, as a user does. */
    private static void filterByButton(Fx f, CorrelationTopComponent w, Collection<Residue> set, List<String> wrong) throws Exception {
        SelectionController sc = SelectionController.getDefault();
        GlobalSelection selection = new GlobalSelection(sc.generateSelectionId(), "link set " + f.tag);
        for (Residue x : set) {
            selection.select(x);
        }
        SwingUtilities.invokeAndWait(() -> sc.addSelection(selection.getName(), selection, true));
        drainEdt();
        JButton filterButton = button(w, "matrixSelectionFilterJButton");
        if (!filterButton.isEnabled()) {
            wrong.add("the filter button is greyed with the set's selection active");
            return;
        }
        SwingUtilities.invokeAndWait(filterButton::doClick);
        waitFiltered(f, true);
        if (!filtered(f)) {
            wrong.add("the filtered view does not show after the filter button");
        }
    }

    /**
     * Whether the Reset button is enabled while the filtered view shows, and whether pressing it brings the full view
     * back (every item shown, the filter off, the button greyed again).
     */
    private static void resetFollows(Fx f, CorrelationTopComponent w, String after, List<String> wrong) throws Exception {
        JButton reset = button(w, "resetJButton");
        if (!filtered(f)) {
            wrong.add("after " + after + ": the filtered view does not show");
            return;
        }
        if (!reset.isEnabled()) {
            wrong.add("after " + after + ": the Reset button is greyed while the filtered view shows");
            return;
        }
        SwingUtilities.invokeAndWait(reset::doClick);
        waitFiltered(f, false);
        int hidden = 0;
        for (CorrelationDataItem item : f.dataset.getDataItems()) {
            if (!item.isVisible()) {
                hidden++;
            }
        }
        if (filtered(f) || hidden > 0) {
            wrong.add("after " + after + " and Reset: the full view is not back (filtered " + filtered(f) + ", "
                    + hidden + " items hidden)");
        }
        if (reset.isEnabled()) {
            wrong.add("after " + after + " and Reset: the Reset button stays enabled with the full view");
        }
    }

    /** The filter made by the window's button. */
    @Test
    public void e01_outpResetAfterFilter() throws Exception {
        Fx f = outp();
        List<Residue> set = outpSet(fullAxis(f));
        CorrelationTopComponent w = openWindow();
        List<String> wrong = new ArrayList<>();
        try {
            filterByButton(f, w, set, wrong);
            resetFollows(f, w, "the filter made", wrong);
        } finally {
            closeWindow(w);
        }
        verdict("outp Reset after the filter made", wrong);
    }

    /** A click and a drag inside the filtered view. */
    @Test
    public void e02_outpResetAfterFilteredClickAndDrag() throws Exception {
        Fx f = outp();
        List<Residue> set = outpSet(fullAxis(f));
        CorrelationTopComponent w = openWindow();
        List<String> wrong = new ArrayList<>();
        try {
            filterByButton(f, w, set, wrong);
            drawFiltered(f);
            int n = set.size();
            gesture(f, cell(f, n, 1, 5), cell(f, n, 1, 5), 0);
            gesture(f, cell(f, n, 1, 5), cell(f, n, 2, 6), 3);
            drainEdt();
            resetFollows(f, w, "a click and a drag inside the filtered view", wrong);
        } finally {
            closeWindow(w);
        }
        verdict("outp Reset after a click and a drag in the filtered view", wrong);
    }

    /** A residue clicked in the sequence view (added to the set's selection). */
    @Test
    public void e03_outpResetAfterSequenceClick() throws Exception {
        Fx f = outp();
        List<Residue> axis = fullAxis(f);
        CorrelationTopComponent w = openWindow();
        List<String> wrong = new ArrayList<>();
        try {
            filterByButton(f, w, outpSet(axis), wrong);
            sequenceSelect(Collections.singletonList(axis.get(100)));
            drainEdt();
            resetFollows(f, w, "a residue clicked in the sequence view", wrong);
        } finally {
            closeWindow(w);
        }
        verdict("outp Reset after a residue clicked in the sequence view", wrong);
    }

    /** A second selection made active while the filter is on. */
    @Test
    public void e04_outpResetAfterSelectionMadeActive() throws Exception {
        Fx f = outp();
        List<Residue> axis = fullAxis(f);
        CorrelationTopComponent w = openWindow();
        List<String> wrong = new ArrayList<>();
        try {
            filterByButton(f, w, outpSet(axis), wrong);
            SelectionController sc = SelectionController.getDefault();
            GlobalSelection second = new GlobalSelection(sc.generateSelectionId(), "link second " + f.tag);
            second.select(axis.get(61));
            SwingUtilities.invokeAndWait(() -> sc.addSelection(second.getName(), second, true));
            drainEdt();
            resetFollows(f, w, "a second selection made active", wrong);
        } finally {
            closeWindow(w);
        }
        verdict("outp Reset after a selection made active", wrong);
    }

    // ------------------------------------------------------------------ the correlation window's buttons, the window shown

    /** What the window's controls should read with correlations computed and one active selection (no filter). */
    private static final String ALL_BUT_RESET = "sticks enabled, distance cutoff enabled, distance slider enabled, "
            + "matrix selection filter enabled, reset greyed";
    /** The same with the filtered view shown. */
    private static final String ALL = "sticks enabled, distance cutoff enabled, distance slider enabled, "
            + "matrix selection filter enabled, reset enabled";

    /** The correlation window made as the application makes it, found by its id and open, as the window system has it. */
    private static CorrelationTopComponent showWindow() throws Exception {
        CorrelationTopComponent w = openWindow();
        RoundTrip.WindowsOfATest.show(w, CorrelationTopComponent.UNIQUE_NAME);
        drainEdt();
        return w;
    }

    private static void hideWindow(CorrelationTopComponent w) throws Exception {
        RoundTrip.WindowsOfATest.show(null, null);
        closeWindow(w);
    }

    /** Every control of the window as a user sees it, enabled or greyed, read on the screen thread. */
    private static String buttons(CorrelationTopComponent w) throws Exception {
        AtomicReference<String> r = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                r.set("sticks " + on(field(w, "correlationSticksToggleButton"))
                        + ", distance cutoff " + on(field(w, "distanceCutoffJButton"))
                        + ", distance slider " + on(field(w, "distanceSelectionSlider"))
                        + ", matrix selection filter " + on(field(w, "matrixSelectionFilterJButton"))
                        + ", reset " + on(field(w, "resetJButton")));
            } catch (Exception e) {
                r.set("unreadable: " + e);
            }
        });
        return r.get();
    }

    private static String on(Object control) {
        return ((java.awt.Component) control).isEnabled() ? "enabled" : "greyed";
    }

    private static void expect(List<String> wrong, String when, String expected, String got) {
        System.out.println("LINKBUTTONS|" + when + "|" + got);
        if (!expected.equals(got)) {
            wrong.add(when + ": " + got + " (expected: " + expected + ")");
        }
    }

    /** Waits for what a press set going: the queued updates, a pool task's post (2 s), the charts, the queue again. */
    private static void settlePress() throws Exception {
        drainEdt();
        Thread.sleep(2000);
        ChartStopTest.waitForCharts();
        drainEdt();
    }

    /** The filter made by the window's button on the shown window: then every control as the user sees it. */
    @Test
    public void g01_outpButtonsAfterFilterPressWindowShown() throws Exception {
        Fx f = outp();
        List<Residue> set = outpSet(fullAxis(f));
        CorrelationTopComponent w = showWindow();
        List<String> wrong = new ArrayList<>();
        try {
            filterByButton(f, w, set, wrong);
            settlePress();
            expect(wrong, "g01 after the filter's press", ALL, buttons(w));
        } finally {
            hideWindow(w);
        }
        verdict("outp buttons after the filter's press, the window shown", wrong);
    }

    /** One active selection, then the window's sticks button pressed twice (on, then off): every control after each. */
    private static void sticksPressedTwice(String tag, boolean shownWindow) throws Exception {
        Fx f = outp();
        List<Residue> set = outpSet(fullAxis(f));
        CorrelationTopComponent w = shownWindow ? showWindow() : openWindow();
        List<String> wrong = new ArrayList<>();
        try {
            SelectionController sc = SelectionController.getDefault();
            GlobalSelection selection = new GlobalSelection(sc.generateSelectionId(), "link sticks " + f.tag);
            for (Residue x : set) {
                selection.select(x);
            }
            SwingUtilities.invokeAndWait(() -> sc.addSelection(selection.getName(), selection, true));
            settlePress();
            expect(wrong, tag + " before the sticks' press", ALL_BUT_RESET, buttons(w));
            javax.swing.AbstractButton sticks = (javax.swing.AbstractButton) field(w, "correlationSticksToggleButton");
            SwingUtilities.invokeAndWait(sticks::doClick);
            settlePress();
            expect(wrong, tag + " after the sticks' first press (" + (sticks.isSelected() ? "on" : "off") + ")", ALL_BUT_RESET, buttons(w));
            SwingUtilities.invokeAndWait(sticks::doClick);
            settlePress();
            expect(wrong, tag + " after the sticks' second press (" + (sticks.isSelected() ? "on" : "off") + ")", ALL_BUT_RESET, buttons(w));
        } finally {
            NetworkFixture.nma.setCorrelationToggleStateForAll(Collections.singleton(f.s), false);
            if (shownWindow) {
                hideWindow(w);
            } else {
                closeWindow(w);
            }
        }
        verdict("outp buttons after the sticks' presses, " + tag, wrong);
    }

    @Test
    public void g02_outpButtonsAfterSticksPressWindowShown() throws Exception {
        sticksPressedTwice("g02 the window shown", true);
    }

    @Test
    public void g03_outpButtonsAfterSticksPressWindowNotShown() throws Exception {
        sticksPressedTwice("g03 the window not shown", false);
    }

    /** One active selection, the structure made active again while the window is closed, then the window opened. */
    @Test
    public void g04_outpButtonsWhenTheWindowOpensAfterTheStructureIsMadeActive() throws Exception {
        Fx f = outp();
        List<Residue> set = outpSet(fullAxis(f));
        CorrelationTopComponent w = openWindow();
        List<String> wrong = new ArrayList<>();
        try {
            SelectionController sc = SelectionController.getDefault();
            GlobalSelection selection = new GlobalSelection(sc.generateSelectionId(), "link opened " + f.tag);
            for (Residue x : set) {
                selection.select(x);
            }
            SwingUtilities.invokeAndWait(() -> sc.addSelection(selection.getName(), selection, true));
            settlePress();
            SwingUtilities.invokeAndWait(() -> {
                RoundTrip.structures.clearActiveStructures();
                RoundTrip.structures.setActiveStructure(f.s);
            });
            settlePress();
            // the window opened as the window system opens a closed window: shown, then its componentOpened
            RoundTrip.WindowsOfATest.show(w, CorrelationTopComponent.UNIQUE_NAME);
            Method opened = org.openide.windows.TopComponent.class.getDeclaredMethod("componentOpened");
            opened.setAccessible(true);
            SwingUtilities.invokeAndWait(() -> {
                try {
                    opened.invoke(w);
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
            settlePress();
            expect(wrong, "g04 the window opened after the structure was made active", ALL_BUT_RESET, buttons(w));
        } finally {
            hideWindow(w);
        }
        verdict("outp buttons when the window opens after the structure is made active", wrong);
    }

    /** The correlations again, as prepare computes them, when a case lost them (the fixture then holds the new dataset). */
    private static void correlationsBack(Fx f) throws Exception {
        NMAController nma = NetworkFixture.nma;
        if (nma.hasCorrelationDataForCurrentNMA(f.s)) {
            return;
        }
        ChartStopTest.settle(nma.computeCorrelations(Collections.singleton(f.s), null));
        ChartStopTest.waitForCharts();
        f.dataset = nma.getPrecomputedCorrelationDatasetByStruct(f.result.getNMAs(), f.s, f.chains);
        nma.getDatasetCorrelationNMAResultMap().put(f.dataset, f.result);
        nma.setDataset(NMADataType.CORRELATION, f.dataset);
        f.plot.setDataset(f.dataset);
    }

    /** The filter made by the window's button, then the sticks pressed twice: every control after each, and the data kept. */
    @Test
    public void g05_outpButtonsAfterFilterThenSticksWindowShown() throws Exception {
        Fx f = outp();
        List<Residue> set = outpSet(fullAxis(f));
        CorrelationTopComponent w = showWindow();
        List<String> wrong = new ArrayList<>();
        String diskBefore = cz.caver.nma.util.CorrelationPathCache.getCachedPath(f.s, f.chains);
        try {
            filterByButton(f, w, set, wrong);
            settlePress();
            expect(wrong, "g05 after the filter's press", ALL, buttons(w));
            javax.swing.AbstractButton sticks = (javax.swing.AbstractButton) field(w, "correlationSticksToggleButton");
            for (int press = 1; press <= 2; press++) {
                SwingUtilities.invokeAndWait(sticks::doClick);
                settlePress();
                expect(wrong, "g05 after the sticks' press " + press + " (" + (sticks.isSelected() ? "on" : "off") + ")", ALL, buttons(w));
            }
            if (!NetworkFixture.nma.hasCorrelationDataForCurrentNMA(f.s)) {
                wrong.add("after the sticks' presses: the structure's correlations are gone");
            }
            String diskAfter = cz.caver.nma.util.CorrelationPathCache.getCachedPath(f.s, f.chains);
            System.out.println("LINKBUTTONS|g05 the disk cache's entry before " + diskBefore + ", after " + diskAfter);
            if (diskBefore != null && !diskBefore.equals(diskAfter)) {
                wrong.add("after the sticks' presses: the disk cache's entry changed from " + diskBefore + " to " + diskAfter);
            }
        } finally {
            NetworkFixture.nma.setCorrelationToggleStateForAll(Collections.singleton(f.s), false);
            hideWindow(w);
            correlationsBack(f);
        }
        verdict("outp buttons after the filter, then the sticks pressed twice, the window shown", wrong);
    }

    /**
     * A second outp with its modes and no correlations, one selection of its residues, then the window's sticks button
     * pressed: the controls while the correlations are computed, and when the computation has ended.
     */
    @Test
    @SuppressWarnings("unchecked")
    public void g06_outpButtonsWhileACorrelationIsComputed() throws Exception {
        outp();
        NMAController nma = NetworkFixture.nma;
        Structure s = NetworkFixture.open(NetworkFixture.outp(), "link_outp_computing");
        OPENED.add(s);
        NetworkFixture.modes(s);
        nma.setTempComputedForChainListByStruct(s, NetworkFixture.chosenChains(s));
        SelectionController sc = SelectionController.getDefault();
        sc.structureAdded(new com.caversoft.structure.controller.StructureEvent(CorrelationLinkedSelectionTest.class, s));
        Field rf = cz.caver.renderer.RenderManager.class.getDeclaredField("renderableStructures");
        rf.setAccessible(true);
        ((Map<Structure, cz.caver.renderer.renderable.RenderableStructure>) rf.get(org.openide.util.Lookup.getDefault()
                .lookup(cz.caver.renderer.RenderManager.class))).put(s, new cz.caver.renderer.renderable.RenderableStructure(s));
        SwingUtilities.invokeAndWait(() -> {
            RoundTrip.structures.clearActiveStructures();
            RoundTrip.structures.setActiveStructure(s);
        });
        CorrelationTopComponent w = showWindow();
        List<String> wrong = new ArrayList<>();
        try {
            GlobalSelection selection = new GlobalSelection(sc.generateSelectionId(), "link computing");
            for (Residue x : new ArrayList<>(s.getChain("A").getResidues()).subList(20, 28)) {
                selection.select(x);
            }
            SwingUtilities.invokeAndWait(() -> sc.addSelection(selection.getName(), selection, true));
            settlePress();
            String none = "sticks enabled, distance cutoff greyed, distance slider greyed, matrix selection filter greyed, reset greyed";
            expect(wrong, "g06 before the sticks' press (no correlation computed)", none, buttons(w));
            javax.swing.AbstractButton sticks = (javax.swing.AbstractButton) field(w, "correlationSticksToggleButton");
            SwingUtilities.invokeAndWait(sticks::doClick);
            drainEdt();
            boolean running = nma.isCorrelationComputationActive(s) || !nma.hasCorrelationDataForCurrentNMA(s);
            expect(wrong, "g06 while the correlation is computed (running " + running + ")",
                    "sticks greyed, distance cutoff greyed, distance slider greyed, matrix selection filter greyed, reset greyed", buttons(w));
            long end = System.currentTimeMillis() + 180_000;
            while ((nma.isCorrelationComputationActive(s) || !nma.hasCorrelationDataForCurrentNMA(s)) && System.currentTimeMillis() < end) {
                Thread.sleep(50);
            }
            settlePress();
            expect(wrong, "g06 after the computation ended", ALL_BUT_RESET, buttons(w));
        } finally {
            nma.setCorrelationToggleStateForAll(Collections.singleton(s), false);
            hideWindow(w);
        }
        verdict("outp buttons while a correlation is computed by the sticks button", wrong);
    }

    /** The filter made by the window's button, then Reset pressed, then the sticks pressed twice: as with no filter. */
    @Test
    public void g07_outpButtonsAfterFilterResetThenSticksWindowShown() throws Exception {
        Fx f = outp();
        List<Residue> set = outpSet(fullAxis(f));
        CorrelationTopComponent w = showWindow();
        List<String> wrong = new ArrayList<>();
        try {
            filterByButton(f, w, set, wrong);
            settlePress();
            SwingUtilities.invokeAndWait(button(w, "resetJButton")::doClick);
            waitFiltered(f, false);
            settlePress();
            expect(wrong, "g07 after Reset", ALL_BUT_RESET, buttons(w));
            javax.swing.AbstractButton sticks = (javax.swing.AbstractButton) field(w, "correlationSticksToggleButton");
            for (int press = 1; press <= 2; press++) {
                SwingUtilities.invokeAndWait(sticks::doClick);
                settlePress();
                expect(wrong, "g07 after the sticks' press " + press + " (" + (sticks.isSelected() ? "on" : "off") + ")", ALL_BUT_RESET, buttons(w));
            }
            if (!NetworkFixture.nma.hasCorrelationDataForCurrentNMA(f.s)) {
                wrong.add("after the sticks' presses: the structure's correlations are gone");
            }
        } finally {
            NetworkFixture.nma.setCorrelationToggleStateForAll(Collections.singleton(f.s), false);
            hideWindow(w);
            correlationsBack(f);
        }
        verdict("outp buttons after the filter, Reset, then the sticks pressed twice, the window shown", wrong);
    }

    /**
     * A cached dataset damaged, with no filter applied: some rows hidden, so it fits neither the full view (407 rows) nor
     * a filter (the flag is off). The sticks switched on by the window's button: it is still found and removed.
     */
    @Test
    public void g08_outpADamagedDatasetIsStillRemovedBySticksOn() throws Exception {
        Fx f = outp();
        List<Residue> axis = fullAxis(f);
        NMAController nma = NetworkFixture.nma;
        nma.setCorrelationToggleStateForAll(Collections.singleton(f.s), false);
        CorrelationTopComponent w = showWindow();
        List<String> wrong = new ArrayList<>();
        java.util.Set<Residue> hiddenRows = new java.util.HashSet<>(axis.subList(0, 10));
        try {
            for (CorrelationDataItem item : f.dataset.getDataItems()) {
                if (hiddenRows.contains(item.getRowResidue().getResidue())) {
                    item.setVisibility(false);
                }
            }
            int rows = f.dataset.getRowKeys().size();
            System.out.println("LINKBUTTONS|g08 the damaged dataset's rows " + rows + " of " + axis.size() + ", filtered " + filtered(f));
            if (rows == axis.size() || filtered(f)) {
                wrong.add("the dataset was not damaged as meant: rows " + rows + ", filtered " + filtered(f));
            }
            int from = RoundTrip.log.lines.size();
            javax.swing.AbstractButton sticks = (javax.swing.AbstractButton) field(w, "correlationSticksToggleButton");
            SwingUtilities.invokeAndWait(sticks::doClick);
            settlePress();
            int corruption = 0;
            for (String l : new ArrayList<>(RoundTrip.log.lines.subList(from, RoundTrip.log.lines.size()))) {
                corruption += l.contains("Cache corruption detected") ? 1 : 0;
            }
            boolean kept = nma.hasCorrelationDataForCurrentNMA(f.s);
            System.out.println("LINKBUTTONS|g08 after the sticks' press (" + (sticks.isSelected() ? "on" : "off") + "): lines 'Cache corruption detected' "
                    + corruption + ", correlations kept " + kept);
            if (kept || corruption == 0) {
                wrong.add("the damaged dataset was not removed: kept " + kept + ", corruption lines " + corruption);
            }
        } finally {
            for (CorrelationDataItem item : f.dataset.getDataItems()) {
                item.setVisibility(true);
            }
            nma.setCorrelationToggleStateForAll(Collections.singleton(f.s), false);
            hideWindow(w);
            correlationsBack(f);
        }
        verdict("outp a damaged dataset is still removed when the sticks are switched on", wrong);
    }

    // ------------------------------------------------------------------ the filtered view's axis labels

    /**
     * The filtered view's axis labels as drawFilteredAxisLabels draws them for the filter's set at the test's drawing
     * size: [0] the columns' (bottom), [1] the rows' (left), each in the set's order.
     */
    @SuppressWarnings("unchecked")
    private static List<String>[] filteredLabels(Fx f, List<Residue> set, List<String> wrong) throws Exception {
        filter(f, set);
        BufferedImage img = drawFiltered(f);
        List<Residue> shown = new ArrayList<>(f.plot.getFilteredResiduesFiltered(f.s));
        same(wrong, "the filtered view's residues", set, shown);
        Method draw = method("drawFilteredAxisLabels", java.awt.Graphics2D.class, Rectangle2D.class, List.class);
        List<RecordingGraphics2D.Drawn> drawn = new ArrayList<>();
        AtomicReference<Exception> failed = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            RecordingGraphics2D g = new RecordingGraphics2D(img.createGraphics(), drawn);
            try {
                draw.invoke(f.plot, g, f.plot.getDataArea(), shown);
            } catch (Exception e) {
                failed.set(e);
            }
            g.dispose();
        });
        if (failed.get() != null) {
            throw failed.get();
        }
        List<String> cols = new ArrayList<>();
        List<String> rows = new ArrayList<>();
        for (int i = 0; i < drawn.size(); i++) {
            (i < shown.size() ? cols : rows).add(drawn.get(i).text);
        }
        if (drawn.size() != 2 * shown.size()) {
            wrong.add("labels drawn: " + drawn.size() + " for " + shown.size() + " residues on each axis");
        }
        return new List[]{cols, rows};
    }

    private static void labelsAre(List<String> wrong, String what, List<String> expected, List<String>[] labels) {
        for (int a = 0; a < 2; a++) {
            if (!expected.equals(labels[a])) {
                wrong.add(what + ", " + (a == 0 ? "columns" : "rows") + ": expected " + expected + "|came " + labels[a]);
            }
            if (new LinkedHashSet<>(labels[a]).size() != labels[a].size()) {
                wrong.add(what + ", " + (a == 0 ? "columns" : "rows") + ": two labels are equal in " + labels[a]);
            }
        }
    }

    /**
     * R50: with chains A to D shown, each label names its chain as the residue's own identifier does (A:33), for the
     * set of stretches in A, B and C and a single residue in D, and for four residues of one number in four chains.
     */
    @Test
    public void f01_bl8FilteredLabelsNameChains() throws Exception {
        Fx f = bl8();
        List<Residue> axis = fullAxis(f);
        List<String> wrong = new ArrayList<>();
        List<Residue> set = bl8Set(axis);
        List<String> expected = new ArrayList<>();
        for (Residue r : set) {
            expected.add(r.getChainSequenceIdef());
        }
        labelsAre(wrong, "the set of stretches", expected, filteredLabels(f, set, wrong));
        reset(f);
        List<Residue> sameNumber = new ArrayList<>();
        for (String c : Arrays.asList("A", "B", "C", "D")) {
            for (int i : positions(axis, c)) {
                if (axis.get(i).getSequenceNumber() == 40) {
                    sameNumber.add(axis.get(i));
                }
            }
        }
        List<String> expectedSame = Arrays.asList("A:40", "B:40", "C:40", "D:40");
        labelsAre(wrong, "four residues numbered 40", expectedSame, filteredLabels(f, sameNumber, wrong));
        verdict("1bl8 filtered labels name their chains", wrong);
    }

    /** R50: with one chain shown, the labels stay the residues' numbers. */
    @Test
    public void f02_outpFilteredLabelsNumbers() throws Exception {
        Fx f = outp();
        List<Residue> set = outpSet(fullAxis(f));
        List<String> wrong = new ArrayList<>();
        List<String> expected = new ArrayList<>();
        for (Residue r : set) {
            expected.add(String.valueOf(r.getSequenceNumber()));
        }
        labelsAre(wrong, "outp's set", expected, filteredLabels(f, set, wrong));
        verdict("outp filtered labels are numbers", wrong);
    }

    // ------------------------------------------------------------------ the filter stays, one state (Pierre, 19 November)

    /** The controls with the filter applied and no, or two, active selections: Reset enabled, the selection tools greyed. */
    private static final String RESET_ONLY = "sticks enabled, distance cutoff greyed, distance slider greyed, "
            + "matrix selection filter greyed, reset enabled";

    /**
     * What the window shows for the structure, from the state it is drawn from: whether the filter is applied, the
     * filter's set, the rows of the dataset the window finds (as its buttons look it up) and whether that is still the
     * structure's own dataset (none and a new one both mean the correlations were dropped or computed again).
     */
    private static String shown(Fx f) {
        NMAController nma = NetworkFixture.nma;
        Collection<Residue> set = nma.getFilteredResiduesCorrMatrixByStructMap().get(f.s);
        CorrelationDataset ds = nma.getPrecomputedCorrelationDatasetByStruct(f.result.getNMAs(), f.s, f.chains);
        return "filtered " + filtered(f) + ", set " + (set == null ? 0 : set.size()) + ", rows "
                + (ds == null ? -1 : ds.getRowKeys().size()) + ", dataset kept " + (ds != null && ds == f.dataset);
    }

    private static void deactivateAll() throws Exception {
        SelectionController sc = SelectionController.getDefault();
        SwingUtilities.invokeAndWait(() -> {
            for (GlobalSelection g : new ArrayList<>(sc.getActiveSelections())) {
                sc.deactivateSelection(g);
            }
        });
    }

    /**
     * P1 (K2, K4): the filter applied by the window's button, its selection switched off, a new selection made in the
     * list (empty, as New... makes it) and active, then given residues, then a second one active: the filter stays,
     * with the set it was made from, and Reset stays enabled with no, one and two active selections.
     */
    @Test
    public void h01_outpFilterStaysWithANewSelection() throws Exception {
        Fx f = outp();
        List<Residue> axis = fullAxis(f);
        List<Residue> set = outpSet(axis);
        CorrelationTopComponent w = showWindow();
        List<String> wrong = new ArrayList<>();
        String kept = "filtered true, set " + set.size() + ", rows " + set.size() + ", dataset kept true";
        try {
            filterByButton(f, w, set, wrong);
            settlePress();
            expect(wrong, "h01 after the filter", kept, shown(f));
            deactivateAll();
            settlePress();
            expect(wrong, "h01 no active selection", kept, shown(f));
            expect(wrong, "h01 no active selection", RESET_ONLY, buttons(w));
            SelectionController sc = SelectionController.getDefault();
            GlobalSelection fresh = new GlobalSelection(sc.generateSelectionId(), "h01 new " + f.tag);
            SwingUtilities.invokeAndWait(() -> sc.addSelection(fresh.getName(), fresh, true));
            settlePress();
            expect(wrong, "h01 a new empty selection active", kept, shown(f));
            expect(wrong, "h01 a new empty selection active", ALL, buttons(w));
            SwingUtilities.invokeAndWait(() -> {
                fresh.select(axis.get(100));
                fresh.select(axis.get(101));
                sc.updateSelection(fresh);
            });
            settlePress();
            expect(wrong, "h01 the new selection given residues", kept, shown(f));
            expect(wrong, "h01 the new selection given residues", ALL, buttons(w));
            GlobalSelection second = new GlobalSelection(sc.generateSelectionId(), "h01 second " + f.tag);
            second.select(axis.get(120));
            SwingUtilities.invokeAndWait(() -> sc.addSelection(second.getName(), second, true));
            settlePress();
            expect(wrong, "h01 two active selections", kept, shown(f));
            expect(wrong, "h01 two active selections", RESET_ONLY, buttons(w));
            resetFollows(f, w, "a new, an edited and a second selection", wrong);
        } finally {
            hideWindow(w);
            correlationsBack(f);
        }
        verdict("outp: the filter stays with a new, an edited and a second selection", wrong);
    }

    /**
     * P4 (K1, K2, K3): filtered, a new selection with other residues made active, then the window's sticks pressed six
     * times: the filter keeps its set, the structure keeps its own dataset (nothing computed again) and the controls
     * stay as they were after each press.
     */
    @Test
    public void h03_outpSticksSixTimesFilteredWithANewSelection() throws Exception {
        Fx f = outp();
        List<Residue> axis = fullAxis(f);
        List<Residue> set = outpSet(axis);
        CorrelationTopComponent w = showWindow();
        List<String> wrong = new ArrayList<>();
        String kept = "filtered true, set " + set.size() + ", rows " + set.size() + ", dataset kept true";
        try {
            filterByButton(f, w, set, wrong);
            settlePress();
            deactivateAll();
            SelectionController sc = SelectionController.getDefault();
            GlobalSelection other = new GlobalSelection(sc.generateSelectionId(), "h03 other " + f.tag);
            for (int i = 100; i < 110; i++) {
                other.select(axis.get(i));
            }
            SwingUtilities.invokeAndWait(() -> sc.addSelection(other.getName(), other, true));
            settlePress();
            expect(wrong, "h03 a new selection active", kept, shown(f));
            javax.swing.AbstractButton sticks = (javax.swing.AbstractButton) field(w, "correlationSticksToggleButton");
            for (int press = 1; press <= 6; press++) {
                SwingUtilities.invokeAndWait(sticks::doClick);
                settlePress();
                expect(wrong, "h03 after the sticks' press " + press, kept, shown(f));
                expect(wrong, "h03 after the sticks' press " + press, ALL, buttons(w));
            }
        } finally {
            NetworkFixture.nma.setCorrelationToggleStateForAll(Collections.singleton(f.s), false);
            hideWindow(w);
            correlationsBack(f);
        }
        verdict("outp: six presses of the sticks, filtered, with a new selection", wrong);
    }

    /** The host's matrix selection key as a down mask, as SelectionGesture gives it: Option on macOS, Ctrl elsewhere. */
    private static int selectionDown() {
        return cz.caver.nma.gui.SelectionGesture.isMac() ? InputEvent.ALT_DOWN_MASK : InputEvent.CTRL_DOWN_MASK;
    }

    /**
     * K6: in the full view with one active selection, a drag with the host's selection key replaces that selection's
     * residues by the drag's; on macOS a drag and a click with Control select nothing and leave the selection as it was.
     */
    @Test
    public void k01_outpSelectionKeyOfTheHost() throws Exception {
        Fx f = outp();
        List<Residue> axis = fullAxis(f);
        List<String> wrong = new ArrayList<>();
        SelectionController sc = SelectionController.getDefault();
        GlobalSelection one = new GlobalSelection(sc.generateSelectionId(), "k01 " + f.tag);
        one.select(axis.get(5));
        SwingUtilities.invokeAndWait(() -> sc.addSelection(one.getName(), one, true));
        drainEdt();
        int n = axis.size();
        String press = gestureWith(f, cell(f, n, 30, 40), cell(f, n, 32, 42), 3, selectionDown());
        List<Residue> expected = span(axis, 30, 32);
        expected.addAll(span(axis, 40, 42));
        same(wrong, "selected after a drag with the host's key (press left " + press + ")", expected, selected(f));
        if (cz.caver.nma.gui.SelectionGesture.isMac()) {
            int selections = sc.getSelections().size();
            gestureWith(f, cell(f, n, 100, 110), cell(f, n, 104, 114), 3, InputEvent.CTRL_DOWN_MASK);
            same(wrong, "selected after a drag with Control on macOS (nothing changes)", expected, selected(f));
            gestureWith(f, cell(f, n, 200, 210), cell(f, n, 200, 210), 0, InputEvent.CTRL_DOWN_MASK);
            same(wrong, "selected after a click with Control on macOS (nothing changes)", expected, selected(f));
            if (sc.getSelections().size() != selections) {
                wrong.add("a Control gesture on macOS made a selection: " + sc.getSelections().size() + " instead of " + selections);
            }
        }
        verdict("outp: the matrix selects with the host's key, not with Control on macOS", wrong);
    }

    /** A chart menu that records being shown instead of showing (a test JVM has no screen for it). */
    private static final class RecordingMenu extends javax.swing.JPopupMenu {
        int shown;

        RecordingMenu() {
            addSeparator();
            add(new javax.swing.JMenuItem("Properties..."));
        }

        @Override
        public void show(java.awt.Component invoker, int x, int y) {
            shown++;
        }
    }

    /**
     * V3: the chart's own menu. A right click (the second button, the popup trigger) opens it; on macOS a Control click,
     * which the system delivers as the popup trigger, opens it too, as in the fluctuation chart, and selects nothing; a
     * click with the host's selection key selects and opens no menu.
     */
    @Test
    public void k02_outpChartMenuOnRightAndControlClick() throws Exception {
        Fx f = outp();
        List<Residue> axis = fullAxis(f);
        List<String> wrong = new ArrayList<>();
        SelectionController sc = SelectionController.getDefault();
        GlobalSelection one = new GlobalSelection(sc.generateSelectionId(), "k02 " + f.tag);
        one.select(axis.get(5));
        SwingUtilities.invokeAndWait(() -> sc.addSelection(one.getName(), one, true));
        drainEdt();
        int n = axis.size();
        CorrelationPanel p = f.panel;
        javax.swing.JPopupMenu own = p.getPopupMenu();
        RecordingMenu menu = new RecordingMenu();
        try {
            SwingUtilities.invokeAndWait(() -> p.setPopupMenu(menu));
            Point2D at = cell(f, n, 60, 70);
            int[][] presses = {
                {InputEvent.BUTTON3_DOWN_MASK, MouseEvent.BUTTON3, 1},
                {InputEvent.CTRL_DOWN_MASK | InputEvent.BUTTON3_DOWN_MASK, MouseEvent.BUTTON3, 1}};
            String[] names = {"a right click", "a Control click as macOS delivers it"};
            for (int k = 0; k < presses.length; k++) {
                if (k == 1 && !cz.caver.nma.gui.SelectionGesture.isMac()) {
                    continue;
                }
                int before = menu.shown;
                int[] e = presses[k];
                SwingUtilities.invokeAndWait(() -> {
                    long t = System.currentTimeMillis();
                    p.mousePressed(new MouseEvent(p, MouseEvent.MOUSE_PRESSED, t, e[0], (int) at.getX(), (int) at.getY(), 1, e[2] == 1, e[1]));
                    p.mouseReleased(new MouseEvent(p, MouseEvent.MOUSE_RELEASED, t + 60, e[0] & ~(InputEvent.BUTTON3_DOWN_MASK), (int) at.getX(), (int) at.getY(), 1, false, e[1]));
                });
                drainEdt();
                if (menu.shown != before + 1) {
                    wrong.add(names[k] + " opened the chart's menu " + (menu.shown - before) + " times, not once");
                }
                same(wrong, "selected after " + names[k] + " (nothing changes)", Collections.singletonList(axis.get(5)), selected(f));
            }
            int before = menu.shown;
            gestureWith(f, cell(f, n, 80, 90), cell(f, n, 80, 90), 0, selectionDown());
            if (menu.shown != before) {
                wrong.add("a click with the host's selection key opened the chart's menu");
            }
        } finally {
            SwingUtilities.invokeAndWait(() -> p.setPopupMenu(own));
        }
        verdict("outp: the chart's menu opens on a right click and, on macOS, on a Control click", wrong);
    }

    /**
     * K11, K12: outp and 1BL8 active, both with their correlations, outp's sticks on and 1BL8's off. A press of the
     * toolbar's Correlation Sticks (its state as its refresh sets it) shows the sticks for both and starts no task; the
     * next press switches both off; the next shows both again.
     */
    @Test
    public void k11_twoActiveOneShownPressShowsBoth() throws Exception {
        Fx a = outp();
        Fx b = bl8();
        NMAController nma = NetworkFixture.nma;
        Set<Structure> both = new HashSet<>(Arrays.asList(a.s, b.s));
        List<String> wrong = new ArrayList<>();
        cz.caver.nma.gui.StructureCorrelationSticksViewAction act
                = org.openide.util.SharedClassObject.findObject(cz.caver.nma.gui.StructureCorrelationSticksViewAction.class, true);
        try {
            SwingUtilities.invokeAndWait(() -> {
                RoundTrip.structures.clearActiveStructures();
                RoundTrip.structures.setActiveStructure(a.s);
                new cz.caver.nma.CorrelationSticksFlow(nma).apply(Collections.singleton(a.s), true, () -> {
                });
                new cz.caver.nma.CorrelationSticksFlow(nma).apply(Collections.singleton(b.s), false, () -> {
                });
                RoundTrip.structures.addActiveStructure(b.s);
            });
            settlePress();
            boolean[][] expected = {{true, true}, {false, false}, {true, true}};
            for (int press = 0; press < 3; press++) {
                SwingUtilities.invokeAndWait(() -> {
                    act.setBooleanState(nma.shouldCorrelationToggleShowOn(both));
                    act.actionPerformed(new java.awt.event.ActionEvent(act, java.awt.event.ActionEvent.ACTION_PERFORMED, "toolbar"));
                });
                settlePress();
                boolean computing = nma.isCorrelationComputationActive(a.s) || nma.isCorrelationComputationActive(b.s);
                String got = "outp " + nma.isCorrelationToggleOn(a.s) + ", 1BL8 " + nma.isCorrelationToggleOn(b.s) + ", computing " + computing;
                if (nma.isCorrelationToggleOn(a.s) != expected[press][0] || nma.isCorrelationToggleOn(b.s) != expected[press][1] || computing) {
                    wrong.add("after press " + (press + 1) + ": " + got + " (expected outp " + expected[press][0] + ", 1BL8 " + expected[press][1] + ", nothing computing)");
                }
            }
        } finally {
            SwingUtilities.invokeAndWait(() -> {
                nma.setCorrelationToggleStateForAll(both, false);
                RoundTrip.structures.clearActiveStructures();
            });
        }
        verdict("outp and 1BL8: a press with one of them shown shows both", wrong);
    }

    /**
     * K14: the three Correlation sticks controls are one state shown three times. outp alone active, its correlations
     * there, the correlation window shown: a press of the toolbar's action, and in the same pass of the screen thread
     * (before any repaint) the correlation window's toggle and the toolbar's own state already read what the controls
     * read; three times (on, off, on: the case leaves outp's correlations shown, as the cases after it need them).
     */
    @Test
    public void k14_outpThreeControlsInTheSamePass() throws Exception {
        Fx a = outp();
        NMAController nma = NetworkFixture.nma;
        List<String> wrong = new ArrayList<>();
        cz.caver.nma.gui.StructureCorrelationSticksViewAction act
                = org.openide.util.SharedClassObject.findObject(cz.caver.nma.gui.StructureCorrelationSticksViewAction.class, true);
        CorrelationTopComponent w = showWindow();
        try {
            SwingUtilities.invokeAndWait(() -> {
                RoundTrip.structures.clearActiveStructures();
                RoundTrip.structures.setActiveStructure(a.s);
                nma.setCorrelationToggleStateForAll(Collections.singleton(a.s), false);
            });
            settlePress();
            for (int press = 0; press < 3; press++) {
                int p = press;
                SwingUtilities.invokeAndWait(() -> {
                    try {
                        act.actionPerformed(new java.awt.event.ActionEvent(act, java.awt.event.ActionEvent.ACTION_PERFORMED, "toolbar"));
                        boolean rule = nma.shouldCorrelationToggleShowOn(Collections.singleton(a.s));
                        boolean window = ((javax.swing.AbstractButton) field(w, "correlationSticksToggleButton")).isSelected();
                        if (window != rule || act.getBooleanState() != rule) {
                            wrong.add("press " + (p + 1) + ", the same pass: the controls read " + rule + ", the correlation window "
                                    + window + ", the toolbar " + act.getBooleanState());
                        }
                    } catch (Exception e) {
                        wrong.add(e.toString());
                    }
                });
                settlePress();
            }
        } finally {
            SwingUtilities.invokeAndWait(() -> nma.setCorrelationToggleStateForAll(Collections.singleton(a.s), false));
            hideWindow(w);
        }
        verdict("outp: the three sticks controls change in the same pass of the screen thread", wrong);
    }

    /**
     * P5 (K2, K7): filtered, every selection switched off, a drag in the filtered matrix with the host's key: it makes a
     * new selection of the dragged residues, the filter stays with its set, and then four presses of the window's
     * sticks keep the structure's own correlations and every control as it was.
     */
    @Test
    public void h02_outpFilteredDragWithNoActiveSelectionThenSticks() throws Exception {
        Fx f = outp();
        List<Residue> axis = fullAxis(f);
        List<Residue> set = outpSet(axis);
        CorrelationTopComponent w = showWindow();
        List<String> wrong = new ArrayList<>();
        String kept = "filtered true, set " + set.size() + ", rows " + set.size() + ", dataset kept true";
        try {
            filterByButton(f, w, set, wrong);
            settlePress();
            deactivateAll();
            settlePress();
            drawFiltered(f);
            List<Residue> labels = new ArrayList<>(f.plot.getFilteredResiduesFiltered(f.s));
            int before = SelectionController.getDefault().getSelections().size();
            String press = gestureWith(f, cell(f, labels.size(), 1, 5), cell(f, labels.size(), 2, 6), 3, selectionDown());
            settlePress();
            List<Residue> expected = span(labels, 1, 2);
            expected.addAll(span(labels, 5, 6));
            same(wrong, "selected after the drag (press left " + press + ")", expected, selected(f));
            if (SelectionController.getDefault().getSelections().size() != before + 1) {
                wrong.add("the drag made " + (SelectionController.getDefault().getSelections().size() - before) + " selections, not one");
            }
            expect(wrong, "h02 after the drag", kept, shown(f));
            expect(wrong, "h02 after the drag", ALL, buttons(w));
            javax.swing.AbstractButton sticks = (javax.swing.AbstractButton) field(w, "correlationSticksToggleButton");
            for (int p = 1; p <= 4; p++) {
                SwingUtilities.invokeAndWait(sticks::doClick);
                settlePress();
                expect(wrong, "h02 after the sticks' press " + p, kept, shown(f));
                expect(wrong, "h02 after the sticks' press " + p, ALL, buttons(w));
            }
        } finally {
            NetworkFixture.nma.setCorrelationToggleStateForAll(Collections.singleton(f.s), false);
            hideWindow(w);
            correlationsBack(f);
        }
        verdict("outp: a filtered drag with no active selection, then four presses of the sticks", wrong);
    }

    /**
     * Jan's report (24 November 2026), the click form of h02: one click with the selection key on a cell of the filtered
     * matrix while no selection is active. K2: the matrix stays filtered (the flag, the set and the rows the text over
     * the matrix is drawn from), the click's new selection is the one active selection and holds the cell's two
     * residues, every control is on, and no correlation is computed.
     */
    @Test
    public void h07_outpFilteredClickWithNoActiveSelection() throws Exception {
        Fx f = outp();
        List<Residue> axis = fullAxis(f);
        List<Residue> set = outpSet(axis);
        CorrelationTopComponent w = showWindow();
        List<String> wrong = new ArrayList<>();
        String kept = "filtered true, set " + set.size() + ", rows " + set.size() + ", dataset kept true";
        try {
            filterByButton(f, w, set, wrong);
            settlePress();
            deactivateAll();
            settlePress();
            drawFiltered(f);
            List<Residue> labels = new ArrayList<>(f.plot.getFilteredResiduesFiltered(f.s));
            int before = SelectionController.getDefault().getSelections().size();
            String press = gestureWith(f, cell(f, labels.size(), 1, 5), cell(f, labels.size(), 1, 5), 0, selectionDown());
            settlePress();
            same(wrong, "selected after the click (press left " + press + ")", Arrays.asList(labels.get(1), labels.get(5)), selected(f));
            if (SelectionController.getDefault().getSelections().size() != before + 1
                    || SelectionController.getDefault().getActiveSelections().size() != 1) {
                wrong.add("after the click: " + (SelectionController.getDefault().getSelections().size() - before)
                        + " new selections, " + SelectionController.getDefault().getActiveSelections().size() + " active, not one and one");
            }
            expect(wrong, "h07 after the click", kept, shown(f));
            expect(wrong, "h07 after the click", ALL, buttons(w));
            if (NetworkFixture.nma.isCorrelationComputationActive(f.s)) {
                wrong.add("a correlation computation started after the click");
            }
            drawFiltered(f);
            same(wrong, "the filtered view's labels after the click", set, f.plot.getFilteredResiduesFiltered(f.s));
        } finally {
            NetworkFixture.nma.setCorrelationToggleStateForAll(Collections.singleton(f.s), false);
            hideWindow(w);
            correlationsBack(f);
        }
        verdict("outp: a filtered click with no active selection", wrong);
    }

    /**
     * P3 (K8): the filtered view keeps the keys it draws while its dataset and the filter's set are the same, so a
     * repaint for a selection does not scan every item again; a new filter (a new set) reads them again; the cells show
     * their labelled pairs either way.
     */
    @Test
    public void h04_outpFilteredRepaintKeepsItsKeys() throws Exception {
        Fx f = outp();
        List<Residue> axis = fullAxis(f);
        List<String> wrong = new ArrayList<>();
        filter(f, outpSet(axis));
        drawFiltered(f);
        Object rows = field(f.plot, "filteredRowKeys");
        BufferedImage second = drawFiltered(f);
        if (field(f.plot, "filteredRowKeys") != rows) {
            wrong.add("a second repaint with the same filter read the keys again");
        }
        List<Residue> labels = new ArrayList<>(f.plot.getFilteredResiduesFiltered(f.s));
        for (int[] cr : new int[][]{{0, 0}, {3, 7}, {12, 12}}) {
            String w = cellShowsLabels(f, second, labels, cr[0], cr[1]);
            if (w != null) {
                wrong.add("after the second repaint: " + w);
            }
        }
        reset(f);
        List<Residue> other = new ArrayList<>(axis.subList(100, 110));
        filter(f, other);
        BufferedImage third = drawFiltered(f);
        if (field(f.plot, "filteredRowKeys") == rows) {
            wrong.add("a new filter kept the keys of the one before");
        }
        labels = new ArrayList<>(f.plot.getFilteredResiduesFiltered(f.s));
        same(wrong, "the new filter's labels", other, labels);
        String w = cellShowsLabels(f, third, labels, 2, 5);
        if (w != null) {
            wrong.add("after the new filter: " + w);
        }
        verdict("outp: a filtered repaint keeps its keys, a new filter reads them again", wrong);
    }

    /**
     * P4 (K1, K2, K3): a filter of 281 residues pressed on the shown window. The filter is applied in slices on the
     * screen thread and the window refreshes its buttons between them: the structure keeps its own correlations (none
     * computed again), the filtered view holds the 281 residues and every control reads as it should.
     */
    @Test
    public void h05_outpLargeFilterKeepsTheCorrelations() throws Exception {
        Fx f = outp();
        List<Residue> axis = fullAxis(f);
        List<Residue> set = new ArrayList<>(axis.subList(10, 291));
        CorrelationTopComponent w = showWindow();
        List<String> wrong = new ArrayList<>();
        try {
            filterByButton(f, w, set, wrong);
            settlePress();
            expect(wrong, "h05 after the filter of " + set.size(), "filtered true, set " + set.size() + ", rows " + set.size()
                    + ", dataset kept true", shown(f));
            expect(wrong, "h05 after the filter of " + set.size(), ALL, buttons(w));
        } finally {
            hideWindow(w);
            correlationsBack(f);
        }
        verdict("outp: a filter of 281 residues keeps the correlations", wrong);
    }

    /**
     * P4 (K1, K2): the window's lookup of the correlations made while a filter of 281 residues is being applied in slices
     * on the screen thread (as the window's refresh after the filter's press lands in the application) still finds them:
     * the screen thread is held until the filter's application is queued, then the lookup is queued right behind it.
     */
    @Test
    public void h06_outpLookupBetweenTheFiltersSlicesKeepsTheCorrelations() throws Exception {
        Fx f = outp();
        List<Residue> axis = fullAxis(f);
        List<Residue> set = new ArrayList<>(axis.subList(10, 291));
        NMAController nma = NetworkFixture.nma;
        SelectionController sc = SelectionController.getDefault();
        GlobalSelection selection = new GlobalSelection(sc.generateSelectionId(), "h06 set " + f.tag);
        for (Residue x : set) {
            selection.select(x);
        }
        SwingUtilities.invokeAndWait(() -> sc.addSelection(selection.getName(), selection, true));
        drainEdt();
        java.util.concurrent.CountDownLatch hold = new java.util.concurrent.CountDownLatch(1);
        SwingUtilities.invokeLater(() -> {
            try {
                hold.await(60, java.util.concurrent.TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        AtomicReference<Boolean> between = new AtomicReference<>(Boolean.TRUE);
        java.util.concurrent.atomic.AtomicInteger probes = new java.util.concurrent.atomic.AtomicInteger();
        Runnable[] probe = new Runnable[1];
        // queued behind each slice until the filter is published (each slice queues the next one)
        probe[0] = () -> {
            if (!filtered(f) && probes.incrementAndGet() < 1000) {
                if (nma.hasCorrelationDataForCurrentNMA(f.s)) {
                    SwingUtilities.invokeLater(probe[0]);
                } else {
                    between.set(Boolean.FALSE);
                }
            }
        };
        try {
            net.tascalate.concurrent.Promise<Void> planned = nma.filterCorrelationChart(f.s);
            planned.get(60, java.util.concurrent.TimeUnit.SECONDS);
            SwingUtilities.invokeLater(probe[0]);
        } finally {
            hold.countDown();
        }
        waitFiltered(f, true);
        List<String> wrong = new ArrayList<>();
        if (!Boolean.TRUE.equals(between.get())) {
            wrong.add("a lookup between the filter's slices found no correlations (probe " + probes.get() + ")");
        }
        expect(wrong, "h06 after the filter of " + set.size(), "filtered true, set " + set.size() + ", rows " + set.size()
                + ", dataset kept true", shown(f));
        correlationsBack(f);
        verdict("outp: a lookup between the filter's slices keeps the correlations", wrong);
    }
}
