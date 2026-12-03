package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import cz.caver.nma.model.NMAResult;
import java.awt.BasicStroke;
import java.awt.Paint;
import java.awt.Stroke;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The Fluctuation Chart in Comparative Mode, without the aligned view, with four structures with modes and
 * fluctuations, each in its own colouring: every active structure's series keeps its own structure's colour, made
 * prominent (thicker, brighter) as one active structure's is, and two structures never share a series colour.
 * Before, with two or more active, every active series took the colour of one structure (the controller's previous
 * structure), so they could not be told apart. The real window (its own constructor), the real controller, structures
 * read from a file with modes and fluctuations computed; the paints and widths read from the chart's renderer.
 * The path it covers: no structure colouring controller holds these structures, so every colour comes from the
 * chart's index palette, and each state is drawn by the chart's own full rebuild. The real colouring controller and
 * the states reached by the structure controller's events are FluctuationSeriesStatesTest's.
 */
public class FluctuationSeriesColoursTest {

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
    public void everyActiveStructureKeepsItsOwnSeriesColour() throws Exception {
        List<Structure> four = new ArrayList<>();
        for (String name : new String[]{"fc_one", "fc_two", "fc_three", "fc_four"}) {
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
            NetworkFixture.nma.setIsStructuralAlignmentToggle(false);
            NetworkFixture.nma.isComparativeModeFlucts = true;
            AtomicReference<Object> window = new AtomicReference<>();
            SwingUtilities.invokeAndWait(() -> window.set(FluctuationWindows.track(new cz.caver.nma.gui.fluctuation.FluctuationTopComponent())));
            Object panel = field(window.get(), "fluctuationPanel1");

            // each structure alone active: its series and every other one's, as drawn today
            Map<Structure, Map<Structure, String>> alone = new LinkedHashMap<>();
            for (Structure s : four) {
                alone.put(s, drawn(panel, four, s));
            }
            StringBuilder record = new StringBuilder();
            for (Map.Entry<Structure, Map<Structure, String>> e : alone.entrySet()) {
                record.append(e.getKey().getName()).append(" alone active: ").append(e.getValue()).append("; ");
            }
            System.out.println("FLUCTCOLOURS|one active|" + record);
            // one active: the active structure prominent (width 3), the others thin (width 1), each its own colour
            for (Structure s : four) {
                for (Structure t : four) {
                    String w = alone.get(s).get(t);
                    assertTrue("with " + s.getName() + " alone active, " + t.getName() + "'s series is " + w,
                            w.endsWith(s == t ? " width 3.0" : " width 1.0"));
                }
            }
            for (List<Structure> active : Arrays.asList(four.subList(0, 2), four)) {
                Map<Structure, String> now = drawn(panel, four, active.toArray(new Structure[0]));
                System.out.println("FLUCTCOLOURS|" + active.size() + " active|" + now);
                Set<String> paints = new HashSet<>();
                for (Structure t : four) {
                    String want = active.contains(t) ? alone.get(t).get(t) : alone.get(active.get(0)).get(t);
                    assertEquals("with " + names(active) + " active, " + t.getName() + "'s series", want, now.get(t));
                    paints.add(now.get(t).substring(0, now.get(t).indexOf(" width")));
                }
                assertEquals("with " + names(active) + " active, four structures share series colours: " + now, 4, paints.size());
            }
        } finally {
            NetworkFixture.nma.isComparativeModeFlucts = false;
            // none active before the removals (the harness's renderer has no renderable for them, as in a removal of an
            // active structure)
            SwingUtilities.invokeAndWait(() -> RoundTrip.structures.clearActiveStructures());
            for (Structure s : four) {
                NetworkFixture.close(s);
            }
        }
    }

    /** The chart rebuilt (the panel's own recompute, on the event thread) with these active: each structure's series' paint and width. */
    private static Map<Structure, String> drawn(Object panel, List<Structure> four, Structure... active) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            RoundTrip.structures.clearActiveStructures();
            RoundTrip.structures.setActiveStructure(active[0]);
            for (int i = 1; i < active.length; i++) {
                RoundTrip.structures.addActiveStructure(active[i]);
            }
        });
        Method recompute = panel.getClass().getDeclaredMethod("recomputeDatasetWithLock", Boolean.class);
        recompute.setAccessible(true);
        AtomicReference<Exception> failed = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                recompute.invoke(panel, Boolean.TRUE);
            } catch (Exception e) {
                failed.set(e);
            }
        });
        if (failed.get() != null) {
            throw failed.get();
        }
        SwingUtilities.invokeAndWait(() -> {
        });
        Object chart = panel.getClass().getMethod("getChart").invoke(panel);
        Object plot = chart.getClass().getMethod("getXYPlot").invoke(chart);
        Object renderer = plot.getClass().getMethod("getRenderer").invoke(plot);
        Object collection = field(panel, "mainCollection");
        @SuppressWarnings("unchecked")
        Map<Structure, List<Map.Entry<Long, Object>>> byStruct = (Map<Structure, List<Map.Entry<Long, Object>>>) field(panel, "seriesByStruct");
        Map<Structure, String> out = new LinkedHashMap<>();
        for (Structure t : four) {
            List<Map.Entry<Long, Object>> series = byStruct.get(t);
            assertTrue("no series for " + t.getName(), series != null && !series.isEmpty());
            Object key = series.get(0).getValue().getClass().getMethod("getKey").invoke(series.get(0).getValue());
            int index = (Integer) collection.getClass().getMethod("indexOf", Comparable.class).invoke(collection, key);
            assertTrue("the series of " + t.getName() + " is not drawn", index >= 0);
            Paint p = (Paint) renderer.getClass().getMethod("getSeriesPaint", int.class).invoke(renderer, index);
            Stroke s = (Stroke) renderer.getClass().getMethod("getSeriesStroke", int.class).invoke(renderer, index);
            String paint = p instanceof java.awt.Color ? String.format("#%06x", ((java.awt.Color) p).getRGB() & 0xffffff) : String.valueOf(p);
            out.put(t, paint + " width " + (s instanceof BasicStroke ? ((BasicStroke) s).getLineWidth() : s));
        }
        return out;
    }

    private static String names(List<Structure> list) {
        List<String> n = new ArrayList<>();
        for (Structure s : list) {
            n.add(s.getName());
        }
        return n.toString();
    }

    private static Object field(Object target, String name) throws Exception {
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
