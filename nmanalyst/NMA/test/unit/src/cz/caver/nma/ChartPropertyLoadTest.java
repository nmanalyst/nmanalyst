package cz.caver.nma;

import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StorableStructure;
import cz.caver.nma.gui.CombineNMAPanel;
import cz.caver.nma.gui.CombineNMATopComponent;
import cz.caver.nma.gui.SingleNMATopComponent;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import java.awt.event.ActionEvent;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.AbstractMap;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.SwingUtilities;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * A workspace load opens the SNMV and the CNMV each on the chart property it stored. Both windows rebuild their
 * property combo on several events of a load (the CNMV window's constructor and nmaResultAdded, the SNMV chart's
 * replacement), and a rebuild returns the combo, and through the combo's handler the controller, to SPHERE overlap, the
 * combo's first choice. The CNMV's settings step wrote the CNMV's property into the SNMV's.
 * <p>
 * Each load here runs the real {@code updateCombineChartSettings} and the real end of the load,
 * {@code updateUIAndActiveModes}; in between, the test does what the rest of a load does to the two combos: the
 * SNMV's own restore (which sets the controller) and the windows' rebuilds. The windows are the real ones, allocated
 * without their constructors, with the property combos wired to their handlers as {@code initComponents} wires them.
 */
public class ChartPropertyLoadTest {

    // The controller registers the properties when it is built, so they are read after the services are installed.
    private GenericProperty overlap;
    private GenericProperty radius;
    private GenericProperty radiusChange;

    private CnmvWindowFixture f;

    @BeforeClass
    public static void installServices() throws Exception {
        CnmvWindowFixture.install();
    }

    @Before
    public void chartOnScreen() throws Exception {
        overlap = prop(NMAPropertyID.SPHERE_OVERLAP);
        radius = prop(NMAPropertyID.SPHERE_RADIUS);
        radiusChange = prop(NMAPropertyID.SPHERE_RADIUS_CHANGE);
        f = new CnmvWindowFixture();
        CnmvWindowFixture.structureController.getStructures().add(f.structure);
        CnmvWindowFixture.controller.setSelGenericPropByStruct(f.structure, overlap);
        CnmvWindowFixture.controller.setSelGenericPropCombinedByStruct(f.structure, overlap);
    }

    @After
    public void dispose() {
        if (f != null) {
            CnmvWindowFixture.structureController.getStructures().remove(f.structure);
            f.dispose();
        }
    }

    /**
     * The CNMV's settings step puts the CNMV's property in the CNMV's place and leaves the SNMV's alone.
     */
    @Test
    public void theCnmvSettingsStepLeavesTheSnmvPropertyAlone() throws Exception {
        snmvRestore(overlap);
        cnmvSettingsStep(radiusChange.getName());

        assertSame(overlap, CnmvWindowFixture.controller.getSelGenericPropByStruct(f.structure));
        assertSame(radiusChange, CnmvWindowFixture.controller.getSelGenericPropCombinedByStruct(f.structure));
    }

    /**
     * Figure 2's pair (SNMV on SPHERE overlap, CNMV on SPHERE radius CHANGE), both windows there before the load.
     */
    @Test
    public void windowsBuiltBeforeTheLoadOpenOnTheStoredProperties() throws Exception {
        CombineNMATopComponent cnmv = cnmvWindow();
        SingleNMATopComponent snmv = snmvWindow();

        loadWithWindowsThere(cnmv, snmv, overlap, radiusChange);

        assertOpenOn(cnmv, snmv, overlap, radiusChange);
    }

    /**
     * Figure 2's pair, both windows built during the load, after the settings steps.
     */
    @Test
    public void windowsBuiltDuringTheLoadOpenOnTheStoredProperties() throws Exception {
        snmvRestore(overlap);
        cnmvSettingsStep(radiusChange.getName());
        CombineNMATopComponent cnmv = cnmvWindow();
        SingleNMATopComponent snmv = snmvWindow();
        endOfLoad(overlap.getName(), radiusChange.getName());

        assertOpenOn(cnmv, snmv, overlap, radiusChange);
    }

