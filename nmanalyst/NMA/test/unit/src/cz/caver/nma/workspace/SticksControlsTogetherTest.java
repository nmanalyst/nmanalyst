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
 * the same pass.
 * Lines start with "TOGETHER|".
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class SticksControlsTogetherTest {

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
}
