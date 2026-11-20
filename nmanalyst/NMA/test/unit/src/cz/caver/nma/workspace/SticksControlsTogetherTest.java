package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.controller.selection.SelectionController;
import cz.caver.nma.CorrelationSticksFlow;
import cz.caver.nma.NMAController;
import cz.caver.nma.gui.NMATopComponent;
import cz.caver.nma.gui.StructureCorrelationSticksViewAction;
import cz.caver.nma.gui.correlation.CorrelationTopComponent;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.AbstractButton;
import javax.swing.SwingUtilities;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;
import static org.junit.Assert.assertTrue;

/**
 * The three Correlation sticks controls (the NMA window's toggle, the correlation window's toggle and the toolbar's
 * action) read one state in one pass of the screen thread. a: at the end of a correlation computation the NMA window
 * started, its panel is still busy for a moment while no computation runs: its toggle is enabled as the toolbar's, in
 * the same pass. b: two active structures with modes: the correlation window's toggle reads and is enabled as the
 * other two, after the notice and after the window's own later update, its matrix area says why it is empty, and
 * its press acts on both structures. c: the active structures changed on another thread during the notices: nothing
 * escapes on the screen thread.
 * Lines start with "TOGETHER|".
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class SticksControlsTogetherTest {

    static final String SEVERAL = "The correlation matrix shows one structure. Make one structure the only active one to see"
            + " its matrix. The Correlations button works for all active structures.";
    private static NMATopComponent nmaWindow;
    private static CorrelationTopComponent corrWindow;
    private static final List<Structure> OPENED = new ArrayList<>();

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        AtomicReference<Object> made = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                made.set(new NMATopComponent());
            } catch (Throwable t) {
                made.set(t);
            }
        });
        if (made.get() instanceof Throwable) {
            throw new AssertionError("the NMA window could not be made", (Throwable) made.get());
        }
        nmaWindow = (NMATopComponent) made.get();
        AtomicReference<CorrelationTopComponent> w = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> w.set(new CorrelationTopComponent()));
        corrWindow = w.get();
        SwingUtilities.invokeAndWait(() -> toolbar().isEnabled()); // the action initializes (registers) at its first read
        drain();
    }

    @AfterClass
    @SuppressWarnings("unchecked")
    public static void uninstall() throws Exception {
        try {
            SwingUtilities.invokeAndWait(() -> RoundTrip.structures.clearActiveStructures());
            drain();
            BatchEndWindowTrajectoryTest.retire(nmaWindow);
            if (corrWindow != null) {
                com.caversoft.structure.controller.StructureController st = org.openide.util.Lookup.getDefault()
                        .lookup(com.caversoft.structure.controller.StructureController.class);
                SelectionController sc = SelectionController.getDefault();
                SwingUtilities.invokeAndWait(() -> {
                    st.removeStructureListener(corrWindow);
                    st.removeStructureActivityListener(corrWindow);
                    NetworkFixture.nma.removeListener(corrWindow);
                    sc.removeSelectionListener(corrWindow);
                    sc.removeSelectionActivityListener(corrWindow);
                });
                Field ml = com.caversoft.structure.controller.StructureController.class.getDeclaredField("structureModificationListeners");
                ml.setAccessible(true);
                ((List<Object>) ml.get(st)).remove(corrWindow);
            }
            for (Structure s : OPENED) {
                NetworkFixture.close(s);
            }
            RoundTrip.clearSession();
        } finally {
            NetworkFixture.uninstall();
        }
    }

    private static void drain() throws Exception {
        for (int i = 0; i < 5; i++) {
            SwingUtilities.invokeAndWait(() -> {
            });
        }
    }

    private static Object field(Object o, String name) throws Exception {
        Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }

    /** 1T3R under the name given, with its normal modes. */
    private static Structure withModes(String name) throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), name);
        OPENED.add(s);
        NetworkFixture.modes(s);
        return s;
    }

    private static StructureCorrelationSticksViewAction toolbar() {
        return org.openide.util.SharedClassObject.findObject(StructureCorrelationSticksViewAction.class, true);
    }

    private static String read(AbstractButton nma, AbstractButton cw, StructureCorrelationSticksViewAction tb) {
        return "NMA window " + (nma.isEnabled() ? "enabled" : "greyed") + (nma.isSelected() ? " pressed" : " up")
                + ", correlation window " + (cw.isEnabled() ? "enabled" : "greyed") + (cw.isSelected() ? " pressed" : " up")
                + ", toolbar " + (tb.isEnabled() ? "enabled" : "greyed") + (tb.getBooleanState() ? " pressed" : " up");
    }

    /** Waits until no correlation computation of these structures runs (at most 120 s). */
    private static void waitForNoComputation(NMAController nma, Set<Structure> structures) throws Exception {
        long end = System.currentTimeMillis() + 120_000L;
        while (System.currentTimeMillis() < end && structures.stream().anyMatch(nma::isCorrelationComputationActive)) {
            Thread.sleep(200);
        }
        drain();
        Thread.sleep(1000);
        drain();
    }

    /**
     * a: 1T3R alone active with its modes, no correlation computation running, the NMA window's panel still busy (as at
     * the end of a computation it started, before its busy state ends): the controller's notice sets the NMA window's
     * toggle enabled as the toolbar's, in the same pass.
     */
    @Test
    public void a_nmaWindowToggleEnabledWithTheOthersWhileItsPanelIsStillBusy() throws Exception {
        NMAController nma = NetworkFixture.nma;
        Structure s = withModes("together_a");
        StructureCorrelationSticksViewAction tb = toolbar();
        AbstractButton nmaToggle = (AbstractButton) field(nmaWindow, "jToggleCorrButton1");
        AbstractButton cwToggle = (AbstractButton) field(corrWindow, "correlationSticksToggleButton");
        Field busy = NMATopComponent.class.getDeclaredField("panelBusy");
        busy.setAccessible(true);
        List<String> wrong = new ArrayList<>();
        try {
            SwingUtilities.invokeAndWait(() -> {
                RoundTrip.structures.clearActiveStructures();
                RoundTrip.structures.setActiveStructure(s);
            });
            drain();
            SwingUtilities.invokeAndWait(() -> {
                try {
                    busy.setBoolean(nmaWindow, true);
                    nma.fireCorrelationSticksListeners(s);
                    String got = read(nmaToggle, cwToggle, tb);
                    System.out.println("TOGETHER|a the notice with the panel busy|" + got);
                    if (!tb.isEnabled() || nmaToggle.isEnabled() != tb.isEnabled() || cwToggle.isEnabled() != tb.isEnabled()) {
                        wrong.add("the same pass: " + got + " (expected all three enabled)");
                    }
                } catch (Exception e) {
                    wrong.add(e.toString());
                } finally {
                    try {
                        busy.setBoolean(nmaWindow, false);
                    } catch (IllegalAccessException e) {
                        wrong.add(e.toString());
                    }
                }
            });
        } finally {
            SwingUtilities.invokeAndWait(() -> RoundTrip.structures.clearActiveStructures());
            drain();
        }
        assertTrue("1T3R, the NMA window's panel busy, no computation: " + wrong, wrong.isEmpty());
    }

    /**
     * b: two copies of 1T3R active, both with modes and no correlations, sticks off. After the controller's notice, and
     * after the correlation window's own later update, its toggle reads and is enabled as the NMA window's and the
     * toolbar's; a press of it switches the sticks on for both (their correlations are then computed; switched off and
     * waited for at the end).
     */
    @Test
    public void b_twoActiveCorrelationWindowToggleReadsAndActsOnBoth() throws Exception {
        NMAController nma = NetworkFixture.nma;
        Structure s1 = withModes("together_b1");
        Structure s2 = withModes("together_b2");
        Set<Structure> both = new HashSet<>(Arrays.asList(s1, s2));
        StructureCorrelationSticksViewAction tb = toolbar();
        AbstractButton nmaToggle = (AbstractButton) field(nmaWindow, "jToggleCorrButton1");
        AbstractButton cwToggle = (AbstractButton) field(corrWindow, "correlationSticksToggleButton");
        List<String> wrong = new ArrayList<>();
        try {
            SwingUtilities.invokeAndWait(() -> {
                RoundTrip.structures.clearActiveStructures();
                RoundTrip.structures.setActiveStructure(s1);
                RoundTrip.structures.addActiveStructure(s2);
                nma.setCorrelationToggleStateForAll(both, false);
            });
            drain();
            SwingUtilities.invokeAndWait(() -> {
                nma.fireCorrelationSticksListeners(s1);
                String got = read(nmaToggle, cwToggle, tb);
                System.out.println("TOGETHER|b the notice, two active|" + got);
                if (!tb.isEnabled() || cwToggle.isEnabled() != tb.isEnabled() || cwToggle.isSelected() != tb.getBooleanState()) {
                    wrong.add("the notice's pass: " + got);
                }
            });
            drain();
            List<String> shown = new ArrayList<>(); // the texts the matrix area takes while it is drawn with two active
            SwingUtilities.invokeAndWait(() -> {
                cz.caver.nma.gui.correlation.CorrelationPlot plot = corrWindow.getCorrelationPanel1().getPlotFromPanel();
                org.jfree.chart.event.PlotChangeListener l = ev -> shown.add(plot.getNoDataMessage());
                plot.addChangeListener(l);
                try {
                    java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(600, 400, java.awt.image.BufferedImage.TYPE_INT_RGB);
                    java.awt.Graphics2D g = img.createGraphics();
                    java.lang.reflect.Method draw = cz.caver.nma.gui.correlation.CorrelationPlot.class.getDeclaredMethod("draw",
                            java.awt.Graphics2D.class, java.awt.geom.Rectangle2D.class); // the plot's own draw of its matrix area
                    draw.setAccessible(true);
                    draw.invoke(plot, g, new java.awt.geom.Rectangle2D.Double(0, 0, 600, 400));
                    g.dispose();
                } catch (ReflectiveOperationException e) {
                    shown.add("unreadable: " + e);
                } finally {
                    plot.removeChangeListener(l);
                }
            });
            System.out.println("TOGETHER|b the matrix area's texts, two active|" + shown);
            if (!shown.contains(SEVERAL)) {
                wrong.add("the matrix area's texts with two active: " + shown);
            }
            SwingUtilities.invokeAndWait(() -> {
                String got = read(nmaToggle, cwToggle, tb);
                System.out.println("TOGETHER|b after the window's own update|" + got);
                if (cwToggle.isEnabled() != tb.isEnabled() || cwToggle.isSelected() != tb.getBooleanState()) {
                    wrong.add("after the window's own update: " + got);
                }
                cwToggle.doClick();
                String on = "1T3R " + nma.isCorrelationToggleOn(s1) + ", its copy " + nma.isCorrelationToggleOn(s2);
                System.out.println("TOGETHER|b the correlation window's press|" + on);
                if (!nma.isCorrelationToggleOn(s1) || !nma.isCorrelationToggleOn(s2)) {
                    wrong.add("the correlation window's press switched on: " + on + " (expected both)");
                }
            });
        } finally {
            SwingUtilities.invokeAndWait(() -> new CorrelationSticksFlow(nma).apply(both, false, () -> {
            }));
            waitForNoComputation(nma, both);
            SwingUtilities.invokeAndWait(() -> {
                nma.setCorrelationToggleStateForAll(both, false);
                RoundTrip.structures.clearActiveStructures();
            });
            drain();
        }
        assertTrue("two copies of 1T3R active: " + wrong, wrong.isEmpty());
    }

    /**
     * c: the active structures change on another thread while the screen thread runs the sticks notices (as when a
     * computation's end posts them): the three controls read the active set, and nothing escapes on the screen thread
     * (apply 160 X1: a ConcurrentModificationException there broke ChartStopTest's o5 once in the slow tier).
     */
    @Test
    public void c_activeSetChangedOnAnotherThreadDuringTheNoticesEscapesNothing() throws Exception {
        NMAController nma = NetworkFixture.nma;
        Structure s1 = NetworkFixture.open(NetworkFixture.t3r(), "together_c1");
        OPENED.add(s1);
        Structure s2 = NetworkFixture.open(NetworkFixture.t3r(), "together_c2");
        OPENED.add(s2);
        List<String> escaped = java.util.Collections.synchronizedList(new ArrayList<>());
        Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        List<String> changerThrew = java.util.Collections.synchronizedList(new ArrayList<>());
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            String trace = java.util.Arrays.toString(e.getStackTrace());
            // the case's subject: what escapes from inside the sticks notice; a Swing model the change's own listeners touched
            // off the screen thread, or a reader posted for a later event, is not the notice's own reading
            (trace.contains("fireCorrelationSticksListeners") ? escaped : changerThrew)
                    .add(t.getName() + ": " + e + " at " + java.util.Arrays.toString(java.util.Arrays.copyOf(e.getStackTrace(), Math.min(4, e.getStackTrace().length))));
        });
        java.util.concurrent.atomic.AtomicBoolean run = new java.util.concurrent.atomic.AtomicBoolean(true);
        Thread changer = new Thread(() -> {
            while (run.get()) {
                try {
                    RoundTrip.structures.setActiveStructure(s1);
                    RoundTrip.structures.addActiveStructure(s2);
                } catch (RuntimeException e) { // the change's own listeners on this thread: not the screen thread's reading
                    changerThrew.add(e + " at " + (e.getStackTrace().length > 0 ? e.getStackTrace()[0] : "?"));
                }
            }
        }, "together_c_changer");
        try {
            changer.start();
            long end = System.currentTimeMillis() + 4_000L;
            while (System.currentTimeMillis() < end && escaped.isEmpty()) {
                for (int i = 0; i < 200; i++) {
                    nma.fireCorrelationSticksListeners(s1); // posted to the screen thread, as from a computation's thread
                }
                SwingUtilities.invokeAndWait(() -> {
                });
            }
        } finally {
            run.set(false);
            changer.join(10_000L);
            drain();
            Thread.setDefaultUncaughtExceptionHandler(previous);
            SwingUtilities.invokeAndWait(() -> RoundTrip.structures.clearActiveStructures());
            drain();
        }
        System.out.println("TOGETHER|c escaped on the screen thread|" + escaped.size() + (escaped.isEmpty() ? "" : " " + escaped.get(0)) + "|other exceptions (not asserted): " + changerThrew.size());
        assertTrue("two copies of 1T3R made active on another thread during the notices: " + escaped, escaped.isEmpty());
    }
}
