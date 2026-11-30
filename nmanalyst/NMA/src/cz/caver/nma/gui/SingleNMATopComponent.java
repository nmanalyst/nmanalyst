package cz.caver.nma.gui;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.structure.primary.Chain;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionListener;
import cz.caver.nma.NMACombinationDataset;
import cz.caver.nma.NMACombinationEvent;
import cz.caver.nma.NMACombinationListener;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataItem;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMADataset;
import cz.caver.nma.NMAEvent;
import cz.caver.nma.NMAListener;
import cz.caver.nma.SuggestRangeNotice;
import cz.caver.nma.SuggestionComputationManager;
import cz.caver.nma.SuggestionResult;
import cz.caver.nma.computation.SuggestionSettings;
import cz.caver.nma.computation.SuggestionSettingsManager;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.nma.renderer.NMAActiveChainListener;
import cz.caver.renderer.RenderManager;
import cz.caver.visualization.IDataType;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import org.jfree.data.Range;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.WorkspaceStateListener;
import java.util.List;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.util.Lookup;
import org.openide.util.NbBundle;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;
import cz.visitlab.structure.controller.IStructureActivityListener;
import java.awt.Frame;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import net.tascalate.concurrent.Promise;
import net.tascalate.concurrent.Promises;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.awt.StatusDisplayer;
import org.openide.util.Cancellable;

