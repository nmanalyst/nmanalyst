package cz.caver.nma.gui;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.gui.rangeslider.RangeSlider;
import cz.caver.nma.NMAController;
import cz.caver.nma.NoRenderManager;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.awt.AWTEvent;
import java.awt.EventQueue;
import java.awt.Toolkit;
import java.awt.event.FocusEvent;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.JFormattedTextField;
import javax.swing.JLabel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.event.ChangeEvent;
import static org.junit.Assert.assertNotNull;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;
import sun.misc.Unsafe;

/**
 * The REAL NMATopComponent, allocated without its constructor (Unsafe.allocateInstance),
 * with the widgets the mode-range paths read built EXACTLY as initComponents builds them
 * (NMATopComponent.java 1168-1173 in an earlier build: RangeSlider maximum 106, minimum 7, lower 7, upper 33) and
 * as init() finishes them (676: the right label "max"; 674: initializeSpinners, which gives both spinner
 * models the slider's bounds). The structure has 1221 modes (the 4TPO outp result of the _H workspace).
 * The result is stored in the controller only when a test says so, so the order "window open, then the
 * workspace's NMA result arrives" can be replayed.
 */
final class NMATopComponentSliderMaximumFixture {

    static final int MODE_COUNT = 1221;

    static NMAController controller;
    static StructureController structureController;
    private static Unsafe unsafe;
    private static QuietEventQueue quietEventQueue;
    static final List<String> swallowedAt = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static int nextStructureId = 9700;

