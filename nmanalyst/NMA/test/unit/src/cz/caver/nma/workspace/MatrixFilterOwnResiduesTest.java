package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.nma.NMAController;
import cz.caver.nma.gui.correlation.CorrelationDataItem;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.gui.correlation.CorrelationPanel;
import cz.caver.nma.gui.correlation.CorrelationPlot;
import cz.caver.nma.model.NMAResult;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import javax.swing.SwingUtilities;
import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;
import static org.junit.Assert.assertTrue;

/**
 * The matrix filter keeps only the active structure's own residues of the active selection, and refuses, with a
 * message, when none is left or when it would show no item; so the filtered view never draws a matrix under labels that
 * are not its own. Two copies of 1T3R's chain A, a and b: the same chain and residue numbers, and the same per-structure
 * residue ids, each with its own matrix. The filter is pressed as the window's button asks for it
 * (NMAController.filterCorrelationChart); a paint is the plot's own draw into a picture. Lines start with "OWNFILTER|".
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class MatrixFilterOwnResiduesTest {

    private static final List<String> CHAINS = Collections.singletonList("A");
    private static final List<Structure> OPENED = new ArrayList<>();
    private static final List<GlobalSelection> MADE = new ArrayList<>();
    private static final String NONE_OF_A = "The active selection holds no residue of %s. Select residues of %s to filter its matrix.";
    private static final String NOTHING_TO_SHOW = "No residues in the current selection match the correlation data.";
    private static Structure a, b;
    private static CorrelationPanel panel;
    private static CorrelationPlot plot;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        RoundTrip.clearSession();
        a = open("ownfilter_a");
        b = open("ownfilter_b");
        for (Structure s : new Structure[]{a, b}) {
            CorrelationDataset ds = NetworkFixture.correlations(NetworkFixture.latest().get(s), CHAINS);
            SwingUtilities.invokeAndWait(() -> nma().processComputationResult(ds, s, CHAINS));
        }
        // the selection controller and the renderer know both structures, as in the application
        SelectionController sc = SelectionController.getDefault();
        for (Structure s : OPENED) {
            if (sc.getStructureSelections(s) == null) {
                sc.structureAdded(new com.caversoft.structure.controller.StructureEvent(MatrixFilterOwnResiduesTest.class, s));
            }
            renderables().putIfAbsent(s, new cz.caver.renderer.renderable.RenderableStructure(s));
        }
        SwingUtilities.invokeAndWait(() -> panel = new CorrelationPanel());
        plot = panel.getPlotFromPanel();
        assertTrue("the panel has a correlation plot", plot != null);
        only(a);
        assertTrue("a's and b's correlations are cached", own(a) != null && own(b) != null && own(a) != own(b));
    }

    @AfterClass
    public static void uninstall() throws Exception {
        try {
            SelectionController sc = SelectionController.getDefault();
            SwingUtilities.invokeAndWait(() -> {
                for (GlobalSelection g : MADE) {
                    sc.removeSelection(g);
                }
                RoundTrip.structures.clearActiveStructures();
            });
            if (panel != null) {
                RoundTrip.structures.removeStructureActivityListener(panel);
                sc.removeSelectionListener(panel);
                sc.removeSelectionActivityListener(panel);
                sc.removeSelectionChangeListener(panel);
                nma().removeListener(panel);
                if (plot != null) {
                    nma().removeListener(plot);
                }
            }
            for (Structure s : OPENED) {
                nma().getIsCorrelationMatrixFilteredMapByStruct().remove(s);
                try {
                    nma().getFilteredResiduesCorrMatrixByStructMap().remove(s);
                } catch (UnsupportedOperationException view) {
                    // an unmodifiable view: the flag above is enough
                }
                renderables().remove(s);
                if (RoundTrip.structures.getStructures().contains(s)) {
                    NetworkFixture.close(s);
                }
            }
            nma().setDataset(cz.caver.nma.NMADataType.CORRELATION, null);
            RoundTrip.clearSession();
        } finally {
            NetworkFixture.uninstall();
        }
    }

    // ------------------------------------------------------------------ helpers

    private static NMAController nma() {
        return NetworkFixture.nma;
    }

    private static Structure open(String name) throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), name, "A");
        NetworkFixture.modes(s);
        OPENED.add(s);
        return s;
    }

    @SuppressWarnings("unchecked")
    private static Map<Structure, cz.caver.renderer.renderable.RenderableStructure> renderables() throws Exception {
        cz.caver.renderer.RenderManager rm = org.openide.util.Lookup.getDefault().lookup(cz.caver.renderer.RenderManager.class);
        Field rf = cz.caver.renderer.RenderManager.class.getDeclaredField("renderableStructures");
        rf.setAccessible(true);
        return (Map<Structure, cz.caver.renderer.renderable.RenderableStructure>) rf.get(rm);
    }

    /** The structure's own matrix: its cache's entry for its latest modes and its chains. */
    private static CorrelationDataset own(Structure s) throws Exception {
        NMAResult r = NetworkFixture.latest().get(s);
        return r == null ? null : nma().getPrecomputedCorrelationDatasetByStruct(r.getNMAs(), s, CHAINS);
    }

    /** The event queue run until what the steps posted has run. */
    private static void drain() throws Exception {
        for (int i = 0; i < 6; i++) {
            SwingUtilities.invokeAndWait(() -> {
            });
        }
    }

    /** The structure made the only active one, on the event thread, as the structure list does. */
    private static void only(Structure s) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            RoundTrip.structures.clearActiveStructures();
            RoundTrip.structures.addActiveStructure(s);
        });
        drain();
    }

    private static Chain chainA(Structure s) {
        for (Chain ch : s.getChains()) {
            if (ch.getIdentifier().equals("A")) {
                return ch;
            }
        }
        throw new IllegalStateException("no chain A in " + s.getName());
    }

    /** Amino-acid residues from..to-1 of the structure's chain A (the matrix's rows are its amino acids). */
    private static List<Residue> residues(Structure s, int from, int to) {
        return new ArrayList<>(chainA(s).getAminoAcidResidues().subList(from, to));
    }

    /** Three runs of the structure's residues (10..15, 40..43, 80..83): a HashSet does not keep them in order. */
    private static List<Residue> scattered(Structure s) {
        List<Residue> list = residues(s, 10, 16);
        list.addAll(residues(s, 40, 44));
        list.addAll(residues(s, 80, 84));
        return list;
    }

    /** One selection holding these residues (of any structures), made the only active one. */
    @SafeVarargs
    private static void selectOnly(String name, List<Residue>... parts) throws Exception {
        SelectionController sc = SelectionController.getDefault();
        GlobalSelection g = new GlobalSelection(sc.generateSelectionId(), "ownfilter " + name);
        for (List<Residue> part : parts) {
            for (Residue r : part) {
                g.select(r);
            }
        }
        MADE.add(g);
        SwingUtilities.invokeAndWait(() -> {
            for (GlobalSelection x : new ArrayList<>(sc.getActiveSelections())) {
                sc.deactivateSelection(x);
            }
            sc.addSelection(g.getName(), g, true);
        });
        drain();
    }

    /** The filter pressed for the structure, as the window's button asks for it, and everything it posted run. */
    private static void press(Structure s) throws Exception {
        ChartStopTest.settle(nma().filterCorrelationChart(s));
        ChartStopTest.waitForCharts();
        drain();
    }

    private static boolean filtered(Structure s) {
        return Boolean.TRUE.equals(nma().getIsCorrelationMatrixFilteredMapByStruct().get(s));
    }

    private static Set<Residue> filterSet(Structure s) {
        return nma().getFilteredResiduesCorrMatrixByStructMap().get(s);
    }

    private static long hidden(Structure s) throws Exception {
        return own(s).getDataItems().stream().filter(i -> !i.isVisible()).count();
    }

    private static List<CorrelationDataItem> visible(Structure s) throws Exception {
        return own(s).getDataItems().stream().filter(CorrelationDataItem::isVisible).collect(Collectors.toList());
    }

    /** The rows of the visible items, ascending from the bottom as the filtered view writes its axis labels. */
    private static List<Residue> rows(Structure s) throws Exception {
        LinkedHashSet<Residue> set = new LinkedHashSet<>();
        for (CorrelationDataItem i : visible(s)) {
            set.add(i.getRowResidue().getResidue());
        }
        List<Residue> list = new ArrayList<>(set);
        list.sort(Comparator.comparingDouble(r -> (double) r.resolveResidueSequenceChainNumber()));
        return list;
    }

    /** The filtered view's axis labels for the structure, read on the event thread as the view reads them. */
    private static List<Residue> labels(Structure s) throws Exception {
        AtomicReference<List<Residue>> read = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> read.set(new ArrayList<>(plot.getFilteredResiduesFiltered(s))));
        return read.get();
    }

    /**
     * A paint of the plot (its own draw, the visualization-api's recovery included) into a picture; answers the dataset
     * the filtered view's keys were read from, or null when the paint took the unfiltered route.
     */
    private static Object paint() throws Exception {
        Field keys = CorrelationPlot.class.getDeclaredField("filteredKeysDataset");
        keys.setAccessible(true);
        BufferedImage img = new BufferedImage(700, 600, BufferedImage.TYPE_INT_RGB);
        AtomicReference<Object> read = new AtomicReference<>();
        AtomicReference<Throwable> failed = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            Graphics2D g = img.createGraphics();
            try {
                keys.set(plot, null);
                plot.draw(g, new Rectangle2D.Double(0, 0, 700, 600), null, null, null);
                read.set(keys.get(plot));
            } catch (Throwable t) {
                failed.set(t);
            } finally {
                g.dispose();
            }
        });
        if (failed.get() != null) {
            throw new AssertionError("the plot drew: " + failed.get(), failed.get());
        }
        return read.get();
    }

    /** The feedback lines a filter press gave so far with this text (the NMA window's label, or the log without it). */
    private static int feedback(String text) {
        String all = RoundTrip.linesWith("Filter feedback: " + text);
        return all.isEmpty() ? 0 : all.split("\n").length;
    }

    private static String names(List<Residue> list) {
        if (list.isEmpty()) {
            return "[]";
        }
        Residue first = list.get(0), last = list.get(list.size() - 1);
        return list.size() + " (" + first.getStructure().getName() + "/" + first.getChain().getIdentifier() + ":" + first.getSequenceNumber()
                + " .. " + last.getStructure().getName() + "/" + last.getChain().getIdentifier() + ":" + last.getSequenceNumber() + ")";
    }

    /** The structure's filter taken off, as the window's Reset does, and its set forgotten. */
    private static void reset(Structure s) throws Exception {
        CorrelationDataset ds = own(s);
        if (ds != null && filtered(s)) {
            SwingUtilities.invokeAndWait(() -> nma().resetFilteredCorrelationChart(s, ds));
        }
        nma().getIsCorrelationMatrixFilteredMapByStruct().put(s, false);
        try {
            nma().getFilteredResiduesCorrMatrixByStructMap().remove(s);
        } catch (UnsupportedOperationException view) {
            // an unmodifiable view: the flag above is enough
        }
        drain();
    }

    /** The filtered view as a's own: exactly these residues kept, k x k visible, k labels on their rows, heading k. */
    private static void ownView(String step, List<Residue> expected, List<String> wrong) throws Exception {
        Set<Residue> set = filterSet(a);
        List<CorrelationDataItem> shown = visible(a);
        List<Residue> labels = labels(a);
        List<Residue> rows = rows(a);
        int k = expected.size();
        System.out.println("OWNFILTER|" + step + ": filtered " + filtered(a) + ", set " + (set == null ? "none" : names(new ArrayList<>(set)))
                + ", visible " + shown.size() + " of " + own(a).getDataItems().size() + ", labels " + names(labels)
                + ", rows " + names(rows) + ", heading " + (set == null ? "none" : set.size()));
        if (!filtered(a)) {
            wrong.add(step + ": a is not filtered");
        }
        if (set == null || !set.equals(new LinkedHashSet<>(expected))) {
            wrong.add(step + ": the filter set is " + (set == null ? "none" : names(new ArrayList<>(set))) + ", not a's " + names(expected));
        }
        if (shown.size() != k * k || shown.stream().anyMatch(i -> !expected.contains(i.getRowResidue().getResidue())
                || !expected.contains(i.getColumnResidue().getResidue()))) {
            wrong.add(step + ": " + shown.size() + " items visible, not the " + (k * k) + " of a's residues");
        }
        if (!labels.equals(rows) || labels.size() != k || labels.stream().anyMatch(r -> r.getStructure() != a)) {
            wrong.add(step + ": labels " + names(labels) + " do not sit on the rows " + names(rows));
        }
        Object drawn = paint();
        if (drawn != own(a)) {
            wrong.add(step + ": the paint did not draw a's filtered view");
        }
    }

    // ------------------------------------------------------------------ tests

    /**
     * F1: a active, the only active selection holding b's residues only, the filter pressed: refused, with the message;
     * a's filter flag stays false, no item of a's matrix hidden; a paint draws a's unfiltered view (no heading), every
     * item visible.
     */
    @Test
    public void f1_otherStructuresResiduesOnly() throws Exception {
        List<String> wrong = new ArrayList<>();
        only(a);
        reset(a);
        String message = String.format(NONE_OF_A, a.getName(), a.getName());
        int before = feedback(message);
        selectOnly("f1 b only", residues(b, 10, 16));
        press(a);
        long hiddenAfterPress = hidden(a);
        Object drawn = paint();
        long hiddenAfterPaint = hidden(a);
        int given = feedback(message) - before;
        System.out.println("OWNFILTER|f1 b's residues only: filtered " + filtered(a) + ", hidden after the press " + hiddenAfterPress
                + ", after a paint " + hiddenAfterPaint + ", paint route " + (drawn == null ? "unfiltered" : "filtered")
                + ", the refusal's message " + given);
        if (filtered(a)) {
            wrong.add("a's filter flag set");
        }
        if (hiddenAfterPress != 0) {
            wrong.add(hiddenAfterPress + " of a's items hidden by the press");
        }
        if (drawn != null) {
            wrong.add("the paint took the filtered route (a heading over a's whole matrix)");
        }
        if (hiddenAfterPaint != 0) {
            wrong.add(hiddenAfterPaint + " of a's items hidden after a paint");
        }
        if (given != 1) {
            wrong.add("the refusal's message given " + given + " times: " + message);
        }
        reset(a);
        assertTrue("another structure's residues never filter a: " + wrong, wrong.isEmpty());
    }

    /**
     * F1, the filter's other refusal (A3): a's own residue that has no row in a's matrix (a residue of chain A that is not
     * an amino acid): refused with today's text for nothing to show, so the filter never hides every item.
     */
    @Test
    public void f1b_ownResidueWithNoRow() throws Exception {
        List<Residue> other = chainA(a).getResidues().stream().filter(r -> !r.isAminoAcid()).limit(1).collect(Collectors.toList());
        System.out.println("OWNFILTER|f1b a's chain A residues that are not amino acids: " + (other.isEmpty() ? "none: skipped"
                : other.get(0).getIdentifier() + " " + other.get(0).getSequenceNumber()));
        Assume.assumeTrue("1T3R's chain A has a residue that is not an amino acid", !other.isEmpty());
        List<String> wrong = new ArrayList<>();
        only(a);
        reset(a);
        int before = feedback(NOTHING_TO_SHOW);
        selectOnly("f1b no row", other);
        press(a);
        long hiddenAfterPress = hidden(a);
        Object drawn = paint();
        int given = feedback(NOTHING_TO_SHOW) - before;
        System.out.println("OWNFILTER|f1b: filtered " + filtered(a) + ", hidden after the press " + hiddenAfterPress
                + ", paint route " + (drawn == null ? "unfiltered" : "filtered") + ", the refusal's message " + given);
        if (filtered(a) || hiddenAfterPress != 0 || drawn != null) {
            wrong.add("a filter that shows nothing was applied: filtered " + filtered(a) + ", hidden " + hiddenAfterPress);
        }
        if (given != 1) {
            wrong.add("the refusal's message given " + given + " times: " + NOTHING_TO_SHOW);
        }
        reset(a);
        assertTrue("a filter never hides every item: " + wrong, wrong.isEmpty());
    }

    /**
     * F2: the only active selection holding k of a's residues in three runs and some of b's (b's overlapping a's
     * positions, so the same ids): exactly a's k residues kept, k x k visible, k labels each on its own row, heading k.
     */
    @Test
    public void f2_mixedSelectionKeepsOnlyAsOwn() throws Exception {
        List<String> wrong = new ArrayList<>();
        only(a);
        reset(a);
        List<Residue> mine = scattered(a);
        List<Residue> theirs = residues(b, 13, 25);
        theirs.addAll(residues(b, 42, 50));
        selectOnly("f2 mixed", mine, theirs);
        press(a);
        ownView("f2 mixed", mine, wrong);
        reset(a);
        assertTrue("a mixed selection filters a by a's own residues: " + wrong, wrong.isEmpty());
    }

    /** F3: a's own selection in three runs: k x k, labels on their rows in order (as before this class's change). */
    @Test
    public void f3_ownSelection() throws Exception {
        List<String> wrong = new ArrayList<>();
        only(a);
        reset(a);
        List<Residue> mine = scattered(a);
        selectOnly("f3 own", mine);
        press(a);
        ownView("f3 own", mine, wrong);
        reset(a);
        assertTrue("a's own selection filters a: " + wrong, wrong.isEmpty());
    }

    /**
     * F4: a filtered on its own selection; then the only active selection changed to b's residues and the filter pressed
     * again: refused, with the message; a's filtered view stays as it was (its set, its visible items), as today's
     * refusals leave it.
     */
    @Test
    public void f4_refusalKeepsTheFilteredView() throws Exception {
        List<String> wrong = new ArrayList<>();
        only(a);
        reset(a);
        List<Residue> mine = scattered(a);
        selectOnly("f4 own", mine);
        press(a);
        ownView("f4 a filtered", mine, wrong);
        Set<Residue> setBefore = filterSet(a);
        List<CorrelationDataItem> shownBefore = visible(a);
        String message = String.format(NONE_OF_A, a.getName(), a.getName());
        int before = feedback(message);
        selectOnly("f4 b only", residues(b, 20, 30));
        press(a);
        int given = feedback(message) - before;
        System.out.println("OWNFILTER|f4 pressed again on b's residues: the set kept " + (filterSet(a) == setBefore)
                + ", visible " + visible(a).size() + " (before " + shownBefore.size() + "), the refusal's message " + given);
        if (filterSet(a) != setBefore || !visible(a).equals(shownBefore) || !filtered(a)) {
            wrong.add("the earlier filtered view changed: set kept " + (filterSet(a) == setBefore) + ", visible " + visible(a).size()
                    + " (before " + shownBefore.size() + "), filtered " + filtered(a));
        }
        if (given != 1) {
            wrong.add("the refusal's message given " + given + " times: " + message);
        }
        ownView("f4 after the refusal", mine, wrong);
        reset(a);
        assertTrue("a refused press leaves a's filtered view as it was: " + wrong, wrong.isEmpty());
    }

    /** The classes's structures are distinct copies: b's residues at a's positions are other objects with a's ids. */
    @Test
    public void f0_fixture() throws Exception {
        List<Residue> ra = residues(a, 10, 16), rb = residues(b, 10, 16);
        boolean sameIds = true, distinct = true;
        for (int i = 0; i < ra.size(); i++) {
            sameIds &= ra.get(i).getId() == rb.get(i).getId();
            distinct &= !ra.get(i).equals(rb.get(i));
        }
        System.out.println("OWNFILTER|f0 a's and b's residues 10..15: the same ids " + sameIds + ", distinct objects " + distinct
                + "; " + Arrays.asList(ra.get(0).getSequenceNumber(), rb.get(0).getSequenceNumber()));
        assertTrue("a and b are copies with the same residue ids and distinct residues", sameIds && distinct);
    }
}
