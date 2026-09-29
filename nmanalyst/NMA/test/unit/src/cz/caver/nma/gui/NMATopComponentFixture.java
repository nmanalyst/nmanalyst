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
import java.awt.event.MouseEvent;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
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
 * The REAL {@link NMATopComponent}, allocated WITHOUT its constructor ({@code Unsafe.allocateInstance}),
 * over a REAL {@link NMAController} (built as in the other controller tests: six mock services, a
 * temporary CAVER_HOME_DIR). Only the fields the mode-range slider paths read are set: a real
 * {@link RangeSlider}, two real {@link JSpinner}s wired to the same private handlers as
 * {@code initComponents}, the controllers, a label and two flags. The private handlers are then
 * driven through the widgets' own events (a drag, a typed spinner value) or by reflection.
 * <p>
 * The AWT thread gets a queue that swallows the exceptions of the {@code invokeLater} blocks the
 * handlers post: they refresh widgets this fixture does not have, and they come after every
 * statement the tests look at. The controller records what the handlers do to the active set.
 * <p>
 * Do NOT run the JVM with {@code -Djava.awt.headless=true}: {@code NMAController.<init>} then ends the
 * JVM (the renderer's display manager exits when it finds no display).
 */
final class NMATopComponentFixture {

    static final int MODE_COUNT = 106;
    static final int FIRST_SHOWN = 7;

    /**
     * A real controller that also writes down what is done to the active set.
     */
    static final class TracingController extends NMAController {

        final List<String> calls = new ArrayList<>();
        int headerMarkRefreshes;
        int firedSets;

        @Override
        public void setActiveCombinationByStruct(Structure struct, NMACombination combination, boolean fireEvent,
                boolean isFromWorkspace) {
            super.setActiveCombinationByStruct(struct, combination, fireEvent, isFromWorkspace);
            if (combination != null && combination.getNmaSet().size() > 1) {
                calls.add("set combination " + runs(displayed(combination)) + " (" + combination.getNmaSet().size()
                        + " modes), event " + (fireEvent ? "fired" : "not fired") + "; header marks now " + marks(struct));
                if (fireEvent) {
                    firedSets++;
                }
            }
        }

        @Override
        public void setActiveModeByStruct(Structure struct, NMA nma, boolean isActiveNmaChangedFired) {
            super.setActiveModeByStruct(struct, nma, isActiveNmaChangedFired);
            calls.add("set single mode " + (nma.getNumber() + 1) + ", event " + (isActiveNmaChangedFired ? "fired" : "not fired")
                    + "; header marks now " + marks(struct));
            if (isActiveNmaChangedFired) {
                firedSets++;
            }
        }

        /**
         * The displayed numbers of the modes whose header carries the mark (NMA.selected).
         */
        private String marks(Structure struct) {
            Set<Integer> marked = new TreeSet<>();
            List<NMA> listed = getNmaListByStruct(struct);
            if (listed != null) {
                for (NMA nma : listed) {
                    if (nma.isSelected()) {
                        marked.add(nma.getNumber() + 1);
                    }
                }
            }
            return runs(marked);
        }

        @Override
        public void refreshHeaderMarks(Structure struct) {
            headerMarkRefreshes++;
            super.refreshHeaderMarks(struct);
        }

        void forget() {
            calls.clear();
            headerMarkRefreshes = 0;
            firedSets = 0;
        }
    }

    static TracingController controller;
    static StructureController structureController;
    private static Unsafe unsafe;
    private static QuietEventQueue quietEventQueue;
    /**
     * Where the exceptions of the runnables posted with invokeLater came from (for the traces).
     */
    static final List<String> swallowedAt = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static int nextStructureId = 9800;

    /**
     * Once per test class, from {@code @BeforeClass}.
     */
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
                Files.createTempDirectory("nma-slider-test").toString());

        controller = new TracingController();
        // The events the handlers fire end in changedRenderManager: give it the shared stand-in.
        NoRenderManager.installOn(controller);
        structureController = Lookup.getDefault().lookup(StructureController.class);

        Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        unsafe = (Unsafe) theUnsafe.get(null);

        quietEventQueue = new QuietEventQueue();
        Toolkit.getDefaultToolkit().getSystemEventQueue().push(quietEventQueue);
    }

    /**
     * Once per test class, from {@code @AfterClass}.
     */
    static void uninstall() {
        if (quietEventQueue != null) {
            quietEventQueue.restore();
            quietEventQueue = null;
        }
        if (controller != null) {
            controller.isComparativeModeFlucts = false;
        }
    }

    // ---- one fixture per test ----
    final Structure structure;
    final List<NMA> modes = new ArrayList<>();
    final NMATopComponent topComponent;
    final RangeSlider slider;
    final JSpinner lowerSpinner;
    final JSpinner upperSpinner;

    /**
     * A structure with {@value #MODE_COUNT} modes, every mode from {@value #FIRST_SHOWN} shown, all of them
     * active; the slider and both spinners show that range and so does the memo.
     */
    NMATopComponentFixture() throws Exception {
        structure = newStructure();
        slider = new RangeSlider();
        slider.setMinimum(FIRST_SHOWN);
        slider.setMaximum(MODE_COUNT);
        ModeRangeSliderWriter.setRange(slider, FIRST_SHOWN, MODE_COUNT);
        lowerSpinner = new JSpinner(new SpinnerNumberModel(FIRST_SHOWN, FIRST_SHOWN, MODE_COUNT, 1));
        upperSpinner = new JSpinner(new SpinnerNumberModel(MODE_COUNT, FIRST_SHOWN, MODE_COUNT, 1));

        topComponent = (NMATopComponent) unsafe.allocateInstance(NMATopComponent.class);
        set(topComponent, "nmaController", controller);
        set(topComponent, "structureController", structureController);
        set(topComponent, "modeRangeSlider", slider);
        set(topComponent, "modeRangeLowerSpinner", lowerSpinner);
        set(topComponent, "modeRangeUpperSpinner", upperSpinner);
        set(topComponent, "discontinuousFeedbackLabel", new JLabel());
        set(topComponent, "isTopComponentInit", new AtomicBoolean(false));
        set(topComponent, "panelBusy", Boolean.TRUE);
        // The wiring of NMATopComponent.initComponents: slider change, the two spinners' changes.
        slider.addChangeListener(e -> handler("modeRangeSliderStateChanged", ChangeEvent.class, e));
        lowerSpinner.addChangeListener(e -> handler("modeRangeLowerSpinnerStateChanged", ChangeEvent.class, e));
        upperSpinner.addChangeListener(e -> handler("modeRangeUpperSpinnerStateChanged", ChangeEvent.class, e));

        controller.setActiveCombinationByStruct(structure, combination(structure, modes, FIRST_SHOWN, MODE_COUNT), false, false);
        controller.getInitialLowerSliderValueMapByStruct().put(structure, FIRST_SHOWN);
        controller.getInitialUpperSliderValueMapByStruct().put(structure, MODE_COUNT);
        flush();
        controller.forget();
    }

    /**
     * A structure the controller knows with all its modes; the only active one of the structure controller.
     */
    private Structure newStructure() throws Exception {
        Structure created = new Structure();
        created.setId(nextStructureId++);
        NMAResult result = new NMAResult(1, created);
        NMAs nmas = new NMAs(1, result, null);
        result.setNMAs(nmas);
        for (int i = 0; i < MODE_COUNT; i++) {
            modes.add(new NMA(i, i, nmas));
        }
        nmas.addAll(modes);
        controller.storeLatestNMAResult(created, result);
        controller.setNmaListByStruct(created, modes);
        controller.getGuiSateMapByStruct().put(created, new cz.caver.nma.gui.GUIState());
        structureController.getActiveStructures().clear();
        structureController.getActiveStructures().add(created);
        return created;
    }

    /**
     * Leaves the shared controllers as the test found them. Call it from {@code @After}.
     */
    void dispose() {
        structureController.getStructures().remove(structure);
        controller.getFluctMapRawByMode(structure).clear();
        controller.isComparativeModeFlucts = false;
    }

    // ---- reflection ----
    static void set(Object target, String field, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(field);
        f.setAccessible(true);
        f.set(target, value);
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

    // ---- the user's gestures ----
    /**
     * Waits for the runnables the handlers posted to the AWT thread.
     */
    static void flush() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    /**
     * A drag of the lower thumb, as the mouse does it: press, the first adjusting event, the moves, the release.
     */
    void dragLowerThumbTo(int lower) throws Exception {
        press();
        slider.setValueIsAdjusting(true);
        slider.setLowerValue((slider.getLowerValue() + lower) / 2);
        slider.setLowerValue(lower);
        slider.setValueIsAdjusting(false);
        flush();
    }

    void dragUpperThumbTo(int upper) throws Exception {
        press();
        slider.setValueIsAdjusting(true);
        slider.setUpperValue((slider.getUpperValue() + upper) / 2);
        slider.setUpperValue(upper);
        slider.setValueIsAdjusting(false);
        flush();
    }

    void press() {
        handler("modeRangeSliderMousePressed", MouseEvent.class,
                new MouseEvent(slider, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, 5, 5, 1, false));
    }

    void typeLower(int value) throws Exception {
        lowerSpinner.setValue(value);
        flush();
    }

    void typeUpper(int value) throws Exception {
        upperSpinner.setValue(value);
        flush();
    }

    /**
     * Puts the widgets, the memo and the active set on lower..upper, as a finished user action would,
     * without any handler running: the slider is written with the listeners removed.
     */
    void showRange(int lower, int upper) throws Exception {
        for (javax.swing.event.ChangeListener l : slider.getChangeListeners()) {
            slider.removeChangeListener(l);
        }
        ModeRangeSliderWriter.setRange(slider, lower, upper);
        slider.addChangeListener(e -> handler("modeRangeSliderStateChanged", ChangeEvent.class, e));
        for (javax.swing.event.ChangeListener l : lowerSpinner.getChangeListeners()) {
            lowerSpinner.removeChangeListener(l);
        }
        for (javax.swing.event.ChangeListener l : upperSpinner.getChangeListeners()) {
            upperSpinner.removeChangeListener(l);
        }
        lowerSpinner.setValue(lower);
        upperSpinner.setValue(upper);
        lowerSpinner.addChangeListener(e -> handler("modeRangeLowerSpinnerStateChanged", ChangeEvent.class, e));
        upperSpinner.addChangeListener(e -> handler("modeRangeUpperSpinnerStateChanged", ChangeEvent.class, e));
        setActive(lower, upper);
        controller.getInitialLowerSliderValueMapByStruct().put(structure, lower);
        controller.getInitialUpperSliderValueMapByStruct().put(structure, upper);
        flush();
        controller.forget();
    }

    /**
     * Makes lower..upper the active set of the structure (no event).
     */
    void setActive(int lower, int upper) {
        if (controller.getActiveCombinationByStruct(structure) != null) {
            controller.removeActiveCombination(structure, false);
        }
        if (controller.getActiveModeByStruct(structure) != null) {
            controller.removeModeInActiveModeStructMap(structure, false);
        }
        if (lower == upper) {
            controller.setActiveModeByStruct(structure, modes.get(lower - 1), false);
        } else {
            controller.setActiveCombinationByStruct(structure, combination(structure, modes, lower, upper), false, false);
        }
    }

    // ---- reading the state ----
    static NMACombination combination(Structure of, List<NMA> allModes, int firstDisplayed, int lastDisplayed) {
        LinkedHashSet<NMA> members = new LinkedHashSet<>();
        for (int d = firstDisplayed; d <= lastDisplayed; d++) {
            members.add(allModes.get(d - 1));
        }
        return new NMACombination(controller.generateNMACombinationId(), of, members, java.awt.Color.CYAN);
    }

    static Set<Integer> displayed(NMACombination combination) {
        Set<Integer> numbers = new TreeSet<>();
        for (NMA nma : combination.getNmaSet()) {
            numbers.add(nma.getNumber() + 1);
        }
        return numbers;
    }

    /**
     * The active set of {@code of} as displayed mode numbers, runs written compactly ("30-106", "10-12,20").
     */
    static String activeModes(Structure of) {
        Set<Integer> active = new TreeSet<>();
        NMACombination combination = controller.getActiveCombinationByStruct(of);
        NMA single = controller.getActiveModeByStruct(of);
        if (single != null) {
            active.add(single.getNumber() + 1);
        } else if (combination != null) {
            active.addAll(displayed(combination));
        }
        return runs(active);
    }

    String activeModes() {
        return activeModes(structure);
    }

    static String runs(Set<Integer> numbers) {
        if (numbers.isEmpty()) {
            return "(none)";
        }
        StringBuilder text = new StringBuilder();
        int start = -1;
        int previous = -1;
        for (int number : numbers) {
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

    String widgets() {
        return "slider [" + slider.getLowerValue() + ", " + slider.getUpperValue() + "], spinners ["
                + lowerSpinner.getValue() + ", " + upperSpinner.getValue() + "]";
    }

    Integer memoLower() {
        return controller.getInitialLowerSliderValueMapByStruct().get(structure);
    }

    Integer memoUpper() {
        return controller.getInitialUpperSliderValueMapByStruct().get(structure);
    }

    /**
     * A queue for the AWT thread that swallows the exceptions of the runnables the handlers post
     * with invokeLater (they refresh widgets this fixture does not have).
     */
    private static final class QuietEventQueue extends EventQueue {

        private final AtomicInteger swallowed = new AtomicInteger();

        @Override
        protected void dispatchEvent(AWTEvent event) {
            try {
                super.dispatchEvent(event);
            } catch (Throwable t) {
                swallowed.incrementAndGet();
                StackTraceElement[] where = t.getStackTrace();
                swallowedAt.add(t.getClass().getSimpleName() + " at " + (where.length > 0 ? where[0] : "?"));
            }
        }

        void restore() {
            pop();
        }
    }
}