    static void install() throws Exception {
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
                Files.createTempDirectory(Paths.get(System.getProperty("java.io.tmpdir")), "nma-slider-maximum").toString());
        controller = new NMAController();
        // The events the handlers fire end in changedRenderManager: give it the shared stand-in.
        NoRenderManager.installOn(controller);
        structureController = Lookup.getDefault().lookup(StructureController.class);
        Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        unsafe = (Unsafe) theUnsafe.get(null);
        quietEventQueue = new QuietEventQueue();
        Toolkit.getDefaultToolkit().getSystemEventQueue().push(quietEventQueue);
    }

    static void uninstall() {
        if (quietEventQueue != null) {
            quietEventQueue.restore();
            quietEventQueue = null;
        }
    }

    final Structure structure;
    final NMAResult result;
    final List<NMA> modes = new ArrayList<>();
    final NMATopComponent topComponent;
    final RangeSlider slider;
    final JLabel maxLabel;
    JSpinner lowerSpinner;
    JSpinner upperSpinner;

    /**
     * The window as its constructor leaves it, BEFORE any structure exists (the window opened at start-up
     * today, 14:47:23). The structure exists and is the only active one, but its NMA result is NOT stored.
     */
    NMATopComponentSliderMaximumFixture() throws Exception {
        structure = new Structure();
        structure.setId(nextStructureId++);
        result = new NMAResult(1, structure);
        NMAs nmas = new NMAs(1, result, null);
        result.setNMAs(nmas);
        for (int i = 0; i < MODE_COUNT; i++) {
            modes.add(new NMA(i, i, nmas));
        }
        nmas.addAll(modes);
        controller.getGuiSateMapByStruct().put(structure, new GUIState());
        structureController.getActiveStructures().clear();
        structureController.getActiveStructures().add(structure);

        // initComponents 1168-1173 in an earlier build, the same values at 1167-1172 in another
        slider = new RangeSlider();
        slider.setMaximum(106);
        slider.setMinimum(7);
        slider.setLowerValue(7);
        slider.setUpperValue(33);
        // initComponents: the bundle text NMATopComponent.maxModeSlider1.text=10, then init() 676 sets "max"
        maxLabel = new JLabel("10");
        lowerSpinner = new JSpinner();
        upperSpinner = new JSpinner();

        topComponent = (NMATopComponent) unsafe.allocateInstance(NMATopComponent.class);
        set("nmaController", controller);
        set("structureController", structureController);
        set("modeRangeSlider", slider);
        set("maxModeSlider1", maxLabel);
        set("jLabel8", new JLabel("7"));
        set("modeRangeLowerSpinner", lowerSpinner);
        set("modeRangeUpperSpinner", upperSpinner);
        set("discontinuousFeedbackLabel", new JLabel());
        set("isTopComponentInit", new AtomicBoolean(false));
        set("panelBusy", Boolean.TRUE);
        set("maxModeValueByStruct", new HashMap<Structure, Integer>());
        // the wiring of initComponents 1175-1198
        slider.addChangeListener(e -> handler("modeRangeSliderStateChanged", ChangeEvent.class, e));
        lowerSpinner.addChangeListener(e -> handler("modeRangeLowerSpinnerStateChanged", ChangeEvent.class, e));
        upperSpinner.addChangeListener(e -> handler("modeRangeUpperSpinnerStateChanged", ChangeEvent.class, e));
        // init(): initializeSpinners (674) then the label (676)
        invoke("initializeSpinners", new Class<?>[0]);
        invoke("initTextLabel", new Class<?>[]{JLabel.class, String.class}, maxLabel, "max");
        flush();
    }

    /**
     * The NMA result arrives (NMAController 18707 in the workspace load, latestCompletedNMAResultMap.put).
     */
    void storeResult() {
        controller.storeLatestNMAResult(structure, result);
        controller.setNmaListByStruct(structure, modes);
    }

    /**
     * Makes a second structure active beside this one, so no single structure is selected
     * (NMAController.getSelectedStructure returns null). Undone by {@link #dispose}.
     */
    void addSecondActiveStructure() {
        Structure second = new Structure();
        second.setId(nextStructureId++);
        structureController.getActiveStructures().add(second);
    }

    /**
     * Leaves only this fixture's structure active again.
     */
    void dispose() {
        structureController.getActiveStructures().clear();
    }

    /**
     * The controller's own batch-complete broadcast (NMAController.fireNMAResultBatchCompleteEvent, private,
     * called on the event thread when the deferred NMA events of a workspace load have been replayed),
     * with this window registered as a listener for the call, as init() registers it in the application.
     */
    void controllerFiresBatchComplete() throws Exception {
        Method fire = NMAController.class.getDeclaredMethod("fireNMAResultBatchCompleteEvent");
        fire.setAccessible(true);
        controller.registerListener(topComponent);
        try {
            SwingUtilities.invokeAndWait(() -> {
                try {
                    fire.invoke(controller);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
        } finally {
            controller.removeListener(topComponent);
        }
        flush();
    }

    // ---- the private methods of the real class ----
    void setMaxModeValueToSliderAndLabel() throws Exception {
        invoke("setMaxModeValueToSliderAndLabel", new Class<?>[]{Structure.class}, structure);
        flush();
    }

    void syncSliderFromActiveSelection() throws Exception {
        invoke("syncSliderFromActiveSelection", new Class<?>[]{Structure.class}, structure);
        flush();
    }

    /**
     * What NMATopComponent.structureAdded does for a single structure (6798-6812 in an earlier build): the maximum,
     * then the default memo 7..33 when none exists.
     */
    void structureAddedMaximumAndMemo() throws Exception {
        setMaxModeValueToSliderAndLabel();
        if (controller.getInitialLowerSliderValueMapByStruct().get(structure) == null
                || controller.getInitialUpperSliderValueMapByStruct().get(structure) == null) {
            controller.getInitialLowerSliderValueMapByStruct().put(structure, slider.getMinimum());
            controller.getInitialUpperSliderValueMapByStruct().put(structure, 33);
        }
    }

    /**
     * Makes the given displayed mode numbers the structure's active set (no event), as a list or a
     * header gesture leaves it before the combination-changed handler syncs the slider.
     */
    void setActive(int... displayed) {
        if (controller.getActiveCombinationByStruct(structure) != null) {
            controller.removeActiveCombination(structure, false);
        }
        if (controller.getActiveModeByStruct(structure) != null) {
            controller.removeModeInActiveModeStructMap(structure, false);
        }
        if (displayed.length == 1) {
            controller.setActiveModeByStruct(structure, modes.get(displayed[0] - 1), false);
            return;
        }
        LinkedHashSet<NMA> members = new LinkedHashSet<>();
        for (int d : displayed) {
            members.add(modes.get(d - 1));
        }
        controller.setActiveCombinationByStruct(structure,
                new NMACombination(controller.generateNMACombinationId(), structure, members, java.awt.Color.CYAN),
                false, false);
    }

    void setActiveRange(int lower, int upper) {
        int[] d = new int[upper - lower + 1];
        for (int i = 0; i < d.length; i++) {
            d[i] = lower + i;
        }
        setActive(d);
    }

    /**
     * Types {@code text} into the upper spinner's field and presses Enter (JFormattedTextField's commit
     * action = commitEdit), then moves the focus away (processFocusEvent FOCUS_LOST, the JDK's own
     * COMMIT_OR_REVERT handler). Returns what happened at each step.
     */
    String typeIntoUpperSpinner(String text) throws Exception {
        return typeInto(upperSpinner, text);
    }

    String typeIntoLowerSpinner(String text) throws Exception {
        return typeInto(lowerSpinner, text);
    }

    private String typeInto(JSpinner spinner, String text) throws Exception {
        JFormattedTextField field = ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField();
        StringBuilder what = new StringBuilder();
        field.setText(text);
        try {
            field.commitEdit();
            what.append("Enter: committed");
        } catch (ParseException e) {
            what.append("Enter: rejected (").append(e.getMessage()).append(")");
        }
        flush();
        what.append(", field then reads '").append(field.getText()).append("'");
        Method focus = java.awt.Component.class.getDeclaredMethod("processFocusEvent", FocusEvent.class);
        focus.setAccessible(true);
        Method ftfFocus = JFormattedTextField.class.getDeclaredMethod("processFocusEvent", FocusEvent.class);
        ftfFocus.setAccessible(true);
        ftfFocus.invoke(field, new FocusEvent(field, FocusEvent.FOCUS_LOST));
        flush();
        what.append("; focus lost: field reads '").append(field.getText()).append("', spinner value ")
                .append(spinner.getValue());
        return what.toString();
    }

    /**
     * The up arrow of the upper spinner: JSpinner's arrow button sets model.getNextValue() when it is
     * not null (BasicSpinnerUI.ArrowButtonHandler).
     */
    String upperArrowUp() throws Exception {
        Object next = upperSpinner.getModel().getNextValue();
        if (next != null) {
            upperSpinner.setValue(next);
        }
        flush();
        return "getNextValue() = " + next + ", spinner value " + upperSpinner.getValue();
    }

    // ---- state ----
    String widgets() {
        SpinnerNumberModel lm = (SpinnerNumberModel) lowerSpinner.getModel();
        SpinnerNumberModel um = (SpinnerNumberModel) upperSpinner.getModel();
        return "label '" + maxLabel.getText() + "', slider min " + slider.getMinimum() + " max " + slider.getMaximum()
                + " thumbs [" + slider.getLowerValue() + ", " + slider.getUpperValue() + "] (upper thumb at "
                + String.format("%.4f", (slider.getUpperValue() - slider.getMinimum())
                        / (double) (slider.getMaximum() - slider.getMinimum()))
                + " of the track), spinners [" + lowerSpinner.getValue() + ", " + upperSpinner.getValue()
                + "], spinner models lower [" + lm.getMinimum() + ".." + lm.getMaximum() + "] upper ["
                + um.getMinimum() + ".." + um.getMaximum() + "]";
    }

    String activeModes() {
        Set<Integer> active = new TreeSet<>();
        NMACombination combination = controller.getActiveCombinationByStruct(structure);
        NMA single = controller.getActiveModeByStruct(structure);
        if (single != null) {
            active.add(single.getNumber() + 1);
        } else if (combination != null) {
            for (NMA nma : combination.getNmaSet()) {
                active.add(nma.getNumber() + 1);
            }
        }
        return runs(active);
    }

    String memoAndControllerRange() {
        java.util.Map.Entry<Integer, Integer> r = controller.getModeRangeSliderValue(structure);
        return "memo [" + controller.getInitialLowerSliderValueMapByStruct().get(structure) + ", "
                + controller.getInitialUpperSliderValueMapByStruct().get(structure) + "], controller slider range "
                + (r == null ? "null" : "[" + r.getKey() + ", " + r.getValue() + "]");
    }

    String warning() throws Exception {
        JLabel l = (JLabel) get("discontinuousFeedbackLabel");
        return l.isVisible() ? "'" + l.getText() + "'" : "hidden";
    }

    static String runs(Collection<Integer> numbers) {
        if (numbers.isEmpty()) {
            return "(none)";
        }
        StringBuilder text = new StringBuilder();
        int start = -1;
        int previous = -1;
        for (int number : new TreeSet<>(numbers)) {
            if (start < 0) {
                start = previous = number;
            } else if (number == previous + 1) {
                previous = number;
            } else {
                text.append(text.length() > 0 ? "," : "").append(start == previous ? "" + start : start + "-" + previous);
                start = previous = number;
            }
        }
        text.append(text.length() > 0 ? "," : "").append(start == previous ? "" + start : start + "-" + previous);
        return text.toString();
    }

    // ---- reflection ----
    void set(String field, Object value) throws Exception {
        Field f = NMATopComponent.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(topComponent, value);
    }

    Object get(String field) throws Exception {
        Field f = NMATopComponent.class.getDeclaredField(field);
        f.setAccessible(true);
        return f.get(topComponent);
    }

    Object invoke(String name, Class<?>[] types, Object... arguments) throws Exception {
        Method m = NMATopComponent.class.getDeclaredMethod(name, types);
        m.setAccessible(true);
        try {
            return m.invoke(topComponent, arguments);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof Exception) {
                throw (Exception) e.getCause();
            }
            throw e;
        }
    }

    private void handler(String name, Class<?> type, Object argument) {
        try {
            invoke(name, new Class<?>[]{type}, argument);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    static void flush() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    private static final class QuietEventQueue extends EventQueue {

        @Override
        protected void dispatchEvent(AWTEvent event) {
            try {
                super.dispatchEvent(event);
            } catch (Throwable t) {
                StackTraceElement[] where = t.getStackTrace();
                swallowedAt.add(t.getClass().getSimpleName() + " at " + (where.length > 0 ? where[0] : "?"));
            }
        }

        void restore() {
            pop();
        }
    }
}
