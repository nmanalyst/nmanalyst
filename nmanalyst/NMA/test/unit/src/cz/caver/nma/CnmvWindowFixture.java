package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.gui.CombineNMATopComponent;
import cz.caver.nma.gui.SingleNMATopComponent;
import cz.caver.nma.model.IncompleteDataException;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.awt.event.ActionEvent;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.SwingUtilities;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;
import org.openide.windows.TopComponent;
import sun.misc.Unsafe;

/**
 * The REAL {@link CombineNMATopComponent}, allocated WITHOUT its constructor ({@code Unsafe.allocateInstance}), over a
 * REAL {@link NMAController} found by lookup, as {@link GateScanLookup} finds it. Only what the column-order paths read
 * is set: the controller, the combo's model, a real JComboBox on it wired to the private handler as
 * {@code initComponents} wires it. "Building" the window runs its private {@code initColumnOrderCombo}, the part of the
 * constructor that writes the order.
 * <p>
 * The chart on screen is one structure ("outp", the only active one), its active tunnel, a COMBINE dataset whose one
 * item carries the six-mode combination, and a gate-scan table whose provenance matches them, so the window's own
 * {@code hasUsableGateScanTable} passes. The window manager returns the window under "CombineNMATopComponent" only
 * while {@link #CNMV} holds it, and an SNMV window under "SingleNMATopComponent" only while {@link #SNMV} holds one.
 * <p>
 * Do NOT run the JVM with {@code -Djava.awt.headless=true}: {@code NMAController.<init>} then ends the JVM.
 */
final class CnmvWindowFixture {

    static final String STRUCTURE = "outp";
    static final String TUNNEL = "tun_cl_025_1";
    static final int CAVER_ID = 25;
    static final int[] SIX = {11, 33, 61, 63, 69, 130};
    static final String MODE_NUMBER = "Mode number";
    static final String GATE_OPENING = "Gate opening (rank)";

    /**
     * A real controller that writes down every value given to the CNMV order flag.
     */
    public static final class RecordingController extends NMAController {

        final List<Boolean> orderWrites = new CopyOnWriteArrayList<>();

        @Override
        public void setCnmvOrderByGateOpening(boolean orderByGateOpening) {
            orderWrites.add(orderByGateOpening);
            super.setCnmvOrderByGateOpening(orderByGateOpening);
        }
    }

    /**
     * Knows the CNMV window while {@link #CNMV} holds one and the SNMV window while {@link #SNMV} holds one; everything
     * else as {@link StubWindowManager}.
     */
    public static final class CnmvWindowManager extends StubWindowManager {

        @Override
        public TopComponent findTopComponent(String tcID) {
            if ("CombineNMATopComponent".equals(tcID)) {
                return CNMV;
            }
            return "SingleNMATopComponent".equals(tcID) ? SNMV : super.findTopComponent(tcID);
        }
    }

    static volatile CombineNMATopComponent CNMV;
    static volatile SingleNMATopComponent SNMV;
    static RecordingController controller;
    static StructureController structureController;
    private static Unsafe unsafe;
    private static int nextStructureId = 9700;