    /**
     * An SNMV stored on a property other than SPHERE overlap, both windows there before the load.
     */
    @Test
    public void theSnmvOpensOnItsOwnPropertyWithWindowsBuiltBefore() throws Exception {
        CombineNMATopComponent cnmv = cnmvWindow();
        SingleNMATopComponent snmv = snmvWindow();

        loadWithWindowsThere(cnmv, snmv, radiusChange, radius);

        assertOpenOn(cnmv, snmv, radiusChange, radius);
    }

    /**
     * An SNMV stored on a property other than SPHERE overlap, both windows built during the load.
     */
    @Test
    public void theSnmvOpensOnItsOwnPropertyWithWindowsBuiltDuring() throws Exception {
        snmvRestore(radiusChange);
        cnmvSettingsStep(radius.getName());
        CombineNMATopComponent cnmv = cnmvWindow();
        SingleNMATopComponent snmv = snmvWindow();
        endOfLoad(radiusChange.getName(), radius.getName());

        assertOpenOn(cnmv, snmv, radiusChange, radius);
    }

    /**
     * Apply 72's restore of a saved ranking still holds: the order stays "Gate opening (rank)", its flag is written
     * once, the displayed chart is the same, and the CNMV shows its stored property.
     */
    @Test
    public void aSavedRankingStillOpensRankedOnTheStoredProperty() throws Exception {
        CombineNMATopComponent cnmv = cnmvWindow();
        SingleNMATopComponent snmv = snmvWindow();
        Object shown = CnmvWindowFixture.controller.getDataset(NMADataType.COMBINE);
        CnmvWindowFixture.controller.orderWrites.clear();

        snmvRestore(overlap);
        cnmvSettingsStep(radiusChange.getName());
        rebuild(cnmv);
        rebuild(snmv);
        SwingUtilities.invokeAndWait(CnmvWindowFixture.controller::showSavedCnmvGateOpeningOrder);
        CnmvWindowFixture.flush();
        assertEquals(CnmvWindowFixture.GATE_OPENING, CnmvWindowFixture.selected(cnmv));

        endOfLoad(overlap.getName(), radiusChange.getName());

        assertEquals(CnmvWindowFixture.GATE_OPENING, CnmvWindowFixture.selected(cnmv));
        assertTrue(CnmvWindowFixture.controller.isCnmvOrderByGateOpening());
        assertEquals(Arrays.asList(true), CnmvWindowFixture.controller.orderWrites);
        assertSame(shown, CnmvWindowFixture.controller.getDataset(NMADataType.COMBINE));
        assertOpenOn(cnmv, snmv, overlap, radiusChange);
    }

    /**
     * Showing the SNMV's stored property leaves its sort and its ranking as the load set them.
     */
    @Test
    public void theSnmvSortAndRankingAreLeftAsTheLoadSetThem() throws Exception {
        CombineNMATopComponent cnmv = cnmvWindow();
        SingleNMATopComponent snmv = snmvWindow();
        NMAController controller = CnmvWindowFixture.controller;
        controller.setSorting(true);
        controller.setSortingByAverageOverlap(true);
        controller.setColoringByAverageOverlap(true);
        try {
            Object ranking = controller.getReturnSortedMapByStruct(f.structure);

            loadWithWindowsThere(cnmv, snmv, radiusChange, radius);

            assertOpenOn(cnmv, snmv, radiusChange, radius);
            assertTrue(controller.isSorting());
            assertTrue(controller.isSortingByAverageOverlap());
            assertEquals(NMAController.HeaderColorMode.AVG_OVERLAP, controller.getHeaderColorMode());
            assertSame(ranking, controller.getReturnSortedMapByStruct(f.structure));
        } finally {
            controller.setSorting(false);
            controller.setSortingByAverageOverlap(false);
            controller.setColoringByAverageOverlap(false);
        }
    }

