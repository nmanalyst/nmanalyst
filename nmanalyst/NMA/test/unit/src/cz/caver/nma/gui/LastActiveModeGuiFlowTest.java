package cz.caver.nma.gui;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.gui.rangeslider.RangeSlider;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import javax.swing.DefaultListModel;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.ListSelectionListener;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;
import sun.misc.Unsafe;

/**
 * The GUI half of the rule that the last active mode cannot be removed: what the Mode Selection list and the controller
 * look like after the user empties the list, with the REAL NMATopComponent.handleTestListSelValueChanged (private,
 * reached by reflection on a component allocated without its constructor and given real Swing widgets) wired to a
 * real JList exactly as the component's own listener is: the listener calls handleTestListSelValueChanged for the
 * structure and is removed and re-added by withTestListSelListenerDisabled.
 * <p>
 * The list holds the modes 7 to 106 (NMA.getNumber() 6 to 105), as getAllModesForAllAvailableModeList builds it.
 * Mode 8 is number 7, list index 1.
 * <p>
 * Current behaviour (16415518a and da12c25ab): the list empties and stays empty, the set is empty. With the guard in
 * NMAController.userClearedSelection the SAME NMATopComponent code (no edit) re-selects the list from the active set,
 * because handleTestListSelValueChanged runs updateSharedListSelection and syncSliderFromActiveSelection after it.
 */
public class LastActiveModeGuiFlowTest {

    private static NMAController controller;