/**
 * The normal mode analysis example top component.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@TopComponent.Description(preferredID = SingleNMATopComponent.UNIQUE_NAME, iconBase = "resources/logo-NMA.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "controller", openAtStartup = false, position = 10)
@ActionID(category = "Window", id = "#PACKAGE_SingleNMATopComponent" + "." + SingleNMATopComponent.UNIQUE_NAME)
@ActionReferences({
    @ActionReference(path = "Menu/NMA", position = 4, separatorAfter = 6),
    @ActionReference(path = "Toolbars/Computation", position = 6)})
@TopComponent.OpenActionRegistration(displayName = "#CTL_SingleNMATopComponent", preferredID = SingleNMATopComponent.UNIQUE_NAME)
@NbBundle.Messages({
    "CTL_SingleNMATopComponent=Single Normal Mode Analysis",
    "HINT_SingleNMATopComponent=Single Normal Mode Analysis",
    "PACKAGE_SingleNMATopComponent=cz.caver.nma.gui"
})
//public final class SingleNMATopComponent extends AbstractTopComponent<NMAController> {
public class SingleNMATopComponent extends TopComponent implements NMAListener, NMACombinationListener, StructureListener, IStructureActivityListener, StructureModificationListener,
        WorkspaceStateListener, TunnelListener, SelectionListener, NMAActiveChainListener {

    /**
     * The unique name under which this top component is registered in the
     * window manager.
     */
    public final static String UNIQUE_NAME = "SingleNMATopComponent";
    private final NMAController nmaController;
    private RenderManager renderManager;
    private final StructureController structureController;
    private final TunnelController tunnelController;
    private final WorkspaceController workspaceController;

    /**
     * The default model for tunnel combo box.
     */
    //protected final DefaultComboBoxModel<Tunnel> tunnelComboBoxModel = new DefaultComboBoxModel<>();
    /**
     * The default model for Chart combo box.
     */
    public final DefaultComboBoxModel<GenericProperty> chartComboBoxModel = new DefaultComboBoxModel<>();
    public final DefaultComboBoxModel<String> columnOrderComboBoxModel = new DefaultComboBoxModel<>();
    public final DefaultComboBoxModel<String> headerColorComboBoxModel = new DefaultComboBoxModel<>();

    private static final String ORDER_MODE_NUMBER = "Mode number";
    private static final String ORDER_AVG_OVERLAP = "Avg overlap";
    private static final String ORDER_ENHANCE = "Enhance";
    private static final String COLOR_DEFAULT = "Default";
    private static final String COLOR_AVG_OVERLAP = "Avg overlap";
    private static final String COLOR_ENHANCE = "Enhance";

    private String lastValidColumnOrder = null;
    private String lastValidHeaderColor = null;
    private boolean suppressComboHandlers = false;

    private static final Log LOG_NMA = new Log(SingleNMATopComponent.class);

    /** Suggest's bars count the percentages the computation reports: 100 units, never back, never past the end. */
    static final int SUGGEST_BAR_UNITS = 100;

    /** Starts a Suggest bar with its units, determinate. */
    static void startSuggestBar(ProgressHandle handle) {
        handle.start(SUGGEST_BAR_UNITS);
    }

    /**
     * The listener that moves a Suggest bar: the structure's reports of that kind, each as its running maximum within
     * the units (the computation's percentages are not monotonic), given to the bar through {@code onScreen}.
     */
    static SuggestionComputationManager.ProgressListener suggestBarListener(ProgressHandle handle, Structure structure,
            SuggestionComputationManager.ComputationType kind, java.util.function.Consumer<Runnable> onScreen) {
        final int[] shown = {0};
        return (struct, type, percentage, message) -> {
            if (struct.equals(structure) && type == kind) {
                onScreen.accept(() -> {
                    shown[0] = Math.max(shown[0], Math.min(SUGGEST_BAR_UNITS, Math.max(0, percentage)));
                    handle.progress(message, shown[0]);
                });
            }
        };
    }

    // Add state tracking for button and UI feedback
    private boolean computationPending = false;

    protected HashMap<Structure, Integer> maxModeValueByStruct = new HashMap<>();

    public SingleNMATopComponent() {
        // The super constructors registers automatically this as a listener.
        // super(NMAController.class, Bundle.CTL_SingleNMATopComponent(), "", false);
        nmaController = Lookup.getDefault().lookup(NMAController.class);
        structureController = Lookup.getDefault().lookup(StructureController.class);
        tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        workspaceController = Lookup.getDefault().lookup(WorkspaceController.class);

        renderManager = Lookup.getDefault().lookup(RenderManager.class);

        // Initialize all components.
        initComponents();

        setName(Bundle.CTL_SingleNMATopComponent());
        setToolTipText(Bundle.HINT_SingleNMATopComponent());

        syncModeSpinnerModel();

        init();
        refresh();
    }

    private void init() {
        structureController.addStructureListener(this);
        structureController.addStructureActivityListener(this);
        structureController.addStructureModificationListener(this);
//        nmaController.addNMAEventListener(this);
        nmaController.registerListener(this);
        tunnelController.addTunnelEventListener(this);
        workspaceController.addWorkspaceStateListener(this);

        // Seed the controller from the widget defaults, EXCEPT when a workspace
        // restore is already outstanding. This TopComponent is PERSISTENCE_ALWAYS
        // with openAtStartup=false, so it can be constructed after
        // updateChartSettings has run; pushing the default 20 in at that point
        // silently discarded the restored mode range and every TunnelChartResult
        // built afterwards carried the wrong modeRange.
        if (!nmaController.hasAnyPendingRestoredModeRange()) {
            nmaController.setModeSliderValue(this.getModeSliderValue());
        } else {
            LOG_NMA.info("Skipping the mode-range seed from widget defaults: a restored value"
                    + " is pending and will be applied once the slider maximum is known.");
        }
        nmaController.setAmplitude2SliderValue(this.getAmplitudeSlider2Value());

        // Derive the min/max labels from the slider model. Set here rather than in
        // the form because the form owns the model and these must follow it: the
        // literals "-10.0" and "10.0" in Bundle.properties went stale the moment the
        // control was swapped in fcf516b98, and deriving them means that cannot
        // recur. The bundle keys are kept as the design-time placeholder only.
        syncAmplitudeRangeLabels();
        amplitudeLabel2.setText(String.format("%.2f", getAmplitudeSlider2Value()));

        renderManager.registerListener(this);

        GenericProperty selSphereOverlapProp = (GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_OVERLAP);
        nmaController.setSelGenericPropByStruct(nmaController.getSelectedStructure(), selSphereOverlapProp);

        initTextLabel(maxModeSlider1, "max");

        // Update the state in the NMA controller
        nmaController.setVectorFieldBooleanStructMap(getSelectedStructure(), false);

        refreshComboBoxes(false);

        columnOrderComboBoxModel.removeAllElements();
        columnOrderComboBoxModel.addElement(ORDER_MODE_NUMBER);
        columnOrderComboBoxModel.addElement(ORDER_AVG_OVERLAP);
        columnOrderComboBoxModel.addElement(ORDER_ENHANCE);
        columnOrderComboBoxModel.setSelectedItem(ORDER_MODE_NUMBER);
        columnOrderComboBox.setRenderer(new ModeOptionRenderer(this::shownRankingRange, this::isOptionAvailable));
        remeasureListOnOpen(columnOrderComboBox);
        lastValidColumnOrder = ORDER_MODE_NUMBER;

        headerColorComboBoxModel.removeAllElements();
        headerColorComboBoxModel.addElement(COLOR_DEFAULT);
        headerColorComboBoxModel.addElement(COLOR_AVG_OVERLAP);
        headerColorComboBoxModel.addElement(COLOR_ENHANCE);
        headerColorComboBoxModel.setSelectedItem(COLOR_DEFAULT);
        headerColorComboBox.setRenderer(new ModeOptionRenderer(this::shownRankingRange, this::isOptionAvailable));
        remeasureListOnOpen(headerColorComboBox);
        lastValidHeaderColor = COLOR_DEFAULT;

        nmaController.setSorting(false);
        nmaController.setSortingByAverageOverlap(false);
        nmaController.setHeaderColorMode(NMAController.HeaderColorMode.NONE);

        styleComputeButton();

        // GUI polish: apply all static tooltips from Bundle.properties in one place.
        installTooltips();
    }

    /**
     * Resolves a static tooltip string from {@code Bundle.properties} by component
     * name, i.e. the {@code SingleNMATopComponent.<name>.toolTipText} key.
     */
    private static String tip(String componentName) {
        return org.openide.util.NbBundle.getMessage(
                SingleNMATopComponent.class, "SingleNMATopComponent." + componentName + ".toolTipText");
    }

    // ==================== The texts that name the ranking's sphere range (apply 211) ====================

    /**
     * A Column order or Header color item as the combo shows it: "Avg overlap" names the range of the ranking it would
     * use, on one line in the closed box ("Avg overlap, spheres 38 to 55") and on two in the open list, "Avg overlap" and
     * "spheres 38 to 55" under it (apply 212); every other item, and "Avg overlap" with the whole tunnel, read as before.
     */
    public static String rankingItemText(String item, cz.caver.nma.computation.SphereRange range, boolean openList) {
        if (range == null || !(ORDER_AVG_OVERLAP.equals(item) || COLOR_AVG_OVERLAP.equals(item))) {
            return item;
        }
        return openList ? "<html>" + item + "<br>" + range.label() + "</html>" : item + ", " + range.label();
    }

    /**
     * The combo's open list measures its rows again each time it opens after the shown ranking's range changed (apply
     * 212). A list keeps its rows' heights until its model, renderer or font changes, and a range changes none of them,
     * so the two-line entry would be drawn in a one-line row: the combo is handed a new renderer, which makes the list
     * measure its rows again. With the whole tunnel throughout nothing is handed over, and the list is as before.
     */
    public static void remeasureListOnOpen(javax.swing.JComboBox<?> box) {
        box.addPopupMenuListener(new javax.swing.event.PopupMenuListener() {
            @Override
            public void popupMenuWillBecomeVisible(javax.swing.event.PopupMenuEvent e) {
                remeasureList(box);
            }

            @Override
            public void popupMenuWillBecomeInvisible(javax.swing.event.PopupMenuEvent e) {
            }

            @Override
            public void popupMenuCanceled(javax.swing.event.PopupMenuEvent e) {
            }
        });
    }

    /**
     * A new renderer for the combo when the shown ranking's range is not the one its list's rows were measured for: on
     * the screen thread (a change met on another thread is measured there), and never while the list shows, since a new
     * renderer closes an open list (it is measured when it next opens).
     */
    private static void remeasureList(javax.swing.JComboBox<?> box) {
        if (box == null || !(box.getRenderer() instanceof ModeOptionRenderer)) {
            return;
        }
        ModeOptionRenderer r = (ModeOptionRenderer) box.getRenderer();
        cz.caver.nma.computation.SphereRange now = r.range.get();
        if (java.util.Objects.equals(now, r.measuredFor)) {
            return;
        }
        if (!javax.swing.SwingUtilities.isEventDispatchThread()) {
            javax.swing.SwingUtilities.invokeLater(() -> remeasureList(box));
            return;
        }
        if (box.isPopupVisible()) {
            return;
        }
        box.setRenderer(new ModeOptionRenderer(r.range, r.usable, now));
    }

    /** The Column order (order true) or Header color tooltip: the Bundle's text, or its range variant. */
    public static String rankingTooltip(boolean order, cz.caver.nma.computation.SphereRange range) {
        String key = order ? "columnOrderComboBox" : "headerColorComboBox";
        return range == null ? tip(key) : org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class,
                "SingleNMATopComponent." + key + ".toolTipText.range", range.label());
    }

    /** The Computed for label: the shown chart's tunnel, and on a second line the range its order was taken over. */
    public static String computedForText(String tunnelName, cz.caver.nma.computation.SphereRange range) {
        if (tunnelName == null || tunnelName.trim().isEmpty()) {
            return "<html><font color='#707070'>Computed for:</font> \u2014</html>";
        }
        String safe = tunnelName
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
        return "<html><font color='#707070'>Computed for:</font> <b>" + safe + "</b>"
                + (range == null ? "" : "<br><font color='#707070'>ranked over</font> " + range.label()) + "</html>";
    }

    /**
     * Whether the chart on screen shows the Suggest ranking: its columns ordered by it (Column order "Avg overlap") or
     * their headers coloured by it (Header color "Avg overlap"); only then does the Computed for label name its range.
     */
    public static boolean rankingInUse(boolean sorting, boolean sortingByAverageOverlap, NMAController.HeaderColorMode colour) {
        return (sorting && sortingByAverageOverlap) || colour == NMAController.HeaderColorMode.AVG_OVERLAP;
    }

    /** The beyond-range notice about the ranking on screen: it names that ranking's own range, whatever its age. */
    public static String suggestNoticeText(SuggestRangeNotice notice, cz.caver.nma.SuggestionResult shown) {
        return notice.text(shown == null ? null : shown.getSphereRange());
    }

    /** The status line after a Suggest: its tier, the range of its own ranking, and the beyond-range notice. */
    public static String suggestStatusText(String structureName, String tierInfo, cz.caver.nma.computation.SphereRange range,
            String rangeNotice) {
        return "Composition suggestions completed for " + structureName + tierInfo
                + (range == null ? "" : " over " + range.label())
                + (rangeNotice == null || rangeNotice.isEmpty() ? "" : ". " + rangeNotice);
    }

    /** The range of the ranking the chart on screen uses, or null (the whole tunnel, or none). */
    private cz.caver.nma.computation.SphereRange shownRankingRange() {
        Structure structure = nmaController == null ? null : getSelectedStructure();
        return structure == null ? null : nmaController.getRankingRangeForShownSnmvChart(structure);
    }

    /**
     * The texts that name the shown ranking's range: the Computed for label, the two combos' tooltips, and their open
     * lists' rows, measured again when the range changed (apply 212).
     */
    private void refreshRankingTexts() {
        if (computedForLabel != null) {
            updateComputedForLabel();
        }
        remeasureList(columnOrderComboBox);
        remeasureList(headerColorComboBox);
        cz.caver.nma.computation.SphereRange range = shownRankingRange();
        if (columnOrderComboBox != null) {
            columnOrderComboBox.setToolTipText(rankingTooltip(true, range));
        }
        if (headerColorComboBox != null) {
            headerColorComboBox.setToolTipText(rankingTooltip(false, range));
        }
    }

    /**
     * Installs the static tooltips that are not already wired through the form, reading
     * each string from {@code Bundle.properties} so all fixed tooltip text lives in one
     * place. The six tooltips already bound in the form (amplitudeSlider2, amplitudeLabel2,
     * nmaSlider2, spheresButton, jLabel3, selectTunnelResJButton) keep that wiring; only
     * their bundle values were corrected. There are no state-dependent tooltips here.
     */
    private void installTooltips() {
        // Tunnel-analysis controls + readouts.
        tunnelAmplitudeLabel.setToolTipText(tip("tunnelAmplitudeLabel"));
        tunnelModeLabel.setToolTipText(tip("tunnelModeLabel"));
        computedForLabel.setToolTipText(tip("computedForLabel"));
        // Mode-analysis suggestions.
        computeSuggestButton.setToolTipText(tip("computeSuggestButton"));
        computeSuggestEnhanceButton.setToolTipText(tip("computeSuggestEnhanceButton"));
        // Chart display options.
        tunnelPropertySinglePanel.setToolTipText(tip("tunnelPropertySinglePanel"));
        chartComboBox.setToolTipText(tip("chartComboBox"));
        columnOrderLabel.setToolTipText(tip("columnOrderLabel"));
        columnOrderComboBox.setToolTipText(tip("columnOrderComboBox"));
        headerColorLabel.setToolTipText(tip("headerColorLabel"));
        headerColorComboBox.setToolTipText(tip("headerColorComboBox"));
        // Section sub-headers.
        displayHeaderLabel.setToolTipText(tip("displayHeaderLabel"));
        analysisHeaderLabel.setToolTipText(tip("analysisHeaderLabel"));
    }

    @Override
    public void componentClosed() {
        // Unregister listener
        NMAController controller = Lookup.getDefault().lookup(NMAController.class);
        if (controller != null) {
            controller.removeListener(this);
        }
        super.componentClosed();
    }

    /**
     * Re-evaluates the panel's state on open.
     * <p>
     * {@link #activeStructuresAdded(java.util.List)} returns early when this
     * component is closed, so a structure activated while the SNMV was shut
     * never ran {@code setMaxModeValueToSliderAndLabel}, {@code refresh()} or
     * {@code refreshComboBoxes(...)} for it. Nothing re-ran them on open, so
     * the mode slider stayed disabled and stuck at the form default maximum of
     * 99 until the structure was deactivated and reactivated — which fires the
     * callback again, this time with the component open. That workaround was
     * the only way to get the slider back.
     * <p>
     * The existing {@code NMAController.refreshSnmvEnablementAfterLoad} hook
     * does NOT cover this: it fires on workspace-load completion rather than on
     * open, and it calls only {@code refreshComboBoxes(false)}, so it would
     * leave the slider maximum unraised. Rather than add a parallel mechanism,
     * this runs exactly the same three calls the missed callback would have.
     */
    @Override
    protected void componentOpened() {
        super.componentOpened();
        Structure structure = nmaController == null
                ? null : nmaController.getSelectedStructure();
        if (structure != null) {
            setMaxModeValueToSliderAndLabel(structure);
        }
        refresh();
        refreshComboBoxes(true);
        LOG_NMA.debug("SNMV componentOpened: enablement and mode-slider maximum"
                + " re-evaluated for "
                + (structure == null ? "<no structure>" : structure.getName()));
    }

    @Override
    protected void componentActivated() {
        super.componentActivated();
        refreshWallSwayCheckbox();
    }

    private void initTextLabel(JLabel label, String jLabelStringValue) {
        label.setText(jLabelStringValue);
    }

    public int getModeSliderValue() {
        return ((int) this.nmaSlider2.getValue() + 1);
    }

    /**
     * Returns the chart/trajectory amplitude currently set in the UI.
     * <p>
     * The control behind this was an integer JSlider bounded -10..10 until it was
     * replaced by a JSpinner on SpinnerNumberModel(5.0, -30.0, 30.0, 0.01). The
     * integer slider could not express the amplitudes the RMSD calibration needs
     * (A = target / K gives values such as 10.685, 14.246 and 17.808, all either
     * fractional or outside the old bounds).
     * <p>
     * The method NAME is deliberately unchanged so the call sites, and the
     * workspace field StorableNMAChart.amplitudeSlider, do not have to move.
     */
    public float getAmplitudeSlider2Value() {
        return (float) (this.amplitudeSlider2.getValue() / AMPLITUDE_UNITS_PER_STEP);
    }

    /**
     * Backing-integer steps per displayed amplitude unit.
     * <p>
     * The slider model is an integer one, so a fractional displayed amplitude has
     * to come from a scale factor. HALF UNITS: backing range -20..20 maps to a
     * displayed -10.0..10.0, and the backing default 10 maps to 5.0. Two is the
     * smallest factor that expresses 2.5, which the stability check needs when it
     * compares the SNMV at 2.5 against 5.0, and which the old integer slider could
     * not express at all.
     * <p>
     * Precision beyond half units belongs on the CNMV conformer spinner, not here:
     * this control is the coarse, swept SCREENING amplitude.
     */
    private static final double AMPLITUDE_UNITS_PER_STEP = 2.0d;

    /**
     * Suppresses {@link #amplitudeSlider2StateChanged} while the slider is
     * written programmatically. See setAmplitudeSlider2Value.
     */
    private boolean suppressAmplitudeSliderEvents = false;

    /**
     * Writes a screening amplitude into the slider, for workspace restore.
     * <p>
     * WHY THIS EXISTS. updateChartSettings restores the saved amplitude into the
     * controller field but nothing used to push it into the widget, so after a
     * reload the control and the controller disagreed and the first touch of the
     * control silently overwrote the restored value with the widget default.
     * <p>
     * The bounds are read from the slider's own model rather than repeated as
     * constants, so they cannot drift from the .form definition.
     *
     * @param value the restored amplitude, in DISPLAYED units
     */
    public void setAmplitudeSlider2Value(float value) {
        if (amplitudeSlider2 == null) {
            return;
        }
        double min = amplitudeSlider2.getMinimum() / AMPLITUDE_UNITS_PER_STEP;
        double max = amplitudeSlider2.getMaximum() / AMPLITUDE_UNITS_PER_STEP;

        double clamped = value;
        if (clamped < min || clamped > max) {
            clamped = Math.max(min, Math.min(max, clamped));
            LOG_NMA.warn("Restored screening amplitude " + value + " is outside the slider range ["
                    + min + ", " + max + "]; clamped to " + clamped
                    + ". Chart values computed before the clamp are not reproducible"
                    + " from this workspace at the stored amplitude.");
        }

        // Snap to the nearest half unit, which is all the slider can represent.
        int backing = (int) Math.round(clamped * AMPLITUDE_UNITS_PER_STEP);
        double snapped = backing / AMPLITUDE_UNITS_PER_STEP;
        if (Math.abs(snapped - clamped) > 1e-9) {
            LOG_NMA.warn("Restored screening amplitude " + clamped + " is not a half unit;"
                    + " snapped to " + snapped + ". This workspace was saved by the"
                    + " 0.01-step spinner build (fcf516b98); its chart values were computed"
                    + " at the stored value, not the snapped one.");
        }

        suppressAmplitudeSliderEvents = true;
        try {
            amplitudeSlider2.setValue(backing);
            amplitudeLabel2.setText(String.format("%.2f", (float) snapped));
        } finally {
            suppressAmplitudeSliderEvents = false;
        }

        // Keep the controller consistent with what the widget now shows. Only
        // matters when clamping or snapping changed the value, but leaving them to
        // diverge is exactly the bug this method fixes.
        nmaController.setAmplitude2SliderValue((float) snapped);
    }

    /**
     * Suppresses {@link #nmaSlider2StateChanged} while the mode-range slider is
     * written programmatically. See {@link #setModeSliderValue}.
     */
    private boolean suppressModeSliderEvents = false;

    /**
     * Writes a mode range into the slider, for workspace restore.
     * <p>
     * WHY THIS EXISTS. The same defect the amplitude had: updateChartSettings
     * restored StorableNMAChart.nmaSlider into the controller field and nothing
     * pushed it into the widget, so a workspace saved at mode range 183 reopened
     * showing 20 — the form default 19, displayed +1.
     * <p>
     * The bounds come from the slider's own model rather than repeated constants,
     * so they cannot drift from the .form definition. A value above the model
     * maximum is CLAMPED AND LOGGED rather than silently truncated, which is what
     * a bare JSlider.setValue would do: the per-structure maximum is installed
     * later by setMaxModeValueToSliderAndLabel, so a too-early write would land on
     * the form default of 99 with no trace.
     *
     * @param value the restored mode range, as the UI displays it (1-based)
     */
    public void setModeSliderValue(int value) {
        if (nmaSlider2 == null) {
            return;
        }
        // getModeSliderValue() returns the backing value + 1, so the displayed
        // bounds are the model bounds + 1. Mode numbers are 1-based in the UI.
        int min = nmaSlider2.getMinimum() + 1;
        int max = nmaSlider2.getMaximum() + 1;

        int clamped = value;
        if (clamped < min || clamped > max) {
            clamped = Math.max(min, Math.min(max, clamped));
            LOG_NMA.warn("Restored mode range " + value + " is outside the slider range ["
                    + min + ", " + max + "]; clamped to " + clamped
                    + ". If this fired during workspace load the per-structure maximum had not"
                    + " been installed yet and the chart key will carry the clamped value.");
        }

        suppressModeSliderEvents = true;
        try {
            nmaSlider2.setValue(clamped - 1);
            setModeSpinnerDisplay(clamped);
        } finally {
            suppressModeSliderEvents = false;
        }

        // Keep the controller consistent with what the widget now shows. Only
        // matters when clamping changed the value, but leaving them to diverge is
        // exactly the bug this method fixes.
        nmaController.setModeSliderValue(clamped);
    }

    /**
     * Applies a restored mode range ONLY if the slider model can represent it
     * exactly, so a best-effort attempt made before the per-structure maximum is
     * installed cannot destroy the restore by clamping.
     *
     * @param value the restored mode range, as the UI displays it
     * @return true if the slider now holds exactly {@code value}; false if the
     * current model cannot represent it and nothing was changed
     */
    public boolean tryRestoreModeSliderValue(int value) {
        if (nmaSlider2 == null) {
            return false;
        }
        int min = nmaSlider2.getMinimum() + 1;
        int max = nmaSlider2.getMaximum() + 1;
        if (value < min || value > max) {
            // Deliberately silent: this is a probe, not a failure. The caller logs
            // the deferral, and setModeSliderValue keeps the WARN for the case where
            // the maximum IS final and the value genuinely does not fit.
            return false;
        }
        setModeSliderValue(value);
        return true;
    }

    /**
     * Applies any mode range still outstanding from a workspace restore, now that
     * the per-structure maximum is known.
     * <p>
     * Called from {@link #setMaxModeValueToSliderAndLabel} because that is the
     * moment the model maximum stops being the form default 99. Consuming the
     * value means a later user edit is never overwritten. A clamp HERE is real and
     * warns, because the maximum is now the structure's own mode count: it means
     * the workspace was saved on a structure with more modes than this one has.
     * <p>
     * Scoped to {@code structure}: the pending map is keyed by structure precisely
     * so a value left over from another workspace cannot land here.
     *
     * @param structure the structure whose maximum has just been installed
     */
    private void applyPendingModeRangeRestore(Structure structure) {
        Integer pending = nmaController.consumePendingRestoredModeRange(structure);
        if (pending != null) {
            LOG_NMA.info("Applying restored mode range " + pending
                    + " to the SNMV slider now that its maximum is " + nmaSlider2.getMaximum());
            setModeSliderValue(pending);
        }
    }

    /**
     * Sets the min and max labels flanking the amplitude slider FROM THE SLIDER
     * MODEL, so they cannot go stale the way the hard-coded "-10.0" and "10.0"
     * literals did when the control was swapped in fcf516b98.
     */
    private void syncAmplitudeRangeLabels() {
        jLabel1.setText(String.format("%.1f", amplitudeSlider2.getMinimum() / AMPLITUDE_UNITS_PER_STEP));
        jLabel2.setText(String.format("%.1f", amplitudeSlider2.getMaximum() / AMPLITUDE_UNITS_PER_STEP));
        // The mode-range MINIMUM comes from the slider model too, for the same
        // reason. It is +1 because mode numbers are 1-based in the UI, matching
        // getModeSliderValue(). The MAXIMUM is not set here: it is per-structure
        // data, written by the maxModeValueByStruct path in refresh().
        jLabel3.setText(String.format("%d", nmaSlider2.getMinimum() + 1));
    }

    private void handleSuggestionError(Throwable throwable, Structure structure, String type) {
        // ============ NEW: Check if this was a cancellation ============
        if (throwable instanceof java.util.concurrent.CancellationException
                || (throwable.getCause() != null
                && throwable.getCause() instanceof java.util.concurrent.CancellationException)) {
            // Graceful cancellation - just log, no dialog
            LOG_NMA.info(type + " suggestion was cancelled for " + structure.getName());
            StatusDisplayer.getDefault().setStatusText(
                    type.substring(0, 1).toUpperCase() + type.substring(1)
                    + " suggestion cancelled for " + structure.getName());
            return;
        }

        // a refused sphere range: its message on the status line, no dialog (apply 211); the controller that refused it
        // has logged it, once (apply 212)
        cz.caver.nma.computation.SphereRangeRefusedException refused
                = cz.caver.nma.computation.SphereRangeRefusedException.in(throwable);
        if (refused != null) {
            StatusDisplayer.getDefault().setStatusText(refused.getMessage());
            return;
        }

        // Check for workspace transition message
        String message = throwable.getMessage();
        if (message != null && message.contains("workspace")) {
            LOG_NMA.info(type + " suggestion interrupted by workspace transition for " + structure.getName());
            StatusDisplayer.getDefault().setStatusText(
                    type.substring(0, 1).toUpperCase() + type.substring(1)
                    + " suggestion interrupted by workspace change");
            return;
        }

        // Actual error - show dialog
        LOG_NMA.error("Error in " + type + " suggestion for " + structure.getName(), throwable);
        JOptionPane.showMessageDialog(this,
                "Error computing " + type + " suggestions: " + throwable.getMessage(),
                "Computation Error", JOptionPane.ERROR_MESSAGE);
    }

    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        singleNMAPanel2 = new cz.caver.nma.gui.SingleNMAPanel();
        nmaTunnelPanel = new javax.swing.JPanel();
        amplitudeSlider2 = new javax.swing.JSlider();
        amplitudeLabel2 = new javax.swing.JLabel();
        nmaSlider2 = new javax.swing.JSlider();
        modeRangeSpinner = new javax.swing.JSpinner();
        spheresButton = new javax.swing.JButton();
        tunnelAmplitudeLabel = new javax.swing.JLabel();
        tunnelModeLabel = new javax.swing.JLabel();
        jLabel1 = new javax.swing.JLabel();
        jLabel2 = new javax.swing.JLabel();
        jLabel3 = new javax.swing.JLabel();
        maxModeSlider1 = new javax.swing.JLabel();
        selectTunnelResJButton = new javax.swing.JButton();
        computedForLabel = new javax.swing.JLabel();
        nmaSingleChartPanel = new javax.swing.JPanel();
        computeSuggestButton = new javax.swing.JButton();
        computeSuggestEnhanceButton = new javax.swing.JButton();
        tunnelPropertySinglePanel = new javax.swing.JLabel();
        chartComboBox = new javax.swing.JComboBox<>();
        includeRigidWallMotionCheckBox = new javax.swing.JCheckBox();
        columnOrderLabel = new javax.swing.JLabel();
        columnOrderComboBox = new javax.swing.JComboBox<>();
        headerColorLabel = new javax.swing.JLabel();
        headerColorComboBox = new javax.swing.JComboBox<>();
        displayHeaderLabel = new javax.swing.JLabel();
        analysisHeaderLabel = new javax.swing.JLabel();

        setMinimumSize(new java.awt.Dimension(900, 200));

        javax.swing.GroupLayout singleNMAPanel2Layout = new javax.swing.GroupLayout(singleNMAPanel2);
        singleNMAPanel2.setLayout(singleNMAPanel2Layout);
        singleNMAPanel2Layout.setHorizontalGroup(
            singleNMAPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 0, Short.MAX_VALUE)
        );
        singleNMAPanel2Layout.setVerticalGroup(
            singleNMAPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 342, Short.MAX_VALUE)
        );

        nmaTunnelPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.nmaTunnelPanel.border.title"))); // NOI18N

        amplitudeSlider2.setMaximum(50);
        amplitudeSlider2.setMinimum(-50);
        amplitudeSlider2.setToolTipText(org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.amplitudeSlider2.toolTipText")); // NOI18N
        amplitudeSlider2.setValue(10);
        amplitudeSlider2.setName("Modes"); // NOI18N
        amplitudeSlider2.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                amplitudeSlider2StateChanged(evt);
            }
        });

        amplitudeLabel2.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(amplitudeLabel2, org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.amplitudeLabel2.text")); // NOI18N
        amplitudeLabel2.setToolTipText(org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.amplitudeLabel2.toolTipText")); // NOI18N

        nmaSlider2.setMaximum(99);
        nmaSlider2.setMinimum(6);
        nmaSlider2.setToolTipText(org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.nmaSlider2.toolTipText")); // NOI18N
        nmaSlider2.setValue(19);
        nmaSlider2.setName("Modes"); // NOI18N
        nmaSlider2.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                nmaSlider2StateChanged(evt);
            }
        });

        modeRangeSpinner.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        modeRangeSpinner.setToolTipText(org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.modeRangeSpinner.toolTipText")); // NOI18N
        modeRangeSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                modeRangeSpinnerStateChanged(evt);
            }
        });

        spheresButton.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(spheresButton, org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.spheresButton.text")); // NOI18N
        spheresButton.setToolTipText(org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.spheresButton.toolTipText")); // NOI18N
        spheresButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                spheresButtonActionPerformed(evt);
            }
        });

        tunnelAmplitudeLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(tunnelAmplitudeLabel, org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.tunnelAmplitudeLabel.text")); // NOI18N

        tunnelModeLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(tunnelModeLabel, org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.tunnelModeLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel1, org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.jLabel1.text")); // NOI18N

        jLabel2.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
        org.openide.awt.Mnemonics.setLocalizedText(jLabel2, org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.jLabel2.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel3, org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.jLabel3.text")); // NOI18N
        jLabel3.setToolTipText(org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.jLabel3.toolTipText")); // NOI18N

        maxModeSlider1.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
        org.openide.awt.Mnemonics.setLocalizedText(maxModeSlider1, org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.maxModeSlider1.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(selectTunnelResJButton, org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.selectTunnelResJButton.text")); // NOI18N
        selectTunnelResJButton.setToolTipText(org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.selectTunnelResJButton.toolTipText")); // NOI18N
        selectTunnelResJButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                selectTunnelResJButtonActionPerformed(evt);
            }
        });

        computedForLabel.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        org.openide.awt.Mnemonics.setLocalizedText(computedForLabel, org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.computedForLabel.text")); // NOI18N

        javax.swing.GroupLayout nmaTunnelPanelLayout = new javax.swing.GroupLayout(nmaTunnelPanel);
        nmaTunnelPanel.setLayout(nmaTunnelPanelLayout);
        nmaTunnelPanelLayout.setHorizontalGroup(
            nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                .addGap(10, 10, 10)
                .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                        .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                                .addComponent(tunnelAmplitudeLabel)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(amplitudeLabel2))
                            .addComponent(amplitudeSlider2, 60, 180, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                    .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                        .addComponent(jLabel1, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addComponent(jLabel2, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 12, Short.MAX_VALUE)))
                .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                        .addComponent(tunnelModeLabel)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(modeRangeSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 64, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(nmaSlider2, 60, 180, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                        .addComponent(jLabel3, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addComponent(maxModeSlider1, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 12, Short.MAX_VALUE)
                .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(spheresButton, javax.swing.GroupLayout.PREFERRED_SIZE, 200, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(computedForLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 200, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(selectTunnelResJButton, javax.swing.GroupLayout.PREFERRED_SIZE, 200, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(40, 40, 40))
        );
        nmaTunnelPanelLayout.setVerticalGroup(
            nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                .addGap(6, 6, 6)
                .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                        .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(tunnelAmplitudeLabel)
                            .addComponent(amplitudeLabel2)
                            .addComponent(tunnelModeLabel)
                            .addComponent(modeRangeSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(2, 2, 2)
                        .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jLabel1)
                            .addComponent(jLabel2)
                            .addComponent(jLabel3)
                            .addComponent(maxModeSlider1))
                        .addGap(1, 1, 1)
                        .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(amplitudeSlider2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(nmaSlider2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                    .addGroup(javax.swing.GroupLayout.Alignment.LEADING, nmaTunnelPanelLayout.createSequentialGroup()
                        .addComponent(spheresButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(computedForLabel)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(selectTunnelResJButton)))
                .addGap(8, 8, 8))
        );

        nmaSingleChartPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.nmaSingleChartPanel.border.title"))); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(computeSuggestButton, org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.computeSuggestButton.text")); // NOI18N
        computeSuggestButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                computeSuggestButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(computeSuggestEnhanceButton, org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.computeSuggestEnhanceButton.text")); // NOI18N
        computeSuggestEnhanceButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                computeSuggestEnhanceButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(tunnelPropertySinglePanel, org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.tunnelPropertySinglePanel.text")); // NOI18N

        chartComboBox.setModel(chartComboBoxModel);
        chartComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                chartComboBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(includeRigidWallMotionCheckBox, org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.includeRigidWallMotionCheckBox.text")); // NOI18N
        includeRigidWallMotionCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                includeRigidWallMotionCheckBoxActionPerformed(evt);
            }
        });

        columnOrderLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(columnOrderLabel, org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.columnOrderLabel.text")); // NOI18N

        columnOrderComboBox.setModel(columnOrderComboBoxModel);
        columnOrderComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                columnOrderComboBoxActionPerformed(evt);
            }
        });

        headerColorLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(headerColorLabel, org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.headerColorLabel.text")); // NOI18N

        headerColorComboBox.setModel(headerColorComboBoxModel);
        headerColorComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                headerColorComboBoxActionPerformed(evt);
            }
        });

        displayHeaderLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(displayHeaderLabel, org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.displayHeaderLabel.text")); // NOI18N

        analysisHeaderLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(analysisHeaderLabel, org.openide.util.NbBundle.getMessage(SingleNMATopComponent.class, "SingleNMATopComponent.analysisHeaderLabel.text")); // NOI18N

        javax.swing.GroupLayout nmaSingleChartPanelLayout = new javax.swing.GroupLayout(nmaSingleChartPanel);
        nmaSingleChartPanel.setLayout(nmaSingleChartPanelLayout);
        nmaSingleChartPanelLayout.setHorizontalGroup(
            nmaSingleChartPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaSingleChartPanelLayout.createSequentialGroup()
                .addGap(10, 10, 10)
                .addGroup(nmaSingleChartPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(analysisHeaderLabel)
                    .addGroup(nmaSingleChartPanelLayout.createSequentialGroup()
                        .addComponent(computeSuggestButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(computeSuggestEnhanceButton)))
                .addGap(0, 12, Short.MAX_VALUE)
                .addGroup(nmaSingleChartPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(displayHeaderLabel)
                    .addGroup(nmaSingleChartPanelLayout.createSequentialGroup()
                        .addComponent(tunnelPropertySinglePanel)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(chartComboBox, 70, 129, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(includeRigidWallMotionCheckBox))
                .addGap(0, 12, Short.MAX_VALUE)
                .addGroup(nmaSingleChartPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(columnOrderLabel)
                    .addComponent(columnOrderComboBox, 70, 129, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(0, 12, Short.MAX_VALUE)
                .addGroup(nmaSingleChartPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(headerColorLabel)
                    .addComponent(headerColorComboBox, 70, 129, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(10, 10, 10))
        );
        nmaSingleChartPanelLayout.setVerticalGroup(
            nmaSingleChartPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaSingleChartPanelLayout.createSequentialGroup()
                .addGap(12, 12, 12)
                .addGroup(nmaSingleChartPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(nmaSingleChartPanelLayout.createSequentialGroup()
                        .addComponent(analysisHeaderLabel)
                        .addGap(14, 14, 14)
                        .addGroup(nmaSingleChartPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(computeSuggestButton)
                            .addComponent(computeSuggestEnhanceButton)))
                    .addGroup(nmaSingleChartPanelLayout.createSequentialGroup()
                        .addComponent(displayHeaderLabel)
                        .addGap(14, 14, 14)
                        .addGroup(nmaSingleChartPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(tunnelPropertySinglePanel)
                            .addComponent(chartComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(includeRigidWallMotionCheckBox))
                    .addGroup(nmaSingleChartPanelLayout.createSequentialGroup()
                        .addComponent(columnOrderLabel)
                        .addGap(14, 14, 14)
                        .addComponent(columnOrderComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(nmaSingleChartPanelLayout.createSequentialGroup()
                        .addComponent(headerColorLabel)
                        .addGap(14, 14, 14)
                        .addComponent(headerColorComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGap(5, 5, 5)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(singleNMAPanel2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(nmaTunnelPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(nmaSingleChartPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
                .addGap(5, 5, 5))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(nmaTunnelPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(nmaSingleChartPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(singleNMAPanel2, javax.swing.GroupLayout.DEFAULT_SIZE, 342, Short.MAX_VALUE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void computeSuggestButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_computeSuggestButtonActionPerformed
        Structure selectedStructure = getSelectedStructure();
        if (selectedStructure == null) {
            return;
        }

        // Check if computation is already running
        if (nmaController.getSuggestionManager().isComputationActive(selectedStructure)) {
            LOG_NMA.info("Suggestion computation already running for " + selectedStructure.getName());
            return;
        }

        // Get NMA result early (needed for validation before showing dialog)
        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(selectedStructure);
        if (!nmaResult.isPresent()) {
            JOptionPane.showMessageDialog(this,
                    "No NMA result available for structure: " + selectedStructure.getName(),
                    "Missing Data", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // Get active tunnel early (needed for validation)
        Tunnel activeTunnel = nmaController.getActiveTunnelByStruct(selectedStructure);
        if (activeTunnel == null) {
            JOptionPane.showMessageDialog(this,
                    "No active tunnel selected for structure: " + selectedStructure.getName(),
                    "Missing Data", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // ========== SHOW SETTINGS DIALOG ==========
        // Get previously used settings for this structure (or defaults)
        SuggestionSettings initialSettings = SuggestionSettingsManager.getInstance().getSettings(selectedStructure);

        // Show dialog
        Frame parentFrame = WindowManager.getDefault().getMainWindow();
        // the tunnel the Suggest ranks and its spheres, the numbers the chart gives its rows (apply 211)
        com.caversoft.tunnel.model.TunnelSnapshot reference = activeTunnel.getTunnelSnapshotById(
                nmaController.getActiveInitialTunnelSnapshotIdByTunnel(activeTunnel));
        int sphereCount = reference == null || reference.getSpheres() == null ? -1 : reference.getSpheres().size();
        SuggestionSettingsDialog dialog = new SuggestionSettingsDialog(parentFrame, initialSettings, activeTunnel.getName(), sphereCount);

        SuggestionSettings settings = dialog.showDialog();

        // Check if user cancelled
        if (settings == null) {
            LOG_NMA.debug("Suggestion settings dialog cancelled for " + selectedStructure.getName());
            return;
        }

        // Apply the staged window to the static the backend reconstruction reads.
        ModeTrajectory.setKabschNeighborSpan(settings.getNeighborSpan());

        // Store settings for next time
        SuggestionSettingsManager.getInstance().setSettings(selectedStructure, settings);

        LOG_NMA.info("Starting suggestion computation with settings: " + settings);

        // ========== PROCEED WITH COMPUTATION ==========
        // Try to start computation (handles debouncing)
        if (!nmaController.getSuggestionManager().tryStartComputation(
                selectedStructure, SuggestionComputationManager.ComputationType.COMPOSITION_SUGGESTION)) {
            return;
        }

        // Gather modeTrajectory object state
        nmaController.testModeExploration(selectedStructure, false);

        // Disable UI during computation
        setGUIEnabled(false, false);

        // Create progress handle
        final ProgressHandle progressHandle = ProgressHandleFactory.createHandle(
                "Computing composition suggestions for " + selectedStructure.getName()
                + (settings.getSphereRange() == null ? "" : " over " + settings.getSphereRange().label()),
                new Cancellable() {
            @Override
            public boolean cancel() {
                nmaController.cancelSuggestionComputation(selectedStructure,
                        SuggestionComputationManager.ComputationType.COMPOSITION_SUGGESTION);
                return true;
            }
        });
        startSuggestBar(progressHandle);

        // Create progress listener
        SuggestionComputationManager.ProgressListener progressListener = suggestBarListener(progressHandle,
                selectedStructure, SuggestionComputationManager.ComputationType.COMPOSITION_SUGGESTION,
                r -> WindowManager.getDefault().invokeWhenUIReady(r));

        nmaController.getSuggestionManager().addProgressListener(progressListener);

        // Execute computation WITH SETTINGS
        final long runStart = System.currentTimeMillis();
        nmaController.suggestCompositionChartTunnelSecure(
                nmaResult.get(),
                activeTunnel,
                settings // Pass the user-configured settings
        ).whenComplete((result, throwable) -> {
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                // Cleanup
                nmaController.getSuggestionManager().removeProgressListener(progressListener);
                progressHandle.finish();
                setGUIEnabled(true, false);

                if (throwable != null) {
                    handleSuggestionError(throwable, selectedStructure, "composition");
                } else {
                    // Refresh display
                    NMADataset dataset = nmaController.getDataset(NMADataType.NMA);
                    if (dataset != null) {
                        dataset.repaintJFreeChart();
                    }

                    // Get result for tier info
                    SuggestionResult suggestionResult = nmaController.getSuggestionResult(selectedStructure);
                    String tierInfo = "";
                    if (suggestionResult != null && suggestionResult.getComputationTier() != null) {
                        tierInfo = " [" + suggestionResult.getComputationTier().getDisplayName() + "]";
                    }

                    // The first ranked modes the chart does not display, if any: named in the
                    // status text and in the log, with the Mode range value that shows them.
                    // the notice speaks of the ranking on screen: its own range, whatever its age (S5, F1)
                    String rangeNotice = suggestNoticeText(suggestRangeNotice(suggestionResult, dataset), suggestionResult);
                    if (!rangeNotice.isEmpty()) {
                        LOG_NMA.info(rangeNotice);
                    }

                    // the range of this run's own ranking: an older one, still shown after a stop, names none (apply 211)
                    cz.caver.nma.computation.SphereRange ownRange = suggestionResult != null
                            && suggestionResult.getComputationTimestamp() >= runStart ? suggestionResult.getSphereRange() : null;
                    StatusDisplayer.getDefault().setStatusText(
                            suggestStatusText(selectedStructure.getName(), tierInfo, ownRange, rangeNotice));
                    refreshRankingTexts();
                }
            });
        });
    }//GEN-LAST:event_computeSuggestButtonActionPerformed

    /**
     * What a finished Suggest computation has to say about the chart's range:
     * which of its first modes, as many as the Combine Normal Mode chart takes
     * ({@link NMAController#CNMV_MAX_MODES}), lie beyond the range the Single
     * Mode Chart displays.
     *
     * <p>The displayed range is the largest mode number among the columns the
     * computed chart holds, whether its filter panel shows them or not; with no
     * chart computed it is the Mode range control's value, the range the next
     * chart would be computed with.</p>
     *
     * @param suggestionResult the result just computed, or null
     * @param dataset the computed Single Mode Chart, or null
     */
    private SuggestRangeNotice suggestRangeNotice(SuggestionResult suggestionResult, NMADataset dataset) {
        List<Integer> ranked = new ArrayList<>();
        if (suggestionResult != null && suggestionResult.getRankedModes() != null) {
            for (NMA mode : suggestionResult.getRankedModes().keySet()) {
                if (mode != null) {
                    ranked.add(mode.getNumber() + 1);
                }
            }
            // The map is ascending by |score|: the first place is its last entry.
            Collections.reverse(ranked);
        }
        // Every item the chart holds, not the visible ones only: a filter hides
        // columns of the chart without changing the range it was computed with.
        List<Integer> computed = new ArrayList<>();
        if (dataset != null) {
            for (NMADataItem item : dataset.getDataItems()) {
                if (item != null && item.getMode() != null) {
                    computed.add(item.getMode().getNumber() + 1);
                }
            }
        }
        return SuggestRangeNotice.ofChart(ranked, NMAController.CNMV_MAX_MODES, computed, getModeSliderValue());
    }

    private void computeSuggestEnhanceButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_computeSuggestEnhanceButtonActionPerformed
        Structure selectedStructure = getSelectedStructure();
        if (selectedStructure == null) {
            return;
        }

        // Check if computation is already running
        if (nmaController.getSuggestionManager().isComputationActive(selectedStructure)) {
            LOG_NMA.info("Enhancement computation already running for " + selectedStructure.getName());
            return;
        }

        // Try to start computation (handles debouncing)
        if (!nmaController.getSuggestionManager().tryStartComputation(
                selectedStructure, SuggestionComputationManager.ComputationType.ENHANCEMENT_SUGGESTION)) {
            return;
        }

        // Gather modeTrajectory object state
        nmaController.testModeExploration(selectedStructure, false);

        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(selectedStructure);
        if (!nmaResult.isPresent()) {
            JOptionPane.showMessageDialog(this,
                    "No NMA result available for structure: " + selectedStructure.getName(),
                    "Missing Data", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // Disable UI during computation
        setGUIEnabled(false, false);

        // Create progress handle
        final ProgressHandle progressHandle = ProgressHandleFactory.createHandle(
                "Computing enhancement suggestions for " + selectedStructure.getName(),
                new Cancellable() {
            @Override
            public boolean cancel() {
                nmaController.cancelSuggestionComputation(selectedStructure,
                        SuggestionComputationManager.ComputationType.ENHANCEMENT_SUGGESTION);
                return true;
            }
        }
        );
        startSuggestBar(progressHandle);

        // Create progress listener
        SuggestionComputationManager.ProgressListener progressListener = suggestBarListener(progressHandle,
                selectedStructure, SuggestionComputationManager.ComputationType.ENHANCEMENT_SUGGESTION,
                r -> WindowManager.getDefault().invokeWhenUIReady(r));

        nmaController.getSuggestionManager().addProgressListener(progressListener);

        // Prepare chains
        List<Chain> chains = new ArrayList<>(
                selectedStructure.getChains(
                        new HashSet<>(nmaController.getTempComputedForChainListByStruct(selectedStructure))
                )
        );

        // Execute computation
        nmaController.suggestEnhanceChartTunnelSecure(
                nmaResult.get(),
                chains,
                nmaController.getActiveTunnelByStruct(selectedStructure)
        ).whenComplete((result, throwable) -> {
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                // Cleanup
                nmaController.getSuggestionManager().removeProgressListener(progressListener);
                progressHandle.finish();
                setGUIEnabled(true, false);

                if (throwable != null) {
                    handleSuggestionError(throwable, selectedStructure, "enhancement");
                } else {
                    // Refresh display
                    nmaController.getDataset(NMADataType.NMA).repaintJFreeChart();
                    StatusDisplayer.getDefault().setStatusText(
                            "Enhancement suggestions completed for " + selectedStructure.getName());
                }
            });
        });
    }//GEN-LAST:event_computeSuggestEnhanceButtonActionPerformed

    private void sortByAverageOverlapCheckBox4ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_sortByAverageOverlapCheckBox4ActionPerformed
        //nmaController.setSortingByAverageOverlap(sortByAverageOverlapCheckBox4.isSelected());
    }//GEN-LAST:event_sortByAverageOverlapCheckBox4ActionPerformed

    private void colorByAverageOverlapCheckBox2ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_colorByAverageOverlapCheckBox2ActionPerformed
        //nmaController.setColoringByAverageOverlap(colorByAverageOverlapCheckBox2.isSelected());
    }//GEN-LAST:event_colorByAverageOverlapCheckBox2ActionPerformed

    private void columnOrderComboBoxActionPerformed(java.awt.event.ActionEvent evt) {
        if (suppressComboHandlers) {
            return;
        }
        Object sel = columnOrderComboBoxModel.getSelectedItem();
        if (sel == null) {
            return;
        }
        if (!isOptionAvailable(sel)) {
            // veto: restore previous valid choice without re-firing logic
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
        lastValidColumnOrder = sel.toString();

        if (ORDER_AVG_OVERLAP.equals(sel)) {
            nmaController.setSorting(true);
            nmaController.setSortingByAverageOverlap(true);
        } else if (ORDER_ENHANCE.equals(sel)) {
            nmaController.setSorting(true);
            nmaController.setSortingByAverageOverlap(false);
        } else {
            nmaController.setSorting(false);
            nmaController.setSortingByAverageOverlap(false);
        }
        // the Computed for label names the range only while the ranking orders the columns (S5, F2)
        refreshRankingTexts();
    }

    private void headerColorComboBoxActionPerformed(java.awt.event.ActionEvent evt) {
        if (suppressComboHandlers) {
            return;
        }
        Object sel = headerColorComboBoxModel.getSelectedItem();
        if (sel == null) {
            return;
        }
        if (!isOptionAvailable(sel)) {
            if (lastValidHeaderColor != null && !lastValidHeaderColor.equals(sel)) {
                final String restore = lastValidHeaderColor;
                SwingUtilities.invokeLater(() -> {
                    suppressComboHandlers = true;
                    try {
                        headerColorComboBoxModel.setSelectedItem(restore);
                    } finally {
                        suppressComboHandlers = false;
                    }
                });
            }
            return;
        }
        lastValidHeaderColor = sel.toString();

        if (COLOR_AVG_OVERLAP.equals(sel)) {
            nmaController.setHeaderColorMode(NMAController.HeaderColorMode.AVG_OVERLAP);
        } else if (COLOR_ENHANCE.equals(sel)) {
            nmaController.setHeaderColorMode(NMAController.HeaderColorMode.ENHANCE);
        } else {
            nmaController.setHeaderColorMode(NMAController.HeaderColorMode.NONE);
        }
        // the Computed for label names the range only while the ranking colours the headers (S5, F2)
        refreshRankingTexts();
    }

    private void chartComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_chartComboBoxActionPerformed
        if (chartComboBoxModel.getSelectedItem() != null) {
            GenericProperty pro = (GenericProperty) chartComboBoxModel.getSelectedItem();
            nmaController.setSelGenericPropByStruct(nmaController.getSelectedStructure(), pro);
        }

        //        testUpdateLegendandChart();
        if (nmaController.getDataset(NMADataType.NMA) != null) {
            nmaController.getDataset(NMADataType.NMA).repaintJFreeChart();
        }
        refreshWallSwayCheckbox();
    }//GEN-LAST:event_chartComboBoxActionPerformed

    private void includeRigidWallMotionCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_includeRigidWallMotionCheckBoxActionPerformed
        WallSwaySupport.applyToggle(nmaController, includeRigidWallMotionCheckBox.isSelected());
    }//GEN-LAST:event_includeRigidWallMotionCheckBoxActionPerformed

    /**
     * Re-evaluates the wall-sway checkbox enabled state, tooltip and tick from the
     * current property, dataset and shared flag. Called on property-combo change,
     * on activation and on refresh, and by the shared toggle completion so both
     * charts stay in sync. Public so the shared support can reach it across
     * components. Enabled only for SPHERE OVERLAP on a chart that carries totals.
     */
    public void refreshWallSwayCheckbox() {
        GenericProperty selected = (GenericProperty) chartComboBoxModel.getSelectedItem();
        WallSwaySupport.updateCheckbox(includeRigidWallMotionCheckBox, nmaController, selected, NMADataType.NMA);
    }

    /**
     * Nulls the SNMV plot's cached z-property, property id and range and zeroes
     * its last-update timestamp, so the next paint rescales deterministically
     * instead of waiting on the 500 ms timer. Called from the shared toggle
     * completion. No-op until the plot is a SingleNMAPlot.
     */
    public void resetSingleNMAPlotRenderingState() {
        if (singleNMAPanel2 != null && singleNMAPanel2.getChart() != null
                && singleNMAPanel2.getChart().getPlot() instanceof SingleNMAPlot) {
            ((SingleNMAPlot) singleNMAPanel2.getChart().getPlot()).resetRenderingState();
        }
    }

    private void spheresButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_spheresButtonActionPerformed
        // Disable button immediately to prevent spamming
        spheresButton.setEnabled(false);

        // Show loading indicator
        //progressLabel.setText("Preparing computation...");
        //progressLabel.setVisible(true);
        // Create reference to progress handle for proper cleanup in all cases
        final ProgressHandle[] progressHandleRef = new ProgressHandle[1];

        try {
            // Validate structure selection
            Structure selectedStructure = getSelectedStructure();
            if (selectedStructure == null) {
                throw new IllegalArgumentException("No structure selected");
            }

            // Defensive: the button is disabled while a workspace loads, but a
            // click can still land in the gap before enablement is re-evaluated.
            // Catch it here so the rejection downstream never reaches the user as
            // an IllegalStateException with a stack trace. Checked before the
            // tunnel resolution so nothing is bound during a load.
            if (nmaController.isWorkspaceLoadInProgress()) {
                LOG_NMA.info("Sphere chart computation skipped: workspace load in progress");
                JOptionPane.showMessageDialog(this,
                        "Please wait for the workspace to finish loading, then try again.",
                        "Workspace Loading", JOptionPane.WARNING_MESSAGE);
                setGUIEnabled(true, false);
                return;
            }

            // Resolve and bind the active tunnel BEFORE anything else reads it,
            // so testModeExploration below sees the binding too. On a workspace
            // load that carried no cached SNMV chart the binding is not
            // established yet; this recovers it from the tunnel TunnelController
            // already holds active for this structure, which is exactly what
            // manually re-selecting the tunnel used to do.
            Tunnel tunnel = nmaController.resolveActiveTunnelForStructure(selectedStructure);
            if (tunnel == null) {
                // Genuinely nothing to compute against. This is a normal user
                // state, not a failure, so report it the same way the sibling
                // suggestion handler does rather than as an error with a trace.
                LOG_NMA.info("Sphere chart computation skipped: no active tunnel for structure "
                        + selectedStructure.getName());
                JOptionPane.showMessageDialog(this,
                        "No active tunnel selected for structure: " + selectedStructure.getName(),
                        "Missing Data", JOptionPane.WARNING_MESSAGE);
                setGUIEnabled(true, false);
                return;
            }

            // Prepare parameters
            nmaController.testModeExploration(selectedStructure, false);
            nmaController.setBooleanIsSphereRadius(true);

            // Validation checks
            Optional<NMAResult> nmaResultOpt = nmaController.getLatestCompletedNMAResultByStructure(selectedStructure);
            if (!nmaResultOpt.isPresent()) {
                throw new IllegalArgumentException("No normal mode analysis result available.");
            }

            // Progress Handle Setup with status updates
            ProgressHandle progressHandle = ProgressHandleFactory.createHandle("Computing Sphere Chart",
                    () -> {
                        LOG_NMA.info("User cancelled sphere chart computation");
                        nmaController.cancelCurrentOperation();
                        // Clear pending flag on user cancellation
                        computationPending = false;
                        return true;
                    });
            progressHandleRef[0] = progressHandle;

            // Set parameters
            final boolean isWholeSet = nmaController.isIsWholeSet();
            final boolean isMassWeighted = nmaController.isIsMassWeighted();
            final boolean isRawModes = nmaController.isIsRawModes();
            final boolean isOnlyCalphas = nmaController.isIsOnlyCalphas();
            final boolean isNmVecNormalized = nmaController.isIsNmVecNormalized();

            // Set pending flag
            computationPending = true;

            // Call the enhanced computation method
            Promise<Void> computationPromise = nmaController.computeLocalSpheresChart(
                    nmaResultOpt.get(),
                    tunnel,
                    isWholeSet,
                    isMassWeighted,
                    isRawModes,
                    isOnlyCalphas,
                    isNmVecNormalized
            );

            if (computationPromise != null) {
                // Start progress only when computation actually begins
                progressHandle.start();
                //progressLabel.setText("Computing...");

                // Handle completion with improved UI feedback
                computationPromise.whenComplete((result, error) -> {
                    // Always clean up progress handle
                    if (progressHandleRef[0] != null) {
                        progressHandleRef[0].finish();
                    }

                    // Provide appropriate UI feedback based on result
                    // We don't directly re-enable the button in all cases - 
                    // we'll check task status with the controller
                    WindowManager.getDefault().invokeWhenUIReady(() -> {
                        // Clear pending flag
                        computationPending = false;

                        // Check if this is a null promise (request queued)
                        Promise<?> bottlenecksPromise = Promises.success(null);
                        if (computationPromise == bottlenecksPromise) {
                            //progressLabel.setText("Request queued...");

                            // Re-enable button after a short delay
                            Timer timer = new Timer(800, e -> {
                                //progressLabel.setVisible(false);
                                setGUIEnabled(true, false);
                                refresh();
                            });
                            timer.setRepeats(false);
                            timer.start();
                        } else if (error != null) {
                            // Error feedback
                            if (error instanceof CancellationException) {
                                //progressLabel.setText("Computation cancelled");
                            } else {
                                //progressLabel.setText("Computation error");
                                LOG_NMA.error("Error in sphere chart computation", error);
                            }

                            // Re-enable UI after showing error briefly
                            Timer timer = new Timer(1500, e -> {
                                //progressLabel.setVisible(false);
                                setGUIEnabled(true, false);
                                refresh();
                            });
                            timer.setRepeats(false);
                            timer.start();
                        } else {
                            // Success feedback
                            //progressLabel.setText("Computation complete");

                            // Brief success message, then re-enable UI
                            Timer timer = new Timer(800, e -> {
                                //progressLabel.setVisible(false);
                                setGUIEnabled(true, false);
                                refresh();
                            });
                            timer.setRepeats(false);
                            timer.start();
                        }
                    });
                });
            } else {
                // Computation was not started (debounced or queued)
                if (progressHandleRef[0] != null) {
                    progressHandleRef[0].finish();
                }

                // Provide queued/debounced feedback
                WindowManager.getDefault().invokeWhenUIReady(() -> {
                    //progressLabel.setText("Request queued...");

                    // Re-enable UI after brief feedback
                    Timer timer = new Timer(800, e -> {
                        //progressLabel.setVisible(false);
                        setGUIEnabled(true, false);
                    });
                    timer.setRepeats(false);
                    timer.start();
                });
            }
        } catch (IllegalArgumentException ex) {
            // Handle validation errors
            LOG_NMA.error("Setup error for sphere chart computation: " + ex.getMessage(), ex);
            if (progressHandleRef[0] != null) {
                progressHandleRef[0].finish();
            }

            // Clear pending flag
            computationPending = false;

            // Show error
            JOptionPane.showMessageDialog(null, "Error setting up computation: " + ex.getMessage(),
                    "Setup Error", JOptionPane.ERROR_MESSAGE);
            setGUIEnabled(true, false);
        } catch (Exception ex) {
            // Catch unexpected errors
            LOG_NMA.error("Unexpected error setting up sphere chart computation: " + ex.getMessage(), ex);
            if (progressHandleRef[0] != null) {
                progressHandleRef[0].finish();
            }

            // Clear pending flag
            computationPending = false;

            JOptionPane.showMessageDialog(null, "Unexpected error: " + ex.getMessage(),
                    "Setup Error", JOptionPane.ERROR_MESSAGE);
            setGUIEnabled(true, false);
        }
    }//GEN-LAST:event_spheresButtonActionPerformed

    private void nmaSlider2StateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_nmaSlider2StateChanged
        // Programmatic writes (workspace restore) must not bounce straight back
        // into the controller. setModeSliderValue updates the spinner itself.
        if (suppressModeSliderEvents) {
            return;
        }
        setModeSpinnerDisplay(this.getModeSliderValue());
        nmaController.setModeSliderValue(this.getModeSliderValue());
    }//GEN-LAST:event_nmaSlider2StateChanged

    /**
     * Mode range typed or stepped in the spinner: mirror it onto the slider.
     * <p>
     * The mirror of {@link #nmaSlider2StateChanged}, and the second half of the
     * two-way link. Both directions are guarded by their own suppression flag,
     * checked on entry and cleared in a {@code finally}, so neither can drive
     * the other back into itself. This follows
     * {@code NMATopComponent.modeRangeLowerSpinnerStateChanged}; it needs only
     * ONE spinner because the SNMV mode range is a single value, where
     * NMATopComponent's is a two-ended bounded range.
     * <p>
     * DISPLAYED VALUE. Both the spinner and the label it replaced show
     * {@link #getModeSliderValue()}, i.e. the backing {@code nmaSlider2} value
     * PLUS ONE, because mode numbers are 1-based in the UI. The chart cache key
     * carries the same displayed number this method hands to
     * {@code setModeSliderValue}, so nothing about the key changes; the raw
     * slider position (displayed - 1) is never shown anywhere.
     */
    private void modeRangeSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_modeRangeSpinnerStateChanged
        if (suppressModeSpinnerEvents) {
            return;
        }
        Object raw = modeRangeSpinner.getValue();
        if (!(raw instanceof Integer)) {
            return;
        }
        int requested = (Integer) raw;

        // Bounds come from the slider's own model, never from constants, so the
        // two cannot drift. Announce a clamp: a spinner silently rewriting a
        // typed number is indistinguishable from a dropped keystroke.
        int min = nmaSlider2.getMinimum() + 1;
        int max = nmaSlider2.getMaximum() + 1;
        int clamped = Math.max(min, Math.min(max, requested));
        if (clamped != requested) {
            announceModeRangeClamp(requested, clamped, min, max);
        }

        suppressModeSpinnerEvents = true;
        try {
            if (clamped != requested) {
                modeRangeSpinner.setValue(clamped);
            }
            suppressModeSliderEvents = true;
            try {
                nmaSlider2.setValue(clamped - 1);
            } finally {
                suppressModeSliderEvents = false;
            }
        } finally {
            suppressModeSpinnerEvents = false;
        }

        nmaController.setModeSliderValue(clamped);
    }//GEN-LAST:event_modeRangeSpinnerStateChanged

    /**
     * Suppresses {@link #modeRangeSpinnerStateChanged} while the spinner is
     * written programmatically — from the slider, from a workspace restore, or
     * from this handler's own clamp.
     */
    private boolean suppressModeSpinnerEvents = false;

    /**
     * Writes the displayed mode range into the spinner without re-entering its
     * handler. Replaces the {@code modeLabel.setText} calls this control grew
     * out of, so every existing display site keeps working unchanged.
     *
     * @param displayedValue the mode range as the UI shows it (slider + 1)
     */
    private void setModeSpinnerDisplay(int displayedValue) {
        if (modeRangeSpinner == null) {
            return;
        }
        suppressModeSpinnerEvents = true;
        try {
            modeRangeSpinner.setValue(displayedValue);
        } catch (IllegalArgumentException ex) {
            // The model has not caught up with the slider's maximum yet; the
            // model rebuild below will bring it into range.
            LOG_NMA.debug("Mode spinner rejected " + displayedValue
                    + " (model not yet widened): " + ex.getMessage());
        } finally {
            suppressModeSpinnerEvents = false;
        }
    }

    /**
     * Rebuilds the spinner's model from the slider's CURRENT bounds.
     * <p>
     * Called after {@code initComponents} and again whenever
     * {@code setMaxModeValueToSliderAndLabel} raises the per-structure maximum
     * off the form default. Deriving the bounds rather than hardcoding them is
     * what keeps a typed value and a dragged value clamped identically.
     */
    private void syncModeSpinnerModel() {
        if (modeRangeSpinner == null || nmaSlider2 == null) {
            return;
        }
        int min = nmaSlider2.getMinimum() + 1;
        int max = nmaSlider2.getMaximum() + 1;
        int current = Math.max(min, Math.min(max, getModeSliderValue()));
        suppressModeSpinnerEvents = true;
        try {
            modeRangeSpinner.setModel(
                    new javax.swing.SpinnerNumberModel(current, min, max, 1));
            // Group separators would make the value unparseable on re-entry.
            modeRangeSpinner.setEditor(
                    new javax.swing.JSpinner.NumberEditor(modeRangeSpinner, "0"));
        } finally {
            suppressModeSpinnerEvents = false;
        }
    }

    /**
     * Reports a mode-range clamp in the status bar and the log, mirroring
     * {@code NMATopComponent.announceModeRangeClamp}.
     */
    private void announceModeRangeClamp(int requested, int applied, int min, int max) {
        String msg = String.format(
                "Mode range %d is outside the available range [%d, %d]; using %d instead.",
                requested, min, max, applied);
        StatusDisplayer.getDefault().setStatusText(msg);
        LOG_NMA.warn("SNMV mode range clamp: " + msg);
    }

    private void amplitudeSlider2StateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_amplitudeSlider2StateChanged
        // Programmatic writes (workspace restore) must not bounce straight back
        // into the controller. setAmplitudeSlider2Value updates the label itself.
        if (suppressAmplitudeSliderEvents) {
            return;
        }
        this.amplitudeLabel2.setText(String.format("%.2f", this.getAmplitudeSlider2Value()));
        nmaController.setAmplitude2SliderValue(this.getAmplitudeSlider2Value());
    }//GEN-LAST:event_amplitudeSlider2StateChanged

    private void jToggleSortingButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jToggleSortingButtonActionPerformed

        //nmaController.setSorting(jToggleSortingButton.isSelected());

    }//GEN-LAST:event_jToggleSortingButtonActionPerformed

    private void selectTunnelResJButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_selectTunnelResJButtonActionPerformed
        Tunnel tunnel = nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure());
        if (tunnel == null) {
            return;
        }

        if (!nmaController.precomputedTunnelLiningResidues.containsKey(tunnel)) {
            nmaController.selectActiveTunnelLiningResidues(tunnel);
        }
    }//GEN-LAST:event_selectTunnelResJButtonActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JLabel amplitudeLabel2;
    private javax.swing.JSlider amplitudeSlider2;
    private javax.swing.JLabel analysisHeaderLabel;
    private javax.swing.JComboBox<GenericProperty> chartComboBox;
    private javax.swing.JComboBox<String> columnOrderComboBox;
    private javax.swing.JLabel columnOrderLabel;
    private javax.swing.JButton computeSuggestButton;
    private javax.swing.JButton computeSuggestEnhanceButton;
    private javax.swing.JLabel computedForLabel;
    private javax.swing.JLabel displayHeaderLabel;
    private javax.swing.JComboBox<String> headerColorComboBox;
    private javax.swing.JLabel headerColorLabel;
    private javax.swing.JCheckBox includeRigidWallMotionCheckBox;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel maxModeSlider1;
    private javax.swing.JSpinner modeRangeSpinner;
    private javax.swing.JPanel nmaSingleChartPanel;
    private javax.swing.JSlider nmaSlider2;
    private javax.swing.JPanel nmaTunnelPanel;
    private javax.swing.JButton selectTunnelResJButton;
    private cz.caver.nma.gui.SingleNMAPanel singleNMAPanel2;
    private javax.swing.JButton spheresButton;
    private javax.swing.JLabel tunnelAmplitudeLabel;
    private javax.swing.JLabel tunnelModeLabel;
    private javax.swing.JLabel tunnelPropertySinglePanel;
    // End of variables declaration//GEN-END:variables

    public SingleNMAPanel getSingleNMAPanel2() {
        return singleNMAPanel2;
    }

    /**
     * Returns currently selected structure for channel computation.
     *
     * @return
     */
    private Structure getSelectedStructure() {
        if (structureController != null) {
            if (structureController.getActiveStructureCount() != 1) {
                return null;
            }
            return structureController.getFirstActiveStructure();
        } else {
            return Lookup.getDefault().lookup(StructureController.class).getFirstActiveStructure();
        }
    }

    public void setGUIEnabled(boolean enabled, boolean excludeImport) {
        setTunnelAnalysisGUIEnabled(enabled);
        setSingleModeChartGUIEnabled(enabled);

        singleNMAPanel2.repaint();
    }

    public void setTunnelAnalysisGUIEnabled(boolean enabled) {
        Structure structure = getSelectedStructure();
        if (structure == null) {
            chartComboBox.setEnabled(false);
            spheresButton.setEnabled(false);
            amplitudeSlider2.setEnabled(false);
            nmaSlider2.setEnabled(false);
            modeRangeSpinner.setEnabled(false);
            amplitudeSlider2.setEnabled(false);
            selectTunnelResJButton.setEnabled(false);
            return;
        }

        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);

        chartComboBox.setEnabled(nmaController.getActiveTunnelByStruct(structure) != null && nmaResult.isPresent());

        // Gated on the same rule the handler uses to resolve the tunnel, so the
        // button is enabled exactly when the compute path can succeed. The former
        // tunnelController.getLastActiveTunnel() test was structure agnostic: it
        // stayed true for a tunnel belonging to any structure, which enabled the
        // button for a structure that had no tunnel bound to it and produced
        // "No active tunnel found." on click.
        // The workspace-loading term mirrors the precondition computeLocalSpheresChart
        // enforces, so the user cannot click into a request that would be rejected.
        // Re-evaluated once the transition completes, via the one-shot listener
        // NMAController registers in onWorkspaceLoadFinished.
        spheresButton.setEnabled(!nmaController.isWorkspaceLoadInProgress()
                && nmaController.canResolveActiveTunnelForStructure(structure)
                && nmaResult.isPresent()
                && nmaController.getTempComputedForChainListByStruct(structure) != null
                && !new ArrayList<>(structure.getChains(new HashSet(nmaController.getTempComputedForChainListByStruct(structure)))).isEmpty());

        amplitudeSlider2.setEnabled(nmaController.getActiveTunnelByStruct(structure) != null && nmaResult.isPresent());
        nmaSlider2.setEnabled(nmaController.getActiveTunnelByStruct(structure) != null && nmaResult.isPresent());
        modeRangeSpinner.setEnabled(nmaController.getActiveTunnelByStruct(structure) != null && nmaResult.isPresent());
        amplitudeSlider2.setEnabled(nmaController.getActiveTunnelByStruct(structure) != null && nmaResult.isPresent());

        selectTunnelResJButton.setEnabled(nmaResult.isPresent() && nmaController.getActiveTunnelByStruct(structure) != null);
    }

    public void setSingleModeChartGUIEnabled(boolean enabled) {
        Structure structure = getSelectedStructure();

        computeSuggestEnhanceButton.setEnabled(nmaController.getActiveTunnelByStruct(structure) != null && nmaController.getActiveModeByStruct(structure) != null
                && nmaController.getTestListSelIndexSetByStruct(structure) != null
                && !nmaController.getTestListSelIndexSetByStruct(structure).isEmpty() && nmaController.getDataset(NMADataType.NMA) != null);

        computeSuggestButton.setEnabled(nmaController.getActiveTunnelByStruct(structure) != null && nmaController.getDataset(NMADataType.NMA) != null);

        boolean chartReady = nmaController.getActiveTunnelByStruct(structure) != null
                && (nmaController.getActiveCombinationByStruct(structure) != null || nmaController.getActiveModeByStruct(structure) != null)
                && nmaController.getDataset(NMADataType.NMA) != null
                && (nmaController.getRankingForShownSnmvChart(nmaController.getSelectedStructure()) != null
                || nmaController.getEnhancementForShownSnmvChart(nmaController.getSelectedStructure()) != null);

        columnOrderLabel.setEnabled(chartReady);
        columnOrderComboBox.setEnabled(chartReady);
        headerColorLabel.setEnabled(chartReady);
        headerColorComboBox.setEnabled(chartReady);

        boolean enhanceAvailable = structure != null
                && nmaController.hasEnhancementResultForActiveContext(structure);

        if (!enhanceAvailable) {
            suppressComboHandlers = true;
            try {
                if (ORDER_ENHANCE.equals(columnOrderComboBoxModel.getSelectedItem())) {
                    columnOrderComboBoxModel.setSelectedItem(ORDER_MODE_NUMBER);
                    lastValidColumnOrder = ORDER_MODE_NUMBER;
                    nmaController.setSorting(false);
                    nmaController.setSortingByAverageOverlap(false);
                }
                if (COLOR_ENHANCE.equals(headerColorComboBoxModel.getSelectedItem())) {
                    headerColorComboBoxModel.setSelectedItem(COLOR_DEFAULT);
                    lastValidHeaderColor = COLOR_DEFAULT;
                    nmaController.setHeaderColorMode(NMAController.HeaderColorMode.NONE);
                }
            } finally {
                suppressComboHandlers = false;
            }
        }
        columnOrderComboBox.repaint();
        headerColorComboBox.repaint();
        refreshRankingTexts();
    }

    private boolean isAvgOverlapAvailable() {
        Structure structure = getSelectedStructure();
        if (structure == null) {
            return false;
        }
        return nmaController.getRankingForShownSnmvChart(structure) != null;
    }

    private boolean isEnhanceAvailable() {
        Structure structure = getSelectedStructure();
        if (structure == null) {
            return false;
        }
        return nmaController.getEnhancementForShownSnmvChart(structure) != null;
    }

    /**
     * The two combos' renderer (apply 211; a static class since apply 212, so a test can build it): "Avg overlap" names
     * the sphere range of the ranking the chart shows, on one line in the closed box (index -1) and on two in the open
     * list; every other item, and every item with the whole tunnel, as before. An item the chart cannot use is muted.
     */
    public static final class ModeOptionRenderer extends javax.swing.DefaultListCellRenderer {

        private final java.util.function.Supplier<cz.caver.nma.computation.SphereRange> range;
        private final java.util.function.Predicate<Object> usable;
        /** The range the open list's rows were measured for (null: the whole tunnel, as at the start). */
        private final cz.caver.nma.computation.SphereRange measuredFor;

        /**
         * @param range the range of the ranking the chart shows, read at each drawing (null: the whole tunnel)
         * @param usable whether the chart can use an item now
         */
        public ModeOptionRenderer(java.util.function.Supplier<cz.caver.nma.computation.SphereRange> range,
                java.util.function.Predicate<Object> usable) {
            this(range, usable, null);
        }

        private ModeOptionRenderer(java.util.function.Supplier<cz.caver.nma.computation.SphereRange> range,
                java.util.function.Predicate<Object> usable, cz.caver.nma.computation.SphereRange measuredFor) {
            this.range = range;
            this.usable = usable;
            this.measuredFor = measuredFor;
        }

        @Override
        public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> list,
                Object value, int index, boolean isSelected, boolean cellHasFocus) {
            java.awt.Component c = super.getListCellRendererComponent(
                    list, value, index, isSelected, cellHasFocus);
            // "Avg overlap" names the sphere range of the ranking it uses (apply 211)
            if (c instanceof javax.swing.JLabel && value instanceof String) {
                ((javax.swing.JLabel) c).setText(rankingItemText((String) value, range.get(), index >= 0));
            }
            boolean available = usable.test(value);
            c.setEnabled(available);
            if (!available) {
                // muted text for the disabled rows, regardless of selection highlight
                c.setForeground(javax.swing.UIManager.getColor("Label.disabledForeground"));
                if (c.getForeground() == null) {
                    c.setForeground(java.awt.Color.GRAY);
                }
            }
            return c;
        }
    }

    /**
     * Sets the two mode-option combos from the controller's ranking flags.
     *
     * <p><b>WHY THIS IS NEEDED.</b> The flags and the combos are two copies of
     * one piece of state, and every path that existed wrote the combo first and
     * the controller second. Workspace load writes the controller directly, so
     * nothing moved the value the other way: the chart would order by average
     * overlap while both combos still read "Mode number" and "Default". The
     * constructor's defaults are deliberately left in place — they are correct
     * for a fresh window, and this runs later, when a workspace has said
     * otherwise.
     *
     * <p>Handlers are suppressed throughout: they write back to the controller
     * and can provoke a chart repaint, so letting them fire here would turn a
     * one-way sync into a loop through the state it is trying to copy.
     */
    public void syncModeOptionCombosFromController() {
        boolean sortByOverlap = nmaController.getSortingByAverageOverlap()
                && nmaController.getSorting();
        boolean colorByOverlap
                = nmaController.getHeaderColorMode() == NMAController.HeaderColorMode.AVG_OVERLAP;

        String order = sortByOverlap ? ORDER_AVG_OVERLAP : ORDER_MODE_NUMBER;
        String color = colorByOverlap ? COLOR_AVG_OVERLAP : COLOR_DEFAULT;

        suppressComboHandlers = true;
        try {
            columnOrderComboBoxModel.setSelectedItem(order);
            lastValidColumnOrder = order;
            headerColorComboBoxModel.setSelectedItem(color);
            lastValidHeaderColor = color;
        } finally {
            suppressComboHandlers = false;
        }

        columnOrderComboBox.repaint();
        headerColorComboBox.repaint();
        refreshRankingTexts();

        LOG_NMA.debug("SNMV mode-option combos synced from controller: order=" + order
                + ", header colour=" + color);
    }

    private boolean isOptionAvailable(Object value) {
        if (value == null) {
            return true;
        }
        String s = value.toString();
        if (ORDER_MODE_NUMBER.equals(s) || COLOR_DEFAULT.equals(s)) {
            return true;
        }
        if (ORDER_AVG_OVERLAP.equals(s) || COLOR_AVG_OVERLAP.equals(s)) {
            return isAvgOverlapAvailable();
        }
        if (ORDER_ENHANCE.equals(s) || COLOR_ENHANCE.equals(s)) {
            return isEnhanceAvailable();
        }
        return true;
    }

    public void refreshComboBoxes(boolean refreshNmaProperty) {
        Structure selectedStructure = getSelectedStructure();
        if (selectedStructure == null) {
            return;
        }

        // Update chart property combo box if needed
        if (refreshNmaProperty) {
            updateChartPropertyComboBox(selectedStructure);
        }

        // CRITICAL CHANGE: Only update active tunnel if it's actually different
        if (nmaController.getSelTunnelChartMapByStruct().containsKey(selectedStructure)) {
            Tunnel tunnelFromMap = nmaController.getSelTunnelChartMapByStruct().get(selectedStructure);
            Tunnel currentActiveTunnel = nmaController.getActiveTunnelByStruct(selectedStructure);

            if (tunnelFromMap != null
                    && (currentActiveTunnel == null
                    || currentActiveTunnel.getInternalId() != tunnelFromMap.getInternalId())) {

                LOG_NMA.info("Setting active tunnel to: " + tunnelFromMap.getName()
                        + " (ID: " + tunnelFromMap.getInternalId() + ")");

                // Prevent NMAController from firing dataset events during this update
                nmaController.setUpdatingTunnelsFromUI(true);
                try {
                    nmaController.setActiveTunnel(tunnelFromMap, false);
                } finally {
                    nmaController.setUpdatingTunnelsFromUI(false);
                }
            }
        }

        // Enable/disable GUI based on structure state
        updateGUIEnabledState(selectedStructure);
    }

    /**
     * Updates the enabled state of GUI components based on structure state
     *
     * @param selectedStructure The currently selected structure
     */
    private void updateGUIEnabledState(Structure selectedStructure) {
        if (selectedStructure != null
                && nmaController.getTempComputedForChainListByStruct(selectedStructure) != null
                && !new ArrayList<>(selectedStructure.getChains(
                        new HashSet<>(nmaController.getTempComputedForChainListByStruct(selectedStructure)))).isEmpty()) {
            // Structure has computed chains - enable the GUI
            setGUIEnabled(true, true);
        } else {
            // Structure is null or has no computed chains - disable the GUI
            setGUIEnabled(false, true);
        }
    }

    private void updateChartPropertyComboBox(Structure structure) {
        // Extract chart combo box update logic here
        chartComboBoxModel.removeAllElements();

        // Save current selection if available
        GenericProperty currentSelected
                = (GenericProperty) chartComboBoxModel.getSelectedItem();
        if (currentSelected != null) {
            nmaController.setSelGenericPropByStruct(structure, currentSelected);
        }

        // Add property options
        chartComboBoxModel.addElement(PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_OVERLAP));
        chartComboBoxModel.addElement(PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS));
        chartComboBoxModel.addElement(PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS_CHANGE));
        chartComboBoxModel.addElement(PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_FLUCTUATION));

        // Restore previous selection if available
        if (nmaController.getSelGenericPropByStruct(structure) != null) {
            chartComboBoxModel.setSelectedItem(nmaController.getSelGenericPropByStruct(structure));
        }
    }

    /**
     * Shows a chart property a loaded workspace stored, as a user choosing it does: the combo's handler gives it to
     * the controller and repaints the chart. Nothing runs when the combo already shows it.
     *
     * @param property one of the combo's choices
     */
    public void showSavedChartProperty(GenericProperty property) {
        chartComboBoxModel.setSelectedItem(property);
    }

    private void updateComputedForLabel() {
        // the shown chart's own record, not the structure's first exploration: the tunnel the chart on screen was
        // computed for, and none when no chart of the selected structure is shown (B2c-2)
        String tunnelName = null;
        Structure structure = getSelectedStructure();
        if (structure != null) {
            cz.caver.nma.model.TunnelChartResult shown = nmaController.getShownSnmvChartKey(structure);
            if (shown != null && shown.getTunnel() != null) {
                tunnelName = shown.getTunnel().getName();
            }
        }
        // the range the chart's order was taken over, on a second line (apply 211)
        boolean inUse = rankingInUse(nmaController.getSorting(), nmaController.getSortingByAverageOverlap(),
                nmaController.getHeaderColorMode());
        computedForLabel.setText(computedForText(tunnelName,
                structure == null || !inUse ? null : nmaController.getRankingRangeForShownSnmvChart(structure)));
    }

    public void refresh() {
        refreshGUI();

        refreshRankingTexts();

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

    private void setWindowTitle(final String title) {
        if (title == null) {
            setName(cz.caver.nma.gui.Bundle.CTL_SingleNMATopComponent());
        } else {
            setName(cz.caver.nma.gui.Bundle.CTL_SingleNMATopComponent() + " (" + title + ")");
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

    private void setMaxModeValueToSliderAndLabel(Structure structure) {
        // init the maxMode JLabel maxModeSlider1
        if (!maxModeValueByStruct.containsKey(structure)) {
            Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
            if (nmaResult.isPresent()) {
                int size = nmaResult.get().getNMAs().getNMAList().size();
                initTextLabel(maxModeSlider1, String.format("%d", size));
                nmaSlider2.setMaximum(size);
                maxModeValueByStruct.put(structure, size);
                applyPendingModeRangeRestore(structure);
            } else {
                initTextLabel(maxModeSlider1, "max");
            }
        } else {
            initTextLabel(maxModeSlider1, String.format("%d", maxModeValueByStruct.get(structure)));
            nmaSlider2.setMaximum(maxModeValueByStruct.get(structure));
            applyPendingModeRangeRestore(structure);
        }
        // The spinner's bounds come from the slider's model, so they must be
        // rebuilt whenever that model's maximum is raised.
        syncModeSpinnerModel();
    }

    public DefaultComboBoxModel<GenericProperty> getChartComboBoxModel() {
        return chartComboBoxModel;
    }

    public JButton getComputeSuggestButton() {
        return computeSuggestButton;
    }

    public JButton getComputeSuggestEnhanceButton() {
        return computeSuggestEnhanceButton;
    }

    private void styleComputeButton() {
        final java.awt.Color base = new java.awt.Color(232, 240, 250);
        final java.awt.Color hover = new java.awt.Color(213, 227, 245);
        final java.awt.Color pressed = new java.awt.Color(192, 213, 237);

        spheresButton.setBackground(base);
        spheresButton.setContentAreaFilled(false);
        spheresButton.setOpaque(true);
        spheresButton.setFocusPainted(false);
        spheresButton.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createLineBorder(new java.awt.Color(122, 158, 199), 1),
                javax.swing.BorderFactory.createEmptyBorder(4, 14, 4, 14)));

        spheresButton.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseEntered(java.awt.event.MouseEvent e) {
                if (spheresButton.isEnabled()) {
                    spheresButton.setBackground(hover);
                }
            }

            @Override
            public void mouseExited(java.awt.event.MouseEvent e) {
                spheresButton.setBackground(base);
            }

            @Override
            public void mousePressed(java.awt.event.MouseEvent e) {
                if (spheresButton.isEnabled()) {
                    spheresButton.setBackground(pressed);
                }
            }

            @Override
            public void mouseReleased(java.awt.event.MouseEvent e) {
                spheresButton.setBackground(
                        spheresButton.getMousePosition() != null ? hover : base);
            }
        });
    }

    @Override
    public void nmaResultAdded(NMAEvent e) {
        if (!structureController.getActiveStructures().isEmpty()) {
            setMaxModeValueToSliderAndLabel(e.getStructure());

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
        refreshComboBoxes(false);
    }

    @Override
    public void activeNMAsChanged(NMAEvent e) {
        if (singleNMAPanel2 != null) {
            singleNMAPanel2.repaint();
        }

        refreshComboBoxes(false);

        refresh();
    }

    @Override
    public void activeNMASetsChanged() {
        setMaxModeValueToSliderAndLabel(nmaController.getSelectedStructure());

        if (singleNMAPanel2 != null) {
            singleNMAPanel2.repaint();
        }

        refreshComboBoxes(false);

        refresh();
    }

    @Override
    public void refreshNMAResultEvent(NMAEvent e) {

    }

    @Override
    public IDataType getDataType() {
        return NMADataType.NMA;
    }

// Add state tracking to prevent reentrant cycles
    private boolean updatingFromDatasetEvent = false;

    @Override
    public void onDatasetReplaced(IDataType visType, IDataset<? extends IDataItem_OLD> dataset) {
        // Only process events for our data type
        if (!NMADataType.NMA.equals(visType)) {
            return;
        }

        // Guard against reentrant event processing
        if (updatingFromDatasetEvent) {
            LOG_NMA.debug("Skipping onDatasetReplaced - already updating from dataset event");
            return;
        }

        updatingFromDatasetEvent = true;
        try {
            // Use a single SwingUtilities.invokeLater to batch UI updates
            SwingUtilities.invokeLater(() -> {
                try {
                    updateComputedForLabel();
                    refreshComboBoxes(true);
                    repaint();
                    // Explicit, so the wall-sway checkbox re-evaluates on every fresh
                    // compute by construction rather than by activation timing.
                    refreshWallSwayCheckbox();
                } catch (Exception ex) {
                    LOG_NMA.error("Error in dataset replaced event handler: " + ex.getMessage(), ex);
                }
            });
        } finally {
            updatingFromDatasetEvent = false;
        }
    }

    @Override
    public void structureAdded(StructureEvent e) {

    }

    @Override
    public void structureRemoved(StructureEvent e) {
        refreshComboBoxes(true);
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
        if (!isOpened()) {
            return;
        }

        setMaxModeValueToSliderAndLabel(nmaController.getSelectedStructure());

        refresh();
        refreshComboBoxes(true);

        if (singleNMAPanel2 != null) {
            singleNMAPanel2.forceChartRedraw();
        }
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
        Tunnel tunnel = e.getTunnel();
        if (tunnel == null) {
            return;
        }

        // Initialize snapshot ID if needed
        if (nmaController.getActiveInitialTunnelSnapshotIdMapByTunnel().get(tunnel) == null) {
            nmaController.setActiveInitialTunnelSnapshotId(tunnel);
        }

        // This call will:
        // - During workspace load: populate map only (via Change 1)
        // - Normal operation: full processing
        nmaController.setActiveTunnel(tunnel, false);

        // ============ NEW: Skip UI refresh during workspace load ============
        // onWorkspaceLoadFinished() will handle the final UI state
        if (!tunnelController.isGlobalLoadingFromWorkspace()) {
            refresh();
            refreshComboBoxes(false);
        }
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

        refresh();
    }

    @Override
    public void activeNMACombinationSetsChanged() {
        refreshComboBoxes(false);
    }

    @Override
    public void onNMAActiveChainChanged() {

    }

    @Override
    public void onNMAActiveFluctuationsChainChanged() {

    }

    @Override
    public void nmaBatchProcessingComplete() {
        if (!structureController.getActiveStructures().isEmpty()) {
            setMaxModeValueToSliderAndLabel(structureController.getActiveStructures().iterator().next());

            setGUIEnabled(true, false);
        }

        refresh();
        refreshComboBoxes(true);
        repaint();
    }

}