    /**
     * A workspace storing SPHERE overlap for both opens as before, and the end of the load repaints nothing.
     */
    @Test
    public void theSamePropertyForBothLoadsAsBefore() throws Exception {
        CombineNMATopComponent cnmv = cnmvWindow();
        SingleNMATopComponent snmv = snmvWindow();
        snmvRestore(overlap);
        cnmvSettingsStep(overlap.getName());
        rebuild(cnmv);
        rebuild(snmv);
        int repaints = f.repaints.size();

        endOfLoad(overlap.getName(), overlap.getName());

        assertOpenOn(cnmv, snmv, overlap, overlap);
        assertEquals(repaints, f.repaints.size());
    }

    /**
     * No stored SNMV property and a stored CNMV property that is not one of the CNMV's choices: nothing changes.
     */
    @Test
    public void nothingUsableStoredChangesNothing() throws Exception {
        CombineNMATopComponent cnmv = cnmvWindow();
        SingleNMATopComponent snmv = snmvWindow();
        String notAChoice = prop(NMAPropertyID.AMPLITUDE).getName();

        snmvRestore(overlap);
        cnmvSettingsStep(notAChoice);
        rebuild(cnmv);
        rebuild(snmv);
        endOfLoad(null, notAChoice);

        assertOpenOn(cnmv, snmv, overlap, overlap);
    }

    // ---- a load ----

    /**
     * The settings steps, the windows' rebuilds the load causes, then the end of the load.
     */
    private void loadWithWindowsThere(CombineNMATopComponent cnmv, SingleNMATopComponent snmv,
            GenericProperty snmvStored, GenericProperty cnmvStored) throws Exception {
        snmvRestore(snmvStored);
        cnmvSettingsStep(cnmvStored.getName());
        rebuild(cnmv);
        rebuild(snmv);
        endOfLoad(snmvStored.getName(), cnmvStored.getName());
    }

    /**
     * What the SNMV's own restore does (updateChartSettings, then configureChartProperties): the controller only.
     */
    private void snmvRestore(GenericProperty stored) {
        CnmvWindowFixture.controller.setSelGenericPropByStruct(f.structure, stored);
    }

    private void cnmvSettingsStep(String stored) throws Exception {
        StorableCombineNMAChart chart = new StorableCombineNMAChart();
        chart.chartComboBoxString = stored;
        call("updateCombineChartSettings", new Class<?>[]{StorableCombineNMAChart.class, Structure.class,
                com.caversoft.tunnel.model.Tunnel.class}, chart, f.structure, f.tunnel);
        CnmvWindowFixture.flush();
    }

    /**
     * The end of a load: updateUIAndActiveModes for the one structure, with the two stored charts and no active modes.
     */
    private void endOfLoad(String snmvStored, String cnmvStored) throws Exception {
        StorableStructure key = new StorableStructure();
        StorableNMAResultsAndActiveModes data = new StorableNMAResultsAndActiveModes();
        data.nmaCharts = new HashMap<>();
        data.combineNmaCharts = new HashMap<>();
        data.activeStorableModes = new HashMap<>();
        data.activeStorableCombinations = new HashMap<>();
        StorableNMAChart snmvChart = new StorableNMAChart();
        snmvChart.chartComboBoxString = snmvStored;
        data.nmaCharts.put(key, snmvChart);
        StorableCombineNMAChart cnmvChart = new StorableCombineNMAChart();
        cnmvChart.chartComboBoxString = cnmvStored;
        data.combineNmaCharts.put(key, cnmvChart);
        Set<Map.Entry<StorableStructure, Structure>> withResult
                = Collections.<Map.Entry<StorableStructure, Structure>>singleton(
                        new AbstractMap.SimpleEntry<>(key, f.structure));
        call("updateUIAndActiveModes", new Class<?>[]{StorableNMAResultsAndActiveModes.class, Set.class, Set.class},
                data, withResult, Collections.<Structure>emptySet());
        CnmvWindowFixture.flush();
        CnmvWindowFixture.flush();
    }

