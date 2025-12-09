package cz.caver.nma.gui.fluctuation;

import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionActivityListener;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.SelectionListener;
import cz.caver.gui.rangeslider.RangeSlider;
import cz.caver.nma.NMACombinationEvent;
import cz.caver.nma.NMACombinationListener;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMAEvent;
import cz.caver.nma.NMAFluctuationResult;
import cz.caver.nma.NMAListener;
import cz.caver.nma.gui.GUIState;
import cz.caver.nma.gui.NMATopComponent;
import cz.caver.nma.gui.fluctuation.FluctuationPanel.MyXYPlot;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.renderer.NMAFluctuationListener;
import cz.caver.visualization.IDataType;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.WorkspaceStateListener;
import cz.visitlab.structure.controller.IStructureActivityListener;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.ChangeListener;
import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
import org.jfree.data.xy.XYSeries;
import org.jfree.data.xy.XYSeriesCollection;
import org.openide.NotifyDescriptor;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.util.Lookup;
import org.openide.util.NbBundle;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * The normal mode analysis example top component.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@TopComponent.Description(preferredID = FluctuationTopComponent.UNIQUE_NAME, iconBase = "resources/fluctuation.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "settings", openAtStartup = false, position = 10)
@ActionID(category = "Window", id = "#PACKAGE_FluctuationTopComponent" + "." + FluctuationTopComponent.UNIQUE_NAME)
@ActionReferences({
    @ActionReference(path = "Menu/NMA", position = 5, separatorAfter = 6),
    @ActionReference(path = "Toolbars/NMA", position = 5)})
@TopComponent.OpenActionRegistration(displayName = "#CTL_FluctuationTopComponent", preferredID = FluctuationTopComponent.UNIQUE_NAME)
@NbBundle.Messages({
    "CTL_FluctuationTopComponent=Fluctuation Chart",
    "HINT_FluctuationTopComponent=Fluctuation Chart",
    "PACKAGE_FluctuationTopComponent=cz.caver.nma.gui.fluctuation"
})
public class FluctuationTopComponent extends TopComponent implements StructureListener, IStructureActivityListener, NMAFluctuationListener, NMAListener,
        NMACombinationListener, SelectionActivityListener, SelectionListener, StructureModificationListener, WorkspaceStateListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The unique name under which this top component is registered in the
     * window manager.
     */
    public final static String UNIQUE_NAME = "FluctuationTopComponent";

    /**
     * Flag indicating workspace is loading.
     */
    private boolean loading = false;
    private final StructureController structureController;
    private final NMAController nmaController;
    private final SelectionController selectionController;
    protected final WorkspaceController workspaceController;

    private volatile HashMap<Structure, Integer> initialLowerSliderValueMapByStruct = new HashMap<>();
    private volatile HashMap<Structure, Integer> initialUpperSliderValueMapByStruct = new HashMap<>();

    private volatile boolean isUpdatingFromOtherComponent = false;

    // Flags to prevent cyclical updates
    private volatile boolean isUpdatingFromSpinner = false;
    private volatile boolean isUpdatingFromSlider = false;
    private boolean wasAdjusting = false;

    protected HashMap<Structure, Integer> maxModeValueByStruct = new HashMap<>();

    private boolean comparativeMode = false;

    /**
     * This flag helps us suppress re-entrant combination changed events.
     */
    private boolean isHandlingCombinationChange = false;

    // chain selection 
    private volatile Map<Structure, Set<String>> persistentChainSelectionByStruct = new HashMap<>();
    // --- NEW: Global active chain selection (replaces per-structure persistent map)
    private final Set<String> globalActiveChains = new HashSet<>();

    private final Map<Structure, Set<String>> backupPersistentChainSelectionByStruct = new HashMap<>();
    private Structure lastPlottedStructure = null;

    // A variable to remember the user's comparative mode choice.
    private volatile boolean lastComparativeModeState = false;

    private static final Log LOG = new Log(FluctuationTopComponent.class);

    private boolean sliderPanelReorganized = false;

    private enum SliderLayout {
        HORIZONTAL_NORMAL,
        HORIZONTAL_COMPACT,
        VERTICAL,
        ULTRA_COMPACT
    }

    private SliderLayout currentSliderLayout = SliderLayout.HORIZONTAL_NORMAL;
    private boolean isResizing = false;
    private Timer resizeTimer;
    private Component lastFocusOwner = null;

    private Timer revalidateTimer;
    private int lastProcessedWidth = -1;
    private boolean needsRevalidate = false;
    private boolean isAdjustingLayout = false;

    // Pre-built layout panels for instant switching
    private String currentLayoutMode = "horizontal";

    private volatile boolean isAdjustingComponents = false;
    private volatile long lastResizeTime = 0;
    private static final int RESIZE_THROTTLE_MS = 10; // Minimal throttling for smooth resizing
    private volatile int targetWidth = -1;
    private Timer smoothResizeTimer;

    //==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link FluctuationTopComponent} with default values.
     */
    public FluctuationTopComponent() {
        // Initialize all components.
        initComponents();

        setName(Bundle.CTL_FluctuationTopComponent());
        setToolTipText(Bundle.HINT_FluctuationTopComponent());
        putClientProperty(TopComponent.PROP_KEEP_PREFERRED_SIZE_WHEN_SLIDED_IN, Boolean.TRUE);

        structureController = Lookup.getDefault().lookup(StructureController.class);
        nmaController = Lookup.getDefault().lookup(NMAController.class);
        selectionController = Lookup.getDefault().lookup(SelectionController.class);
        workspaceController = Lookup.getDefault().lookup(WorkspaceController.class);

        init();
        SwingUtilities.invokeLater(() -> this.refresh());
    }

    private void init() {
        structureController.addStructureListener(this);
        structureController.addStructureActivityListener(this);
        structureController.addStructureModificationListener(this);

        selectionController.addSelectionListener(this);

        nmaController.registerListener(this);

        workspaceController.addWorkspaceStateListener(this);

        fluctuationPanel1.recomputeDataset(false);

        SwingUtilities.invokeLater(() -> {
            Structure structure = getSelectedStructure();
            Set<Structure> structureSet = nmaController.getSelectedStructuresFromFirst();

            // Use the plotted structure if more than one is active.
            List<String> chainIdentifiers = new ArrayList<>();
            if (structure != null) {
                chainIdentifiers = getChainIdentifiers(structure);
            } else if (structureSet != null && !structureSet.isEmpty()) {
                structure = findStructureWithActiveSeries(structureSet);
                chainIdentifiers = getChainIdentifiers(structure);
            }
            multiSelectComboBox1.setItems(chainIdentifiers);

            // Set initial selections to all available chains for the plotted structure.
            List<String> initialSelectedChains = chainIdentifiers.isEmpty() ? Collections.emptyList() : chainIdentifiers;
            multiSelectComboBox1.setSelectedItems(initialSelectedChains);

            globalActiveChains.clear();
            globalActiveChains.addAll(getAvailableChains());

            // Apply the initial chain selection.
            onChainSelectionChanged(initialSelectedChains);

            // Listen for selection changes.
            multiSelectComboBox1.addPropertyChangeListener("selectedItems", evt -> {
                @SuppressWarnings("unchecked")
                List<String> selectedChains = (List<String>) evt.getNewValue();
                onChainSelectionChanged(selectedChains);
            });
        });

        fluctuationPanel1.addPropertyChangeListener("seriesAvailable", evt -> {
            // Once series are available from the FluctuationPanel, update the combo box.
            setGUIEnabled(true);
        });

        initializeSpinners();

        initResponsiveLayout();
    }

    // Depending on the mode, returns the available chain identifiers.
    private List<String> getAvailableChains() {
        if (nmaController.isComparativeModeFlucts) {
            // Global union of all computed chains for all loaded structures.
            Set<String> unionChains = new HashSet<>();
            for (Structure s : structureController.getStructures()) {
                List<String> computedChains = nmaController.getTempComputedForChainListByStruct(s);
                if (computedChains != null) {
                    unionChains.addAll(computedChains);
                }
            }
            List<String> unionList = new ArrayList<>(unionChains);
            Collections.sort(unionList);
            return unionList;
        } else {
            // Non-comparative mode: available chains are those for the currently active (plotted) structure.
            Structure active = getSelectedStructure();
            if (active == null) {
                Set<Structure> candidates = nmaController.getSelectedStructuresFromFirst();
                if (candidates != null && !candidates.isEmpty()) {
                    active = findStructureWithActiveSeries(candidates);
                }
            }
            return getAvailableChainsForStructure(active);
        }
    }

    // Returns computed chain identifiers for a given structure.
    private List<String> getAvailableChainsForStructure(Structure structure) {
        if (structure == null) {
            return Collections.emptyList();
        }
        return structure.getChains().stream()
                .map(Chain::getIdentifier)
                .filter(c -> {
                    List<String> computedChains = nmaController.getTempComputedForChainListByStruct(structure);
                    return computedChains != null && computedChains.contains(c);
                })
                .collect(Collectors.toList());
    }

    private void initializeSpinners() {
        int minValue = modeRangeSlider.getMinimum();
        int maxValue = modeRangeSlider.getMaximum();

        int initialLowerValue = modeRangeSlider.getLowerValue();
        int initialUpperValue = modeRangeSlider.getUpperValue();

        SpinnerNumberModel lowerSpinnerModel = new SpinnerNumberModel(
                initialLowerValue, minValue, maxValue, 1
        );
        SpinnerNumberModel upperSpinnerModel = new SpinnerNumberModel(
                initialUpperValue, minValue, maxValue, 1
        );

        modeRangeLowerSpinner.setModel(lowerSpinnerModel);
        modeRangeUpperSpinner.setModel(upperSpinnerModel);

        modeRangeLowerSpinner.setValue(initialLowerValue);
        modeRangeUpperSpinner.setValue(initialUpperValue);
    }

    @Override
    protected void componentOpened() {
        super.componentOpened();

        // Restore button states from controller (important for workspace loading)
        if (comparativeToggleButton != null) {
            comparativeToggleButton.setSelected(nmaController.isComparativeModeFlucts());
        }
        if (structuralAlignmentToggleButton != null) {
            structuralAlignmentToggleButton.setSelected(nmaController.isAlignStructuresToggleButtonState());
            nmaController.setIsStructuralAlignmentToggle(nmaController.isAlignStructuresToggleButtonState());
        }

        // Get the list of structures
        List<Structure> structures = structureController.getStructures();

        // Get the selected structure from NMAController or use the first available
        Structure selectedStructure = nmaController.getSelectedStructure();
        if (selectedStructure == null) {
            selectedStructure = getSelectedStructure();
            if (selectedStructure == null) {
                if (!structures.isEmpty()) {
                    selectedStructure = structures.get(0);
                }
            }
        }

        if (selectedStructure != null) {
            initializeGUIFromData(selectedStructure);
        }

        SwingUtilities.invokeLater(() -> {
            adjustLayoutForSize();
        });
    }

    /**
     * Retrieves the current slider values from the main NMATopComponent.
     * Returns null if the component is not available or not in comparative
     * mode.
     *
     * @return Map.Entry with key=lower value, value=upper value, or null
     */
    private Map.Entry<Integer, Integer> getMainComponentSliderValues() {
        if (!comparativeMode) {
            return null;
        }

        NMATopComponent nmaTC = (NMATopComponent) WindowManager.getDefault()
                .findTopComponent(NMATopComponent.UNIQUE_NAME);

        if (nmaTC != null && nmaTC.isOpened()) {
            // Use the existing public methods you already have
            int mainLower = nmaTC.getModeRangeSliderValueLower();
            int mainUpper = nmaTC.getModeRangeSliderValueUpper();
            return new java.util.AbstractMap.SimpleEntry<>(mainLower, mainUpper);
        }

        return null;
    }

    private void initializeGUIFromData(Structure structure) {
        SwingUtilities.invokeLater(() -> {
            // Determine the maximum mode value
            setMaxModeValueToSliderAndLabel(structure);

            // In comparative mode, prefer main component values over stored values
            if (comparativeMode) {
                Map.Entry<Integer, Integer> mainValues = getMainComponentSliderValues();
                if (mainValues != null) {
                    // We have main component values - these take precedence
                    int currentMax = modeRangeSlider.getMaximum();
                    configureSliderAndSpinners(null, currentMax, mainValues.getKey(), mainValues.getValue());
                    refresh();
                    return;
                }
            }

            // Not in comparative mode or no main values available - use stored values
            Map.Entry<Integer, Integer> storedRange = nmaController.getModeRangeSliderComparativeFluctsValue(structure);
            Integer lowerValue = (storedRange != null) ? storedRange.getKey() : null;
            Integer upperValue = (storedRange != null) ? storedRange.getValue() : null;

            // If we have a stored range, use it; otherwise the unified method will use current values
            if (lowerValue != null && upperValue != null) {
                // Get the current max from the structure
                Optional<NMAResult> nmaResultOpt = nmaController.getLatestCompletedNMAResultByStructure(structure);
                if (nmaResultOpt.isPresent()) {
                    int maxMode = nmaResultOpt.get().getNMAs().getNMAList().size();
                    configureSliderAndSpinners(structure, maxMode, lowerValue, upperValue);
                }
            }
            // Note: setMaxModeValueToSliderAndLabel will have already configured if needed

            refresh();
        });
    }

    /**
     * Unified method to configure the mode range slider and spinners. This is
     * the single point of entry for all slider configuration.
     *
     * @param structure The structure for single-structure mode, or null for
     * comparative mode
     * @param maxModeValue The maximum mode value to set
     * @param initialLower The initial lower bound (optional, uses current if
     * null)
     * @param initialUpper The initial upper bound (optional, uses current if
     * null)
     */
    private void configureSliderAndSpinners(Structure structure, int maxModeValue,
            Integer initialLower, Integer initialUpper) {
        // Get the fixed minimum value
        int minValue = modeRangeSlider.getMinimum();

        // Determine actual values to use
        int lowerValue = initialLower != null ? initialLower : (Integer) modeRangeLowerSpinner.getValue();
        int upperValue = initialUpper != null ? initialUpper : (Integer) modeRangeUpperSpinner.getValue();

        // Clamp values to new bounds
        lowerValue = Math.max(minValue, Math.min(lowerValue, maxModeValue));
        upperValue = Math.max(minValue, Math.min(upperValue, maxModeValue));

        // Ensure lower <= upper
        if (lowerValue > upperValue) {
            upperValue = lowerValue;
        }

        // Update UI components with flags to prevent feedback loops
        isUpdatingFromSlider = true;
        isUpdatingFromSpinner = true;
        try {
            // Update slider bounds and values
            modeRangeSlider.setMaximum(maxModeValue);
            modeRangeSlider.setLowerValue(lowerValue);
            modeRangeSlider.setUpperValue(upperValue);

            // Update spinner models
            SpinnerNumberModel lowerModel = (SpinnerNumberModel) modeRangeLowerSpinner.getModel();
            SpinnerNumberModel upperModel = (SpinnerNumberModel) modeRangeUpperSpinner.getModel();

            lowerModel.setMinimum(minValue);
            lowerModel.setMaximum(maxModeValue);
            upperModel.setMinimum(minValue);
            upperModel.setMaximum(maxModeValue);

            // Set spinner values (models are already updated)
            modeRangeLowerSpinner.setValue(lowerValue);
            modeRangeUpperSpinner.setValue(upperValue);

        } finally {
            isUpdatingFromSlider = false;
            isUpdatingFromSpinner = false;
        }

        // Store state for the specific structure (if provided)
        if (structure != null) {
            initialLowerSliderValueMapByStruct.put(structure, lowerValue);
            initialUpperSliderValueMapByStruct.put(structure, upperValue);
            maxModeValueByStruct.put(structure, maxModeValue);
        }
    }

    /**
     * Synchronizes the comparative mode slider from the main slider. This is
     * called by NMATopComponent via NMAController.syncFluctuationTopComponent.
     */
    public void syncComparativeSliderFromMain(int mainLower, int mainUpper) {
        if (!comparativeMode) {
            return;
        }
        isUpdatingFromSlider = true;
        isUpdatingFromOtherComponent = true;
        try {
            // Get the current maximum value (should already be set)
            int currentMax = modeRangeSlider.getMaximum();

            // Use the unified configuration method with explicit values from main
            configureSliderAndSpinners(null, currentMax, mainLower, mainUpper);

            // Apply the standard finalization logic for local combos/modes:
            handleComparativeModeSliderFinished(mainLower, mainUpper);
        } finally {
            isUpdatingFromSlider = false;
            isUpdatingFromOtherComponent = false;
        }
    }

    private void setMaxModeValueToSliderAndLabel(Structure structure) {
        if (!nmaController.isComparativeModeFlucts) {
            // Original single structure logic
            setSingleStructureMaxMode(structure);
        } else {
            // New comparative mode logic
            setComparativeModeMaxMode();
        }
    }

    // Helper method to update slider and spinners based on a new maximum mode value.
    private void updateSliderForStructure(Structure structure, int newMax) {
        // Get the fixed minimum value (pre-set to 7)
        int minValue = modeRangeSlider.getMinimum();

        // Update the slider maximum
        modeRangeSlider.setMaximum(newMax);

        // Update spinner models for lower and upper values
        SpinnerNumberModel lowerModel = (SpinnerNumberModel) modeRangeLowerSpinner.getModel();
        SpinnerNumberModel upperModel = (SpinnerNumberModel) modeRangeUpperSpinner.getModel();
        lowerModel.setMinimum(minValue);
        lowerModel.setMaximum(newMax);
        upperModel.setMinimum(minValue);
        upperModel.setMaximum(newMax);

        // Clamp current values if they fall out of the new bounds
        int currentLower = (Integer) modeRangeLowerSpinner.getValue();
        int currentUpper = (Integer) modeRangeUpperSpinner.getValue();
        //boolean adjusted = false;

        if (currentLower < minValue) {
            currentLower = minValue;
            //adjusted = true;
        } else if (currentLower > newMax) {
            currentLower = newMax;
            //adjusted = true;
        }
        if (currentUpper < minValue) {
            currentUpper = minValue;
            //adjusted = true;
        } else if (currentUpper > newMax) {
            currentUpper = newMax;
            //adjusted = true;
        }

        //if (adjusted) {
        // Prevent feedback loops if these components are bound
        isUpdatingFromSlider = true;
        isUpdatingFromSpinner = true;

        modeRangeSlider.setLowerValue(currentLower);
        modeRangeSlider.setUpperValue(currentUpper);
        isUpdatingFromSlider = false;
        isUpdatingFromSpinner = false;
        //}

        // Optionally store the updated values for later retrieval per structure
        if (structure != null) {
            initialLowerSliderValueMapByStruct.put(structure, currentLower);
            initialUpperSliderValueMapByStruct.put(structure, currentUpper);
        }
    }

    // Called when a structure’s NMA result is available in single-structure mode.
    private void setSingleStructureMaxMode(Structure structure) {
        Optional<NMAResult> nmaResultOpt = nmaController.getLatestCompletedNMAResultByStructure(structure);
        if (!nmaResultOpt.isPresent()) {
            return;
        }

        int modeCount = nmaResultOpt.get().getNMAs().getNMAList().size();

        // Use unified configuration method
        configureSliderAndSpinners(structure, modeCount, null, null);
    }

    // Called in comparative mode to set the global maximum based on all active structures.
    // Called in comparative mode to set the global maximum based on all active structures.
    private void setComparativeModeMaxMode() {
        // Compute the global maximum among all active structures.
        int globalMax = structureController.getStructures().stream()
                .map(struct -> nmaController.getLatestCompletedNMAResultByStructure(struct))
                .filter(Optional::isPresent)
                .mapToInt(result -> result.get().getNMAs().getNMAList().size())
                .max()
                .orElse(modeRangeSlider.getMinimum());

        // Store each structure's own maximum for future reference.
        for (Structure struct : structureController.getStructures()) {
            Optional<NMAResult> nmaResultOpt = nmaController.getLatestCompletedNMAResultByStructure(struct);
            if (nmaResultOpt.isPresent()) {
                int structMax = nmaResultOpt.get().getNMAs().getNMAList().size();
                maxModeValueByStruct.put(struct, structMax);
            }
        }

        // Try to get values from main component first
        Map.Entry<Integer, Integer> mainValues = getMainComponentSliderValues();
        Integer initialLower = null;
        Integer initialUpper = null;

        if (mainValues != null) {
            initialLower = mainValues.getKey();
            initialUpper = mainValues.getValue();
        }

        // Use unified configuration method with main component values if available
        configureSliderAndSpinners(null, globalMax, initialLower, initialUpper);
    }

    private List<String> getChainIdentifiers(Structure structure) {
        // In comparative mode, get chains from all structures
        if (nmaController.isComparativeModeFlucts) {
            List<Structure> structures = structureController.getStructures();
            System.out.println("Number of structures: " + structures.size());

            List<String> allChains = structures.stream()
                    .flatMap(struct -> struct.getChains().stream())
                    .map(Chain::getIdentifier)
                    .distinct()
                    .collect(Collectors.toList());
            System.out.println("All chain identifiers before filtering: " + allChains);

            List<String> filteredChains = allChains.stream()
                    .filter(c -> {
                        boolean hasComputedModes = structures.stream()
                                .anyMatch(s -> {
                                    List<String> computedChains = nmaController.getTempComputedForChainListByStruct(s);
                                    System.out.println("Structure " + s.getName() + " computed chains: " + computedChains);
                                    return computedChains != null && computedChains.contains(c);
                                });
                        System.out.println("Chain " + c + " has computed modes: " + hasComputedModes);
                        return hasComputedModes;
                    })
                    .collect(Collectors.toList());
            System.out.println("Filtered chains: " + filteredChains);
            return filteredChains;
        }

        if (structure == null) {
            return Collections.emptyList();
        }

        // Normal mode - only get chains for current structure
        return structure.getChains().stream()
                .map(Chain::getIdentifier)
                .filter(c -> {
                    List<String> computedChains = nmaController.getTempComputedForChainListByStruct(structure);
                    return computedChains != null && computedChains.contains(c);
                })
                .collect(Collectors.toList());
    }

    // Overloaded method: update the active chain list for a structure using the provided selection set.
    private void updateActiveChainsForStructure(Structure structure, Set<String> selection) {
        if (structure == null || selection == null) {
            return;
        }
        List<Chain> activeChains = structure.getChains().stream()
                .filter(c -> {
                    List<String> computedChains = nmaController.getTempComputedForChainListByStruct(structure);
                    return computedChains != null
                            && computedChains.contains(c.getIdentifier())
                            && selection.contains(c.getIdentifier());
                })
                .collect(Collectors.toList());
        nmaController.setActiveChainFluctuationsListByStruct(structure, activeChains, true);
    }

    private void onChainSelectionChanged(List<String> selectedChains) {
        if (nmaController.isComparativeModeFlucts) {
            // Comparative mode: update the global selection.
            globalActiveChains.clear();
            globalActiveChains.addAll(selectedChains);
            // Apply the global selection to every structure.
            for (Structure s : structureController.getStructures()) {
                updateActiveChainsForStructure(s, globalActiveChains);
            }
        } else {
            // Non-comparative mode: update the persistent selection for the currently active (plotted) structure.
            Structure active = getSelectedStructure();
            if (active == null) {
                Set<Structure> candidates = nmaController.getSelectedStructuresFromFirst();
                if (candidates != null && !candidates.isEmpty()) {
                    active = findStructureWithActiveSeries(candidates);
                }
            }
            if (active != null) {
                Set<String> persistent = persistentChainSelectionByStruct.get(active);
                if (persistent == null) {
                    persistent = new HashSet<>();
                    persistentChainSelectionByStruct.put(active, persistent);
                }
                persistent.clear();
                persistent.addAll(selectedChains);
                updateActiveChainsForStructure(active, persistent);
            }
        }
        fluctuationPanel1.recomputeDataset(false);
    }

    /**
     * Finds the structure that currently has its series displayed in the plot.
     * If the last–plotted structure is known (and is among the candidates), it
     * is returned, even if its series list is empty. Otherwise, we try to find
     * one with an active (thick-stroked) series. If none qualifies, a fallback
     * candidate is returned.
     *
     * @param candidateStructures Set of structures to check
     * @return The structure to be considered “active”
     */
    private Structure findStructureWithActiveSeries(Set<Structure> candidateStructures) {
        // If we have a last-plotted structure and it is among the candidates, return it.
        if (lastPlottedStructure != null && candidateStructures.contains(lastPlottedStructure)) {
            return lastPlottedStructure;
        }

        MyXYPlot plot = (MyXYPlot) fluctuationPanel1.getChart().getPlot();
        XYLineAndShapeRenderer renderer = (XYLineAndShapeRenderer) plot.getRenderer();
        HashMap<Structure, ArrayList<Entry<Long, XYSeries>>> seriesByStruct = fluctuationPanel1.getSeriesByStruct();
        XYSeriesCollection mainCollection = fluctuationPanel1.getMainCollection();

        // First, try to find a structure with an active (thick-stroked) series.
        for (Structure struct : candidateStructures) {
            if (seriesByStruct.containsKey(struct)) {
                ArrayList<Entry<Long, XYSeries>> seriesList = seriesByStruct.get(struct);
                if (seriesList == null || seriesList.isEmpty()) {
                    continue; // Skip candidates with no series data.
                }
                for (Map.Entry<Long, XYSeries> entry : seriesList) {
                    int seriesIndex = mainCollection.indexOf(entry.getValue());
                    if (seriesIndex >= 0 && renderer.getSeriesStroke(seriesIndex)
                            .equals(new BasicStroke(4.0f))) {
                        return struct;
                    }
                }
            }
        }

        // If no candidate has an active (thick-stroked) series:
        // If there's only one candidate, return it.
        if (candidateStructures.size() == 1) {
            return candidateStructures.iterator().next();
        }

        // Otherwise, return the first candidate that exists in seriesByStruct (even if its series are empty).
        for (Structure struct : candidateStructures) {
            if (seriesByStruct.containsKey(struct)) {
                return struct;
            }
        }

        // Last resort: return the first candidate.
        return candidateStructures.iterator().next();
    }

    public void refreshWithoutSliderUpdate() {
        if (loading) {
            return;
        }

        // Refresh the panel without touching the sliders
        SwingUtilities.invokeLater(() -> {
            fluctuationPanel1.recomputeDataset(true);
            refreshGUI();

            // Try to get the active structure
            Structure structure = getSelectedStructure();
            if (structure == null) {
                Set<Structure> candidates = nmaController.getSelectedStructuresFromFirst();
                if (candidates != null && !candidates.isEmpty()) {
                    structure = findStructureWithActiveSeries(candidates);
                }
            }

            if (structure != null) {
                lastPlottedStructure = structure;
                setWindowTitle(structure.getName());
            }

            NMACombination nmaCombination = nmaController.getActiveCombinationByStruct(structure);
            if (nmaCombination != null) {
                Set<NMA> nmaSetFromCombnination = nmaCombination.getNmaSet();
                List<NMA> sortedList = nmaSetFromCombnination.stream()
                        .sorted(Comparator.comparing(NMA::getNumber))
                        .collect(Collectors.toList());

                int lowerValue = sortedList.get(0).getNumber() + 1;
                int upperValue = sortedList.get(sortedList.size() - 1).getNumber() + 1;

                isUpdatingFromSlider = true;
                try {
                    modeRangeSlider.setLowerValue(lowerValue);
                } finally {
                    isUpdatingFromSlider = false;
                }
                isUpdatingFromSlider = true;
                try {
                    modeRangeSlider.setUpperValue(upperValue);
                } finally {
                    isUpdatingFromSlider = false;
                }

                isUpdatingFromSlider = true;
                try {
                    modeRangeLowerSpinner.setValue(lowerValue);
                } finally {
                    isUpdatingFromSlider = false;
                }
                isUpdatingFromSlider = true;
                try {
                    modeRangeUpperSpinner.setValue(upperValue);
                } finally {
                    isUpdatingFromSlider = false;
                }
            }
        });
    }

    public void refresh() {
        if (loading) {
            return;
        }
        refreshGUI();
        // Try to get the active structure. getSelectedStructure() returns null if several structures are active.
        Structure structure = getSelectedStructure();
        if (structure == null) {
            Set<Structure> candidates = nmaController.getSelectedStructuresFromFirst();
            if (candidates != null && !candidates.isEmpty()) {
                structure = findStructureWithActiveSeries(candidates);
            }
        }
        if (structure == null) {
            return;
        }
        // Store the currently plotted structure (even if it was derived via the candidate set).
        lastPlottedStructure = structure;
        setWindowTitle(structure.getName());
    }

    private void setWindowTitle(final String title) {
        if (title == null) {
            setName(Bundle.CTL_FluctuationTopComponent());
        } else {
            setName(Bundle.CTL_FluctuationTopComponent() + " (" + title + ")");
        }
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

    private void comparativeToggleButtonAction(boolean isSelected) {
        // Set the flag at the START of the entire operation
        nmaController.setComparativeModeTransitionFlag(true);
        try {

            //boolean isSelected = comparativeToggleButton.isSelected();
            nmaController.setIsComparativeModeFlucts(isSelected, true);

            // Retrieve the current main slider values.
            int currentLower = modeRangeSlider.getLowerValue();
            int currentUpper = modeRangeSlider.getUpperValue();

            if (isSelected) {
                // This call will update the ad-hoc slider (and spinners) in FluctuationTopComponent
                // and force the active combination (or single mode) override on all computed structures.
                handleComparativeModeSliderFinished(currentLower, currentUpper);

                // Explicitly mark the sync operation as coming from a toggle
                syncNMATopComponentForToggle(lastPlottedStructure, currentLower, currentUpper);
            } else {
                // When comparative mode is toggled off, simply sync the fluctuation slider from the main slider.
                nmaController.syncFluctuationTopComponent(currentLower, currentUpper);
            }

            SwingUtilities.invokeLater(() -> {
                nmaController.setIsComparativeToggleSyncing(false);

                this.refresh();
            });
            setGUIEnabled(true);

            SwingUtilities.invokeLater(() -> adjustLayoutForSize());
        } finally {
            // Clear the flag at the END of the entire operation
            nmaController.setComparativeModeTransitionFlag(false);
        }
    }

    private void syncNMATopComponentForToggle(Structure structure, int lowerValue, int upperValue) {
        NMATopComponent nmaTC = (NMATopComponent) WindowManager.getDefault().findTopComponent(NMATopComponent.UNIQUE_NAME);
        if (nmaTC != null && nmaTC.isOpened()) {
            nmaController.setIsComparativeToggleSyncing(true);
            nmaTC.syncComparativeSliderFromToggle(structure, lowerValue, upperValue);
            nmaTC.updateComparativeFeedback("Global comparative combination applied to all structures");
        }
    }

    /**
     * Stores the initial slider values for all structures in comparative mode.
     * This is used during workspace loading to initialize the slider state
     * without triggering any events.
     *
     * @param lowerValue The lower bound value to set for all structures
     * @param upperValue The upper bound value to set for all structures
     */
    public void storeInitialSliderValuesForAllStructures(int lowerValue, int upperValue) {
        LOG.info("storeInitialValuesForAllStructures called with [" + lowerValue + ", " + upperValue + "]");

        NMAController controller = Lookup.getDefault().lookup(NMAController.class);
        if (controller == null) {
            LOG.warn("NMAController is null in storeInitialValuesForAllStructures");
            return;
        }

        StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
        if (structureController == null) {
            LOG.warn("StructureController is null in storeInitialValuesForAllStructures");
            return;
        }

        int count = 0;
        for (Structure structure : structureController.getStructures()) {
            if (controller.hasFluctuationData(structure)) {
                initialLowerSliderValueMapByStruct.put(structure, lowerValue);
                initialUpperSliderValueMapByStruct.put(structure, upperValue);
                LOG.debug("  Stored values for structure " + structure.getName());
                count++;
            }
        }
        LOG.info("Stored initial values for " + count + " structures");

        // Sync with controller
        for (Structure structure : structureController.getStructures()) {
            if (controller.hasFluctuationData(structure)) {
                controller.setModeRangeSliderComparativeFluctsValue(structure, lowerValue, upperValue);
            }
        }
        LOG.info("Synced values with controller");
    }

    public HashMap<Structure, Integer> getInitialLowerSliderValueMapByStruct() {
        return initialLowerSliderValueMapByStruct;
    }

    public HashMap<Structure, Integer> getInitialUpperSliderValueMapByStruct() {
        return initialUpperSliderValueMapByStruct;
    }

    private boolean programmaticActivation = false;

    public void setProgrammaticActivation(boolean value) {
        this.programmaticActivation = value;
    }

    public boolean isFullyInComparativeMode() {
        // Check if we're truly in comparative mode (not just button selected)
        return comparativeMode && allStructModeSelPanel.isVisible();
    }

    /**
     * Programmatically activate comparative mode with specific slider values.
     * Used during workspace loading to restore comparative mode state.
     */
    public void activateComparativeMode(int lowerValue, int upperValue) {
        if (programmaticActivation) {
            LOG.info("Activating comparative mode programmatically with values [" + lowerValue + ", " + upperValue + "]");
        }

        // Set the slider to the correct values first
        withModeRangeSliderListenerDisabled(() -> {
            modeRangeSlider.setLowerValue(lowerValue);
            modeRangeSlider.setUpperValue(upperValue);
        });

        withLowerSpinnerListenerDisabled(() -> modeRangeLowerSpinner.setValue(lowerValue));
        withUpperSpinnerListenerDisabled(() -> modeRangeUpperSpinner.setValue(upperValue));

        // Now trigger the comparative mode action
        comparativeToggleButtonAction(true);
    }

    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        fluctuationPanel1 = new cz.caver.nma.gui.fluctuation.FluctuationPanel();
        newSelectionButton = new javax.swing.JButton();
        comparativeToggleButton = new javax.swing.JToggleButton();
        structuralAlignmentToggleButton = new javax.swing.JToggleButton();
        alignStructuresJButton = new javax.swing.JButton();
        multiSelectComboBox1 = new cz.caver.nma.gui.MultiSelectComboBox();
        jLabel1 = new javax.swing.JLabel();
        allStructModeSelPanel = new javax.swing.JPanel();
        modeRangeLowerSpinner = new javax.swing.JSpinner();
        modeRangeSlider = new cz.caver.gui.rangeslider.RangeSlider();
        modeRangeUpperSpinner = new javax.swing.JSpinner();

        setPreferredSize(new java.awt.Dimension(470, 400));

        org.openide.awt.Mnemonics.setLocalizedText(newSelectionButton, org.openide.util.NbBundle.getMessage(FluctuationTopComponent.class, "FluctuationTopComponent.newSelectionButton.text")); // NOI18N
        newSelectionButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                newSelectionButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(comparativeToggleButton, org.openide.util.NbBundle.getMessage(FluctuationTopComponent.class, "FluctuationTopComponent.comparativeToggleButton.text")); // NOI18N
        comparativeToggleButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                comparativeToggleButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(structuralAlignmentToggleButton, org.openide.util.NbBundle.getMessage(FluctuationTopComponent.class, "FluctuationTopComponent.structuralAlignmentToggleButton.text")); // NOI18N
        structuralAlignmentToggleButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                structuralAlignmentToggleButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(alignStructuresJButton, org.openide.util.NbBundle.getMessage(FluctuationTopComponent.class, "FluctuationTopComponent.alignStructuresJButton.text")); // NOI18N
        alignStructuresJButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                alignStructuresJButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jLabel1, org.openide.util.NbBundle.getMessage(FluctuationTopComponent.class, "FluctuationTopComponent.jLabel1.text")); // NOI18N

        allStructModeSelPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(FluctuationTopComponent.class, "FluctuationTopComponent.allStructModeSelPanel.border.title"))); // NOI18N
        allStructModeSelPanel.setToolTipText(org.openide.util.NbBundle.getMessage(FluctuationTopComponent.class, "FluctuationTopComponent.allStructModeSelPanel.toolTipText")); // NOI18N

        modeRangeLowerSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                modeRangeLowerSpinnerStateChanged(evt);
            }
        });

        modeRangeSlider.setMaximum(106);
        modeRangeSlider.setMinimum(7);
        modeRangeSlider.setLowerValue(7);
        modeRangeSlider.setUpperValue(33);
        modeRangeSlider.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                modeRangeSliderStateChanged(evt);
            }
        });
        modeRangeSlider.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                modeRangeSliderMousePressed(evt);
            }
        });

        modeRangeUpperSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                modeRangeUpperSpinnerStateChanged(evt);
            }
        });

        javax.swing.GroupLayout allStructModeSelPanelLayout = new javax.swing.GroupLayout(allStructModeSelPanel);
        allStructModeSelPanel.setLayout(allStructModeSelPanelLayout);
        allStructModeSelPanelLayout.setHorizontalGroup(
            allStructModeSelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, allStructModeSelPanelLayout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(modeRangeLowerSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(modeRangeSlider, javax.swing.GroupLayout.PREFERRED_SIZE, 226, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(modeRangeUpperSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );
        allStructModeSelPanelLayout.setVerticalGroup(
            allStructModeSelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(allStructModeSelPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(allStructModeSelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(modeRangeUpperSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(modeRangeSlider, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(modeRangeLowerSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(fluctuationPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(newSelectionButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jLabel1)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(multiSelectComboBox1, javax.swing.GroupLayout.PREFERRED_SIZE, 146, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(18, 18, 18)
                .addComponent(allStructModeSelPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(alignStructuresJButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(structuralAlignmentToggleButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(comparativeToggleButton)
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addContainerGap()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(newSelectionButton)
                            .addComponent(comparativeToggleButton)
                            .addComponent(structuralAlignmentToggleButton)
                            .addComponent(alignStructuresJButton)
                            .addComponent(multiSelectComboBox1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jLabel1)))
                    .addComponent(allStructModeSelPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 56, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(fluctuationPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, 385, Short.MAX_VALUE))
        );

        allStructModeSelPanel.getAccessibleContext().setAccessibleName(org.openide.util.NbBundle.getMessage(FluctuationTopComponent.class, "FluctuationTopComponent.allStructModeSelPanel.AccessibleContext.accessibleName")); // NOI18N
        allStructModeSelPanel.getAccessibleContext().setAccessibleDescription(org.openide.util.NbBundle.getMessage(FluctuationTopComponent.class, "FluctuationTopComponent.allStructModeSelPanel.AccessibleContext.accessibleDescription")); // NOI18N
    }// </editor-fold>//GEN-END:initComponents

    private void newSelectionButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_newSelectionButtonActionPerformed
        List<GlobalSelection> activeSelections = selectionController.getActiveSelections();
        if (activeSelections == null && activeSelections.isEmpty()) {
            return;
        }

        fluctuationPanel1.createSelection(false);
    }//GEN-LAST:event_newSelectionButtonActionPerformed

    private void comparativeToggleButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_comparativeToggleButtonActionPerformed
        comparativeToggleButtonAction(comparativeToggleButton.isSelected());
    }//GEN-LAST:event_comparativeToggleButtonActionPerformed

    private void structuralAlignmentToggleButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_structuralAlignmentToggleButtonActionPerformed
        if (structuralAlignmentToggleButton.isSelected()) {
            nmaController.setIsStructuralAlignmentToggle(true);
        } else {
            nmaController.setIsStructuralAlignmentToggle(false);
        }
    }//GEN-LAST:event_structuralAlignmentToggleButtonActionPerformed

    private void alignStructuresJButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_alignStructuresJButtonActionPerformed
        Set<Structure> selectedStructSet = nmaController.getSelectedStructuresFromFirst();
        List<Structure> structList = structureController.getStructures();

        List<Structure> filteredSelectedStructList = structList.stream()
                .filter(s -> selectedStructSet.contains(s)).collect(Collectors.toList());

        if (filteredSelectedStructList.contains(null) || filteredSelectedStructList.size() <= 1) {
            Dialogs.showMessageDialog("No or too few active selected structures were found.\n Please, try again.",
                    "Selected Structures Alignment",
                    NotifyDescriptor.ERROR_MESSAGE);
            return;
        }

        // Infom the controller that hte button state has changed
        Boolean currenButtonState = nmaController.isAlignStructuresToggleButtonState();
        nmaController.setAlignStructuresToggleButtonState(!currenButtonState);

        // Store the selected structures which are being aligned
        List<Integer> indicesList = filteredSelectedStructList.stream().map(s -> structList.indexOf(s)).collect(Collectors.toList());
        nmaController.storeSelectedStructuresForAlignment(indicesList, filteredSelectedStructList);

        for (Iterator<Structure> it = filteredSelectedStructList.iterator(); it.hasNext();) {
            Structure struc = it.next();
            structureController.lockStructureRead(struc);
        }

        try {
            // Run mustang multiple structure alignment and the actual visual structure alignment
            nmaController.applyMustangMultipleStructureAlignment(filteredSelectedStructList)
                    .whenComplete((r, t) -> {
                        // either fnished or failed, re-enable all GUI components
                        WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true));
                    });
        } catch (Exception ex) {
            throw new NullPointerException(ex.getMessage());
        } finally {
            // TODO Better manage the exceptions?
            for (Iterator<Structure> it = filteredSelectedStructList.iterator(); it.hasNext();) {
                Structure struc = it.next();
                structureController.unlockStructureRead(struc);
            }
        }
    }//GEN-LAST:event_alignStructuresJButtonActionPerformed

    private void modeRangeSliderStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_modeRangeSliderStateChanged
        if (isUpdatingFromSlider) {
            return;
        }
        try {
            isUpdatingFromSlider = true;

            int lowerValue = modeRangeSlider.getLowerValue();
            int upperValue = modeRangeSlider.getUpperValue();

            updateSpinnersFromSliderIfNecessary(lowerValue, upperValue);

            boolean isAdjusting = modeRangeSlider.getValueIsAdjusting();

            if (!wasAdjusting && isAdjusting) {
                // User just started dragging
                if (nmaController.isComparativeModeFlucts) {
                    storeInitialValuesForAllStructures(lowerValue, upperValue);
                } else {
                    Structure structure = getSelectedStructure();
                    if (structure != null) {
                        initialLowerSliderValueMapByStruct.put(structure, lowerValue);
                        initialUpperSliderValueMapByStruct.put(structure, upperValue);
                    }
                }
            } else if (wasAdjusting && !isAdjusting) {
                // User just finished dragging
                if (nmaController.isComparativeModeFlucts) {
                    handleComparativeModeSliderFinished(lowerValue, upperValue);
                }
            }
            wasAdjusting = isAdjusting;
        } finally {
            isUpdatingFromSpinner = false;
            isUpdatingFromSlider = false;
        }
    }//GEN-LAST:event_modeRangeSliderStateChanged

    private void modeRangeSliderMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_modeRangeSliderMousePressed
        Structure selectedStructure = getSelectedStructure();
        if (selectedStructure == null) {
            return;
        }
        // Record the initial values at the start of interaction
        initialLowerSliderValueMapByStruct.put(selectedStructure, this.modeRangeSlider.getLowerValue());
        initialUpperSliderValueMapByStruct.put(selectedStructure, this.modeRangeSlider.getUpperValue());
    }//GEN-LAST:event_modeRangeSliderMousePressed

    private void modeRangeLowerSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_modeRangeLowerSpinnerStateChanged
        // If the spinner is being updated programmatically, skip
        if (isUpdatingFromSpinner || !nmaController.isComparativeModeFlucts) {
            return;
        }

        // We'll store the final values here
        final AtomicInteger lowerVal = new AtomicInteger();
        final AtomicInteger upperVal = new AtomicInteger();

        // We'll track whether we want to finalize after resetting flags
        boolean doFinalize = false;

        try {
            isUpdatingFromSpinner = true;

            // 1) Read the spinners
            lowerVal.set((Integer) modeRangeLowerSpinner.getValue());
            upperVal.set((Integer) modeRangeUpperSpinner.getValue());

            // Fix out-of-range
            if (lowerVal.get() > upperVal.get()) {
                lowerVal.set(upperVal.get());
                modeRangeLowerSpinner.setValue(lowerVal.get());
            }

            // 2) Update the slider if necessary
            if (modeRangeSlider.getLowerValue() != lowerVal.get()) {
                withLowerSpinnerListenerDisabled(() -> modeRangeSlider.setLowerValue(lowerVal.get()));
            }

            // 3) Decide if we want to finalize a continuous selection
            //    We'll do that if:
            //     - the slider is not adjusting
            //     - we are in comparative mode
            //     - AND we are NOT in the middle of a programmatic update (isUpdatingFromSlider)
            //         e.g. from activeNMACombinationsChanged bounding a discontinuous combo
            if (!modeRangeSlider.getValueIsAdjusting()
                    && !isUpdatingFromSlider) {
                doFinalize = true;
            }

        } finally {
            // 4) Reset flags
            isUpdatingFromSlider = false;
            isUpdatingFromSpinner = false;
        }

        // 5) Actually finalize after flags are cleared,
        //    but only if doFinalize==true
        if (doFinalize) {
            handleComparativeModeSliderFinished(lowerVal.get(), upperVal.get());
        }
    }//GEN-LAST:event_modeRangeLowerSpinnerStateChanged

    private void modeRangeUpperSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_modeRangeUpperSpinnerStateChanged
        // If the spinner is being updated programmatically, skip
        if (isUpdatingFromSpinner || !nmaController.isComparativeModeFlucts) {
            return;
        }

        // We'll store the final values here
        AtomicInteger lowerVal = new AtomicInteger();
        AtomicInteger upperVal = new AtomicInteger();

        // We'll track whether we want to finalize after resetting flags
        boolean doFinalize = false;

        try {
            isUpdatingFromSpinner = true;

            // 1) Read the spinners
            lowerVal.set((Integer) modeRangeLowerSpinner.getValue());
            upperVal.set((Integer) modeRangeUpperSpinner.getValue());

            // Fix out-of-range
            if (upperVal.get() < lowerVal.get()) {
                upperVal.set(lowerVal.get());
                modeRangeUpperSpinner.setValue(upperVal.get());
            }

            // 2) Update the slider if necessary
            if (modeRangeSlider.getUpperValue() != upperVal.get()) {
                withUpperSpinnerListenerDisabled(() -> modeRangeSlider.setUpperValue(upperVal.get()));
            }

            // 3) Decide if we want to finalize a continuous selection
            //    We'll do that if:
            //     - the slider is not adjusting
            //     - we are in comparative mode
            //     - AND we are NOT in the middle of a programmatic update (isUpdatingFromSlider)
            //         e.g. from activeNMACombinationsChanged bounding a discontinuous combo
            if (!modeRangeSlider.getValueIsAdjusting()
                    && !isUpdatingFromSlider) {
                doFinalize = true;
            }

        } finally {
            // 4) Reset flags
            isUpdatingFromSlider = false;
            isUpdatingFromSpinner = false;
        }

        // 5) Actually finalize after flags are cleared,
        //    but only if doFinalize==true
        if (doFinalize) {
            handleComparativeModeSliderFinished(lowerVal.get(), upperVal.get());
        }
    }//GEN-LAST:event_modeRangeUpperSpinnerStateChanged

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton alignStructuresJButton;
    private javax.swing.JPanel allStructModeSelPanel;
    private javax.swing.JToggleButton comparativeToggleButton;
    private cz.caver.nma.gui.fluctuation.FluctuationPanel fluctuationPanel1;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JSpinner modeRangeLowerSpinner;
    private cz.caver.gui.rangeslider.RangeSlider modeRangeSlider;
    private javax.swing.JSpinner modeRangeUpperSpinner;
    private cz.caver.nma.gui.MultiSelectComboBox multiSelectComboBox1;
    private javax.swing.JButton newSelectionButton;
    private javax.swing.JToggleButton structuralAlignmentToggleButton;
    // End of variables declaration//GEN-END:variables

    public void withModeRangeSliderListenerDisabled(Runnable action) {
        ChangeListener[] changeListeners = modeRangeSlider.getChangeListeners();
        // Remove all change listeners
        for (ChangeListener listener : changeListeners) {
            modeRangeSlider.removeChangeListener(listener);
        }
        try {
            action.run();
        } finally {
            // Re-add all change listeners
            for (ChangeListener listener : changeListeners) {
                modeRangeSlider.addChangeListener(listener);
            }
        }
    }

    public void withLowerSpinnerListenerDisabled(Runnable action) {
        ChangeListener[] changeListeners = modeRangeLowerSpinner.getChangeListeners();
        // Remove all change listeners
        for (ChangeListener listener : changeListeners) {
            modeRangeLowerSpinner.removeChangeListener(listener);
        }
        try {
            action.run();
        } finally {
            // Re-add all change listeners
            for (ChangeListener listener : changeListeners) {
                modeRangeLowerSpinner.addChangeListener(listener);
            }
        }
    }

    public void withUpperSpinnerListenerDisabled(Runnable action) {
        ChangeListener[] changeListeners = modeRangeUpperSpinner.getChangeListeners();
        // Remove all change listeners
        for (ChangeListener listener : changeListeners) {
            modeRangeUpperSpinner.removeChangeListener(listener);
        }
        try {
            action.run();
        } finally {
            // Re-add all change listeners
            for (ChangeListener listener : changeListeners) {
                modeRangeUpperSpinner.addChangeListener(listener);
            }
        }
    }

    private void updateSpinnersFromSliderIfNecessary(int lowerValue, int upperValue) {
        try {
            //==================================================================
            // TODO Important deactivation here
            //==================================================================
            isUpdatingFromSpinner = true;
            if ((Integer) modeRangeLowerSpinner.getValue() != lowerValue) {
                modeRangeLowerSpinner.setValue(lowerValue);
            }
            if ((Integer) modeRangeUpperSpinner.getValue() != upperValue) {
                modeRangeUpperSpinner.setValue(upperValue);
            }
        } finally {
            isUpdatingFromSpinner = false;
        }
    }

    private void storeInitialValuesForAllStructures(int lowerValue, int upperValue) {
        structureController.getStructures().stream()
                .filter(s -> {
                    Map<NMA, Map<Residue, Double>> fluctMap = nmaController.getFluctMapRawByMode(s);
                    return fluctMap != null && !fluctMap.isEmpty();
                })
                .forEach(structure -> {
                    initialLowerSliderValueMapByStruct.put(structure, lowerValue);
                    initialUpperSliderValueMapByStruct.put(structure, upperValue);
                });
    }

    @Override
    public void onComparativeModeDeactivated() {
        // If user toggles out of comparative mode, update the slider.
        Structure activeStructure = getSelectedStructure();
        Set<Structure> structureSet = nmaController.getSelectedStructuresFromFirst();
        if (activeStructure != null) {
            restoreComparativeSliderFromMainSliderGUIState(activeStructure);
        } else if (structureSet != null && !structureSet.isEmpty()) {
            Structure activeStructureFromSet = structureSet.iterator().next();
            restoreComparativeSliderFromMainSliderGUIState(activeStructureFromSet);
        }

        // Determine the active structure (using candidates if necessary)
        if (activeStructure == null && structureSet != null && !structureSet.isEmpty()) {
            activeStructure = structureSet.iterator().next();
        }

        // Restore the persistent chain selection for the active structure from backup.
        if (activeStructure != null && backupPersistentChainSelectionByStruct.containsKey(activeStructure)) {
            persistentChainSelectionByStruct.put(activeStructure,
                    new HashSet<>(backupPersistentChainSelectionByStruct.get(activeStructure)));
        }

        // Clear the global state and backup.
        globalActiveChains.clear();
        backupPersistentChainSelectionByStruct.clear();
        initialLowerSliderValueMapByStruct.clear();
        initialUpperSliderValueMapByStruct.clear();
        refresh();
    }

    private void restoreComparativeSliderFromMainSliderGUIState(Structure activeStructure) {
        GUIState st = nmaController.getGuiStateByStruct(activeStructure);
        if (st != null && nmaController.getFluctMapRawByMode(activeStructure) != null
                && !nmaController.getFluctMapRawByMode(activeStructure).isEmpty()) {
            // e.g. restore the previous slider range from that state
            int oldLower = st.getModeRangeSliderValueLower();
            int oldUpper = st.getModeRangeSliderValueUpper();

            isUpdatingFromSlider = true;
            try {
                modeRangeSlider.setLowerValue(oldLower);
                modeRangeSlider.setUpperValue(oldUpper);

                nmaController.setModeRangeSliderComparativeFluctsValue(activeStructure,
                        oldLower, oldUpper);

                modeRangeLowerSpinner.setValue(oldLower);
                modeRangeUpperSpinner.setValue(oldUpper);
            } finally {
                isUpdatingFromSlider = false;
            }
        }
    }

    private void handleComparativeModeSliderFinished(int lowerValue, int upperValue) {
        boolean wasHandling = isHandlingCombinationChange;
        isHandlingCombinationChange = true;
        try {
            // Get all computed structures (only those with fluctuation data)
            Set<Structure> computedStructs = structureController.getStructures().stream()
                    .filter(nmaController::hasFluctuationData)
                    .collect(Collectors.toSet());
            if (computedStructs == null || computedStructs.size() < 2) {
                return;
            }

            // Identify the source structure and combination
            Structure sourceStructure = null;
            Set<Structure> selectedStructsFromFirst = nmaController.getSelectedStructuresFromFirst();
            if (selectedStructsFromFirst != null && !selectedStructsFromFirst.isEmpty()) {
                sourceStructure = findStructureWithActiveSeries(selectedStructsFromFirst);
            }
            if (sourceStructure == null) {
                sourceStructure = nmaController.getSelectedStructure();
            }

            NMACombination sourceCombination = sourceStructure != null
                    ? nmaController.getActiveCombinationByStruct(sourceStructure) : null;
            NMA sourceMode = sourceStructure != null
                    ? nmaController.getActiveModeByStruct(sourceStructure) : null;

            // Delegate the propagation to the controller
            boolean propagated = false;
            if (sourceCombination != null) {
                propagated = nmaController.propagateModePatternsInComparativeMode(
                        sourceStructure, sourceCombination, null, lowerValue, upperValue, false);
            } else if (sourceMode != null) {
                propagated = nmaController.propagateModePatternsInComparativeMode(
                        sourceStructure, null, sourceMode, lowerValue, upperValue, false);
            } else {
                // No source pattern - use slider range for all structures
                propagated = nmaController.propagateModePatternsInComparativeMode(
                        null, null, null, lowerValue, upperValue, false);
            }

            // Only refresh UI if propagation succeeded
            if (propagated) {
                SwingUtilities.invokeLater(() -> {
                    fluctuationPanel1.recomputeDataset(true);

                    if (!isUpdatingFromOtherComponent) {
                        NMATopComponent nmaTC = (NMATopComponent) WindowManager.getDefault().findTopComponent(NMATopComponent.UNIQUE_NAME);
                        if (nmaTC != null && nmaTC.isOpened()) {
                            nmaTC.syncComparativeSliderFromController(lastPlottedStructure, lowerValue, upperValue);
                            nmaTC.updateComparativeFeedback("Global comparative combination applied to all structures");
                        }
                    }

                    refresh();
                });
            }
        } finally {
            isHandlingCombinationChange = wasHandling;
        }
    }

    public int getModeRangeSliderValueLower() {
        return ((int) this.modeRangeSlider.getLowerValue());
    }

    public int getModeRangeSliderValueUpper() {
        return ((int) this.modeRangeSlider.getUpperValue());
    }

    /**
     * Resets all container panels and disables all GUI components.
     */
    private void refreshGUI() {
        // window title with current structure is cleared
        setWindowTitle(null);

        // comparativeMode
        allStructModeSelPanel.setVisible(comparativeMode);

        setGUIEnabled(false);

        revalidate();
    }

    private void setGUIEnabled(boolean enabled) {
        Structure activeStructure = getSelectedStructure();
        Set<Structure> muldipleStructureSet = nmaController.getSelectedStructuresFromFirst();

        if (activeStructure == null && muldipleStructureSet == null) {
            if (comparativeToggleButton != null && structuralAlignmentToggleButton != null
                    && alignStructuresJButton != null) {
                comparativeToggleButton.setEnabled(false);
                structuralAlignmentToggleButton.setEnabled(false);
                alignStructuresJButton.setEnabled(false);
                newSelectionButton.setEnabled(false);
            }
            return;
        }

        // Update other controls
        if (muldipleStructureSet != null
                && comparativeToggleButton != null && structuralAlignmentToggleButton != null
                && alignStructuresJButton != null) {

            boolean multipleSlectedStructures = muldipleStructureSet.size() > 1;
            boolean multipleStructures = structureController.getStructureCount() > 1;

            structuralAlignmentToggleButton.setEnabled(
                    (nmaController.getReturnAlignment() != null
                    && !nmaController.getReturnAlignment().isEmpty()
                    && multipleStructures)
                    || structuralAlignmentToggleButton.isSelected()
            );

            boolean isAnyFluctuationComputed = muldipleStructureSet.stream()
                    .anyMatch(s -> nmaController.getFluctMapRawByMode(s) != null
                    && !nmaController.getFluctMapRawByMode(s).isEmpty());

            comparativeToggleButton.setEnabled(
                    (multipleStructures && ((activeStructure != null
                    && nmaController.getFluctMapRawByMode(activeStructure) != null
                    && !nmaController.getFluctMapRawByMode(activeStructure).isEmpty())
                    || (isAnyFluctuationComputed)))
                    || (comparativeToggleButton.isSelected() && activeStructure != null));

            alignStructuresJButton.setEnabled(
                    multipleSlectedStructures && nmaController.isAlignmentButtonActivable()
            );

            newSelectionButton.setEnabled(
                    selectionController.getSelections().size() >= 1
            //&& structureController.getStructureCount() >= 1
            //&& fluctuationPanel1.globalSelection == null
            );
        }

        List<String> availableChains = getAvailableChains();
        if (!availableChains.equals(multiSelectComboBox1.getItems())) {
            multiSelectComboBox1.setItems(availableChains);
        }
        List<String> selectedItems = new ArrayList<>();
        if (nmaController.isComparativeModeFlucts) {
            // In comparative mode, both available items and the selection are global.
            if (globalActiveChains.isEmpty()) {
                globalActiveChains.addAll(availableChains);
            }
            selectedItems.addAll(globalActiveChains);
        } else {
            // Non-comparative mode: use the persistent selection for the currently active (plotted) structure.
            Structure active = getSelectedStructure();
            if (active == null) {
                Set<Structure> candidates = nmaController.getSelectedStructuresFromFirst();
                if (candidates != null && !candidates.isEmpty()) {
                    active = findStructureWithActiveSeries(candidates);
                }
            }
            if (active != null) {
                Set<String> persistent = persistentChainSelectionByStruct.get(active);
                if (persistent == null) {
                    // No persistent selection exists, select all available chains
                    selectedItems.addAll(availableChains);
                } else {
                    // Get previously selected chains that are still available
                    List<String> validPersistentChains = availableChains.stream()
                            .filter(persistent::contains)
                            .collect(Collectors.toList());

                    // Find newly available chains that weren't in the persistent selection
                    List<String> newChains = availableChains.stream()
                            .filter(chain -> !persistent.contains(chain))
                            .collect(Collectors.toList());

                    // Add valid persistent chains
                    selectedItems.addAll(validPersistentChains);

                    // If there are new chains, automatically include them and update persistent map
                    if (!newChains.isEmpty()) {
                        selectedItems.addAll(newChains);
                        // Update the persistent map to include new chains
                        persistent.addAll(newChains);
                    }
                }
            } else {
                selectedItems.clear();
                multiSelectComboBox1.setEnabled(false);
            }
        }
        multiSelectComboBox1.setSelectedItems(selectedItems);
    }

    /**
     * Calculate appropriate slider bounds from a combination. This handles both
     * continuous and discontinuous combinations.
     *
     * @param combination The combination to analyze
     * @return int array with [lowerBound, upperBound]
     */
    private int[] calculateBoundsFromCombination(NMACombination combination) {
        if (combination == null || combination.getNmaSet() == null || combination.getNmaSet().isEmpty()) {
            // Return current slider values as fallback
            return new int[]{modeRangeSlider.getLowerValue(), modeRangeSlider.getUpperValue()};
        }

        List<NMA> modes = new ArrayList<>(combination.getNmaSet());
        modes.sort(Comparator.comparingInt(NMA::getNumber));

        // Set bounds to encompass the entire combination
        int lowerBound = modes.get(0).getNumber() + 1;
        int upperBound = modes.get(modes.size() - 1).getNumber() + 1;

        return new int[]{lowerBound, upperBound};
    }

    @Override
    public void structureAdded(StructureEvent e) {
        nmaController.setIsAlignmentButtonActivable(true);
        refresh();
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        refresh();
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
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        if (!isOpened() || structures == null || structures.isEmpty()) {
            refresh();
            return;
        }

        java.awt.EventQueue.invokeLater(() -> {
            Structure addingStructure = structures.size() == 1 ? structures.get(0) : null;

            if (addingStructure == null || (nmaController.getSelectedStructure() == null
                    && structureController.getActiveStructureCount() == 0)) {
                refresh();
                return;
            }

            // Key difference: In comparative mode, we need to ensure we maintain the global selection
            // even when switching between structures
            if (nmaController.isComparativeModeFlucts()) {
                // Update max value for new structure
                setMaxModeValueToSliderAndLabel(addingStructure);

                // CRITICAL FIX: Always look at the currently active mode/combination for this structure
                // rather than the stored slider values which might be outdated
                // First check for a real mode/combination
                NMACombination activeComb = nmaController.getActiveCombinationByStruct(addingStructure);
                NMA activeMode = nmaController.getActiveModeByStruct(addingStructure);

                if (activeComb != null) {
                    // Calculate bounds from the active combination
                    List<Integer> modeNumbers = activeComb.getNmaSet().stream()
                            .map(nma -> nma.getNumber() + 1)
                            .collect(Collectors.toList());

                    if (!modeNumbers.isEmpty()) {
                        int localMin = Collections.min(modeNumbers);
                        int localMax = Collections.max(modeNumbers);

                        // Just update the local UI to match without triggering propagation
                        isUpdatingFromOtherComponent = true;
                        try {
                            modeRangeSlider.setLowerValue(localMin);
                            modeRangeSlider.setUpperValue(localMax);
                            modeRangeLowerSpinner.setValue(localMin);
                            modeRangeUpperSpinner.setValue(localMax);
                        } finally {
                            isUpdatingFromOtherComponent = false;
                        }
                    }
                } else if (activeMode != null) {
                    // Single mode case
                    int modeNumber = activeMode.getNumber() + 1;

                    // Just update the local UI to match without triggering propagation
                    isUpdatingFromOtherComponent = true;
                    try {
                        modeRangeSlider.setLowerValue(modeNumber);
                        modeRangeSlider.setUpperValue(modeNumber);
                        modeRangeLowerSpinner.setValue(modeNumber);
                        modeRangeUpperSpinner.setValue(modeNumber);
                    } finally {
                        isUpdatingFromOtherComponent = false;
                    }
                } else {
                    // Fallback: try to read from slider value maps but only if we can't get active data
                    Integer lowerValue = initialLowerSliderValueMapByStruct.get(addingStructure);
                    Integer upperValue = initialUpperSliderValueMapByStruct.get(addingStructure);

                    if (lowerValue != null && upperValue != null) {
                        // Use an alternative method that doesn't trigger handleComparativeModeSliderFinished
                        isUpdatingFromOtherComponent = true;
                        try {
                            modeRangeSlider.setLowerValue(lowerValue);
                            modeRangeSlider.setUpperValue(upperValue);
                            modeRangeLowerSpinner.setValue(lowerValue);
                            modeRangeUpperSpinner.setValue(upperValue);
                        } finally {
                            isUpdatingFromOtherComponent = false;
                        }
                    }
                }
            } else {
                // Non-comparative mode logic (unchanged)
                initialLowerSliderValueMapByStruct.put(addingStructure, modeRangeSlider.getLowerValue());
                initialUpperSliderValueMapByStruct.put(addingStructure, modeRangeSlider.getUpperValue());

                // re-activate the comparative jToggle button if necessary
                if (comparativeToggleButton.isSelected()
                        && nmaController.getFluctMapRawByMode(addingStructure) != null
                        && !nmaController.getFluctMapRawByMode(addingStructure).isEmpty()) {
                    comparativeToggleButtonAction(comparativeToggleButton.isSelected());
                }
            }

            refresh();
            repaint();
        });
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        SwingUtilities.invokeLater(() -> {
            refresh();
        });
    }

    @Override
    public void onComparativeModeActivated() {
        if (!comparativeMode) {
            comparativeMode = true;
        }

        List<Structure> allComputedStructureList = structureController.getStructures().stream()
                .filter(s -> nmaController.getFluctMapRawByMode(s) != null
                && !nmaController.getFluctMapRawByMode(s).isEmpty())
                .collect(Collectors.toList());

        // Backup each structure’s persistent chain selection.
        for (Structure s : allComputedStructureList) {
            Set<String> persistent = persistentChainSelectionByStruct.get(s);
            if (persistent == null) {
                // If no persistent selection exists, use the computed chains for that structure.
                persistent = new HashSet<>(getAvailableChainsForStructure(s));
            }
            backupPersistentChainSelectionByStruct.put(s, new HashSet<>(persistent));
        }

        // Build global active chains as the union of persistent selections.
        globalActiveChains.clear();
        for (Structure s : allComputedStructureList) {
            Set<String> persistent = persistentChainSelectionByStruct.get(s);
            if (persistent != null) {
                globalActiveChains.addAll(persistent);
            }
        }

        // Determine which structure’s main slider range to use.
        // Try to get the active structure. getSelectedStructure() returns null if several structures are active.
        Structure structure = getSelectedStructure();
        if (structure == null) {
            Set<Structure> candidates = nmaController.getSelectedStructuresFromFirst();
            if (candidates != null && !candidates.isEmpty()) {
                structure = findStructureWithActiveSeries(candidates);
            }
        }
        if (structure == null) {
            refresh();
            return;
        }

        Map.Entry<Integer, Integer> mainSliderRange = nmaController.getModeRangeSliderValue(structure);
        if (mainSliderRange == null) {
            refresh();
            return;
        }
        int mainLower = mainSliderRange.getKey();
        int mainUpper = mainSliderRange.getValue();

        isUpdatingFromSlider = true;
        isUpdatingFromSpinner = true;
        try {
            modeRangeSlider.setLowerValue(mainLower);
            modeRangeSlider.setUpperValue(mainUpper);
            modeRangeLowerSpinner.setValue(mainLower);
            modeRangeUpperSpinner.setValue(mainUpper);
        } finally {
            isUpdatingFromSlider = false;
            isUpdatingFromSpinner = false;
        }

        // Rebuild combos/modes for comparative mode.
        handleComparativeModeSliderFinished(mainLower, mainUpper);
        refresh();
    }

    @Override
    public void onStructuralAlignmentModeActivated() {
        setGUIEnabled(true);
    }

    @Override
    public void onStructuresAlignmentComputed() {
        setGUIEnabled(true);
        if (nmaController.getReturnAlignment() != null
                && !nmaController.getReturnAlignment().isEmpty()) {
            nmaController.setIsAlignmentButtonActivable(false);
        }
    }

    @Override
    public void activeSelectionsAdded(Collection<GlobalSelection> selections) {
        setGUIEnabled(true);
    }

    @Override
    public void activeSelectionsRemoved(Collection<GlobalSelection> selections) {
        setGUIEnabled(true);
    }

    @Override
    public void selectionAdded(GlobalSelection selection) {
        setGUIEnabled(true);
    }

    @Override
    public void selectionRemoved(GlobalSelection selection) {
        setGUIEnabled(true);
    }

    @Override
    public void selectionPropertiesChanged(GlobalSelection selection) {
        setGUIEnabled(true);
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void onWorkspaceSaveStarted() {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void onWorkspaceSaveFinished() {
        loading = false;

        // SKIP the problematic slider update if we're in comparative mode
        // because we'll programmatically activate it properly right after
        if (!nmaController.isComparativeModeFlucts()) {
            // Only set max mode value for single-structure mode
            // Comparative mode will be handled by programmatic activation
            setMaxModeValueToSliderAndLabel(nmaController.getSelectedStructure());
        }

        // Skip the slider update loop if we're about to do programmatic activation
        if (!nmaController.isComparativeModeFlucts() || !programmaticActivation) {
            for (Structure structure : structureController.getStructures()) {
                if (nmaController.getLatestCompletedNMAResultByStructure(structure).isPresent()) {
                    int lowerValue = nmaController.getModeRangeSliderValue(structure).getKey();
                    int upperValue = nmaController.getModeRangeSliderValue(structure).getValue();

                    SwingUtilities.invokeLater(() -> {
                        modeRangeSlider.setLowerValue(lowerValue);
                        modeRangeSlider.setUpperValue(upperValue);
                    });
                }
            }
        }

        // Set button states without triggering events - ONLY if component is opened
        if (isOpened()) {
            comparativeToggleButton.setSelected(nmaController.isComparativeModeFlucts());
            structuralAlignmentToggleButton.setSelected(nmaController.isAlignStructuresToggleButtonState());
            nmaController.setIsStructuralAlignmentToggle(nmaController.isAlignStructuresToggleButtonState());

            SwingUtilities.invokeLater(() -> this.refresh());
        }
        // If not opened, the button states will be restored when componentOpened() is called
    }

    @Override
    public void onWorkspaceLoadStarted() {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void onWorkspaceLoadFinished() {
        loading = false;

        // SKIP the problematic slider update if we're in comparative mode
        // because we'll programmatically activate it properly right after
        if (!nmaController.isComparativeModeFlucts()) {
            // Only set max mode value for single-structure mode
            // Comparative mode will be handled by programmatic activation
            setMaxModeValueToSliderAndLabel(nmaController.getSelectedStructure());
        }

        // Skip the slider update loop if we're about to do programmatic activation
        if (!nmaController.isComparativeModeFlucts() || !programmaticActivation) {
            for (Structure structure : structureController.getStructures()) {
                if (nmaController.getLatestCompletedNMAResultByStructure(structure).isPresent()) {
                    int lowerValue = nmaController.getModeRangeSliderValue(structure).getKey();
                    int upperValue = nmaController.getModeRangeSliderValue(structure).getValue();

                    SwingUtilities.invokeLater(() -> {
                        modeRangeSlider.setLowerValue(lowerValue);
                        modeRangeSlider.setUpperValue(upperValue);
                    });
                }
            }
        }

        // Set button states without triggering events
        comparativeToggleButton.setSelected(nmaController.isComparativeModeFlucts());
        structuralAlignmentToggleButton.setSelected(nmaController.isAlignStructuresToggleButtonState());
        nmaController.setIsStructuralAlignmentToggle(nmaController.isAlignStructuresToggleButtonState());

        SwingUtilities.invokeLater(() -> this.refresh());
    }

    @Override
    public void onFluctuationsComputed(List<Structure> structureList) {
        if (structureList == null || structureList.isEmpty()) {
            return;
        }

        if (structureList.size() > 1) {
            // In comparative mode, handle all structures
            for (Structure struct : structureList) {
                // Check if we already have slider values for this structure
                Map.Entry<Integer, Integer> existingValues = nmaController.getModeRangeSliderComparativeFluctsValue(struct);

                if (existingValues != null) {
                    // Use existing values if available
                    initialLowerSliderValueMapByStruct.put(struct, existingValues.getKey());
                    initialUpperSliderValueMapByStruct.put(struct, existingValues.getValue());
                } else {
                    // Initialize with current slider values for new computations
                    int spinnerValue = (Integer) modeRangeUpperSpinner.getValue();
                    int lowerValue = (Integer) modeRangeLowerSpinner.getValue();
                    nmaController.setModeRangeSliderComparativeFluctsValue(struct, lowerValue, spinnerValue);
                }
            }
            handleComparativeModeFluctuations(structureList);
        } else {
            // In single mode, only handle the active structure
            Structure activeStructure = structureList.get(0);
            if (activeStructure != null && structureList.contains(activeStructure)) {
                // Similarly check for existing values
                Map.Entry<Integer, Integer> existingValues
                        = nmaController.getModeRangeSliderComparativeFluctsValue(activeStructure);

                if (existingValues != null) {
                    // Use existing values if available
                    initialLowerSliderValueMapByStruct.put(activeStructure, existingValues.getKey());
                    initialUpperSliderValueMapByStruct.put(activeStructure, existingValues.getValue());
                } else {
                    int spinnerValue = (Integer) modeRangeUpperSpinner.getValue();
                    int lowerValue = (Integer) modeRangeLowerSpinner.getValue();
                    nmaController.setModeRangeSliderComparativeFluctsValue(activeStructure, lowerValue, spinnerValue);
                }
                handleSingleModeFluctuations(activeStructure);
            }
        }

        refresh();
    }

    private void handleComparativeModeFluctuations(List<Structure> structureList) {
        // Get unique chain identifiers across all structures that have computed fluctuations
        Set<String> allChainIds = new LinkedHashSet<>();

        for (Structure structure : structureList) {
            List<String> computedChains = nmaController.getTempComputedForChainListByStruct(structure);
            if (computedChains != null) {
                allChainIds.addAll(computedChains);
            }
        }

        // Convert to list maintaining order
        List<String> initialChains = new ArrayList<>(allChainIds);

        if (!initialChains.isEmpty()) {
            // Update UI and trigger selection change
            if (!initialChains.equals(multiSelectComboBox1.getItems())) {
                multiSelectComboBox1.setItems(initialChains);
            }

            // Preserve existing selections that are still valid
            List<String> currentSelections = multiSelectComboBox1.getSelectedItems();
            List<String> validSelections = currentSelections.stream()
                    .filter(initialChains::contains)
                    .collect(Collectors.toList());

            // If no valid selections remain, select all available chains
            if (validSelections.isEmpty()) {
                validSelections = initialChains;
            }

            multiSelectComboBox1.setSelectedItems(validSelections);
            onChainSelectionChanged(validSelections);

            // FIX: Remove focus from the combo box to prevent blue highlight
            SwingUtilities.invokeLater(() -> {
                multiSelectComboBox1.setFocusable(false);
                SwingUtilities.invokeLater(() -> {
                    multiSelectComboBox1.setFocusable(true);
                });
                // Transfer focus to the fluctuation panel
                fluctuationPanel1.requestFocusInWindow();
            });
        }
    }

    private void handleSingleModeFluctuations(Structure structure) {
        // Get chain identifiers for single structure
        List<String> computedChains = nmaController.getTempComputedForChainListByStruct(structure);
        List<String> initialChains = computedChains != null
                ? new ArrayList<>(computedChains) : Collections.emptyList();

        if (!initialChains.isEmpty()) {
            // Update UI and trigger selection change
            if (!initialChains.equals(multiSelectComboBox1.getItems())) {
                multiSelectComboBox1.setItems(initialChains);
            }

            // Preserve existing selections that are still valid
            List<String> currentSelections = multiSelectComboBox1.getSelectedItems();
            List<String> validSelections = currentSelections.stream()
                    .filter(initialChains::contains)
                    .collect(Collectors.toList());

            // If no valid selections remain, select all available chains
            if (validSelections.isEmpty()) {
                validSelections = initialChains;
            }

            multiSelectComboBox1.setSelectedItems(validSelections);
            onChainSelectionChanged(validSelections);

            // FIX: Remove focus from the combo box to prevent blue highlight
            SwingUtilities.invokeLater(() -> {
                multiSelectComboBox1.setFocusable(false);
                SwingUtilities.invokeLater(() -> {
                    multiSelectComboBox1.setFocusable(true);
                });
                // Transfer focus to the fluctuation panel
                fluctuationPanel1.requestFocusInWindow();
            });
        }
    }

    // Main resize handler
    private void adjustLayoutForSize() {
        // Don't use the isResizing flag to block - instead, use time-based throttling
        long currentTime = System.currentTimeMillis();

        // Store the target width for processing
        targetWidth = this.getWidth();

        // If we're already processing or it's too soon, just update the target
        if (currentTime - lastResizeTime < RESIZE_THROTTLE_MS) {
            // Schedule a deferred update to catch the final size
            scheduleSmoothResize();
            return;
        }

        lastResizeTime = currentTime;

        // Process the resize immediately on the EDT
        if (SwingUtilities.isEventDispatchThread()) {
            performSmoothLayoutAdjustment();
        } else {
            SwingUtilities.invokeLater(this::performSmoothLayoutAdjustment);
        }
    }

// New method for smooth timer-based updates
    private void scheduleSmoothResize() {
        if (smoothResizeTimer != null) {
            smoothResizeTimer.stop();
        }

        smoothResizeTimer = new Timer(RESIZE_THROTTLE_MS, e -> {
            if (targetWidth > 0 && targetWidth < Integer.MAX_VALUE) {
                performSmoothLayoutAdjustment();
            }
        });
        smoothResizeTimer.setRepeats(false);
        smoothResizeTimer.start();
    }

// Replace performLayoutAdjustment() with this improved version
    private void performSmoothLayoutAdjustment() {
        int width = targetWidth > 0 ? targetWidth : this.getWidth();

        // Only check for invalid widths
        if (width <= 0 || width >= Integer.MAX_VALUE) {
            return;
        }

        // Don't block concurrent adjustments - use a flag just for state tracking
        if (isAdjustingComponents) {
            // Schedule another attempt shortly
            scheduleSmoothResize();
            return;
        }

        isAdjustingComponents = true;

        try {
            boolean isComparativeMode = comparativeToggleButton != null
                    && comparativeToggleButton.isSelected();

            if (!isComparativeMode) {
                handleNonComparativeResizeImproved(width);
            } else {
                handleComparativeResizeImproved(width);
            }

        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            isAdjustingComponents = false;
        }
    }

// Improved comparative resize handler without focus juggling
    private void handleComparativeResizeImproved(int width) {
        if (allStructModeSelPanel == null) {
            return;
        }

        // Make sure panel is visible
        if (!allStructModeSelPanel.isVisible()) {
            allStructModeSelPanel.setVisible(true);
        }

        // Calculate available space
        int fixedControlsWidth = calculateFixedControlsWidth();
        int availableForSlider = width - fixedControlsWidth - 50;

        // Determine if we need to change layout mode (with hysteresis)
        SliderLayout targetLayout = determineLayoutWithHysteresis(availableForSlider);

        // Batch all component updates together
        boolean layoutChanged = false;

        if (targetLayout != currentSliderLayout) {
            switchToLayoutImproved(targetLayout, availableForSlider);
            currentSliderLayout = targetLayout;
            layoutChanged = true;
        } else {
            // Continuously adjust size within current layout
            adjustSizeWithinCurrentLayoutImproved(availableForSlider);
        }

        // Adjust combo box size
        adjustComboBoxDynamicallyImproved(width, availableForSlider);

        // Single revalidation at the end
        if (layoutChanged) {
            SwingUtilities.invokeLater(() -> {
                allStructModeSelPanel.revalidate();
                allStructModeSelPanel.repaint();
            });
        }
    }

// Improved non-comparative resize handler
    private void handleNonComparativeResizeImproved(int width) {
        if (allStructModeSelPanel != null) {
            allStructModeSelPanel.setVisible(false);
        }

        currentSliderLayout = SliderLayout.HORIZONTAL_NORMAL;

        // Dynamic combo box sizing for non-comparative mode
        int comboWidth;
        if (width > 900) {
            comboWidth = 200;
        } else if (width > 700) {
            comboWidth = 160;
        } else if (width > 500) {
            comboWidth = 130;
        } else {
            comboWidth = 100;
        }

        setComboBoxWidthImproved(comboWidth);
    }

// Improved combo box width setter without focus juggling
    private void setComboBoxWidthImproved(int width) {
        if (multiSelectComboBox1 != null) {
            Dimension size = new Dimension(width, multiSelectComboBox1.getPreferredSize().height);

            // Update all size constraints at once
            multiSelectComboBox1.setPreferredSize(size);
            multiSelectComboBox1.setMaximumSize(size);
            multiSelectComboBox1.setMinimumSize(new Dimension(60, size.height));

            // Don't manipulate focus during resize
        }
    }

// Improved size adjustment within current layout
    private void adjustSizeWithinCurrentLayoutImproved(int availableWidth) {
        if (allStructModeSelPanel == null || modeRangeSlider == null) {
            return;
        }

        Dimension sliderSize = null;
        Dimension panelSize = null;

        switch (currentSliderLayout) {
            case HORIZONTAL_NORMAL:
                int sliderWidth = Math.min(400, Math.max(200, availableWidth - 120));
                sliderSize = new Dimension(sliderWidth, 25);
                panelSize = new Dimension(sliderWidth + 120, 35);
                break;

            case HORIZONTAL_COMPACT:
                sliderWidth = Math.min(200, Math.max(120, availableWidth - 100));
                sliderSize = new Dimension(sliderWidth, 22);
                panelSize = new Dimension(sliderWidth + 100, 30);
                break;

            case VERTICAL:
                sliderWidth = Math.min(180, Math.max(100, availableWidth - 20));
                sliderSize = new Dimension(sliderWidth, 20);
                panelSize = new Dimension(Math.max(160, sliderWidth + 20), 50);
                break;

            case ULTRA_COMPACT:
                sliderWidth = Math.min(120, Math.max(80, availableWidth - 30));
                sliderSize = new Dimension(sliderWidth, 18);
                panelSize = new Dimension(Math.max(130, sliderWidth + 30), 45);
                break;
        }

        // Apply sizes if calculated
        if (sliderSize != null && panelSize != null) {
            modeRangeSlider.setPreferredSize(sliderSize);
            modeRangeSlider.setMaximumSize(new Dimension(sliderSize.width + 50, sliderSize.height));

            allStructModeSelPanel.setPreferredSize(panelSize);
            allStructModeSelPanel.setMaximumSize(new Dimension(panelSize.width + 50, panelSize.height));
        }
    }

// Improved layout switching without excessive revalidation
    private void switchToLayoutImproved(SliderLayout layout, int availableWidth) {
        switch (layout) {
            case HORIZONTAL_NORMAL:
                useHorizontalSliderLayoutImproved(availableWidth);
                break;
            case HORIZONTAL_COMPACT:
                useCompactSliderLayoutImproved(availableWidth);
                break;
            case VERTICAL:
                useVerticalSliderLayoutImproved(availableWidth);
                break;
            case ULTRA_COMPACT:
                useUltraCompactLayoutImproved(availableWidth);
                break;
        }
    }

// Improved horizontal layout setup
    private void useHorizontalSliderLayoutImproved(int availableWidth) {
        if (allStructModeSelPanel == null) {
            return;
        }

        allStructModeSelPanel.removeAll();
        allStructModeSelPanel.setLayout(new BoxLayout(allStructModeSelPanel, BoxLayout.X_AXIS));

        int sliderWidth = Math.min(400, Math.max(200, availableWidth - 120));

        // Set component sizes
        modeRangeLowerSpinner.setPreferredSize(new Dimension(50, 25));
        modeRangeUpperSpinner.setPreferredSize(new Dimension(50, 25));
        modeRangeSlider.setPreferredSize(new Dimension(sliderWidth, 25));

        // Add components
        allStructModeSelPanel.add(Box.createHorizontalStrut(5));
        allStructModeSelPanel.add(modeRangeLowerSpinner);
        allStructModeSelPanel.add(Box.createHorizontalStrut(5));
        allStructModeSelPanel.add(modeRangeSlider);
        allStructModeSelPanel.add(Box.createHorizontalStrut(5));
        allStructModeSelPanel.add(modeRangeUpperSpinner);

        // Set panel size
        int panelWidth = sliderWidth + 120;
        allStructModeSelPanel.setPreferredSize(new Dimension(panelWidth, 35));
        allStructModeSelPanel.setMaximumSize(new Dimension(panelWidth + 50, 35));
    }

    private void adjustComboBoxDynamicallyImproved(int totalWidth, int availableForSlider) {
        if (multiSelectComboBox1 == null) {
            return;
        }

        int comboWidth;
        if (currentSliderLayout == SliderLayout.ULTRA_COMPACT) {
            comboWidth = 80;
        } else if (currentSliderLayout == SliderLayout.VERTICAL) {
            comboWidth = Math.min(120, Math.max(80, availableForSlider / 2));
        } else if (currentSliderLayout == SliderLayout.HORIZONTAL_COMPACT) {
            comboWidth = Math.min(140, Math.max(100, totalWidth / 5));
        } else {
            // HORIZONTAL_NORMAL
            if (totalWidth > 1000) {
                comboWidth = 200;
            } else if (totalWidth > 800) {
                comboWidth = 170;
            } else if (totalWidth > 600) {
                comboWidth = 140;
            } else {
                comboWidth = 120;
            }
        }

        setComboBoxWidthImproved(comboWidth);
    }

// Update the ComponentListener in initResponsiveLayout()
    private void initResponsiveLayout() {
        this.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                // Direct call without the problematic isResizing check
                adjustLayoutForSize();
            }

            @Override
            public void componentShown(ComponentEvent e) {
                adjustLayoutForSize();
            }
        });

        // Clean up any existing timers when closing
        this.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentHidden(ComponentEvent e) {
                cleanupTimers();
            }
        });

        if (comparativeToggleButton != null) {
            comparativeToggleButton.addActionListener(e -> {
                SwingUtilities.invokeLater(() -> {
                    currentSliderLayout = SliderLayout.HORIZONTAL_NORMAL;
                    adjustLayoutForSize();
                });
            });
        }

        // Initial layout adjustment
        SwingUtilities.invokeLater(this::adjustLayoutForSize);
    }