    /**
     * Once per test class, from {@code @BeforeClass}.
     */
    static void install() throws Exception {
        MockServices.setServices(Configuration.class, LogController.class, StructureController.class,
                DynamicsController.class, TunnelController.class, WorkspaceControllerImpl.class,
                RecordingController.class, CnmvWindowManager.class);
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        assertNotNull("Configuration service did not install", configuration);
        configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR,
                Files.createTempDirectory("cnmv-order-test").toString());
        controller = (RecordingController) Lookup.getDefault().lookup(NMAController.class);
        assertNotNull(controller);
        assertTrue("GateScanLookup must find this controller", NMAController.getDefault() == controller);
        NoRenderManager.installOn(controller);
        structureController = Lookup.getDefault().lookup(StructureController.class);

        Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        unsafe = (Unsafe) theUnsafe.get(null);
    }

    // ---- one fixture per test ----
    final Structure structure;
    final Tunnel tunnel;
    final NMACombination combination;
    final List<Integer> repaints = new CopyOnWriteArrayList<>();

    /**
     * The chart on screen with a matching gate-scan table, the flag off, and no CNMV or SNMV window yet.
     */
    CnmvWindowFixture() throws Exception {
        CNMV = null;
        SNMV = null;
        controller.setCnmvOrderByGateOpening(false);

        structure = new Structure();
        structure.setId(nextStructureId++);
        structure.setName(STRUCTURE);
        structureController.getActiveStructures().clear();
        structureController.getActiveStructures().add(structure);

        tunnel = new FixedStructureTunnel(CAVER_ID, structure);
        tunnel.setName(TUNNEL);
        activeTunnels().put(structure, tunnel);

        LinkedHashSet<NMA> modes = new LinkedHashSet<>();
        for (int i = 0; i < SIX.length; i++) {
            modes.add(new FixedStructureNMA(i, SIX[i] - 1, structure));
        }
        combination = new NMACombination(1, structure, modes, null);
        showCombineChart();
        controller.setGateScanTableByStruct(structure, gateTable(TUNNEL, CAVER_ID));
        controller.orderWrites.clear();
    }

    /**
     * Puts a COMBINE dataset holding the six-mode combination on screen (what the chart-display step of a load does),
     * counting its repaints.
     */
    void showCombineChart() throws Exception {
        NMACombinationDataset dataset = new NMACombinationDataset() {
            @Override
            public void repaintJFreeChart() {
                repaints.add(1);
            }
        };
        NMADataItem item = new NMADataItem(0, null, 0, null, null, null);
        item.setModeCombination(combination);
        dataset.getDataItems().add(item);
        datasets().put(NMADataType.COMBINE, dataset);
    }

    static GateScanTable gateTable(String tunnelName, int caverId) {
        StorableGateScanProvenance prov = new StorableGateScanProvenance();
        prov.structure = STRUCTURE;
        prov.tunnelName = tunnelName;
        prov.tunnelCaverId = caverId;
        List<Integer> list = new ArrayList<>();
        for (int m : SIX) {
            list.add(m);
        }
        prov.modes = list;
        prov.gateSphereIndex = 50;
        return new GateScanTable(prov, Collections.<StorableGateScanRow>emptyList());
    }

    /**
     * Builds the CNMV window: allocates it, gives it the fields the order paths read, wires the combo to the private
     * handler, and runs the constructor's {@code initColumnOrderCombo}. The window manager then returns it.
     */
    CombineNMATopComponent buildWindow() throws Exception {
        CombineNMATopComponent window = (CombineNMATopComponent) unsafe.allocateInstance(CombineNMATopComponent.class);
        set(window, "nmaController", controller);
        DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>();
        set(window, "columnOrderComboBoxModel", model);
        JComboBox<String> combo = new JComboBox<>(model);
        set(window, "columnOrderComboBox", combo);
        combo.addActionListener(e -> invoke(window, "columnOrderComboBoxActionPerformed",
                new Class<?>[]{ActionEvent.class}, e));
        invoke(window, "initColumnOrderCombo", new Class<?>[0]);
        CNMV = window;
        return window;
    }

    /**
     * The user's choice in the combo, through the handler.
     */
    static void choose(CombineNMATopComponent window, String order) throws Exception {
        SwingUtilities.invokeAndWait(() -> window.columnOrderComboBoxModel.setSelectedItem(order));
        flush();
    }

    static Object selected(CombineNMATopComponent window) {
        return window.columnOrderComboBoxModel.getSelectedItem();
    }

    static Object lastValid(CombineNMATopComponent window) throws Exception {
        Field f = CombineNMATopComponent.class.getDeclaredField("lastValidColumnOrder");
        f.setAccessible(true);
        return f.get(window);
    }

    /**
     * A workspace load as NMAController.load runs it, with an empty workspace, then the event thread drained.
     */
    static void load() throws Exception {
        StorableNMAResultsAndActiveModes data = new StorableNMAResultsAndActiveModes();
        controller.load(data, null);
        flush();
        flush();
    }

    /**
     * Waits for what was posted to the AWT thread.
     */
    static void flush() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    void dispose() {
        structureController.getActiveStructures().clear();
        activeTunnels().remove(structure);
        controller.setGateScanTableByStruct(structure, null);
        datasets().remove(NMADataType.COMBINE);
        CNMV = null;
        SNMV = null;
    }

    // ---- reflection ----

    /**
     * An instance of the class allocated without running any constructor.
     */
    static <T> T allocate(Class<T> type) throws InstantiationException {
        return type.cast(unsafe.allocateInstance(type));
    }
    @SuppressWarnings("unchecked")
    private static Map<Structure, Tunnel> activeTunnels() {
        try {
            Field f = NMAController.class.getDeclaredField("activeTunnelByStruct");
            f.setAccessible(true);
            return (Map<Structure, Tunnel>) f.get(controller);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<Object, Object> datasets() {
        try {
            Field f = Class.forName("cz.caver.visualization.controllers.AbstractVisController")
                    .getDeclaredField("datasets");
            f.setAccessible(true);
            return (Map<Object, Object>) f.get(controller);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static void set(Object target, String field, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(field);
        f.setAccessible(true);
        f.set(target, value);
    }

    static Object invoke(Object target, String name, Class<?>[] types, Object... arguments) {
        try {
            Method m = target.getClass().getDeclaredMethod(name, types);
            m.setAccessible(true);
            return m.invoke(target, arguments);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * A mode that belongs to the structure without a normal-mode result behind it.
     */
    private static final class FixedStructureNMA extends NMA {

        private final Structure fixedStructure;

        FixedStructureNMA(int id, int number, Structure structure) throws IncompleteDataException {
            super(id, number, null);
            this.fixedStructure = structure;
        }

        @Override
        public Structure getStructure() {
            return fixedStructure;
        }
    }

    /**
     * A tunnel that belongs to the structure without a CAVER result behind it.
     */
    private static final class FixedStructureTunnel extends Tunnel {

        private final Structure fixedStructure;

        FixedStructureTunnel(int id, Structure structure) {
            super(id);
            this.fixedStructure = structure;
        }

        @Override
        public Structure getStructure() {
            return fixedStructure;
        }
    }
}