    private void assertOpenOn(CombineNMATopComponent cnmv, SingleNMATopComponent snmv,
            GenericProperty snmvProperty, GenericProperty cnmvProperty) {
        assertSame("SNMV combo", snmvProperty, snmv.chartComboBoxModel.getSelectedItem());
        assertSame("SNMV property", snmvProperty, CnmvWindowFixture.controller.getSelGenericPropByStruct(f.structure));
        assertSame("CNMV combo", cnmvProperty, cnmv.combinedChartComboBoxModel.getSelectedItem());
        assertSame("CNMV property", cnmvProperty,
                CnmvWindowFixture.controller.getSelGenericPropCombinedByStruct(f.structure));
    }

    // ---- the windows ----

    /**
     * The CNMV window with its order combo (the fixture's) and its property combo, then its constructor's rebuild.
     */
    private CombineNMATopComponent cnmvWindow() throws Exception {
        CombineNMATopComponent window = f.buildWindow();
        DefaultComboBoxModel<GenericProperty> model = new DefaultComboBoxModel<>();
        CnmvWindowFixture.set(window, "combinedChartComboBoxModel", model);
        JComboBox<GenericProperty> combo = new JComboBox<>(model);
        CnmvWindowFixture.set(window, "combinedChartComboBox", combo);
        combo.addActionListener(e -> CnmvWindowFixture.invoke(window, "combinedChartComboBoxActionPerformed",
                new Class<?>[]{ActionEvent.class}, e));
        CnmvWindowFixture.set(window, "includeRigidWallMotionCheckBox", new JCheckBox());
        CnmvWindowFixture.set(window, "compositionButton", new JButton());
        CnmvWindowFixture.set(window, "combineNMAPanel1", CnmvWindowFixture.allocate(QuietPanel.class));
        CnmvWindowFixture.set(window, "structureController", CnmvWindowFixture.structureController);
        rebuild(window);
        return window;
    }

    /**
     * The SNMV window with its property combo, then a rebuild of the combo.
     */
    private SingleNMATopComponent snmvWindow() throws Exception {
        SingleNMATopComponent window = CnmvWindowFixture.allocate(SingleNMATopComponent.class);
        CnmvWindowFixture.set(window, "nmaController", CnmvWindowFixture.controller);
        DefaultComboBoxModel<GenericProperty> model = new DefaultComboBoxModel<>();
        CnmvWindowFixture.set(window, "chartComboBoxModel", model);
        JComboBox<GenericProperty> combo = new JComboBox<>(model);
        CnmvWindowFixture.set(window, "chartComboBox", combo);
        combo.addActionListener(e -> CnmvWindowFixture.invoke(window, "chartComboBoxActionPerformed",
                new Class<?>[]{ActionEvent.class}, e));
        CnmvWindowFixture.set(window, "includeRigidWallMotionCheckBox", new JCheckBox());
        CnmvWindowFixture.SNMV = window;
        rebuild(window);
        return window;
    }

    /**
     * The CNMV's rebuild: refreshComboBoxes(true), as its constructor and its NMA listeners run it.
     */
    private static void rebuild(CombineNMATopComponent window) throws Exception {
        SwingUtilities.invokeAndWait(() -> window.refreshComboBoxes(true));
    }

    /**
     * The SNMV's rebuild of its property combo, the part of refreshComboBoxes(true) that sets the property.
     */
    private void rebuild(SingleNMATopComponent window) throws Exception {
        SwingUtilities.invokeAndWait(() -> CnmvWindowFixture.invoke(window, "updateChartPropertyComboBox",
                new Class<?>[]{Structure.class}, f.structure));
    }

    /**
     * A chart panel whose repaint does nothing: allocated without its constructor, it has no AWT state to paint with.
     */
    static final class QuietPanel extends CombineNMAPanel {

        @Override
        public void repaint() {
        }
    }

    private static GenericProperty prop(NMAPropertyID id) {
        return (GenericProperty) PropertyController_OLD.getDefault().getProperty(id);
    }

    private static void call(String name, Class<?>[] types, Object... arguments) throws Exception {
        Method m = NMAController.class.getDeclaredMethod(name, types);
        m.setAccessible(true);
        try {
            m.invoke(CnmvWindowFixture.controller, arguments);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(e.getCause());
        }
    }
}