// Helper method to clean up timers
    private void cleanupTimers() {
        if (resizeTimer != null) {
            resizeTimer.stop();
            resizeTimer = null;
        }
        if (smoothResizeTimer != null) {
            smoothResizeTimer.stop();
            smoothResizeTimer = null;
        }
    }

// Override componentClosed to ensure cleanup
    @Override
    protected void componentClosed() {
        super.componentClosed();
        cleanupTimers();
    }

// Simplified versions of the other layout methods
    private void useCompactSliderLayoutImproved(int availableWidth) {
        if (allStructModeSelPanel == null) {
            return;
        }

        allStructModeSelPanel.removeAll();
        allStructModeSelPanel.setLayout(new BoxLayout(allStructModeSelPanel, BoxLayout.X_AXIS));

        int sliderWidth = Math.min(200, Math.max(120, availableWidth - 100));

        modeRangeLowerSpinner.setPreferredSize(new Dimension(45, 22));
        modeRangeUpperSpinner.setPreferredSize(new Dimension(45, 22));
        modeRangeSlider.setPreferredSize(new Dimension(sliderWidth, 22));

        allStructModeSelPanel.add(Box.createHorizontalStrut(3));
        allStructModeSelPanel.add(modeRangeLowerSpinner);
        allStructModeSelPanel.add(Box.createHorizontalStrut(3));
        allStructModeSelPanel.add(modeRangeSlider);
        allStructModeSelPanel.add(Box.createHorizontalStrut(3));
        allStructModeSelPanel.add(modeRangeUpperSpinner);

        int panelWidth = sliderWidth + 100;
        allStructModeSelPanel.setPreferredSize(new Dimension(panelWidth, 30));
        allStructModeSelPanel.setMaximumSize(new Dimension(panelWidth + 30, 30));
    }

    private void useVerticalSliderLayoutImproved(int availableWidth) {
        if (allStructModeSelPanel == null) {
            return;
        }

        allStructModeSelPanel.removeAll();
        allStructModeSelPanel.setLayout(new BorderLayout(2, 2));

        JPanel spinnerPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 3, 0));
        spinnerPanel.setOpaque(false);

        int sliderWidth = Math.min(180, Math.max(100, availableWidth - 20));

        modeRangeLowerSpinner.setPreferredSize(new Dimension(45, 20));
        modeRangeUpperSpinner.setPreferredSize(new Dimension(45, 20));
        modeRangeSlider.setPreferredSize(new Dimension(sliderWidth, 20));

        spinnerPanel.add(modeRangeLowerSpinner);
        spinnerPanel.add(new JLabel("-"));
        spinnerPanel.add(modeRangeUpperSpinner);

        allStructModeSelPanel.add(spinnerPanel, BorderLayout.NORTH);
        allStructModeSelPanel.add(modeRangeSlider, BorderLayout.CENTER);

        int panelWidth = Math.max(160, sliderWidth + 20);
        allStructModeSelPanel.setPreferredSize(new Dimension(panelWidth, 50));
        allStructModeSelPanel.setMaximumSize(new Dimension(panelWidth + 20, 50));
    }

    private void useUltraCompactLayoutImproved(int availableWidth) {
        if (allStructModeSelPanel == null) {
            return;
        }

        allStructModeSelPanel.removeAll();
        allStructModeSelPanel.setLayout(new BorderLayout(1, 1));

        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 2, 0));
        topPanel.setOpaque(false);

        int sliderWidth = Math.min(120, Math.max(80, availableWidth - 30));

        modeRangeLowerSpinner.setPreferredSize(new Dimension(40, 18));
        modeRangeUpperSpinner.setPreferredSize(new Dimension(40, 18));
        modeRangeSlider.setPreferredSize(new Dimension(sliderWidth, 18));

        JLabel miniLabel = new JLabel("M:");
        miniLabel.setFont(miniLabel.getFont().deriveFont(10f));
        topPanel.add(miniLabel);
        topPanel.add(modeRangeLowerSpinner);
        topPanel.add(modeRangeUpperSpinner);

        allStructModeSelPanel.add(topPanel, BorderLayout.NORTH);
        allStructModeSelPanel.add(modeRangeSlider, BorderLayout.CENTER);

        int panelWidth = Math.max(130, sliderWidth + 30);
        allStructModeSelPanel.setPreferredSize(new Dimension(panelWidth, 45));
        allStructModeSelPanel.setMaximumSize(new Dimension(panelWidth + 20, 45));
    }

    private SliderLayout determineLayoutWithHysteresis(int availableWidth) {
        switch (currentSliderLayout) {
            case HORIZONTAL_NORMAL:
                if (availableWidth < 350) {
                    return SliderLayout.HORIZONTAL_COMPACT;
                }
                return SliderLayout.HORIZONTAL_NORMAL;

            case HORIZONTAL_COMPACT:
                if (availableWidth > 420) {
                    return SliderLayout.HORIZONTAL_NORMAL;
                } else if (availableWidth < 220) {
                    return SliderLayout.VERTICAL;
                }
                return SliderLayout.HORIZONTAL_COMPACT;

            case VERTICAL:
                if (availableWidth > 280) {
                    return SliderLayout.HORIZONTAL_COMPACT;
                } else if (availableWidth < 120) {
                    return SliderLayout.ULTRA_COMPACT;
                }
                return SliderLayout.VERTICAL;

            case ULTRA_COMPACT:
                if (availableWidth > 180) {
                    return SliderLayout.VERTICAL;
                }
                return SliderLayout.ULTRA_COMPACT;

            default:
                if (availableWidth > 380) {
                    return SliderLayout.HORIZONTAL_NORMAL;
                } else if (availableWidth > 250) {
                    return SliderLayout.HORIZONTAL_COMPACT;
                } else if (availableWidth > 150) {
                    return SliderLayout.VERTICAL;
                } else {
                    return SliderLayout.ULTRA_COMPACT;
                }
        }
    }

    private int calculateFixedControlsWidth() {
        int width = 0;

        if (newSelectionButton != null && newSelectionButton.isShowing()) {
            width += newSelectionButton.getWidth() > 0
                    ? newSelectionButton.getWidth()
                    : newSelectionButton.getPreferredSize().width;
        }
        if (jLabel1 != null && jLabel1.isShowing()) {
            width += jLabel1.getWidth() > 0
                    ? jLabel1.getWidth() + 20
                    : jLabel1.getPreferredSize().width + 20;
        }
        if (multiSelectComboBox1 != null && multiSelectComboBox1.isShowing()) {
            width += multiSelectComboBox1.getWidth() > 0
                    ? multiSelectComboBox1.getWidth()
                    : multiSelectComboBox1.getPreferredSize().width;
        }
        if (alignStructuresJButton != null && alignStructuresJButton.isShowing()) {
            width += alignStructuresJButton.getWidth() > 0
                    ? alignStructuresJButton.getWidth()
                    : alignStructuresJButton.getPreferredSize().width;
        }
        if (structuralAlignmentToggleButton != null && structuralAlignmentToggleButton.isShowing()) {
            width += structuralAlignmentToggleButton.getWidth() > 0
                    ? structuralAlignmentToggleButton.getWidth()
                    : structuralAlignmentToggleButton.getPreferredSize().width;
        }
        if (comparativeToggleButton != null && comparativeToggleButton.isShowing()) {
            width += comparativeToggleButton.getWidth() > 0
                    ? comparativeToggleButton.getWidth()
                    : comparativeToggleButton.getPreferredSize().width;
        }

        width += 60;

        return width;
    }

    public JSpinner getModeRangeLowerSpinner() {
        return modeRangeLowerSpinner;
    }

    public RangeSlider getModeRangeSlider() {
        return modeRangeSlider;
    }

    public JSpinner getModeRangeUpperSpinner() {
        return modeRangeUpperSpinner;
    }

    public JPanel getAllStructModeSelPanel() {
        return allStructModeSelPanel;
    }

    public FluctuationPanel getFluctuationPanel() {
        return fluctuationPanel1;
    }

    @Override
    public void setVisible(boolean visible) {
        super.setVisible(visible);
        if (visible) {
            SwingUtilities.invokeLater(() -> adjustLayoutForSize());
        }
    }

