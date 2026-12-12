package cz.caver.nma;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.gui.CombineNMAPanel;
import cz.caver.nma.gui.CombineNMAPlot;
import cz.caver.nma.gui.CombineNMATopComponent;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.MissingResourceException;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.SwingUtilities;
import org.jfree.chart.JFreeChart;
import org.openide.util.NbBundle;
import static org.junit.Assert.assertEquals;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The Combine NMA window's empty chart area says what Compute Combined Mode Chart waits for (round BZ apply 264, C; check
 * 265 found a user following the guide stopped with no reason given): while the bar is inert, the area names the first
 * condition not met and what to do, in the order a user meets them: the structure's computed modes, an active tunnel,
 * two modes or more in the active combination, a combined property. With all four met, the bar is enabled as before and
 * the area shows its own text again. The window's own code (CnmvWindowFixture's window, its bar, property box and chart
 * area as fields), the controller's own maps holding each condition.
 */
public class CombineNmaEmptyStateTest {

    private CnmvWindowFixture f;
    private CombineNMATopComponent window;
    private JButton bar;
    private JComboBox<GenericProperty> box;
    private EmptyPlot plot;

    @BeforeClass
    public static void install() throws Exception {
        CnmvWindowFixture.install();
    }

    /** The window with its bar, its property box and an empty chart area showing the area's own text; no condition met. */
    @Before
    public void emptyWindow() throws Exception {
        f = new CnmvWindowFixture();
        window = f.buildWindow();
        bar = new JButton();
        box = new JComboBox<>();
        CnmvWindowFixture.set(window, "compositionButton", bar);
        CnmvWindowFixture.set(window, "combinedChartComboBox", box);
        plot = CnmvWindowFixture.allocate(EmptyPlot.class);
        plot.setNoDataMessage(chartText());
        JFreeChart chart = CnmvWindowFixture.allocate(JFreeChart.class);
        CnmvWindowFixture.set(chart, "plot", plot);
        EmptyPanel panel = CnmvWindowFixture.allocate(EmptyPanel.class);
        panel.shownChart = chart;
        CnmvWindowFixture.set(window, "combineNMAPanel1", panel);
        tunnel(false);
    }

    @After
    public void dispose() throws Exception {
        if (f == null) {
            return;  // the fixture failed before it was made: its own failure is the one to see (review F7)
        }
        modes(false);
        combination(0);
        property(false);
        if (f != null) {
            f.dispose();
        }
    }

    @Test
    public void noModesNamesTheModesFirst() throws Exception {
        assertEquals("nothing met: the area names the structure's modes", text("waitsForModes"), refreshed());
        assertEquals("the bar inert", false, bar.isEnabled());
    }

    @Test
    public void noActiveTunnelNamesTheTunnelList() throws Exception {
        modes(true);
        assertEquals("modes, no active tunnel: the area names the tunnel list", text("waitsForTunnel"), refreshed());
        assertEquals("the bar inert", false, bar.isEnabled());
    }

    /** Fewer than two modes selected: no active combination (a combination holds two modes or more, its constructor's rule). */
    @Test
    public void fewerThanTwoModesNamesTwoModes() throws Exception {
        modes(true);
        tunnel(true);
        combination(0);
        assertEquals("modes, a tunnel, no combination of two modes: the area asks for two modes", text("waitsForTwoModes"),
                refreshed());
        assertEquals("the bar inert", false, bar.isEnabled());
    }

    @Test
    public void noPropertyNamesTheProperty() throws Exception {
        modes(true);
        tunnel(true);
        combination(2);
        assertEquals("modes, a tunnel, two modes, no property: the area names the property", text("waitsForProperty"), refreshed());
        assertEquals("the bar inert", false, bar.isEnabled());
        // the property box is inert too while no property is set: the text must not send the user to it (review F4)
        assertEquals("the property box inert", false, box.isEnabled());
        assertEquals("the text asks for nothing the inert box would take", false, text("waitsForProperty").contains("Please choose"));
        // the text approved on card R319 (apply 265, E): the user selects the modes again, and the window then sets one
        assertEquals("the fourth text", "There are no data items to display: no property is set for this structure yet."
                + " Please select the modes again in the Normal Mode Analysis panel; this window then sets one.",
                text("waitsForProperty"));
    }

