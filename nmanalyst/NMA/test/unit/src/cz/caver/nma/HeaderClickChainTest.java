package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.nma.gui.GUIState;
import cz.caver.nma.gui.NMATopComponent;
import cz.caver.nma.gui.SingleNMAPanel;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import cz.caver.visualization.properties.PropertyValue_OLD;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.awt.Color;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import javax.swing.DefaultListModel;
import javax.swing.JList;
import javax.swing.SwingUtilities;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * What a click on an SNMV mode-column header does (round BZ check 10, B1; option 1 chosen on 29 Sep 2026: the selection
 * click (Option-click on macOS) adds or removes a mode, a plain click changes nothing and says so in the status bar),
 * through the REAL classes: the real SingleNMAPanel.mouseClicked (a header registered in its spatial index, a
 * MouseEvent with the modifiers a click carries), the real NMA.toggleSelect / onSelectionChanged, the real
 * NMAController.synchronizeListSelectionForNMA on a real JList, and the real controller entry points behind the list
 * listener.
 * <p>
 * What is NOT real, and why: NMATopComponent is allocated without its constructor (it only serves getTestListSel()),
 * and its list listener is mirrored statement for statement from NMATopComponent 435-446 and 1943-1958 (the real one
 * ends in updateSharedListSelection and syncSliderFromActiveSelection, which need the whole widget tree). The NMAListener
 * that makes the list follow the active set after setActiveModeByStruct(..., true) (NMATopComponent.activeNMAsChanged
 * 6983-7005 to updateTestListSel) is mirrored as {@link #listFollowsTheActiveSet}.
 * <p>
 * The selection key is the host's: Option on macOS, Ctrl elsewhere (AbstractVisPanel installs its mask by that rule,
 * SelectionGesture names it). The tests were written on macOS and are named after its gesture; on another host the
 * same tests make that host's selection click, and the key that selects on the other platform is the one that must
 * change nothing.
 */
public class HeaderClickChainTest {

    private static final int MODE_COUNT = 40;
    private static final int FIRST_SHOWN = 6;   // NMA.getNumber(): the six trivial modes have no column

    static NMAController controller;
    static SingleNMAPanel panel;
    static HeaderClickChainTest current;

    /** Mirror of NMATopComponent.activeNMAsChanged 6983-7005 (updateTestListSel): the list follows the active set. */
    static class ListFollowsActiveMode implements NMAListener {

        @Override public void nmaResultAdded(NMAEvent e) { }
        @Override public void nmaResultRemoved(NMAEvent e) { }
        @Override public void nmaRemoved(NMAEvent e) { }
        @Override public void activeNMASetsChanged() { }
        @Override public void refreshNMAResultEvent(NMAEvent e) { }
        @Override public void nmaBatchProcessingComplete() { }
        @Override public cz.caver.visualization.IDataType getDataType() { return null; }
        @Override public void onDatasetReplaced(cz.caver.visualization.IDataType t,
                cz.caver.visualization.dataset.IDataset<? extends cz.caver.visualization.dataitem.interfaces.IDataItem_OLD> d) { }

        @Override
        public void activeNMAsChanged(NMAEvent e) {
            final HeaderClickChainTest test = current;
            if (test != null) {
                SwingUtilities.invokeLater(test::listFollowsTheActiveSet);
            }
        }
    }

    /** Counts what reaches the model of a header. */
    static class ClickedNMA extends NMA {

        int toggles;
        int selectionCallbacks;

        ClickedNMA(int id, int number, NMAs nmas) throws Exception {
            super(id, number, nmas);
        }

        @Override
        public void toggleSelect() {
            toggles++;
            super.toggleSelect();
        }

        @Override
        protected void onSelectionChanged() {
            selectionCallbacks++;
            super.onSelectionChanged();
        }
    }

    // ---- fixture -----------------------------------------------------------------------------------------------
    private Structure structure;
    private List<ClickedNMA> modes;
    private JList<NMA> list;
    private DefaultListModel<NMA> listModel;
    private volatile boolean listListenerBusy;
    private final List<String> listEvents = new ArrayList<>();

    /** The window stand-in stays in the JVM, and a half-built window in it stops every later load's completion. */
    @AfterClass
    public static void forgetTheWindow() {
        StubWindowManager.NMA_TOP_COMPONENT = null;
    }

