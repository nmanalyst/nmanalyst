package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.computation.SafePoints;
import cz.caver.nma.gui.SelectionGesture;
import cz.caver.nma.gui.correlation.CorrelationDataItem;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.gui.correlation.CorrelationPanel;
import cz.caver.nma.gui.correlation.CorrelationPlot;
import cz.caver.nma.model.NMAResult;
import cz.caver.visualization.IDataType;
import cz.caver.visualization.controllers.VisualizationEventListener;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.DefaultDataset;
import cz.caver.visualization.dataset.IDataset;
import java.awt.Graphics2D;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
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
 * What the Correlation window shows, filtered or not, is always the active structure's own correlations, whatever the
 * order of publishes, computations and changes of the active structure, and from whatever thread they come. Five
 * copies of 1T3R's chain A with their modes: a and b with their correlations published, c, d and e with none. The
 * window is a CorrelationPanel registered as the application registers it; "shown" is the controller's correlation
 * slot (which the panel's plot follows), and the filtered view is drawn off screen and read back as the dataset its
 * keys came from. Lines start with "SHOWN|".
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class ShownCorrelationFollowsActiveTest {

    private static final List<String> CHAINS = Collections.singletonList("A");
    private static final List<Structure> OPENED = new ArrayList<>();
    private static final List<GlobalSelection> MADE = new ArrayList<>();
    /** The thread of every replace of the correlation slot: "edt" or the other thread's name. */
    private static final List<String> SETTERS = new CopyOnWriteArrayList<>();
    private static Structure a, b, c, d, e;
    private static CorrelationPanel panel;
    private static CorrelationPlot plot;

    private static final VisualizationEventListener RECORDER = new VisualizationEventListener() {
        @Override
        public IDataType getDataType() {
            return NMADataType.CORRELATION;
        }

        @Override
        public void onDatasetReplaced(IDataType type, IDataset<? extends IDataItem_OLD> dataset) {
            SETTERS.add(SwingUtilities.isEventDispatchThread() ? "edt" : Thread.currentThread().getName());
        }
    };

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        RoundTrip.clearSession();
        a = open("shown_a");
        b = open("shown_b");
        c = open("shown_c");
        d = open("shown_d");
        e = open("shown_e");
        for (Structure s : new Structure[]{a, b}) {
            CorrelationDataset ds = NetworkFixture.correlations(NetworkFixture.latest().get(s), CHAINS);
            SwingUtilities.invokeAndWait(() -> nma().processComputationResult(ds, s, CHAINS));
        }
        // the selection controller and the renderer know every open structure, as in the application
        SelectionController sc = SelectionController.getDefault();
        for (Structure s : OPENED) {
            if (sc.getStructureSelections(s) == null) {
                sc.structureAdded(new com.caversoft.structure.controller.StructureEvent(ShownCorrelationFollowsActiveTest.class, s));
            }
            renderables().putIfAbsent(s, new cz.caver.renderer.renderable.RenderableStructure(s));
        }
        SwingUtilities.invokeAndWait(() -> panel = new CorrelationPanel());
        plot = panel.getPlotFromPanel();
        assertTrue("the panel has a correlation plot", plot != null);
        nma().registerListener(RECORDER);
        drain();
        assertTrue("a's and b's correlations are cached", own(a) != null && own(b) != null && own(a) != own(b));
    }

    @AfterClass
    public static void uninstall() throws Exception {
        try {
            SafePoints.clear();
            nma().removeListener(RECORDER);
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
            nma().setDataset(NMADataType.CORRELATION, null);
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

    /** The structure's own matrix: its cache's entry for its latest modes and its chains (what the full view draws). */
    private static CorrelationDataset own(Structure s) throws Exception {
        NMAResult r = NetworkFixture.latest().get(s);
        return r == null ? null : nma().getPrecomputedCorrelationDatasetByStruct(r.getNMAs(), s, CHAINS);
    }

    private static CorrelationDataset shown() {
        return nma().getDataset(NMADataType.CORRELATION);
    }

    /** Whose a dataset is: the structure of its first item, "none" for no dataset. */
    private static String whose(Object dataset) {
        if (dataset == null) {
            return "none";
        }
        CorrelationDataset ds = (CorrelationDataset) dataset;
        if (ds.getDataItems().isEmpty()) {
            return "empty";
        }
        CorrelationDataItem item = ds.getDataItems().get(0);
        return item.getRowResidue().getResidue().getStructure().getName();
    }

    /** The event queue run until what the steps posted has run. */
    private static void drain() throws Exception {
        for (int i = 0; i < 6; i++) {
            SwingUtilities.invokeAndWait(() -> {
            });
        }
    }

    /** The given structures made the only active ones, on the event thread, as the structure list does. */
    private static void only(Structure... active) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            RoundTrip.structures.clearActiveStructures();
            for (Structure s : active) {
                RoundTrip.structures.addActiveStructure(s);
            }
        });
        drain();
    }

    /** The structure made the only active one by the structure list's set gesture (the others deactivated first). */
    private static void set(Structure s) throws Exception {
        SwingUtilities.invokeAndWait(() -> RoundTrip.structures.setActiveStructure(s));
        drain();
    }

    /** The other structure made the active one by the structure list's add, then remove (one active at each end). */
    private static void swap(Structure from, Structure to) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            RoundTrip.structures.addActiveStructure(to);
            RoundTrip.structures.removeActiveStructure(from);
        });
        drain();
    }

    /** A structure's correlations published, as a computation's end and a load publish them (on the event thread). */
    private static void publish(Structure s, CorrelationDataset ds) throws Exception {
        SwingUtilities.invokeAndWait(() -> nma().processComputationResult(ds, s, CHAINS));
        drain();
    }

    private static List<Residue> residues(Structure s, int from, int to) {
        for (Chain ch : s.getChains()) {
            if (ch.getIdentifier().equals("A")) {
                return new ArrayList<>(ch.getAminoAcidResidues().subList(from, to));
            }
        }
        throw new IllegalStateException("no chain A in " + s.getName());
    }

    /** The structure's matrix filtered by one active selection of its residues, as the window's button does. */
    private static void filter(Structure s, int from, int to) throws Exception {
        SelectionController sc = SelectionController.getDefault();
        GlobalSelection g = new GlobalSelection(sc.generateSelectionId(), "shown " + s.getName() + " " + from);
        for (Residue r : residues(s, from, to)) {
            g.select(r);
        }
        MADE.add(g);
        SwingUtilities.invokeAndWait(() -> {
            for (GlobalSelection x : new ArrayList<>(sc.getActiveSelections())) {
                sc.deactivateSelection(x);
            }
            sc.addSelection(g.getName(), g, true);
        });
        ChartStopTest.settle(nma().filterCorrelationChart(s));
        ChartStopTest.waitForCharts();
        drain();
        assertTrue(s.getName() + " is filtered", Boolean.TRUE.equals(nma().getIsCorrelationMatrixFilteredMapByStruct().get(s)));
    }

    /** The structure's filter taken off, as the window's Reset does. */
    private static void unfilter(Structure s) throws Exception {
        CorrelationDataset ds = own(s);
        if (ds != null && Boolean.TRUE.equals(nma().getIsCorrelationMatrixFilteredMapByStruct().get(s))) {
            SwingUtilities.invokeAndWait(() -> nma().resetFilteredCorrelationChart(s, ds));
        }
        nma().getIsCorrelationMatrixFilteredMapByStruct().put(s, false);
        drain();
    }

    /**
     * The filtered view drawn off screen for the structure, as the plot draws it, and the dataset its keys were read
     * from (null when it drew no matrix: a message instead).
     */
    private static Object drawnFiltered(Structure s) throws Exception {
        Method draw = CorrelationPlot.class.getDeclaredMethod("drawFilteredView", Graphics2D.class, Rectangle2D.class, Structure.class);
        draw.setAccessible(true);
        Field keys = CorrelationPlot.class.getDeclaredField("filteredKeysDataset");
        keys.setAccessible(true);
        BufferedImage img = new BufferedImage(600, 500, BufferedImage.TYPE_INT_RGB);
        AtomicReference<Object> read = new AtomicReference<>();
        AtomicReference<Throwable> failed = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            Graphics2D g = img.createGraphics();
            try {
                keys.set(plot, null);
                draw.invoke(plot, g, new Rectangle2D.Double(0, 0, 600, 500), s);
                read.set(keys.get(plot));
            } catch (Throwable t) {
                failed.set(t);
            } finally {
                g.dispose();
            }
        });
        if (failed.get() != null) {
            throw new AssertionError("the filtered view drew: " + failed.get(), failed.get());
        }
        return read.get();
    }

    /** One line: the active structure, whose the slot's and the plot's datasets are. */
    private static String state(String step) {
        Structure active = nma().getSelectedStructure();
        String line = step + ": active " + (active == null ? "none" : active.getName()) + ", slot " + whose(shown())
                + ", plot " + whose(plot.getDataset());
        System.out.println("SHOWN|" + line);
        return line;
    }

    /** The slot and the plot hold the structure's own matrix (or nothing when it has none). */
    private static void ownShown(String step, Structure s, List<String> wrong) throws Exception {
        CorrelationDataset mine = own(s);
        String line = state(step);
        if (shown() != mine || plot.getDataset() != mine) {
            wrong.add(line + " (own: " + whose(mine) + ")");
        }
    }

    private static void ownFiltered(String step, Structure s, List<String> wrong) throws Exception {
        Object drawn = drawnFiltered(s);
        CorrelationDataset mine = own(s);
        System.out.println("SHOWN|" + step + ": filtered view of " + s.getName() + " drawn from " + whose(drawn));
        if (drawn != mine) {
            wrong.add(step + ": the filtered view of " + s.getName() + " was drawn from " + whose(drawn) + " (own: " + whose(mine) + ")");
        }
    }

    // ------------------------------------------------------------------ tests

    /**
     * T0: one structure's publish, by a load and by a computation (both reach processComputationResult on the event
     * thread): the slot ends holding the published object, and the plot gets one replace event per publish.
     */
    @Test
    public void t00_onePublishOneReplace() throws Exception {
        only(a);
        CorrelationDataset mine = own(a);
        List<String> wrong = new ArrayList<>();
        for (String how : new String[]{"load", "computation"}) {
            SwingUtilities.invokeAndWait(() -> nma().setDataset(NMADataType.CORRELATION, null));
            drain();
            SETTERS.clear();
            publish(a, mine);
            String line = state("t0 " + how);
            System.out.println("SHOWN|t0 " + how + ": " + SETTERS.size() + " replace events " + SETTERS);
            if (shown() != mine || plot.getDataset() != mine || SETTERS.size() != 1) {
                wrong.add(line + ", " + SETTERS.size() + " replace events");
            }
        }
        assertTrue("one replace per publish, the published object shown: " + wrong, wrong.isEmpty());
    }

    /** T1: a's shown; b's publish leaves a's shown, and b's is in its own cache. */
    @Test
    public void t01_anotherPublishLeavesTheActiveOne() throws Exception {
        only(a);
        List<String> wrong = new ArrayList<>();
        ownShown("t1 a active", a, wrong);
        CorrelationDataset bs = own(b);
        publish(b, bs);
        ownShown("t1 b published", a, wrong);
        if (own(b) != bs) {
            wrong.add("b's dataset is not in b's cache");
        }
        assertTrue("a's own stays shown: " + wrong, wrong.isEmpty());
    }

    /** T2: "a published", "b published", "a made active", in all six orders: a's own at the end, and its filtered view. */
    @Test
    public void t02_sixOrders() throws Exception {
        List<String> wrong = new ArrayList<>();
        String[][] orders = {{"pa", "pb", "act"}, {"pa", "act", "pb"}, {"pb", "pa", "act"}, {"pb", "act", "pa"},
            {"act", "pa", "pb"}, {"act", "pb", "pa"}};
        for (String[] order : orders) {
            String tag = "t2 " + String.join(",", order);
            only(b);
            for (String step : order) {
                switch (step) {
                    case "pa":
                        publish(a, own(a));
                        break;
                    case "pb":
                        publish(b, own(b));
                        break;
                    default:
                        only(a);
                }
            }
            ownShown(tag, a, wrong);
            filter(a, 10, 16);
            ownFiltered(tag + " filtered", a, wrong);
            unfilter(a);
        }
        assertTrue("a's own at the end of every order: " + wrong, wrong.isEmpty());
    }

    /** The structure's correlations computed (the real computation, on a pool thread), then published as its end does. */
    private static Future<CorrelationDataset> compute(ExecutorService pool, Structure s) {
        return pool.submit(() -> NetworkFixture.correlations(NetworkFixture.latest().get(s), CHAINS));
    }

    /**
     * T3, the example of a second structure computed: a active with its correlations; d made active and its computation launched (nothing of
     * a's shown under d meanwhile); it ends with d active: d's own shown, unfiltered and filtered; a again: a's own.
     */
    @Test
    public void t03_computationEndsWhileItsStructureIsActive() throws Exception {
        List<String> wrong = new ArrayList<>();
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            only(a);
            ownShown("t3 a active", a, wrong);
            swap(a, d);
            ownShown("t3 d active, computing", d, wrong);
            CorrelationDataset ds = compute(pool, d).get(300, TimeUnit.SECONDS);
            publish(d, ds);
            ownShown("t3 d's result", d, wrong);
            filter(d, 10, 16);
            ownFiltered("t3 d filtered", d, wrong);
            only(a);
            ownShown("t3 a again", a, wrong);
            unfilter(d);
        } finally {
            pool.shutdownNow();
        }
        assertTrue("at each step the active structure's own: " + wrong, wrong.isEmpty());
    }

    /**
     * T3b, the first form of T3 (a guard): the same example by the structure list's set gesture, on a structure
     * opened with no correlations: nothing of a's under it while it computes, its own once its result lands, unfiltered
     * and filtered; a again: a's own.
     */
    @Test
    public void t03b_computationEndsWhileItsStructureIsActiveBySet() throws Exception {
        List<String> wrong = new ArrayList<>();
        Structure g = open("shown_g");
        registerForSelections(g);
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            set(a);
            ownShown("t3b a active", a, wrong);
            set(g);
            ownShown("t3b g active, computing", g, wrong);
            CorrelationDataset ds = compute(pool, g).get(300, TimeUnit.SECONDS);
            publish(g, ds);
            ownShown("t3b g's result", g, wrong);
            filter(g, 10, 16);
            ownFiltered("t3b g filtered", g, wrong);
            set(a);
            ownShown("t3b a again", a, wrong);
            unfilter(g);
        } finally {
            pool.shutdownNow();
        }
        assertTrue("at each step the active structure's own: " + wrong, wrong.isEmpty());
    }

    /** A structure opened in a test known to the selection controller and the renderer, as install does. */
    private static void registerForSelections(Structure s) throws Exception {
        SelectionController sc = SelectionController.getDefault();
        if (sc.getStructureSelections(s) == null) {
            sc.structureAdded(new com.caversoft.structure.controller.StructureEvent(ShownCorrelationFollowsActiveTest.class, s));
        }
        renderables().putIfAbsent(s, new cz.caver.renderer.renderable.RenderableStructure(s));
    }

    /**
     * T4: the same, a made active again before e's computation ends (held at its safe point): a's own stays shown when
     * e's result lands; e made active afterwards: e's own.
     */
    @Test
    public void t04_computationEndsAfterTheSwitchBack() throws Exception {
        List<String> wrong = new ArrayList<>();
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            only(a);
            swap(a, e);
            ownShown("t4 e active, computing", e, wrong);
            SafePoints.Hold held = SafePoints.hold("correlations.compute", e.getName());
            Future<CorrelationDataset> running = compute(pool, e);
            assertTrue("e's computation held", held.awaitReached(120));
            only(a);
            held.release();
            CorrelationDataset ds = running.get(300, TimeUnit.SECONDS);
            publish(e, ds);
            ownShown("t4 e's result landed, a active", a, wrong);
            filter(a, 10, 16);
            ownFiltered("t4 a filtered", a, wrong);
            unfilter(a);
            only(e);
            ownShown("t4 e active again", e, wrong);
        } finally {
            SafePoints.clear();
            pool.shutdownNow();
        }
        assertTrue("at each step the active structure's own: " + wrong, wrong.isEmpty());
    }

    /**
     * T5: a active with correlations, c (none) made active: the slot emptied, and the filtered view draws no other
     * structure's matrix; several structures active: the slot empty too.
     */
    @Test
    public void t05_noCorrelationsAndSeveralActive() throws Exception {
        List<String> wrong = new ArrayList<>();
        only(a);
        filter(a, 10, 16);
        ownShown("t5 a active, filtered", a, wrong);
        only(c);
        ownShown("t5 c active", c, wrong);
        Object drawn = drawnFiltered(c);
        System.out.println("SHOWN|t5 c's filtered view drawn from " + whose(drawn));
        if (drawn != null) {
            wrong.add("c's filtered view was drawn from " + whose(drawn));
        }
        only(a, b);
        String line = state("t5 a and b active");
        if (shown() != null || plot.getDataset() != null) {
            wrong.add(line);
        }
        only(a);
        unfilter(a);
        assertTrue("no other structure's matrix: " + wrong, wrong.isEmpty());
    }

    /**
     * T6: with a's and b's filtered views made, every change of active structure and every publish rebuild the view from
     * the active structure's own matrix; a's filter flag on with no filtered view made (a load's state) builds nothing.
     */
    @Test
    public void t06_filteredViewFollows() throws Exception {
        List<String> wrong = new ArrayList<>();
        only(b);
        filter(b, 20, 26);
        only(a);
        filter(a, 10, 16);
        ownFiltered("t6 a", a, wrong);
        only(b);
        ownShown("t6 b active", b, wrong);
        ownFiltered("t6 b", b, wrong);
        only(a);
        ownFiltered("t6 a again", a, wrong);
        unfilter(b); // b's items shown again: the same object is published again below
        publish(b, own(b)); // a publish of another structure while a's filtered view is on screen
        ownShown("t6 b published", a, wrong);
        ownFiltered("t6 after b's publish", a, wrong);
        unfilter(a);
        // a load's state: the flag on, no filtered view made (the earlier filter's set taken out first)
        try {
            nma().getFilteredResiduesCorrMatrixByStructMap().remove(a);
        } catch (UnsupportedOperationException view) {
            // an unmodifiable view: the set kept is compared by identity below
        }
        Object before = nma().getFilteredResiduesCorrMatrixByStructMap().get(a);
        nma().getIsCorrelationMatrixFilteredMapByStruct().put(a, true);
        publish(b, own(b));
        only(b);
        only(a);
        Object set = nma().getFilteredResiduesCorrMatrixByStructMap().get(a);
        long hidden = own(a).getDataItems().stream().filter(i -> !i.isVisible()).count();
        System.out.println("SHOWN|t6 flag only: filter set " + (set == null ? "none" : set == before ? "the one kept" : "made")
                + ", hidden items " + hidden);
        if ((set != null && set != before) || hidden != 0) {
            wrong.add("a filtered view was built from the flag alone: set " + set + ", hidden " + hidden);
        }
        nma().getIsCorrelationMatrixFilteredMapByStruct().put(a, false);
        assertTrue("the filtered view follows the active structure: " + wrong, wrong.isEmpty());
    }

    private static Object field(Object o, String name) throws Exception {
        for (Class<?> k = o.getClass(); k != null; k = k.getSuperclass()) {
            try {
                Field f = k.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(o);
            } catch (NoSuchFieldException up) {
                // the superclass
            }
        }
        throw new NoSuchFieldException(name);
    }

    private static void setField(Object o, String name, Object value) throws Exception {
        for (Class<?> k = o.getClass(); k != null; k = k.getSuperclass()) {
            try {
                Field f = k.getDeclaredField(name);
                f.setAccessible(true);
                f.set(o, value);
                return;
            } catch (NoSuchFieldException up) {
                // the superclass
            }
        }
        throw new NoSuchFieldException(name);
    }

    /** T7: a drag over a's matrix marks a's own items, whichever structure published last. */
    @Test
    public void t07_dragMarksTheActiveStructuresItems() throws Exception {
        only(a);
        unfilter(a);
        publish(b, own(b));
        Method axes = CorrelationPlot.class.getDeclaredMethod("drawBufferAndLegend", Graphics2D.class, Rectangle2D.class, Structure.class);
        axes.setAccessible(true);
        Method drag = CorrelationPanel.class.getDeclaredMethod("processSelectionInRealTime", MouseEvent.class);
        drag.setAccessible(true);
        SelectionController sc = SelectionController.getDefault();
        GlobalSelection g = new GlobalSelection(sc.generateSelectionId(), "shown drag");
        MADE.add(g);
        AtomicReference<Throwable> failed = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                for (GlobalSelection x : new ArrayList<>(sc.getActiveSelections())) {
                    sc.deactivateSelection(x);
                }
                sc.addSelection(g.getName(), g, true);
                BufferedImage img = new BufferedImage(700, 600, BufferedImage.TYPE_INT_RGB);
                Graphics2D gr = img.createGraphics();
                axes.invoke(plot, gr, new Rectangle2D.Double(0, 0, 700, 600), a);
                gr.dispose();
                Rectangle2D da = plot.getDataArea();
                int n = plot.getAllResidues().size();
                Point2D from = new Point2D.Double(da.getX() + 2.5 * da.getWidth() / n, da.getMaxY() - 2.5 * da.getHeight() / n);
                Point2D to = new Point2D.Double(da.getX() + 5.5 * da.getWidth() / n, da.getMaxY() - 5.5 * da.getHeight() / n);
                setField(panel, "globalSelection", g);
                setField(panel, "selectionStartPoint", from);
                setField(panel, "selectionEndPoint", to);
                drag.invoke(panel, new MouseEvent(panel, MouseEvent.MOUSE_DRAGGED, System.currentTimeMillis(),
                        SelectionGesture.selectionMask() | InputEvent.BUTTON1_DOWN_MASK, (int) to.getX(), (int) to.getY(), 0, false, MouseEvent.BUTTON1));
            } catch (Throwable t) {
                failed.set(t);
            }
        });
        if (failed.get() != null) {
            throw new AssertionError("the drag ran: " + failed.get(), failed.get());
        }
        long marked = own(a).getDataItems().stream().filter(IDataItem_OLD::isSelected).count();
        long markedB = own(b).getDataItems().stream().filter(IDataItem_OLD::isSelected).count();
        System.out.println("SHOWN|t7 drag over a's matrix: " + marked + " of a's items marked, " + markedB + " of b's; selection "
                + g.getResidues().size() + " residues");
        setField(panel, "globalSelection", null);
        CorrelationDataset aOwn = own(a);
        SwingUtilities.invokeAndWait(() -> {
            for (CorrelationDataItem i : aOwn.getDataItems()) {
                i.setSelection(false);
            }
        });
        assertEquals("a 4 by 4 block of a's own items marked", 16L, marked);
    }

    /**
     * T8 (a): the switch to a cached matrix from new modes (a pool thread) interleaved with a change of the active
     * structure (the event thread), each held at the shown dataset's check and at its set, in both orders; (b) a
     * structure's deactivation reaching the window off the event thread. Each ends with the active structure's own, set
     * only on the event thread.
     */
    @Test
    public void t08_offTheEventThread() throws Exception {
        List<String> wrong = new ArrayList<>();
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            // (i) the pool's switch first, held at the check; the change of active structure queued behind it
            only(a);
            SETTERS.clear();
            SafePoints.Hold check = SafePoints.hold("correlation.shown-check", a.getName());
            Future<?> sw = pool.submit(() -> nma().switchToCorrelationCache(b, CHAINS));
            boolean held = check.awaitReached(5);
            SwingUtilities.invokeLater(() -> {
                RoundTrip.structures.clearActiveStructures();
                RoundTrip.structures.addActiveStructure(b);
            });
            check.release();
            sw.get(60, TimeUnit.SECONDS);
            drain();
            System.out.println("SHOWN|t8 (i) held at the check: " + held + "; setters " + SETTERS);
            ownShown("t8 (i)", b, wrong);
            if (SETTERS.stream().anyMatch(t -> !t.equals("edt"))) {
                wrong.add("t8 (i): the slot set off the event thread: " + SETTERS);
            }
            SafePoints.clear();
            // (ii) the change of active structure first, held at the set; the pool's switch for a meanwhile
            only(a);
            SETTERS.clear();
            SafePoints.Hold set = SafePoints.hold("correlation.shown-set", b.getName());
            SwingUtilities.invokeLater(() -> {
                RoundTrip.structures.clearActiveStructures();
                RoundTrip.structures.addActiveStructure(b);
            });
            held = set.awaitReached(5);
            Future<?> sw2 = pool.submit(() -> nma().switchToCorrelationCache(a, CHAINS));
            sw2.get(60, TimeUnit.SECONDS);
            set.release();
            drain();
            System.out.println("SHOWN|t8 (ii) held at the set: " + held + "; setters " + SETTERS);
            ownShown("t8 (ii)", b, wrong);
            if (SETTERS.stream().anyMatch(t -> !t.equals("edt"))) {
                wrong.add("t8 (ii): the slot set off the event thread: " + SETTERS);
            }
            SafePoints.clear();
            // (b) a's deactivation told to the window on a pool thread (b stays active)
            only(a, b);
            only(a);
            SETTERS.clear();
            RoundTrip.structures.removeStructureActivityListener(panel);
            try {
                SwingUtilities.invokeAndWait(() -> {
                    RoundTrip.structures.clearActiveStructures();
                    RoundTrip.structures.addActiveStructure(b);
                });
            } finally {
                RoundTrip.structures.addStructureActivityListener(panel);
            }
            pool.submit(() -> panel.activeStructuresRemoved(Collections.singletonList(a))).get(60, TimeUnit.SECONDS);
            drain();
            System.out.println("SHOWN|t8 (b) setters " + SETTERS);
            ownShown("t8 (b)", b, wrong);
            if (SETTERS.stream().anyMatch(t -> !t.equals("edt"))) {
                wrong.add("t8 (b): the slot set off the event thread: " + SETTERS);
            }
        } finally {
            SafePoints.clear();
            pool.shutdownNow();
        }
        assertTrue("the active structure's own, set on the event thread: " + wrong, wrong.isEmpty());
    }

    /** A data type of this test only, whose replace listener holds NMAController.setDataset's flag at a safe point. */
    private static final IDataType HOLDER_TYPE = new IDataType() {
        @Override
        public String toString() {
            return "ShownCorrelationFollowsActiveTest's holder";
        }
    };

    private static final VisualizationEventListener HOLDER = new VisualizationEventListener() {
        @Override
        public IDataType getDataType() {
            return HOLDER_TYPE;
        }

        @Override
        public void onDatasetReplaced(IDataType type, IDataset<? extends IDataItem_OLD> dataset) {
            SafePoints.pass("test.set-in-progress", "t9");
        }
    };

    /** Another setDataset run on a pool thread, held inside the flag until the hold is released. */
    private static Future<?> holdTheFlag(ExecutorService pool, boolean set) {
        return pool.submit(() -> nma().setDataset(HOLDER_TYPE, set ? new DefaultDataset<IDataItem_OLD>() : null));
    }

    /**
     * T9: a set of the shown dataset dropped by NMAController.setDataset's flag, held by another set: once the flag is
     * free the slot holds the active structure's own; with the flag held past the bound, one WARN and no endless loop.
     */
    @Test
    public void t09_droppedSet() throws Exception {
        List<String> wrong = new ArrayList<>();
        ExecutorService pool = Executors.newSingleThreadExecutor();
        nma().registerListener(HOLDER);
        try {
            only(b);
            ownShown("t9 b active", b, wrong);
            // the flag held while a is made active; released afterwards
            SafePoints.Hold flag = SafePoints.hold("test.set-in-progress", "t9");
            Future<?> other = holdTheFlag(pool, true);
            assertTrue("the other set holds the flag", flag.awaitReached(30));
            only(a);
            state("t9 a made active, flag held");
            SafePoints.Hold retried = SafePoints.hold("correlation.shown-set", a.getName());
            flag.release();
            other.get(60, TimeUnit.SECONDS);
            boolean again = retried.awaitReached(10);
            retried.release();
            drain();
            System.out.println("SHOWN|t9 the dropped set retried: " + again);
            ownShown("t9 flag released", a, wrong);
            SafePoints.clear();
            // the flag held past the bound
            int warnsBefore = warnLines();
            only(b);
            SafePoints.Hold flag2 = SafePoints.hold("test.set-in-progress", "t9");
            Future<?> other2 = holdTheFlag(pool, false);
            assertTrue("the other set holds the flag", flag2.awaitReached(30));
            SafePoints.Hold gaveUp = SafePoints.hold("correlation.shown-gave-up", a.getName());
            only(a);
            boolean bounded = gaveUp.awaitReached(30);
            gaveUp.release();
            flag2.release();
            other2.get(60, TimeUnit.SECONDS);
            drain();
            int warns = warnLines() - warnsBefore;
            System.out.println("SHOWN|t9 held past the bound: gave up " + bounded + ", " + warns + " WARN line(s)");
            if (!bounded || warns != 1) {
                wrong.add("t9 past the bound: gave up " + bounded + ", " + warns + " WARN lines");
            }
        } finally {
            SafePoints.clear();
            nma().removeListener(HOLDER);
            nma().getDatasets().remove(HOLDER_TYPE);
            pool.shutdownNow();
        }
        assertTrue("the dropped set comes back, and gives up once past its bound: " + wrong, wrong.isEmpty());
    }

    private static int warnLines() {
        String all = RoundTrip.linesWith("The correlation matrix shown could not be set");
        return all.isEmpty() ? 0 : all.split("\n").length;
    }

    /**
     * The readers of the slot (the renderer's repaint requests, the selection batch's repaint) work for the active
     * structure: in the states the earlier code already showed right, the slot is the active structure's own.
     */
    @Test
    public void t11_readersGetTheActiveStructuresOwn() throws Exception {
        List<String> wrong = new ArrayList<>();
        only(a);
        ownShown("t11 a active", a, wrong);
        publish(a, own(a));
        ownShown("t11 a published", a, wrong);
        only(b);
        ownShown("t11 b active", b, wrong);
        assertTrue("the readers' slot holds the active structure's own: " + wrong, wrong.isEmpty());
    }

    /**
     * No Correlation window made (the class's panel taken off the structure controller): the active structure
     * changed by the list's set, by add then remove, and by closing the active structure; after each change the slot
     * holds the active structure's own matrix. Then a panel made: its plot's field and its filtered view are the active
     * structure's own.
     */
    @Test
    public void t12_withoutTheWindow() throws Exception {
        List<String> wrong = new ArrayList<>();
        Structure f = open("shown_f");
        registerForSelections(f);
        CorrelationDataset fs = NetworkFixture.correlations(NetworkFixture.latest().get(f), CHAINS);
        publish(f, fs);
        set(a);
        RoundTrip.structures.removeStructureActivityListener(panel);
        CorrelationPanel made = null;
        try {
            set(b);
            noWindow("t12 set b", wrong);
            swap(b, a);
            noWindow("t12 add a, remove b", wrong);
            set(f);
            noWindow("t12 set f", wrong);
            NetworkFixture.close(f);
            drain();
            noWindow("t12 f closed", wrong);
            set(a);
            AtomicReference<CorrelationPanel> p = new AtomicReference<>();
            SwingUtilities.invokeAndWait(() -> p.set(new CorrelationPanel()));
            made = p.get();
            CorrelationPlot fresh = made.getPlotFromPanel();
            System.out.println("SHOWN|t12 panel made: active " + whose(own(a)) + ", its plot " + whose(fresh.getDataset()));
            if (fresh.getDataset() != own(a)) {
                wrong.add("t12 the panel made shows " + whose(fresh.getDataset()) + " under a");
            }
            ownFiltered("t12 filtered view", a, wrong);
        } finally {
            if (made != null) {
                SelectionController sc = SelectionController.getDefault();
                RoundTrip.structures.removeStructureActivityListener(made);
                sc.removeSelectionListener(made);
                sc.removeSelectionActivityListener(made);
                sc.removeSelectionChangeListener(made);
                nma().removeListener(made);
                nma().removeListener(made.getPlotFromPanel());
            }
            RoundTrip.structures.addStructureActivityListener(panel);
        }
        assertTrue("without the window the slot holds the active structure's own: " + wrong, wrong.isEmpty());
    }

    /** The slot holds the active structure's own matrix (or nothing when it has none, or several are active). */
    private static void noWindow(String step, List<String> wrong) throws Exception {
        Structure active = nma().getSelectedStructure();
        CorrelationDataset mine = active == null ? null : own(active);
        String line = step + ": active " + (active == null ? "none" : active.getName()) + ", slot " + whose(shown())
                + " (own: " + whose(mine) + ")";
        System.out.println("SHOWN|" + line);
        if (shown() != mine) {
            wrong.add(line);
        }
    }
}
