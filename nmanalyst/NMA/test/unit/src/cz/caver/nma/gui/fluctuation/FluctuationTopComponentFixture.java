package cz.caver.nma.gui.fluctuation;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.controller.selection.SelectionController;
import cz.caver.gui.rangeslider.RangeSlider;
import cz.caver.nma.NMAController;
import cz.caver.nma.NoRenderManager;
import cz.caver.nma.gui.GUIState;
import cz.caver.nma.gui.ModeRangeSliderWriter;
import cz.caver.nma.gui.NMATopComponent;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import cz.caver.workspace.WorkspaceController;
import cz.caver.renderer.RenderManager;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import cz.visitlab.structure.controller.IStructureActivityListener;
import java.awt.AWTEvent;
import java.awt.EventQueue;
import java.awt.Toolkit;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.JSpinner;
import javax.swing.SwingUtilities;
import static org.junit.Assert.assertNotNull;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * The REAL {@link FluctuationTopComponent}, built by its own constructor (its widgets, its listeners) over
 * the platform's {@link NMAController}, exactly as the application gets it from the lookup, with
 * a structure of {@value #MODE_COUNT} modes. Every call into the component runs on the AWT thread, as it
 * does in the application, and the AWT thread gets a queue that swallows the exceptions of the
 * runnables the component posts with invokeLater (they chart data this fixture does not have).
 * <p>
 * Do NOT run the JVM with {@code -Djava.awt.headless=true}: {@code NMAController.<init>} then ends the
 * JVM (the renderer's display manager exits when it finds no display).
 */
final class FluctuationTopComponentFixture {

    static final int MODE_COUNT = 106;
    static final int FIRST_SHOWN = 7;

    static NMAController controller;
    static StructureController structureController;
    private static SelectionController selectionController;
    private static WorkspaceController workspaceController;
    private static QuietEventQueue quietEventQueue;
    private static int nextStructureId = 9900;
    private static Set<NMATopComponent> windowsBefore;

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
                Files.createTempDirectory("nma-fluctuation-slider-test").toString());

        controller = Lookup.getDefault().lookup(NMAController.class);
        // The events the component and the controller fire end in changedRenderManager: give it the
        // shared stand-in.
        NoRenderManager.installOn(controller);
        structureController = Lookup.getDefault().lookup(StructureController.class);
        selectionController = Lookup.getDefault().lookup(SelectionController.class);
        workspaceController = Lookup.getDefault().lookup(WorkspaceController.class);

        quietEventQueue = new QuietEventQueue();
        Toolkit.getDefaultToolkit().getSystemEventQueue().push(quietEventQueue);
        windowsBefore = nmaWindows();
    }

    /**
     * Once per test class, from {@code @AfterClass}. The NMA windows the window manager built when a component asked
     * for one (FluctuationTopComponent finds NMATopComponent by its name) are closed and listen no more: they are
     * built by their own constructor, which registers them with the shared controllers, and would otherwise answer
     * the structure events of every later test class.
     */
    static void uninstall() {
        Set<NMATopComponent> built = nmaWindows();
        built.removeAll(windowsBefore);
        for (NMATopComponent window : built) {
            try {
                onEventThread(window::close);
                structureController.removeStructureListener(window);
                structureController.removeStructureActivityListener(window);
                controller.removeListener(window);
                Field renderManager = NMATopComponent.class.getDeclaredField("renderManager");
                renderManager.setAccessible(true);
                RenderManager renderer = (RenderManager) renderManager.get(window);
                if (renderer != null) {
                    renderer.removeListener(window);
                }
                TunnelController tunnels = Lookup.getDefault().lookup(TunnelController.class);
                if (tunnels != null) {
                    tunnels.removeTunnelEventListener(window);
                }
                workspaceController.removeWorkspaceStateListener(window);
            } catch (Exception ex) {
                throw new IllegalStateException("the NMA window of the test class was not taken away", ex);
            }
        }
        if (quietEventQueue != null) {
            quietEventQueue.restore();
            quietEventQueue = null;
        }
    }

    /** The NMA windows that listen to the structure controller's active structures. */
    private static Set<NMATopComponent> nmaWindows() {
        Set<NMATopComponent> windows = Collections.newSetFromMap(new IdentityHashMap<>());
        for (IStructureActivityListener listener : structureController.getSpecificListeners(IStructureActivityListener.class)) {
            if (listener instanceof NMATopComponent) {
                windows.add((NMATopComponent) listener);
            }
        }
        return windows;
    }

    // ---- one fixture per test ----
    final FluctuationTopComponent component;
    final RangeSlider slider;
    final JSpinner lowerSpinner;
    final JSpinner upperSpinner;
    final Structure structure;
    final List<NMA> modes = new ArrayList<>();

    /**
     * The component, opened, with the slider showing 7 to 33 (its own default) and one active structure
     * of {@value #MODE_COUNT} modes that has fluctuation data and 7 to 33 as its active combination.
     */
    FluctuationTopComponentFixture() throws Exception {
        structure = new Structure();
        structure.setId(nextStructureId++);
        NMAResult result = new NMAResult(1, structure);
        NMAs nmas = new NMAs(1, result, null);
        result.setNMAs(nmas);
        for (int i = 0; i < MODE_COUNT; i++) {
            modes.add(new NMA(i, i, nmas));
        }
        nmas.addAll(modes);
        controller.storeLatestNMAResult(structure, result);
        controller.setNmaListByStruct(structure, modes);
        controller.getGuiSateMapByStruct().put(structure, new GUIState());
        controller.getFluctMapRawByMode(structure).put(modes.get(FIRST_SHOWN), new HashMap<com.caversoft.structure.primary.Residue, Double>());
        structureController.getStructures().add(structure);
        structureController.getActiveStructures().clear();
        structureController.getActiveStructures().add(structure);

        final FluctuationTopComponent[] built = new FluctuationTopComponent[1];
        onEventThread(() -> {
            built[0] = new FluctuationTopComponent();
            built[0].open();
        });
        component = built[0];
        slider = component.getModeRangeSlider();
        lowerSpinner = component.getModeRangeLowerSpinner();
        upperSpinner = component.getModeRangeUpperSpinner();
        controller.setActiveCombinationByStruct(structure, combination(7, 33), false, false);
        flush();
    }

    // ---- a second structure with fluctuation data ----
    private Structure second;
    private List<NMA> secondModes;

    /**
     * Adds a second structure with the same {@value #MODE_COUNT} modes and lower..upper as its active
     * combination. It carries fluctuation data, so the component counts two computed structures. The
     * structure of this fixture stays the only active one.
     */
    Structure addSecondStructure(int lower, int upper) throws Exception {
        Structure created = new Structure();
        created.setId(nextStructureId++);
        NMAResult result = new NMAResult(1, created);
        NMAs nmas = new NMAs(1, result, null);
        result.setNMAs(nmas);
        secondModes = new ArrayList<>();
        for (int i = 0; i < MODE_COUNT; i++) {
            secondModes.add(new NMA(i, i, nmas));
        }
        nmas.addAll(secondModes);
        controller.storeLatestNMAResult(created, result);
        controller.setNmaListByStruct(created, secondModes);
        controller.getGuiSateMapByStruct().put(created, new GUIState());
        controller.getFluctMapRawByMode(created).put(secondModes.get(FIRST_SHOWN), new HashMap<com.caversoft.structure.primary.Residue, Double>());
        LinkedHashSet<NMA> members = new LinkedHashSet<>();
        for (int d = lower; d <= upper; d++) {
            members.add(secondModes.get(d - 1));
        }
        controller.setActiveCombinationByStruct(created,
                new NMACombination(controller.generateNMACombinationId(), created, members, java.awt.Color.CYAN), false, false);
        structureController.getStructures().add(created);
        second = created;
        return created;
    }

    Structure secondStructure() {
        return second;
    }

    String activeModesOfSecond() {
        NMACombination c = controller.getActiveCombinationByStruct(second);
        return c == null ? "(none)" : runs(displayed(c));
    }

    String activeModesOfFirst() {
        NMACombination c = controller.getActiveCombinationByStruct(structure);
        NMA single = controller.getActiveModeByStruct(structure);
        return c != null ? runs(displayed(c)) : (single != null ? "" + (single.getNumber() + 1) : "(none)");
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

    /**
     * Undoes what the constructor and the fixture did to the shared controllers.
     */
    void dispose() throws Exception {
        onEventThread(() -> {
            component.close();
            structureController.removeStructureListener(component);
            structureController.removeStructureActivityListener(component);
            selectionController.removeSelectionListener(component);
            controller.removeListener(component);
            workspaceController.removeWorkspaceStateListener(component);
        });
        // its FluctuationPanel too, which registers itself when built (apply 223, A15)
        cz.caver.nma.workspace.FluctuationWindows.close(component);
        structureController.getStructures().remove(structure);
        if (second != null) {
            structureController.getStructures().remove(second);
        }
        structureController.getActiveStructures().clear();
        controller.isComparativeModeFlucts = false;
        controller.setIsComparativeToggleSyncing(false);
        controller.setComingFromMainSlider(false);
    }

    // ---- threads ----
    interface Action {

        void run() throws Exception;
    }

    static void onEventThread(Action action) throws Exception {
        final Exception[] failure = new Exception[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                action.run();
            } catch (Exception e) {
                failure[0] = e;
            }
        });
        if (failure[0] != null) {
            throw failure[0];
        }
    }

    /**
     * Waits for the runnables the component posted to the AWT thread (and the ones those posted).
     */
    static void flush() throws Exception {
        for (int i = 0; i < 3; i++) {
            SwingUtilities.invokeAndWait(() -> {
            });
        }
    }

    // ---- the component's private state ----
    void setComparativeMode(boolean on) throws Exception {
        Field f = FluctuationTopComponent.class.getDeclaredField("comparativeMode");
        f.setAccessible(true);
        f.set(component, on);
        controller.isComparativeModeFlucts = on;
    }

    Object invokePrivate(String name, Class<?>[] types, Object... arguments) throws Exception {
        Method m = FluctuationTopComponent.class.getDeclaredMethod(name, types);
        m.setAccessible(true);
        try {
            return m.invoke(component, arguments);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof Exception) {
                throw (Exception) e.getCause();
            }
            throw e;
        }
    }

    /**
     * Puts the slider and both spinners on lower..upper the way a finished action would: the flag that
     * makes the spinners' listeners return is the controller's comparative flag, which is off here.
     */
    void showRange(int lower, int upper) throws Exception {
        boolean comparative = controller.isComparativeModeFlucts;
        controller.isComparativeModeFlucts = false;
        onEventThread(() -> {
            ModeRangeSliderWriter.setRange(slider, lower, upper);
            lowerSpinner.setValue(lower);
            upperSpinner.setValue(upper);
        });
        flush();
        controller.isComparativeModeFlucts = comparative;
    }

    // ---- the controller's active set ----
    NMACombination combination(int firstDisplayed, int lastDisplayed) {
        LinkedHashSet<NMA> members = new LinkedHashSet<>();
        for (int d = firstDisplayed; d <= lastDisplayed; d++) {
            members.add(modes.get(d - 1));
        }
        return new NMACombination(controller.generateNMACombinationId(), structure, members, java.awt.Color.CYAN);
    }

    String widgets() {
        return "slider [" + slider.getLowerValue() + ", " + slider.getUpperValue() + "], spinners ["
                + lowerSpinner.getValue() + ", " + upperSpinner.getValue() + "]";
    }

    static Set<Integer> displayed(NMACombination combination) {
        Set<Integer> numbers = new TreeSet<>();
        for (NMA nma : combination.getNmaSet()) {
            numbers.add(nma.getNumber() + 1);
        }
        return numbers;
    }

    /**
     * A queue for the AWT thread that swallows the exceptions of the runnables the component posts
     * with invokeLater (they chart data this fixture does not have).
     */
    private static final class QuietEventQueue extends EventQueue {

        private final AtomicInteger swallowed = new AtomicInteger();

        @Override
        protected void dispatchEvent(AWTEvent event) {
            try {
                super.dispatchEvent(event);
            } catch (Throwable t) {
                swallowed.incrementAndGet();
            }
        }

        void restore() {
            pop();
        }
    }
}
