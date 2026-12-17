package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.nma.NMAController;
import cz.caver.nma.gui.NMATopComponent;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.gui.correlation.CorrelationTopComponent;
import cz.caver.nma.model.NMAResult;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;
import org.openide.windows.TopComponent;
import static org.junit.Assert.assertTrue;

/**
 * The correlation window shows a refusal of its matrix filter or of its distance cut-off in a label of its own, in its
 * control row after Reset, for 8 s, whether or not an NMA window is opened; a successful filter or cut-off hides it at
 * once and shows nothing there. Two copies of 1T3R's chain A, a and b, each with its own matrix: a selection of b's
 * residues is refused for a. The filter is asked for as the window's button asks for it, the cut-off pressed through the
 * window's own handler; the label's timer is fired by its own event, never waited for. Lines start with "REFUSAL|".
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class CorrelationRefusalLabelTest {

    private static final List<String> CHAINS = Collections.singletonList("A");
    private static final List<Structure> OPENED = new ArrayList<>();
    private static final List<GlobalSelection> MADE = new ArrayList<>();
    private static final String FILTER_NONE = "The active selection holds no residue of %s. Select residues of %s to filter its matrix.";
    private static final String CUTOFF_NONE = "The active selection holds no residue of %s. Select residues of %s to use the distance cut-off.";
    /** The cut-off's distance in the tests, in A (the slider runs from 1 to 10). */
    private static final int CUTOFF = 5;
    /** The name the window gives its refusal label. */
    private static final String LABEL = "refusalLabel";
    private static Structure a, b;
    private static CorrelationTopComponent window;
    private static int cutoffBefore;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        RoundTrip.clearSession();
        a = open("refusal_a");
        b = open("refusal_b");
        for (Structure s : new Structure[]{a, b}) {
            CorrelationDataset ds = NetworkFixture.correlations(NetworkFixture.latest().get(s), CHAINS);
            SwingUtilities.invokeAndWait(() -> nma().processComputationResult(ds, s, CHAINS));
        }
        // the selection controller and the renderer know both structures, as in the application
        SelectionController sc = SelectionController.getDefault();
        for (Structure s : OPENED) {
            if (sc.getStructureSelections(s) == null) {
                sc.structureAdded(new com.caversoft.structure.controller.StructureEvent(CorrelationRefusalLabelTest.class, s));
            }
            renderables().putIfAbsent(s, new cz.caver.renderer.renderable.RenderableStructure(s));
        }
        AtomicReference<CorrelationTopComponent> w = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> w.set(new CorrelationTopComponent()));
        window = w.get();
        cutoffBefore = nma().getCorrelationFilterDistanceSelectionSlider();
        nma().setCorrelationFilterDistanceSelectionSlider(CUTOFF);
        only(a);
        assertTrue("a's and b's correlations are cached", own(a) != null && own(b) != null && own(a) != own(b));
    }

    @AfterClass
    @SuppressWarnings("unchecked")
    public static void uninstall() throws Exception {
        try {
            if (window != null) {
                timerFired();
            }
            nma().setCorrelationFilterDistanceSelectionSlider(cutoffBefore);
            SelectionController sc = SelectionController.getDefault();
            for (Structure s : OPENED) {
                reset(s);
            }
            SwingUtilities.invokeAndWait(() -> {
                for (GlobalSelection g : MADE) {
                    sc.removeSelection(g);
                }
                RoundTrip.structures.clearActiveStructures();
            });
            drain();
            if (window != null) {
                com.caversoft.structure.controller.StructureController st = org.openide.util.Lookup.getDefault()
                        .lookup(com.caversoft.structure.controller.StructureController.class);
                SwingUtilities.invokeAndWait(() -> {
                    st.removeStructureListener(window);
                    st.removeStructureActivityListener(window);
                    nma().removeListener(window);
                    sc.removeSelectionListener(window);
                    sc.removeSelectionActivityListener(window);
                });
                Field ml = com.caversoft.structure.controller.StructureController.class.getDeclaredField("structureModificationListeners");
                ml.setAccessible(true);
                ((List<Object>) ml.get(st)).remove(window);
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

    private static boolean filtered(Structure s) {
        return Boolean.TRUE.equals(nma().getIsCorrelationMatrixFilteredMapByStruct().get(s));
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

    /** Amino-acid residues from..to-1 of the structure's chain A. */
    private static List<Residue> residues(Structure s, int from, int to) {
        return new ArrayList<>(chainA(s).getAminoAcidResidues().subList(from, to));
    }

    /** One selection holding these residues, made the only active one. */
    private static GlobalSelection selectOnly(String name, List<Residue> residues) throws Exception {
        SelectionController sc = SelectionController.getDefault();
        GlobalSelection g = new GlobalSelection(sc.generateSelectionId(), "refusal " + name);
        for (Residue r : residues) {
            g.select(r);
        }
        MADE.add(g);
        SwingUtilities.invokeAndWait(() -> {
            for (GlobalSelection x : new ArrayList<>(sc.getActiveSelections())) {
                sc.deactivateSelection(x);
            }
            sc.addSelection(g.getName(), g, true);
        });
        drain();
        return g;
    }

    /** The filter asked for as the window's button asks for it, and everything it posted run. */
    private static void pressFilter(Structure s) throws Exception {
        ChartStopTest.settle(nma().filterCorrelationChart(s));
        ChartStopTest.waitForCharts();
        drain();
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

    /** Every selection the controller holds, by identity. */
    private static Set<GlobalSelection> allSelections() {
        Set<GlobalSelection> set = Collections.newSetFromMap(new IdentityHashMap<>());
        set.addAll(SelectionController.getDefault().getSelections());
        return set;
    }

    /** The cut-off pressed as its button does: the window's own handler on the event thread, and everything it posted run. */
    private static List<GlobalSelection> pressCutoff() throws Exception {
        Set<GlobalSelection> before = allSelections();
        Method m = CorrelationTopComponent.class.getDeclaredMethod("distanceCutoffJButtonActionPerformed", java.awt.event.ActionEvent.class);
        m.setAccessible(true);
        AtomicReference<Throwable> failed = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                m.invoke(window, (Object) null);
            } catch (Throwable t) {
                failed.set(t);
            }
        });
        if (failed.get() != null) {
            throw new AssertionError("the cut-off's handler threw: " + failed.get(), failed.get());
        }
        drain();
        List<GlobalSelection> made = new ArrayList<>();
        for (GlobalSelection g : SelectionController.getDefault().getSelections()) {
            if (!before.contains(g)) {
                made.add(g);
            }
        }
        MADE.addAll(made);
        return made;
    }

    /** The feedback lines given so far with this text (the NMA window's label, or the log without it). */
    private static int feedback(String text) {
        String all = RoundTrip.linesWith("Filter feedback: " + text);
        return all.isEmpty() ? 0 : all.split("\n").length;
    }

    /** The window's refusal label, found by its name in the window's components; null when the window has none. */
    private static JLabel label() throws Exception {
        AtomicReference<JLabel> found = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> found.set(find(window)));
        return found.get();
    }

    private static JLabel find(Container c) {
        for (Component child : c.getComponents()) {
            if (child instanceof JLabel && LABEL.equals(child.getName())) {
                return (JLabel) child;
            }
            if (child instanceof Container) {
                JLabel inner = find((Container) child);
                if (inner != null) {
                    return inner;
                }
            }
        }
        return null;
    }

    /** Whether the component and every container above it up to the window are visible (the window is not on a screen here). */
    private static boolean shown(Component c) {
        for (Component x = c; x != null; x = x.getParent()) {
            if (!x.isVisible()) {
                return false;
            }
            if (x == window) {
                return true;
            }
        }
        return false;
    }

    /** What the label shows: its text when it is shown, "hidden" otherwise, "no label" when the window has none. */
    private static String showing() throws Exception {
        JLabel l = label();
        AtomicReference<String> s = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> s.set(l == null ? "no label" : shown(l) ? String.valueOf(l.getText()) : "hidden"));
        return s.get();
    }

    /** The label's timer, read from the window; null when the window has none. */
    private static Timer timer() throws Exception {
        try {
            Field f = CorrelationTopComponent.class.getDeclaredField("refusalTimer");
            f.setAccessible(true);
            return (Timer) f.get(window);
        } catch (NoSuchFieldException none) {
            return null;
        }
    }

    /** The label's timer fired by its own event (its listeners, on the event thread), as when its 8 s are up. */
    private static void timerFired() throws Exception {
        Timer t = timer();
        if (t == null) {
            return;
        }
        SwingUtilities.invokeAndWait(() -> {
            for (ActionListener l : t.getActionListeners()) {
                l.actionPerformed(new ActionEvent(t, ActionEvent.ACTION_PERFORMED, null));
            }
        });
        drain();
    }

    /** Whether an NMA window is opened (the refusal's other place). */
    private static boolean nmaWindowOpened() {
        for (TopComponent tc : TopComponent.getRegistry().getOpened()) {
            if (tc instanceof NMATopComponent) {
                return true;
            }
        }
        return false;
    }

    /** The label in the control row, right after Reset: the place the window gives it. */
    private static String place() throws Exception {
        JLabel l = label();
        AtomicReference<String> s = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            if (l == null) {
                s.set("no label");
                return;
            }
            Container row = l.getParent();
            int at = -1;
            for (int i = 0; i < row.getComponentCount(); i++) {
                if (row.getComponent(i) == l) {
                    at = i;
                }
            }
            Component before = at > 0 ? row.getComponent(at - 1) : null;
            s.set(before instanceof JButton ? "after " + ((JButton) before).getText() + ", last " + (at == row.getComponentCount() - 1) : "after " + before);
        });
        return s.get();
    }

    /** The refusal's text on the label, shown. */
    private static void expectShown(String step, String message, List<String> wrong) throws Exception {
        String now = showing();
        if (now.equals("no label") || now.equals("hidden") || !now.contains(message)) {
            wrong.add(step + ": the correlation window's label shows " + (now.length() > 140 ? now.substring(0, 140) : now) + ", not the refusal");
        }
    }

    private static void expectHidden(String step, List<String> wrong) throws Exception {
        String now = showing();
        if (!now.equals("hidden")) {
            wrong.add(step + ": the correlation window's label " + (now.equals("no label") ? "is missing" : "shows " + now));
        }
    }

    /** The container and everything in it laid out from the top, as the window system lays a shown window out. */
    private static void layOut(Container c) {
        c.doLayout();
        for (Component child : c.getComponents()) {
            if (child instanceof Container) {
                layOut((Container) child);
            }
        }
    }

    // ------------------------------------------------------------------ tests

    /**
     * D4a: a active, the only active selection holding b's residues, the matrix filter asked for: refused; the
     * correlation window's label shows the refusal's text, with no NMA window opened; the NMA window's way (here the
     * log) still gives it once.
     */
    @Test
    public void d4a_refusedFilterShowsInTheWindow() throws Exception {
        List<String> wrong = new ArrayList<>();
        timerFired();
        only(a);
        reset(a);
        String message = String.format(FILTER_NONE, a.getName(), a.getName());
        int before = feedback(message);
        selectOnly("d4a b only", residues(b, 10, 16));
        pressFilter(a);
        int given = feedback(message) - before;
        Timer t = timer();
        System.out.println("REFUSAL|d4a the filter refused: NMA window opened " + nmaWindowOpened() + ", the label "
                + showing() + ", its place " + place() + ", the timer " + (t == null ? "none" : t.getDelay() + " ms, running " + t.isRunning()
                + ", repeats " + t.isRepeats()) + ", a filtered " + filtered(a) + ", the log's feedback " + given);
        expectShown("d4a", message, wrong);
        if (!place().equals("after Reset, last true")) {
            wrong.add("d4a: the label's place is " + place() + ", not right after Reset");
        }
        if (filtered(a)) {
            wrong.add("d4a: a is filtered");
        }
        if (given != 1) {
            wrong.add("d4a: the refusal given " + given + " times in the log, the NMA window's place without it");
        }
        timerFired();
        assertTrue("a refused matrix filter shows in the correlation window: " + wrong, wrong.isEmpty());
    }

    /** D4b: the same with the distance cut-off: refused, nothing made, the label shows the cut-off's text. */
    @Test
    public void d4b_refusedCutoffShowsInTheWindow() throws Exception {
        List<String> wrong = new ArrayList<>();
        timerFired();
        only(a);
        reset(a);
        String message = String.format(CUTOFF_NONE, a.getName(), a.getName());
        int before = feedback(message);
        selectOnly("d4b b only", residues(b, 10, 16));
        List<GlobalSelection> made = pressCutoff();
        int given = feedback(message) - before;
        System.out.println("REFUSAL|d4b the cut-off refused: NMA window opened " + nmaWindowOpened() + ", the label " + showing()
                + ", made " + made.size() + ", the log's feedback " + given);
        expectShown("d4b", message, wrong);
        if (!made.isEmpty()) {
            wrong.add("d4b: the press made " + made.size() + " selection(s)");
        }
        if (given != 1) {
            wrong.add("d4b: the refusal given " + given + " times in the log");
        }
        timerFired();
        assertTrue("a refused cut-off shows in the correlation window: " + wrong, wrong.isEmpty());
    }

    /**
     * D4c: the label hides when its timer fires (8 s, once, started by the refusal); at once on a successful filter and
     * on a successful cut-off; and a successful press shows nothing there.
     */
    @Test
    public void d4c_hidesOnItsTimerAndOnSuccess() throws Exception {
        List<String> wrong = new ArrayList<>();
        timerFired();
        only(a);
        reset(a);
        String filterNone = String.format(FILTER_NONE, a.getName(), a.getName());
        String cutoffNone = String.format(CUTOFF_NONE, a.getName(), a.getName());

        // its timer
        selectOnly("d4c b only 1", residues(b, 10, 16));
        pressFilter(a);
        expectShown("d4c refused 1", filterNone, wrong);
        Timer t = timer();
        String timerState = t == null ? "none" : t.getDelay() + " ms, running " + t.isRunning() + ", repeats " + t.isRepeats();
        if (t == null || t.getDelay() != 8000 || !t.isRunning() || t.isRepeats()) {
            wrong.add("d4c: the label's timer is " + timerState + ", not 8000 ms, once, running");
        }
        timerFired();
        String afterTimer = showing();
        expectHidden("d4c after its timer", wrong);

        // a successful filter
        selectOnly("d4c b only 2", residues(b, 10, 16));
        pressFilter(a);
        expectShown("d4c refused 2", filterNone, wrong);
        selectOnly("d4c a own 1", residues(a, 10, 16));
        pressFilter(a);
        String afterFilter = showing();
        boolean filteredNow = filtered(a);
        expectHidden("d4c after a successful filter", wrong);
        if (!filteredNow) {
            wrong.add("d4c: the successful filter did not filter a");
        }
        reset(a);

        // a successful cut-off
        selectOnly("d4c b only 3", residues(b, 10, 16));
        pressCutoff();
        expectShown("d4c refused 3", cutoffNone, wrong);
        selectOnly("d4c a own 2", residues(a, 10, 16));
        List<GlobalSelection> made = pressCutoff();
        String afterCutoff = showing();
        expectHidden("d4c after a successful cut-off", wrong);
        if (made.size() != 1) {
            wrong.add("d4c: the successful cut-off made " + made.size() + " selection(s)");
        }

        // a successful press with nothing shown before
        selectOnly("d4c a own 3", residues(a, 20, 26));
        pressFilter(a);
        String quiet = showing();
        expectHidden("d4c a successful filter with nothing shown", wrong);
        reset(a);
        System.out.println("REFUSAL|d4c the timer " + timerState + "; after it fired: " + afterTimer + "; after a successful filter: "
                + afterFilter + " (a filtered " + filteredNow + "); after a successful cut-off: " + afterCutoff + " (made " + made.size()
                + "); a successful filter with nothing shown: " + quiet);
        timerFired();
        assertTrue("the label hides on its timer and on a success, and a success shows nothing: " + wrong, wrong.isEmpty());
    }

    /**
     * D4d: the window laid out at the width the application gives it in its default layout (448), a refusal shown: the
     * control row and the label stay inside the window. The row's minimum width is its widest child's, and the window's
     * layout gives the row at least that, so a label wider than the window would widen everything in it and cut the
     * refusal, Reset and the matrix's right side.
     */
    @Test
    public void d4d_refusalFitsTheWindow() throws Exception {
        List<String> wrong = new ArrayList<>();
        timerFired();
        only(a);
        reset(a);
        int width = 448;
        SwingUtilities.invokeAndWait(() -> {
            window.setSize(width, 700);
            layOut(window);
        });
        String message = String.format(FILTER_NONE, a.getName(), a.getName());
        selectOnly("d4d b only", residues(b, 10, 16));
        pressFilter(a);
        expectShown("d4d", message, wrong);
        JLabel l = label();
        AtomicReference<String> read = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            layOut(window);
            layOut(window);
            if (l == null) {
                read.set("no label");
                return;
            }
            Container row = l.getParent();
            int rowWidth = row.getWidth(), rowMin = row.getMinimumSize().width, labelRight = l.getX() + l.getWidth();
            read.set("window " + window.getWidth() + ", row " + rowWidth + " (its minimum " + rowMin + "), label " + l.getX() + ".." + labelRight
                    + " (preferred " + l.getPreferredSize().width + ")");
            if (rowWidth > window.getWidth() || rowMin > window.getWidth() || labelRight > rowWidth) {
                wrong.add("d4d: wider than the window: " + read.get());
            }
        });
        System.out.println("REFUSAL|d4d laid out at " + width + ": " + read.get());
        timerFired();
        SwingUtilities.invokeAndWait(() -> layOut(window));
        assertTrue("a shown refusal stays inside the window: " + wrong, wrong.isEmpty());
    }
}
