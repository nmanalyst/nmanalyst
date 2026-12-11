package cz.caver.nma.gui;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelListener;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionListener;
import cz.caver.nma.GateScanLookup;
import cz.caver.nma.NMACombinationDataset;
import cz.caver.nma.NMADataItem;
import cz.caver.nma.NMACombinationEvent;
import cz.caver.nma.NMACombinationListener;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMAEvent;
import cz.caver.nma.NMAListener;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.batch.GateRankingGuard;
import cz.caver.nma.batch.SignScanBatch;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.IDataType;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.WorkspaceStateListener;
import cz.visitlab.structure.controller.IStructureActivityListener;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.SwingUtilities;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.StatusDisplayer;
import org.openide.awt.ActionReferences;
import org.openide.util.Lookup;
import org.openide.util.NbBundle;
import org.openide.windows.TopComponent;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.JOptionPane;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.RequestProcessor;
import org.openide.windows.WindowManager;

/**
 * The normal mode analysis example top component.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@TopComponent.Description(preferredID = CombineNMATopComponent.UNIQUE_NAME, iconBase = "resources/logo-COMB.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "settings", openAtStartup = false, position = 10)
@ActionID(category = "Window", id = "#PACKAGE_CombineNMATopComponent" + "." + CombineNMATopComponent.UNIQUE_NAME)
@ActionReferences({
    @ActionReference(path = "Menu/NMA", position = 5, separatorAfter = 6),
    @ActionReference(path = "Toolbars/Computation", position = 7)})
@TopComponent.OpenActionRegistration(displayName = "#CTL_CombineNMATopComponent", preferredID = CombineNMATopComponent.UNIQUE_NAME)
@NbBundle.Messages({
    "CTL_CombineNMATopComponent=Combine Normal Mode Analysis",
    "HINT_CombineNMATopComponent=Combine Normal Mode Analysis",
    "PACKAGE_CombineNMATopComponent=cz.caver.nma.gui"
})
public final class CombineNMATopComponent extends TopComponent implements NMAListener, NMACombinationListener, StructureListener, IStructureActivityListener, StructureModificationListener,
        WorkspaceStateListener, TunnelListener, SelectionListener {

    private static final com.caversoft.log.Log LOG = new com.caversoft.log.Log(CombineNMATopComponent.class);

    /**
     * The unique name under which this top component is registered in the
     * window manager.
     */
    public final static String UNIQUE_NAME = "CombineNMATopComponent";
    private final NMAController nmaController;
    private final StructureController structureController;
    private final WorkspaceController workspaceController;
    protected final TunnelController tunnelController;
    /**
     * The default model for Combined Chart combo box.
     */
    public final DefaultComboBoxModel<GenericProperty> combinedChartComboBoxModel = new DefaultComboBoxModel<>();

    /**
     * Column-order combo. Two entries only: the gate ranking, and the order the
     * chart has always had.
     */
    public final DefaultComboBoxModel<String> columnOrderComboBoxModel = new DefaultComboBoxModel<>();

    private static final String ORDER_MODE_NUMBER = "Mode number";
    private static final String ORDER_GATE_OPENING = "Gate opening (rank)";

    /** Restored when a selection is vetoed, so the combo never shows a state that did not take. */
    private String lastValidColumnOrder = null;
    /** Guards the programmatic restore from re-entering the handler. */
    private boolean suppressComboHandlers = false;

    public CombineNMATopComponent() {
        // The super constructors registers automatically this as a listener.
        //super(NMAController.class, Bundle.CTL_CombineNMATopComponent(), "", false);
        nmaController = Lookup.getDefault().lookup(NMAController.class);
        structureController = Lookup.getDefault().lookup(StructureController.class);
        workspaceController = Lookup.getDefault().lookup(WorkspaceController.class);
        tunnelController = Lookup.getDefault().lookup(TunnelController.class);

        setName(Bundle.CTL_CombineNMATopComponent());
        setToolTipText(Bundle.HINT_CombineNMATopComponent());
        // Initialize all components.
        initComponents();
        initColumnOrderCombo();
        init();

        refresh();
        refreshComboBoxes(true);
    }

    /**
     * Fills the column-order combo and selects the default.
     *
     * <p>DEFAULT IS "Mode number" ON PURPOSE. A chart with no gate-scan table —
     * every chart until a Phase scan batch has run against this exact structure,
     * tunnel and mode set — must look exactly as it always did. The ranking is
     * something the user asks for, never something that happens to them.</p>
     */
    private void initColumnOrderCombo() {
        suppressComboHandlers = true;
        try {
            columnOrderComboBoxModel.removeAllElements();
            columnOrderComboBoxModel.addElement(ORDER_GATE_OPENING);
            columnOrderComboBoxModel.addElement(ORDER_MODE_NUMBER);
            columnOrderComboBoxModel.setSelectedItem(ORDER_MODE_NUMBER);
            lastValidColumnOrder = ORDER_MODE_NUMBER;
        } finally {
            suppressComboHandlers = false;
        }
        nmaController.setCnmvOrderByGateOpening(false);
    }

    /**
     * Sets the column order and repaints.
     *
     * <p>The flag is all this does. The comparator decides on the next draw
     * whether a table actually vouches for this chart; if none does, it keeps
     * the mode-number order and the plot draws no cap or marks. Choosing the
     * ranking can therefore never put a wrong order on screen — at worst it
     * changes nothing, which is the follow-up recorded in the state-of-play.</p>
     */
    private void columnOrderComboBoxActionPerformed(java.awt.event.ActionEvent evt) {
        if (suppressComboHandlers) {
            return;
        }
        Object sel = columnOrderComboBoxModel.getSelectedItem();
        if (sel == null) {
            return;
        }
        if (!ORDER_GATE_OPENING.equals(sel) && !ORDER_MODE_NUMBER.equals(sel)) {
            // veto: restore the previous valid choice without re-firing logic
            if (lastValidColumnOrder != null && !lastValidColumnOrder.equals(sel)) {
                final String restore = lastValidColumnOrder;
                SwingUtilities.invokeLater(() -> {
                    suppressComboHandlers = true;
                    try {
                        columnOrderComboBoxModel.setSelectedItem(restore);
                    } finally {
                        suppressComboHandlers = false;
                    }
                });
            }
            return;
        }
        // "Gate opening (rank)" with no table that vouches for this chart used to
        // be accepted in silence: the flag was set, the chart repainted, and
        // applyGateOpeningOrder returned early leaving mode-number order on
        // screen. Nothing said why, so the control read as broken.
        //
        // Vetoed rather than left selected, because the combo is meant to state
        // what the chart IS ordered by, and letting it say "Gate opening (rank)"
        // over a mode-number chart makes it lie.
        if (ORDER_GATE_OPENING.equals(sel) && !hasUsableGateScanTable()) {
            LOG.info("CNMV_COLUMN_ORDER_CHANGED order=" + sel
                    + " REJECTED — no gate-scan table matches this chart");
            StatusDisplayer.getDefault().setStatusText(
                    "No ranking data for this chart — run \"Rank by Gate Opening\" first.");
            restoreColumnOrderSelection(lastValidColumnOrder != null
                    ? lastValidColumnOrder : ORDER_MODE_NUMBER);
            return;
        }

        LOG.info("CNMV_COLUMN_ORDER_CHANGED order=" + sel);
        lastValidColumnOrder = sel.toString();
        // Mirrors NMAController.setSorting: the dataset does not repaint itself
        // when an ordering flag changes, so the setter does it.
        nmaController.setCnmvOrderByGateOpening(ORDER_GATE_OPENING.equals(sel));
    }

    /**
     * Whether a gate-scan table is loaded that vouches for the chart on screen.
     *
     * <p>Samples one combination from the COMBINE dataset's items rather than
     * from {@code getColumnKeys()}, which re-sorts every column and reassigns
     * the gate ordering on each call — not something a combo handler should
     * cause. Any column carries the mode vector the provenance check compares.</p>
     */
    private boolean hasUsableGateScanTable() {
        IDataset<? extends IDataItem_OLD> ds = nmaController.getDataset(NMADataType.COMBINE);
        if (!(ds instanceof NMACombinationDataset)) {
            return false;
        }
        for (IDataItem_OLD item : ((NMACombinationDataset) ds).getDataItems()) {
            if (item instanceof NMADataItem) {
                NMACombination combo = ((NMADataItem) item).getModeCombination();
                if (combo != null) {
                    return GateScanLookup.tableMatchesChart(combo);
                }
            }
        }
        return false;
    }

    /** Puts the combo back on {@code order} without re-entering the handler. */
    private void restoreColumnOrderSelection(String order) {
        SwingUtilities.invokeLater(() -> {
            suppressComboHandlers = true;
            try {
                columnOrderComboBoxModel.setSelectedItem(order);
            } finally {
                suppressComboHandlers = false;
            }
        });
    }

    /**
     * Puts the combo and the controller on "Mode number" without running the
     * handler. Called at the start of every workspace load, so that no order
     * carries over from the workspace loaded before.
     */
    public void showModeNumberOrder() {
        LOG.info("CNMV_COLUMN_ORDER_RESET order=" + ORDER_MODE_NUMBER);
        selectColumnOrder(ORDER_MODE_NUMBER);
        nmaController.setCnmvOrderByGateOpening(false);
    }

    /**
     * Shows the gate-opening order a loaded workspace saved its chart in.
     *
     * <p>Through the same check as the user's choice: the ranking is shown only
     * when a gate-scan table vouches for the chart on screen, so a saved order
     * never puts in the combo a ranking the chart does not have. Otherwise this
     * logs and changes nothing, and the chart keeps mode-number order.</p>
     *
     * @return whether the ranking is now shown
     */
    public boolean showSavedGateOpeningOrder() {
        if (!hasUsableGateScanTable()) {
            LOG.info("CNMV_COLUMN_ORDER_RESTORED order=" + ORDER_GATE_OPENING
                    + " NOT APPLIED: no gate-scan table matches this chart");
            return false;
        }
        LOG.info("CNMV_COLUMN_ORDER_RESTORED order=" + ORDER_GATE_OPENING);
        selectColumnOrder(ORDER_GATE_OPENING);
        nmaController.setCnmvOrderByGateOpening(true);
        return true;
    }

    /** Selects {@code order} and records it as the last valid choice, without running the handler. */
    private void selectColumnOrder(String order) {
        suppressComboHandlers = true;
        try {
            columnOrderComboBoxModel.setSelectedItem(order);
            lastValidColumnOrder = order;
        } finally {
            suppressComboHandlers = false;
        }
    }

    /**
     * Ranks the CNMV columns by gate opening, in the background, without moving
     * the 3D view.
     *
     * <p>WHY THE VIEWPORT STAYS STILL. The estimator reads the frame map
     * {@code compTrajectoryUnified} fills as a pure computation from cached
     * reference positions; only {@code applyTrajectoryModifications} pushes
     * frames onto the displayed structure, and the ranking never calls it. So
     * "no animation" is an omission, not a suppression — there is no listener to
     * mute and no shadow structure to maintain.</p>
     *
     * <p>Mirrors the SNMV ranking's shell: guard, disable, ProgressHandle with a
     * cancel hook, work on the batch's serial worker, and everything
     * user-visible marshalled back to the EDT on completion.</p>
     */
    private void rankByGateOpeningButtonActionPerformed(java.awt.event.ActionEvent evt) {
        // The button is disabled during a load, but a click can land in the gap
        // before enablement is re-evaluated. Caught here so the rejection never
        // reaches the user as a stack trace.
        if (nmaController.isWorkspaceLoadInProgress()) {
            LOG.info("Gate ranking skipped: workspace load in progress");
            return;
        }
        // One active structure, and the one whose modes are combined for the
        // chart: the ranking sweeps no other. A press that cannot rank says what
        // to do, where it used to return in silence with several active.
        GateRankingGuard.Decision<Structure> guard = GateRankingGuard.beforeStart(
                activeStructuresInListOrder(), structuresHoldingACombination(), Structure::getName);
        if (!guard.runs()) {
            LOG.info("GATERANK_STOPPED " + guard.getMessage().replace('\n', ' '));
            warn(guard.getMessage());
            return;
        }
        Structure structure = guard.getStructure();
        // the button is disabled while a batch runs, but a click can land in the gap before it is (T47)
        if (nmaController.isSignScanRunning(structure)) {
            warn("A sign-scan batch runs on " + structure.getName() + ".\nRank again once it has ended.");
            return;
        }

        Tunnel tunnel = nmaController.resolveActiveTunnelForStructure(structure);
        if (tunnel == null) {
            warn("No active tunnel selected for structure: " + structure.getName());
            return;
        }
        NMACombination comb = nmaController.getActiveCombinationByStruct(structure);
        if (comb == null || comb.getNmaSet() == null || comb.getNmaSet().isEmpty()) {
            warn("No active mode combination for structure: " + structure.getName()
                    + "\nCompute a combined chart first.");
            return;
        }
        if (!nmaController.getLatestCompletedNMAResultByStructure(structure).isPresent()) {
            warn("No normal mode analysis result available for structure: "
                    + structure.getName());
            return;
        }

        rankByGateOpeningButton.setEnabled(false);
        rankingRuns = true;

        // Constructed here so the cancel hook can reach it: the hook runs on
        // whichever thread the progress UI dispatches from, NOT on the worker, so
        // interrupting the current thread there reaches nothing. A flag both
        // sides can see is the only mechanism that crosses that boundary.
        final SignScanBatch.RankingRun run = new SignScanBatch.RankingRun();

        final ProgressHandle handle = ProgressHandleFactory.createHandle(
                "Ranking combinations by gate opening",
                () -> {
                    LOG.info("User cancelled the gate ranking");
                    run.cancel();
                    return true;
                });
        // Determinate: one step per combination, so the bar means something.
        // Sized from THIS combination's mode count — a fixed 32 would leave the
        // bar at an eighth of its travel on a three-mode ranking.
        final int totalSteps = SignScanBatch.combinationCount(comb.getNmaSet().size());
        handle.start(totalSteps);

        final AtomicInteger step = new AtomicInteger();
        RequestProcessor.Task task = SignScanBatch.submitRanking(
                nmaController, structure, tunnel, comb,
                message -> handle.progress(message, Math.min(step.incrementAndGet(), totalSteps)),
                run);
        // the ranking's work is registered: the conformer button waits for its end (T46)
        updateConformerReadout();

        task.addTaskListener(t -> WindowManager.getDefault().invokeWhenUIReady(() -> {
            handle.finish();
            rankingRuns = false;
            // enabled again unless a sign-scan batch runs (T47)
            rankByGateOpeningButton.setEnabled(!nmaController.isAnySignScanRunning());
            // the ranking has ended, stopped or finished: the conformer button may compute again (T46)
            updateConformerReadout();
            // The worker found the trajectory on another structure than the one
            // the ranking was started for, and stopped before computing anything.
            if (run.getStopMessage() != null) {
                warn(run.getStopMessage());
            }
            // Only a run that actually stamped a table may move the chart.
            // Cancellation, a halted guard, or no measurable rows all leave the
            // controller holding the PREVIOUS table, and switching to it would
            // present an older ranking as this one's result.
            if (run.isStamped()) {
                showRankedOrder();
                // A column selected BEFORE the scan ran had no row to read, so its
                // readout says "no ranking data" and the trajectory button is
                // disabled. The new table answers for it; without this refresh the
                // operator would have to reselect the same column to notice.
                updateConformerReadout();
            }
        }));
    }

    /**
     * Switches the chart to the ranking the button just computed.
     *
     * <p>ONE ACTION, ONE RESULT. Ranking and then leaving the chart in mode-number
     * order would make the button look like it did nothing, which is exactly the
     * confusion the "rank selected, nothing changes" follow-up describes. After
     * this button runs a matching table definitely exists, so the switch is
     * guaranteed to show something.</p>
     *
     * <p>{@code setSelectedItem} fires the combo's handler once, which calls
     * {@code setCnmvOrderByGateOpening} and repaints — identical to a manual
     * switch. When the combo is ALREADY on the ranking it fires nothing, so the
     * repaint is issued directly; otherwise a second ranking would leave the
     * chart showing the first one's order.</p>
     */
    private void showRankedOrder() {
        if (ORDER_GATE_OPENING.equals(columnOrderComboBoxModel.getSelectedItem())) {
            nmaController.setCnmvOrderByGateOpening(true);
        } else {
            columnOrderComboBoxModel.setSelectedItem(ORDER_GATE_OPENING);
        }
    }

    private void warn(String message) {
        JOptionPane.showMessageDialog(this, message, "Gate ranking",
                JOptionPane.WARNING_MESSAGE);
    }

    /** The active structures in the order of the structure list, so that a message always names them alike. */
    private List<Structure> activeStructuresInListOrder() {
        List<Structure> active = new ArrayList<>();
        for (Structure candidate : structureController.getStructures()) {
            if (structureController.isActive(candidate)) {
                active.add(candidate);
            }
        }
        return active;
    }

    /** The structures that hold a combination of modes: the ones a combined chart can show. */
    private List<Structure> structuresHoldingACombination() {
        List<Structure> holding = new ArrayList<>();
        for (Structure candidate : structureController.getStructures()) {
            NMACombination comb = nmaController.getActiveCombinationByStruct(candidate);
            if (comb != null && comb.getNmaSet() != null && !comb.getNmaSet().isEmpty()) {
                holding.add(candidate);
            }
        }
        return holding;
    }

    private void init() {
        structureController.addStructureListener(this);
        structureController.addStructureActivityListener(this);
        structureController.addStructureModificationListener(this);
//        nmaController.addNMAEventListener(this);
        tunnelController.addTunnelEventListener(this);
        nmaController.registerListener(this);
        workspaceController.addWorkspaceStateListener(this);

        java.awt.Container p = combineNMAPanel1.getParent();
        LOG.debug("CNMV parent = " + (p != null ? p.getClass().getName() : "null"));
        LOG.debug("CNMV parent layout = " + (p != null && p.getLayout() != null ? p.getLayout().getClass().getName() : "null"));
        LOG.debug("CNMV parent's parent = " + (p != null && p.getParent() != null ? p.getParent().getClass().getName() : "null"));

        // Publish the slider's initial position so the controller and the widget
        // agree before the user touches anything. The conformer amplitude needs no
        // equivalent: it is derived from the selected column, and nothing is
        // selected yet, so the controller's own 5.0 default stands until a
        // selection replaces it.
        chartAmplitudeValueLabel.setText(
                String.format(java.util.Locale.US, "%.1f", getChartAmplitudeValue()));
        nmaController.setCnmvChartAmplitude(getChartAmplitudeValue());

        // Starts disabled in the form and stays that way until a ranked column is
        // selected; calling it here makes the readout and the button agree from
        // the first frame rather than from the first click.
        updateConformerReadout();

        // Static tooltips, harmonised into Bundle.properties (see installTooltips()).
        installTooltips();

        // Responsive readout placement. Re-evaluated whenever the panel is resized;
        // updateCombinationReadout() calls it too, because the readout's width
        // depends on the text, which changes with what is hovered.
        nmaTunnelPanel.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                updateReadoutPlacement();
            }
        });
        javax.swing.SwingUtilities.invokeLater(this::updateReadoutPlacement);
    }

    /**
     * Whether the readout labels are currently on their own bottom row.
     * {@code null} until the first placement decision is made.
     */
    private Boolean readoutAtBottom = null;

    /**
     * Extra pixels the panel must gain before the readout is allowed back to the
     * right. Without it the layout can flap between the two arrangements on a
     * one-pixel drag, because moving the readout changes the width required.
     */
    private static final int READOUT_PLACEMENT_HYSTERESIS = 16;

    /**
     * Chooses between the two readout arrangements and rebuilds the layout when
     * the choice changes.
     * <p>
     * WIDE: readouts stacked in a third column on the right, Combination above
     * predicted RMSD.<br>
     * NARROW: readouts on their own row along the bottom, side by side,
     * Combination first.
     * <p>
     * GroupLayout cannot reflow, so the two arrangements are two different
     * layouts and this method swaps between them. The form defines the WIDE one,
     * which is also what {@code initComponents()} installs, so the form editor
     * shows the real default; NARROW exists only at runtime.
     */
    private void updateReadoutPlacement() {
        if (nmaTunnelPanel == null || combinationReadoutLabel == null || rmsdReadoutLabel == null) {
            return;
        }
        buildGroupPanels();

        int available = nmaTunnelPanel.getWidth();
        if (available <= 0) {
            return;   // not laid out yet; the invokeLater in init() will retry
        }

        // ONE MEASUREMENT PER GROUP, not one per control.
        //
        // The old calculation summed the widest control of each of three
        // notional columns, and every control added since Stage 2 had to be
        // remembered and added to it by hand. Two were not, and the WIDE
        // arrangement was chosen at widths it did not fit in — twice. A group
        // panel reports its own preferred width from its own layout, so a
        // control added inside one is measured whether or not anyone updates
        // this method.
        java.awt.Insets in = nmaTunnelPanel.getInsets();
        int needed = in.left + in.right + 24
                + pref(chartGroupPanel) + 12 + pref(conformerGroupPanel) + 12 + pref(rankingGroupPanel);

        boolean wantStacked;
        if (readoutAtBottom == null) {
            wantStacked = available < needed;
        } else if (readoutAtBottom) {
            // Only return to the row once there is comfortably enough room.
            wantStacked = available < needed + READOUT_PLACEMENT_HYSTERESIS;
        } else {
            wantStacked = available < needed;
        }

        if (readoutAtBottom != null && readoutAtBottom == wantStacked) {
            return;
        }
        readoutAtBottom = wantStacked;
        rebuildTunnelPanelLayout(wantStacked);
        nmaTunnelPanel.revalidate();
        nmaTunnelPanel.repaint();
    }

    private static int pref(javax.swing.JComponent c) {
        return (c == null) ? 0 : c.getPreferredSize().width;
    }

    // ========================================================================
    // Grouped sections
    // ========================================================================
    /**
     * The three sections the controls are gathered into. Built once, at runtime.
     *
     * <p>WHY RUNTIME AND NOT THE FORM. {@code initComponents()} adds every
     * control straight to {@code nmaTunnelPanel} under a GroupLayout the form
     * generated — but that layout has never survived the first frame: {@link
     * #updateReadoutPlacement()} replaces it on the first resize and has done
     * since the responsive arrangement was introduced. Declaring the sub-panels
     * in the form would therefore duplicate a structure only the GUI builder's
     * preview ever sees, while adding three more containers to keep in step
     * across the two runtime arrangements. Re-parenting once here keeps the form
     * as the single declaration of the CONTROLS and this file as the single
     * declaration of their ARRANGEMENT.</p>
     *
     * <p>Idempotent: the first call builds and re-parents, every later call
     * returns immediately, so the resize path costs nothing extra.</p>
     */
    private javax.swing.JPanel chartGroupPanel;
    private javax.swing.JPanel conformerGroupPanel;
    private javax.swing.JPanel rankingGroupPanel;

    private void buildGroupPanels() {
        if (chartGroupPanel != null) {
            return;
        }

        chartGroupPanel = titledGroup("Chart");
        conformerGroupPanel = titledGroup("Conformer");
        rankingGroupPanel = titledGroup("Ranking");

        // Everything moves out of nmaTunnelPanel first. A GroupLayout throws if
        // it is asked to lay out a component that is not a child of its host, so
        // the form's layout must be discarded before the controls are re-parented,
        // not after.
        nmaTunnelPanel.removeAll();

        // ---- Group 1: Chart. What is computed and how it is drawn. ----
        javax.swing.GroupLayout c = new javax.swing.GroupLayout(chartGroupPanel);
        chartGroupPanel.setLayout(c);
        c.setHorizontalGroup(
            c.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(c.createSequentialGroup()
                .addContainerGap()
                .addGroup(c.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(compositionButton)
                    .addGroup(c.createSequentialGroup()
                        .addComponent(tunnelPropertyCombinedLabel)
                        .addGap(8, 8, 8)
                        .addComponent(combinedChartComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, 141, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(c.createSequentialGroup()
                        .addComponent(chartAmplitudeLabel)
                        .addGap(8, 8, 8)
                        .addComponent(chartAmplitudeSlider, 80, 200, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(8, 8, 8)
                        .addComponent(chartAmplitudeValueLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(c.createSequentialGroup()
                        .addComponent(includeRigidWallMotionCheckBox)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(detailedHeadersCheckBox)))
                .addContainerGap())
        );
        c.setVerticalGroup(
            c.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(c.createSequentialGroup()
                .addComponent(compositionButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(c.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(tunnelPropertyCombinedLabel)
                    .addComponent(combinedChartComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(c.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(chartAmplitudeLabel)
                    .addComponent(chartAmplitudeSlider, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(chartAmplitudeValueLabel))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(c.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(includeRigidWallMotionCheckBox)
                    .addComponent(detailedHeadersCheckBox))
                .addContainerGap(0, Short.MAX_VALUE))
        );

        // ---- Group 2: Conformer. The selected column and what it would build. ----
        javax.swing.GroupLayout f = new javax.swing.GroupLayout(conformerGroupPanel);
        conformerGroupPanel.setLayout(f);
        f.setHorizontalGroup(
            f.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(f.createSequentialGroup()
                .addContainerGap()
                .addGroup(f.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(computeConformerTrajectoryButton)
                    .addGroup(f.createSequentialGroup()
                        .addComponent(conformerAmplitudeLabel)
                        .addGap(8, 8, 8)
                        .addComponent(conformerAmplitudeReadout, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(combinationReadoutLabel, 60, 200, Short.MAX_VALUE)
                    .addComponent(rmsdReadoutLabel, 60, 200, Short.MAX_VALUE))
                .addContainerGap())
        );
        f.setVerticalGroup(
            f.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(f.createSequentialGroup()
                .addComponent(computeConformerTrajectoryButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(f.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(conformerAmplitudeLabel)
                    .addComponent(conformerAmplitudeReadout))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(combinationReadoutLabel)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(rmsdReadoutLabel)
                .addContainerGap(0, Short.MAX_VALUE))
        );

        // ---- Group 3: Ranking. How the columns are ordered. ----
        javax.swing.GroupLayout r = new javax.swing.GroupLayout(rankingGroupPanel);
        rankingGroupPanel.setLayout(r);
        r.setHorizontalGroup(
            r.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(r.createSequentialGroup()
                .addContainerGap()
                .addGroup(r.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(rankByGateOpeningButton)
                    .addGroup(r.createSequentialGroup()
                        .addComponent(columnOrderLabel)
                        .addGap(8, 8, 8)
                        .addComponent(columnOrderComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, 141, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap())
        );
        r.setVerticalGroup(
            r.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(r.createSequentialGroup()
                .addComponent(rankByGateOpeningButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(r.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(columnOrderLabel)
                    .addComponent(columnOrderComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap(0, Short.MAX_VALUE))
        );

        // nmaTunnelPanel is EMPTY at this instant and still holds the form's
        // GroupLayout, which now names components that are no longer its
        // children — a state that throws on the next layout pass. It must not
        // survive this method, and the caller cannot be relied on to reach the
        // rebuild: updateReadoutPlacement returns early when the panel has no
        // width yet, which is exactly the first call.
        //
        // The nested buildGroupPanels() call returns immediately; the guard
        // field is assigned at the top of this method.
        rebuildTunnelPanelLayout(false);
    }

    /** A section container with the same titled-border idiom NMATopComponent uses. */
    private static javax.swing.JPanel titledGroup(String title) {
        javax.swing.JPanel p = new javax.swing.JPanel();
        p.setBorder(javax.swing.BorderFactory.createTitledBorder(null, title,
                javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION,
                javax.swing.border.TitledBorder.DEFAULT_POSITION,
                new java.awt.Font("Tahoma", java.awt.Font.BOLD, 11)));
        return p;
    }

    /**
     * Arranges the three sections: side by side when they fit, stacked when they
     * do not.
     *
     * <p>Only the three panels move. Whatever a section contains is laid out by
     * that section's own GroupLayout and is unaffected by the panel width, which
     * is the whole point of the grouping — a control can no longer be lost from
     * one arrangement by being added to the other.</p>
     *
     * @param stacked {@code true} for the NARROW arrangement
     */
    private void rebuildTunnelPanelLayout(boolean stacked) {
        buildGroupPanels();
        javax.swing.GroupLayout l = new javax.swing.GroupLayout(nmaTunnelPanel);
        nmaTunnelPanel.setLayout(l);

        if (!stacked) {
            l.setHorizontalGroup(
                l.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(l.createSequentialGroup()
                    .addContainerGap()
                    .addComponent(chartGroupPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                    .addComponent(conformerGroupPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                    .addComponent(rankingGroupPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addContainerGap())
            );
            l.setVerticalGroup(
                l.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(l.createSequentialGroup()
                    .addGap(4, 4, 4)
                    .addGroup(l.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                        .addComponent(chartGroupPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(conformerGroupPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(rankingGroupPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                    .addGap(4, 4, 4))
            );
        } else {
            l.setHorizontalGroup(
                l.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(l.createSequentialGroup()
                    .addContainerGap()
                    .addGroup(l.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                        .addComponent(chartGroupPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(conformerGroupPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(rankingGroupPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                    .addContainerGap())
            );
            l.setVerticalGroup(
                l.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(l.createSequentialGroup()
                    .addGap(4, 4, 4)
                    .addComponent(chartGroupPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                    .addComponent(conformerGroupPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                    .addComponent(rankingGroupPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGap(4, 4, 4))
            );
        }
    }

    /**
     * @return the TRAJECTORY amplitude the readout currently stands for
     * <p>
     * Reads the CONTROLLER, not the widget. The readout is a label derived from
     * the gate-scan table, so the widget's text is a rendering of this value and
     * not its source; parsing the text back would have to undo the em-dash and
     * the "(no ranking data)" suffix to recover a number the controller already
     * holds exactly.
     */
    public float getConformerAmplitudeValue() {
        return nmaController.getConformerAmplitude();
    }

    /**
     * Writes a trajectory amplitude straight to the controller, for workspace
     * restore.
     * <p>
     * NO CLAMPING ANY MORE, and no suppression flag. Both existed to protect a
     * spinner whose model bounded the value at +/-30 and whose setValue would
     * have echoed back into the controller. The readout is a label: it has no
     * model to violate and fires no events. A restored amplitude is now stored
     * verbatim, which is the honest thing to do with a number that describes
     * conformers already generated.
     * <p>
     * The label itself is left alone here. It is rewritten by
     * {@link #updateConformerReadout()} from the selected column, and a restore
     * happens with no column selected, so writing text here would only put up a
     * number the next selection immediately replaces.
     *
     * @param value the restored trajectory amplitude
     */
    public void setConformerAmplitudeValue(float value) {
        nmaController.setConformerAmplitude(value);
    }

    /**
     * Backing-integer steps per displayed amplitude unit, matching the SNMV's
     * {@code AMPLITUDE_UNITS_PER_STEP} exactly.
     * <p>
     * SAME DIVISOR, DIFFERENT RANGE. The two sliders express the same quantity
     * in the same unit, so a value read off one means the same thing on the
     * other and the persisted float needs no conversion. Only the reach differs:
     * backing -50..+50 here gives a displayed -25.0..+25.0 in half-unit steps,
     * against the SNMV's -20..+20 for -10.0..+10.0. The wider reach is what lets
     * the chart be computed at the amplitudes the gate scan actually swept —
     * peak coefficients run to +/-25 and the harmonic window admits |12.50| on
     * 4TPO, both unreachable at +/-10.
     */
    private static final double AMPLITUDE_UNITS_PER_STEP = 2.0d;

    /**
     * @return the CNMV chart's screening amplitude as displayed, i.e. the slider
     * position divided by the half-unit divisor
     */
    public float getChartAmplitudeValue() {
        return (float) (chartAmplitudeSlider.getValue() / AMPLITUDE_UNITS_PER_STEP);
    }

    /**
     * Suppresses {@link #chartAmplitudeSliderStateChanged} while the slider is
     * written programmatically. See setChartAmplitudeValue.
     */
    private boolean suppressChartAmplitudeEvents = false;

    /**
     * Writes a screening amplitude into the CNMV slider, for workspace restore.
     * <p>
     * Mirrors the SNMV's setter: a suppression flag so the restore does not
     * bounce back into the controller, snapping to the nearest half unit the
     * integer model can express, clamping to the slider's own bounds rather than
     * throwing, and a WARN naming the offending value — a chart restored at a
     * different amplitude from the one it was computed at is not the same chart.
     *
     * @param value the restored screening amplitude, as displayed
     */
    public void setChartAmplitudeValue(float value) {
        if (chartAmplitudeSlider == null) {
            return;
        }
        double min = chartAmplitudeSlider.getMinimum() / AMPLITUDE_UNITS_PER_STEP;
        double max = chartAmplitudeSlider.getMaximum() / AMPLITUDE_UNITS_PER_STEP;

        double clamped = value;
        if (clamped < min || clamped > max) {
            clamped = Math.max(min, Math.min(max, clamped));
            LOG.warn("Restored CNMV chart amplitude " + value + " is outside the slider range ["
                    + min + ", " + max + "]; clamped to " + clamped
                    + ". The stored chart was computed at the original value.");
        }

        int backing = (int) Math.round(clamped * AMPLITUDE_UNITS_PER_STEP);
        double snapped = backing / AMPLITUDE_UNITS_PER_STEP;
        if (Math.abs(snapped - value) > 1e-6) {
            LOG.info("Restored CNMV chart amplitude " + value + " snapped to " + snapped
                    + ", the nearest half unit the slider can express.");
        }

        suppressChartAmplitudeEvents = true;
        try {
            chartAmplitudeSlider.setValue(backing);
        } finally {
            suppressChartAmplitudeEvents = false;
        }
        chartAmplitudeValueLabel.setText(String.format(java.util.Locale.US, "%.1f", snapped));
        nmaController.setCnmvChartAmplitude((float) snapped);
    }

    /**
     * Rewrites the conformer readout from the selected column, and gates the
     * trajectory button on what it found.
     *
     * <p>ONE METHOD FOR BOTH, deliberately: the button's precondition is exactly
     * "the readout shows a number", so deriving them separately would let the
     * button be pressable while the readout says there is nothing to build.</p>
     *
     * <p>THE CONTROLLER FIELD IS NOT CLEARED on a miss. Its other readers — the
     * predicted-RMSD line and the hover tooltip — show an amplitude times K, and
     * showing that product as zero would read as "this combination does not
     * move" rather than "no column is selected". The last real value is the less
     * misleading of the two, and the button is disabled either way, so a stale
     * field cannot be built from.</p>
     */
    /**
     * A sign-scan batch started or ended (T47, B2-2): the rank button waits for every batch's end and for its own
     * ranking's; the conformer button follows its column's structure.
     */
    public void refreshForSignScan() {
        if (rankByGateOpeningButton != null) {
            rankByGateOpeningButton.setEnabled(!nmaController.isAnySignScanRunning() && !rankingRuns);
        }
        updateConformerReadout();
    }

    /** True from the rank button's press until its ranking's end (T47): a batch's end does not enable it meanwhile. */
    private boolean rankingRuns;

    public void updateConformerReadout() {
        if (conformerAmplitudeReadout == null) {
            return;
        }
        String text = "—";
        String tip = null;
        boolean canCompute = false;

        NMACombination selected = null;
        if (combineNMAPanel1 != null
                && combineNMAPanel1.getChart() != null
                && combineNMAPanel1.getChart().getPlot() instanceof CombineNMAPlot) {
            selected = ((CombineNMAPlot) combineNMAPanel1.getChart().getPlot())
                    .findSelectedCombination();
        }

        if (selected != null) {
            GateScanLookup.Result result = GateScanLookup.resolve(selected);
            Double peak = result.displayPeakCoeff();
            if (peak == null || !Boolean.TRUE.equals(result.row.cleanInWindow)) {
                text = "— (no ranking data)";
                tip = result.hasRow()
                        ? "The table has no clean in-window peak for this combination."
                        : result.unavailableReason;
            } else {
                text = String.format(java.util.Locale.US, "%+.2f", peak);
                canCompute = true;
                nmaController.setConformerAmplitude(peak.floatValue());

                // The predicted Calpha RMSD, BESIDE the control that sets the
                // amplitude rather than only on the combination label further
                // along the row. The amplitude alone does not say how far the
                // structure moves -- K varies with the sign vector, so the same
                // number means a different displacement for a different
                // combination -- and this is where the amplitude is chosen.
                //
                // DISPLAY ONLY. getPredictedK is the same cached, pure call the
                // combination readout already makes, and its null branch is
                // reused verbatim: no second computation path, nothing written
                // back to the controller here.
                Double k = nmaController.getPredictedK(selected);
                if (k == null || Double.isNaN(k)) {
                    text = text + "  (RMSD n/a)";
                    tip = "Predicted RMSD not available: the modes are not converted to"
                            + " vibrational, or there is no Calpha overlap with the"
                            + " computed chains.";
                } else {
                    double predicted = Math.abs(peak) * k;
                    text = String.format(java.util.Locale.US, "%s  (%.3f A)", text, predicted);
                    tip = String.format(java.util.Locale.US,
                            "<html>Conformer amplitude %+.2f<br>"
                            + "PREDICTED Calpha RMSD %.4f A<br>"
                            + "K = %.6f A per unit amplitude<br>"
                            + "<i>prediction from the linear model, not a measurement</i></html>",
                            peak, predicted, k);
                }
            }
        }

        conformerAmplitudeReadout.setText(text);
        conformerAmplitudeReadout.setToolTipText(tip != null ? tip : tip("conformerAmplitudeReadout"));
        if (computeConformerTrajectoryButton != null) {
            // disabled while the column's structure is ranked by gate opening, as the rank button is (T46)
            computeConformerTrajectoryButton.setEnabled(canCompute
                    && !(selected != null && nmaController.isGateRankingRunning(selected.getStructure()))
                    // and while a sign-scan batch runs on it (T47)
                    && !(selected != null && nmaController.isSignScanRunning(selected.getStructure())));
        }
        // The predicted-RMSD line multiplies K by the amplitude just written, so
        // it is stale until refreshed here.
        updateCombinationReadout();
    }

    /**
     * Resolves a static tooltip string from {@code Bundle.properties} by component
     * name, i.e. the {@code CombineNMATopComponent.<name>.toolTipText} key.
     */
    private static String tip(String componentName) {
        return org.openide.util.NbBundle.getMessage(
                CombineNMATopComponent.class, "CombineNMATopComponent." + componentName + ".toolTipText");
    }

    /**
     * Installs every static tooltip from {@code Bundle.properties}, keeping all fixed
     * tooltip text in one place. There are no state-dependent tooltips here.
     */
    private void installTooltips() {
        tunnelPropertyCombinedLabel.setToolTipText(tip("tunnelPropertyCombinedLabel"));
        combinedChartComboBox.setToolTipText(tip("combinedChartComboBox"));
        compositionButton.setToolTipText(tip("compositionButton"));
        detailedHeadersCheckBox.setToolTipText(tip("detailedHeadersCheckBox"));
        combinationReadoutLabel.setToolTipText(tip("combinationReadoutLabel"));
        columnOrderComboBox.setToolTipText(tip("columnOrderComboBox"));
        rankByGateOpeningButton.setToolTipText(tip("rankByGateOpeningButton"));
        chartAmplitudeLabel.setToolTipText(tip("chartAmplitudeLabel"));
        chartAmplitudeSlider.setToolTipText(tip("chartAmplitudeSlider"));
        computeConformerTrajectoryButton.setToolTipText(tip("computeConformerTrajectoryButton"));
        // conformerAmplitudeReadout is deliberately absent: updateConformerReadout
        // owns its tooltip, swapping in the reason there is no number when there
        // isn't one. Setting it here would be overwritten on the first update.
    }

    public void updateCombinationReadout() {
        if (combinationReadoutLabel == null) {
            return;
        }
        String text = " Combination: — ";
        String rmsdText = " predicted RMSD: — ";
        String tip = null;
        if (combineNMAPanel1 != null
                && combineNMAPanel1.getChart() != null
                && combineNMAPanel1.getChart().getPlot() instanceof CombineNMAPlot) {
            CombineNMAPlot plot = (CombineNMAPlot) combineNMAPanel1.getChart().getPlot();
            NMACombination combo = plot.getHoveredCombination();
            if (combo == null) {
                combo = plot.findSelectedCombination();
            }
            if (combo != null) {
                // VISIBLE text is kept short: the combination and its predicted RMSD,
                // nothing more. This label shares row 2 with the wall-sway checkbox
                // and the conformer amplitude spinner, so anything longer forces the
                // whole top component wider than the chart needs.
                //
                // K and the Calpha count still matter for auditing against
                // [CONFORMER_PROVENANCE]: both go through
                // NMAController.predictedKFromCalphas so the formula cannot drift,
                // but activeChainListByStruct and tempComputedForChainListByStruct
                // are independent maps and a stale one would show up as a different
                // Calpha count. They therefore live on this label's own TOOLTIP
                // rather than on screen. Nothing is lost, and the row stays narrow.
                //
                // Pure read: no controller-field mutation, no trajectory, no
                // snapshot, and compSphereVecLocal is not reached.
                text = " Combination: " + plot.formatCombination(combo);
                Double k = nmaController.getPredictedK(combo);
                if (k == null || Double.isNaN(k)) {
                    rmsdText = " predicted RMSD: n/a";
                    tip = "Predicted RMSD not available: the modes are not converted to"
                            + " vibrational, or there is no Calpha overlap with the computed chains.";
                } else {
                    float trajAmp = nmaController.getConformerAmplitude();
                    rmsdText = String.format(" predicted RMSD %.3f A", Math.abs(trajAmp) * k);
                    tip = String.format("<html>Combination %s<br>"
                            + "PREDICTED Calpha RMSD %.4f A at conformer amplitude %.2f<br>"
                            + "K = %.6f A per unit amplitude, over %d Calpha<br>"
                            + "<i>prediction from the linear model, not a measurement</i></html>",
                            plot.formatCombination(combo), Math.abs(trajAmp) * k, trajAmp, k,
                            nmaController.getCalphaAtomsForPredictedK(combo.getStructure()).size());
                }
            }
        }
        final String finalText = text;
        final String finalRmsd = rmsdText;
        // Either label clips to "..." on a narrow panel, and the audit detail (K,
        // the Calpha count) is deliberately not on screen at all, so the same full
        // tooltip goes on BOTH. Falls back to the visible text when there is no
        // combination to describe.
        final String finalTip = (tip != null) ? tip : finalText.trim();
        Runnable apply = () -> {
            combinationReadoutLabel.setText(finalText);
            combinationReadoutLabel.setToolTipText(finalTip);
            if (rmsdReadoutLabel != null) {
                rmsdReadoutLabel.setText(finalRmsd);
                rmsdReadoutLabel.setToolTipText(finalTip);
            }
        };
        if (javax.swing.SwingUtilities.isEventDispatchThread()) {
            apply.run();
            // The readout's width depends on the text just set, so the wide/narrow
            // decision has to be re-taken here and not only on resize.
            updateReadoutPlacement();
        } else {
            javax.swing.SwingUtilities.invokeLater(() -> {
                apply.run();
                updateReadoutPlacement();
            });
        }
    }

    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        nmaTunnelPanel = new javax.swing.JPanel();
        combinedChartComboBox = new javax.swing.JComboBox<>();
        compositionButton = new javax.swing.JButton();
        tunnelPropertyCombinedLabel = new javax.swing.JLabel();
        columnOrderLabel = new javax.swing.JLabel();
        columnOrderComboBox = new javax.swing.JComboBox<>();
        rankByGateOpeningButton = new javax.swing.JButton();
        detailedHeadersCheckBox = new javax.swing.JCheckBox();
        includeRigidWallMotionCheckBox = new javax.swing.JCheckBox();
        conformerAmplitudeLabel = new javax.swing.JLabel();
        conformerAmplitudeReadout = new javax.swing.JLabel();
        chartAmplitudeLabel = new javax.swing.JLabel();
        chartAmplitudeSlider = new javax.swing.JSlider();
        chartAmplitudeValueLabel = new javax.swing.JLabel();
        computeConformerTrajectoryButton = new javax.swing.JButton();
        combinationReadoutLabel = new javax.swing.JLabel();
        rmsdReadoutLabel = new javax.swing.JLabel();
        combineNMAPanel1 = new cz.caver.nma.gui.CombineNMAPanel();

        setMaximumSize(new java.awt.Dimension(360, 2147483647));

        combinedChartComboBox.setModel(combinedChartComboBoxModel);
        combinedChartComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                combinedChartComboBoxActionPerformed(evt);
            }
        });

        compositionButton.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(compositionButton, org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.compositionButton.text")); // NOI18N
        compositionButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                compositionButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(tunnelPropertyCombinedLabel, org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.tunnelPropertyCombinedLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(columnOrderLabel, org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.columnOrderLabel.text")); // NOI18N

        columnOrderComboBox.setModel(columnOrderComboBoxModel);
        columnOrderComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                columnOrderComboBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(rankByGateOpeningButton, org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.rankByGateOpeningButton.text")); // NOI18N
        rankByGateOpeningButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                rankByGateOpeningButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(detailedHeadersCheckBox, org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.detailedHeadersCheckBox.text")); // NOI18N
        detailedHeadersCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                detailedHeadersCheckBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(includeRigidWallMotionCheckBox, org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.includeRigidWallMotionCheckBox.text")); // NOI18N
        includeRigidWallMotionCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                includeRigidWallMotionCheckBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(conformerAmplitudeLabel, org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.conformerAmplitudeLabel.text")); // NOI18N
        conformerAmplitudeLabel.setToolTipText(org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.conformerAmplitudeLabel.toolTipText")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(conformerAmplitudeReadout, org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.conformerAmplitudeReadout.text")); // NOI18N
        conformerAmplitudeReadout.setToolTipText(org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.conformerAmplitudeReadout.toolTipText")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(chartAmplitudeLabel, org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.chartAmplitudeLabel.text")); // NOI18N
        chartAmplitudeLabel.setToolTipText(org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.chartAmplitudeLabel.toolTipText")); // NOI18N

        chartAmplitudeSlider.setMaximum(50);
        chartAmplitudeSlider.setMinimum(-50);
        chartAmplitudeSlider.setValue(10);
        chartAmplitudeSlider.setToolTipText(org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.chartAmplitudeSlider.toolTipText")); // NOI18N
        chartAmplitudeSlider.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                chartAmplitudeSliderStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(chartAmplitudeValueLabel, org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.chartAmplitudeValueLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(computeConformerTrajectoryButton, org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.computeConformerTrajectoryButton.text")); // NOI18N
        computeConformerTrajectoryButton.setToolTipText(org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.computeConformerTrajectoryButton.toolTipText")); // NOI18N
        computeConformerTrajectoryButton.setEnabled(false);
        computeConformerTrajectoryButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                computeConformerTrajectoryButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(combinationReadoutLabel, org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.combinationReadoutLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(rmsdReadoutLabel, org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.rmsdReadoutLabel.text")); // NOI18N

        javax.swing.GroupLayout nmaTunnelPanelLayout = new javax.swing.GroupLayout(nmaTunnelPanel);
        nmaTunnelPanel.setLayout(nmaTunnelPanelLayout);
        nmaTunnelPanelLayout.setHorizontalGroup(
            nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(compositionButton)
                    .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                        .addComponent(includeRigidWallMotionCheckBox)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(detailedHeadersCheckBox))
                    .addComponent(computeConformerTrajectoryButton))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                        .addComponent(tunnelPropertyCombinedLabel)
                        .addGap(8, 8, 8)
                        .addComponent(combinedChartComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, 141, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                        .addComponent(conformerAmplitudeLabel)
                        .addGap(8, 8, 8)
                        .addComponent(conformerAmplitudeReadout, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                        .addComponent(chartAmplitudeLabel)
                        .addGap(8, 8, 8)
                        .addComponent(chartAmplitudeSlider, 80, 220, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(8, 8, 8)
                        .addComponent(chartAmplitudeValueLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                        .addComponent(columnOrderLabel)
                        .addGap(8, 8, 8)
                        .addComponent(columnOrderComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, 141, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(rankByGateOpeningButton)))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(combinationReadoutLabel, 60, 180, Short.MAX_VALUE)
                    .addComponent(rmsdReadoutLabel, 60, 180, Short.MAX_VALUE))
                .addContainerGap())
        );
        nmaTunnelPanelLayout.setVerticalGroup(
            nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                .addGap(4, 4, 4)
                .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(combinedChartComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(tunnelPropertyCombinedLabel)
                    .addComponent(compositionButton)
                    .addComponent(combinationReadoutLabel))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(includeRigidWallMotionCheckBox)
                    .addComponent(detailedHeadersCheckBox)
                    .addComponent(conformerAmplitudeLabel)
                    .addComponent(conformerAmplitudeReadout)
                    .addComponent(rmsdReadoutLabel))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(computeConformerTrajectoryButton)
                    .addComponent(chartAmplitudeLabel)
                    .addComponent(chartAmplitudeSlider, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(chartAmplitudeValueLabel))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(columnOrderLabel)
                    .addComponent(columnOrderComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(rankByGateOpeningButton))
                .addGap(4, 4, 4))
        );

        javax.swing.GroupLayout combineNMAPanel1Layout = new javax.swing.GroupLayout(combineNMAPanel1);
        combineNMAPanel1.setLayout(combineNMAPanel1Layout);
        combineNMAPanel1Layout.setHorizontalGroup(
            combineNMAPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 0, Short.MAX_VALUE)
        );
        combineNMAPanel1Layout.setVerticalGroup(
            combineNMAPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 431, Short.MAX_VALUE)
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addGap(5, 5, 5)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(combineNMAPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(nmaTunnelPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(5, 5, 5))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(nmaTunnelPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(combineNMAPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void combinedChartComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_combinedChartComboBoxActionPerformed
        if (combinedChartComboBoxModel.getSelectedItem() != null) {
            GenericProperty pro = (GenericProperty) combinedChartComboBoxModel.getSelectedItem();
            nmaController.setSelGenericPropCombinedByStruct(nmaController.getSelectedStructure(), pro);
        }

        //        testUpdateLegendandChart();
        if (nmaController.getDataset(NMADataType.COMBINE) != null) {
            nmaController.getDataset(NMADataType.COMBINE).repaintJFreeChart();
        }
        refreshWallSwayCheckbox();
    }//GEN-LAST:event_combinedChartComboBoxActionPerformed

    private void compositionButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_compositionButtonActionPerformed
        Structure selectedStructure = getSelectedStructure();
        if (selectedStructure == null) {
            return;
        }

        nmaController.testModeExploration(selectedStructure, true);

        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(selectedStructure);
        if (nmaResult.isPresent()) {
            nmaController.computeCompositionChart_2(nmaResult.get(),
                    // =================== tunnelController.getLastActiveTunnel()
                    nmaController.getActiveTunnelByStruct(selectedStructure))
                    .whenComplete((r, t) -> {
                        // either fnished or failed, re-enable all GUI components
                        WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false));
                    });
        }
    }//GEN-LAST:event_compositionButtonActionPerformed

    private void detailedHeadersCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_detailedHeadersCheckBoxActionPerformed
        if (combineNMAPanel1 == null
                || combineNMAPanel1.getChart() == null
                || !(combineNMAPanel1.getChart().getPlot() instanceof CombineNMAPlot)) {
            return;
        }
        CombineNMAPlot plot = (CombineNMAPlot) combineNMAPanel1.getChart().getPlot();
        plot.setDetailedHeaders(detailedHeadersCheckBox.isSelected());
    }//GEN-LAST:event_detailedHeadersCheckBoxActionPerformed

    private void includeRigidWallMotionCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_includeRigidWallMotionCheckBoxActionPerformed
        WallSwaySupport.applyToggle(nmaController, includeRigidWallMotionCheckBox.isSelected());
    }//GEN-LAST:event_includeRigidWallMotionCheckBoxActionPerformed

    private void chartAmplitudeSliderStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_chartAmplitudeSliderStateChanged
        // Programmatic writes (workspace restore) must not bounce back.
        if (suppressChartAmplitudeEvents) {
            return;
        }

        // THE LABEL FOLLOWS THE HANDLE; THE STORED VALUE DOES NOT.
        //
        // A JSlider fires on every pixel of a drag, so writing the controller
        // field here unconditionally would publish dozens of intermediate
        // amplitudes for one gesture. That is not merely wasteful: this value is
        // part of TunnelChartResult's cache identity, so each write changes which
        // computation the next compute would be considered a repeat of.
        //
        // The label is written on every event because the operator needs to see
        // where the handle is while dragging; the controller is written only when
        // getValueIsAdjusting() goes false, i.e. on release, so exactly one
        // amplitude per gesture reaches the model.
        chartAmplitudeValueLabel.setText(
                String.format(java.util.Locale.US, "%.1f", getChartAmplitudeValue()));

        if (chartAmplitudeSlider.getValueIsAdjusting()) {
            return;
        }

        // Publish ONLY. No recompute on release, by design: the chart cells are
        // amplitude-dependent, so a new amplitude means a full CNMV computation,
        // not a recolor. Doing that on every release would throw away the chart
        // the operator is reading each time they nudge the handle. The explicit
        // "Compute Combined Mode Chart" press is what consumes this value.
        nmaController.setCnmvChartAmplitude(getChartAmplitudeValue());
        LOG.info("CNMV chart amplitude set to " + getChartAmplitudeValue()
                + " (press Compute Combined Mode Chart to apply; the SNMV screening"
                + " amplitude " + nmaController.getAmplitude2SliderValue() + " is unchanged)");
    }//GEN-LAST:event_chartAmplitudeSliderStateChanged

    private void computeConformerTrajectoryButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_computeConformerTrajectoryButtonActionPerformed
        // What used to happen on the header click itself, now that the click only
        // selects. The state this depends on — activeCnmvPhaseSelection and the
        // dataset selection flags — is still established by onSelectionChanged, so
        // this runs against exactly the same inputs the auto-compute did.
        Structure structure = getSelectedStructure();
        if (structure == null) {
            return;
        }
        if (nmaController.getActiveCombinationByStruct(structure) == null) {
            // Not defensive padding: the active combination comes from the mode
            // panel only, so it is null until modes are chosen there, while a
            // selected chart column makes the button look ready. Deselecting a
            // column does not clear it: the DESELECT branch of onSelectionChanged
            // passes null, which setActiveCombinationByStruct ignores, and only
            // the CNMV phase selection is cleared.
            LOG.warn("Compute conformer trajectory: no active combination for "
                    + structure.getName() + "; nothing to build.");
            StatusDisplayer.getDefault().setStatusText(
                    "No active mode combination. Choose the modes in the Normal Mode"
                    + " Analysis window, then select a chart column again.");
            return;
        }

        if (nmaController.chartShowsColumnNotHeld(structure)) {
            // the chart and the controller are the column's two holders: a conformer is built only from the column the
            // controller holds, never from the combination's own phases under a column shown as selected (B2e)
            cz.caver.nma.ReasonLog.warn("The conformer of " + structure.getName() + " was not computed: the CNMV chart"
                    + " shows a column that is no longer selected. Select the column again.");
            StatusDisplayer.getDefault().setStatusText("Select the CNMV column again: it is no longer selected.");
            return;
        }

        final float amplitude = nmaController.getConformerAmplitude();
        LOG.info("CNMV_CONFORMER_TRAJECTORY requested at amplitude " + amplitude
                + " (the selected column's peak coefficient, NOT the chart amplitude "
                + nmaController.getCnmvChartAmplitude() + ")");

        computeConformerTrajectoryButton.setEnabled(false);
        try {
            nmaController.computeCombineTrajFromChart()
                    .whenComplete((r, t) -> WindowManager.getDefault().invokeWhenUIReady(() -> {
                        // Re-enabled from updateConformerReadout rather than
                        // unconditionally, so a selection that changed while the
                        // trajectory ran cannot leave the button enabled over a
                        // column with no peak.
                        updateConformerReadout();
                        if (t != null) {
                            LOG.warn("Conformer trajectory failed: " + t.getMessage());
                        }
                    }));
        } catch (Exception ex) {
            LOG.warn("Could not start the conformer trajectory: " + ex.getMessage());
            updateConformerReadout();
        }
    }//GEN-LAST:event_computeConformerTrajectoryButtonActionPerformed

    /**
     * Re-evaluates the wall-sway checkbox enabled state, tooltip and tick from the
     * current combined property, COMBINE dataset and shared flag. Called on
     * property-combo change, on activation and on refresh, and by the shared toggle
     * completion so both charts stay in sync. Enabled only for SPHERE OVERLAP on a
     * chart that carries totals.
     */
    public void refreshWallSwayCheckbox() {
        GenericProperty selected = (GenericProperty) combinedChartComboBoxModel.getSelectedItem();
        WallSwaySupport.updateCheckbox(includeRigidWallMotionCheckBox, nmaController, selected, NMADataType.COMBINE);
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JLabel combinationReadoutLabel;
    private javax.swing.JLabel rmsdReadoutLabel;
    private cz.caver.nma.gui.CombineNMAPanel combineNMAPanel1;
    private javax.swing.JComboBox<GenericProperty> combinedChartComboBox;
    private javax.swing.JComboBox<String> columnOrderComboBox;
    private javax.swing.JLabel columnOrderLabel;
    private javax.swing.JButton rankByGateOpeningButton;
    private javax.swing.JButton compositionButton;
    private javax.swing.JCheckBox detailedHeadersCheckBox;
    private javax.swing.JLabel conformerAmplitudeLabel;
    private javax.swing.JLabel conformerAmplitudeReadout;
    private javax.swing.JLabel chartAmplitudeLabel;
    private javax.swing.JSlider chartAmplitudeSlider;
    private javax.swing.JLabel chartAmplitudeValueLabel;
    private javax.swing.JButton computeConformerTrajectoryButton;
    private javax.swing.JCheckBox includeRigidWallMotionCheckBox;
    private javax.swing.JPanel nmaTunnelPanel;
    private javax.swing.JLabel tunnelPropertyCombinedLabel;
    // End of variables declaration//GEN-END:variables

    public void refreshComboBoxes(boolean refreshNma) {
        Structure structure = getSelectedStructure();
        if (refreshNma) {
            // get selected genericproperty           
            nmaController.setSelGenericPropCombinedByStruct(structure, (GenericProperty) combinedChartComboBoxModel.getSelectedItem());
            combinedChartComboBoxModel.removeAllElements();
            combinedChartComboBoxModel.addElement((GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_OVERLAP));
            combinedChartComboBoxModel.addElement((GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS));
            combinedChartComboBoxModel.addElement((GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS_CHANGE));
            combinedChartComboBoxModel.addElement((GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_FLUCTUATION));

            if (nmaController.getSelGenericPropCombinedByStruct(structure) != null) {
                combinedChartComboBoxModel.setSelectedItem(nmaController.getSelGenericPropCombinedByStruct(structure));
            }
        }
        // enable/disable rest of GUI
        if (nmaController.getTempComputedForChainListByStruct(structure) != null
                && new ArrayList<>(structure.getChains(new HashSet(nmaController.getTempComputedForChainListByStruct(structure)))).size() > 0) {
            setGUIEnabled(true, true);
        } else {
            setGUIEnabled(false, true);
        }
    }

    /**
     * Shows a chart property a loaded workspace stored, as a user choosing it does: the combo's handler gives it to
     * the controller and repaints the chart. Nothing runs when the combo already shows it.
     *
     * @param property one of the combo's choices
     */
    public void showSavedChartProperty(GenericProperty property) {
        combinedChartComboBoxModel.setSelectedItem(property);
    }

    public void setGUIEnabled(boolean enabled, boolean excludeImport) {
        setTunnelAnalysisGUIEnabled(true);

        combineNMAPanel1.repaint();
    }

    public void setTunnelAnalysisGUIEnabled(boolean enabled) {
        Structure structure = nmaController.getSelectedStructure();
        Boolean combBool = nmaController.getActiveTunnelByStruct(structure) != null
                && nmaController.getLatestCompletedNMAResultByStructure(getSelectedStructure()).isPresent()
                && nmaController.getActiveCombinationNMACountByStruct(getSelectedStructure()) >= 2
                && nmaController.getSelGenericPropCombinedByStruct(getSelectedStructure()) != null;
        combinedChartComboBox.setEnabled(combBool);

        compositionButton.setEnabled(combBool);
        showWhatTheBarWaitsFor(combBool ? null : barWaitsFor());
    }

    /** The chart area's own text before any chart, as its plot sets it (AbstractVisPlot, shared with other charts). */
    static final String CHART_NO_DATA_TEXT = "There are no data items to display, please either compute some data first"
            + " or select the correct structure context.";

    /** The Bundle keys of what the bar waits for, in the order a user meets them (apply 264, check 265). */
    static final String[] BAR_WAITS_FOR = {"CombineNMATopComponent.waitsForModes", "CombineNMATopComponent.waitsForTunnel",
        "CombineNMATopComponent.waitsForTwoModes", "CombineNMATopComponent.waitsForProperty"};

    /**
     * The first condition of the bar that is not met, as its Bundle key: the structure's computed modes, its active
     * tunnel, two modes or more in its active combination, a combined property (the conditions the bar's own test
     * reads, unchanged); null when they are all met or no single structure is selected (the chart's own text then).
     */
    String barWaitsFor() {
        Structure structure = getSelectedStructure();
        if (structure == null) {
            return null;
        }
        if (!nmaController.getLatestCompletedNMAResultByStructure(structure).isPresent()) {
            return BAR_WAITS_FOR[0];
        }
        if (nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()) == null) {
            return BAR_WAITS_FOR[1];
        }
        if (nmaController.getActiveCombinationNMACountByStruct(structure) < 2) {
            return BAR_WAITS_FOR[2];
        }
        if (nmaController.getSelGenericPropCombinedByStruct(structure) == null) {
            return BAR_WAITS_FOR[3];
        }
        return null;
    }

    /**
     * The empty chart area names what the bar waits for (the key's text), or shows its own text again (null). Only the
     * area's own text and these are replaced: a text another step put there stays.
     */
    private void showWhatTheBarWaitsFor(String key) {
        if (combineNMAPanel1 == null || combineNMAPanel1.getChart() == null
                || !(combineNMAPanel1.getChart().getPlot() instanceof CombineNMAPlot)) {
            return;
        }
        CombineNMAPlot plot = (CombineNMAPlot) combineNMAPanel1.getChart().getPlot();
        String shown = plot.getNoDataMessage();
        boolean ours = shown == null || CHART_NO_DATA_TEXT.equals(shown);
        for (String k : BAR_WAITS_FOR) {
            ours |= NbBundle.getMessage(CombineNMATopComponent.class, k).equals(shown);
        }
        String text = key == null ? CHART_NO_DATA_TEXT : NbBundle.getMessage(CombineNMATopComponent.class, key);
        if (ours && !text.equals(shown)) {
            plot.setNoDataMessage(text);
        }
    }

    public CombineNMAPanel getCombineNMAPanel1() {
        return combineNMAPanel1;
    }

    /**
     * Returns currently selected structure for channel computation.
     *
     * @return
     */
    private Structure getSelectedStructure() {
        if (structureController != null) {
            if (structureController.getActiveDataItemsCount() != 1) {
                return null;
            }
            return structureController.getFirstActiveDataItem();
        } else {
            return Lookup.getDefault().lookup(StructureController.class).getFirstActiveDataItem();
        }
    }

    public DefaultComboBoxModel<GenericProperty> getCombinedChartComboBoxModel() {
        return combinedChartComboBoxModel;
    }

    public JComboBox<GenericProperty> getCombinedChartComboBox() {
        return combinedChartComboBox;
    }

    public JButton getCompositionButton() {
        return compositionButton;
    }

    @Override
    public void nmaResultAdded(NMAEvent e) {
        if (!structureController.getActiveDataItems().isEmpty()) {
            setGUIEnabled(true, false);
        }

        refresh();
        refreshComboBoxes(true);
        repaint();
    }

    @Override
    public void nmaResultRemoved(NMAEvent e) {
        refreshComboBoxes(true);
    }

    @Override
    public void nmaRemoved(NMAEvent e) {
        refreshComboBoxes(true);
    }

    @Override
    public void activeNMAsChanged(NMAEvent e) {
        refreshComboBoxes(true);
    }

    @Override
    public void activeNMASetsChanged() {

    }

    @Override
    public void refreshNMAResultEvent(NMAEvent e) {

    }

    @Override
    public IDataType getDataType() {
        return NMADataType.COMBINE;
    }

    @Override
    public void onDatasetReplaced(IDataType visType, IDataset<? extends IDataItem_OLD> dataset) {
        // Only this chart's dataset. Re-evaluate the wall-sway checkbox as soon as a
        // recomputed dataset is set, so it enables on a fresh compute (including
        // after a workspace load) without needing the component closed and reopened.
        if (!NMADataType.COMBINE.equals(visType)) {
            return;
        }
        SwingUtilities.invokeLater(this::refreshWallSwayCheckbox);
    }

    @Override
    public void structureAdded(StructureEvent e) {

    }

    @Override
    public void structureRemoved(StructureEvent e) {
        refreshComboBoxes(true);
    }

    private void setWindowTitle(final String title) {
        if (title == null) {
            setName(cz.caver.nma.gui.Bundle.CTL_CombineNMATopComponent());
        } else {
            setName(cz.caver.nma.gui.Bundle.CTL_CombineNMATopComponent() + " (" + title + ")");
        }
    }

    /**
     * Resets all container panels and disables all GUI components.
     */
    private void refreshGUI() {
        // window title with current structure is cleared
        setWindowTitle(null);

        revalidate();
        setGUIEnabled(false, false);
    }

    public void refresh() {
        refreshGUI();

        Structure structure = getSelectedStructure();
        if (structure == null) {
            setGUIEnabled(false, true);
            refreshWallSwayCheckbox();
            return;
        }

        // currently active structure is set
        setWindowTitle(structure.getName());

        refreshWallSwayCheckbox();
    }

    @Override
    protected void componentActivated() {
        super.componentActivated();
        refreshWallSwayCheckbox();
    }

    @Override
    public void structureChanged(StructureEvent e) {
        Structure structure = getSelectedStructure();
        if (structure == null) {
            setWindowTitle(null);
        } else {
            setWindowTitle(structure.getName());
        }
        refresh();
        refreshComboBoxes(false);
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        refresh();
        refreshComboBoxes(true);
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        refresh();
        refreshComboBoxes(true);
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {

    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {

    }

    @Override
    public void onWorkspaceSaveStarted() {

    }

    @Override
    public void onWorkspaceSaveFinished() {

    }

    @Override
    public void onWorkspaceLoadStarted() {

    }

    @Override
    public void onWorkspaceLoadFinished() {

    }

    @Override
    public void tunnelResultAdded(TunnelEvent e) {
        refreshComboBoxes(false);
    }

    @Override
    public void tunnelResultRemoved(TunnelEvent e) {
        refreshComboBoxes(false);
    }

    @Override
    public void tunnelRemoved(TunnelEvent e) {
        refreshComboBoxes(false);
    }

    @Override
    public void activeTunnelsChanged(TunnelEvent e) {
        refreshComboBoxes(false);
    }

    @Override
    public void activeTunnelSetsChanged() {
        refreshComboBoxes(false);
    }

    @Override
    public void refreshTunnelResultEvent(TunnelEvent e) {
        refreshComboBoxes(false);
    }

    @Override
    public void selectionAdded(GlobalSelection selection) {
        refreshComboBoxes(false);
    }

    @Override
    public void selectionRemoved(GlobalSelection selection) {
        refreshComboBoxes(false);
    }

    @Override
    public void selectionPropertiesChanged(GlobalSelection selection) {

    }

    @Override
    public void activeNMACombinationsChanged(NMACombinationEvent e) {
        refreshComboBoxes(false);
    }

    @Override
    public void activeNMACombinationSetsChanged() {

    }

    @Override
    public void nmaBatchProcessingComplete() {

    }
}