// If you want even smoother resizing, you can also override open() and close()
    @Override
    public void open() {
        super.open();
        SwingUtilities.invokeLater(() -> {
            adjustLayoutForSize();
        });
    }

    @Override
    public void nmaResultAdded(NMAEvent e) {
        if (!isOpened()) {
            return;
        }

        Structure structure = e.getStructure();
        if (structure == null) {
            refresh();
            return;
        }

        boolean isFromWorkspace = nmaController.isGlobalLoadingFromWorkspace();

        java.awt.EventQueue.invokeLater(() -> {
            nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {

                if (!isFromWorkspace) {
                    // Only execute this block when NOT loading from workspace
                    Structure selectedStructure = getSelectedStructure();
                    if (structure.equals(selectedStructure)) {
                        // Original logic for matching structures when not loading from workspace
                        setMaxModeValueToSliderAndLabel(structure);
                    }
                }

                refresh();
            });
            revalidate();
            repaint();
        });
    }

    @Override
    public void nmaResultRemoved(NMAEvent e) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void nmaRemoved(NMAEvent e) {
        throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void activeNMAsChanged(NMAEvent e) {
        // 1. Ensure this top component is open
        if (!this.isOpened()) {
            return;
        }

        // 2. Identify the structure that triggered the event
        final Structure struct = e.getStructure();
        if (struct == null) {
            return;
        }

        // 3. Check if we have exactly one active mode for that structure
        final NMA singleMode = nmaController.getActiveModeByStruct(struct);

        // If there's exactly one mode selected (no combination):
        if (singleMode != null && comparativeMode) {
            // 4. Retrieve the integer mode index from singleMode
            //    For example, if NMA has a method getModeNumber() that returns 1-based or 0-based.
            //    Suppose getModeNumber() returns 1-based.
            int modeNumber = singleMode.getNumber() + 1;

            // 5. Temporarily disable local slider events so we don't push changes upstream
            // 6. Set the local slider/spinners to reflect this single mode
            //    If getModeNumber() is already 1-based, we can use it directly.
            isUpdatingFromSlider = true;
            try {
                modeRangeSlider.setLowerValue(modeNumber);
            } finally {
                isUpdatingFromSlider = false;
            }
            isUpdatingFromSlider = true;
            try {
                modeRangeSlider.setUpperValue(modeNumber);
            } finally {
                isUpdatingFromSlider = false;
            }

            nmaController.setModeRangeSliderComparativeFluctsValue(struct,
                    modeNumber, modeNumber);

            isUpdatingFromSlider = true;
            try {
                modeRangeLowerSpinner.setValue(modeNumber);
            } finally {
                isUpdatingFromSlider = false;
            }
            isUpdatingFromSlider = true;
            try {
                modeRangeUpperSpinner.setValue(modeNumber);
            } finally {
                isUpdatingFromSlider = false;
            }

            // 7. Update the fluctuation chart
            //    a) Single-structure mode => re-plot just the active structure
            //    b) Comparative mode => re-plot all structures
            //if (comparativeMode) {
            // 4) Now update your local UI in one pass (ex: refresh the chart, re-plot, etc.)
            SwingUtilities.invokeLater(() -> {
                // If you have a JList or chart that needs the new combination data, do that here
                // For example:
                // for (Structure s : structures) {
                //     updateFluctuationListSelFromSlider(s, ...);
                // }
                fluctuationPanel1.recomputeDataset(true);
                refresh();
            });
            //}
        }
        // else if multiple modes or a combination is active, we do nothing special here
    }

    @Override
    public void activeNMASetsChanged() {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void refreshNMAResultEvent(NMAEvent e
    ) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public IDataType getDataType() {
        return null;
    }

    @Override
    public void onDatasetReplaced(IDataType visType, IDataset<? extends IDataItem_OLD> dataset
    ) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void onFluctuationsChanged(Structure structures
    ) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void activeNMACombinationsChanged(NMACombinationEvent e) {
        // 1) Skip if not in comparative mode
        if (!comparativeMode) {
            return;
        }

        // 2) Skip if we're already in the middle of a combo change
        if (isHandlingCombinationChange) {
            return;
        }

        // 3) Skip if main slider code is the source (avoid double sync)
        if (nmaController.isComingFromMainSlider()) {
            return;
        }

        // Set the flag to prevent re-entry
        isHandlingCombinationChange = true;

        try {
            // 4) Identify the structure and combination
            final Structure s = e.getStructure();
            if (s == null) {
                return;
            }

            final NMACombination comb = e.getNMACombination();
            if (comb == null) {
                return;
            }

            // 5) Extract min and max mode number from the combination's set
            List<Integer> modeNumbers = comb.getNmaSet().stream()
                    .map(nma -> nma.getNumber() + 1)
                    .collect(Collectors.toList());

            if (modeNumbers.isEmpty()) {
                return;
            }

            int localMin = Collections.min(modeNumbers);
            int localMax = Collections.max(modeNumbers);

            // 6) Update local slider/spinner values WITHOUT triggering events
            isUpdatingFromSlider = true;
            isUpdatingFromSpinner = true;
            try {
                modeRangeSlider.setLowerValue(localMin);
                modeRangeSlider.setUpperValue(localMax);
                modeRangeLowerSpinner.setValue(localMin);
                modeRangeUpperSpinner.setValue(localMax);
            } finally {
                isUpdatingFromSlider = false;
                isUpdatingFromSpinner = false;
            }

            // 7) Propagate the combination to all structures SYNCHRONOUSLY
            //    This ensures all structure states are updated BEFORE we recompute the chart
            if (comparativeMode) {
                try {
                    // Update feedback in NMATopComponent if not already coming from there
                    if (!isUpdatingFromOtherComponent) {
                        NMATopComponent nmaTC = (NMATopComponent) WindowManager.getDefault()
                                .findTopComponent(NMATopComponent.UNIQUE_NAME);
                        if (nmaTC != null && nmaTC.isOpened()) {
                            nmaTC.updateComparativeFeedback(
                                    "Global comparative combination applied to all structures");
                        }
                    }

                    // Propagate combination to all structures
                    // This is SYNCHRONOUS - it completes before we continue
                    nmaController.propagateModePatternsInComparativeMode(
                            s, // Source structure
                            comb, // Source combination (may be discontinuous)
                            null, // No source mode
                            localMin, // Lower bound
                            localMax, // Upper bound
                            false // Don't update source structure again
                    );

                    // Small delay to ensure all state updates have propagated through listeners
                    // This is necessary because some listeners may update asynchronously
                    Thread.sleep(10);

                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    LOG.warn("Interrupted while waiting for combination propagation", ex);
                } catch (Exception ex) {
                    LOG.error("Error propagating combination in comparative mode", ex);
                }
            }

            // 8) Now schedule the chart update on the EDT
            //    At this point, all structure states should be correct
            SwingUtilities.invokeLater(() -> {
                try {
                    // Recompute the dataset with the updated combination
                    // The debouncing in recomputeDataset will prevent cascading calls
                    fluctuationPanel1.recomputeDataset(true);

                    // Refresh the UI
                    refresh();

                } catch (Exception ex) {
                    LOG.error("Error updating fluctuation chart after combination change", ex);
                }
            });

        } catch (Exception ex) {
            LOG.error("Error in activeNMACombinationsChanged", ex);
        } finally {
            // Always reset the flag, even if an exception occurred
            isHandlingCombinationChange = false;
        }
    }

    @Override
    public void activeNMACombinationSetsChanged() {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void nmaBatchProcessingComplete() {
        if (!isOpened()) {
            return;
        }

        boolean isFromWorkspace = nmaController.isGlobalLoadingFromWorkspace();

        java.awt.EventQueue.invokeLater(() -> {
            nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {

                if (isFromWorkspace) {
                    // Only execute this block when loading from workspace
                    Set<NMAFluctuationResult> nmaFluctuationResults = nmaController.getAllStructureWithFluctuationResult();

                    for (NMAFluctuationResult fluctResult : nmaFluctuationResults) {
                        Structure structure = fluctResult.getStructure();

                        if (structure != null) {
                            // structure logic for matching structures when not loading from workspace
                            setMaxModeValueToSliderAndLabel(structure);
                        }
                    }
                }

                refresh();
            });
            revalidate();
            repaint();
        });
    }
}
