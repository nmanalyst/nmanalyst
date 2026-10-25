package cz.caver.nma;

import com.caversoft.structure.Structure;
import com.thoughtworks.xstream.XStream;
import com.thoughtworks.xstream.converters.reflection.FieldDictionary;
import com.thoughtworks.xstream.converters.reflection.PureJavaReflectionProvider;
import com.thoughtworks.xstream.io.xml.DomDriver;
import cz.caver.nma.gui.CombineNMATopComponent;
import cz.caver.workspace.impl.migration.PersistentFieldKeySorter;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.List;
import javax.swing.SwingUtilities;
import javax.xml.parsers.DocumentBuilderFactory;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * A workspace keeps the CNMV's "Gate opening (rank)" order and opens in it.
 * <p>
 * The order is written into {@link StorableCombineNMAChart#columnOrder} only when the chart is ranked and its gate-scan
 * table is written with it; "Mode number" is a null field, which XStream does not write, so such a file carries
 * nothing an older build does not know. At load, the chart-display step asks the CNMV window to show the saved
 * ranking, and the window does so only when a gate-scan table vouches for the chart on screen.
 * <p>
 * What the test cannot drive is the display step itself (it reads the binary chart file); it calls the controller
 * method that step calls, after a real {@code NMAController.load} and with the chart put on screen as that step puts
 * it.
 */
public class CnmvColumnOrderWorkspaceTest {

    private CnmvWindowFixture f;

    @BeforeClass
    public static void installServices() throws Exception {
        CnmvWindowFixture.install();
    }

    @Before
    public void chartOnScreen() throws Exception {
        f = new CnmvWindowFixture();
    }

    @After
    public void dispose() {
        if (f != null) {
            f.dispose();
        }
    }

    // =====================================================================
    // T1, T2: the stored field
    // =====================================================================
    private static XStream xstream() {
        // DomDriver, not the default XPP3 driver: xmlpull is not on the test classpath, and the driver is irrelevant
        // to what is asserted.
        XStream xs = new XStream(new DomDriver());
        xs.processAnnotations(StorableCombineNMAChart.class);
        return xs;
    }

    @Test
    public void theRankingSurvivesAWriteAndARead() {
        StorableCombineNMAChart chart = new StorableCombineNMAChart();
        chart.chartComboBoxString = "SPHERE RADIUS CHANGE";
        chart.amplitude = 5f;
        chart.columnOrder = StorableCombineNMAChart.COLUMN_ORDER_GATE_OPENING;

        String xml = xstream().toXML(chart);
        assertTrue(xml, xml.contains("<columnOrder>" + StorableCombineNMAChart.COLUMN_ORDER_GATE_OPENING
                + "</columnOrder>"));

        StorableCombineNMAChart read = (StorableCombineNMAChart) xstream().fromXML(xml);
        assertEquals(StorableCombineNMAChart.COLUMN_ORDER_GATE_OPENING, read.columnOrder);
        assertTrue(NMAController.savedInGateOpeningOrder(read));
    }

    /**
     * The workspace writes with the field order the build generates from the type's {@code fieldOrder}
     * (META-INF/workspace.xml, read by WorkspaceControllerImpl), through PersistentFieldKeySorter, which refuses a
     * field it is not given: the new field is listed there and written, in last place.
     */
    @Test
    public void theWorkspacesFieldOrderAcceptsTheField() throws Exception {
        List<String> fieldOrder = generatedFieldOrder("06346663-913d-4e09-87a0-64f64677d22a");
        assertNotNull("no generated field order for StorableCombineNMAChart", fieldOrder);
        assertEquals("columnOrder", fieldOrder.get(fieldOrder.size() - 1));
        PersistentFieldKeySorter sorter = new PersistentFieldKeySorter();
        sorter.registerFieldOrder(StorableCombineNMAChart.class, fieldOrder);
        XStream xs = new XStream(new PureJavaReflectionProvider(new FieldDictionary(sorter)), new DomDriver());
        xs.processAnnotations(StorableCombineNMAChart.class);
        StorableCombineNMAChart chart = new StorableCombineNMAChart();
        chart.gateScanRows = new ArrayList<>();
        chart.columnOrder = StorableCombineNMAChart.COLUMN_ORDER_GATE_OPENING;

        String xml = xs.toXML(chart);

        assertTrue(xml, xml.indexOf("<columnOrder>") > xml.indexOf("<gateScanRows"));
    }

    /**
     * The field order of the workspace type {@code uuid} in the META-INF/workspace.xml files on the class path.
     */
    private static List<String> generatedFieldOrder(String uuid) throws Exception {
        Enumeration<URL> files = CnmvColumnOrderWorkspaceTest.class.getClassLoader()
                .getResources("META-INF/workspace.xml");
        while (files.hasMoreElements()) {
            Document document;
            try (InputStream in = files.nextElement().openStream()) {
                document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(in);
            }
            NodeList types = document.getElementsByTagName("type");
            for (int i = 0; i < types.getLength(); i++) {
                Element type = (Element) types.item(i);
                NodeList uuids = type.getElementsByTagName("uuid");
                if (uuids.getLength() > 0 && uuid.equals(uuids.item(0).getTextContent().trim())) {
                    List<String> order = new ArrayList<>();
                    NodeList fields = type.getElementsByTagName("field");
                    for (int j = 0; j < fields.getLength(); j++) {
                        order.add(fields.item(j).getTextContent().trim());
                    }
                    return order;
                }
            }
        }
        return null;
    }

    /**
     * "Mode number" writes no element, so the file is what a build without the field writes and reads.
     */
    @Test
    public void modeNumberWritesNoElement() {
        StorableCombineNMAChart chart = new StorableCombineNMAChart();
        chart.chartComboBoxString = "SPHERE OVERLAP";
        chart.amplitude = 5f;

        String xml = xstream().toXML(chart);
        assertFalse(xml, xml.contains("columnOrder"));
    }

    /**
     * A workspace written before the field existed carries no such node: the field reads as null and nothing is
     * restored, even when the chart holds gate rows.
     */
    @Test
    public void aWorkspaceWithoutTheFieldRestoresNothing() {
        String legacy
                = "<cz.caver.nma.StorableCombineNMAChart>"
                + "  <cursorPosition>0.0</cursorPosition>"
                + "  <chartComboBoxString>SPHERE OVERLAP</chartComboBoxString>"
                + "  <amplitude>5.0</amplitude>"
                + "  <conformerAmplitude>5.0</conformerAmplitude>"
                + "</cz.caver.nma.StorableCombineNMAChart>";

        StorableCombineNMAChart read = (StorableCombineNMAChart) xstream().fromXML(legacy);

        assertNull(read.columnOrder);
        assertFalse(NMAController.savedInGateOpeningOrder(read));

        read.gateScanProvenance = new StorableGateScanProvenance();
        read.gateScanRows = new ArrayList<>();
        assertFalse("gate rows alone do not rank the chart", NMAController.savedInGateOpeningOrder(read));
        assertFalse(NMAController.savedInGateOpeningOrder(null));
    }

    // =====================================================================
    // T3: the save decision
    // =====================================================================
    @Test
    public void theRankingIsStoredOnlyWhenOnAndTheTableIsWritten() {
        GateScanTable table = CnmvWindowFixture.gateTable(CnmvWindowFixture.TUNNEL, CnmvWindowFixture.CAVER_ID);
        assertEquals(StorableCombineNMAChart.COLUMN_ORDER_GATE_OPENING,
                NMAController.cnmvColumnOrderToStore(true, table));
        assertNull(NMAController.cnmvColumnOrderToStore(false, table));
        assertNull(NMAController.cnmvColumnOrderToStore(true, null));
        assertNull(NMAController.cnmvColumnOrderToStore(false, null));
    }

    // =====================================================================
    // T4: the window, built before the load and during it
    // =====================================================================
    private static void showSavedOrder() throws Exception {
        SwingUtilities.invokeAndWait(() -> CnmvWindowFixture.controller.showSavedCnmvGateOpeningOrder());
        CnmvWindowFixture.flush();
    }

    private void assertRanked(CombineNMATopComponent window) throws Exception {
        assertEquals(CnmvWindowFixture.GATE_OPENING, CnmvWindowFixture.selected(window));
        assertEquals(CnmvWindowFixture.GATE_OPENING, CnmvWindowFixture.lastValid(window));
        assertTrue(CnmvWindowFixture.controller.isCnmvOrderByGateOpening());
    }

    private void assertModeNumber(CombineNMATopComponent window) throws Exception {
        assertEquals(CnmvWindowFixture.MODE_NUMBER, CnmvWindowFixture.selected(window));
        assertEquals(CnmvWindowFixture.MODE_NUMBER, CnmvWindowFixture.lastValid(window));
        assertFalse(CnmvWindowFixture.controller.isCnmvOrderByGateOpening());
    }

    @Test
    public void aWindowBuiltBeforeTheLoadShowsTheSavedRanking() throws Exception {
        CombineNMATopComponent window = f.buildWindow();

        CnmvWindowFixture.load();
        f.showCombineChart();
        CnmvWindowFixture.controller.orderWrites.clear();
        f.repaints.clear();
        showSavedOrder();

        assertRanked(window);
        assertEquals("one write, through no handler", Arrays.asList(true), CnmvWindowFixture.controller.orderWrites);
        assertFalse("the chart is redrawn in the new order", f.repaints.isEmpty());
    }

    @Test
    public void aWindowBuiltDuringTheLoadShowsTheSavedRanking() throws Exception {
        CnmvWindowFixture.load();
        CombineNMATopComponent window = f.buildWindow();
        f.showCombineChart();
        showSavedOrder();

        assertRanked(window);
    }

    @Test
    public void withoutAMatchingTableNothingChanges() throws Exception {
        CombineNMATopComponent window = f.buildWindow();
        CnmvWindowFixture.load();
        f.showCombineChart();
        CnmvWindowFixture.controller.setGateScanTableByStruct(f.structure,
                CnmvWindowFixture.gateTable("tun_cl_001_1", 1));
        CnmvWindowFixture.controller.orderWrites.clear();

        showSavedOrder();

        assertModeNumber(window);
        assertTrue(CnmvWindowFixture.controller.orderWrites.isEmpty());

        CnmvWindowFixture.controller.setGateScanTableByStruct(f.structure, null);
        showSavedOrder();
        assertModeNumber(window);
        assertTrue(CnmvWindowFixture.controller.orderWrites.isEmpty());
    }

    @Test
    public void withoutAWindowNothingChanges() throws Exception {
        CnmvWindowFixture.load();
        f.showCombineChart();
        CnmvWindowFixture.controller.orderWrites.clear();

        showSavedOrder();

        assertFalse(CnmvWindowFixture.controller.isCnmvOrderByGateOpening());
        assertTrue(CnmvWindowFixture.controller.orderWrites.isEmpty());
    }

    // =====================================================================
    // T5: one structure
    // =====================================================================
    @Test
    public void withNoSelectedStructureNothingIsRestored() throws Exception {
        CombineNMATopComponent window = f.buildWindow();
        CnmvWindowFixture.load();
        f.showCombineChart();
        CnmvWindowFixture.structureController.getActiveStructures().clear();

        showSavedOrder();

        assertModeNumber(window);
    }

    @Test
    public void withTwoStructuresNothingIsRestored() throws Exception {
        CombineNMATopComponent window = f.buildWindow();
        CnmvWindowFixture.load();
        f.showCombineChart();
        Structure other = new Structure();
        other.setId(9699);
        other.setName("1z8o");
        CnmvWindowFixture.structureController.getActiveStructures().add(other);

        showSavedOrder();

        assertModeNumber(window);
    }

    // =====================================================================
    // T6: a ranked workspace loaded twice in a row stays ranked
    // =====================================================================
    @Test
    public void aRankedWorkspaceLoadedTwiceStaysRanked() throws Exception {
        CombineNMATopComponent window = f.buildWindow();
        CnmvWindowFixture.controller.orderWrites.clear();

        CnmvWindowFixture.load();
        f.showCombineChart();
        showSavedOrder();
        assertRanked(window);

        CnmvWindowFixture.load();
        f.showCombineChart();
        showSavedOrder();
        assertRanked(window);

        assertEquals("reset, restore, reset, restore", Arrays.asList(false, true, false, true),
                CnmvWindowFixture.controller.orderWrites);
    }
}