    @BeforeClass
    public static void installControllersWithoutBootingTheModuleSystem() throws Exception {
        MockServices.setServices(
                Configuration.class,
                LogController.class,
                StructureController.class,
                DynamicsController.class,
                TunnelController.class,
                WorkspaceControllerImpl.class);
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        assertNotNull("Configuration service did not install", configuration);
        configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR,
                Files.createTempDirectory("nma-gui-flow-test").toString());
        controller = new NMAController();
    }

    private static int nextStructureId = 9900;

    private Structure structure;
    private List<NMA> allModes;
    private List<NMA> listModes;
    private NMATopComponent component;
    private JList<NMA> list;
    private DefaultListModel<NMA> listModel;
    private RangeSlider slider;
    private JSpinner lower;
    private JSpinner upper;
    private JLabel warning;

    private static void set(Object target, Class<?> owner, String name, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    @Before
    public void componentOnAStructureWithHundredAndSixModes() throws Exception {
        structure = new Structure();
        structure.setId(nextStructureId++);
        NMAResult result = new NMAResult(1, structure);
        NMAs nmas = new NMAs(1, result, null);
        allModes = new ArrayList<>();
        for (int i = 0; i < 106; i++) {
            allModes.add(new NMA(i, i, nmas));
        }
        controller.setNmaListByStruct(structure, allModes);
        controller.getGuiSateMapByStruct().put(structure, new cz.caver.nma.gui.GUIState());

        listModes = new ArrayList<>(allModes.subList(6, 106));
        listModel = new DefaultListModel<>();
        for (NMA mode : listModes) {
            listModel.addElement(mode);
        }
        list = new JList<>(listModel);

        slider = new RangeSlider();
        slider.setMinimum(1);
        slider.setMaximum(106);
        ModeRangeSliderWriter.setRange(slider, 7, 106);
        lower = new JSpinner(new SpinnerNumberModel(7, 1, 106, 1));
        upper = new JSpinner(new SpinnerNumberModel(106, 1, 106, 1));
        warning = new JLabel();

        Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        component = (NMATopComponent) ((Unsafe) theUnsafe.get(null)).allocateInstance(NMATopComponent.class);
        set(component, NMATopComponent.class, "nmaController", controller);
        set(component, NMATopComponent.class, "testListSel", list);
        set(component, NMATopComponent.class, "testListSelModel", listModel);
        set(component, NMATopComponent.class, "modeRangeSlider", slider);
        set(component, NMATopComponent.class, "modeRangeLowerSpinner", lower);
        set(component, NMATopComponent.class, "modeRangeUpperSpinner", upper);
        set(component, NMATopComponent.class, "discontinuousFeedbackLabel", warning);
        set(component, NMATopComponent.class, "maxModeSlider1", new JLabel("max"));

        // The component's own listener, statement for statement (NMATopComponent 435-446), with the
        // structure fixed: it is what withTestListSelListenerDisabled removes and re-adds.
        final Method handle = NMATopComponent.class.getDeclaredMethod("handleTestListSelValueChanged", Structure.class);
        handle.setAccessible(true);
        ListSelectionListener listener = evt -> {
            if (!evt.getValueIsAdjusting()) {
                try {
                    handle.invoke(component, structure);
                } catch (Exception e) {
                    throw new RuntimeException(e.getCause() != null ? e.getCause() : e);
                }
            }
        };
        set(component, NMATopComponent.class, "testListSelSelectionListener", listener);
        list.addListSelectionListener(listener);
    }

    private NMA mode(int displayed) {
        return allModes.get(displayed - 1);
    }

    private int indexOf(int displayed) {
        return listModes.indexOf(mode(displayed));
    }

    private Set<Integer> activeModes() {
        Set<Integer> active = new TreeSet<>();
        for (NMA nma : controller.getActiveModes(structure)) {
            active.add(nma.getNumber() + 1);
        }
        return active;
    }

    private Set<Integer> marks() {
        Set<Integer> marked = new TreeSet<>();
        for (NMA nma : controller.getNmaListByStruct(structure)) {
            if (nma.isSelected()) {
                marked.add(nma.getNumber() + 1);
            }
        }
        return marked;
    }

    private static void quietly(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            StackTraceElement[] trace = cause.getStackTrace();
            boolean fromEventFiring = cause instanceof NullPointerException && trace.length > 0
                    && (trace[0].getMethodName().startsWith("changed") || trace[0].getMethodName().startsWith("fire"));
            if (!fromEventFiring) {
                throw e;
            }
        }
    }

    /** Runs a list change with the component's listener removed, as withTestListSelListenerDisabled does. */
    private void withTheListenerDetached(Runnable change) {
        ListSelectionListener attached = (ListSelectionListener) getListener();
        list.removeListSelectionListener(attached);
        try {
            change.run();
        } finally {
            list.addListSelectionListener(attached);
        }
    }

    private void makeSingleModeActiveAndSelectedInTheList(int displayed) {
        quietly(() -> controller.setActiveModeByStruct(structure, mode(displayed), false));
        withTheListenerDetached(() -> list.setSelectedIndex(indexOf(displayed)));
    }

    private Object getListener() {
        try {
            Field field = NMATopComponent.class.getDeclaredField("testListSelSelectionListener");
            field.setAccessible(true);
            return field.get(component);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void ctrlClickOnTheLastSelectedItemLeavesTheModeActiveAndSelected() {
        makeSingleModeActiveAndSelectedInTheList(8);
        assertArrayEquals(new int[]{indexOf(8)}, list.getSelectedIndices());

        // The gesture: ctrl/Cmd-click on the selected item removes it from the selection.
        quietly(() -> list.removeSelectionInterval(indexOf(8), indexOf(8)));

        assertEquals("the active set", new TreeSet<>(Arrays.asList(8)), activeModes());
        assertArrayEquals("the list is re-selected from the active set by the caller's own updateSharedListSelection",
                new int[]{indexOf(8)}, list.getSelectedIndices());
        assertEquals("the header mark", new TreeSet<>(Arrays.asList(8)), marks());
        assertEquals("the controller's memo of the list", new TreeSet<>(Arrays.asList(indexOf(8))),
                new TreeSet<>(controller.getTestListSelIndexSetByStruct(structure)));
        assertEquals("the slider shows the span of the active set", 8, slider.getLowerValue());
        assertEquals(8, slider.getUpperValue());
    }

    @Test
    public void optionClickOnTheHeaderOfTheLastActiveModeLeavesTheModeActiveMarkedAndSelected() {
        makeSingleModeActiveAndSelectedInTheList(8);

        // NMA.toggleSelect flips the flag; NMA.onSelectionChanged -> synchronizeListSelectionForNMA then removes
        // the list item with the listener attached (NMAController 26415). Both effects, in that order.
        mode(8).setSelected(false, true);
        quietly(() -> list.removeSelectionInterval(indexOf(8), indexOf(8)));

        assertEquals(new TreeSet<>(Arrays.asList(8)), activeModes());
        assertArrayEquals(new int[]{indexOf(8)}, list.getSelectedIndices());
        assertEquals("the flag the click flipped is written back", new TreeSet<>(Arrays.asList(8)), marks());
    }

    @Test
    public void removingANonLastMemberStillWorks() {
        // modes 8 and 9 active (combination of 2), then the header of 9 is Option-clicked: 8 stays as a single mode
        LinkedHashSetHolder.activateCombination(controller, structure, mode(8), mode(9));
        withTheListenerDetached(() -> list.setSelectedIndices(new int[]{indexOf(8), indexOf(9)}));

        mode(9).setSelected(false, true);
        quietly(() -> list.removeSelectionInterval(indexOf(9), indexOf(9)));

        assertEquals("the guard acts only on the LAST member", new TreeSet<>(Arrays.asList(8)), activeModes());
        assertArrayEquals(new int[]{indexOf(8)}, list.getSelectedIndices());
        assertEquals(new TreeSet<>(Arrays.asList(8)), marks());
    }

    /** Small helper so the test file needs no extra imports for the combination. */
    private static final class LinkedHashSetHolder {

        static void activateCombination(NMAController controller, Structure structure, NMA... members) {
            java.util.LinkedHashSet<NMA> set = new java.util.LinkedHashSet<>(Arrays.asList(members));
            controller.setActiveCombinationByStruct(structure,
                    new cz.caver.nma.model.NMACombination(controller.generateNMACombinationId(), structure, set,
                            java.awt.Color.CYAN), false, false);
        }
    }
}
