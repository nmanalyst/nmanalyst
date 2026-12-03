package cz.caver.nma.workspace;

import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.structure.Structure;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.primary.Chain;
import cz.caver.nma.gui.StructureColouringChange;
import cz.caver.nma.model.NMAResult;
import java.awt.BasicStroke;
import java.awt.Paint;
import java.awt.Stroke;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;
import static org.junit.Assert.assertEquals;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The Fluctuation Chart in Comparative Mode, without the aligned view, with the real structure colouring controller:
 * four structures with modes and fluctuations in the normal-mode colouring they get after a computation, then the
 * first in a uniform pink and the second in a uniform green, set as the Coloring panel sets them. The states are
 * reached as a user reaches them, each by the structure controller's own event (the chart rebuilds on it, no rebuild
 * forced): one active; a second added; Activate All; back to one. In every state each structure's own series is in the
 * chart, restyled by the event, in the colour it has when that structure alone is active (its uniform colour when it
 * has one, as the 3D view takes it, else the normal-mode colouring's), width 3 when active and 1 when not. Before, every
 * rebuild on such an event restarted the series keys at -1 while the unchanged structures kept their cached series and
 * keys, so a structure rebuilt fresh got a key a cached series held: its curve left the chart and its styling painted
 * the other structure's curve (the second structure's green on the first's pink curve; in the application, every
 * active curve in one colour).
 */
public class FluctuationSeriesStatesTest {