    /** A text another step put in the area stays while the bar is inert (only the area's own text and the four change). */
    @Test
    public void anotherStepsTextStays() throws Exception {
        plot.setNoDataMessage("Computing the combined chart...");
        assertEquals("another step's text", "Computing the combined chart...", refreshed());
        assertEquals("the bar inert", false, bar.isEnabled());
    }

    /** No single structure selected: the area keeps its own text (it names no structure's condition). */
    @Test
    public void noSingleStructureKeepsTheAreasText() throws Exception {
        modes(true);
        String named = refreshed();
        CnmvWindowFixture.structureController.getActiveStructures().clear();
        assertEquals("one structure, then none", java.util.Arrays.asList(text("waitsForTunnel"), chartText()),
                java.util.Arrays.asList(named, refreshed()));
    }

    /** All four met after the area named one: the bar enabled as before, the area's own text back. */
    @Test
    public void allFourMetEnableTheBarAsBefore() throws Exception {
        modes(true);
        String waited = refreshed();
        tunnel(true);
        combination(2);
        property(true);
        List<String> seen = new ArrayList<>();
        seen.add("before: " + waited);
        seen.add("after: " + refreshed());
        seen.add("bar enabled: " + bar.isEnabled());
        List<String> expected = new ArrayList<>();
        expected.add("before: " + text("waitsForTunnel"));
        expected.add("after: " + chartText());
        expected.add("bar enabled: true");
        assertEquals("the area and the bar once all four are met", expected, seen);
    }

    // ---------------------------------------------------------------- the conditions, in the controller's own maps

    private void modes(boolean computed) throws Exception {
        Map<Structure, NMAResult> latest = map("latestCompletedNMAResultMap");
        if (computed) {
            latest.put(f.structure, CnmvWindowFixture.allocate(NMAResult.class));
        } else {
            latest.remove(f.structure);
        }
    }

    private void tunnel(boolean active) throws Exception {
        Map<Structure, Tunnel> tunnels = map("activeTunnelByStruct");
        if (active) {
            tunnels.put(f.structure, f.tunnel);
        } else {
            tunnels.remove(f.structure);
        }
    }

    /** The active combination of the fixture's first modes (none for 0). */
    private void combination(int modes) throws Exception {
        Map<Structure, NMACombination> active = map("activeCombinationStructMap");
        if (modes == 0) {
            active.remove(f.structure);
            return;
        }
        LinkedHashSet<NMA> first = new LinkedHashSet<>();
        for (NMA m : f.combination.getNmaSet()) {
            if (first.size() < modes) {
                first.add(m);
            }
        }
        active.put(f.structure, new NMACombination(2, f.structure, first, null));
    }

    private void property(boolean chosen) throws Exception {
        Map<Structure, GenericProperty> properties = map("selPropChartCombinedMapByStruct");
        if (chosen) {
            properties.put(f.structure,
                    (GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_OVERLAP));
        } else {
            properties.remove(f.structure);
        }
    }

    @SuppressWarnings("unchecked")
    private static <K, V> Map<K, V> map(String name) throws Exception {
        Field field = NMAController.class.getDeclaredField(name);
        field.setAccessible(true);
        return (Map<K, V>) field.get(CnmvWindowFixture.controller);
    }

    // ---------------------------------------------------------------- the area

    /** The bar's own refresh, on the screen's thread; then the area's text. */
    private String refreshed() throws Exception {
        SwingUtilities.invokeAndWait(() -> window.setTunnelAnalysisGUIEnabled(true));
        return plot.getNoDataMessage();
    }

    /** The Bundle's text for the key, or a mark that the Bundle has no such line. */
    private static String text(String key) {
        try {
            return NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent." + key);
        } catch (MissingResourceException e) {
            return "(no Bundle line CombineNMATopComponent." + key + ")";
        }
    }

    /** The empty chart area's own text, as its plot sets it before any chart. */
    private static String chartText() {
        return "There are no data items to display, please either compute some data first or select the correct structure"
                + " context.";
    }

    /** Allocated without a constructor: only its text is read and written (its notify flag off: no listener called). */
    static final class EmptyPlot extends CombineNMAPlot {

        EmptyPlot() {
            super(null);
        }
    }

    /** Allocated without a constructor: only its chart is read. */
    static final class EmptyPanel extends CombineNMAPanel {

        JFreeChart shownChart;

        @Override
        public JFreeChart getChart() {
            return shownChart;
        }
    }
}
