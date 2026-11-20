package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.controller.selection.SelectionController;
import cz.caver.nma.CorrelationSticksFlow;
import cz.caver.nma.gui.correlation.CorrelationTopComponent;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

/**
 * The correlation window's "Computed for Chain(s)" label names the chains of the matrix the window shows when it opens,
 * after changes it met while closed: correlations of 1T3R chain A, then of a copy computed for chains A and B, then
 * chain A's structure made the only active one again, all with the window closed. Lines start with "LABEL|".
 */
public class CorrelationChainLabelTest {

    private static CorrelationTopComponent window;
    private static Structure a;
    private static Structure ab;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        AtomicReference<CorrelationTopComponent> w = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> w.set(new CorrelationTopComponent()));
        window = w.get();
        drain();
    }

    @AfterClass
    @SuppressWarnings("unchecked")
    public static void uninstall() throws Exception {
        try {
            SwingUtilities.invokeAndWait(() -> RoundTrip.structures.clearActiveStructures());
            drain();
            if (window != null) {
                com.caversoft.structure.controller.StructureController st = org.openide.util.Lookup.getDefault()
                        .lookup(com.caversoft.structure.controller.StructureController.class);
                SelectionController sc = SelectionController.getDefault();
                SwingUtilities.invokeAndWait(() -> {
                    st.removeStructureListener(window);
                    st.removeStructureActivityListener(window);
                    NetworkFixture.nma.removeListener(window);
                    sc.removeSelectionListener(window);
                    sc.removeSelectionActivityListener(window);
                });
                Field ml = com.caversoft.structure.controller.StructureController.class.getDeclaredField("structureModificationListeners");
                ml.setAccessible(true);
                ((List<Object>) ml.get(st)).remove(window);
            }
            for (Structure s : new Structure[] {a, ab}) {
                if (s != null && RoundTrip.structures.getStructures().contains(s)) {
                    NetworkFixture.close(s);
                }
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

    private static String label() throws Exception {
        Field f = CorrelationTopComponent.class.getDeclaredField("computedForChainsjLabel");
        f.setAccessible(true);
        AtomicReference<String> text = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                text.set(((JLabel) f.get(window)).getText());
            } catch (IllegalAccessException e) {
                text.set("unreadable: " + e);
            }
        });
        return text.get();
    }

    /** Makes the structure the only active one and computes its correlations by a press, the window closed. */
    private static void correlationsOf(Structure s) throws Exception {
        SwingUtilities.invokeAndWait(() -> RoundTrip.structures.setActiveStructure(s));
        SwingUtilities.invokeAndWait(() -> new CorrelationSticksFlow(NetworkFixture.nma).apply(Collections.singleton(s), true, () -> {
        }));
        long end = System.currentTimeMillis() + 180_000L;
        while (System.currentTimeMillis() < end && NetworkFixture.nma.isCorrelationComputationActive(s)) {
            Thread.sleep(200);
        }
        drain();
        Thread.sleep(500);
        drain();
    }

    @Test
    public void theLabelNamesTheShownMatrixChainsWhenTheWindowOpens() throws Exception {
        a = NetworkFixture.open(NetworkFixture.t3r(), "label_a", "A");
        NetworkFixture.modes(a);
        ab = NetworkFixture.open(NetworkFixture.t3r(), "label_ab", "A", "B");
        NetworkFixture.modes(ab);
        correlationsOf(a);
        String afterA = label();
        correlationsOf(ab);
        String afterAb = label();
        SwingUtilities.invokeAndWait(() -> RoundTrip.structures.setActiveStructure(a));
        drain();
        String closed = label();
        SwingUtilities.invokeAndWait(() -> window.componentOpened());
        drain();
        List<String> shown = NetworkFixture.nma.getShownCorrelationChains(a);
        List<String> expected = shown != null && !shown.isEmpty() ? shown
                : NetworkFixture.nma.getLatestCompletedNMAResultByStructure(a).get().getNMAs().getComputedForChainList();
        String opened = label();
        System.out.println("LABEL|closed: after chain A's correlations '" + afterA + "', after A and B's '" + afterAb
                + "', chain A's structure active again '" + closed + "'; opened '" + opened + "'; the matrix shown is of " + expected);
        assertEquals("the label when the window opens", String.join(", ", expected), opened);
        SwingUtilities.invokeAndWait(() -> NetworkFixture.nma.setCorrelationToggleStateForAll(new java.util.HashSet<>(java.util.Arrays.asList(a, ab)), false));
    }
}
