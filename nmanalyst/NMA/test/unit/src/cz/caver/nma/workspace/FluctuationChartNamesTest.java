package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import cz.caver.nma.model.NMAResult;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertTrue;

/**
 * The Fluctuation Chart with several active structures and Comparative Mode off: one curve is drawn, of the structure
 * FluctuationPanel.getActiveStructure() gives (the selected structure when one is active, the controller's previous
 * structure when several are). For each state a user reaches (one, two and three active in two orders of activation,
 * one deactivated, back to one), the chart rebuilt as its own refresh rebuilds it: whose curve is drawn, and whether the
 * window title and the chart's title name that structure and whether it is an active one. Two runs: the NMA window
 * closed (only the controller sets the previous structure), and the NMA window's refresh applied after the event
 * (NMATopComponent.refreshComboBoxes: the previous structure set to the first of the active set; its "Computed for"
 * and chains labels name that one). Lines start with "FLUCTNAMES|".
 */
public class FluctuationChartNamesTest {

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.nma.isComparativeModeFlucts = false;
        NetworkFixture.uninstall();
    }

    static Object field(Object target, String name) throws Exception {
        return TunnelSetsSharingCaverIdTest.field(target, name);
    }

    static Method acc(Method m) {
        m.setAccessible(true);
        return m;
    }

    static String name(Structure s) {
        return s == null ? "none" : s.getName();
    }

    static String names(java.util.Collection<Structure> c) {
        List<String> out = new ArrayList<>();
        for (Structure s : c) {
            out.add(s.getName());
        }
        return out.toString();
    }

    /** What the NMA window's refresh does with the previous structure (refreshComboBoxes with no structure given). */
    static void nmaWindowRefresh() {
        Set<Structure> active = new LinkedHashSet<>(RoundTrip.structures.getActiveStructures());
        if (active.isEmpty()) {
            NetworkFixture.nma.setPreviousStructure(null);
        } else if (active.size() > 1) {
            NetworkFixture.nma.setPreviousStructure(active.iterator().next());
        }
    }

    /** The event, the chart rebuilt, and what it draws and names. */
    static String[] state(Object window, Object panel, Runnable event, boolean nmaWindow, List<String> faults, String label)
            throws Exception {
        SwingUtilities.invokeAndWait(event);
        if (nmaWindow) {
            SwingUtilities.invokeAndWait(FluctuationChartNamesTest::nmaWindowRefresh);
        }
        for (int i = 0; i < 2; i++) {
            SwingUtilities.invokeAndWait(() -> {
            });
            Thread.sleep(500L);
        }
        Method recompute = panel.getClass().getDeclaredMethod("recomputeDatasetWithLock", Boolean.class);
        recompute.setAccessible(true);
        AtomicReference<String> failure = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                recompute.invoke(panel, Boolean.TRUE);
            } catch (Exception e) {
                failure.set(String.valueOf(e.getCause() != null ? e.getCause() : e));
            }
        });
        Thread.sleep(500L);
        SwingUtilities.invokeAndWait(() -> {
        });
        AtomicReference<String[]> out = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                Structure drawn = (Structure) acc(panel.getClass().getMethod("getCurrentlyDisplayedStructure")).invoke(panel);
                Object collection = field(panel, "mainCollection");
                int n = (Integer) acc(collection.getClass().getMethod("getSeriesCount")).invoke(collection);
                @SuppressWarnings("unchecked")
                Map<Structure, List<Map.Entry<Long, Object>>> byStruct = (Map<Structure, List<Map.Entry<Long, Object>>>) field(panel,
                        "seriesByStruct");
                List<String> curves = new ArrayList<>();
                for (Map.Entry<Structure, List<Map.Entry<Long, Object>>> e : byStruct.entrySet()) {
                    for (int j = 0; e.getValue() != null && !e.getValue().isEmpty() && j < n; j++) {
                        if (acc(collection.getClass().getMethod("getSeries", int.class)).invoke(collection, j) == e.getValue().get(0).getValue()) {
                            curves.add(e.getKey().getName());
                        }
                    }
                }
                Object chart = acc(panel.getClass().getMethod("getChart")).invoke(panel);
                Object title = chart == null ? null : acc(chart.getClass().getMethod("getTitle")).invoke(chart);
                String chartTitle = title == null ? "none" : String.valueOf(acc(title.getClass().getMethod("getText")).invoke(title));
                String windowTitle = String.valueOf(acc(window.getClass().getMethod("getName")).invoke(window));
                out.set(new String[]{name(drawn), curves.toString(), chartTitle, windowTitle,
                    names(RoundTrip.structures.getActiveStructures()), name(NetworkFixture.nma.getPreviousStructure())});
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        String[] v = out.get();
        String line = label + "|active " + v[4] + " previous " + v[5] + "|curve of " + v[0] + " (series " + v[1] + ")|chart title '"
                + v[2] + "'|window title '" + v[3] + "'" + (failure.get() != null ? "|rebuild threw " + failure.get() : "");
        System.out.println("FLUCTNAMES|" + line);
        boolean activeCurve = v[4].contains(v[0]);
        if (!"none".equals(v[0])) {
            if (!v[2].startsWith(v[0] + " ")) {
                faults.add(label + ": the chart title '" + v[2] + "' does not name the curve's " + v[0]);
            }
            if (!v[3].contains("(" + v[0] + ")")) {
                faults.add(label + ": the window title '" + v[3] + "' does not name the curve's " + v[0]);
            }
            if (!activeCurve) {
                faults.add(label + ": the curve drawn is of " + v[0] + ", not an active structure " + v[4]);
            }
        } else if (!"[]".equals(v[4])) {
            faults.add(label + ": no curve with " + v[4] + " active" + (failure.get() != null ? " (" + failure.get() + ")" : ""));
        }
        return v;
    }

    void run(String tag, boolean nmaWindow) throws Exception {
        List<Structure> three = new ArrayList<>();
        for (String n : new String[]{"fn_a", "fn_b", "fn_c"}) {
            Structure s = NetworkFixture.open(NetworkFixture.t3r(), n, "A");
            NMAResult r = NetworkFixture.modes(s);
            NetworkFixture.nma.computeFluctuationsSequentially(s, r);
            List<Chain> chains = new ArrayList<>();
            for (Chain c : s.getChains()) {
                if ("A".equals(c.getIdentifier())) {
                    chains.add(c);
                }
            }
            NetworkFixture.nma.setActiveChainFluctuationsListByStruct(s, chains, false);
            three.add(s);
        }
        List<String> faults = new ArrayList<>();
        // the renderer's listener, which a test JVM cannot build (its activeStructuresRemoved throws and stops the others)
        List<String> heard = new ArrayList<>();
        for (cz.visitlab.structure.controller.IStructureActivityListener l : new ArrayList<>(RoundTrip.structures
                .getSpecificListeners(cz.visitlab.structure.controller.IStructureActivityListener.class))) {
            if (l.getClass().getName().startsWith("cz.caver.renderer")) {
                RoundTrip.structures.removeStructureActivityListener(l);
                heard.add("removed " + l.getClass().getName());
            } else {
                heard.add(l.getClass().getName());
            }
        }
        System.out.println("FLUCTNAMES|" + tag + "|activity listeners before the window " + heard);
        try {
            NetworkFixture.nma.setIsStructuralAlignmentToggle(false);
            NetworkFixture.nma.isComparativeModeFlucts = false;
            NetworkFixture.nma.setPreviousStructure(null);
            AtomicReference<Object> window = new AtomicReference<>();
            SwingUtilities.invokeAndWait(() -> window.set(new cz.caver.nma.gui.fluctuation.FluctuationTopComponent()));
            Object panel = field(window.get(), "fluctuationPanel1");
            Structure a = three.get(0);
            Structure b = three.get(1);
            Structure c = three.get(2);
            String w = tag;
            state(window.get(), panel, () -> {
                RoundTrip.structures.clearActiveStructures();
                RoundTrip.structures.setActiveStructure(a);
            }, nmaWindow, faults, w + "|A");
            state(window.get(), panel, () -> RoundTrip.structures.addActiveStructure(b), nmaWindow, faults, w + "|A then B");
            state(window.get(), panel, () -> RoundTrip.structures.addActiveStructure(c), nmaWindow, faults, w + "|A, B then C");
            state(window.get(), panel, () -> RoundTrip.structures.removeActiveStructure(a), nmaWindow, faults, w + "|A off (B, C left)");
            state(window.get(), panel, () -> RoundTrip.structures.addActiveStructure(a), nmaWindow, faults, w + "|A on again");
            state(window.get(), panel, () -> RoundTrip.structures.removeActiveStructure(b), nmaWindow, faults, w + "|B off (A, C left)");
            state(window.get(), panel, () -> RoundTrip.structures.removeActiveStructure(c), nmaWindow, faults, w + "|C off (A left)");
            state(window.get(), panel, () -> {
                RoundTrip.structures.clearActiveStructures();
                RoundTrip.structures.setActiveStructure(c);
            }, nmaWindow, faults, w + "|C alone");
            state(window.get(), panel, () -> RoundTrip.structures.addActiveStructure(b), nmaWindow, faults, w + "|C then B");
            state(window.get(), panel, () -> RoundTrip.structures.addActiveStructure(a), nmaWindow, faults, w + "|C, B then A");
            state(window.get(), panel, () -> RoundTrip.structures.removeActiveStructure(c), nmaWindow, faults, w + "|C off (B, A left)");
            System.out.println("FLUCTNAMES|" + tag + "|faults " + faults.size() + " " + faults);
        } finally {
            SwingUtilities.invokeAndWait(() -> RoundTrip.structures.clearActiveStructures());
            NetworkFixture.nma.setPreviousStructure(null);
            for (Structure s : three) {
                NetworkFixture.close(s);
            }
        }
        assertTrue(tag + ": " + faults, faults.isEmpty());
    }

    @Test
    public void a_withTheNmaWindowsRefresh() throws Exception {
        run("a NMA window open", true);
    }

    @Test
    public void b_withTheNmaWindowClosed() throws Exception {
        run("b NMA window closed", false);
    }
}