    @BeforeClass
    public static void installServices() throws Exception {
        MockServices.setServices(Configuration.class, LogController.class, StructureController.class,
                DynamicsController.class, TunnelController.class, WorkspaceControllerImpl.class,
                NMAController.class, StubWindowManager.class);
        Lookup.getDefault().lookup(Configuration.class).setParameter(Configuration.PARAM_CAVER_HOME_DIR,
                Files.createTempDirectory("b1-header-click").toString());
        controller = Lookup.getDefault().lookup(NMAController.class);
        assertNotNull(controller);
        panel = new SingleNMAPanel();
        controller.registerListener(new ListFollowsActiveMode());
    }

    private static int nextStructureId = 9900;

    @Before
    public void freshStructureListAndHeaders() throws Exception {
        current = this;
        structure = new Structure();
        structure.setId(nextStructureId++);
        NMAResult result = new NMAResult(1, structure);
        NMAs nmas = new NMAs(1, result, null);
        modes = new ArrayList<>();
        for (int i = 0; i < MODE_COUNT; i++) {
            modes.add(new ClickedNMA(i, i, nmas));
        }
        controller.setNmaListByStruct(structure, new ArrayList<NMA>(modes));
        controller.getGuiSateMapByStruct().put(structure, new GUIState());

        // the SNMV dataset: columns = mode NUMBERS FIRST_SHOWN..MODE_COUNT-1 (as check 9's clutter harness)
        final List<PropertyValue_OLD> columns = new ArrayList<>();
        for (int n = FIRST_SHOWN; n < MODE_COUNT; n++) {
            columns.add(new PropertyValue_OLD((double) n));
        }
        NMADataset stub = new NMADataset() {
            @Override
            public List<PropertyValue_OLD> getColumnKeys() {
                return columns;
            }

            @Override
            public void repaintJFreeChart() {
            }
        };
        Field datasets = Class.forName("cz.caver.visualization.controllers.AbstractVisController")
                .getDeclaredField("datasets");
        datasets.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<Object, Object> map = (Map<Object, Object>) datasets.get(controller);
        map.put(NMADataType.NMA, stub);

        // the Mode Selection list on a fake NMATopComponent
        listModel = new DefaultListModel<>();
        for (NMA nma : modes) {
            listModel.addElement(nma);
        }
        list = new JList<>(listModel);
        installFakeTopComponent(list, listModel);
        list.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !listListenerBusy && !controller.getSyncManager().isUpdating()) {
                listListenerFires();
            }
        });

        // the header index of the panel: one 14 px wide column per shown mode
        panel.notifyRenderingStarted();
        for (int n = FIRST_SHOWN; n < MODE_COUNT; n++) {
            panel.notifyModeHeaderRendered(headerBounds(n), modes.get(n));
        }
        panel.notifyRenderingComplete(new Rectangle2D.Double(0, 0, 800, 400));
        listEvents.clear();
    }

    private static Rectangle2D.Double headerBounds(int number) {
        return new Rectangle2D.Double(10 + (number - FIRST_SHOWN) * 15, 5, 14, 40);
    }

    private static int headerX(int number) {
        return 10 + (number - FIRST_SHOWN) * 15 + 7;
    }

    private void installFakeTopComponent(JList<NMA> list, DefaultListModel<NMA> model) throws Exception {
        Field unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        sun.misc.Unsafe unsafe = (sun.misc.Unsafe) unsafeField.get(null);
        NMATopComponent tc = (NMATopComponent) unsafe.allocateInstance(NMATopComponent.class);
        Field fl = NMATopComponent.class.getDeclaredField("testListSel");
        fl.setAccessible(true);
        fl.set(tc, list);
        Field fm = NMATopComponent.class.getDeclaredField("testListSelModel");
        fm.setAccessible(true);
        fm.set(tc, model);
        StubWindowManager.NMA_TOP_COMPONENT = tc;
    }

    /** Mirror of NMATopComponent.handleTestListSelValueChanged 1943-1958 (without the widget updates). */
    private void listListenerFires() {
        List<NMA> selected = list.getSelectedValuesList();
        Set<Integer> selectedIndices = new TreeSet<>();
        for (int idx : list.getSelectedIndices()) {
            selectedIndices.add(idx);
        }
        listEvents.add("list listener: " + selected.size() + " selected " + displayed(selected));
        try {
            if (selected.size() == 1) {
                controller.userSelectedSingleModeFromTestList(structure, selected.get(0), list.getSelectedIndex());
            } else if (!selected.isEmpty()) {
                controller.userSelectedModeCombinationFromTestList(structure, selected, selectedIndices);
            } else {
                controller.userClearedSelection(structure, selected);
            }
        } catch (NullPointerException e) {
            StackTraceElement[] trace = e.getStackTrace();
            boolean fromEventFiring = trace.length > 0
                    && (trace[0].getMethodName().startsWith("changed") || trace[0].getMethodName().startsWith("fire"));
            if (!fromEventFiring) {
                throw e;
            }
        }
    }

    /** Mirror of NMATopComponent.activeNMAsChanged -> updateTestListSel: the list follows the active set. */
    private void listFollowsTheActiveSet() {
        listListenerBusy = true;
        try {
            Set<NMA> active = new LinkedHashSet<>();
            NMACombination c = controller.getActiveCombinationByStruct(structure);
            NMA m = controller.getActiveModeByStruct(structure);
            if (m != null) {
                active.add(m);
            } else if (c != null) {
                active.addAll(c.getNmaSet());
            }
            list.clearSelection();
            for (NMA nma : active) {
                int i = listModel.indexOf(nma);
                if (i >= 0) {
                    list.addSelectionInterval(i, i);
                }
            }
        } finally {
            listListenerBusy = false;
        }
    }

    // ---- gestures ----------------------------------------------------------------------------------------------
    /** The host the suite runs on, by the rule AbstractVisPanel chooses its selection mask with. */
    static final boolean MAC = cz.caver.nma.gui.SelectionGesture.isMac();
    /** The key of the selection click on this host: Option on macOS, Ctrl elsewhere. */
    static final int SELECTION_KEY = MAC ? InputEvent.ALT_DOWN_MASK : InputEvent.CTRL_DOWN_MASK;
    /** The key of the selection click on the OTHER platform: on this host it selects nothing. */
    static final int OTHER_PLATFORMS_KEY = MAC ? InputEvent.CTRL_DOWN_MASK : InputEvent.ALT_DOWN_MASK;

    static final int PLAIN = InputEvent.BUTTON1_DOWN_MASK;
    /** The selection click of this host: the Option-click of macOS, the Ctrl-click elsewhere. */
    static final int OPTION = InputEvent.BUTTON1_DOWN_MASK | SELECTION_KEY;
    static final int SHIFT = InputEvent.BUTTON1_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK;
    static final int OPTION_SHIFT = InputEvent.BUTTON1_DOWN_MASK | SELECTION_KEY | InputEvent.SHIFT_DOWN_MASK;
    static final int CMD = InputEvent.BUTTON1_DOWN_MASK | InputEvent.META_DOWN_MASK;
    /** The other platform's selection click: the Ctrl-click on macOS, the Alt-click elsewhere. */
    static final int CTRL = InputEvent.BUTTON1_DOWN_MASK | OTHER_PLATFORMS_KEY;

    /** One MOUSE_CLICKED on the header of the mode with the given NMA.getNumber(). */
    private void click(int modifiersEx, int modeNumber, int clickCount) throws Exception {
        MouseEvent e = new MouseEvent(panel, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), modifiersEx,
                headerX(modeNumber), 20, clickCount, false, MouseEvent.BUTTON1);
        try {
            panel.mouseClicked(e);
        } catch (NullPointerException npe) {
            StackTraceElement[] trace = npe.getStackTrace();
            if (trace.length == 0 || !(trace[0].getMethodName().startsWith("changed")
                    || trace[0].getMethodName().startsWith("fire"))) {
                throw npe;
            }
        }
        flush();
    }

    /** The click chain queues work on the EDT (NMA.onSelectionChanged). Drain it. */
    private void flush() throws Exception {
        for (int i = 0; i < 3; i++) {
            SwingUtilities.invokeAndWait(() -> {
            });
        }
    }

    /** The header of Mode#d as the panel indexes it: displayed number d is NMA.getNumber() d-1. */
    private int num(int displayed) {
        return displayed - 1;
    }

    // ---- state -------------------------------------------------------------------------------------------------
    private NMA mode(int displayed) {
        return modes.get(displayed - 1);
    }

    private static String displayed(Iterable<? extends NMA> nmas) {
        Set<Integer> s = new TreeSet<>();
        for (NMA n : nmas) {
            s.add(n.getNumber() + 1);
        }
        return s.toString();
    }

    private Set<Integer> marks() {
        Set<Integer> s = new TreeSet<>();
        for (NMA n : modes) {
            if (n.isSelected()) {
                s.add(n.getNumber() + 1);
            }
        }
        return s;
    }

    private Set<Integer> active() {
        Set<Integer> s = new TreeSet<>();
        NMACombination c = controller.getActiveCombinationByStruct(structure);
        NMA m = controller.getActiveModeByStruct(structure);
        if (m != null) {
            s.add(m.getNumber() + 1);
        }
        if (c != null) {
            for (NMA n : c.getNmaSet()) {
                s.add(n.getNumber() + 1);
            }
        }
        return s;
    }

    private Set<Integer> listSelection() {
        Set<Integer> s = new TreeSet<>();
        for (int i : list.getSelectedIndices()) {
            s.add(listModel.get(i).getNumber() + 1);
        }
        return s;
    }

    private static Set<Integer> setOf(Integer... d) {
        return new TreeSet<>(Arrays.asList(d));
    }

    private static Set<Integer> range(int first, int last) {
        Set<Integer> s = new TreeSet<>();
        for (int d = first; d <= last; d++) {
            s.add(d);
        }
        return s;
    }

    private String state() {
        return "active=" + active() + " marks=" + marks() + " list=" + listSelection();
    }

    private int totalToggles() {
        int t = 0;
        for (ClickedNMA n : modes) {
            t += n.toggles;
        }
        return t;
    }

    // ---- states the tests start from, built through the list like the user does -----------------------------------
    private void singleActive(int displayed) throws Exception {
        try {
            controller.setActiveModeByStruct(structure, mode(displayed), false);
        } catch (NullPointerException ignored) {
        }
        listFollowsTheActiveSet();
    }

    private void combinationActive(Set<Integer> displayedModes) throws Exception {
        LinkedHashSet<NMA> members = new LinkedHashSet<>();
        for (int d : displayedModes) {
            members.add(mode(d));
        }
        controller.setActiveCombinationByStruct(structure,
                new NMACombination(controller.generateNMACombinationId(), structure, members, Color.CYAN), false, false);
        listFollowsTheActiveSet();
    }

    // =========================================================================================================
    // One test per gesture.
    // =========================================================================================================
    @Test
    public void plainClickOnAHeaderChangesNothing() throws Exception {
        combinationActive(setOf(11, 12, 13, 20));
        String before = state();
        int togglesBefore = totalToggles();

        click(PLAIN, num(12), 1);

        assertEquals(before, state());
        assertEquals("no header flag was toggled", togglesBefore, totalToggles());
        assertEquals("nothing reached the list", 0, listEvents.size());
    }

    @Test
    public void shiftClickAndCmdClickAndCtrlClickOnAHeaderChangeNothing() throws Exception {
        combinationActive(setOf(11, 12, 13, 20));
        String before = state();
        for (int gesture : new int[]{SHIFT, CMD, CTRL}) {
            click(gesture, num(12), 1);
            click(gesture, num(30), 1);
        }
        assertEquals(before, state());
        assertEquals(0, totalToggles());
        assertEquals(0, listEvents.size());
    }

    @Test
    public void optionClickOnANonActiveHeaderAddsItToTheActiveSet() throws Exception {
        singleActive(11);

        click(OPTION, num(20), 1);

        assertEquals(1, ((ClickedNMA) mode(20)).toggles);
        assertEquals(setOf(11, 20), active());
        assertEquals(setOf(11, 20), marks());
        assertEquals(setOf(11, 20), listSelection());
    }

    /**
     * The last active mode cannot be removed (NMAController.userClearedSelection): the Option-click flips the flag and
     * empties the list, the guard keeps the set and writes the flag back. The list is re-selected by the real
     * handleTestListSelValueChanged (updateSharedListSelection), which this mirror leaves out; LastActiveModeGuiFlowTest
     * covers it.
     */
    @Test
    public void optionClickOnTheOnlyActiveModeKeepsItActiveAndMarked() throws Exception {
        singleActive(11);

        click(OPTION, num(11), 1);

        assertEquals(1, ((ClickedNMA) mode(11)).toggles);
        assertEquals(state(), setOf(11), active());
        assertEquals(state(), setOf(11), marks());
    }

    @Test
    public void optionClickOnAMemberOfACombinationRemovesIt() throws Exception {
        combinationActive(setOf(11, 12, 13, 20));

        click(OPTION, num(12), 1);

        assertEquals(setOf(11, 13, 20), active());
        assertEquals(setOf(11, 13, 20), marks());
    }

    @Test
    public void optionShiftClickIsAnOptionClick() throws Exception {
        combinationActive(setOf(11, 12, 13, 20));

        click(OPTION_SHIFT, num(12), 1);

        assertEquals(setOf(11, 13, 20), active());
    }

    /** The session's case (14:50:44): every shown column active, Option-click one header removes that mode. */
    @Test
    public void optionClickWhenEveryShownColumnIsActiveRemovesThatModeAtHead() throws Exception {
        combinationActive(range(7, MODE_COUNT));
        assertEquals(range(7, MODE_COUNT), marks());

        click(OPTION, num(21), 1);

        Set<Integer> allButOne = range(7, MODE_COUNT);
        allButOne.remove(21);
        assertEquals("the clicked mode leaves the set, the other 33 stay: " + state(), allButOne, active());
        assertEquals(allButOne, marks());
    }

    @Test
    public void optionDoubleClickToggleTwiceAndEndsWhereItStarted() throws Exception {
        combinationActive(setOf(11, 12, 13, 20));

        click(OPTION, num(12), 1);
        click(OPTION, num(12), 2);

        assertEquals(2, ((ClickedNMA) mode(12)).toggles);
        assertEquals(setOf(11, 12, 13, 20), active());
    }

    /**
     * The other things a click on the chart could do: zoom and pan are off (the plot is neither Zoomable nor
     * Pannable), and the masks are the ones AbstractVisPanel installs. Prints the old-style modifier values of the
     * synthetic gestures so the report can quote them.
     */
    @Test
    public void zoomAndPanAreOffAndTheMasksAreTheOnesTheCodeSays() throws Exception {
        assertEquals(false, panel.isDomainZoomable());
        assertEquals(false, panel.isRangeZoomable());
        assertEquals(false, panel.getChart().getPlot() instanceof org.jfree.chart.plot.Zoomable);
        assertEquals(false, panel.getChart().getPlot() instanceof org.jfree.chart.plot.Pannable);
        Field selection = cz.caver.visualization.gui.AbstractVisPanel.class.getDeclaredField("selectionMask");
        selection.setAccessible(true);
        Field pan = org.jfree.chart.ChartPanel.class.getDeclaredField("panMask");
        pan.setAccessible(true);
        int selectionMask = selection.getInt(panel);
        assertEquals("selectionMask is ALT_MASK on macOS and CTRL_MASK elsewhere (AbstractVisPanel:132-137)",
                MAC ? InputEvent.ALT_MASK : InputEvent.CTRL_MASK, selectionMask);
        assertEquals("SelectionGesture names the mask the panel holds",
                cz.caver.nma.gui.SelectionGesture.selectionMask(), selectionMask);
        assertEquals("panMask is SHIFT_MASK (AbstractVisPanel:138)", InputEvent.SHIFT_MASK, pan.getInt(panel));
        StringBuilder sb = new StringBuilder("getModifiers() of the synthetic clicks:");
        String key = cz.caver.nma.gui.SelectionGesture.modifierName();
        for (Object[] g : new Object[][]{{"plain", PLAIN}, {key, OPTION}, {"Shift", SHIFT}, {key + "+Shift", OPTION_SHIFT},
        {"Cmd", CMD}, {MAC ? "Ctrl" : "Alt", CTRL}}) {
            MouseEvent e = new MouseEvent(panel, MouseEvent.MOUSE_CLICKED, 0L, (Integer) g[1], 1, 1, 1, false, MouseEvent.BUTTON1);
            sb.append(" ").append(g[0]).append("=").append(e.getModifiers())
                    .append(" (selectionClick=").append((e.getModifiers() & selectionMask) == selectionMask).append(")");
        }
        System.out.println("PROBE " + sb);
        System.out.println("PROBE ALT_MASK=" + InputEvent.ALT_MASK + " BUTTON2_MASK=" + InputEvent.BUTTON2_MASK
                + " META_MASK=" + InputEvent.META_MASK + " BUTTON3_MASK=" + InputEvent.BUTTON3_MASK
                + " SHIFT_MASK=" + InputEvent.SHIFT_MASK + " CTRL_MASK=" + InputEvent.CTRL_MASK
                + " BUTTON1_MASK=" + InputEvent.BUTTON1_MASK);
        MouseEvent middle = new MouseEvent(panel, MouseEvent.MOUSE_CLICKED, 0L, InputEvent.BUTTON2_DOWN_MASK, 1, 1, 1, false, MouseEvent.BUTTON2);
        System.out.println("PROBE middle-button click getModifiers()=" + middle.getModifiers()
                + " selectionClick=" + ((middle.getModifiers() & selectionMask) == selectionMask));
    }

    // =========================================================================================================
    // What happens to the flag when a guard of the chain is closed.
    // =========================================================================================================
    /**
     * Guard of the list listener closed (isHandlingCombinationChange / isUpdatingTestList / syncManager.isUpdating,
     * NMATopComponent 438-441): the click has already flipped the flag and synchronizeListSelectionForNMA has already
     * changed the list, but the active set is not touched, so the mark, the list and the active set disagree.
     */
    @Test
    public void listListenerGuardClosedLeavesTheFlippedMarkAndTheListButNotTheActiveSet() throws Exception {
        combinationActive(setOf(11, 12, 13, 20));

        listListenerBusy = true;                       // the guard is closed for the duration of the click
        try {
            click(OPTION, num(30), 1);
        } finally {
            listListenerBusy = false;
        }

        assertEquals("active set unchanged", setOf(11, 12, 13, 20), active());
        assertEquals("the flag was flipped by the click", setOf(11, 12, 13, 20, 30), marks());
        assertEquals("the list was changed by the sync", setOf(11, 12, 13, 20, 30), listSelection());
        // and it heals only when the next change of the active set (or any refresh) rewrites every flag
        controller.refreshHeaderMarks(structure);
        assertEquals(setOf(11, 12, 13, 20), marks());
    }

    /**
     * Re-assertion guard (NMAController.isReassertingSelections, a ThreadLocal) set on the EDT during the click:
     * NMA.onSelectionChanged returns at once, so the flag flips and NOTHING else happens.
     */
    @Test
    public void reassertionGuardClosedLeavesTheFlippedMarkAndNothingElse() throws Exception {
        combinationActive(setOf(11, 12, 13, 20));

        final java.lang.reflect.Method setGuard = NMAController.class.getDeclaredMethod("setReassertingSelections", boolean.class);
        setGuard.setAccessible(true);
        SwingUtilities.invokeAndWait(() -> {
            try {
                setGuard.invoke(controller, true);
            } catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
            try {
                MouseEvent e = new MouseEvent(panel, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), OPTION,
                        headerX(num(30)), 20, 1, false, MouseEvent.BUTTON1);
                panel.mouseClicked(e);
            } finally {
                try {
                    setGuard.invoke(controller, false);
                } catch (Exception ex) {
                    throw new IllegalStateException(ex);
                }
            }
        });
        flush();

        assertEquals(setOf(11, 12, 13, 20), active());
        assertEquals(setOf(11, 12, 13, 20), listSelection());
        assertEquals("only the flag moved", setOf(11, 12, 13, 20, 30), marks());
        assertEquals(0, listEvents.size());
    }

    /**
     * A plain click on a header changes nothing (plainClickOnAHeaderChangesNothing) and says, in the status bar, which
     * gesture adds or removes a mode and where one mode alone is kept, as the CNMV panel does for its own headers.
     */
    @Test
    public void option1_plainClickOnAHeaderTellsTheUserWhichGestureSelects() throws Exception {
        combinationActive(setOf(11, 12, 13, 20));
        org.openide.awt.StatusDisplayer.getDefault().setStatusText("");

        click(PLAIN, num(12), 1);

        String text = org.openide.awt.StatusDisplayer.getDefault().getStatusText();
        String shown = "status text after a plain click on a header was: '" + text + "'";
        org.junit.Assert.assertTrue(shown, text != null && text.contains(cz.caver.nma.gui.SelectionGesture.gesture()));
        org.junit.Assert.assertTrue(shown, text.contains("add or remove"));
        org.junit.Assert.assertTrue(shown, text.contains("To keep one mode only, click it in the Mode Selection list."));
    }
}