    static final java.awt.Color SENTINEL = new java.awt.Color(1, 2, 3);

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        // the fluctuation windows this class built, closed and off the shared controllers (apply 223, A15)
        FluctuationWindows.closeAll();
        NetworkFixture.nma.isComparativeModeFlucts = false;
        NetworkFixture.uninstall();
    }

    @Test
    public void everyStateReachedByItsEventDrawsEachStructureInItsOwnColour() throws Exception {
        StructureColorController scc = StructureColorController.getDefault();
        List<Structure> four = new ArrayList<>();
        for (String name : new String[]{"fs_one", "fs_two", "fs_three", "fs_four"}) {
            Structure s = NetworkFixture.open(NetworkFixture.t3r(), name, "A");
            NMAResult r = NetworkFixture.modes(s);
            NetworkFixture.nma.computeFluctuationsSequentially(s, r);
            List<Chain> chains = new ArrayList<>();
            for (Chain c : s.getChains()) {
                if ("A".equals(c.getIdentifier())) {
                    chains.add(c);
                }
            }
            NetworkFixture.nma.setActiveChainFluctuationsListByStruct(s, chains, false);
            four.add(s);
        }
        try {
            SwingUtilities.invokeAndWait(() -> {
                // as the application is wired: the Installer registers the normal-mode colouring, and the colouring
                // controller hears every structure added (here the fixture's structure controller does not tell it)
                if (scc.getColoringStrategy(scc.RESIDUE_COLORING_TYPE, "NormalModeColoringStrategy") == null) {
                    scc.registerColoringStrategy(new cz.caver.nma.NormalModeColoringStrategy(scc, scc.RESIDUE_COLORING_TYPE, false));
                }
                ColoringStrategy nm = scc.getColoringStrategy(scc.RESIDUE_COLORING_TYPE, "NormalModeColoringStrategy");
                for (Structure s : four) {
                    if (scc.getColorProfiles(s) == null) {
                        scc.structureAdded(new com.caversoft.structure.controller.StructureEvent(scc, s));
                    }
                    StructureColouringChange.apply(scc, nm, s);
                }
                uniform(scc, four.get(0), new java.awt.Color(255, 64, 160));
                uniform(scc, four.get(1), new java.awt.Color(40, 200, 60));
            });
            NetworkFixture.nma.setIsStructuralAlignmentToggle(false);
            NetworkFixture.nma.isComparativeModeFlucts = true;
            AtomicReference<Object> window = new AtomicReference<>();
            SwingUtilities.invokeAndWait(() -> window.set(FluctuationWindows.track(new cz.caver.nma.gui.fluctuation.FluctuationTopComponent())));
            Object panel = field(window.get(), "fluctuationPanel1");

            // the user's states first, on a chart nothing has rebuilt yet, each reached by its own event
            Structure one = four.get(0);
            Structure two = four.get(1);
            Map<String, Map<Structure, String[]>> states = new LinkedHashMap<>();
            Map<String, List<Structure>> activeIn = new LinkedHashMap<>();
            record(states, activeIn, "one active", panel, four, () -> {
                RoundTrip.structures.clearActiveStructures();
                RoundTrip.structures.setActiveStructure(one);
            });
            record(states, activeIn, "a second added", panel, four, () -> RoundTrip.structures.addActiveStructure(two));
            record(states, activeIn, "Activate All", panel, four, () -> RoundTrip.structures.setAllStructuresActive());
            record(states, activeIn, "back to one", panel, four, () -> {
                RoundTrip.structures.clearActiveStructures();
                RoundTrip.structures.setActiveStructure(one);
            });

            // then each structure alone active, the chart fully rebuilt: its own series' paint (active), the others' (not)
            Map<Structure, String> activePaint = new LinkedHashMap<>();
            Map<Structure, String> restPaint = new LinkedHashMap<>();
            for (Structure s : four) {
                Map<Structure, String[]> now = reach(panel, four, true, () -> {
                    RoundTrip.structures.clearActiveStructures();
                    RoundTrip.structures.setActiveStructure(s);
                });
                activePaint.put(s, now.get(s)[0]);
                for (Structure t : four) {
                    if (t != s) {
                        restPaint.put(t, now.get(t)[0]);
                    }
                }
            }
            System.out.println("FLUCTSTATES|alone|active " + paints(activePaint) + "|not active " + paints(restPaint));
            for (Map.Entry<String, Map<Structure, String[]>> e : states.entrySet()) {
                check(e.getKey(), four, activeIn.get(e.getKey()), e.getValue(), activePaint, restPaint);
            }
        } finally {
            NetworkFixture.nma.isComparativeModeFlucts = false;
            SwingUtilities.invokeAndWait(() -> RoundTrip.structures.clearActiveStructures());
            for (Structure s : four) {
                NetworkFixture.close(s);
            }
        }
    }

    /** What the Coloring panel does for a sole structure: it becomes the active colorable, then Uniform color and its colour. */
    static void uniform(StructureColorController scc, Structure s, java.awt.Color c) {
        scc.setActiveColorable(s);
        ColoringStrategy u = scc.getColoringStrategy(scc.UNIFORM_COLORING_TYPE, "Uniform color");
        scc.applyColoringStrategy(u);
        scc.setColor(1, new com.caversoft.color.Color(c));
    }

    static void record(Map<String, Map<Structure, String[]>> states, Map<String, List<Structure>> activeIn, String label,
            Object panel, List<Structure> four, Runnable event) throws Exception {
        states.put(label, reach(panel, four, false, event));
        activeIn.put(label, new ArrayList<>(RoundTrip.structures.getActiveStructures()));
    }

    static void check(String label, List<Structure> four, List<Structure> activeNow, Map<Structure, String[]> now,
            Map<Structure, String> activePaint, Map<Structure, String> restPaint) {
        StringBuilder sb = new StringBuilder();
        for (Structure t : four) {
            sb.append(t.getName()).append(" ").append(now.get(t)[0]).append(" width ").append(now.get(t)[1]).append("; ");
        }
        System.out.println("FLUCTSTATES|" + label + "|active " + names(activeNow) + "|" + sb);
        for (Structure t : four) {
            boolean active = activeNow.contains(t);
            assertEquals(label + ": " + t.getName() + "'s own series (" + sb + ")",
                    (active ? activePaint.get(t) : restPaint.get(t)) + " width " + (active ? "3.0" : "1.0"),
                    now.get(t)[0] + " width " + now.get(t)[1]);
        }
    }

    /**
     * The event (for the alone states, then the chart's own full rebuild), then the chart as it draws each structure's own series (found by identity in the chart's collection):
     * its paint (or "not in the chart", or "not restyled" when the sentinel put on every series before the event stays)
     * and its width.
     */
    static Map<Structure, String[]> reach(Object panel, List<Structure> four, boolean force, Runnable event) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try {
                Object renderer = renderer(panel);
                Object collection = field(panel, "mainCollection");
                int n = (Integer) acc(collection.getClass().getMethod("getSeriesCount")).invoke(collection);
                for (int i = 0; i < n; i++) {
                    renderer.getClass().getMethod("setSeriesPaint", int.class, Paint.class).invoke(renderer, i, SENTINEL);
                    renderer.getClass().getMethod("setSeriesStroke", int.class, Stroke.class).invoke(renderer, i, new BasicStroke(9f));
                }
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        SwingUtilities.invokeAndWait(event);
        for (int i = 0; i < 3; i++) {
            SwingUtilities.invokeAndWait(() -> {
            });
            Thread.sleep(1_000L);
        }
        if (force) {
            Method recompute = panel.getClass().getDeclaredMethod("recomputeDatasetWithLock", Boolean.class);
            recompute.setAccessible(true);
            SwingUtilities.invokeAndWait(() -> {
                try {
                    recompute.invoke(panel, Boolean.TRUE);
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
            SwingUtilities.invokeAndWait(() -> {
            });
        }
        AtomicReference<Map<Structure, String[]>> out = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                Object renderer = renderer(panel);
                Object collection = field(panel, "mainCollection");
                @SuppressWarnings("unchecked")
                Map<Structure, List<Map.Entry<Long, Object>>> byStruct = (Map<Structure, List<Map.Entry<Long, Object>>>) field(panel, "seriesByStruct");
                int n = (Integer) acc(collection.getClass().getMethod("getSeriesCount")).invoke(collection);
                Map<Structure, String[]> m = new LinkedHashMap<>();
                for (Structure t : four) {
                    String[] v = {"not in the chart", "-"};
                    List<Map.Entry<Long, Object>> series = byStruct.get(t);
                    for (int j = 0; series != null && !series.isEmpty() && j < n; j++) {
                        if (acc(collection.getClass().getMethod("getSeries", int.class)).invoke(collection, j) == series.get(0).getValue()) {
                            Paint p = (Paint) renderer.getClass().getMethod("getSeriesPaint", int.class).invoke(renderer, j);
                            Stroke s = (Stroke) renderer.getClass().getMethod("getSeriesStroke", int.class).invoke(renderer, j);
                            v[0] = SENTINEL.equals(p) ? "not restyled" : hex(p);
                            v[1] = s instanceof BasicStroke ? String.valueOf(((BasicStroke) s).getLineWidth()) : String.valueOf(s);
                        }
                    }
                    m.put(t, v);
                }
                out.set(m);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        return out.get();
    }

    static Object renderer(Object panel) throws Exception {
        Object chart = panel.getClass().getMethod("getChart").invoke(panel);
        Object plot = chart.getClass().getMethod("getXYPlot").invoke(chart);
        return plot.getClass().getMethod("getRenderer").invoke(plot);
    }

    static Method acc(Method m) {
        m.setAccessible(true);
        return m;
    }

    static String hex(Object p) {
        return p instanceof java.awt.Color ? String.format("#%06x", ((java.awt.Color) p).getRGB() & 0xffffff) : String.valueOf(p);
    }

    static String paints(Map<Structure, String> m) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Structure, String> e : m.entrySet()) {
            sb.append(e.getKey().getName()).append(" ").append(e.getValue()).append(" ");
        }
        return sb.toString().trim();
    }

    static String names(java.util.Collection<Structure> list) {
        List<String> n = new ArrayList<>();
        if (list != null) {
            for (Structure s : list) {
                n.add(s.getName());
            }
        }
        return n.toString();
    }

    static Object field(Object target, String name) throws Exception {
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(target);
            } catch (NoSuchFieldException next) {
                // the superclass's
            }
        }
        throw new NoSuchFieldException(name);
    }
}
