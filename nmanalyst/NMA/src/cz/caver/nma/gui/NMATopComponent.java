package cz.caver.nma.gui;

import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.log.Log;
import com.caversoft.log.SeverityLevel;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.SelectionListener;
import cz.caver.nma.CorrelationComputationManager;
import cz.caver.nma.CorrelationToggleSyncManager;
import cz.caver.nma.NMACombinationEvent;
import cz.caver.nma.NMACombinationListener;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMAEvent;
import cz.caver.nma.NMAListener;
import cz.caver.nma.SynchronizationManager;
import static cz.caver.nma.gui.OpenModeFileWizardAction.showOpenWizard;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.gui.fluctuation.FluctuationTopComponent;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.renderer.NMACorrelationListener;
import cz.caver.nma.renderer.NMAFluctuationListener;
import cz.caver.nma.renderer.NMARenderingType;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.StructureRenderingEvent;
import cz.caver.visualization.IDataType;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.DatasetEventListener;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.WorkspaceStateListener;
import cz.visitlab.gui.molecule.structure.StructurePanel;
import cz.visitlab.gui.molecule.structure.StructureTopComponent;
import cz.visitlab.renderer.events.IStructureRenderingListener;
import cz.visitlab.structure.controller.IStructureActivityListener;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.event.InputEvent;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.DefaultListSelectionModel;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JSpinner;
import javax.swing.ListModel;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.ChangeListener;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.text.NumberFormatter;
import net.tascalate.concurrent.Promise;
import net.tascalate.concurrent.Promises;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.tuple.Pair;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.util.Cancellable;
import org.openide.util.Lookup;
import org.openide.util.NbBundle;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * The normal mode analysis example top component.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@TopComponent.Description(preferredID = NMATopComponent.UNIQUE_NAME, iconBase = "resources/logo-GEAR-2.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "settings", openAtStartup = false, position = 10)
@ActionID(category = "Window", id = "#PACKAGE_NMATopComponent" + "." + NMATopComponent.UNIQUE_NAME)
@ActionReferences({
    @ActionReference(path = "Menu/NMA", position = 5, separatorAfter = 6),
    @ActionReference(path = "Toolbars/Computation", position = 5)})
@TopComponent.OpenActionRegistration(displayName = "#CTL_NMATopComponent", preferredID = NMATopComponent.UNIQUE_NAME)
@NbBundle.Messages({
    "CTL_NMATopComponent=Normal Mode Analysis",
    "HINT_NMATopComponent=Normal Mode Analysis",
    "PACKAGE_NMATopComponent=cz.caver.nma.gui"
})
public class NMATopComponent extends TopComponent implements NMAListener, NMACombinationListener, StructureListener, IStructureActivityListener, StructureModificationListener,
        WorkspaceStateListener, IStructureRenderingListener, TunnelListener, SelectionListener, DatasetEventListener, ItemListener,
        NMACorrelationListener, NMAFluctuationListener {

    /**
     * The unique name under which this top component is registered in the
     * window manager.
     */
    public final static String UNIQUE_NAME = "NMATopComponent";
    private final StructureController structureController;
    private final NMAController nmaController;
    private RenderManager renderManager;
    protected final TunnelController tunnelController;
    protected final SelectionController selectionController;
    protected final WorkspaceController workspaceController;
    protected final StructureColorController structureColorController;

    /**
     * The default model for nma combo box.
     */
    protected final DefaultListModel<String> chainListModel = new DefaultListModel<>();
    protected final DefaultListModel<String> chainCompSelListModel = new DefaultListModel<>();
    protected final DefaultListModel<NMA> allAvailableModeListModel = new DefaultListModel<>();
    protected final DefaultListModel<NMA> nmaListSelModel = new DefaultListModel<>();

    protected final DefaultListModel<NMA> testListSelModel = new DefaultListModel<>();

    protected HashMap<Structure, boolean[]> enabledFlagsChainByStruct = new HashMap<>();
    protected HashMap<Structure, Integer> maxModeValueByStruct = new HashMap<>();

    /**
     * The default model for selection combo box *
     */
    public final DefaultComboBoxModel<GlobalSelection> selectionComboBoxModel = new DefaultComboBoxModel<>();

    /**
     * Flag indicating workspace is loading.
     */
    private boolean loading = false;
    private AtomicBoolean isTopComponentInit = new AtomicBoolean(false);
    /**
     * Constructs and initializes this top component with default settings.
     */
    private ModeTrajectory modeTrajectoryTest = null;

    private boolean advancedSettings = false;
    private static final Log log = new Log(NMATopComponent.class);

    private final ListSelectionListener mySelectionListener;
    private final ListSelectionListener testListSelSelectionListener;

    private volatile boolean ctrlPressed = false; // Thread-safe flag to track CTRL key state
    private volatile boolean isUpdatingList = false;
    private volatile boolean isUpdatingTestList = false;
    private volatile boolean isHandlingCombinationChange = false;

    private volatile boolean isUpdatingFromOtherComponent = false;

    // Flags to prevent cyclical updates
    private boolean isUpdatingFromSpinner = false;
    private boolean isUpdatingFromSlider = false;
    private boolean wasAdjusting = false;

    private Map<Structure, List<String>> structureChainCache = new HashMap<>();
    private Map<String, Set<Structure>> chainStructureMapping = new HashMap<>();

    private final Map<Structure, Long> lastUIUpdateTime = new ConcurrentHashMap<>();
    private static final long UI_UPDATE_THRESHOLD_MS = 250; // Minimum time between UI updates
    private ScheduledExecutorService debounceExecutor;
    private ScheduledFuture<?> pendingTrajectoryTask;
    private final long DEBOUNCE_DELAY_MS = 300; // Delay before executing the last actio

    /**
     * Tracks structure panels that have been disabled for computation
     */
    private final ConcurrentHashMap<Structure, Long> disabledStructurePanelsTimestamp = new ConcurrentHashMap<>();

    /**
     * Configuration flags for automatic fluctuation computation
     */
    private static final boolean AUTO_COMPUTE_FLUCTUATIONS = true;
    private static final boolean AUTO_APPLY_FLUCTUATION_COLORING = true;

    /**
     * Tracking for dual-phase computation (NMA + Fluctuation)
     */
    private static class DualComputationState {

        volatile boolean nmaCompleted = false;
        volatile boolean fluctuationAttempted = false;
        volatile boolean fluctuationCompleted = false;
        volatile Exception fluctuationError = null;
        final Object lock = new Object();

        /**
         * Check if all computation phases are complete (success or failure)
         */
        synchronized boolean isFullyComplete() {
            return nmaCompleted && (fluctuationCompleted || fluctuationError != null || !AUTO_COMPUTE_FLUCTUATIONS);
        }

        /**
         * Check if ready for fluctuation computation
         */
        synchronized boolean isReadyForFluctuation() {
            return nmaCompleted && !fluctuationAttempted && AUTO_COMPUTE_FLUCTUATIONS;
        }

        /**
         * Get completion percentage for progress tracking
         */
        synchronized double getCompletionPercentage() {
            if (!nmaCompleted) {
                return 0.0;
            }
            if (!AUTO_COMPUTE_FLUCTUATIONS) {
                return 1.0;
            }
            if (fluctuationCompleted || fluctuationError != null) {
                return 1.0;
            }
            return 0.5; // NMA done, fluctuation pending
        }
    }

    /**
     * Flag to prevent manual fluctuation toggle during auto-computation
     */
    private volatile boolean autoFluctuationInProgress = false;

    /**
     * Update the fluctuation toggle button state for a structure Uses a flag to
     * prevent recursive listener triggers
     */
    private volatile boolean updatingToggleButton = false;

    // Track which structures are in auto-computation workflow
    private final Set<Structure> structuresInAutoComputation = Collections.synchronizedSet(new HashSet<>());

    @Override
    public void nmaBatchProcessingComplete() {

    }

    /**
     * Structure Computation Manager - ensures only one computation per
     * structure at a time
     */
    private static class StructureComputationManager {

        private final ConcurrentMap<Structure, Object> locks = new ConcurrentHashMap<>();
        private final ConcurrentMap<Structure, Boolean> activeComputations = new ConcurrentHashMap<>();
        private final ConcurrentMap<Structure, Long> lastComputationTime = new ConcurrentHashMap<>();
        private static final long DEBOUNCE_DELAY_MS = 500; // Prevent clicking more than twice per second

        /**
         * Tries to acquire the computation lock for a structure
         *
         * @param structure The structure to lock for computation
         * @return true if the lock was acquired, false otherwise
         */
        public boolean tryStartComputation(Structure structure) {
            if (structure == null) {
                return false;
            }

            // Get or create lock object for this structure
            Object lock = locks.computeIfAbsent(structure, k -> new Object());

            // Check debounce time first (outside the lock for efficiency)
            long now = System.currentTimeMillis();
            Long lastTime = lastComputationTime.get(structure);
            if (lastTime != null && now - lastTime < DEBOUNCE_DELAY_MS) {
                return false;
            }

            // Try to acquire the lock
            synchronized (lock) {
                // Double-check if computation is already active
                if (Boolean.TRUE.equals(activeComputations.get(structure))) {
                    return false;
                }

                // Mark computation as active and update timestamp
                activeComputations.put(structure, Boolean.TRUE);
                lastComputationTime.put(structure, now);
                return true;
            }
        }

        /**
         * Releases the computation lock for a structure
         *
         * @param structure The structure to release the lock for
         */
        public void endComputation(Structure structure) {
            if (structure == null) {
                return;
            }

            Object lock = locks.get(structure);
            if (lock != null) {
                synchronized (lock) {
                    activeComputations.put(structure, Boolean.FALSE);
                }
            }
        }
    }

// Create a singleton instance
    private static final StructureComputationManager computationManager = new StructureComputationManager();

    /**
     * O(n) complexity, consider refactoring for large set of Modes
     */
    public static <T> T getElementAtIndexFromLinkedSet(Set<T> set, int index) {
        // Check if the index is out of bounds
        if (index < 0 || index >= set.size()) {
            throw new IndexOutOfBoundsException("Index: " + index + ", Size: " + set.size());
        }

        int i = 0;
        Iterator<T> iterator = set.iterator();
        while (iterator.hasNext()) {
            T element = iterator.next();
            if (i == index) {
                return element;
            }
            i++;
        }

        // This should never happen because we've checked the index bounds
        throw new AssertionError("Should not reach here");
    }

    public static <T> int getIndexOfElementInLinkedSet(Set<T> set, T targetElement) {
        int index = 0;
        for (T element : set) {
            if (element.equals(targetElement)) {
                return index;
            }
            index++;
        }
        return -1; // Return -1 if the element is not found
    }

    public NMATopComponent() {
        // The super constructors registers automatically this as a listener.

        // Registers the WorkspaceStateListener.
        WorkspaceController wc = Lookup.getDefault().lookup(WorkspaceController.class);
        wc.addWorkspaceStateListener(this);

        // Initialize all components.
        initComponents();

        setName(Bundle.CTL_NMATopComponent());
        setToolTipText(Bundle.HINT_NMATopComponent());
        putClientProperty(TopComponent.PROP_KEEP_PREFERRED_SIZE_WHEN_SLIDED_IN, Boolean.TRUE);

        structureController = Lookup.getDefault().lookup(StructureController.class);
        nmaController = Lookup.getDefault().lookup(NMAController.class);
        renderManager = Lookup.getDefault().lookup(RenderManager.class);
        tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        selectionController = Lookup.getDefault().lookup(SelectionController.class);
        workspaceController = Lookup.getDefault().lookup(WorkspaceController.class);
        structureColorController = Lookup.getDefault().lookup(StructureColorController.class);

        nmaListSel.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                // Update ctrlPressed based on whether CTRL is pressed
                ctrlPressed = (e.getModifiersEx() & InputEvent.CTRL_DOWN_MASK) == InputEvent.CTRL_DOWN_MASK;
            }
        });

        modeInfoLabel.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                updateModeInfoTooltip();
            }
        });

        allAvailableModeList.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                // Update ctrlPressed based on whether CTRL is pressed
                ctrlPressed = (e.getModifiersEx() & InputEvent.CTRL_DOWN_MASK) == InputEvent.CTRL_DOWN_MASK;
            }
        });

        testListSel.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                // Update ctrlPressed based on whether CTRL is pressed
                ctrlPressed = (e.getModifiersEx() & InputEvent.CTRL_DOWN_MASK) == InputEvent.CTRL_DOWN_MASK;
            }
        });

        modeInfoLabel.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                updateModeInfoTooltip();
            }
        });

        mySelectionListener = new ListSelectionListener() {
            @Override
            public void valueChanged(ListSelectionEvent evt) {
                if (!evt.getValueIsAdjusting()
                        && !isHandlingCombinationChange
                        && !isUpdatingList
                        && !nmaController.getSyncManager().isUpdating()) {  // ADD THIS CHECK

                    // Since testListSel is primary, maybe just sync it instead of handling separately
                    /*Structure struct = nmaController.getSelectedStructure();
                    if (struct != null) {
                    // Sync testListSel to match nmaListSel selection
                    syncTestListFromNmaListSelection(struct);
                    }*/
                    Structure struct = nmaController.getSelectedStructure();
                    if (struct != null) {
                        handleNmaListSelValueChanged(struct);
                    }

                }
            }
        };

        nmaListSel.addListSelectionListener(mySelectionListener);

        testListSelSelectionListener = new ListSelectionListener() {
            @Override
            public void valueChanged(ListSelectionEvent evt) {
                if (!evt.getValueIsAdjusting()
                        && !isHandlingCombinationChange
                        && !isUpdatingTestList
                        && !nmaController.getSyncManager().isUpdating()) {  // ADD THIS CHECK

                    handleTestListSelValueChanged(nmaController.getSelectedStructure());
                }
            }
        };

        testListSel.addListSelectionListener(testListSelSelectionListener);

        init();
        SwingUtilities.invokeLater(() -> this.refresh(false));
        SwingUtilities.invokeLater(() -> {
            refreshComboBoxes(null, true);
        });
        SwingUtilities.invokeLater(() -> nmaController.setIsInitializationCompleted(true));
    }

    @Override
    protected void componentOpened() {
        super.componentOpened();
        initializeGUIFromData();
    }

    @Override
    public void componentClosed() {
        // Clean up any disabled panels before closing
        Set<Structure> disabledStructures = new HashSet<>(disabledStructurePanelsTimestamp.keySet());
        for (Structure structure : disabledStructures) {
            reEnableStructurePanel(structure, null);
        }

        if (debounceExecutor != null) {
            debounceExecutor.shutdownNow();
            debounceExecutor = null;
        }

        // Other cleanup code
        super.componentClosed();
    }

    private void syncTestListFromNmaListSelection(Structure struct) {
        if (struct == null || isUpdatingTestList) {
            return;
        }

        // Get selection from nmaListSel
        List<NMA> selectedInNmaList = nmaListSel.getSelectedValuesList();

        // Find and select the same modes in testListSel
        isUpdatingTestList = true;
        try {
            ListModel<NMA> testModel = testListSel.getModel();
            List<Integer> indicesToSelect = new ArrayList<>();

            for (int i = 0; i < testModel.getSize(); i++) {
                NMA nma = testModel.getElementAt(i);
                if (selectedInNmaList.contains(nma)) {
                    indicesToSelect.add(i);
                }
            }

            // Update testListSel selection
            if (!indicesToSelect.isEmpty()) {
                int[] indices = indicesToSelect.stream().mapToInt(i -> i).toArray();
                testListSel.setSelectedIndices(indices);
            } else {
                testListSel.clearSelection();
            }
        } finally {
            isUpdatingTestList = false;
        }
    }

    public boolean isHandlingCombinationChange() {
        return isHandlingCombinationChange;
    }

    public boolean isUpdatingFromSlider() {
        return isUpdatingFromSlider;
    }

    public boolean isUpdatingFromSpinner() {
        return isUpdatingFromSpinner;
    }

    private void initializeGUIFromData() {
        SwingUtilities.invokeLater(() -> {
            isTopComponentInit.getAndSet(true);
            try {
                // Get the list of structures
                List<Structure> structures = structureController.getStructures();

                // Get the selected structure from NMAController or use the first available
                Structure selectedStructure = nmaController.getSelectedStructure();
                if (selectedStructure == null) {
                    selectedStructure = getSelectedStructure();
                    if (selectedStructure == null) {
                        if (!structures.isEmpty()) {
                            selectedStructure = structures.get(0);
                        } else {
                            // No structures loaded; handle accordingly
                            handleNoSelectedStructure(true);
                            return;
                        }
                    }
                }

                if (selectedStructure != null) {
                    // Set the max mode value to sliders and labels
                    setMaxModeValueToSliderAndLabel(selectedStructure);

                    int lowerValue = nmaController.getModeRangeSliderValue(selectedStructure).getKey();
                    int upperValue = nmaController.getModeRangeSliderValue(selectedStructure).getValue();

                    // Update the slider state
                    nmaController.getAsyncStateHandler().signalStateChange();
                    GUIState updatedState = nmaController.getGuiStateByStruct(selectedStructure)
                            .withModeRangeSliderValues(lowerValue, upperValue);
                    nmaController.setGuiStateByStruct(updatedState, selectedStructure);
                    nmaController.getAsyncStateHandler().signalStateStable();

                    // Simply set the mode range slider values
                    modeRangeSlider.setUpperValue(upperValue);
                    modeRangeSlider.setLowerValue(lowerValue);

                    // After setting the initial slider values
                    initializeSpinners();

                    // Update the NMA list models
                    updateNMALists(selectedStructure);
                    // Update chain lists and other GUI components
                    refreshComboBoxes(selectedStructure, true);

                    // Update selections and active modes
                    updateSelectionsAndActiveModes(selectedStructure);
                    // Refresh the GUI
                    refresh(false);

                    // Any additional GUI updates needed
                    updateModeInfoTooltip();

                    // Initialize the opening GUIState to avoid conflicts
                    GUIState newGUIState = new GUIState(System.identityHashCode(this),
                            getAllChainListEnabledIndex(selectedStructure),
                            Arrays.stream(nmaListSel.getSelectedIndices()).boxed().collect(Collectors.toSet()),
                            nmaController.getTempComputedForChainListByStruct(selectedStructure) != null
                            ? nmaController.getTempComputedForChainListByStruct(selectedStructure)
                            : new ArrayList<>(),
                            Collections.list(chainCompSelListModel.elements()),
                            Arrays.stream(chainCompSelList.getSelectedIndices()).boxed().collect(Collectors.toSet()),
                            Collections.list(chainListModel.elements()),
                            nmaController.getActiveChainFluctuationsListByStruct(selectedStructure) != null
                            ? nmaController.getActiveChainFluctuationsListByStruct(selectedStructure).stream().map(Chain::getIdentifier).collect(Collectors.toList())
                            : new ArrayList<>(),
                            Collections.list(allAvailableModeListModel.elements()),
                            Collections.list(nmaListSelModel.elements()),
                            upperValue, lowerValue,
                            Collections.list(testListSelModel.elements()),
                            Arrays.stream(testListSel.getSelectedIndices()).boxed().collect(Collectors.toSet())
                    );
                    nmaController.setGuiStateByStruct(newGUIState, selectedStructure);

                } else {
                    // Handle the case when no structures are loaded
                    handleNoSelectedStructure(true);
                }
            } finally {
                isTopComponentInit.getAndSet(false);
            }
        });
    }

    private void updateNMALists(Structure structure) {
        // Populate allAvailableModeList with all calculated NMAs
        Optional<NMAResult> latestResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
        if (latestResult.isPresent()) {
            allAvailableModeListModel.clear();
            List<NMA> allNmas = latestResult.get().getNMAs().getNMAList();
            if (allNmas != null) {
                allNmas.forEach(allAvailableModeListModel::addElement);
            }

            testListSelModel.clear();
            List<NMA> allNmasBis = latestResult.get().getNMAs().getNMAList();
            if (allNmasBis != null) {
                allNmasBis.forEach(testListSelModel::addElement);
            }

            // Update nmaListSel based on the saved working group
            withNmaListSelListenerDisabled(() -> {
                setNmaListSelWholeRangeAsync(structure,
                        getModeRangeSliderValueLower(),
                        getModeRangeSliderValueUpper()
                /*, true, true*/);
            });

            nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
                List<NMA> nmaListSelContent = Collections.list(nmaListSelModel.elements());
                if (!nmaListSelModel.isEmpty()) {
                    // updateGUIState with nmaLsitSel
                    nmaController.setActiveNmaListSelMapByStruct(structure, nmaListSelContent, true);
                }
            });
        }
    }

    private void updateSelectionsAndActiveModes(Structure structure) {
        // Get the active mode and active combination from the controller.
        NMA activeMode = nmaController.getActiveModeByStruct(structure);
        NMACombination activeCombination = nmaController.getActiveCombinationByStruct(structure);

        if (activeMode != null) {
            // Single-mode case: update selection to that one mode.
            int index = nmaListSelModel.indexOf(activeMode);
            if (index >= 0) {
                nmaController.setNmaListSelIndexMapByStruct(structure, new HashSet<>(Arrays.asList(index)));
                SETSelectedIndicesNmaListSel(new Integer[]{index});
            }
        } else if (activeCombination != null) {
            // Combination case.
            // If the active combination covers the entire working group, clear selection.
            if (nmaListSelModel.getSize() == activeCombination.getNmaSet().size()) {
                nmaListSelClearSelection(structure, false, true);
                nmaController.setNmaListSelIndexMapByStruct(structure, new HashSet<>());
            } else {
                // Otherwise, compute indices for only the items in the combination.
                List<Integer> indices = activeCombination.getNmaSet().stream()
                        .map(nmaListSelModel::indexOf)
                        .filter(i -> i >= 0)
                        .collect(Collectors.toList());
                nmaController.setNmaListSelIndexMapByStruct(structure, new HashSet<>(indices));
                SETSelectedIndicesNmaListSel(ArrayUtils.toObject(indices.stream().mapToInt(Integer::intValue).toArray()));
            }
        }
    }

    private void init() {
        structureController.addStructureListener(this);
        structureController.addStructureActivityListener(this);
        structureController.addStructureModificationListener(this);

        nmaController.registerListener(this);
        renderManager.registerListener(this);
        tunnelController.addTunnelEventListener(this);
        workspaceController.addWorkspaceStateListener(this);

        initNumberSpinner(vertexThresholdSpinner, 0.0, 100.0, 0.4);
        initNumberSpinner(correlationsSpinnerPos1, 95.0, 100.0, 95.0);
        initNumberSpinner(correlationsSpinnerNeg1, 95.0, 100.0, 95.0);

        initializeSpinners();

        initTextLabel(maxModeSlider1, "max");

        jPanel1.setVisible(false);
        nmaSelectionPanel.setVisible(false);

        comparativeFeedbackLabel.setForeground(Color.RED); // use a distinct color
        comparativeFeedbackLabel.setFont(new Font("SansSerif", Font.BOLD, 12));
        comparativeFeedbackLabel.setHorizontalAlignment(SwingConstants.CENTER);
        comparativeFeedbackLabel.setVisible(false); // hidden by default

        discontinuousFeedbackLabel.setForeground(Color.BLUE); // use a distinct color
        discontinuousFeedbackLabel.setFont(new Font("SansSerif", Font.BOLD, 12));
        discontinuousFeedbackLabel.setHorizontalAlignment(SwingConstants.CENTER);
        discontinuousFeedbackLabel.setVisible(false); // hidden by default

        debounceExecutor = Executors.newSingleThreadScheduledExecutor();

        // Register the toggle button with the sync manager
        /*CorrelationToggleSyncManager.getInstance().registerToggleButton(jToggleCorrButton1);
        
        // Add a listener to handle toggle state changes from other controls
        CorrelationToggleSyncManager.getInstance().addToggleListener((isSelected, affectedStructures) -> {
        // Only update if the current state differs to avoid infinite loops
        if (jToggleCorrButton1.isSelected() != isSelected) {
        jToggleCorrButton1.setSelected(isSelected);
        }
        });*/
        //initialize the chain selection component
        initializeChainSelectionComponent();
    }

    private void initializeSpinners() {
        int minValue = modeRangeSlider.getMinimum();
        int maxValue = modeRangeSlider.getMaximum();
        int initialLowerValue = modeRangeSlider.getLowerValue();
        int initialUpperValue = modeRangeSlider.getUpperValue();

        // Create SpinnerNumberModels with correct initial, min, max, and step values
        SpinnerNumberModel lowerSpinnerModel = new SpinnerNumberModel(initialLowerValue, minValue, maxValue, 1);
        SpinnerNumberModel upperSpinnerModel = new SpinnerNumberModel(initialUpperValue, minValue, maxValue, 1);

        modeRangeLowerSpinner.setModel(lowerSpinnerModel);
        modeRangeUpperSpinner.setModel(upperSpinnerModel);

        // Ensure the spinners display the initial values
        modeRangeLowerSpinner.setValue(initialLowerValue);
        modeRangeUpperSpinner.setValue(initialUpperValue);
    }

    private void initTextLabel(JLabel label, String jLabelStringValue) {
        label.setText(jLabelStringValue);
    }

    private double initNumberSpinner(JSpinner spinner, double min, double max, double value) {
        SpinnerNumberModel numModel = new SpinnerNumberModel(value, min, max, 0.1);
        spinner.setModel(numModel);
        spinner.setEditor(new JSpinner.NumberEditor(spinner, "0.###########"));
        enableImmediateValidation(spinner);

        return value;
    }

    public void enableImmediateValidation(JSpinner spinner) {
        JSpinner.NumberEditor editor = (JSpinner.NumberEditor) spinner.getEditor();
        NumberFormatter formatter = (NumberFormatter) editor.getTextField().getFormatter();
        formatter.setCommitsOnValidEdit(true);
    }

    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {
        java.awt.GridBagConstraints gridBagConstraints;

        computeTrajButton = new javax.swing.JButton();
        jScrollPane4 = new javax.swing.JScrollPane();
        nmaComputationPanel = new javax.swing.JPanel();
        nmaGetPanel = new javax.swing.JPanel();
        jPanel5 = new javax.swing.JPanel();
        importButton = new javax.swing.JButton();
        computeModes = new javax.swing.JButton();
        modeWizardButton = new javax.swing.JButton();
        jPanel3 = new javax.swing.JPanel();
        modeRangeSlider = new cz.caver.gui.rangeslider.RangeSlider();
        jLabel8 = new javax.swing.JLabel();
        maxModeSlider1 = new javax.swing.JLabel();
        modeRangeLowerSpinner = new javax.swing.JSpinner();
        modeRangeUpperSpinner = new javax.swing.JSpinner();
        discontinuousFeedbackLabel = new javax.swing.JLabel();
        jLabel3 = new javax.swing.JLabel();
        jScrollPane5 = new javax.swing.JScrollPane();
        chainCompSelList = new javax.swing.JList<>();
        jPanel12 = new javax.swing.JPanel();
        computedForChainsjLabel = new javax.swing.JLabel();
        advancedSettingsCheckBox = new javax.swing.JCheckBox();
        jPanel11 = new javax.swing.JPanel();
        comparativeFeedbackLabel = new javax.swing.JLabel();
        nmaTrajectoryPanel = new javax.swing.JPanel();
        jPanel8 = new javax.swing.JPanel();
        jPanel6 = new javax.swing.JPanel();
        jButton1 = new javax.swing.JButton();
        trajToAllTunnelsCheckBox = new javax.swing.JCheckBox();
        jPanel7 = new javax.swing.JPanel();
        jScrollPane1 = new javax.swing.JScrollPane();
        chainList = new javax.swing.JList<>();
        isTrajMinimized = new javax.swing.JCheckBox();
        amplitudeLabel = new javax.swing.JLabel();
        amplitude = new javax.swing.JLabel();
        jLabel5 = new javax.swing.JLabel();
        nmaSlider = new javax.swing.JSlider();
        jLabel6 = new javax.swing.JLabel();
        modeInfoLabel = new javax.swing.JLabel();
        computeTrajectoryJButton = new javax.swing.JButton();
        nmaSelectionPanel = new javax.swing.JPanel();
        jScrollPane3 = new javax.swing.JScrollPane();
        nmaListSel = new javax.swing.JList<>();
        addModeButton = new javax.swing.JButton();
        removeModeButton = new javax.swing.JButton();
        jScrollPane2 = new javax.swing.JScrollPane();
        allAvailableModeList = new javax.swing.JList<>();
        nmaSelectedLabel = new javax.swing.JLabel();
        nmaAvailableLabel = new javax.swing.JLabel();
        nmaNMAPanel = new javax.swing.JPanel();
        nmaVisualizationPanel = new javax.swing.JPanel();
        jToggleFluctuation = new javax.swing.JToggleButton();
        jToggleVectors = new javax.swing.JToggleButton();
        nmaVisualizationPanel1 = new javax.swing.JPanel();
        correlationStrategyButton1 = new javax.swing.JToggleButton();
        jPanel4 = new javax.swing.JPanel();
        jPanel9 = new javax.swing.JPanel();
        jLabel12 = new javax.swing.JLabel();
        correlationsSpinnerPos1 = new javax.swing.JSpinner();
        jLabel14 = new javax.swing.JLabel();
        correlationsSpinnerNeg1 = new javax.swing.JSpinner();
        jLabel15 = new javax.swing.JLabel();
        jLabel13 = new javax.swing.JLabel();
        jPanel2 = new javax.swing.JPanel();
        jPanel10 = new javax.swing.JPanel();
        jLabel18 = new javax.swing.JLabel();
        jLabel17 = new javax.swing.JLabel();
        jLabel16 = new javax.swing.JLabel();
        jToggleCorrButton1 = new javax.swing.JToggleButton();
        jPanel1 = new javax.swing.JPanel();
        VoronoiButton = new javax.swing.JButton();
        isWholeSetRadioButton = new javax.swing.JRadioButton();
        isMassWeightedRadioButton = new javax.swing.JRadioButton();
        isRawModesRadioButton = new javax.swing.JRadioButton();
        isOnlyCalphasRadioButton = new javax.swing.JRadioButton();
        isNmVecNormalizedRadioButton = new javax.swing.JRadioButton();
        selectionComboBox = new javax.swing.JComboBox<>();
        ClearVoronoiButton = new javax.swing.JButton();
        solutionComboBox = new javax.swing.JComboBox<>();
        jLabel2 = new javax.swing.JLabel();
        vertexThresholdSpinner = new javax.swing.JSpinner();
        snapshotChoiceJLabel = new javax.swing.JLabel();
        firstSnapshotJSpinner = new javax.swing.JSpinner();
        secondSnapshotJSpinner = new javax.swing.JSpinner();
        motionButton = new javax.swing.JButton();
        isAChainFilterRadioButton = new javax.swing.JRadioButton();
        testListSelSelectionPanel = new javax.swing.JPanel();
        jScrollPane7 = new javax.swing.JScrollPane();
        testListSel = new javax.swing.JList<>();

        computeTrajButton.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(computeTrajButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.computeTrajButton.text")); // NOI18N
        computeTrajButton.setPreferredSize(new java.awt.Dimension(200, 23));
        computeTrajButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                computeTrajButtonActionPerformed(evt);
            }
        });

        setMinimumSize(new java.awt.Dimension(450, 0));
        setPreferredSize(new java.awt.Dimension(460, 846));

        jScrollPane4.setPreferredSize(new java.awt.Dimension(460, 846));

        nmaComputationPanel.setPreferredSize(new java.awt.Dimension(458, 844));

        nmaGetPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaGetPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11), new java.awt.Color(0, 102, 255))); // NOI18N
        nmaGetPanel.setPreferredSize(new java.awt.Dimension(458, 46));

        jPanel5.setBorder(new javax.swing.border.SoftBevelBorder(javax.swing.border.BevelBorder.RAISED));
        jPanel5.setPreferredSize(new java.awt.Dimension(458, 205));

        org.openide.awt.Mnemonics.setLocalizedText(importButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.importButton.text")); // NOI18N
        importButton.setMaximumSize(new java.awt.Dimension(119, 23));
        importButton.setMinimumSize(new java.awt.Dimension(119, 23));
        importButton.setPreferredSize(new java.awt.Dimension(200, 23));
        importButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                importButtonActionPerformed(evt);
            }
        });

        computeModes.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(computeModes, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.computeModes.text")); // NOI18N
        computeModes.setPreferredSize(new java.awt.Dimension(200, 23));
        computeModes.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                computeModesActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(modeWizardButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.modeWizardButton.text")); // NOI18N
        modeWizardButton.setPreferredSize(new java.awt.Dimension(200, 23));
        modeWizardButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                modeWizardButtonActionPerformed(evt);
            }
        });

        jPanel3.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jPanel3.border.title"))); // NOI18N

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

        org.openide.awt.Mnemonics.setLocalizedText(jLabel8, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel8.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(maxModeSlider1, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.maxModeSlider1.text")); // NOI18N

        modeRangeLowerSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                modeRangeLowerSpinnerStateChanged(evt);
            }
        });

        modeRangeUpperSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                modeRangeUpperSpinnerStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(discontinuousFeedbackLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.discontinuousFeedbackLabel.text")); // NOI18N

        javax.swing.GroupLayout jPanel3Layout = new javax.swing.GroupLayout(jPanel3);
        jPanel3.setLayout(jPanel3Layout);
        jPanel3Layout.setHorizontalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel3Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addGroup(jPanel3Layout.createSequentialGroup()
                        .addGap(23, 23, 23)
                        .addComponent(modeRangeSlider, javax.swing.GroupLayout.PREFERRED_SIZE, 238, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                    .addGroup(jPanel3Layout.createSequentialGroup()
                        .addComponent(jLabel8, javax.swing.GroupLayout.PREFERRED_SIZE, 19, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(44, 44, 44)
                        .addComponent(modeRangeLowerSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 47, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(modeRangeUpperSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 47, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(38, 38, 38)))
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(maxModeSlider1)
                    .addGroup(jPanel3Layout.createSequentialGroup()
                        .addGap(24, 24, 24)
                        .addComponent(discontinuousFeedbackLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 89, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jPanel3Layout.setVerticalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel3Layout.createSequentialGroup()
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel3Layout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(modeRangeSlider, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(discontinuousFeedbackLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 25, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel8)
                    .addComponent(maxModeSlider1)
                    .addComponent(modeRangeUpperSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(modeRangeLowerSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(34, 34, 34))
        );

        org.openide.awt.Mnemonics.setLocalizedText(jLabel3, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel3.text")); // NOI18N

        chainCompSelList.setModel(chainCompSelListModel);
        chainCompSelList.addListSelectionListener(new javax.swing.event.ListSelectionListener() {
            public void valueChanged(javax.swing.event.ListSelectionEvent evt) {
                chainCompSelListValueChanged(evt);
            }
        });
        jScrollPane5.setViewportView(chainCompSelList);

        jPanel12.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jPanel12.border.title"))); // NOI18N

        computedForChainsjLabel.setBackground(new java.awt.Color(204, 204, 204));
        org.openide.awt.Mnemonics.setLocalizedText(computedForChainsjLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.computedForChainsjLabel.text")); // NOI18N
        computedForChainsjLabel.setToolTipText(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.computedForChainsjLabel.toolTipText")); // NOI18N

        javax.swing.GroupLayout jPanel12Layout = new javax.swing.GroupLayout(jPanel12);
        jPanel12.setLayout(jPanel12Layout);
        jPanel12Layout.setHorizontalGroup(
            jPanel12Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel12Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(computedForChainsjLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 76, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jPanel12Layout.setVerticalGroup(
            jPanel12Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(computedForChainsjLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 23, javax.swing.GroupLayout.PREFERRED_SIZE)
        );

        javax.swing.GroupLayout jPanel5Layout = new javax.swing.GroupLayout(jPanel5);
        jPanel5.setLayout(jPanel5Layout);
        jPanel5Layout.setHorizontalGroup(
            jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel5Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel5Layout.createSequentialGroup()
                        .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(importButton, javax.swing.GroupLayout.PREFERRED_SIZE, 1, Short.MAX_VALUE)
                            .addComponent(jLabel3, javax.swing.GroupLayout.DEFAULT_SIZE, 107, Short.MAX_VALUE))
                        .addGap(8, 8, 8)
                        .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(jScrollPane5, javax.swing.GroupLayout.DEFAULT_SIZE, 85, Short.MAX_VALUE)
                            .addComponent(modeWizardButton, javax.swing.GroupLayout.PREFERRED_SIZE, 1, Short.MAX_VALUE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(computeModes, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(jPanel12, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
                    .addComponent(jPanel3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jPanel5Layout.setVerticalGroup(
            jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel5Layout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel5Layout.createSequentialGroup()
                        .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(importButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(modeWizardButton, javax.swing.GroupLayout.PREFERRED_SIZE, 23, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(21, 21, 21))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel5Layout.createSequentialGroup()
                        .addComponent(jPanel12, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)))
                .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(jLabel3)
                    .addComponent(computeModes, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jScrollPane5, javax.swing.GroupLayout.PREFERRED_SIZE, 47, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(18, 18, 18)
                .addComponent(jPanel3, javax.swing.GroupLayout.PREFERRED_SIZE, 80, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(47, 47, 47))
        );

        org.openide.awt.Mnemonics.setLocalizedText(advancedSettingsCheckBox, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.advancedSettingsCheckBox.text")); // NOI18N
        advancedSettingsCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                advancedSettingsCheckBoxActionPerformed(evt);
            }
        });

        jPanel11.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jPanel11.border.title"))); // NOI18N
        jPanel11.setPreferredSize(new java.awt.Dimension(330, 45));

        comparativeFeedbackLabel.setBackground(new java.awt.Color(255, 153, 153));
        org.openide.awt.Mnemonics.setLocalizedText(comparativeFeedbackLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.comparativeFeedbackLabel.text")); // NOI18N

        javax.swing.GroupLayout jPanel11Layout = new javax.swing.GroupLayout(jPanel11);
        jPanel11.setLayout(jPanel11Layout);
        jPanel11Layout.setHorizontalGroup(
            jPanel11Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel11Layout.createSequentialGroup()
                .addComponent(comparativeFeedbackLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 268, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 50, Short.MAX_VALUE))
        );
        jPanel11Layout.setVerticalGroup(
            jPanel11Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(comparativeFeedbackLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 22, javax.swing.GroupLayout.PREFERRED_SIZE)
        );

        javax.swing.GroupLayout nmaGetPanelLayout = new javax.swing.GroupLayout(nmaGetPanel);
        nmaGetPanel.setLayout(nmaGetPanelLayout);
        nmaGetPanelLayout.setHorizontalGroup(
            nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jPanel5, javax.swing.GroupLayout.DEFAULT_SIZE, 905, Short.MAX_VALUE)
            .addGroup(nmaGetPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(advancedSettingsCheckBox)
                .addGap(12, 12, 12)
                .addComponent(jPanel11, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        nmaGetPanelLayout.setVerticalGroup(
            nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, nmaGetPanelLayout.createSequentialGroup()
                .addGroup(nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                    .addComponent(advancedSettingsCheckBox, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jPanel11, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jPanel5, javax.swing.GroupLayout.PREFERRED_SIZE, 218, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(24, 24, 24))
        );

        nmaTrajectoryPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaTrajectoryPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11))); // NOI18N
        nmaTrajectoryPanel.setPreferredSize(new java.awt.Dimension(458, 205));

        jPanel8.setBorder(new javax.swing.border.SoftBevelBorder(javax.swing.border.BevelBorder.RAISED));

        jPanel6.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jPanel6.border.title"))); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jButton1, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jButton1.text")); // NOI18N
        jButton1.setPreferredSize(new java.awt.Dimension(200, 23));
        jButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton1ActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(trajToAllTunnelsCheckBox, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.trajToAllTunnelsCheckBox.text")); // NOI18N
        trajToAllTunnelsCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                trajToAllTunnelsCheckBoxActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel6Layout = new javax.swing.GroupLayout(jPanel6);
        jPanel6.setLayout(jPanel6Layout);
        jPanel6Layout.setHorizontalGroup(
            jPanel6Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel6Layout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(jPanel6Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(trajToAllTunnelsCheckBox)
                    .addComponent(jButton1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
        );
        jPanel6Layout.setVerticalGroup(
            jPanel6Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel6Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(trajToAllTunnelsCheckBox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jButton1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(37, Short.MAX_VALUE))
        );

        jPanel7.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jPanel7.border.title"))); // NOI18N

        jScrollPane1.setPreferredSize(new java.awt.Dimension(258, 130));

        chainList.setModel(chainListModel);
        chainList.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        chainList.addListSelectionListener(new javax.swing.event.ListSelectionListener() {
            public void valueChanged(javax.swing.event.ListSelectionEvent evt) {
                chainListValueChanged(evt);
            }
        });
        jScrollPane1.setViewportView(chainList);

        javax.swing.GroupLayout jPanel7Layout = new javax.swing.GroupLayout(jPanel7);
        jPanel7.setLayout(jPanel7Layout);
        jPanel7Layout.setHorizontalGroup(
            jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel7Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 85, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jPanel7Layout.setVerticalGroup(
            jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel7Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE)
                .addContainerGap())
        );

        org.openide.awt.Mnemonics.setLocalizedText(isTrajMinimized, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.isTrajMinimized.text")); // NOI18N
        isTrajMinimized.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                isTrajMinimizedActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(amplitudeLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.amplitudeLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(amplitude, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.amplitude.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel5, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel5.text")); // NOI18N

        nmaSlider.setMaximum(10);
        nmaSlider.setMinimum(1);
        nmaSlider.setPaintTicks(true);
        nmaSlider.setToolTipText(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaSlider.toolTipText")); // NOI18N
        nmaSlider.setName("Amplitude"); // NOI18N
        nmaSlider.setPreferredSize(new java.awt.Dimension(200, 25));
        nmaSlider.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                nmaSliderStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jLabel6, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel6.text")); // NOI18N

        modeInfoLabel.setBackground(new java.awt.Color(255, 255, 255));
        org.openide.awt.Mnemonics.setLocalizedText(modeInfoLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.modeInfoLabel.text")); // NOI18N
        modeInfoLabel.setToolTipText(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.modeInfoLabel.toolTipText")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(computeTrajectoryJButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.computeTrajectoryJButton.text")); // NOI18N
        computeTrajectoryJButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                computeTrajectoryJButtonActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel8Layout = new javax.swing.GroupLayout(jPanel8);
        jPanel8.setLayout(jPanel8Layout);
        jPanel8Layout.setHorizontalGroup(
            jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel8Layout.createSequentialGroup()
                .addGap(6, 6, 6)
                .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addGroup(jPanel8Layout.createSequentialGroup()
                        .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(isTrajMinimized, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(computeTrajectoryJButton, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                        .addGap(47, 47, 47)
                        .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addGroup(jPanel8Layout.createSequentialGroup()
                                .addComponent(jLabel5, javax.swing.GroupLayout.PREFERRED_SIZE, 8, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(4, 4, 4)
                                .addComponent(nmaSlider, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(jPanel8Layout.createSequentialGroup()
                                .addComponent(amplitudeLabel)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(amplitude)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(modeInfoLabel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                        .addGap(4, 4, 4)
                        .addComponent(jLabel6))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel8Layout.createSequentialGroup()
                        .addComponent(jPanel7, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(jPanel6, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jPanel8Layout.setVerticalGroup(
            jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel8Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel8Layout.createSequentialGroup()
                        .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jPanel8Layout.createSequentialGroup()
                                .addGap(1, 1, 1)
                                .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                    .addComponent(amplitudeLabel)
                                    .addComponent(computeTrajectoryJButton)
                                    .addComponent(amplitude)))
                            .addComponent(modeInfoLabel, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jPanel8Layout.createSequentialGroup()
                                .addGap(4, 4, 4)
                                .addComponent(nmaSlider, javax.swing.GroupLayout.PREFERRED_SIZE, 31, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addComponent(jLabel5)
                            .addComponent(jLabel6)))
                    .addGroup(jPanel8Layout.createSequentialGroup()
                        .addGap(25, 25, 25)
                        .addComponent(isTrajMinimized)))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(jPanel6, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jPanel7, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(4, 4, 4))
        );

        javax.swing.GroupLayout nmaTrajectoryPanelLayout = new javax.swing.GroupLayout(nmaTrajectoryPanel);
        nmaTrajectoryPanel.setLayout(nmaTrajectoryPanelLayout);
        nmaTrajectoryPanelLayout.setHorizontalGroup(
            nmaTrajectoryPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jPanel8, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        nmaTrajectoryPanelLayout.setVerticalGroup(
            nmaTrajectoryPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaTrajectoryPanelLayout.createSequentialGroup()
                .addComponent(jPanel8, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, Short.MAX_VALUE))
        );

        nmaSelectionPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaSelectionPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11))); // NOI18N
        nmaSelectionPanel.setLayout(new java.awt.GridBagLayout());

        nmaListSel.setModel(nmaListSelModel);
        jScrollPane3.setViewportView(nmaListSel);

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.gridheight = 3;
        gridBagConstraints.fill = java.awt.GridBagConstraints.BOTH;
        gridBagConstraints.ipadx = 78;
        gridBagConstraints.ipady = 138;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(6, 6, 18, 0);
        nmaSelectionPanel.add(jScrollPane3, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(addModeButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.addModeButton.text")); // NOI18N
        addModeButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                addModeButtonActionPerformed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 2;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(33, 6, 0, 0);
        nmaSelectionPanel.add(addModeButton, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(removeModeButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.removeModeButton.text")); // NOI18N
        removeModeButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                removeModeButtonActionPerformed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 2;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.ipadx = 1;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 6, 0, 0);
        nmaSelectionPanel.add(removeModeButton, gridBagConstraints);

        allAvailableModeList.setModel(allAvailableModeListModel);
        jScrollPane2.setViewportView(allAvailableModeList);

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 4;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.gridheight = 3;
        gridBagConstraints.fill = java.awt.GridBagConstraints.BOTH;
        gridBagConstraints.ipadx = 75;
        gridBagConstraints.ipady = 138;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(6, 6, 18, 6);
        nmaSelectionPanel.add(jScrollPane2, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(nmaSelectedLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaSelectedLabel.text")); // NOI18N
        nmaSelectedLabel.setToolTipText(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaSelectedLabel.toolTipText")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(16, 6, 0, 0);
        nmaSelectionPanel.add(nmaSelectedLabel, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(nmaAvailableLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaAvailableLabel.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 4;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(16, 6, 0, 0);
        nmaSelectionPanel.add(nmaAvailableLabel, gridBagConstraints);

        nmaNMAPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaNMAPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11))); // NOI18N
        nmaNMAPanel.setPreferredSize(new java.awt.Dimension(452, 515));

        nmaVisualizationPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaVisualizationPanel.border.title"))); // NOI18N
        nmaVisualizationPanel.setPreferredSize(new java.awt.Dimension(440, 81));

        org.openide.awt.Mnemonics.setLocalizedText(jToggleFluctuation, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jToggleFluctuation.text")); // NOI18N
        jToggleFluctuation.setPreferredSize(new java.awt.Dimension(200, 23));
        jToggleFluctuation.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jToggleFluctuationActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jToggleVectors, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jToggleVectors.text")); // NOI18N
        jToggleVectors.setPreferredSize(new java.awt.Dimension(200, 23));
        jToggleVectors.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jToggleVectorsActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout nmaVisualizationPanelLayout = new javax.swing.GroupLayout(nmaVisualizationPanel);
        nmaVisualizationPanel.setLayout(nmaVisualizationPanelLayout);
        nmaVisualizationPanelLayout.setHorizontalGroup(
            nmaVisualizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaVisualizationPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jToggleFluctuation, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jToggleVectors, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );
        nmaVisualizationPanelLayout.setVerticalGroup(
            nmaVisualizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaVisualizationPanelLayout.createSequentialGroup()
                .addGap(5, 5, 5)
                .addGroup(nmaVisualizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jToggleVectors, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jToggleFluctuation, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
        );

        nmaVisualizationPanel1.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaVisualizationPanel1.border.title"))); // NOI18N
        nmaVisualizationPanel1.setPreferredSize(new java.awt.Dimension(440, 81));

        org.openide.awt.Mnemonics.setLocalizedText(correlationStrategyButton1, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.correlationStrategyButton1.text")); // NOI18N
        correlationStrategyButton1.setPreferredSize(new java.awt.Dimension(200, 23));

        jPanel4.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jPanel4.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11))); // NOI18N

        jPanel9.setBackground(new java.awt.Color(255, 51, 51));

        javax.swing.GroupLayout jPanel9Layout = new javax.swing.GroupLayout(jPanel9);
        jPanel9.setLayout(jPanel9Layout);
        jPanel9Layout.setHorizontalGroup(
            jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 29, Short.MAX_VALUE)
        );
        jPanel9Layout.setVerticalGroup(
            jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 29, Short.MAX_VALUE)
        );

        org.openide.awt.Mnemonics.setLocalizedText(jLabel12, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel12.text")); // NOI18N

        correlationsSpinnerPos1.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                correlationsSpinnerPos1StateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jLabel14, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel14.text")); // NOI18N

        correlationsSpinnerNeg1.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                correlationsSpinnerNeg1StateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jLabel15, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel15.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel13, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel13.text")); // NOI18N

        jPanel2.setBackground(new java.awt.Color(255, 255, 255));

        javax.swing.GroupLayout jPanel2Layout = new javax.swing.GroupLayout(jPanel2);
        jPanel2.setLayout(jPanel2Layout);
        jPanel2Layout.setHorizontalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 29, Short.MAX_VALUE)
        );
        jPanel2Layout.setVerticalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 29, Short.MAX_VALUE)
        );

        jPanel10.setBackground(new java.awt.Color(51, 51, 255));

        javax.swing.GroupLayout jPanel10Layout = new javax.swing.GroupLayout(jPanel10);
        jPanel10.setLayout(jPanel10Layout);
        jPanel10Layout.setHorizontalGroup(
            jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 29, Short.MAX_VALUE)
        );
        jPanel10Layout.setVerticalGroup(
            jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 29, Short.MAX_VALUE)
        );

        org.openide.awt.Mnemonics.setLocalizedText(jLabel18, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel18.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel17, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel17.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel16, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel16.text")); // NOI18N

        javax.swing.GroupLayout jPanel4Layout = new javax.swing.GroupLayout(jPanel4);
        jPanel4.setLayout(jPanel4Layout);
        jPanel4Layout.setHorizontalGroup(
            jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel4Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel4Layout.createSequentialGroup()
                        .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jLabel12)
                            .addComponent(jLabel14)
                            .addGroup(jPanel4Layout.createSequentialGroup()
                                .addComponent(correlationsSpinnerPos1, javax.swing.GroupLayout.PREFERRED_SIZE, 48, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(jLabel13)))
                        .addGap(94, 94, 94)
                        .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jPanel9, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jPanel2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(10, 10, 10)
                        .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jLabel16, javax.swing.GroupLayout.PREFERRED_SIZE, 32, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jLabel17, javax.swing.GroupLayout.PREFERRED_SIZE, 32, javax.swing.GroupLayout.PREFERRED_SIZE)))
                    .addGroup(jPanel4Layout.createSequentialGroup()
                        .addComponent(correlationsSpinnerNeg1, javax.swing.GroupLayout.PREFERRED_SIZE, 48, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(jLabel15)
                        .addGap(94, 94, 94)
                        .addComponent(jPanel10, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(10, 10, 10)
                        .addComponent(jLabel18, javax.swing.GroupLayout.PREFERRED_SIZE, 32, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap(233, Short.MAX_VALUE))
        );
        jPanel4Layout.setVerticalGroup(
            jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel4Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel4Layout.createSequentialGroup()
                        .addComponent(jLabel12)
                        .addGap(6, 6, 6)
                        .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(correlationsSpinnerPos1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jLabel13))
                        .addGap(17, 17, 17)
                        .addComponent(jLabel14))
                    .addGroup(jPanel4Layout.createSequentialGroup()
                        .addComponent(jPanel9, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(6, 6, 6)
                        .addComponent(jPanel2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(jPanel4Layout.createSequentialGroup()
                        .addComponent(jLabel16, javax.swing.GroupLayout.PREFERRED_SIZE, 29, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(15, 15, 15)
                        .addComponent(jLabel17, javax.swing.GroupLayout.PREFERRED_SIZE, 20, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jPanel10, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel18, javax.swing.GroupLayout.PREFERRED_SIZE, 29, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGroup(jPanel4Layout.createSequentialGroup()
                        .addGap(6, 6, 6)
                        .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jLabel15)
                            .addComponent(correlationsSpinnerNeg1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))))
                .addContainerGap(21, Short.MAX_VALUE))
        );

        org.openide.awt.Mnemonics.setLocalizedText(jToggleCorrButton1, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jToggleCorrButton1.text")); // NOI18N
        jToggleCorrButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jToggleCorrButton1ActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout nmaVisualizationPanel1Layout = new javax.swing.GroupLayout(nmaVisualizationPanel1);
        nmaVisualizationPanel1.setLayout(nmaVisualizationPanel1Layout);
        nmaVisualizationPanel1Layout.setHorizontalGroup(
            nmaVisualizationPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaVisualizationPanel1Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(nmaVisualizationPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jPanel4, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGroup(nmaVisualizationPanel1Layout.createSequentialGroup()
                        .addComponent(jToggleCorrButton1)
                        .addGap(18, 18, 18)
                        .addComponent(correlationStrategyButton1, javax.swing.GroupLayout.PREFERRED_SIZE, 109, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap(127, Short.MAX_VALUE))
        );
        nmaVisualizationPanel1Layout.setVerticalGroup(
            nmaVisualizationPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaVisualizationPanel1Layout.createSequentialGroup()
                .addGap(15, 15, 15)
                .addGroup(nmaVisualizationPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(correlationStrategyButton1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jToggleCorrButton1))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(jPanel4, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(19, 19, 19))
        );

        javax.swing.GroupLayout nmaNMAPanelLayout = new javax.swing.GroupLayout(nmaNMAPanel);
        nmaNMAPanel.setLayout(nmaNMAPanelLayout);
        nmaNMAPanelLayout.setHorizontalGroup(
            nmaNMAPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(nmaVisualizationPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, 722, Short.MAX_VALUE)
            .addComponent(nmaVisualizationPanel, javax.swing.GroupLayout.DEFAULT_SIZE, 722, Short.MAX_VALUE)
        );
        nmaNMAPanelLayout.setVerticalGroup(
            nmaNMAPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaNMAPanelLayout.createSequentialGroup()
                .addComponent(nmaVisualizationPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 62, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(nmaVisualizationPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, 229, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        nmaVisualizationPanel.getAccessibleContext().setAccessibleName(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaVisualizationPanel.AccessibleContext.accessibleName")); // NOI18N

        jPanel1.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jPanel1.border.title"))); // NOI18N
        jPanel1.setPreferredSize(new java.awt.Dimension(440, 200));

        org.openide.awt.Mnemonics.setLocalizedText(VoronoiButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.VoronoiButton.text")); // NOI18N
        VoronoiButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                VoronoiButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(isWholeSetRadioButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.isWholeSetRadioButton.text")); // NOI18N
        isWholeSetRadioButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                isWholeSetRadioButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(isMassWeightedRadioButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.isMassWeightedRadioButton.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(isRawModesRadioButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.isRawModesRadioButton.text")); // NOI18N
        isRawModesRadioButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                isRawModesRadioButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(isOnlyCalphasRadioButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.isOnlyCalphasRadioButton.text")); // NOI18N
        isOnlyCalphasRadioButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                isOnlyCalphasRadioButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(isNmVecNormalizedRadioButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.isNmVecNormalizedRadioButton.text")); // NOI18N
        isNmVecNormalizedRadioButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                isNmVecNormalizedRadioButtonActionPerformed(evt);
            }
        });

        selectionComboBox.setModel(selectionComboBoxModel);
        selectionComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                selectionComboBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(ClearVoronoiButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.ClearVoronoiButton.text")); // NOI18N
        ClearVoronoiButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                ClearVoronoiButtonActionPerformed(evt);
            }
        });

        solutionComboBox.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Solution 1: Avg + Vd corr", "Solution 2: VdVert closest to 3", "Solution 3: VdVert closest to 3, Avg 2,1", "Solution 4: Sol1 + Thresh + Vis", "Solution 6: Threshold Proj" }));
        solutionComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                solutionComboBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jLabel2, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel2.text")); // NOI18N

        vertexThresholdSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                vertexThresholdSpinnerStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(snapshotChoiceJLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.snapshotChoiceJLabel.text")); // NOI18N

        firstSnapshotJSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                firstSnapshotJSpinnerStateChanged(evt);
            }
        });

        secondSnapshotJSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                secondSnapshotJSpinnerStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(motionButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.motionButton.text")); // NOI18N
        motionButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                motionButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(isAChainFilterRadioButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.isAChainFilterRadioButton.text")); // NOI18N
        isAChainFilterRadioButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                isAChainFilterRadioButtonActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addComponent(snapshotChoiceJLabel)
                        .addGap(18, 18, 18)
                        .addComponent(ClearVoronoiButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(jLabel2))
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addGap(17, 17, 17)
                        .addComponent(motionButton)
                        .addGap(18, 18, 18)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(isNmVecNormalizedRadioButton)
                            .addComponent(isAChainFilterRadioButton))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 213, Short.MAX_VALUE)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(isOnlyCalphasRadioButton)
                            .addComponent(isWholeSetRadioButton)
                            .addComponent(isRawModesRadioButton)
                            .addComponent(isMassWeightedRadioButton))))
                .addGap(179, 179, 179))
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addComponent(solutionComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addComponent(secondSnapshotJSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(selectionComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, 86, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(firstSnapshotJSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(vertexThresholdSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(VoronoiButton))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(solutionComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(secondSnapshotJSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(selectionComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(firstSnapshotJSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(vertexThresholdSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(VoronoiButton)
                    .addComponent(isMassWeightedRadioButton, javax.swing.GroupLayout.Alignment.TRAILING))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(snapshotChoiceJLabel)
                    .addComponent(ClearVoronoiButton)
                    .addComponent(jLabel2)
                    .addComponent(isWholeSetRadioButton))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(motionButton)
                        .addComponent(isNmVecNormalizedRadioButton))
                    .addComponent(isRawModesRadioButton))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(isAChainFilterRadioButton)
                    .addComponent(isOnlyCalphasRadioButton))
                .addGap(9, 9, 9))
        );

        testListSelSelectionPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.testListSelSelectionPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11))); // NOI18N

        testListSel.setModel(testListSelModel);
        jScrollPane7.setViewportView(testListSel);

        javax.swing.GroupLayout testListSelSelectionPanelLayout = new javax.swing.GroupLayout(testListSelSelectionPanel);
        testListSelSelectionPanel.setLayout(testListSelSelectionPanelLayout);
        testListSelSelectionPanelLayout.setHorizontalGroup(
            testListSelSelectionPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(testListSelSelectionPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jScrollPane7, javax.swing.GroupLayout.PREFERRED_SIZE, 103, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(34, Short.MAX_VALUE))
        );
        testListSelSelectionPanelLayout.setVerticalGroup(
            testListSelSelectionPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(testListSelSelectionPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jScrollPane7, javax.swing.GroupLayout.PREFERRED_SIZE, 249, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(38, Short.MAX_VALUE))
        );

        javax.swing.GroupLayout nmaComputationPanelLayout = new javax.swing.GroupLayout(nmaComputationPanel);
        nmaComputationPanel.setLayout(nmaComputationPanelLayout);
        nmaComputationPanelLayout.setHorizontalGroup(
            nmaComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaComputationPanelLayout.createSequentialGroup()
                .addComponent(nmaGetPanel, javax.swing.GroupLayout.DEFAULT_SIZE, 917, Short.MAX_VALUE)
                .addGap(2, 2, 2))
            .addComponent(nmaTrajectoryPanel, javax.swing.GroupLayout.DEFAULT_SIZE, 919, Short.MAX_VALUE)
            .addGroup(nmaComputationPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(nmaComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(nmaComputationPanelLayout.createSequentialGroup()
                        .addComponent(nmaSelectionPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 172, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(0, 0, Short.MAX_VALUE))
                    .addGroup(nmaComputationPanelLayout.createSequentialGroup()
                        .addGroup(nmaComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(nmaComputationPanelLayout.createSequentialGroup()
                                .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, 744, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(0, 0, Short.MAX_VALUE))
                            .addGroup(nmaComputationPanelLayout.createSequentialGroup()
                                .addComponent(testListSelSelectionPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(nmaNMAPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 734, javax.swing.GroupLayout.PREFERRED_SIZE)))
                        .addContainerGap())))
        );
        nmaComputationPanelLayout.setVerticalGroup(
            nmaComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, nmaComputationPanelLayout.createSequentialGroup()
                .addComponent(nmaGetPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 300, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(nmaTrajectoryPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 232, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(nmaComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(testListSelSelectionPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(nmaNMAPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 321, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(18, 18, 18)
                .addComponent(nmaSelectionPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 231, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, 134, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(431, Short.MAX_VALUE))
        );

        jScrollPane4.setViewportView(nmaComputationPanel);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(jScrollPane4, javax.swing.GroupLayout.DEFAULT_SIZE, 918, Short.MAX_VALUE)
                .addGap(2, 2, 2))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jScrollPane4, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents

    private void advancedSettingsCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_advancedSettingsCheckBoxActionPerformed
        advancedSettings = advancedSettingsCheckBox.isSelected();
        SwingUtilities.invokeLater(() -> this.refresh(false));
    }//GEN-LAST:event_advancedSettingsCheckBoxActionPerformed

    private void computeTrajButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_computeTrajButtonActionPerformed
        // disable all GUI components
        setGUIEnabled(false, false, false);
        Structure struct = nmaController.getSelectedStructure();
        // stops the animation playback if played?
        if (struct.isDynamic()) {
            DynamicsController.getDefault().setStructure(struct);
            DynamicsController.getDefault().stop();
        }

        // disable structure removal when a computation is being performed.
        StructureTopComponent stp
                = (StructureTopComponent) WindowManager.getDefault().findTopComponent(StructureTopComponent.UNIQUE_ID);
        if (stp != null) {
            stp.getStructurePanel(struct).setCloseEnabled(false);
        }

        // Gather modeTrajectory object state
        this.testModeTrajectory();

        if ((nmaController.getActiveTunnelByStruct(struct) != null && nmaController.getActiveTunnelByStruct(struct).getStructure().equals(struct))
                || (nmaController.isTrajToAllTunnels() && !tunnelController.getActiveTunnelResults().isEmpty())) {
            if (!nmaController.getIsTunnelComputedByModeTraj(nmaController.getActiveTunnelByStruct(struct))
                    && nmaController.getActiveTunnelByStruct(struct).getTunnelSnapshotCount() >= 1 // && (!tunnelsComputedForModeComp.equals(nmaController.getActiveCombinationByStruct(structure)) 
                    // && !nmaController.getActiveCombinationByStruct(structure).getNmaSet().isEmpty())
                    // || !tunnelsComputedForMode.equals(nmaController.getActiveModeByStruct(structure)))
                    ) {

                int reply = JOptionPane.showConfirmDialog(null, "<html><body>The tunnel trajectory is conflicting:<br />   - It was imported on a different structure trajectory<br />"
                        + "<br />   - It is not going to be in sync with the calculating structure deformation <br />"
                        + "<br />Your tunnel trajectory is going to be recomputed from the available snapshot(s). Would you like to continue?<br />"
                        + "</body></html>", "NMA Trajectory Computation for structure %s", JOptionPane.YES_NO_OPTION);
                if (reply == JOptionPane.NO_OPTION) {
                    return;
                }
            }
        }

        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(getSelectedStructure());

                // Wait for the future to be completed        
                nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
                    if (nmaListSelModel.isEmpty() && nmaResult.isPresent()) {
                        List<NMA> wholeNMAList = nmaController.loadModesFromSliderRange(struct, getModeRangeSliderValueLower()/* - 1*/, getModeRangeSliderValueUpper());
                        // BE CAREFUL Why do I need to active the combination and what if there is a single mode activated already??
                        nmaController.addModeInActiveCombinationOrCreate(struct, wholeNMAList);
                    }
                });

                structureController.lockStructureWrite(getSelectedStructure());

                computeTrajetory();
            }
        });


    }//GEN-LAST:event_computeTrajButtonActionPerformed

    private void nmaSliderStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_nmaSliderStateChanged
        this.amplitude.setText(String.format("%d", this.getAmplitudeSliderValue()));
    }//GEN-LAST:event_nmaSliderStateChanged

    /*
    private void addModeButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_addModeButtonActionPerformed

    }//GEN-LAST:event_addModeButtonActionPerformed
*/
    private void addModeButtonActionPerformed(java.awt.event.ActionEvent evt) {
        SwingUtilities.invokeLater(() -> { // Ensure EDT
            if (allAvailableModeList.getSelectedIndex() == -1) {
                return;
            }

            Structure struct = nmaController.getSelectedStructure();
            if (struct == null) {
                return;
            }

            List<NMA> selectedModesToAdd = allAvailableModeList.getSelectedValuesList();
            if (selectedModesToAdd.isEmpty()) {
                return;
            }

            // No need for AsyncStateHandler here; UI updates are on EDT.
            addSelectedModesToWorkingGroup(struct, selectedModesToAdd);
            updateGUIAfterModeAddition(struct); //Likely to be removed later
        });
    }

    private void addSelectedModesToWorkingGroup(Structure struct, List<NMA> modesToAdd) {
        NMACombination activeCombination = nmaController.getActiveCombinationByStruct(struct);
        NMA activeMode = nmaController.getActiveModeByStruct(struct);

        List<NMA> reorderedModesToAdd = new ArrayList<>(nmaController.reorderListNmaContent(modesToAdd));

        if (activeCombination != null && !activeCombination.getNmaSet().isEmpty() && activeMode == null) {
            // Add modes to existing combination, and fire event.
            nmaController.addModeInActiveCombinationOrCreate(struct, reorderedModesToAdd); //Controller takes care of events
        } else if (activeCombination != null && activeMode != null) { //Simplified condition
            // Create new combination from active mode and selected modes
            List<NMA> newCombinationModes = new ArrayList<>(reorderedModesToAdd);
            newCombinationModes.add(activeMode);
            nmaController.removeModeInActiveModeStructMap(struct, false); //No event, managed in controller
            nmaController.addModeInActiveCombinationOrCreate(struct, newCombinationModes); //Controller takes care of events.
        } else { //Case where there is no active mode and no active combination
            nmaController.addModeInActiveCombinationOrCreate(struct, reorderedModesToAdd);
        }
    }

    private void updateGUIAfterModeAddition(Structure struct) {
        // Prepare updated nmaListSel content
        List<NMA> currentContent = Collections.list(nmaListSelModel.elements());

        NMACombination activeCombination = nmaController.getActiveCombinationByStruct(struct);

        final List<NMA> updatedNmaListSelContent = activeCombination != null
                ? nmaController.reorderListNmaContent(new ArrayList<>(new LinkedHashSet<NMA>(currentContent) {
                    {
                        addAll(activeCombination.getNmaSet());
                    }
                }))
                : new ArrayList<>(currentContent);

        // Update nmaListSel model with reordered content
        withNmaListSelListenerDisabled(() -> {
            nmaListSelModel.clear();
            ADDModesToNmaListSelByStruct(struct, updatedNmaListSelContent, true, false);
        });

        // Clear selection if all modes are in the combination
        if (activeCombination != null && nmaListSelModel.size() == activeCombination.getNmaSet().size()) {
            nmaListSelClearSelection(struct, false, true);
        }

        refreshGUI(struct);
        setGUIEnabled(true, true, true);
    }

    /*
    private void removeModeButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_removeModeButtonActionPerformed

    }//GEN-LAST:event_removeModeButtonActionPerformed
*/
    private void removeModeButtonActionPerformed(java.awt.event.ActionEvent evt) {
        SwingUtilities.invokeLater(() -> {
            Structure selectedStructure = nmaController.getSelectedStructure();
            if (selectedStructure == null) {
                return;
            }

            List<NMA> selectedModes = nmaListSel.getSelectedValuesList();
            if (selectedModes.isEmpty()) {
                return;
            }

            nmaController.getAsyncStateHandler().signalStateChange();
            try {
                removeSelectedModesFromWorkingGroup(selectedStructure, selectedModes);
            } finally {
                nmaController.getAsyncStateHandler().signalStateStable();
            }

            updateGUIAfterModeRemoval(selectedStructure);
        });
    }

    private void removeSelectedModesFromWorkingGroup(Structure selectedStructure, List<NMA> selectedModes) {
        // Remove the selected modes from the active combination
        nmaController.removeModeInActiveCombination(selectedStructure, selectedModes);

        // Remove selected indices from the nmaListSelIndexSet
        int[] selectedIndices = nmaListSel.getSelectedIndices();
        for (int index : selectedIndices) {
            nmaController.removeModeIndexFromNmaListSelIndexSet(selectedStructure, index);
        }

        // Remove modes from the list model
        withNmaListSelListenerDisabled(() -> {
            for (NMA mode : selectedModes) {
                nmaListSelModel.removeElement(mode);
            }
        });

        // Handle active mode or combination update
        NMA activeMode = nmaController.getActiveModeByStruct(selectedStructure);
        if (activeMode != null && selectedModes.contains(activeMode)) {
            nmaController.removeModeInActiveModeStructMap(selectedStructure, false);
            updateActiveCombinationAfterRemoval(selectedStructure);
        } else {
            NMACombination activeCombination = nmaController.getActiveCombinationByStruct(selectedStructure);
            if (activeCombination != null) {
                Set<NMA> updatedCombination = new HashSet<>(activeCombination.getNmaSet());
                updatedCombination.removeAll(selectedModes);
                nmaController.replaceOrCreateModeListInActiveCombination(selectedStructure, new ArrayList<>(updatedCombination), false, true);
            }
        }
    }

    private void updateActiveCombinationAfterRemoval(Structure selectedStructure) {
        List<NMA> remainingModes = Collections.list(nmaListSelModel.elements());
        if (!remainingModes.isEmpty()) {
            nmaController.replaceOrCreateModeListInActiveCombination(selectedStructure, remainingModes, false, true);
        } else {
            nmaController.removeActiveCombination(selectedStructure, true);
        }
    }

    private void updateGUIAfterModeRemoval(Structure selectedStructure) {
        nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
            // Update the active NMA list in the GUI state
            List<NMA> updatedNmaListSelContent = Collections.list(nmaListSelModel.elements());
            nmaController.setActiveNmaListSelMapByStruct(selectedStructure, updatedNmaListSelContent, true);

            // Update the selection state
            NMACombination activeCombination = nmaController.getActiveCombinationByStruct(selectedStructure);
            if (activeCombination != null && activeCombination.getNmaSet().equals(new HashSet<>(updatedNmaListSelContent))) {
                // If all remaining modes form the active combination, clear the selection
                nmaListSelClearSelection(selectedStructure, false, true);
            } else {
                // Otherwise, update the selection to reflect the current state
                Set<Integer> remainingSelectedIndices = nmaController.getNmaListSelIndexSetByStruct(selectedStructure);
                if (remainingSelectedIndices != null && !remainingSelectedIndices.isEmpty()) {
                    SETSelectedIndicesNmaListSel(ArrayUtils.toObject(remainingSelectedIndices.stream().mapToInt(Number::intValue).toArray()));
                }
            }

            refreshGUI(selectedStructure);
            setGUIEnabled(true, true, true);
        });
    }

    private void VoronoiButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_VoronoiButtonActionPerformed
        Tunnel tunnel = nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure());

        nmaController.clearVoronoiBuffers();
        GlobalSelection sel = (GlobalSelection) selectionComboBox.getSelectedItem();
        nmaController.computeVoronoiDiagram(getSelectedStructure(), new ArrayList<>(sel.getAtoms()));
        nmaController.visualizeVoronoiDiagram(getSelectedStructure(), getSelectedStructure().getCurrentKeyframe());
    }//GEN-LAST:event_VoronoiButtonActionPerformed

    private void isWholeSetRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_isWholeSetRadioButtonActionPerformed
        nmaController.setIsWholeSet(isWholeSetRadioButton.isSelected());
    }//GEN-LAST:event_isWholeSetRadioButtonActionPerformed

    private void isRawModesRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_isRawModesRadioButtonActionPerformed
        nmaController.setIsRawModes(isRawModesRadioButton.isSelected());
    }//GEN-LAST:event_isRawModesRadioButtonActionPerformed

    private void isOnlyCalphasRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_isOnlyCalphasRadioButtonActionPerformed
        nmaController.setIsOnlyCalphas(isOnlyCalphasRadioButton.isSelected());
    }//GEN-LAST:event_isOnlyCalphasRadioButtonActionPerformed

    private void isNmVecNormalizedRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_isNmVecNormalizedRadioButtonActionPerformed
        nmaController.setIsNmVecNormalized(isNmVecNormalizedRadioButton.isSelected());
    }//GEN-LAST:event_isNmVecNormalizedRadioButtonActionPerformed

    private void selectionComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_selectionComboBoxActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_selectionComboBoxActionPerformed

    private void ClearVoronoiButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_ClearVoronoiButtonActionPerformed
        nmaController.clearVoronoiDiagram(getSelectedStructure(), getSelectedStructure().getCurrentKeyframe());
    }//GEN-LAST:event_ClearVoronoiButtonActionPerformed

    private void solutionComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_solutionComboBoxActionPerformed
        nmaController.setActiveTunnelSolution(solutionComboBox.getSelectedItem());
    }//GEN-LAST:event_solutionComboBoxActionPerformed

    private void vertexThresholdSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_vertexThresholdSpinnerStateChanged
        nmaController.setVertexThreshold(getPreciseDoubleValue(vertexThresholdSpinner));
    }//GEN-LAST:event_vertexThresholdSpinnerStateChanged

    private void firstSnapshotJSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_firstSnapshotJSpinnerStateChanged
        nmaController.setFirstSnapshotForComparison((Integer) firstSnapshotJSpinner.getValue());
    }//GEN-LAST:event_firstSnapshotJSpinnerStateChanged

    private void secondSnapshotJSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_secondSnapshotJSpinnerStateChanged
        nmaController.setSecondSnapshotForComparison((Integer) secondSnapshotJSpinner.getValue());
    }//GEN-LAST:event_secondSnapshotJSpinnerStateChanged

    private void motionButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_motionButtonActionPerformed
        if (!nmaController.getVoronoiSpheresSnapMap().isEmpty()) {
            nmaController.setEmptyVoronoiSpheresSnapMap();
        }

        nmaController.motionModelling();

        //renderManager.activateStructureRenderingType(WaterArrowsRenderingType.WATER_ARROW_3D);
        renderManager.activateStructureRenderingType(NMARenderingType.NMA_VORONOI_VERTICES);
        renderManager.activateStructureRenderingType(NMARenderingType.NMA_VORONOI);
        renderManager.refresh();
        RenderingRefresher.requestRefresh();
    }//GEN-LAST:event_motionButtonActionPerformed

    private void isAChainFilterRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_isAChainFilterRadioButtonActionPerformed
        nmaController.setIsAChainFilter(isAChainFilterRadioButton.isSelected());
    }//GEN-LAST:event_isAChainFilterRadioButtonActionPerformed

    private void trajToAllTunnelsCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_trajToAllTunnelsCheckBoxActionPerformed
        nmaController.setTrajToAllTunnels(trajToAllTunnelsCheckBox.isSelected());
    }//GEN-LAST:event_trajToAllTunnelsCheckBoxActionPerformed

    private void correlationsSpinnerPos1StateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_correlationsSpinnerPos1StateChanged
        NMAController.getDefault().setCorrelationThresholdPos((float) getPreciseDoubleValue(correlationsSpinnerPos1) / 100f);
    }//GEN-LAST:event_correlationsSpinnerPos1StateChanged

    private void correlationsSpinnerNeg1StateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_correlationsSpinnerNeg1StateChanged
        NMAController.getDefault().setCorrelationThresholdNeg((float) getPreciseDoubleValue(correlationsSpinnerNeg1) / 100f);
    }//GEN-LAST:event_correlationsSpinnerNeg1StateChanged

    private void jButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton1ActionPerformed
        nmaController.selectActiveTunnelLiningResidues(nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()));
    }//GEN-LAST:event_jButton1ActionPerformed

    private void isTrajMinimizedActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_isTrajMinimizedActionPerformed
        nmaController.setTrajMinimized(isTrajMinimized.isSelected());
    }//GEN-LAST:event_isTrajMinimizedActionPerformed

    private void updateModeInfoTooltip() {
        Structure activeStructure = nmaController.getSelectedStructure();
        if (activeStructure != null) {
            String modeInfo = nmaController.getActiveTrajectoryModes(activeStructure);
            if (modeInfo != null) {
                String formattedModeInfo = formatModeInfo(modeInfo);
                modeInfoLabel.setToolTipText("Active mode(s) for current trajectory: " + formattedModeInfo);
            } else {
                modeInfoLabel.setToolTipText("No active trajectory");
            }
        } else {
            modeInfoLabel.setToolTipText("No active structure");
        }
    }

    private String formatModeInfo(String modeInfo) {
        if (modeInfo == null || modeInfo.isEmpty()) {
            return "No modes selected";
        }

        List<Integer> modeNumbers = Arrays.stream(modeInfo.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(Integer::parseInt)
                .sorted()
                .collect(Collectors.toList());

        if (modeNumbers.isEmpty()) {
            return "No modes selected";
        }

        if (modeNumbers.size() == 1) {
            return "Mode " + modeNumbers.get(0);
        }

        List<String> ranges = new ArrayList<>();
        int start = modeNumbers.get(0);
        int prev = start;

        for (int i = 1; i <= modeNumbers.size(); i++) {
            if (i == modeNumbers.size() || modeNumbers.get(i) != prev + 1) {
                if (start == prev) {
                    ranges.add("Mode " + start);
                } else if (start == prev - 1) {
                    ranges.add("Mode " + start + ", Mode " + prev);
                } else {
                    ranges.add("Modes " + start + " to " + prev);
                }
                if (i < modeNumbers.size()) {
                    start = modeNumbers.get(i);
                    prev = start;
                }
            } else {
                prev = modeNumbers.get(i);
            }
        }

        return String.join(", ", ranges);
    }

    private Set<Integer> getTargetIndicesForNmaListSel(NMA activeMode, NMACombination activeComb) {
        // --- For nmaListSel (bulk list) ---
        Set<Integer> targetIndicesNma = new TreeSet<>();
        List<NMA> nmaList = Collections.list(nmaListSelModel.elements());

        if (activeComb != null && !activeComb.getNmaSet().isEmpty()) {
            // If an active combination exists, sort its modes and find their indices.
            List<NMA> combList = new ArrayList<>(activeComb.getNmaSet());
            combList.sort(Comparator.comparingInt(NMA::getNumber));
            for (NMA mode : combList) {
                int idx = nmaList.indexOf(mode);
                if (idx >= 0) {
                    targetIndicesNma.add(idx);
                }
            }
        } else if (activeMode != null) {
            int idx = nmaList.indexOf(activeMode);
            if (idx >= 0) {
                targetIndicesNma.add(idx);
            }
        }
        return targetIndicesNma;
    }

    Set<Integer> getTargetIndicesForTestListSel(NMA activeMode, NMACombination activeComb) {
        // --- For testListSel (fixed full list) ---
        Set<Integer> targetIndicesTest = new TreeSet<>();
        List<NMA> testList = new ArrayList<>();
        for (int i = 0; i < testListSelModel.getSize(); i++) {
            testList.add(testListSelModel.getElementAt(i));
        }

        if (activeComb != null && !activeComb.getNmaSet().isEmpty()) {
            // For an active combination, select the corresponding indices in the full list.
            List<NMA> combList = new ArrayList<>(activeComb.getNmaSet());
            combList.sort(Comparator.comparingInt(NMA::getNumber));
            for (NMA mode : combList) {
                int idx = testList.indexOf(mode);
                if (idx >= 0) {
                    targetIndicesTest.add(idx);
                }
            }
        } else if (activeMode != null) {
            int idx = testList.indexOf(activeMode);
            if (idx >= 0) {
                targetIndicesTest.add(idx);
            }
        } else {
            // If no active selection exists, use the current slider range.
            int lower = getModeRangeSliderValueLower();
            int upper = getModeRangeSliderValueUpper();
            for (int i = 0; i < testList.size(); i++) {
                NMA mode = testList.get(i);
                int modeNum = mode.getNumber() + 1;
                if (modeNum >= lower && modeNum <= upper) {
                    targetIndicesTest.add(i);
                }
            }
        }
        return targetIndicesTest;
    }

    /**
     * Synchronizes the selection for both nmaListSel and testListSel based on
     * the active selection stored in the controller.
     *
     * For nmaListSel, the list content is the bulk (slider-controlled) range.
     * For testListSel, the list content is fixed (all modes), and its selection
     * is computed accordingly.
     */
    private void updateSharedListSelection(Structure struct) {
        if (struct == null) {
            return;
        }

        // Retrieve the active selection from the controller:
        // either a single active mode or an active combination.
        NMA activeMode = nmaController.getActiveModeByStruct(struct);
        NMACombination activeComb = nmaController.getActiveCombinationByStruct(struct);

        // --- For nmaListSel (bulk list) ---
        Set<Integer> targetIndicesNma = getTargetIndicesForNmaListSel(activeMode, activeComb);

        // --- For testListSel (fixed full list) ---
        Set<Integer> targetIndicesTest = getTargetIndicesForTestListSel(activeMode, activeComb);

        // --- Update both JLists while disabling their listeners ---
        withNmaListSelListenerDisabled(() -> {
            SETSelectedIndicesNmaListSel(targetIndicesNma.toArray(new Integer[0]));
        });
        withTestListSelListenerDisabled(() -> {
            SETSelectedIndicesTestListSel(targetIndicesTest.toArray(new Integer[0]));
        });

        // Optionally update the controller's memoization with the new selections.
        nmaController.setNmaListSelIndexMapByStruct(struct, new HashSet<>(targetIndicesNma));
        nmaController.setTestListSelIndexMapByStruct(struct, new HashSet<>(targetIndicesTest));
    }

    private void handleNmaListSelValueChanged(Structure struct) {
        if (struct == null || isHandlingCombinationChange) {
            return;
        }
        List<NMA> selectedModes = nmaListSel.getSelectedValuesList();
        if (selectedModes.size() == 1) {
            nmaController.userSelectedSingleMode(struct, selectedModes.get(0));
        } else if (!selectedModes.isEmpty()) {
            nmaController.userSelectedModeCombination(struct, selectedModes);
        } else {
            nmaController.userClearedSelection(struct);
        }
        // After processing the change, update both lists from the shared controller state.
        updateSharedListSelection(struct);
        // Also, update the slider based on the active combination.
        syncSliderFromActiveSelection(struct);
    }

    private void handleTestListSelValueChanged(Structure struct) {
        if (struct == null || isHandlingCombinationChange) {
            return;
        }
        List<NMA> selectedModes = testListSel.getSelectedValuesList();
        Set<Integer> selectedIndices = new TreeSet<>();
        for (int idx : testListSel.getSelectedIndices()) {
            selectedIndices.add(idx);
        }
        if (selectedModes.size() == 1) {
            nmaController.userSelectedSingleModeFromTestList(struct, selectedModes.get(0), testListSel.getSelectedIndex());
        } else if (!selectedModes.isEmpty()) {
            nmaController.userSelectedModeCombinationFromTestList(struct, selectedModes, selectedIndices);
        } else {
            nmaController.userClearedSelection(struct);
        }
        // Synchronize the shared selection after processing.
        updateSharedListSelection(struct);
        // Also, update the slider based on the active combination.
        syncSliderFromActiveSelection(struct);
    }

    private void updateNmaListSel(Structure struct, boolean reloadContent) {
        if (struct == null) {
            return;
        }

        // 1. Determine the slider range content.
        NMACombination activeCombination = nmaController.getActiveCombinationByStruct(struct);
        NMA activeMode = nmaController.getActiveModeByStruct(struct);

        Set<NMA> nmaCombinationModeSet = new LinkedHashSet<>();
        if (activeCombination != null) {
            nmaCombinationModeSet.addAll(activeCombination.getNmaSet());
        } else if (activeMode != null) {
            nmaCombinationModeSet.add(activeMode);
        }
        // check for memomized combination discontinuous
        final List<NMA> newModeList = nmaController.useSavedDiscontinuousCombOrReloadFromSlider(struct, nmaCombinationModeSet,
                getModeRangeSliderValueLower(), getModeRangeSliderValueUpper());

        // Get current model content (if any).
        final AtomicReference<List<NMA>> currentModelContent = new AtomicReference<>(nmaController.reorderListNmaContent(Collections.list(nmaListSelModel.elements())));

        withNmaListSelListenerDisabled(() -> {
            // (A) If we want to reload the content (e.g. due to a slider change),
            // then clear and repopulate the model.
            if (reloadContent) {
                nmaListSelModel.clear();
                ADDModesToNmaListSelByStruct(struct, newModeList, false, false);
                // Refresh our view of the current content after reloading.
                currentModelContent.set(nmaController.reorderListNmaContent(Collections.list(nmaListSelModel.elements())));
            }

            // (B) Handle the Active Mode case first.
            if (activeMode != null) {
                int index = currentModelContent.get().indexOf(activeMode);
                if (index >= 0) {
                    SETSelectedIndicesNmaListSel(new Integer[]{index});
                    nmaController.setNmaListSelIndexMapByStruct(struct, Collections.singleton(index));
                } else {
                    // The active mode is missing—add it and then select.
                    ADDModesToNmaListSelByStruct(struct, new ArrayList<>(Collections.singleton(activeMode)), false, false);
                    currentModelContent.set(nmaController.reorderListNmaContent(Collections.list(nmaListSelModel.elements())));
                    index = currentModelContent.get().indexOf(activeMode);
                    if (index >= 0) {
                        SETSelectedIndicesNmaListSel(new Integer[]{index});
                        nmaController.setNmaListSelIndexMapByStruct(struct, Collections.singleton(index));
                    } else {
                        // As a fallback, clear selection using our single point of entry.
                        nmaListSelClearSelection(struct, false, true);
                    }
                }

                // Before returning do update the memoized nmaListSel content
                nmaController.setActiveNmaListSelMapByStruct(struct,
                        nmaController.reorderListNmaContent(Collections.list(nmaListSelModel.elements())), true);

                return; // Done with active mode.
            }

            // (C) Handle the Active Combination case.
            if (activeCombination != null) {
                // Compute the combination list (sorted) from the active combination.
                final List<NMA> combinationList = nmaController.reorderListNmaContent(new ArrayList<>(activeCombination.getNmaSet()));

                // If the current model already includes all items of the active combination...
                if (currentModelContent.get().containsAll(combinationList)) {
                    // In the case where the combination covers the entire model, clear selection
                    // (indicating that the full slider range is active).
                    if (currentModelContent.get().size() == combinationList.size()) {
                        nmaListSelClearSelection(struct, false, true);
                    } else {
                        // Otherwise, simply update the selection indices.
                        List<Integer> indices = combinationList.stream()
                                .map(currentModelContent.get()::indexOf)
                                .filter(idx -> idx >= 0)
                                .collect(Collectors.toList());
                        SETSelectedIndicesNmaListSel(indices.toArray(new Integer[0]));
                        nmaController.setNmaListSelIndexMapByStruct(struct, new HashSet<>(indices));
                    }
                } else if (reloadContent) {
                    // If we are allowed to reload content (e.g. slider update) and the current model
                    // does not reflect the active combination, then update the model.
                    Set<NMA> modesToAdd = new LinkedHashSet<>(combinationList);
                    modesToAdd.removeAll(currentModelContent.get());
                    List<NMA> modesToRemove = new ArrayList<>(currentModelContent.get());
                    modesToRemove.removeAll(combinationList);

                    if (!modesToRemove.isEmpty()) {
                        modesToRemove.forEach(nmaListSelModel::removeElement);
                    }
                    if (!modesToAdd.isEmpty()) {
                        ADDModesToNmaListSelByStruct(struct, new ArrayList<>(modesToAdd), false, false);
                    }
                    // Refresh our view of the current model content.
                    currentModelContent.set(nmaController.reorderListNmaContent(Collections.list(nmaListSelModel.elements())));
                    List<Integer> indices = combinationList.stream()
                            .map(currentModelContent.get()::indexOf)
                            .filter(idx -> idx >= 0)
                            .collect(Collectors.toList());
                    SETSelectedIndicesNmaListSel(indices.toArray(new Integer[0]));
                    nmaController.setNmaListSelIndexMapByStruct(struct, new HashSet<>(indices));

                    // In reloadContent mode the memoized nmaListSelContent has to be refreshed
                    nmaController.setActiveNmaListSelMapByStruct(struct,
                            nmaController.reorderListNmaContent(Collections.list(nmaListSelModel.elements())), true);
                } else {
                    // In a user sub-selection (reloadContent == false) scenario,
                    // if the model does not perfectly reflect the combination,
                    // we simply update the selection indices based on what is present.
                    List<Integer> indices = combinationList.stream()
                            .map(currentModelContent.get()::indexOf)
                            .filter(idx -> idx >= 0)
                            .collect(Collectors.toList());
                    if (!indices.isEmpty()) {
                        SETSelectedIndicesNmaListSel(indices.toArray(new Integer[0]));
                        nmaController.setNmaListSelIndexMapByStruct(struct, new HashSet<>(indices));
                    } else {
                        // Fallback: clear selection using our helper.
                        nmaListSelClearSelection(struct, false, true);
                    }
                }
                return; // Done with active combination.
            }

            // (D) If there is neither an active mode nor an active combination,
            // clear the selection using our centralized helper.
            nmaListSelClearSelection(struct, false, true);
        });
    }

    private void updateNMAListSelContent(Structure struct, NMACombination combination, boolean isFromWorkspace) {
        nmaController.getAsyncStateHandler().signalStateChange();

        // 1. Start with the current memoized nmaListSel content
        List<NMA> nmaListSelModes = nmaController.getActiveNmaListSelMapByStruct(struct);
        if (nmaListSelModes == null) {
            return;
        }

        // 2. Check if combination is newer than memoized content and should have precedence
        boolean shouldUpdateFromCombination = false;

        // Update from combination if:
        // - Coming from workspace with empty list, OR
        // - The combination contains modes not in the current list
        if (isFromWorkspace && nmaListSelModes.isEmpty()) {
            shouldUpdateFromCombination = true;
        } else if (combination != null && !combination.getNmaSet().isEmpty()) {
            // Check if all combination modes are already in the list
            Set<NMA> combinationModes = new HashSet<>(combination.getNmaSet());
            Set<NMA> currentModes = new HashSet<>(nmaListSelModes);

            // If the combination has modes not in the current list, update from combination
            if (!currentModes.containsAll(combinationModes)) {
                shouldUpdateFromCombination = true;
            }
        }

        // If we should update from the combination, ensure all its modes are included
        if (shouldUpdateFromCombination && combination != null) {
            // Create a set to avoid duplicates while preserving existing modes
            //Set<NMA> combinedModes = new HashSet<>(nmaListSelModes);
            Set<NMA> combinedModes = new HashSet<>();
            combinedModes.addAll(combination.getNmaSet());
            nmaListSelModes = new ArrayList<>(combinedModes);
        }

        // Apply reordering to ensure a sorted list.
        List<NMA> sortedList = nmaController.reorderListNmaContent(nmaListSelModes);

        // Create a new model (we use an ArrayList here to preserve order)
        DefaultListModel<NMA> newModel = new DefaultListModel<>();
        for (NMA mode : sortedList) {
            newModel.addElement(mode);
        }

        // Update the nmaListSel model if it has changed.
        if (!newModel.equals(nmaListSelModel)) {
            // Use withListenerDisabled to avoid triggering events
            withNmaListSelListenerDisabled(() -> {
                nmaListSelModel.clear();
                // Add the modes in the order of sortedList.
                ADDModesToNmaListSelByStruct(struct, sortedList, true, true);
            });
        }

        // Update the active list in the controller to match what we just set
        if (shouldUpdateFromCombination) {
            nmaController.setActiveNmaListSelMapByStruct(struct, sortedList, true);
        }

        nmaController.getAsyncStateHandler().signalStateStable();
    }

    private void refreshGUI(Structure struct) {
        SwingUtilities.invokeLater(() -> {
            nmaController.colorChangedFluctuations(struct);

            if (nmaController.getDataset(NMADataType.NMA) != null) {
                nmaController.getDataset(NMADataType.NMA).repaintJFreeChart();
            }

            refreshGUI(false);
        });
    }

    private void nmaListSelClearSelection(Structure structure, boolean isNmaListSelListenerNotified, boolean isNmaListIndexRemoved) {
        if (isNmaListSelListenerNotified) {
            nmaListSel.clearSelection();
        } else {
            withNmaListSelListenerDisabled(() -> nmaListSel.clearSelection());
        }
        if (isNmaListIndexRemoved) {
            nmaController.removeStructInNmaListSelIndexMapByStruct(structure);
        }
    }

    private void testListSelClearSelection(Structure structure, boolean isTestListSelListenerNotified, boolean isTestListIndexRemoved) {
        if (isTestListSelListenerNotified) {
            testListSel.clearSelection();
        } else {
            withTestListSelListenerDisabled(() -> testListSel.clearSelection());
        }
        if (isTestListIndexRemoved) {
            nmaController.removeStructInTestListSelIndexMapByStruct(structure);
        }
    }

    private void chainListValueChanged(javax.swing.event.ListSelectionEvent evt) {//GEN-FIRST:event_chainListValueChanged
        if (evt.getValueIsAdjusting() || isUpdatingList) {
            return; // Skip processing if the event is part of an ongoing change
        }

        Structure structure = getSelectedStructure();
        if (structure == null) {
            return;
        }

        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                List<String> selectedChains = chainList.getSelectedValuesList();
                Structure selectedStructure = getSelectedStructure();
                if (selectedStructure == null) {
                    return;
                }

                // Update the state
                GUIState guiState = nmaController.getGuiStateByStruct(selectedStructure);
                if (guiState != null) {
                    GUIState updatedState = guiState.withChainList(selectedChains);
                    nmaController.setGuiStateByStruct(updatedState, selectedStructure);
                }
                actionChainListClick();
            }
        });
    }//GEN-LAST:event_chainListValueChanged

    private void jToggleFluctuationActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jToggleFluctuationActionPerformed
        jToggleFluctuationAction();
    }//GEN-LAST:event_jToggleFluctuationActionPerformed

    /**
     * Compute fluctuations for a structure asynchronously after NMA computation
     * This method is extracted and adapted from jToggleFluctuationAction for
     * reuse
     *
     * @param structure The structure to compute fluctuations for
     * @param nmaResult The completed NMA result
     * @param shouldApplyColoring Whether to apply coloring after computation
     * @param progressHandle Optional progress handle for updates
     * @param progressStep The current progress step number
     * @return Promise that completes when fluctuation computation is done
     */
    /**
     * Compute fluctuations for a structure asynchronously after NMA computation
     * UPDATED VERSION accounting for existing
     * setTempComputedForChainListByStruct
     */
    private Promise<Void> computeFluctuationForStructureAsync(
            final Map<Structure, DualComputationState> computationStates,
            final Structure initialActiveStructure,
            final Structure structure,
            final NMAResult nmaResult,
            final boolean shouldApplyColoring,
            final ProgressHandle progressHandle,
            final int progressStep,
            final AtomicInteger completedSteps,
            final int totalSteps,
            final StructureTopComponent structureTopComponent
    ) {
        log.info("Starting automatic fluctuation computation for structure: " + structure.getName());

        List<String> currentChains = nmaController.getActiveChainCompSelectionByStruct(structure);
        final List<String> computationChains = new ArrayList<>(currentChains);

        // CRITICAL: Check if already computing
        if (!nmaController.tryStartFluctuationComputation(structure)) {
            log.warn("Fluctuation computation already in progress for structure: " + structure.getName());
            return Promises.success(null);
        }

        try {
            nmaController.setTempComputedForChainListByStruct(structure, computationChains);

            // Check cache
            Map<NMA, Map<Residue, Double>> cachedFluctMap = nmaController.getFluctMapRawByMode(structure);
            boolean hasCachedFluctuations = cachedFluctMap != null && !cachedFluctMap.isEmpty();
            boolean rawCacheIsValid = false;

            if (hasCachedFluctuations) {
                Set<String> cachedChains = extractAllChainsFromFluctuationMap(cachedFluctMap);
                Set<String> currentChainSet = new HashSet<>(computationChains);

                rawCacheIsValid = cachedChains.equals(currentChainSet);

                if (!rawCacheIsValid) {
                    log.info("Raw fluctuation cache for structure " + structure.getName()
                            + " is stale. Cached chains: " + cachedChains
                            + ", Current chains: " + currentChainSet + ". Clearing raw cache only.");

                    nmaController.clearRawFluctuationData(structure);
                    hasCachedFluctuations = false; // Force recomputation
                }
            }

            if (hasCachedFluctuations && rawCacheIsValid) {
                log.info("Using valid cached raw fluctuations for structure: " + structure.getName());

                // ============ NEW: Update DualComputationState for cache hit ============
                DualComputationState state = computationStates.get(structure);
                if (state != null) {
                    synchronized (state.lock) {
                        state.fluctuationAttempted = true;
                        state.fluctuationCompleted = true;
                    }
                }

                SwingUtilities.invokeLater(() -> {
                    preserveAndRefreshChainState(structure, computationChains);
                    nmaController.fireFluctuationsComputed(Collections.singletonList(structure));

                    if (shouldApplyColoring) {
                        applyFluctuationColoring(structure, true);
                        updateFluctuationToggleState(structure, true);
                    }
                });

                if (progressHandle != null) {
                    int steps = completedSteps.incrementAndGet();
                    progressHandle.progress(
                            "Fluctuations retrieved from cache for " + structure.getName(),
                            steps
                    );
                    if (steps >= totalSteps) {
                        progressHandle.finish();
                    }
                }

                // ============ CRITICAL: Release lock and cleanup ============
                nmaController.endFluctuationComputation(structure);
                log.info("Released fluctuation computation lock for structure: " + structure.getName()
                        + " (cache hit)");

                // ============ NEW: Check if all computations complete ============
                checkAndFinalizeComputations(computationStates, initialActiveStructure,
                        structure, structureTopComponent);

                return Promises.success(null);
            }

            // ============ NEW: Mark fluctuation attempt in DualComputationState ============
            DualComputationState dualState = computationStates.get(structure);
            if (dualState != null) {
                synchronized (dualState.lock) {
                    dualState.fluctuationAttempted = true;
                }
            }

            // Compute new fluctuations
            log.info("Computing new fluctuations for structure: " + structure.getName()
                    + " with chains: " + computationChains);

            nmaController.setIsFromWorkspaceVolatile(false);
            List<Chain> savedChainState = saveCurrentChainState(structure);

            return nmaController.computeFluctuations(nmaResult)
                    .whenComplete((result, throwable) -> {
                        try {
                            if (throwable != null) {
                                log.error("Failed to compute fluctuations for structure: "
                                        + structure.getName(), throwable);

                                // ============ NEW: Update DualComputationState with error ============
                                DualComputationState state = computationStates.get(structure);
                                if (state != null) {
                                    synchronized (state.lock) {
                                        state.fluctuationError = (throwable instanceof Exception)
                                                ? (Exception) throwable
                                                : new Exception(throwable);
                                        state.fluctuationCompleted = true; // Mark as complete (failed)
                                    }
                                }

                                if (progressHandle != null) {
                                    SwingUtilities.invokeLater(() -> {
                                        progressHandle.progress(
                                                "Fluctuation computation failed for " + structure.getName(),
                                                progressStep
                                        );
                                    });
                                }

                                // ============ NEW: Still need to check finalization even on error ============
                                // Don't return early - let the finally block handle cleanup
                            } else {
                                // ============ NEW: Verify this computation is still relevant ============
                                if (!nmaController.isCurrentNMAResult(nmaResult)) {
                                    log.warn("Discarding stale fluctuation results for " + structure.getName()
                                            + " - newer computation has completed (result id: " + nmaResult.getId() + ")");

                                    // Mark as complete but don't store or update UI
                                    DualComputationState state = computationStates.get(structure);
                                    if (state != null) {
                                        state.fluctuationCompleted = true;
                                    }
                                    return;
                                }

                                // ============ NEW: Verify chains haven't changed ============
                                if (!chainsMatch(computationChains, currentChains)) {
                                    log.warn("Discarding stale fluctuation results for " + structure.getName()
                                            + " - chains changed during computation (computed: " + computationChains
                                            + ", current: " + currentChains + ")");

                                    // Mark as complete but don't store or update UI
                                    DualComputationState state = computationStates.get(structure);
                                    if (state != null) {
                                        state.fluctuationCompleted = true;
                                    }
                                    return;
                                }

                                log.info("Successfully computed fluctuations for structure: "
                                        + structure.getName() + " (result id: " + nmaResult.getId() + ")");

                                // Set chain state BEFORE invoking on EDT
                                List<Chain> correctChains = structure.getChains().stream()
                                        .filter(c -> computationChains.contains(c.getIdentifier()))
                                        .collect(Collectors.toList());

                                nmaController.setTempComputedForChainListByStruct(structure, computationChains);
                                nmaController.setActiveChainFluctuationsListByStruct(structure, correctChains, false);

                                // ============ CRITICAL: Only update UI if this is the ACTIVE structure ============
                                final Structure currentActiveStructure = nmaController.getSelectedStructure();
                                final boolean isActiveStructure = structure.equals(currentActiveStructure);

                                if (isActiveStructure) {
                                    SwingUtilities.invokeLater(() -> {
                                        nmaController.fireFluctuationsComputed(Collections.singletonList(structure));

                                        if (shouldApplyColoring) {
                                            applyFluctuationColoring(structure, true);
                                            updateFluctuationToggleState(structure, true);
                                        }

                                        if (progressHandle != null) {
                                            progressHandle.progress(
                                                    "Fluctuations computed for " + structure.getName(),
                                                    progressStep
                                            );
                                        }

                                        log.info("Updated UI for active structure: " + structure.getName()
                                                + " with chains: " + computationChains);
                                    });
                                } else {
                                    log.info("Fluctuations computed for background structure: " + structure.getName()
                                            + " - NOT updating UI (active structure is: "
                                            + (currentActiveStructure != null ? currentActiveStructure.getName() : "none") + ")");

                                    if (progressHandle != null) {
                                        progressHandle.progress(
                                                "Fluctuations computed for " + structure.getName() + " (background)",
                                                progressStep
                                        );
                                    }
                                }
                            }
                        } finally {
                            // Release lock after computation
                            nmaController.endFluctuationComputation(structure);
                            log.info("Released fluctuation computation lock for structure: "
                                    + structure.getName() + " (after computation)");

                            // Mark that this structure's dual computation is complete
                            DualComputationState state = computationStates.get(structure);
                            if (state != null) {
                                synchronized (state.lock) {
                                    // ============ NEW: Only mark as completed if no error occurred ============
                                    if (state.fluctuationError == null && throwable == null) {
                                        state.fluctuationCompleted = true;
                                    }
                                    // If there was an error, it was already marked in the error handler above
                                }
                            }

                            if (progressHandle != null) {
                                int steps = completedSteps.incrementAndGet();
                                progressHandle.progress(steps);
                                if (steps >= totalSteps) {
                                    progressHandle.finish();
                                }
                            }

                            // Check if all computations are complete
                            checkAndFinalizeComputations(computationStates, initialActiveStructure,
                                    structure, structureTopComponent);
                        }
                    });
        } catch (Exception e) {
            // Ensure lock is released on any error during setup
            nmaController.endFluctuationComputation(structure);
            log.error("Released fluctuation computation lock due to exception for structure: "
                    + structure.getName(), e);
            throw e;
        }
    }

    /**
     * Extract ALL chains from fluctuation map - more thorough version
     */
    private Set<String> extractAllChainsFromFluctuationMap(Map<NMA, Map<Residue, Double>> fluctMap) {
        Set<String> chains = new HashSet<>();

        if (fluctMap == null || fluctMap.isEmpty()) {
            return chains;
        }

        // Check ALL NMA entries to be thorough
        for (Map<Residue, Double> residueMap : fluctMap.values()) {
            if (residueMap != null) {
                for (Residue residue : residueMap.keySet()) {
                    if (residue != null && residue.getChain() != null) {
                        String chainId = residue.getChain().getIdentifier();
                        if (chainId != null && !chainId.isEmpty()) {
                            chains.add(chainId);
                        }
                    }
                }
                // Once we have all chains from one map, we can break
                if (!chains.isEmpty()) {
                    break;
                }
            }
        }

        log.debug("Extracted ALL chains from fluctuation map: " + chains);
        return chains;
    }

    /**
     * Save current chain state before computation
     */
    private List<Chain> saveCurrentChainState(Structure structure) {
        List<Chain> currentState = nmaController.getActiveChainFluctuationsListByStruct(structure);
        return currentState != null ? new ArrayList<>(currentState) : new ArrayList<>();
    }

    /**
     * Preserve and refresh chain state when using cache
     */
    private void preserveAndRefreshChainState(Structure structure, List<String> computationChains) {
        // Ensure correct chains are set
        List<Chain> correctChains = structure.getChains().stream()
                .filter(c -> computationChains.contains(c.getIdentifier()))
                .collect(Collectors.toList());

        nmaController.setTempComputedForChainListByStruct(structure, computationChains);
        nmaController.setActiveChainFluctuationsListByStruct(structure, correctChains, true); // Fire event

        // Force refresh
        FluctuationTopComponent fluctComp = (FluctuationTopComponent) WindowManager.getDefault().findTopComponent("FluctuationTopComponent");

        if (fluctComp != null && fluctComp.isOpened()) {
            fluctComp.refresh();
        }
    }

    /**
     * Apply fluctuation coloring to a structure Extracted from
     * jToggleFluctuationAction for reuse
     */
    private void applyFluctuationColoring(Structure structure, boolean enable) {
        try {
            if (enable) {
                // Set global flag for fluctuation coloring
                nmaController.setIsColorStrategyFluctWanted(true);

                // Get and apply NMA coloring strategy
                ColoringStrategy nmaColoringStrategy = structureColorController
                        .getColoringStrategy(structureColorController.RESIDUE_COLORING_TYPE,
                                "NormalModeColoringStrategy");

                structureColorController.setColoringStrategy(nmaColoringStrategy, structure);
                nmaController.colorChangeForStructuresAndRefresh();

                // Update state maps
                nmaController.setActionFluctuationBooleanStructMap(structure, true);
                updateFluctuationStructureState(structure, true);
                handleChainComputations(structure);
            } else {
                // Apply default atom coloring
                nmaController.setIsColorStrategyFluctWanted(false);

                ColoringStrategy atomColoringStrategy = structureColorController
                        .getColoringStrategy(structureColorController.ATOM_COLORING_TYPE,
                                "Atom element (structure)");

                handleStructureToggleOff(structure, atomColoringStrategy);
            }
        } catch (Exception ex) {
            log.error("Error applying coloring strategy to structure: "
                    + structure.getName(), ex);
        }
    }

    /**
     * Update the fluctuation toggle button state for a structure
     */
    private void updateFluctuationToggleState(Structure structure, boolean computed) {
        // Only update if this is the currently selected structure
        Structure currentStructure = nmaController.getSelectedStructure();
        if (currentStructure != null && currentStructure.equals(structure)) {
            // Update toggle button to reflect computed state
            // Prevent recursive listener triggers
            updatingToggleButton = true;
            try {
                jToggleFluctuation.setSelected(computed);
            } finally {
                updatingToggleButton = false;
            }
        }
    }

    /**
     * Modified jToggleFluctuationAction to handle auto-computation conflict
     */
    private void jToggleFluctuationAction() {
        // Ignore programmatic changes
        if (updatingToggleButton) {
            return;
        }

        // Check if auto-computation is in progress
        if (autoFluctuationInProgress) {
            NotifyDescriptor.Message msg = new NotifyDescriptor.Message(
                    "Automatic fluctuation computation is in progress.\n"
                    + "Please wait for it to complete before manual toggling.",
                    NotifyDescriptor.INFORMATION_MESSAGE
            );
            DialogDisplayer.getDefault().notify(msg);

            // Reset toggle to previous state
            jToggleFluctuation.setSelected(!jToggleFluctuation.isSelected());
            return;
        }

        // Get all selected structures
        Set<Structure> selectedStructures = getSelectedStructuresFromFirst();
        if (selectedStructures == null || selectedStructures.isEmpty()) {
            return;
        }

        if (jToggleFluctuation.isSelected()) {
            // Split structures into those needing computation and those with cached results
            Map<Boolean, Set<Structure>> structuresByComputationState = selectedStructures.stream()
                    .filter(structure -> {
                        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
                        return nmaResult.isPresent();
                    })
                    .collect(Collectors.groupingBy(
                            structure -> {
                                return !nmaController.getFluctMapRawByMode(structure).isEmpty();
                            },
                            Collectors.toSet()
                    ));

            Set<Structure> structuresNeedingComputation = structuresByComputationState.getOrDefault(false, Collections.emptySet());
            Set<Structure> structuresWithCachedResults = structuresByComputationState.getOrDefault(true, Collections.emptySet());

            // Set global flag for fluctuation coloring
            nmaController.setIsColorStrategyFluctWanted(true);

            // Handle structures with cached results immediately
            if (!structuresWithCachedResults.isEmpty()) {
                ColoringStrategy nmaColoringStrategy = structureColorController
                        .getColoringStrategy(structureColorController.RESIDUE_COLORING_TYPE, "NormalModeColoringStrategy");

                structuresWithCachedResults.forEach(structure -> {
                    try {
                        structureColorController.setColoringStrategy(nmaColoringStrategy, structure);
                        nmaController.colorChangeForStructuresAndRefresh();

                        // Update state
                        nmaController.setActionFluctuationBooleanStructMap(structure, true);
                        updateFluctuationStructureState(structure, true);
                        handleChainComputations(structure);
                    } catch (Exception ex) {
                        log.error("Error applying cached coloring strategy to structure: " + structure.getName(), ex);
                    }
                });
            }

            // Only proceed with computation if there are structures needing it
            if (!structuresNeedingComputation.isEmpty()) {
                // ============ NEW: Filter structures that can acquire lock ============
                Set<Structure> structuresReadyForComputation = new HashSet<>();
                for (Structure structure : structuresNeedingComputation) {
                    if (nmaController.tryStartFluctuationComputation(structure)) {
                        structuresReadyForComputation.add(structure);
                        log.info("Acquired fluctuation lock for: " + structure.getName());
                    } else {
                        log.warn("Fluctuation computation already in progress for: " + structure.getName()
                                + " - skipping");
                    }
                }

                if (structuresReadyForComputation.isEmpty()) {
                    log.info("No structures available for computation (all locked)");
                    return;
                }

                // Disable GUI components during computation
                setGUIEnabled(false, false, false);

                // Lock structures needing computation
                structuresNeedingComputation.forEach(structure
                        -> structureController.lockStructureWrite(structure));

                // Create promises only for structures needing computation
                List<Promise<Void>> computationPromises = structuresNeedingComputation.stream()
                        .map(structure -> {
                            Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
                            nmaController.setIsFromWorkspaceVolatile(false);
                            return nmaController.computeFluctuations(nmaResult.get());
                        })
                        .collect(Collectors.toList());

                // Handle newly computed results
                Promises.all(computationPromises)
                        .whenComplete((voids, throwable) -> {
                            WindowManager.getDefault().invokeWhenUIReady(() -> {
                                // Unlock all structures first
                                structuresNeedingComputation.forEach(structure
                                        -> structureController.unlockStructureWrite(structure));

                                try {
                                    if (throwable == null) {
                                        // Moving the fluctuation fireing at whenComplete
                                        nmaController.fireFluctuationsComputed(new ArrayList<>(structuresNeedingComputation));

                                        ColoringStrategy nmaColoringStrategy = structureColorController
                                                .getColoringStrategy(structureColorController.RESIDUE_COLORING_TYPE, "NormalModeColoringStrategy");

                                        // Apply coloring to each structure sequentially
                                        for (Structure structure : structuresNeedingComputation) {
                                            try {
                                                // Apply coloring strategy for this structure
                                                structureColorController.setColoringStrategy(nmaColoringStrategy, structure);

                                                // Update state before firing color change
                                                nmaController.setActionFluctuationBooleanStructMap(structure, true);
                                                updateFluctuationStructureState(structure, true);
                                                handleChainComputations(structure);

                                                // Fire color change for this structure
                                                nmaController.colorChangeForStructuresAndRefresh();
                                            } catch (Exception ex) {
                                                log.error("Error applying coloring strategy to structure: " + structure.getName(), ex);
                                            }
                                        }
                                    }
                                } finally {
                                    // ============ NEW: Release locks ============
                                    structuresReadyForComputation.forEach(structure -> {
                                        nmaController.endFluctuationComputation(structure);
                                        log.info("Released fluctuation lock for: " + structure.getName());
                                    });

                                    setGUIEnabled(true, false, false);
                                }
                            });
                        });
            }
        } else {
            // Set global flag for fluctuation coloring
            nmaController.setIsColorStrategyFluctWanted(false);

            ColoringStrategy atomColoringStrategy = structureColorController
                    .getColoringStrategy(structureColorController.ATOM_COLORING_TYPE, "Atom element (structure)");

            // Handle toggle off for all selected structures that have computed fluctuations
            selectedStructures.forEach(structure -> {
                // Only toggle off structures that have computed fluctuations
                if (!nmaController.getFluctMapRawByMode(structure).isEmpty()) {
                    handleStructureToggleOff(structure, atomColoringStrategy);
                }
            });
        }

        // Update toggle button state based on selected structures
        updateFluctuationToggleButtonState(selectedStructures);
    }

    private void updateFluctuationStructureState(Structure structure, boolean isOn) {
        Boolean currentState = nmaController.getFluctuationBooleanStructMap()
                .getOrDefault(structure, false);
        if (currentState != isOn) {
            nmaController.setFluctuationBooleanStructMap(structure, isOn);
        }
    }

    private void handleChainComputations(Structure structure) {
        List<Chain> structChains = structure.getChains().stream()
                .filter(c -> {
                    if (nmaController.getTempComputedForChainListByStruct(structure) != null) {
                        return nmaController.getTempComputedForChainListByStruct(structure).contains(c.getIdentifier());
                    }
                    return true;
                })
                .collect(Collectors.toList());
        nmaController.setActiveChainFluctuationsListByStruct(structure, structChains, true);
    }

    private void handleStructureToggleOff(Structure structure, ColoringStrategy atomColoringStrategy) {
        try {
            structureColorController.setColoringStrategy(atomColoringStrategy, structure);
            nmaController.setActionFluctuationBooleanStructMap(structure, false);
            nmaController.colorChangeForStructuresAndRefresh();
            updateFluctuationStructureState(structure, false);
        } catch (NullPointerException ex) {
            RenderingRefresher.requestRefresh();
        }
    }

    private void updateFluctuationToggleButtonState(Set<Structure> selectedStructures) {
        // Only consider structures that have computed fluctuations
        Set<Structure> computedStructures = selectedStructures.stream()
                .filter(structure -> !nmaController.getFluctMapRawByMode(structure).isEmpty())
                .collect(Collectors.toSet());

        if (computedStructures.isEmpty()) {
            jToggleFluctuation.setSelected(false);
        } else {
            boolean anyStructuresFluctuating = computedStructures.stream()
                    .anyMatch(structure
                            -> nmaController.getFluctuationBooleanStructMap().getOrDefault(structure, false));
            jToggleFluctuation.setSelected(anyStructuresFluctuating);
        }
    }

    private void updateCorrrelationToggleButtonState(Set<Structure> selectedStructures) {
        // Use the sync manager to update all toggle states consistently
        CorrelationToggleSyncManager.getInstance().updateAllTogglesState(
                selectedStructures, nmaController);
    }

    private void jToggleVectorsAction(Structure selectedStructure, Boolean newState) {
        if (newState) {
            Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(selectedStructure);
            if (nmaResult.isPresent()) {
                renderManager.activateStructureRenderingType(NMARenderingType.NMA_ARROW_VECTORFIELD);
            }
        } else {
            renderManager.deactivateStructureRenderingType(NMARenderingType.NMA_ARROW_VECTORFIELD);
        }

        jToggleVectors.setSelected(newState);
    }

    /**
     * Handles chain selection for multiple structures
     *
     * @param structures The set of structures to handle selection for
     */
    private void handleChainSelectionForMultipleStructures(Set<Structure> structures) {
        // Get selected indices and chain list content
        int[] selectedIndices = chainCompSelList.getSelectedIndices();
        List<String> chainCompSelListContent = Collections.list(chainCompSelListModel.elements());

        // Debug the state
        System.out.println("Chain selection handler called with: "
                + Arrays.toString(selectedIndices) + " for " + structures.size() + " structures");

        // Early return if nothing is selected
        if (selectedIndices.length == 0) {
            return;
        }

        // Create a set of selected chain IDs
        Set<String> selectedChainIds = new HashSet<>();
        for (int index : selectedIndices) {
            if (index >= 0 && index < chainCompSelListModel.getSize()) {
                selectedChainIds.add(chainCompSelListModel.getElementAt(index));
            }
        }

        // For each structure, determine which selected chains apply to it
        for (Structure struct : structures) {
            // First, update the chain list content
            nmaController.setActiveChainComplSelListByStruct(struct, chainCompSelListContent);

            // Get the set of chain IDs that exist in this structure
            Set<String> structChainIds = struct.getChains().stream()
                    .map(Chain::getIdentifier)
                    .collect(Collectors.toSet());

            // Find indices of chains that both exist in the structure AND are selected
            Set<Integer> applicableIndices = new HashSet<>();
            for (int i = 0; i < chainCompSelListModel.getSize(); i++) {
                String chainId = chainCompSelListModel.getElementAt(i);
                if (structChainIds.contains(chainId) && selectedChainIds.contains(chainId)) {
                    applicableIndices.add(i);
                }
            }

            // Update controller with the applicable selection for this structure
            nmaController.setActiveSelectedChainCompSelListIndicesByStruct(struct, applicableIndices, true);

            // Debug log
            System.out.println("Updated structure " + struct.getName()
                    + " with " + applicableIndices.size() + " selected chains: "
                    + applicableIndices.stream()
                            .map(i -> chainCompSelListModel.getElementAt(i))
                            .collect(Collectors.joining(", ")));
        }

        // Update GUI to reflect the change
        refreshGUI(false);
    }

    /**
     * Handle chain selection for a single structure
     *
     * @param structure The structure to handle selection for
     */
    private void handleChainSelectionForSingleStructure(Structure structure) {
        Set<Integer> selectedIndices = Arrays.stream(chainCompSelList.getSelectedIndices())
                .boxed()
                .collect(Collectors.toSet());
        List<String> chainCompSelListContent = Collections.list(chainCompSelListModel.elements());

        // Update controller with selection
        nmaController.setActiveChainComplSelListByStruct(structure, chainCompSelListContent);
        if (!selectedIndices.isEmpty()) {
            nmaController.setActiveSelectedChainCompSelListIndicesByStruct(structure, selectedIndices, true);
        }

        // Update GUI to reflect the change
        refreshGUI(false);
    }

    /**
     * Custom cell renderer for the chain selection list that provides visual
     * feedback about which chains belong to which structures.
     */
    private class ChainSelectionRenderer extends DefaultListCellRenderer {

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value,
                int index, boolean isSelected, boolean cellHasFocus) {

            JLabel label = (JLabel) super.getListCellRendererComponent(
                    list, value, index, isSelected, cellHasFocus);

            // Get current selection context
            HashSet<Structure> structures = getSelectedStructuresFromFirst();

            // Single structure case - all chains are available
            if (structures == null || structures.isEmpty()) {
                return label;
            }

            // Multiple structure case - show availability
            String chainId = value.toString();
            StringBuilder tooltip = new StringBuilder("<html>Chain ").append(chainId).append(":<br>");
            int availableCount = 0;

            for (Structure struct : structures) {
                boolean available = struct.getChains().stream()
                        .anyMatch(chain -> chain.getIdentifier().equals(chainId));

                if (available) {
                    availableCount++;
                }

                tooltip.append("• ").append(struct.getName()).append(": ");
                tooltip.append(available
                        ? "<font color='green'>Available</font>"
                        : "<font color='red'>Not available</font>");
                tooltip.append("<br>");
            }
            tooltip.append("</html>");

            // Update visual appearance based on availability
            if (availableCount == 0) {
                // Not available in any structure - should be impossible due to filtering
                label.setEnabled(false);
                label.setForeground(Color.LIGHT_GRAY);
            } else if (availableCount < structures.size()) {
                // Available in some but not all structures
                if (!isSelected) {
                    // Use a visibly different but subtle background
                    label.setBackground(new Color(240, 240, 255));
                }
                // Add availability indicator
                label.setText(String.format("%s (%d/%d)", chainId, availableCount, structures.size()));
            }

            label.setToolTipText(tooltip.toString());
            return label;
        }
    }

    /**
     * Add this method to NMATopComponent class to update progress bar.
     *
     * @param percentage The percentage of completion (0-100)
     * @param message The status message to display
     */
    public void updateProgressBar(int percentage, String message) {
        // ensure we run on the EDT
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> updateProgressBar(percentage, message));
            return;
        }

        /* ---------- task‑boundary detection ---------- */
        boolean newTask
                = percentage == 0 // explicit restart
                || percentage < lastPercentage // counter reset
                || !java.util.Objects.equals(message, lastMessage); // different label

        if (newTask && progressHandle != null) {
            progressHandle.finish();
            progressHandle = null;
            lastPercentage = -1;
            lastMessage = null;
        }

        /* ---------- (re)create handle if needed ---------- */
        if (progressHandle == null) {
            progressHandle = ProgressHandleFactory.createHandle(message);
            progressHandle.start(100);
        }

        /* ---------- update progress ---------- */
        progressHandle.progress(message, percentage);
        lastPercentage = percentage;
        lastMessage = message;

        /* ---------- auto‑finish ---------- */
        if (percentage >= 100) {
            progressHandle.finish();
            progressHandle = null;
            lastPercentage = -1;
            lastMessage = null;
        }
    }

    /**
     * last percentage sent to the current ProgressHandle (–1 = none yet)
     */
    private int lastPercentage = -1;
    /**
     * last message associated with the current ProgressHandle
     */
    private String lastMessage = null;
    /**
     * Add this field to NMATopComponent class for progress tracking.
     */
    private ProgressHandle progressHandle;

    /**
     * Add this getter method to NMATopComponent.
     */
    public ProgressHandle getProgressHandle() {
        return progressHandle;
    }

    /**
     * Add this setter method to NMATopComponent.
     */
    public void setProgressHandle(ProgressHandle progressHandle) {
        this.progressHandle = progressHandle;
    }

    /**
     * Updates the UI with debouncing to prevent UI freezing
     *
     * @param structure The structure that was updated
     * @param updateAction The UI update action to perform
     */
    private void debouncedUIUpdate(Structure structure, Runnable updateAction) {
        long now = System.currentTimeMillis();
        Long lastUpdate = lastUIUpdateTime.get(structure);

        if (lastUpdate == null || (now - lastUpdate) > UI_UPDATE_THRESHOLD_MS) {
            WindowManager.getDefault().invokeWhenUIReady(updateAction);
            lastUIUpdateTime.put(structure, now);
        }
    }

    /**
     * Safely disable a structure panel's close button
     *
     * @param structure The structure to disable
     * @param stp The structure top component containing the panel
     * @return true if successfully disabled, false otherwise
     */
    private boolean disableStructurePanel(Structure structure, StructureTopComponent stp) {
        if (structure == null || stp == null) {
            return false;
        }

        StructurePanel panel = stp.getStructurePanel(structure);
        if (panel != null) {
            panel.setCloseEnabled(false);
            disabledStructurePanelsTimestamp.put(structure, System.currentTimeMillis());
            return true;
        }
        return false;
    }

    /**
     * Safely re-enable a structure panel's close button
     *
     * @param structure The structure to re-enable
     * @param stp The structure top component containing the panel, or null to
     * find it
     */
    private void reEnableStructurePanel(Structure structure, StructureTopComponent stp) {
        if (structure == null || !disabledStructurePanelsTimestamp.containsKey(structure)) {
            return;
        }

        disabledStructurePanelsTimestamp.remove(structure);

        // If we have a reference to the StructureTopComponent, use it
        if (stp != null) {
            StructurePanel panel = stp.getStructurePanel(structure);
            if (panel != null) {
                panel.setCloseEnabled(true);
                return;
            }
        }

        // Otherwise try to find the StructureTopComponent
        StructureTopComponent currentStp = (StructureTopComponent) WindowManager.getDefault()
                .findTopComponent(StructureTopComponent.UNIQUE_ID);
        if (currentStp != null) {
            StructurePanel panel = currentStp.getStructurePanel(structure);
            if (panel != null) {
                panel.setCloseEnabled(true);
            }
        }
    }

    /**
     * Check if a structure is currently in auto-computation workflow
     */
    public boolean isStructureInAutoComputation(Structure structure) {
        return structuresInAutoComputation.contains(structure);
    }

    /**
     * Check if all computations are complete and finalize if so
     */
    private void checkAndFinalizeComputations(
            Map<Structure, DualComputationState> computationStates,
            Structure initialActiveStructure,
            Structure completedStructure,
            StructureTopComponent structureTopComponent) {

        boolean allComplete = computationStates.values().stream()
                .allMatch(DualComputationState::isFullyComplete);

        if (allComplete) {
            log.info("All dual-phase computations complete");

            // Log summary
            log.info("Computation Summary:");
            log.info("  Total structures: " + computationStates.size());
            log.info("  NMA completed: " + computationStates.values().stream()
                    .filter(s -> s.nmaCompleted).count());
            log.info("  Fluctuations completed: " + computationStates.values().stream()
                    .filter(s -> s.fluctuationCompleted).count());

            // Re-enable GUI on EDT
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                setGUIEnabled(true, false, false);

                // Check if completed structure is currently selected
                HashSet<Structure> currentlySelectedStructures = getSelectedStructuresFromFirst();

                boolean completedStructureIsCurrentlySelected = false;
                if (currentlySelectedStructures != null && !currentlySelectedStructures.isEmpty()) {
                    completedStructureIsCurrentlySelected = currentlySelectedStructures.contains(completedStructure);
                }

                if (completedStructureIsCurrentlySelected) {
                    SwingUtilities.invokeLater(() -> {
                        log.info("Updating visualization for completed structure: "
                                + completedStructure.getName() + " (currently selected)");
                        nmaController.fireFluctuationsComputed(Collections.singletonList(completedStructure));

                        // ============ CRITICAL: Clear flags AFTER visualization events fire ============
                        SwingUtilities.invokeLater(() -> {
                            computationStates.keySet().forEach(structure -> {
                                structuresInAutoComputation.remove(structure);
                                log.info("Cleared auto-computation flag for: " + structure.getName()
                                        + " (after UI updates)");
                            });
                            autoFluctuationInProgress = false;
                            log.info("Disabled auto-fluctuation progress flag");
                        });
                    });
                } else {
                    log.info("Completed structure " + completedStructure.getName()
                            + " is not currently selected - NOT firing fluctuation events");

                    if (currentlySelectedStructures != null && !currentlySelectedStructures.isEmpty()) {
                        log.info("Currently selected structures: "
                                + currentlySelectedStructures.stream()
                                        .map(Structure::getName)
                                        .collect(Collectors.joining(", ")));
                    }

                    // Clear flags immediately since no UI updates needed
                    SwingUtilities.invokeLater(() -> {
                        computationStates.keySet().forEach(structure -> {
                            structuresInAutoComputation.remove(structure);
                            log.info("Cleared auto-computation flag for: " + structure.getName());
                        });
                        autoFluctuationInProgress = false;
                    });
                }
            });

            // Re-enable structure panels
            for (Structure structure : computationStates.keySet()) {
                reEnableStructurePanel(structure, structureTopComponent);
            }
        }
    }

    /**
     * Orchestrates the NMA and Fluctuation computation workflow. Handles
     * cancellation, caching, progress tracking, and async execution.
     */
    private class ComputationOrchestrator {

        private final HashSet<Structure> selectedStructures;
        private final Structure initialActiveStructure;
        private final Map<Structure, DualComputationState> computationStates;
        private final List<Structure> allowedStructures;
        private final List<Structure> cachedStructures;
        private final AtomicInteger completedSteps;
        private final int totalSteps;
        private final int stepsPerStructure;
        private ProgressHandle progressHandle;
        private StructureTopComponent structureTopComponent;

        /**
         * Creates a new computation orchestrator.
         *
         * @param selectedStructures The structures to compute NMA for
         */
        public ComputationOrchestrator(HashSet<Structure> selectedStructures) {
            this.selectedStructures = new HashSet<>(selectedStructures); // Defensive copy
            this.initialActiveStructure = nmaController.getSelectedStructure();
            this.computationStates = new ConcurrentHashMap<>();
            this.allowedStructures = new ArrayList<>();
            this.cachedStructures = new ArrayList<>();
            this.stepsPerStructure = AUTO_COMPUTE_FLUCTUATIONS ? 2 : 1;
            this.totalSteps = selectedStructures.size() * stepsPerStructure;
            this.completedSteps = new AtomicInteger(0);

            // Pre-populate state map
            for (Structure structure : selectedStructures) {
                computationStates.put(structure, new DualComputationState());
            }
        }

        /**
         * Starts the computation workflow. Phase 1 (cancellation) runs on
         * background thread. Phase 2+ run on EDT.
         */
        public void start() {
            // NOTE: GUI already disabled by computeModesActionPerformed
            // Do NOT call setGUIEnabled here to avoid double-disable

            // Phase 1: Cancel existing computations (background thread)
            CompletableFuture.runAsync(this::cancelExistingComputations)
                    .thenRunAsync(this::setupAndExecuteComputations, SwingUtilities::invokeLater)
                    .exceptionally(this::handleOrchestrationError);
        }

        // ==================== PHASE 1: CANCELLATION ====================
        /**
         * Cancels any in-progress computations for the selected structures.
         * Runs on a background thread to avoid blocking the EDT.
         */
        private void cancelExistingComputations() {
            log.info("=== PHASE 1: Cancelling existing computations ===");

            for (Structure structure : selectedStructures) {
                cancelNMAComputation(structure);
                cancelFluctuationComputation(structure);
            }

            // Give computations time to actually cancel - THIS IS OFF EDT
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.warn("Cancellation wait interrupted");
            }

            log.info("=== PHASE 1 Complete: Cancellation finished ===");
        }

        private void cancelNMAComputation(Structure structure) {
            Promise<LinkedHashSet<NMAResult>> existingTask
                    = nmaController.getActiveNMAResultStructPromiseSetMap().get(structure);

            if (existingTask != null && !existingTask.isDone()) {
                log.warn("Cancelling in-progress NMA computation for " + structure.getName());
                existingTask.cancel(true);
                nmaController.getActiveNMAResultStructPromiseSetMap().remove(structure);
            }
        }

        private void cancelFluctuationComputation(Structure structure) {
            if (nmaController.isFluctuationComputationInProgress(structure)) {
                log.warn("Forcing end of in-progress fluctuation computation for " + structure.getName());
                nmaController.endFluctuationComputation(structure);
            }
        }

        // ==================== PHASE 2: SETUP ====================
        /**
         * Sets up progress tracking and UI components. Must run on EDT.
         */
        private void setupAndExecuteComputations() {
            log.info("=== PHASE 2: Setting up computations ===");

            setupProgressTracking();
            setupUIComponents();

            // Set flag to prevent manual fluctuation toggle during auto-computation
            autoFluctuationInProgress = AUTO_COMPUTE_FLUCTUATIONS;

            // Phase 3: Process structures (cache check and filtering)
            processStructuresForCacheAndFiltering();

            // Phase 4: Prepare allowed structures
            prepareMemoizationAndTracking();

            // Phase 5: Execute computations
            executeComputations();

            // Phase 6: Finalize if all cached
            finalizeIfAllCached();
        }

        private void setupProgressTracking() {
            if (selectedStructures.size() > 1) {
                String message = AUTO_COMPUTE_FLUCTUATIONS
                        ? "Computing Normal Modes and Fluctuations"
                        : "Computing Normal Modes";
                progressHandle = ProgressHandleFactory.createHandle(message);
                progressHandle.start(totalSteps);
            }
        }

        private void setupUIComponents() {
            structureTopComponent = (StructureTopComponent) WindowManager.getDefault()
                    .findTopComponent(StructureTopComponent.UNIQUE_ID);
        }

        // ==================== PHASE 3: CACHE CHECK & FILTERING ====================
        /**
         * Processes each structure to check cache and filter allowed
         * structures.
         */
        private void processStructuresForCacheAndFiltering() {
            log.info("=== PHASE 3: Processing structures for cache and filtering ===");

            for (Structure structure : selectedStructures) {
                if (computationManager.tryStartComputation(structure)) {
                    processStructureWithLock(structure);
                } else {
                    handleAlreadyComputingStructure(structure);
                }
            }

            log.info("Cache check complete: " + cachedStructures.size() + " cached, "
                    + allowedStructures.size() + " need computation");
        }

        private void processStructureWithLock(Structure structure) {
            List<String> currentChains = nmaController.getActiveChainCompSelectionByStruct(structure);

            if (nmaController.hasValidNormalModes(structure, currentChains)) {
                handleCachedStructure(structure, currentChains);
            } else {
                allowedStructures.add(structure);
            }
        }

        private void handleCachedStructure(Structure structure, List<String> currentChains) {
            log.info("Normal modes already cached for " + structure.getName()
                    + " with chains: " + currentChains + " - using cached data");

            nmaController.setIsFromCache(structure, true);
            NMAResult cachedResult = nmaController.getCachedNMAResult(structure, currentChains);

            if (cachedResult == null) {
                log.error("Cached NMA result is null for " + structure.getName() + " - skipping cache");
                cachedStructures.add(structure);
                computationManager.endComputation(structure);
                return;
            }

            // Validate and restore cached NMA result
            restoreCachedNMAResult(structure, cachedResult, currentChains);

            // Check and handle fluctuations
            if (AUTO_COMPUTE_FLUCTUATIONS) {
                handleCachedFluctuations(structure, cachedResult, currentChains);
            }

            cachedStructures.add(structure);
            computationManager.endComputation(structure);
        }

        private void restoreCachedNMAResult(Structure structure, NMAResult cachedResult, List<String> currentChains) {
            // Diagnostic logging
            if (cachedResult.getNMAs() != null) {
                List<String> cachedChains = cachedResult.getNMAs().getComputedForChainList();
                log.info("DIAGNOSTIC: Cached result has chain info: " + cachedChains);
            } else {
                log.warn("DIAGNOSTIC: Cached result has NULL NMAs!");
            }

            // Validate memoization
            if (!nmaController.isMemoizationValidForNMAResult(structure, cachedResult)) {
                log.info("Memoization invalid for cached result - clearing before restoration");
                nmaController.clearMemoizationForStructure(structure);
                setSliderValues(7, 33);
            }

            // Update controller state
            nmaController.updateState(cachedResult);
            nmaController.storeLatestNMAResult(structure, cachedResult);

            log.info("Restored cached NMA result with " + cachedResult.getNMAs().size()
                    + " modes for structure: " + structure.getName()
                    + " with chains: " + currentChains);

            // Update active mode/combination references
            nmaController.updateActiveModeReferencesForChain(structure, cachedResult);
        }

        private void handleCachedFluctuations(Structure structure, NMAResult cachedResult, List<String> currentChains) {
            if (nmaController.hasValidFluctuations(structure, currentChains)) {
                restoreCachedFluctuationsComplete(structure, currentChains);
            } else {
                computeFluctuationsForCachedModes(structure, cachedResult);
            }
        }

        private void restoreCachedFluctuationsComplete(Structure structure, List<String> currentChains) {
            log.info("Fluctuations also cached - complete cache hit for " + structure.getName());

            // Mark both phases as complete
            DualComputationState state = computationStates.get(structure);
            state.nmaCompleted = true;
            state.fluctuationCompleted = true;

            // Update progress
            updateProgress("Using cached data for " + structure.getName(), stepsPerStructure);

            // Restore fluctuation data
            ConcurrentHashMap<NMA, Map<Residue, Double>> cachedFluct
                    = nmaController.getCachedFluctuations(structure, currentChains);

            if (cachedFluct != null) {
                restoreFluctuationChainState(structure, currentChains, cachedFluct);
            }

            // Update UI
            final boolean isActiveStructure = structure.equals(initialActiveStructure);
            SwingUtilities.invokeLater(() -> {
                updateUIForCachedStructure(structure, isActiveStructure);
            });
        }

        private void restoreFluctuationChainState(Structure structure, List<String> currentChains,
                ConcurrentHashMap<NMA, Map<Residue, Double>> cachedFluct) {

            nmaController.setTempComputedForChainListByStruct(structure, currentChains);

            List<Chain> targetChains = structure.getChains().stream()
                    .filter(c -> currentChains.contains(c.getIdentifier()))
                    .collect(Collectors.toList());

            nmaController.setActiveChainFluctuationsListByStruct(structure, targetChains, false);
            nmaController.restoreCachedFluctuations(structure, cachedFluct);

            log.info("Restored chain state and fluctuation data for " + structure.getName()
                    + " with chains: " + currentChains);
        }

        private void updateUIForCachedStructure(Structure structure, boolean isActiveStructure) {
            withNmaListSelListenerDisabled(() -> {
                setNmaListSelWholeRangeAsync(structure,
                        getModeRangeSliderValueLower(),
                        getModeRangeSliderValueUpper()
                );
            });

            log.info("Preserved memoized mode selection for: " + structure.getName());

            if (isActiveStructure) {
                nmaController.fireFluctuationsComputed(Collections.singletonList(structure));
                log.info("Fired fluctuation events for active structure: " + structure.getName());

                SwingUtilities.invokeLater(() -> {
                    nmaController.setIsFromCache(structure, false);
                });
            } else {
                log.info("Skipped firing events for cached structure " + structure.getName()
                        + " (not currently active)");
            }
        }

        private void computeFluctuationsForCachedModes(Structure structure, NMAResult cachedResult) {
            log.info("Computing fluctuations for cached normal modes: " + structure.getName());

            // Update UI to show loaded modes
            SwingUtilities.invokeLater(() -> {
                withNmaListSelListenerDisabled(() -> {
                    setNmaListSelWholeRangeAsync(structure,
                            getModeRangeSliderValueLower(),
                            getModeRangeSliderValueUpper()
                    );
                });

                List<NMA> nmaListContent = nmaController.loadModesFromSliderRange(
                        structure,
                        getModeRangeSliderValueLower(),
                        getModeRangeSliderValueUpper()
                );

                nmaController.setActiveNmaListSelMapByStruct(structure, nmaListContent, true);
                log.info("Updated mode list before fluctuation computation for: " + structure.getName());
            });

            // Compute fluctuations
            int fluctuationStep = completedSteps.incrementAndGet();
            if (progressHandle != null) {
                progressHandle.progress("Using cached modes for " + structure.getName(), fluctuationStep);
            }

            computeFluctuationForStructureAsync(
                    computationStates,
                    initialActiveStructure,
                    structure,
                    cachedResult,
                    AUTO_APPLY_FLUCTUATION_COLORING,
                    progressHandle,
                    fluctuationStep + 1,
                    completedSteps,
                    totalSteps,
                    structureTopComponent
            );
        }

        private void handleAlreadyComputingStructure(Structure structure) {
            log.info("Computation already in progress or recently requested for structure: "
                    + structure.getName() + " - ignoring request");

            DualComputationState state = computationStates.get(structure);
            state.nmaCompleted = true;
            state.fluctuationCompleted = true;

            updateProgress(null, stepsPerStructure);
        }

        // ==================== PHASE 4: MEMOIZATION & TRACKING ====================
        /**
         * Prepares memoization state and marks structures for computation.
         */
        private void prepareMemoizationAndTracking() {
            log.info("=== PHASE 4: Preparing memoization and tracking ===");

            for (Structure structure : allowedStructures) {
                handleMemoizationForStructure(structure);
                markStructureForAutoComputation(structure);
            }
        }

        private void handleMemoizationForStructure(Structure structure) {
            List<String> computingChains = nmaController.getActiveChainCompSelectionByStruct(structure);
            List<String> previousChains = nmaController.getTempComputedForChainListByStruct(structure);

            boolean isDifferentChain = (previousChains != null && !previousChains.equals(computingChains));

            if (isDifferentChain) {
                log.info("Chain switch detected for " + structure.getName()
                        + " from " + previousChains + " to " + computingChains
                        + " - clearing memoization and resetting slider");

                nmaController.clearMemoizationForStructure(structure);
                setSliderValues(7, 33);
            } else {
                log.info("Same or first chain for " + structure.getName()
                        + " (computing: " + computingChains + ", previous: " + previousChains + ")");
            }
        }

        private void markStructureForAutoComputation(Structure structure) {
            structuresInAutoComputation.add(structure);
            log.info("Marked " + structure.getName() + " as in auto-computation workflow");
        }

        // ==================== PHASE 5: EXECUTE COMPUTATIONS ====================
        /**
         * Executes NMA computations for all allowed structures.
         */
        private void executeComputations() {
            log.info("=== PHASE 5: Executing computations for " + allowedStructures.size() + " structures ===");

            for (Structure structure : allowedStructures) {
                executeComputationForStructure(structure);
            }
        }

        private void executeComputationForStructure(Structure structure) {
            try {
                prepareStructureForComputation(structure);
                startNMAComputation(structure);
            } catch (Exception ex) {
                handleComputationSetupError(structure, ex);
            }
        }

        private void prepareStructureForComputation(Structure structure) {
            // Clear old state
            nmaController.clearFluctuationComputationalDataForStructure(structure);

            // Check if chains changed
            List<String> previousChains = nmaController.getTempComputedForChainListByStruct(structure);
            List<String> newChains = nmaController.getActiveChainCompSelectionByStruct(structure);

            boolean chainsChanged = !chainsMatch(previousChains, newChains);
            if (chainsChanged) {
                log.info("Chains changed for " + structure.getName()
                        + " (previous: " + previousChains + ", new: " + newChains
                        + ") - clearing chain infrastructure and filter state");
                nmaController.clearChainInfrastructureForStructure(structure);
                nmaController.clearFilterStateForStructure(structure);
            } else {
                log.info("Same chains for " + structure.getName()
                        + " - preserving chain infrastructure and filter state");
            }

            log.info("Cleared fluctuation map before computation for: " + structure.getName());

            // Diagnostic logging
            logFluctuationMapState(structure);

            // Cancel any existing computation
            nmaController.cleanupProgressMonitorsForStructures(Collections.singleton(structure));

            // Disable structure removal
            disableStructurePanel(structure, structureTopComponent);
        }

        private void logFluctuationMapState(Structure structure) {
            Map<NMA, Map<Residue, Double>> existingFluctMap = nmaController.getFluctMapRawByMode(structure);

            if (existingFluctMap != null && !existingFluctMap.isEmpty()) {
                log.error("HYPOTHESIS H1 VIOLATED: Fluctuation map NOT empty after clearing! Size: "
                        + existingFluctMap.size());

                Map.Entry<NMA, Map<Residue, Double>> firstEntry = existingFluctMap.entrySet().iterator().next();
                NMA sampleNMA = firstEntry.getKey();
                Map<Residue, Double> sampleResidues = firstEntry.getValue();

                log.error("Sample NMA: mode=" + sampleNMA.getName()
                        + ", hashCode=" + System.identityHashCode(sampleNMA));

                if (sampleResidues != null && !sampleResidues.isEmpty()) {
                    Residue sampleRes = sampleResidues.keySet().iterator().next();
                    Double sampleValue = sampleResidues.get(sampleRes);
                    log.error("Sample residue: " + sampleRes.getChain().getIdentifier()
                            + ":" + sampleRes.getIdentifier()
                            + " = " + sampleValue);
                }
            } else {
                log.info("HYPOTHESIS H1 OK: Fluctuation map properly cleared");
            }
        }

        private void startNMAComputation(Structure structure) {
            // Create the callback handler
            Consumer<NMAResult> callback = createNMACompletionCallback(structure);

            // Start computation
            Promise<LinkedHashSet<NMAResult>> promisedComputation
                    = nmaController.computeNormalModesAsync(structure, callback);

            if (promisedComputation != null) {
                setupErrorHandling(structure, promisedComputation);
            } else {
                handleComputationStartFailure(structure);
            }
        }

        private Consumer<NMAResult> createNMACompletionCallback(Structure structure) {
            return nmaResult -> {
                NMACompletionHandler handler = new NMACompletionHandler(
                        structure,
                        nmaResult,
                        computationStates.get(structure),
                        initialActiveStructure,
                        progressHandle,
                        completedSteps,
                        totalSteps,
                        structureTopComponent,
                        computationStates
                );
                handler.handleCompletion();
            };
        }

        private void setupErrorHandling(Structure structure, Promise<LinkedHashSet<NMAResult>> promise) {
            final DualComputationState state = computationStates.get(structure);

            promise.exceptionally(error -> {
                handleComputationError(structure, state, error);
                return null;
            });
        }

        private void handleComputationError(Structure structure, DualComputationState state, Throwable error) {
            try {
                // Unwrap CompletionException to get the actual cause
                Throwable actualCause = error;
                if (error instanceof CompletionException && error.getCause() != null) {
                    actualCause = error.getCause();
                }

                if (actualCause instanceof CancellationException) {
                    log.info("Normal mode computation cancelled for " + structure.getName());
                } else if (actualCause instanceof InterruptedException) {
                    log.info("Normal mode computation interrupted (user cancelled) for " + structure.getName());
                } else {
                    log.error("Error in normal mode computation for " + structure.getName(), error);
                }

                synchronized (state.lock) {
                    state.nmaCompleted = true;
                    state.fluctuationCompleted = true;
                }

                updateProgress(null, stepsPerStructure);

                WindowManager.getDefault().invokeWhenUIReady(() -> {
                    setGUIEnabled(true, false, false);
                    autoFluctuationInProgress = false;
                });

            } finally {
                reEnableStructurePanel(structure, structureTopComponent);
                computationManager.endComputation(structure);
                log.info("Released computation lock due to error for structure: " + structure.getName());
            }
        }

        private void handleComputationStartFailure(Structure structure) {
            log.warn("Failed to start computation for structure: " + structure.getName());

            DualComputationState state = computationStates.get(structure);
            synchronized (state.lock) {
                state.nmaCompleted = true;
                state.fluctuationCompleted = true;
            }

            updateProgress(null, stepsPerStructure);
            reEnableStructurePanel(structure, structureTopComponent);
            computationManager.endComputation(structure);
            log.info("Released computation lock due to startup failure for structure: " + structure.getName());

            WindowManager.getDefault().invokeWhenUIReady(() -> {
                setGUIEnabled(true, false, false);
                autoFluctuationInProgress = false;
            });
        }

        private void handleComputationSetupError(Structure structure, Exception ex) {
            log.error("Error setting up computation for structure: " + structure.getName(), ex);

            DualComputationState state = computationStates.get(structure);
            synchronized (state.lock) {
                state.nmaCompleted = true;
                state.fluctuationCompleted = true;
            }

            updateProgress(null, stepsPerStructure);
            reEnableStructurePanel(structure, structureTopComponent);
            computationManager.endComputation(structure);
            log.info("Released computation lock due to exception for structure: " + structure.getName());

            WindowManager.getDefault().invokeWhenUIReady(() -> {
                setGUIEnabled(true, false, false);
                autoFluctuationInProgress = false;
            });
        }

        // ==================== PHASE 6: FINALIZATION ====================
        /**
         * Finalizes the workflow if all structures were cached.
         */
        private void finalizeIfAllCached() {
            if (allowedStructures.isEmpty() && !cachedStructures.isEmpty()) {
                log.info("=== PHASE 6: All structures cached - finalizing ===");

                WindowManager.getDefault().invokeWhenUIReady(() -> {
                    setGUIEnabled(true, false, false);
                    autoFluctuationInProgress = false;

                    if (cachedStructures.contains(initialActiveStructure)) {
                        refresh(true);
                    }
                });
            }
        }

        // ==================== UTILITY METHODS ====================
        private void updateProgress(String message, int stepsToAdd) {
            if (progressHandle != null) {
                int steps = completedSteps.addAndGet(stepsToAdd);
                if (message != null) {
                    progressHandle.progress(message, steps);
                } else {
                    progressHandle.progress(steps);
                }
                if (steps >= totalSteps) {
                    progressHandle.finish();
                }
            }
        }

        private Void handleOrchestrationError(Throwable error) {
            log.error("Error during computation orchestration", error);
            SwingUtilities.invokeLater(() -> {
                setGUIEnabled(true, false, false);
                autoFluctuationInProgress = false;
            });
            return null;
        }
    }

    /**
     * Handles the completion of NMA computation for a single structure.
     * Processes results and triggers fluctuation computation if configured.
     */
    private class NMACompletionHandler {

        private final Structure structure;
        private final NMAResult nmaResult;
        private final DualComputationState state;
        private final Structure initialActiveStructure;
        private final ProgressHandle progressHandle;
        private final AtomicInteger completedSteps;
        private final int totalSteps;
        private final StructureTopComponent structureTopComponent;
        private final Map<Structure, DualComputationState> computationStates;

        public NMACompletionHandler(
                Structure structure,
                NMAResult nmaResult,
                DualComputationState state,
                Structure initialActiveStructure,
                ProgressHandle progressHandle,
                AtomicInteger completedSteps,
                int totalSteps,
                StructureTopComponent structureTopComponent,
                Map<Structure, DualComputationState> computationStates) {

            this.structure = structure;
            this.nmaResult = nmaResult;
            this.state = state;
            this.initialActiveStructure = initialActiveStructure;
            this.progressHandle = progressHandle;
            this.completedSteps = completedSteps;
            this.totalSteps = totalSteps;
            this.structureTopComponent = structureTopComponent;
            this.computationStates = computationStates;
        }

        /**
         * Handles the NMA computation completion.
         */
        public void handleCompletion() {
            try {
                processNMACompletion();
                triggerFluctuationComputationIfNeeded();
            } catch (Exception ex) {
                handleCompletionError(ex);
            } finally {
                releaseComputationLock();
            }
        }

        // ==================== NMA PROCESSING ====================
        private void processNMACompletion() {
            markNMACompleted();
            setChainInfo();
            updateProgressForNMA();

            List<NMA> filteredNMAs = extractAndFilterNMAs();

            SwingUtilities.invokeLater(() -> {
                processNMAResultsOnEDT(filteredNMAs);
            });
        }

        private void markNMACompleted() {
            synchronized (state.lock) {
                state.nmaCompleted = true;
            }
        }

        private void setChainInfo() {
            List<String> computedChains = nmaController.getActiveChainCompSelectionByStruct(structure);
            if (nmaResult.getNMAs() != null) {
                nmaResult.getNMAs().setComputedForChainList(new ArrayList<>(computedChains));
                log.info("Set chain info in NMAs for " + structure.getName() + ": " + computedChains);
            }
        }

        private void updateProgressForNMA() {
            if (progressHandle != null) {
                int currentSteps = completedSteps.incrementAndGet();
                progressHandle.progress("Normal modes computed for " + structure.getName(), currentSteps);
            }
        }

        private List<NMA> extractAndFilterNMAs() {
            List<NMA> allComputedNMAs = new ArrayList<>(nmaResult.getNMAs().getNMAList());

            int lowerMode = getModeRangeSliderValueLower();
            int upperMode = getModeRangeSliderValueUpper();

            List<NMA> filteredNMAs = allComputedNMAs.stream()
                    .filter(nma -> {
                        int modeNumber = nma.getNumber();
                        return modeNumber >= lowerMode && modeNumber <= upperMode;
                    })
                    .collect(Collectors.toList());

            log.info("Extracted " + filteredNMAs.size() + " NMA objects directly from nmaResult for structure: "
                    + structure.getName() + " (avoiding cache lookup)");

            return filteredNMAs;
        }

        private void processNMAResultsOnEDT(List<NMA> filteredNMAs) {
            try {
                synchronized (NMATopComponent.this) {
                    if (!validateResultIsCurrent()) {
                        return;
                    }

                    boolean isActiveStructure = isStructureActive();

                    setActiveNMAs(filteredNMAs);
                    updateSliderIfActive(isActiveStructure);
                    updateUIState(isActiveStructure, filteredNMAs);
                }
            } catch (Exception ex) {
                log.error("Error updating UI after NMA computation for " + structure.getName(), ex);
            }
        }

        private boolean validateResultIsCurrent() {
            if (!nmaController.isCurrentNMAResult(nmaResult)) {
                log.warn("Discarding stale NMA results for " + structure.getName()
                        + " - newer computation has started (result id: " + nmaResult.getId() + ")");

                synchronized (state.lock) {
                    state.nmaCompleted = true;
                }
                return false;
            }
            return true;
        }

        private boolean isStructureActive() {
            HashSet<Structure> currentSelectedStructures = getSelectedStructuresFromFirst();
            return currentSelectedStructures != null
                    && !currentSelectedStructures.isEmpty()
                    && currentSelectedStructures.contains(structure);
        }

        private void setActiveNMAs(List<NMA> filteredNMAs) {
            nmaController.setActiveNmaListSelMapByStruct(structure, filteredNMAs, false);
            log.info("Set " + filteredNMAs.size() + " computed NMA objects as active for structure: "
                    + structure.getName());
        }

        private void updateSliderIfActive(boolean isActiveStructure) {
            if (isActiveStructure) {
                int lowerMode = getModeRangeSliderValueLower();
                int upperMode = getModeRangeSliderValueUpper();

                withNmaListSelListenerDisabled(() -> {
                    setNmaListSelWholeRangeAsync(structure, lowerMode, upperMode);
                });
                log.info("Updated slider for active structure: " + structure.getName());
            } else {
                log.info("Skipped slider update for background structure: " + structure.getName()
                        + " (not in current selection)");
            }
        }

        private void updateUIState(boolean isActiveStructure, List<NMA> filteredNMAs) {
            AtomicReference<List<NMA>> nmaListSelContent = new AtomicReference<>();
            withNmaListSelListenerDisabled(()
                    -> nmaListSelContent.set(Collections.list(nmaListSelModel.elements()))
            );

            if (!nmaListSelContent.get().isEmpty() && isActiveStructure) {
                updateUIForActiveStructure(nmaListSelContent.get());
            } else if (!isActiveStructure) {
                updateUIForBackgroundStructure();
            }
        }

        private void updateUIForActiveStructure(List<NMA> nmaListContent) {
            nmaController.setActiveNmaListSelMapByStruct(structure, nmaListContent, true);
            log.info("Updated nmaListSel content for current structure: "
                    + structure.getName() + " with " + nmaListContent.size() + " modes");
        }

        private void updateUIForBackgroundStructure() {
            int[] sliderValues = getSliderValuesForStructure();
            int lowerForStructure = sliderValues[0];
            int upperForStructure = sliderValues[1];

            List<NMA> newModeList = nmaController.loadModesFromSliderRange(
                    structure, lowerForStructure, upperForStructure);

            nmaController.setActiveNmaListSelMapByStruct(structure, newModeList, false);

            establishActiveModeOrCombination(newModeList);

            log.info("Preserved mode list for non-active structure: "
                    + structure.getName() + " with " + newModeList.size()
                    + " modes (range: " + lowerForStructure + "-" + upperForStructure + ")");
        }

        private int[] getSliderValuesForStructure() {
            Integer memoLower = nmaController.getInitialLowerSliderValueMapByStruct().get(structure);
            Integer memoUpper = nmaController.getInitialUpperSliderValueMapByStruct().get(structure);

            if (memoLower != null && memoUpper != null) {
                log.info("Using memoized slider values for background structure "
                        + structure.getName() + ": [" + memoLower + ", " + memoUpper + "]");
                return new int[]{memoLower, memoUpper};
            } else {
                nmaController.getInitialLowerSliderValueMapByStruct().put(structure, 7);
                nmaController.getInitialUpperSliderValueMapByStruct().put(structure, 33);

                log.info("Using default slider values for background structure "
                        + structure.getName() + ": [7, 33]");
                return new int[]{7, 33};
            }
        }

        private void establishActiveModeOrCombination(List<NMA> newModeList) {
            if (newModeList.isEmpty()) {
                nmaController.removeActiveCombination(structure, false);
                nmaController.removeModeInActiveModeStructMap(structure, false);
            } else if (newModeList.size() == 1) {
                nmaController.setActiveModeByStruct(structure, newModeList.get(0), false);
                nmaController.removeActiveCombination(structure, false);
                log.info("Silently set active single mode for background structure: "
                        + structure.getName() + " - mode " + newModeList.get(0).getNumber());
            } else {
                NMACombination newCombination = new NMACombination(
                        nmaController.generateNMACombinationId(),
                        structure,
                        new LinkedHashSet<>(newModeList),
                        Color.MAGENTA);
                nmaController.setActiveCombinationByStruct(structure, newCombination, false, false);
                log.info("Silently set active combination for background structure: "
                        + structure.getName() + " with " + newModeList.size() + " modes");
            }
        }

        // ==================== FLUCTUATION COMPUTATION ====================
        private void triggerFluctuationComputationIfNeeded() {
            if (AUTO_COMPUTE_FLUCTUATIONS && nmaResult != null) {
                synchronized (state.lock) {
                    if (state.isReadyForFluctuation()) {
                        state.fluctuationAttempted = true;

                        log.info("Starting automatic fluctuation computation for: " + structure.getName());

                        int fluctuationStep = completedSteps.get() + 1;
                        computeFluctuationForStructureAsync(
                                computationStates,
                                initialActiveStructure,
                                structure,
                                nmaResult,
                                AUTO_APPLY_FLUCTUATION_COLORING,
                                progressHandle,
                                fluctuationStep,
                                completedSteps,
                                totalSteps,
                                structureTopComponent
                        );
                    }
                }
            } else {
                markFluctuationComplete();
                checkAndFinalizeComputations(
                        computationStates,
                        initialActiveStructure,
                        structure,
                        structureTopComponent
                );
            }
        }

        private void markFluctuationComplete() {
            synchronized (state.lock) {
                state.fluctuationCompleted = true;
            }
        }

        // ==================== ERROR HANDLING ====================
        private void handleCompletionError(Exception ex) {
            log.error("Error in wrapped callback for " + structure.getName(), ex);

            synchronized (state.lock) {
                state.nmaCompleted = true;
                state.fluctuationCompleted = true;
            }
        }

        private void releaseComputationLock() {
            computationManager.endComputation(structure);
            log.info("Released NMA computation lock for structure: " + structure.getName());
        }
    }

    private void jToggleVectorsActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jToggleVectorsActionPerformed
        Structure selectedStructure = getSelectedStructure();
        if (selectedStructure == null) {
            return;
        }

        structureController.lockStructureWrite(selectedStructure);
        try {
            Boolean currentState = nmaController.getVectorFieldBooleanStructMap().getOrDefault(selectedStructure, false);
            boolean newState = !currentState;

            // Update the state in the NMA controller
            nmaController.setVectorFieldBooleanStructMap(selectedStructure, newState);

            jToggleVectorsAction(selectedStructure, newState);
        } catch (Exception e) {
            throw new RuntimeException(e.getMessage());
        } finally {
            structureController.unlockStructureWrite(selectedStructure);
            setGUIEnabled(true, true, true);
        }
    }//GEN-LAST:event_jToggleVectorsActionPerformed

    private void modeRangeSliderMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_modeRangeSliderMousePressed
        Structure selectedStructure = getSelectedStructure();
        if (selectedStructure == null) {
            return;
        }
        // Record the initial values at the start of interaction
        nmaController.getInitialLowerSliderValueMapByStruct().put(selectedStructure, this.modeRangeSlider.getLowerValue());
        nmaController.getInitialUpperSliderValueMapByStruct().put(selectedStructure, this.modeRangeSlider.getUpperValue());
    }//GEN-LAST:event_modeRangeSliderMousePressed

    private void modeRangeSliderStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_modeRangeSliderStateChanged
        if (isUpdatingFromSlider || nmaController.getSyncManager().isUpdating()) {  // ADD SYNC CHECK
            return;
        }

        try {
            isUpdatingFromSlider = true;

            int lowerValue = modeRangeSlider.getLowerValue();
            int upperValue = modeRangeSlider.getUpperValue();

            updateSpinnersFromSliderIfNecessary(lowerValue, upperValue);

            boolean isAdjusting = modeRangeSlider.getValueIsAdjusting();

            Structure structure = getSelectedStructure();
            if (structure == null) {
                wasAdjusting = isAdjusting;
                return;
            }

            if (!wasAdjusting && isAdjusting) {
                // Interaction started
                nmaController.getInitialLowerSliderValueMapByStruct().put(structure, lowerValue);
                nmaController.getInitialUpperSliderValueMapByStruct().put(structure, upperValue);
            } else if (wasAdjusting && !isAdjusting) {
                // Interaction ended - use new synchronization
                nmaController.updateModeRangeSliderWithSync(
                        structure, lowerValue, upperValue,
                        SynchronizationManager.UpdateSource.MAIN_SLIDER);
            }

            wasAdjusting = isAdjusting;
        } finally {
            isUpdatingFromSpinner = false;
            isUpdatingFromSlider = false;
        }
    }//GEN-LAST:event_modeRangeSliderStateChanged

    private void chainCompSelListValueChanged(javax.swing.event.ListSelectionEvent evt) {//GEN-FIRST:event_chainCompSelListValueChanged
        if (evt.getValueIsAdjusting() || isUpdatingList) {
            return; // Skip processing if the event is part of an ongoing change
        }

        HashSet<Structure> multipleStructures = getSelectedStructuresFromFirst();

        // Handle no selection case
        if ((multipleStructures == null || multipleStructures.isEmpty())
                && getSelectedStructure() == null) {
            return;
        }

        // Wait for the future to be completed
        nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
            // Multiple structure selection case
            if (multipleStructures != null && !multipleStructures.isEmpty()) {
                handleChainSelectionForMultipleStructures(multipleStructures);
            } // Single structure selection case 
            else {
                Structure structure = getSelectedStructure();
                if (structure != null) {
                    handleChainSelectionForSingleStructure(structure);
                }
            }
        });
    }//GEN-LAST:event_chainCompSelListValueChanged

    private void modeWizardButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_modeWizardButtonActionPerformed
        showOpenWizard(null);
    }//GEN-LAST:event_modeWizardButtonActionPerformed

    private void computeModesActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_computeModesActionPerformed
        // Disable all GUI components immediately (matches original behavior)
        setGUIEnabled(false, false, false);

        HashSet<Structure> selectedStructures = getSelectedStructuresFromFirst();

        if (selectedStructures == null || selectedStructures.isEmpty()) {
            log.info("No structures selected for computation");
            setGUIEnabled(true, false, false);  // Re-enable before returning
            return;
        }

        log.info("Starting NMA computation for " + selectedStructures.size() + " structure(s)");

        // Create and start the orchestrator
        ComputationOrchestrator orchestrator = new ComputationOrchestrator(selectedStructures);
        orchestrator.start();
    }//GEN-LAST:event_computeModesActionPerformed

    private void importButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_importButtonActionPerformed
        JFileChooser chooser = new JFileChooser(FileUtilities.CAVER_HOME_FOLDER);
        chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        FileNameExtensionFilter filter = new FileNameExtensionFilter("*.txt, *.dat", "txt", "text", "dat", "data");
        chooser.setFileFilter(filter);
        if ((chooser.showDialog(null, "Select NMA file") != JFileChooser.CANCEL_OPTION)) {
            Structure structure = getSelectedStructure();
            if (structure == null) {
                return;
            }

            // disable structure removal when a computation is being performed.
            StructureTopComponent stp
                    = (StructureTopComponent) WindowManager.getDefault().findTopComponent(StructureTopComponent.UNIQUE_ID);
            if (stp != null) {
                stp.getStructurePanel(structure).setCloseEnabled(false);
            }

            // disable all GUI components
            setGUIEnabled(false, false, false);

            // Invoke the computation
            nmaController.loadNormalModesAsync(structure, chooser.getSelectedFile(), result -> {
                if (result != null) {
                    SwingUtilities.invokeLater(() -> {
                        setNmaListSelWholeRangeAsync(structure, getModeRangeSliderValueLower(),
                                getModeRangeSliderValueUpper());
                    });

                    nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
                        List<NMA> nmaListSelContent = Collections.list(nmaListSelModel.elements());
                        if (!nmaListSelModel.isEmpty()) {
                            nmaController.setActiveNmaListSelMapByStruct(result.getStructure(), nmaListSelContent, true);
                        }
                    });
                }
                // Re-enable the GUI components regardless of the loading outcome
                WindowManager.getDefault().invokeWhenUIReady(() -> {
                    setGUIEnabled(true, false, false);
                });
            });

        }
    }//GEN-LAST:event_importButtonActionPerformed

    private void modeRangeLowerSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_modeRangeLowerSpinnerStateChanged
        if (isUpdatingFromSpinner) {
            return;
        }
        try {
            isUpdatingFromSpinner = true;

            int spinnerValue = (Integer) modeRangeLowerSpinner.getValue();
            int upperValue = (Integer) modeRangeUpperSpinner.getValue();

            // Enforce bounds
            if (spinnerValue > upperValue) {
                spinnerValue = upperValue;
                modeRangeLowerSpinner.setValue(spinnerValue);
            }

            if (modeRangeSlider.getLowerValue() != spinnerValue) {
                isUpdatingFromSlider = true;
                modeRangeSlider.setLowerValue(spinnerValue);
            }

            // Handle value change
            Structure structure = getSelectedStructure();
            if (structure != null) {
                handleSliderInteractionFinished(structure, spinnerValue, upperValue);
            }
        } finally {
            isUpdatingFromSlider = false;
            isUpdatingFromSpinner = false;
        }
    }//GEN-LAST:event_modeRangeLowerSpinnerStateChanged

    private void modeRangeUpperSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_modeRangeUpperSpinnerStateChanged
        if (isUpdatingFromSpinner) {
            return;
        }
        try {
            isUpdatingFromSpinner = true;

            int spinnerValue = (Integer) modeRangeUpperSpinner.getValue();
            int lowerValue = (Integer) modeRangeLowerSpinner.getValue();

            // Enforce bounds
            if (spinnerValue < lowerValue) {
                spinnerValue = lowerValue;
                modeRangeUpperSpinner.setValue(spinnerValue);
            }

            if (modeRangeSlider.getUpperValue() != spinnerValue) {
                isUpdatingFromSlider = true;
                modeRangeSlider.setUpperValue(spinnerValue);
            }

            // Handle value change
            Structure structure = getSelectedStructure();
            if (structure != null) {
                handleSliderInteractionFinished(structure, lowerValue, spinnerValue);
            }
        } finally {
            isUpdatingFromSlider = false;
            isUpdatingFromSpinner = false;
        }
    }//GEN-LAST:event_modeRangeUpperSpinnerStateChanged

    private void jToggleCorrButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jToggleCorrButton1ActionPerformed
        HashSet<Structure> selectedStructures = getSelectedStructuresFromFirst();
        if (selectedStructures == null || selectedStructures.isEmpty()) {
            return;
        }

        // STEP 1: Record user intent (HIGH-LEVEL API)
        boolean toggleState = jToggleCorrButton1.isSelected();
        nmaController.setCorrelationToggleStateForAll(selectedStructures, toggleState);

        if (toggleState) {
            // STEP 2: Try to activate correlations
            Set<Structure> structuresWithCache = new HashSet<>();
            Set<Structure> structuresNeedingComputation = new HashSet<>();

            for (Structure structure : selectedStructures) {
                Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
                if (!nmaResult.isPresent()) {
                    continue;
                }

                List<String> currentChains = nmaResult.get().getNMAs().getComputedForChainList();

                // Check cache
                if (nmaController.hasCorrelationCacheForChains(structure, currentChains)) {
                    structuresWithCache.add(structure);
                } else {
                    structuresNeedingComputation.add(structure);
                }
            }

            // Switch to cached (instant)
            if (!structuresWithCache.isEmpty()) {
                for (Structure structure : structuresWithCache) {
                    try {
                        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
                        if (nmaResult.isPresent()) {
                            List<String> chains = nmaResult.get().getNMAs().getComputedForChainList();
                            nmaController.switchToCorrelationCache(structure, chains);

                            // LOW-LEVEL: Enable rendering
                            nmaController.setCorrelationStickStateForStructure(structure, true);
                        }
                    } catch (Exception ex) {
                        log.error("Error switching to cached correlation for structure: "
                                + structure.getName(), ex);
                    }
                }
                RenderingRefresher.requestRefresh();
            }

            // Only proceed with computation if there are structures that need it
            if (!structuresNeedingComputation.isEmpty()) {
                // Disable UI elements during computation
                setGUIEnabled(false, false, false);

                // Add a progress listener for status bar updates
                final ProgressHandle statusProgress = ProgressHandleFactory.createHandle(
                        "Correlation computation progress",
                        new Cancellable() {
                    @Override
                    public boolean cancel() {
                        nmaController.cancelCorrelationComputation();
                        return true;
                    }
                }
                );
                statusProgress.start();
                statusProgress.switchToIndeterminate();

                // Create and register progress listener
                CorrelationComputationManager.ProgressListener progressListener
                        = (structure, percentage, message) -> {
                            WindowManager.getDefault().invokeWhenUIReady(() -> {
                                statusProgress.progress(structure.getName() + ": " + message, percentage);
                            });
                        };
                nmaController.getCorrelationManager().addProgressListener(progressListener);

                // Start computation
                nmaController.computeCorrelations(
                        structuresNeedingComputation,
                        () -> {
                            // Cleanup
                            nmaController.getCorrelationManager().removeProgressListener(progressListener);
                            statusProgress.finish();

                            // Update UI
                            RenderingRefresher.requestRefresh();
                            updateCorrrelationToggleButtonState(selectedStructures);
                            setGUIEnabled(true, true, true);
                        }
                ).whenComplete((r, t) -> {
                    if (t == null) {
                        for (Pair<Structure, CorrelationDataset> resultCorrelationDataset : r) {
                            if (resultCorrelationDataset != null
                                    && resultCorrelationDataset.getKey() != null
                                    && resultCorrelationDataset.getValue() != null) {

                                final Structure structure = resultCorrelationDataset.getKey();
                                final CorrelationDataset dataset = resultCorrelationDataset.getValue();

                                WindowManager.getDefault().invokeWhenUIReady(() -> {
                                    try {
                                        // Get chains for this structure
                                        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
                                        List<String> chains = nmaResult.isPresent()
                                                ? nmaResult.get().getNMAs().getComputedForChainList()
                                                : null;

                                        // Call with explicit chains
                                        nmaController.processComputationResult(dataset, structure, chains);
                                    } catch (Exception e) {
                                        log.error("Error processing result for structure: "
                                                + structure.getName(), e);
                                    }
                                });
                            }
                        }
                    } else {
                        // Handle error cases
                        Throwable rootCause = t;
                        while (rootCause instanceof CompletionException && rootCause.getCause() != null) {
                            rootCause = rootCause.getCause();
                        }

                        if (rootCause instanceof InterruptedException
                                || rootCause instanceof CancellationException) {
                            log.log(SeverityLevel.WARN, "Operation was interrupted or cancelled.");
                        } else {
                            log.error("An error occurred: " + t.getMessage());
                        }
                    }

                    // Always cleanup progress listeners and UI state
                    WindowManager.getDefault().invokeWhenUIReady(() -> {
                        nmaController.getCorrelationManager().removeProgressListener(progressListener);
                        statusProgress.finish();
                        setGUIEnabled(true, true, true);
                    });
                });
            }

            updateCorrrelationToggleButtonState(selectedStructures);
        } else {
            // STEP 2: Turn off rendering (LOW-LEVEL API)
            for (Structure structure : selectedStructures) {
                nmaController.setCorrelationStickStateForStructure(structure, false);
                nmaController.setActiveCorrelationChartResult(structure, null);
            }
            RenderingRefresher.requestRefresh();
            updateCorrrelationToggleButtonState(selectedStructures);
        }
    }//GEN-LAST:event_jToggleCorrButton1ActionPerformed

    private void computeTrajectoryJButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_computeTrajectoryJButtonActionPerformed
        log.info("Trajectory button clicked");

        final Structure struct = nmaController.getSelectedStructure();
        if (struct == null) {
            log.warn("Cannot compute trajectory: No structure selected");
            return;
        }

        // Cancel any pending trajectory task
        if (pendingTrajectoryTask != null) {
            pendingTrajectoryTask.cancel(false);
        }

        // Update UI to indicate something is happening
        setGUIEnabled(false, false, false);
        final AtomicBoolean actionExecuted = new AtomicBoolean(false);

        // Schedule the trajectory computation after a short delay
        pendingTrajectoryTask = debounceExecutor.schedule(() -> {
            if (actionExecuted.compareAndSet(false, true)) {
                log.info("Executing debounced trajectory computation");

                // This will run on a background thread, so we need to get back to EDT
                SwingUtilities.invokeLater(() -> {
                    try {
                        // Execute the actual trajectory computation
                        performTrajectoryComputation(struct);
                    } catch (Exception ex) {
                        log.error("Error in debounced trajectory computation", ex);
                        setGUIEnabled(true, false, false); // Re-enable UI in case of error
                    }
                });
            }
        }, DEBOUNCE_DELAY_MS, TimeUnit.MILLISECONDS);
    }//GEN-LAST:event_computeTrajectoryJButtonActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton ClearVoronoiButton;
    private javax.swing.JButton VoronoiButton;
    private javax.swing.JButton addModeButton;
    private javax.swing.JCheckBox advancedSettingsCheckBox;
    private javax.swing.JList<NMA> allAvailableModeList;
    private javax.swing.JLabel amplitude;
    private javax.swing.JLabel amplitudeLabel;
    private javax.swing.JList<String> chainCompSelList;
    private javax.swing.JList<String> chainList;
    private javax.swing.JLabel comparativeFeedbackLabel;
    private javax.swing.JButton computeModes;
    private javax.swing.JButton computeTrajButton;
    private javax.swing.JButton computeTrajectoryJButton;
    private javax.swing.JLabel computedForChainsjLabel;
    private javax.swing.JToggleButton correlationStrategyButton1;
    private javax.swing.JSpinner correlationsSpinnerNeg1;
    private javax.swing.JSpinner correlationsSpinnerPos1;
    private javax.swing.JLabel discontinuousFeedbackLabel;
    private javax.swing.JSpinner firstSnapshotJSpinner;
    private javax.swing.JButton importButton;
    private javax.swing.JRadioButton isAChainFilterRadioButton;
    private javax.swing.JRadioButton isMassWeightedRadioButton;
    private javax.swing.JRadioButton isNmVecNormalizedRadioButton;
    private javax.swing.JRadioButton isOnlyCalphasRadioButton;
    private javax.swing.JRadioButton isRawModesRadioButton;
    private javax.swing.JCheckBox isTrajMinimized;
    private javax.swing.JRadioButton isWholeSetRadioButton;
    private javax.swing.JButton jButton1;
    private javax.swing.JLabel jLabel12;
    private javax.swing.JLabel jLabel13;
    private javax.swing.JLabel jLabel14;
    private javax.swing.JLabel jLabel15;
    private javax.swing.JLabel jLabel16;
    private javax.swing.JLabel jLabel17;
    private javax.swing.JLabel jLabel18;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel jLabel5;
    private javax.swing.JLabel jLabel6;
    private javax.swing.JLabel jLabel8;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel10;
    private javax.swing.JPanel jPanel11;
    private javax.swing.JPanel jPanel12;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JPanel jPanel3;
    private javax.swing.JPanel jPanel4;
    private javax.swing.JPanel jPanel5;
    private javax.swing.JPanel jPanel6;
    private javax.swing.JPanel jPanel7;
    private javax.swing.JPanel jPanel8;
    private javax.swing.JPanel jPanel9;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JScrollPane jScrollPane2;
    private javax.swing.JScrollPane jScrollPane3;
    private javax.swing.JScrollPane jScrollPane4;
    private javax.swing.JScrollPane jScrollPane5;
    private javax.swing.JScrollPane jScrollPane7;
    private javax.swing.JToggleButton jToggleCorrButton1;
    private javax.swing.JToggleButton jToggleFluctuation;
    private javax.swing.JToggleButton jToggleVectors;
    private javax.swing.JLabel maxModeSlider1;
    private javax.swing.JLabel modeInfoLabel;
    private javax.swing.JSpinner modeRangeLowerSpinner;
    private cz.caver.gui.rangeslider.RangeSlider modeRangeSlider;
    private javax.swing.JSpinner modeRangeUpperSpinner;
    private javax.swing.JButton modeWizardButton;
    private javax.swing.JButton motionButton;
    private javax.swing.JLabel nmaAvailableLabel;
    private javax.swing.JPanel nmaComputationPanel;
    private javax.swing.JPanel nmaGetPanel;
    private javax.swing.JList<NMA> nmaListSel;
    private javax.swing.JPanel nmaNMAPanel;
    private javax.swing.JLabel nmaSelectedLabel;
    private javax.swing.JPanel nmaSelectionPanel;
    private javax.swing.JSlider nmaSlider;
    private javax.swing.JPanel nmaTrajectoryPanel;
    private javax.swing.JPanel nmaVisualizationPanel;
    private javax.swing.JPanel nmaVisualizationPanel1;
    private javax.swing.JButton removeModeButton;
    private javax.swing.JSpinner secondSnapshotJSpinner;
    private javax.swing.JComboBox<GlobalSelection> selectionComboBox;
    private javax.swing.JLabel snapshotChoiceJLabel;
    private javax.swing.JComboBox<String> solutionComboBox;
    private javax.swing.JList<NMA> testListSel;
    private javax.swing.JPanel testListSelSelectionPanel;
    private javax.swing.JCheckBox trajToAllTunnelsCheckBox;
    private javax.swing.JSpinner vertexThresholdSpinner;
    // End of variables declaration//GEN-END:variables

    /**
     * Check if two chain lists contain the same chains (order-independent)
     */
    private boolean chainsMatch(List<String> chains1, List<String> chains2) {
        if (chains1 == null && chains2 == null) {
            return true;
        }
        if (chains1 == null || chains2 == null) {
            return false;
        }
        if (chains1.size() != chains2.size()) {
            return false;
        }
        return new HashSet<>(chains1).equals(new HashSet<>(chains2));
    }

    // Actual trajectory computation implementation
    private void performTrajectoryComputation(Structure struct) {
        log.info("Starting trajectory computation for " + struct.getName());

        // stops the animation playback if played
        if (struct.isDynamic()) {
            DynamicsController.getDefault().setStructure(struct);
            DynamicsController.getDefault().stop();
        }

        // disable structure removal when a computation is being performed.
        StructureTopComponent stp
                = (StructureTopComponent) WindowManager.getDefault().findTopComponent(StructureTopComponent.UNIQUE_ID);
        if (stp != null) {
            stp.getStructurePanel(struct).setCloseEnabled(false);
        }

        // Gather modeTrajectory object state
        this.testModeTrajectory();

        // ============ MODIFIED: Get tunnel once and use it safely with logging ============
        Tunnel activeTunnel = nmaController.getActiveTunnelByStruct(struct);

        // ============ NEW: Extensive logging to diagnose the issue ============
        log.debug("Trajectory tunnel check for structure: " + struct.getName());
        log.debug("  activeTunnel: " + (activeTunnel != null ? activeTunnel.getName() + " (ID:" + activeTunnel.getInternalId() + ")" : "null"));
        log.debug("  isTrajToAllTunnels: " + nmaController.isTrajToAllTunnels());
        log.debug("  activeTunnelResults empty: " + tunnelController.getActiveTunnelResults().isEmpty());

        boolean hasTunnelForStruct = activeTunnel != null && activeTunnel.getStructure().equals(struct);
        boolean applyToAllTunnels = nmaController.isTrajToAllTunnels() && !tunnelController.getActiveTunnelResults().isEmpty();

        log.debug("  hasTunnelForStruct: " + hasTunnelForStruct);
        log.debug("  applyToAllTunnels: " + applyToAllTunnels);

        // Check for tunnel conflicts - only if we actually have a tunnel to work with
        if (hasTunnelForStruct || applyToAllTunnels) {
            log.debug("  Entering tunnel conflict check block");

            // ============ CRITICAL: Only proceed with tunnel-specific logic if tunnel exists ============
            if (activeTunnel == null) {
                // ============ NEW: Handle inconsistent state ============
                log.warn("Inconsistent state detected: applyToAllTunnels is true but no active tunnel for structure "
                        + struct.getName() + ". This indicates stale state from a previous workspace. "
                        + "Skipping tunnel-specific trajectory checks.");
                // Fall through to compute trajectory without tunnel conflict dialog
            } else {
                log.debug("  activeTunnel is not null, checking tunnel computation state");

                // ============ NEW: Additional null safety for getIsTunnelComputedByModeTraj ============
                boolean isTunnelComputed;
                try {
                    isTunnelComputed = nmaController.getIsTunnelComputedByModeTraj(activeTunnel);
                } catch (NullPointerException e) {
                    log.warn("NPE in getIsTunnelComputedByModeTraj for tunnel " + activeTunnel.getName()
                            + " - treating as not computed", e);
                    isTunnelComputed = false;
                }

                int tunnelSnapshotCount = activeTunnel.getTunnelSnapshotCount();
                log.debug("  isTunnelComputed: " + isTunnelComputed + ", snapshotCount: " + tunnelSnapshotCount);

                if (!isTunnelComputed && tunnelSnapshotCount >= 1) {

                    int reply = JOptionPane.showConfirmDialog(null,
                            "<html><body>The tunnel trajectory is conflicting:<br />   - It was imported on a different structure trajectory<br />"
                            + "<br />   - It is not going to be in sync with the calculating structure deformation <br />"
                            + "<br />Your tunnel trajectory is going to be recomputed from the available snapshot(s). Would you like to continue?<br />"
                            + "</body></html>", "NMA Trajectory Computation for structure " + struct.getName(), JOptionPane.YES_NO_OPTION);

                    if (reply == JOptionPane.NO_OPTION) {
                        setGUIEnabled(true, false, false); // Re-enable UI if user cancels
                        return;
                    }
                }
            }
        } else {
            log.debug("  No tunnel conflicts to check - proceeding with trajectory computation");
        }

        // Now run the actual computation
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(getSelectedStructure());

                // Wait for the future to be completed        
                nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
                    if (nmaListSelModel.isEmpty() && nmaResult.isPresent()) {
                        List<NMA> wholeNMAList = nmaController.loadModesFromSliderRange(
                                struct, getModeRangeSliderValueLower()/* - 1*/, getModeRangeSliderValueUpper());
                        nmaController.addModeInActiveCombinationOrCreate(struct, wholeNMAList);
                    }
                });

                structureController.lockStructureWrite(getSelectedStructure());
                computeTrajetory(); // Call our optimized method
            }
        });
    }

    /**
     * Utility method that checks if a structure already has correlation data in
     * the NMAController.
     */
    private boolean hasCorrelationData(Structure structure) {
        // Example: correlation map is non-null & non-empty
        return nmaController.getCorrMapByStruct(structure) != null
                && !nmaController.getCorrMapByStruct(structure).isEmpty();
    }

    private void withSliderStateChangeDisabled(Runnable action) {
        ChangeListener[] listeners = modeRangeSlider.getChangeListeners();
        for (ChangeListener listener : listeners) {
            modeRangeSlider.removeChangeListener(listener);
        }

        try {
            action.run();
        } finally {
            for (ChangeListener listener : listeners) {
                modeRangeSlider.addChangeListener(listener);
            }
        }
    }

    public void syncComparativeSliderFromToggle(Structure structure, int lowerValue, int upperValue) {
        // Use a completely separate method to handle the toggle case
        // which will avoid slider state changes triggering regular behavior
        boolean originalHandlingValue = isHandlingCombinationChange;
        isHandlingCombinationChange = true;

        try {
            // 1. Update the slider and spinner values directly
            withSliderStateChangeDisabled(() -> {
                modeRangeSlider.setLowerValue(lowerValue);
                modeRangeSlider.setUpperValue(upperValue);
            });

            withLowerSpinnerListenerDisabled(() -> {
                modeRangeLowerSpinner.setValue(lowerValue);
            });

            withUpperSpinnerListenerDisabled(() -> {
                modeRangeUpperSpinner.setValue(upperValue);
            });

            // 2. If we have an active structure, retrieve its mode/combination
            if (structure != null) {
                NMA activeMode = nmaController.getActiveModeByStruct(structure);
                NMACombination activeComb = nmaController.getActiveCombinationByStruct(structure);

                // 3. For handling single mode or combination, adapt the UI directly
                // without going through handleSliderInteractionFinished
                SwingUtilities.invokeLater(() -> {
                    if (activeMode != null) {
                        updateNmaListSelWithMode(structure, activeMode, true);
                        updateTestListSel(structure, false);
                    } else if (activeComb != null && !activeComb.getNmaSet().isEmpty()) {
                        updateNmaListSelWithCombination(structure, activeComb, true);
                        updateTestListSel(structure, false);
                    }
                    refreshComboBoxes(structure, true);
                });
            }

            // 4. Update controller state to match
            if (structure != null) {
                nmaController.getInitialLowerSliderValueMapByStruct().put(structure, lowerValue);
                nmaController.getInitialUpperSliderValueMapByStruct().put(structure, upperValue);
            }
        } finally {
            isHandlingCombinationChange = originalHandlingValue;
        }
    }

    private void handleSliderInteractionSubMethod(Structure structure, AtomicReference<List<NMA>> newModeList,
            int lowerValue, int upperValue) {
        // 5) Pick single vs. multi combination logic
        final boolean isUniqueSliderSelection = (lowerValue == upperValue);

        // 6) Temporarily suppress combination‐changed events to avoid re‐triggering the old combination
        boolean originalVal = isHandlingCombinationChange;
        isHandlingCombinationChange = true;
        try {
            // 6a) Clear the old active combination or active mode if it's no longer relevant
            //     *Set fireEvent=false* so you do NOT trigger activeNMACombinationsChanged yet
            if (nmaController.getActiveCombinationByStruct(structure) != null) {
                nmaController.removeActiveCombination(structure, false); // no event
            }
            if (nmaController.getActiveModeByStruct(structure) != null) {
                nmaController.removeModeInActiveModeStructMap(structure, false); // no event
            }

            // 6b) Create or set the new combination/mode, again with fireEvent=false
            // Store the final mode/combination for use in the invokeLater block
            final NMA finalSingleMode;
            final NMACombination finalCombination;

            if (isUniqueSliderSelection) {
                if (!newModeList.get().isEmpty()) {
                    NMA singleNma = newModeList.get().get(0);
                    nmaController.setActiveModeByStruct(structure, singleNma, false);
                    finalSingleMode = singleNma;
                    finalCombination = null;
                } else {
                    // No modes
                    finalSingleMode = null;
                    finalCombination = null;
                }
            } else {
                if (newModeList.get().size() > 1) {
                    LinkedHashSet<NMA> set = new LinkedHashSet<>(newModeList.get());
                    NMACombination newComb = new NMACombination(
                            nmaController.generateNMACombinationId(),
                            structure,
                            set,
                            Color.CYAN
                    );
                    nmaController.setActiveCombinationByStruct(structure, newComb, false, false);
                    finalSingleMode = null;
                    finalCombination = newComb;
                } else if (newModeList.get().size() == 1) {
                    NMA singleNma = newModeList.get().get(0);
                    nmaController.setActiveModeByStruct(structure, singleNma, false);
                    finalSingleMode = singleNma;
                    finalCombination = null;
                } else {
                    // No modes
                    finalSingleMode = null;
                    finalCombination = null;
                }
            }

            // 6c) Now update the JList exactly once with the final combination/mode
            // CRITICAL FIX: Pass the finalSingleMode and finalCombination to ensure consistency
            final List<NMA> modesForUI = new ArrayList<>(newModeList.get());
            SwingUtilities.invokeLater(() -> {
                removeAllElementsFromNmaListSelByStruct(structure, false, false, true);
                if (!modesForUI.isEmpty()) {
                    reorderAndRefreshADDNmaListSelContentFromArgs(structure, modesForUI, true);
                }

                // IMPORTANT: Use a special version of updateNmaListSel that doesn't rely on slider values
                // but instead uses the modes/combination we determined earlier
                if (finalSingleMode != null) {
                    updateNmaListSelWithMode(structure, finalSingleMode, true);
                } else if (finalCombination != null) {
                    updateNmaListSelWithCombination(structure, finalCombination, true);
                } else {
                    // Fallback to normal update
                    updateNmaListSel(structure, true);
                }

                // Update the testListSel selection based on current active mode/combination
                updateTestListSel(structure, false);

                refreshComboBoxes(structure, true);
                setGUIEnabled(true, true, false);
            });

            // 8) If your design requires other parts of the code to know about the new combination,
            //    you can now explicitly fire the event once everything is stable:
            NMACombination finalComb = nmaController.getActiveCombinationByStruct(structure);
            NMA finalNma = nmaController.getActiveModeByStruct(structure);
            if (finalComb != null && finalNma == null) {
                // We *now* call setActiveCombinationByStruct with fireEvent = true
                nmaController.setActiveCombinationByStruct(structure, finalComb, true, false);
            }
            if (finalComb == null && finalNma != null) {
                // We *now* call setActiveModeByStruct with fireEvent = true
                nmaController.setActiveModeByStruct(structure, finalNma, true);
            }

            // 3) Now wait for that event to be seen by FluctuationTopComponent
            //    or any other listener
            nmaController.waitForActiveChanged(structure, finalComb, finalNma)
                    .whenComplete((v, ex) -> {
                        // 4) Only once that event is definitely handled do we reset
                        //    the isComingFromMainSlider flag
                        nmaController.setComingFromMainSlider(false);

                        // If you want, handle errors if ex != null
                        if (ex != null) {
                            log.error("Error waiting for nmaCombination event for structure: " + structure.getName(), ex);
                        }
                    });

            // 9) Update initial slider values
            nmaController.getInitialLowerSliderValueMapByStruct().put(structure, lowerValue);
            nmaController.getInitialUpperSliderValueMapByStruct().put(structure, upperValue);

            // One-way sync from main slider to the ad-hoc slider:
            if (!isUpdatingFromOtherComponent) {
                nmaController.syncFluctuationTopComponent(lowerValue, upperValue);
            }

        } finally {
            // 7) Re‐enable combination‐change events
            isHandlingCombinationChange = originalVal;
        }
    }

    private void handleSliderInteractionFinished(Structure structure, int lowerValue, int upperValue) {
        // 1) Check if anything actually changed.
        // If we are NOT coming from another top component (i.e. isUpdatingFromOtherComponent is false)
        // and neither value has changed, then return early.
        Integer initialLowerValue = nmaController.getInitialLowerSliderValueMapByStruct().get(structure);
        Integer initialUpperValue = nmaController.getInitialUpperSliderValueMapByStruct().get(structure);
        if (initialLowerValue == null || initialUpperValue == null) {
            initialLowerValue = lowerValue;
            initialUpperValue = upperValue;
        }
        boolean lowerValueChanged = !initialLowerValue.equals(lowerValue);
        boolean upperValueChanged = !initialUpperValue.equals(upperValue);
        if (!lowerValueChanged && !upperValueChanged && !isUpdatingFromOtherComponent) {
            return;
        }

        // 2.5) Set the flag to ensure we are coming from the main slider in nmaCombination event
        nmaController.setComingFromMainSlider(true);

        // 4) Figure out the new list of NMAs from that range
        AtomicReference<List<NMA>> newModeList = new AtomicReference<>();

        if (nmaController.isIsComparativeToggleSyncing()) {
            // This is definitely a comparative mode toggle sync operation
            // Preserve the exact active mode/combination
            NMA activeMode = nmaController.getActiveModeByStruct(structure);
            NMACombination activeComb = nmaController.getActiveCombinationByStruct(structure);

            if (activeMode != null) {
                // If there's a single mode, preserve it exactly
                newModeList.set(Collections.singletonList(activeMode));
            } else if (activeComb != null && !activeComb.getNmaSet().isEmpty()) {
                // If there's a combination, preserve it exactly
                newModeList.set(new ArrayList<>(activeComb.getNmaSet()));
            } else {
                // Fallback to range
                newModeList.set(nmaController.loadModesFromSliderRange(structure, lowerValue/* - 1*/, upperValue));
            }

            handleSliderInteractionSubMethod(structure, newModeList, initialLowerValue, initialUpperValue);

            // Resset the comparativeToggle syncing flag for its use in FluctuatuioonTopComponent
            nmaController.setIsComparativeToggleSyncing(false);

            return;
        } else {
            // Normal user interaction or other case - process as usual
            NMACombination activeComb = structure != null ? nmaController.getActiveCombinationByStruct(structure) : null;
            Set<NMA> nmaCombinationModeSet = null;
            if (activeComb != null) {
                nmaCombinationModeSet = activeComb.getNmaSet();
            }

            if (nmaCombinationModeSet != null) {
                newModeList.set(nmaController.useSavedDiscontinuousCombOrReloadFromSlider(structure, nmaCombinationModeSet,
                        lowerValue, upperValue));
            } else {
                // Default to the range slider values
                newModeList.set(nmaController.loadModesFromSliderRange(structure, lowerValue/* - 1*/, upperValue));
            }
        }

        handleSliderInteractionSubMethod(structure, newModeList, lowerValue, upperValue);
    }

    /**
     * Special version of updateNmaListSel that directly uses a specific mode.
     * This avoids relying on potentially inconsistent slider values.
     */
    private void updateNmaListSelWithMode(Structure struct, NMA mode, boolean reloadContent) {
        if (struct == null || mode == null) {
            return;
        }

        // Get current model content (if any).
        final AtomicReference<List<NMA>> currentModelContent = new AtomicReference<>(
                nmaController.reorderListNmaContent(Collections.list(nmaListSelModel.elements())));

        withNmaListSelListenerDisabled(() -> {
            // If we want to reload, clear and repopulate with just this mode
            if (reloadContent) {
                nmaListSelModel.clear();
                ADDModesToNmaListSelByStruct(struct, Collections.singletonList(mode), false, false);
                currentModelContent.set(nmaController.reorderListNmaContent(Collections.list(nmaListSelModel.elements())));
            }

            // Find and select the mode
            int index = currentModelContent.get().indexOf(mode);
            if (index >= 0) {
                SETSelectedIndicesNmaListSel(new Integer[]{index});
                nmaController.setNmaListSelIndexMapByStruct(struct, Collections.singleton(index));
            } else {
                // Mode not found - add it
                ADDModesToNmaListSelByStruct(struct, Collections.singletonList(mode), false, false);
                currentModelContent.set(nmaController.reorderListNmaContent(Collections.list(nmaListSelModel.elements())));
                index = currentModelContent.get().indexOf(mode);
                if (index >= 0) {
                    SETSelectedIndicesNmaListSel(new Integer[]{index});
                    nmaController.setNmaListSelIndexMapByStruct(struct, Collections.singleton(index));
                } else {
                    nmaListSelClearSelection(struct, false, true);
                }
            }

            // Update memoized content
            nmaController.setActiveNmaListSelMapByStruct(struct,
                    nmaController.reorderListNmaContent(Collections.list(nmaListSelModel.elements())), true);
        });
    }

    /**
     * Special version of updateNmaListSel that directly uses a specific
     * combination. This avoids relying on potentially inconsistent slider
     * values.
     */
    private void updateNmaListSelWithCombination(Structure struct, NMACombination combination, boolean reloadContent) {
        if (struct == null || combination == null || combination.getNmaSet().isEmpty()) {
            return;
        }

        // Get current model content (if any).
        final AtomicReference<List<NMA>> currentModelContent = new AtomicReference<>(
                nmaController.reorderListNmaContent(Collections.list(nmaListSelModel.elements())));

        // Get the combination modes in order
        final List<NMA> combinationList = nmaController.reorderListNmaContent(
                new ArrayList<>(combination.getNmaSet()));

        withNmaListSelListenerDisabled(() -> {
            // If reload requested, update the model
            if (reloadContent) {
                nmaListSelModel.clear();
                ADDModesToNmaListSelByStruct(struct, combinationList, false, false);
                currentModelContent.set(nmaController.reorderListNmaContent(Collections.list(nmaListSelModel.elements())));
            }

            // If model contains all combination modes...
            if (currentModelContent.get().containsAll(combinationList)) {
                // Check if model is exactly the combination
                if (currentModelContent.get().size() == combinationList.size()) {
                    nmaListSelClearSelection(struct, false, true);
                } else {
                    // Update selection indices
                    List<Integer> indices = combinationList.stream()
                            .map(currentModelContent.get()::indexOf)
                            .filter(idx -> idx >= 0)
                            .collect(Collectors.toList());
                    SETSelectedIndicesNmaListSel(indices.toArray(new Integer[0]));
                    nmaController.setNmaListSelIndexMapByStruct(struct, new HashSet<>(indices));
                }
            } else {
                // Model doesn't contain all combination modes, update it
                Set<NMA> modesToAdd = new LinkedHashSet<>(combinationList);
                modesToAdd.removeAll(currentModelContent.get());
                List<NMA> modesToRemove = new ArrayList<>(currentModelContent.get());
                modesToRemove.removeAll(combinationList);

                if (!modesToRemove.isEmpty()) {
                    modesToRemove.forEach(nmaListSelModel::removeElement);
                }
                if (!modesToAdd.isEmpty()) {
                    ADDModesToNmaListSelByStruct(struct, new ArrayList<>(modesToAdd), false, false);
                }

                // Refresh and update selection
                currentModelContent.set(nmaController.reorderListNmaContent(Collections.list(nmaListSelModel.elements())));
                List<Integer> indices = combinationList.stream()
                        .map(currentModelContent.get()::indexOf)
                        .filter(idx -> idx >= 0)
                        .collect(Collectors.toList());
                SETSelectedIndicesNmaListSel(indices.toArray(new Integer[0]));
                nmaController.setNmaListSelIndexMapByStruct(struct, new HashSet<>(indices));
            }

            // Update memoized content
            nmaController.setActiveNmaListSelMapByStruct(struct,
                    nmaController.reorderListNmaContent(Collections.list(nmaListSelModel.elements())), true);
        });
    }

    /**
     * Overloaded version of handleSliderInteractionFinished for NMATopComponent
     * that accepts an explicit combination to use
     */
    private void handleSliderInteractionFinished(Structure structure, int lowerValue, int upperValue,
            NMACombination globalCombination) {
        // 1) Check if anything actually changed.
        Integer initialLowerValue = nmaController.getInitialLowerSliderValueMapByStruct().get(structure);
        Integer initialUpperValue = nmaController.getInitialUpperSliderValueMapByStruct().get(structure);
        if (initialLowerValue == null || initialUpperValue == null) {
            initialLowerValue = lowerValue;
            initialUpperValue = upperValue;
        }
        boolean lowerValueChanged = !initialLowerValue.equals(lowerValue);
        boolean upperValueChanged = !initialUpperValue.equals(upperValue);
        if (!lowerValueChanged && !upperValueChanged && !isUpdatingFromOtherComponent) {
            return;
        }

        // 2.5) Set the flag to ensure we are coming from the main slider in nmaCombination event
        nmaController.setComingFromMainSlider(true);

        // When we're in comparative mode with a global combination, we want to preserve
        // the exact mode selection pattern rather than just using the slider range
        boolean originalVal = isHandlingCombinationChange;
        isHandlingCombinationChange = true;
        try {
            // Clear existing selections
            if (nmaController.getActiveCombinationByStruct(structure) != null) {
                nmaController.removeActiveCombination(structure, false);
            }
            if (nmaController.getActiveModeByStruct(structure) != null) {
                nmaController.removeModeInActiveModeStructMap(structure, false);
            }

            // Create a corresponding combination for this structure using the same mode numbers
            Set<NMA> globalModes = globalCombination.getNmaSet();
            List<Integer> modeNumbers = globalModes.stream()
                    .map(NMA::getNumber)
                    .collect(Collectors.toList());

            // Get this structure's modes matching those numbers
            List<NMA> correspondingModes = new ArrayList<>();
            for (Integer modeNum : modeNumbers) {
                Optional<NMA> modeOpt = nmaController.getAllModesForAllAvailableModeList(structure).stream()
                        .filter(m -> m.getNumber() == modeNum)
                        .findFirst();

                if (modeOpt.isPresent()) {
                    correspondingModes.add(modeOpt.get());
                }
            }

            // Create a new combination or single mode based on what we found
            if (correspondingModes.size() > 1) {
                NMACombination newComb = new NMACombination(
                        nmaController.generateNMACombinationId(),
                        structure,
                        new LinkedHashSet<>(correspondingModes),
                        Color.CYAN
                );
                nmaController.setActiveCombinationByStruct(structure, newComb, false, false);
            } else if (correspondingModes.size() == 1) {
                nmaController.setActiveModeByStruct(structure, correspondingModes.get(0), false);
            }

            // Update UI components
            SwingUtilities.invokeLater(() -> {
                removeAllElementsFromNmaListSelByStruct(structure, false, false, true);
                if (!correspondingModes.isEmpty()) {
                    reorderAndRefreshADDNmaListSelContentFromArgs(structure, correspondingModes, true);
                }

                updateNmaListSel(structure, true);
                updateTestListSel(structure, false);
                refreshComboBoxes(structure, true);
                setGUIEnabled(true, true, false);
            });

            // Fire event once everything is stable
            NMACombination finalComb = nmaController.getActiveCombinationByStruct(structure);
            NMA finalNma = nmaController.getActiveModeByStruct(structure);
            if (finalComb != null && finalNma == null) {
                nmaController.setActiveCombinationByStruct(structure, finalComb, true, false);
            }
            if (finalComb == null && finalNma != null) {
                nmaController.setActiveModeByStruct(structure, finalNma, true);
            }

            nmaController.waitForActiveChanged(structure, finalComb, finalNma)
                    .whenComplete((v, ex) -> {
                        nmaController.setComingFromMainSlider(false);
                        if (ex != null) {
                            log.error("Error waiting for nmaCombination event for structure: " + structure.getName(), ex);
                        }
                    });

            // Update initial slider values
            nmaController.getInitialLowerSliderValueMapByStruct().put(structure, lowerValue);
            nmaController.getInitialUpperSliderValueMapByStruct().put(structure, upperValue);

        } finally {
            isHandlingCombinationChange = originalVal;
        }
    }

    /**
     * Displays a brief feedback message when the comparative selection is
     * applied.
     */
    public void updateComparativeFeedback(String message) {
        comparativeFeedbackLabel.setText(message);
        comparativeFeedbackLabel.setVisible(true);

        // Use a Swing Timer to hide the message after 8 seconds.
        Timer timer = new Timer(8000, e -> comparativeFeedbackLabel.setVisible(false));
        timer.setRepeats(false);
        timer.start();
    }

    public void updateDiscontinuousComparativeFeedback(String message, boolean visible) {
        discontinuousFeedbackLabel.setText(message);
        discontinuousFeedbackLabel.setVisible(visible);
    }

    public void callDiscontinuousCombinationMessage(NMACombination combination) {
        if (nmaController.isDiscontinuousCombinationNmaSet(combination.getNmaSet())) {
            updateDiscontinuousComparativeFeedback("Discontinuous", true);
        } else {
            discontinuousFeedbackLabel.setVisible(false);
        }
    }

    public void syncComparativeSliderFromFluctuationTopComp(Structure structure, int mainLower, int mainUpper) {
        if (!nmaController.isComparativeModeFlucts()) {
            return;
        }
        isUpdatingFromSlider = true;
        isUpdatingFromOtherComponent = true;
        try {
            modeRangeSlider.setLowerValue(mainLower);
            modeRangeSlider.setUpperValue(mainUpper);
            modeRangeLowerSpinner.setValue(mainLower);
            modeRangeUpperSpinner.setValue(mainUpper);

            // Find the global combination - this is key to maintaining consistency
            NMACombination globalCombination = nmaController.findGlobalComparativeCombination();

            if (globalCombination != null) {
                // Apply the standard finalization logic using the global combination
                handleSliderInteractionFinished(structure, mainLower, mainUpper, globalCombination);
            } else {
                // Fallback to standard behavior
                handleSliderInteractionFinished(structure, mainLower, mainUpper);
            }
        } finally {
            isUpdatingFromSlider = false;
            isUpdatingFromOtherComponent = false;
        }
    }

    /**
     * This is a public method to add to NMATopComponent so it can be called
     * from FluctuationTopComponent. It leverages existing logic to update the
     * list selection for a structure.
     */
    public void updateListSelStructWithMode(Structure structure, List<NMA> modes) {
        if (structure == null || modes == null || modes.isEmpty()) {
            return;
        }

        // Ensure content is updated
        withNmaListSelListenerDisabled(() -> {
            // First check if we need to add any of these modes to the list
            DefaultListModel<NMA> model = (DefaultListModel<NMA>) nmaListSelModel;
            List<NMA> currentContent = Collections.list(model.elements());

            // Add any missing modes
            boolean contentChanged = false;
            for (NMA mode : modes) {
                if (!currentContent.contains(mode)) {
                    model.addElement(mode);
                    contentChanged = true;
                }
            }

            // If content changed, refresh our view
            if (contentChanged) {
                currentContent = Collections.list(model.elements());
            }

            // Now calculate and update the indices
            List<Integer> indices = modes.stream()
                    .map(currentContent::indexOf)
                    .filter(idx -> idx >= 0)
                    .collect(Collectors.toList());

            if (!indices.isEmpty()) {
                SETSelectedIndicesNmaListSel(indices.toArray(new Integer[0]));
                nmaController.setNmaListSelIndexMapByStruct(structure, new HashSet<>(indices));
            }
        });

        // Also update the testListSel for consistency
        updateTestListSel(structure, false);
    }

    private void computeTrajetory() {
        log.info("computeTrajetory called in NMATopComponent");

        final Structure selectedStructure = getSelectedStructure();
        if (selectedStructure == null) {
            log.warn("Cannot compute trajectory: No structure selected");
            setGUIEnabled(true, false, false);
            return;
        }

        log.info("Structure for trajectory: " + selectedStructure.getName());

        // Debouncing - store last request time
        final long requestTime = System.currentTimeMillis();
        if (lastTrajectoryRequestTime != null
                && (requestTime - lastTrajectoryRequestTime) < 500) {
            log.info("Ignoring rapid trajectory request (debouncing)");
            return;
        }
        lastTrajectoryRequestTime = requestTime;

        // Cancel any existing computations
        log.info("Canceling all running computations");
        nmaController.cancelRunningComputations();

        // Add a timeout to ensure cleanup happens if something hangs
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();
        final AtomicBoolean cleanupDone = new AtomicBoolean(false);

        // Schedule cleanup after shorter timeout (8 seconds)
        ScheduledFuture<?> timeoutFuture = executor.schedule(() -> {
            if (cleanupDone.compareAndSet(false, true)) {
                log.warn("Timeout triggered for trajectory computation - forcing cleanup");
                WindowManager.getDefault().invokeWhenUIReady(() -> performCleanup(selectedStructure));
            }
        }, 8, TimeUnit.SECONDS);

        try {
            // Run the computation with shorter worker thread timeout
            Promise<Void> promise = nmaController.computeTraj(selectedStructure);

            // Add proper completion handling
            promise.whenComplete((r, t) -> {
                try {
                    log.info("Promise completion handler called");
                    if (t != null) {
                        if (t instanceof CancellationException) {
                            log.info("Trajectory computation was canceled for "
                                    + selectedStructure.getName());
                        } else {
                            log.error("Error computing trajectory for "
                                    + selectedStructure.getName(), t);
                        }
                    } else {
                        log.info("Trajectory computation completed successfully for "
                                + selectedStructure.getName());
                    }
                } finally {
                    // Cancel the timeout
                    timeoutFuture.cancel(false);
                    executor.shutdownNow();

                    // Always cleanup on EDT
                    if (cleanupDone.compareAndSet(false, true)) {
                        WindowManager.getDefault().invokeWhenUIReady(() -> performCleanup(selectedStructure));
                    }
                }
            });
        } catch (Exception ex) {
            log.error("Failed to start trajectory computation", ex);

            // Cancel the timeout
            timeoutFuture.cancel(false);
            executor.shutdownNow();

            // Cleanup on error
            if (cleanupDone.compareAndSet(false, true)) {
                WindowManager.getDefault().invokeWhenUIReady(() -> performCleanup(selectedStructure));
            }
        }
    }

    // Add this at the class level
    private Long lastTrajectoryRequestTime = null;

    // Helper method for cleanup
    private void performCleanup(Structure structure) {
        try {
            log.info("Performing cleanup for " + structure.getName());

            // Unlock the structure
            log.info("Unlocking structure");
            structureController.unlockStructureWrite(structure);

            // Re-enable structure removing
            StructureTopComponent stc = (StructureTopComponent) WindowManager.getDefault()
                    .findTopComponent(StructureTopComponent.UNIQUE_ID);
            if (stc != null) {
                stc.getStructurePanel(structure).setCloseEnabled(true);
            }

            // Re-enable all GUI components
            log.info("Re-enabling GUI components");
            setGUIEnabled(true, false, false);

            // Open dynamics component and try to play
            try {
                TopComponent dtc = WindowManager.getDefault().findTopComponent("DynamicsTopComponent");
                if (dtc != null && !dtc.isOpened()) {
                    dtc.open();
                }
                if (dtc != null) {
                    dtc.requestActive();
                }

                log.info("Calling DynamicsController.play()");
                DynamicsController.getDefault().play();
                log.info("DynamicsController.play() completed");
            } catch (Exception ex) {
                log.error("Error activating dynamics controller", ex);

                // Try again after a short delay
                ScheduledExecutorService retryExecutor = Executors.newSingleThreadScheduledExecutor();
                retryExecutor.schedule(() -> {
                    try {
                        log.info("Retrying DynamicsController.play()");
                        DynamicsController.getDefault().play();
                    } catch (Exception e) {
                        log.error("Error in retry of DynamicsController.play()", e);
                    }
                    retryExecutor.shutdownNow();
                }, 1, TimeUnit.SECONDS);
            }
        } catch (Exception ex) {
            log.error("Error during cleanup", ex);
        }
    }

    private void actionChainListClick() {
        Structure struct = nmaController.getSelectedStructure();
        List<String> allChainList = IntStream.range(0, chainListModel.size())
                .mapToObj(chainListModel::get)
                .collect(Collectors.toList());

        if (chainList.isEnabled() && struct != null && enabledFlagsChainByStruct.get(struct) != null) {
            // Add safety check for array bounds
            boolean[] enabledFlags = enabledFlagsChainByStruct.get(struct);
            Set<Integer> listChainSelInd = Arrays.stream(chainList.getSelectedIndices())
                    .boxed()
                    .filter(i -> i >= 0 && i < enabledFlags.length && enabledFlags[i])
                    .collect(Collectors.toSet());

            List<String> filteredList = IntStream.range(0, allChainList.size())
                    .filter(listChainSelInd::contains)
                    .mapToObj(allChainList::get)
                    .collect(Collectors.toList());

            List<Chain> structChains = struct.getChains().stream()
                    .filter(c -> filteredList.contains(c.getIdentifier()))
                    .collect(Collectors.toList());

            nmaController.setActiveChainListByStruct(struct, structChains);
            refresh(false);
        } else {
            log.debug("Structure is not found in enabledFlagsChainByStruct for structure: "
                    + (struct != null ? struct.getName() : "null"));
        }
    }

    private void updateSpinnersFromSliderIfNecessary(int lowerValue, int upperValue) {
        try {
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

    /**
     * Updates the main normal mode range slider and its associated spinners.
     * Event flags are set to avoid infinite loops.
     */
    private void setSliderValues(int lower, int upper) {
        isUpdatingFromSlider = true;
        isUpdatingFromSpinner = true;
        try {
            modeRangeSlider.setLowerValue(lower);
            modeRangeSlider.setUpperValue(upper);
            modeRangeLowerSpinner.setValue(lower);
            modeRangeUpperSpinner.setValue(upper);
        } finally {
            isUpdatingFromSpinner = false;
            isUpdatingFromSlider = false;
        }
    }

    /**
     * Sets up the working group (nmaListSel) for the given structure. In
     * addition to restoring the list and its selection (or loading new modes),
     * this method also updates the main normal mode range slider and its
     * spinners to match the memoized values (if available) or the default
     * slider range.
     */
    private void setNmaListSelWholeRangeAsync(Structure structure, int defaultLower, int defaultUpper) {
        if (structure == null) {
            return;
        }

        log.info("ENTER setNmaListSelWholeRangeAsync for " + structure.getName()
                + ", range: [" + defaultLower + ", " + defaultUpper + "]");

        // Try to retrieve memoized state (list content and selection) from internal maps.
        List<NMA> memoContent = nmaController.getActiveNmaListSelMapByStruct(structure);
        Set<Integer> memoIndices = nmaController.getNmaListSelIndexSetByStruct(structure);

        log.info("  memoContent: " + (memoContent == null ? "null" : memoContent.size() + " modes"));
        log.info("  memoIndices: " + (memoIndices == null ? "null" : memoIndices.size() + " indices"));

        // Check if we have a memoized state.
        if (memoContent != null && !memoContent.isEmpty()) {
            log.info("  Taking MEMOIZED path");
            withNmaListSelListenerDisabled(() -> {
                nmaListSelModel.clear();
                // Populate nmaListSel from the memoized content.
                ADDModesToNmaListSelByStruct(structure, memoContent, true, false);

                // ============ MODIFIED: Handle missing indices with reconstruction ============
                if (memoIndices != null && !memoIndices.isEmpty()) {
                    // Normal case: use stored indices
                    int[] idxArray = memoIndices.stream().mapToInt(Integer::intValue).toArray();
                    SETSelectedIndicesNmaListSel(ArrayUtils.toObject(idxArray));
                } else {
                    // Missing indices: check if we should reconstruct from active mode/combination
                    boolean shouldReconstruct = false;

                    // Check if this is a cache restoration scenario
                    NMA singleMode = nmaController.getActiveModeByStruct(structure);
                    NMACombination activeCombination = nmaController.getActiveCombinationByStruct(structure);

                    if (singleMode != null || activeCombination != null) {
                        // Has active selection that needs indices
                        shouldReconstruct = true;
                    }

                    if (shouldReconstruct) {
                        Set<Integer> reconstructedIndices = new HashSet<>();

                        // Check for single active mode
                        if (singleMode != null) {
                            int index = memoContent.indexOf(singleMode);
                            if (index >= 0) {
                                reconstructedIndices.add(index);
                                log.info("Reconstructed index " + index + " from single mode " + singleMode.getNumber());
                            }
                        }

                        // Check for active combination
                        if (activeCombination != null) {
                            for (NMA nma : activeCombination.getNmaSet()) {
                                int index = memoContent.indexOf(nma);
                                if (index >= 0) {
                                    reconstructedIndices.add(index);
                                }
                            }
                            log.info("Reconstructed " + reconstructedIndices.size() + " indices from combination");
                        }

                        // Apply reconstructed indices
                        if (!reconstructedIndices.isEmpty()) {
                            int[] idxArray = reconstructedIndices.stream().mapToInt(Integer::intValue).toArray();
                            SETSelectedIndicesNmaListSel(ArrayUtils.toObject(idxArray));

                            // Store for future use
                            nmaController.getNmaListSelIndexMapByStructObject().put(structure, reconstructedIndices);
                        }
                    } else {
                        // No active mode/combination - clear selection
                        nmaListSelClearSelection(structure, false, true);
                    }
                }
            });

            // Retrieve memoized slider values from our internal maps.
            Integer memoLower = nmaController.getInitialLowerSliderValueMapByStruct().get(structure);
            Integer memoUpper = nmaController.getInitialUpperSliderValueMapByStruct().get(structure);
            if (memoLower != null && memoUpper != null) {
                // Update the slider to show these memoized values.
                setSliderValues(memoLower, memoUpper);
            } else {
                // If no memoized slider values exist, fall back on the default.
                setSliderValues(defaultLower, defaultUpper);
                nmaController.getInitialLowerSliderValueMapByStruct().put(structure, defaultLower);
                nmaController.getInitialUpperSliderValueMapByStruct().put(structure, defaultUpper);
            }
            log.info("  Finished MEMOIZED path");
        } else {
            log.info("  Taking FRESH path");

            // No memoized state: update slider range and recompute modes.
            nmaController.updateSliderRange(structure, defaultLower, defaultUpper);
            List<NMA> newModeList = nmaController.loadModesFromSliderRange(structure, defaultLower/* - 1*/, defaultUpper);
            nmaController.updateActiveModeOrCombinationFromSlider(structure, newModeList);
            withNmaListSelListenerDisabled(() -> {
                removeAllElementsFromNmaListSelByStruct(structure, true, false, false);
                if (!newModeList.isEmpty()) {
                    ADDModesToNmaListSelByStruct(structure, newModeList, true, false);
                }
            });
            // Update the nmaListSel (both content and selection) based on the new active selection.
            updateNmaListSel(structure, true);
            nmaController.syncFluctuationTopComponent(defaultLower, defaultUpper);
            // Update the slider to the default values.
            setSliderValues(defaultLower, defaultUpper);
            // Save these values in our memoization maps.
            nmaController.getInitialLowerSliderValueMapByStruct().put(structure, defaultLower);
            nmaController.getInitialUpperSliderValueMapByStruct().put(structure, defaultUpper);

            log.info("  Finished FRESH path");
        }
        // Refresh combo boxes to update other UI components.
        refreshComboBoxes(structure, true);
        setGUIEnabled(true, true, false);

        log.info("EXIT setNmaListSelWholeRangeAsync");
    }

    private void updateStoredIndicesOnly(Structure struct) {
        // Get active combination/mode
        NMACombination activeComb = nmaController.getActiveCombinationByStruct(struct);
        NMA activeMode = nmaController.getActiveModeByStruct(struct);

        if (activeComb != null) {
            // Calculate indices for this combination
            List<NMA> allModes = nmaController.getAllModesForAllAvailableModeList(struct);
            Set<Integer> indices = new HashSet<>();
            for (int i = 0; i < allModes.size(); i++) {
                if (activeComb.getNmaSet().contains(allModes.get(i))) {
                    indices.add(i);
                }
            }
            nmaController.setTestListSelIndexMapByStruct(struct, indices);
        } else if (activeMode != null) {
            // Single mode
            List<NMA> allModes = nmaController.getAllModesForAllAvailableModeList(struct);
            int index = allModes.indexOf(activeMode);
            if (index >= 0) {
                nmaController.setTestListSelIndexMapByStruct(struct, Collections.singleton(index));
            }
        }
    }

    public void updateTestListSel(Structure struct, boolean reloadContent) {
        if (struct == null) {
            return;
        }

        // SAFETY CHECK: Only update widget if this is the active structure
        // or if we're explicitly reloading content
        Structure currentActive = nmaController.getSelectedStructure();
        if (!reloadContent && !struct.equals(currentActive)) {
            log.debug("Skipping testListSel widget update for non-active structure: "
                    + struct.getName() + " (active: "
                    + (currentActive != null ? currentActive.getName() : "none") + ")");

            // Still update the stored indices in controller
            updateStoredIndicesOnly(struct);
            return;
        }

        log.info("updateTestListSel called for structure: "
                + (struct != null ? struct.getName() : "null")
                + ", reloadContent: " + reloadContent);

        if (struct == null) {
            log.warn("updateTestListSel called with null structure");
            return;
        }

        // Log what we expect to select
        NMACombination activeComb = nmaController.getActiveCombinationByStruct(struct);
        if (activeComb != null) {
            log.info("Structure " + struct.getName() + " has active combination with "
                    + activeComb.getNmaSet().size() + " modes");
        }

        // If reloadContent is requested, force a full reload of the testListSel model.
        if (reloadContent) {
            List<NMA> allNmas = nmaController.getAllModesForAllAvailableModeList(struct);
            withTestListSelListenerDisabled(() -> {
                testListSelModel.clear();
                allNmas.forEach(testListSelModel::addElement);
            });
            // Set reloadContent to false to avoid re-triggering a reload.
            reloadContent = false;
        }

        // Build current model content from testListSelModel (all modes).
        final List<NMA> currentModelContent = new ArrayList<>();
        for (int i = 0; i < testListSelModel.getSize(); i++) {
            currentModelContent.add(testListSelModel.getElementAt(i));
        }

        // Retrieve active mode and active combination from the controller.
        NMA activeMode = nmaController.getActiveModeByStruct(struct);
        NMACombination activeCombination = nmaController.getActiveCombinationByStruct(struct);

        // Retrieve memoized testListSel indices (if any) from the controller.
        Set<Integer> memoTestIndices = nmaController.getTestListSelIndexSetByStruct(struct);

        withTestListSelListenerDisabled(() -> {
            testListSel.clearSelection();
            if (activeMode != null) {
                // Single mode selection: select the index of the active mode.
                int index = currentModelContent.indexOf(activeMode);
                if (index >= 0) {
                    SETSelectedIndicesTestListSel(new Integer[]{index});
                    nmaController.setTestListSelIndexMapByStruct(struct, Collections.singleton(index));
                } else {
                    testListSelClearSelection(struct, false, true);
                }
            } else if (activeCombination != null) {
                // Active combination: compute the indices corresponding to its modes.
                List<NMA> combinationList = new ArrayList<>(activeCombination.getNmaSet());
                combinationList.sort(Comparator.comparingInt(NMA::getNumber));
                List<Integer> indices = combinationList.stream()
                        .map(m -> currentModelContent.indexOf(m))
                        .filter(idx -> idx >= 0)
                        .collect(Collectors.toList());
                if (!indices.isEmpty()) {
                    SETSelectedIndicesTestListSel(indices.toArray(new Integer[0]));
                    nmaController.setTestListSelIndexMapByStruct(struct, new HashSet<>(indices));
                } else {
                    testListSelClearSelection(struct, false, true);
                }
            } else if (memoTestIndices != null && !memoTestIndices.isEmpty()) {
                // If a memoized combination selection exists (from a previous combination),
                // restore it.
                SETSelectedIndicesTestListSel(memoTestIndices.toArray(new Integer[0]));
            } else {
                // Fallback: no active mode/combination or memoized selection;
                // derive selection from the slider range.
                int lowerValue = getModeRangeSliderValueLower();
                int upperValue = getModeRangeSliderValueUpper();
                TreeSet<Integer> indicesToSelect = new TreeSet<>();
                for (int i = 0; i < currentModelContent.size(); i++) {
                    NMA mode = currentModelContent.get(i);
                    int modeNum = mode.getNumber();
                    if (modeNum >= lowerValue && modeNum <= upperValue) {
                        indicesToSelect.add(i);
                    }
                }
                if (!indicesToSelect.isEmpty()) {
                    int[] idxArray = indicesToSelect.stream().mapToInt(Integer::intValue).toArray();
                    SETSelectedIndicesTestListSel(ArrayUtils.toObject(idxArray));
                    nmaController.setTestListSelIndexMapByStruct(struct, indicesToSelect);
                } else {
                    testListSelClearSelection(struct, false, true);
                }
            }
        });
    }

    private void updateTestListSelForStructureChange(Structure newStructure) {
        if (newStructure == null) {
            withTestListSelListenerDisabled(() -> {
                testListSelModel.clear();
                testListSel.clearSelection();
            });
            return;
        }
        // Since testListSel always holds all modes, simply refresh its fixed content.
        reorderAndRefreshTestListSelContent(newStructure);

        // If a memoized selection exists, restore it; otherwise, update from active mode/slider.
        Set<Integer> savedSelection = nmaController.getTestListSelIndexSetByStruct(newStructure);
        if (savedSelection != null && !savedSelection.isEmpty()) {
            withTestListSelListenerDisabled(() -> {
                testListSel.clearSelection();
                SETSelectedIndicesTestListSel(ArrayUtils.toObject(
                        savedSelection.stream().mapToInt(Integer::intValue).toArray()));
            });
        } else {
            updateTestListSel(newStructure, false);
        }
    }

    // Content and Structure handling methods
    private void reorderAndRefreshTestListSelContent(Structure structure) {
        if (structure == null || structure != nmaController.getSelectedStructure()) {
            return; // Abort if it doesn't match the expected structure
        }

        // TODO channge to testListSel here?
        List<NMA> allNmas = nmaController.getAllModesForAllAvailableModeList(structure);
        withTestListSelListenerDisabled(() -> {
            testListSelModel.clear();
            allNmas.forEach(testListSelModel::addElement);

            // Update selection based on current slider values
            updateTestListSel(structure, true);
        });
    }

    private double getPreciseDoubleValue(JSpinner spinner) throws NumberFormatException {
        if (spinner != null) {
            JSpinner.DefaultEditor editor = (JSpinner.DefaultEditor) spinner.getEditor();
            BigDecimal bd = new BigDecimal(editor.getTextField().getText());

            if (Math.abs(bd.doubleValue() - (Double) spinner.getValue()) > 1e-3) {
                throw new NumberFormatException("Values doesn't correspond!");
            }

            return bd.doubleValue();
        }
        return 0d;
    }

    private void setPreciseDoubleValue(JSpinner spinner, double value) {
        if (spinner != null) {
            JSpinner.DefaultEditor editor = (JSpinner.DefaultEditor) spinner.getEditor();

            // Round the value to one decimal place
            double roundedValue = Math.round(value * 10.0) / 10.0;

            DecimalFormat format;
            if (roundedValue == (long) roundedValue) {
                format = new DecimalFormat("#");
            } else {
                format = new DecimalFormat("#.#");
            }

            String formattedValue = format.format(roundedValue);
            editor.getTextField().setText(formattedValue);
            spinner.setValue(roundedValue);
        }
    }

    /**
     * Brings GUI up to date with the recent changes in the Analyst. Note: This
     * should not update the GUI State in itself but just *REFLECT* the changes
     * that have been made outside of the refreshing
     *
     * @param structure The structure to refresh for
     * @param refreshNma if {@code true} the NMA-related components will be
     * refreshed
     */
    private void refreshComboBoxes(Structure structure, boolean refreshNma) {
        HashSet<Structure> selectedStructresFromFirst = getSelectedStructuresFromFirst();

        // Handle case where no structure is selected
        if (structure == null && (selectedStructresFromFirst == null || selectedStructresFromFirst.isEmpty())) {
            handleNoSelectedStructure(refreshNma);
            nmaController.setPreviousStructure(null);  // Set to null when no structure is selected

            // import/trajectory buttons are not excluded as structure is null
            revalidate();
            setGUIEnabled(true, false, false);
            return;
        }

        // Determine which structure to use for refresh
        Structure structureToUse = structure;
        if (structure == null && selectedStructresFromFirst != null && !selectedStructresFromFirst.isEmpty()) {
            // TODO Here only selected the FIRST structure for the GUI update
            structureToUse = selectedStructresFromFirst.stream().findFirst().get();
        }

        // Handle actual refresh based on conditions
        if (structureToUse != null) {
            boolean shouldRefresh = structureToUse != nmaController.getPreviousStructure()
                    || nmaController.hasGuiStateChangedForStruct(structureToUse)
                    || nmaController.wereMultipleActiveStructure()
                    || isTopComponentInit.get();

            if (shouldRefresh) {
                // Start the actual refresh process
                refreshSelectionComboBox();

                if (refreshNma) {
                    List<Integer> selectedChainIndices = getSelectedChainIndices(structureToUse);

                    // This call has GUI State update
                    refreshChainListAndChainCompSelListContent(structureToUse, true);

                    // This call has GUI State update
                    reorderAndRefreshAllAvailableModeListContent(structureToUse);

                    reorderAndRefreshTestListSelContent(structureToUse);

                    // ======== nmaListSel active selection is handled here ============
                    handleNmaListSelSelection(structureToUse, true);

                    updateComputedForChainsLabel(structureToUse, selectedChainIndices);
                }

                setGUIEnabledBasedOnChainList();
                nmaController.setPreviousStructure(structureToUse);
            }
        }
    }

    /**
     * Method handling when all the structure have been deselected It is an
     * end-of-workflow so the GUIState has to be updated for the lastly selected
     * structure. Be careful, it handless both nmaListSel and
     * allAvailableModeList
     *
     * @param refreshNma
     */
    private void handleNoSelectedStructure(boolean refreshNma) {
        if (!refreshNma) {
            return;
        }
        chainListModel.removeAllElements();

        if (nmaController.getPreviousStructure() == null || nmaController.hasGuiStateChangedForStruct(nmaController.getPreviousStructure())) {
            chainCompSelListModel.removeAllElements();
            computedForChainsjLabel.setText("");
        }

        // Handle the case when the TopComponent is opened after structure loading
        if ((nmaController.getIsInitializationCompleted() && nmaController.getPreviousStructure() == null) || !nmaController.getIsInitializationCompleted()) {
            if (structureController.getActiveStructureCount() > 0) {
                Structure structure = structureController.getActiveDataItems().iterator().next();
                refreshChainListAndChainCompSelListContent(structure, true);
            }
        }

        nmaController.getAsyncStateHandler().signalStateChange(); // Signal that state is about to change
        removeAllModesFromAllAvailableModeList();
        withTestListSelListenerDisabled(() -> removeAllModesFromTestListSel());
        nmaController.getAsyncStateHandler().signalStateStable(); // Signal that state is stable

        // Update the state for ALL structures
        nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
            for (Structure structure : structureController.getStructures()) {
                nmaController.getAsyncStateHandler().signalStateChange(); // Signal that state is about to change
                GUIState guiState = nmaController.getGuiStateByStruct(structure);
                if (guiState != null) {
                    GUIState updatedStateAllAvailableModeList = guiState.withAllAvailableModeList(new ArrayList<>());
                    nmaController.setGuiStateByStruct(updatedStateAllAvailableModeList, structure);
                }
                nmaController.getAsyncStateHandler().signalStateStable(); // Signal that state is stable

                nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
                    removeAllElementsFromNmaListSelByStruct(structure, true, false, true);
                });
            }
        });
    }

    private void refreshSelectionComboBox() {
        if (selectionComboBoxModel.getSize() > 0) {
            selectionComboBoxModel.removeAllElements();
        }
        selectionController.getActiveSelections().forEach(selectionComboBoxModel::addElement);
    }

    private List<Integer> getSelectedChainIndices(Structure structure) {
        if (chainList == null || isTopComponentInit.get()) {
            return Collections.singletonList(0); // default to first element
        }

        List<String> selectedChains = chainList.getSelectedValuesList();
        if (selectedChains == null) {
            return Collections.singletonList(0); // default to first element
        }

        List<String> structListString = Optional.ofNullable(structure.getChains())
                .orElse(Collections.emptyList())
                .stream()
                .filter(Objects::nonNull)
                .map(Chain::getIdentifier)
                .collect(Collectors.toList());

        if (structListString.isEmpty()) {
            return Collections.singletonList(0); // default to first element
        }

        return selectedChains.stream()
                .filter(Objects::nonNull)
                .map(structListString::indexOf)
                .collect(Collectors.toList());
    }

    private void refreshChainListAndChainCompSelListContent(Structure structure, Boolean isGUIStateUpdated) {
        boolean isFromWorkspace = nmaController.isGlobalLoadingFromWorkspace();
        if (((nmaController.getSelectedStructure() != null
                && structure != nmaController.getSelectedStructure())
                || (getSelectedStructuresFromFirst() != null
                && !getSelectedStructuresFromFirst().isEmpty()
                && structure != getSelectedStructuresFromFirst().iterator().next()))
                && !isFromWorkspace) {
            return; // Abort if it doesn't match the expected structure
        } else if ((structure != nmaController.getSelectedStructure() && isFromWorkspace)
                || isTopComponentInit.get()) {
            refreshChainCompSelList(structure);
            return;
        }

        // chainList for Trajectory computations
        chainListModel.removeAllElements();
        structure.getChains().forEach(ch -> chainListModel.addElement(ch.getIdentifier()));

        // refresh the list content and selected values
        // has a call to GUIState
        refreshChainCompSelList(structure);
    }

    private void handleNmaListSelSelection(Structure structure, Boolean isGUIStateUpdated) {
        if (structure == null || structure != nmaController.getSelectedStructure()) {
            return; // Abort if it doesn't match the expected structure
        }

        // No need for AsyncStateHandler. UI updates should happen on EDT.
        // Get the *expected* state from the controller.
        // TODO check for separation of concerns here
        //List<NMA> expectedNmas = nmaController.getGuiStateByStruct(structure).getNmaListSel();
        //Set<Integer> expectedSelectedIndices = nmaController.getGuiStateByStruct(structure).getSelectedNmaListSelIndices();
        List<NMA> expectedNmas = nmaController.getActiveNmaListSelMapByStruct(structure);
        Set<Integer> expectedSelectedIndices = nmaController.getNmaListSelIndexSetByStruct(structure);

        if (expectedNmas == null || expectedSelectedIndices == null) {
            return;
        }

        withNmaListSelListenerDisabled(() -> {
            // 1. Update the *content* of the list.
            nmaListSelModel.clear();

            // GUIState will be updated in setActiveNamListSel
            ADDModesToNmaListSelByStruct(structure, expectedNmas, isGUIStateUpdated, false);
            int[] indices = expectedSelectedIndices.stream().mapToInt(Integer::intValue).toArray();
            if (expectedSelectedIndices.size() != nmaListSelModel.size()) {
                SETSelectedIndicesNmaListSel(ArrayUtils.toObject(indices));
            } else {
                nmaListSelClearSelection(structure, false, true);
            }
        });

        setGUIEnabled(true, true, false); // TODO Keep for now, will refactor later.
    }

    public void refreshADDModesToNmaListSelForStruct(Structure structure, Set<NMA> modesToAdd,
            Boolean isGUIStateChanged,
            Boolean isNmaListSelListenerDisable) {

        // This call has a GUI State update
        removeAllElementsFromNmaListSelByStruct(structure, isGUIStateChanged, false, true);

        // This call has a GUI State update
        ADDModesToNmaListSelByStruct(structure, nmaController.reorderListNmaContent(new ArrayList<>(modesToAdd)), isGUIStateChanged, isNmaListSelListenerDisable);
    }

    private void updateComputedForChainsLabel(Structure structure, List<Integer> selectedChainIndices) {
        if (structure == null) {
            return;
        }

        if ((nmaController.getSelectedStructure() != null
                && structure != nmaController.getSelectedStructure())
                || (getSelectedStructuresFromFirst() != null
                && !getSelectedStructuresFromFirst().isEmpty()
                && structure != getSelectedStructuresFromFirst().iterator().next())) {
            return; // Abort if it doesn't match the expected structure
        }

        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
        if (!nmaResult.isPresent()) {
            computedForChainsjLabel.setText("");
            return;
        }

        StringBuilder sb = new StringBuilder();
        List<String> computedForChainList = nmaResult.get().getNMAs().getComputedForChainList();
        if (computedForChainList.isEmpty()) {
            computedForChainsjLabel.setText("");
            return;
        }

        computedForChainList.forEach(s -> sb.append(s).append(", "));
        sb.setLength(sb.length() - 2);
        computedForChainsjLabel.setText(sb.toString());

        updateChainSelectionFromComputedForChainList(structure, computedForChainList, selectedChainIndices);
    }

    private void updateChainSelectionFromComputedForChainList(Structure structure, List<String> computedForChainList, List<Integer> selectedChainIndices) {
        if (structure != nmaController.getSelectedStructure() || structure == null) {
            return; // Abort if it doesn't match the expected structure
        }

        List<String> chainListString = IntStream.range(0, chainListModel.size()).mapToObj(chainListModel::get).collect(Collectors.toList());
        List<String> differences = chainListString.stream().filter(element -> !computedForChainList.contains(element)).collect(Collectors.toList());

        boolean[] enabledFlags = new boolean[chainListString.size()];
        Arrays.fill(enabledFlags, Boolean.TRUE);
        enabledFlagsChainByStruct.put(structure, enabledFlags);

        for (String chainStringInd : differences) {
            enabledFlags[chainListModel.indexOf(chainStringInd)] = false;
        }

        Integer[] indices = selectedChainIndices.toArray(new Integer[0]);
        int[] chainIndArray = Arrays.stream(indices).mapToInt(Integer::intValue).toArray();

        chainList.setSelectionModel(new DisabledItemSelectionModel());

        // Update the state
        GUIState updatedState = nmaController.getGuiStateByStruct(structure).withSelectedChainIndices(selectedChainIndices);
        nmaController.setGuiStateByStruct(updatedState, structure);

        chainList.setSelectedIndices(chainIndArray);

        List<Chain> structChains = structure.getChains().stream()
                .filter(c -> chainList.getSelectedValuesList().contains(c.getIdentifier()))
                .collect(Collectors.toList());

        // ============ NEW: Guard against setting empty chain list ============
        if (structChains.isEmpty()) {
            // Check if there's already a valid chain list - if so, preserve it
            List<Chain> existingChains = nmaController.getActiveChainListByStruct(structure);
            if (existingChains != null && !existingChains.isEmpty()) {
                log.debug("Preserving existing active chain list for " + structure.getName()
                        + " (" + existingChains.size() + " chains) - UI selection resolved to empty");
                // Don't call setActiveChainListByStruct - keep existing
            } else {
                log.warn("Cannot determine valid chain selection for " + structure.getName()
                        + " - skipping setActiveChainListByStruct. User may need to re-select chains.");
                // Don't call setActiveChainListByStruct with empty list
            }
            chainList.setCellRenderer(new DisabledItemListCellRenderer());
            return;
        }

        nmaController.setActiveChainListByStruct(structure, structChains);
        chainList.setCellRenderer(new DisabledItemListCellRenderer());
    }

    private void setGUIEnabledBasedOnChainList() {
        if (chainListModel.getSize() > 0) {
            setGUIEnabled(true, true, false);
        } else {
            setGUIEnabled(false, true, true);
        }
    }

    private List<Integer> getAllChainListEnabledIndex(Structure structure) {
        List<Integer> allChainListEnabledIndex = IntStream.range(0, chainListModel.size()).boxed()
                .filter(i -> {
                    if (enabledFlagsChainByStruct.get(structure) != null
                            && i < enabledFlagsChainByStruct.get(structure).length) {
                        return enabledFlagsChainByStruct.get(structure)[i];
                    } else {
                        return false;
                    }
                })
                .collect(Collectors.toList());

        return allChainListEnabledIndex;
    }

    private List<Chain> getEnabledFlagsStructChainList(Structure structure, List<Integer> allChainListEnabledIndex) {
        List<String> allChainList = IntStream.range(0, chainListModel.size()).mapToObj(chainListModel::get).collect(Collectors.toList());

        List<String> filteredList
                = IntStream.range(0, allChainList.size())
                        .filter(i -> {
                            return allChainListEnabledIndex.contains(i);
                        })
                        .mapToObj(allChainList::get)
                        .collect(Collectors.toList());

        List<Chain> structChains = structure.getChains().stream()
                .filter(c -> filteredList.contains(c.getIdentifier()))
                .collect(Collectors.toList());

        return structChains;
    }

    protected void refreshDefaultSelectionChainList(Structure structure, boolean isFromWorkspace) {
        if (structure == null) {
            return;
        }

        if (!structure.equals(nmaController.getSelectedStructure()) && !isFromWorkspace) {
            return; // Abort if it doesn't match the expected structure
        } else if (!structure.equals(nmaController.getSelectedStructure()) && isFromWorkspace) {

            // TODO Manage background selection of active chain(s) for unselected structure at workspace loading
            List<Chain> structChains = structure.getChains();
            nmaController.setActiveChainListByStruct(structure, structChains);

            return;
        }

        List<Integer> allChainListEnabledIndex = getAllChainListEnabledIndex(structure);
        List<Chain> structChains = getEnabledFlagsStructChainList(structure, allChainListEnabledIndex);

        // Update the state
        GUIState updatedState = nmaController.getGuiStateByStruct(structure).withSelectedChainIndices(allChainListEnabledIndex);
        nmaController.setGuiStateByStruct(updatedState, structure);

        chainList.setSelectedIndices(allChainListEnabledIndex.stream().mapToInt(Integer::intValue).toArray());

        nmaController.setActiveChainListByStruct(structure, structChains);
    }

    /**
     * Refreshes the chainCompSelList to show available chains for computation.
     * Enhanced to handle multiple structure selection by showing a union of all
     * chains.
     *
     * @param structure The primary structure or null if multiple structures are
     * selected
     */
    private void refreshChainCompSelList(Structure structure) {
        // Store previous selection to preserve it when possible
        Set<String> previouslySelectedChains = new HashSet<>();
        for (int i = 0; i < chainCompSelList.getSelectedIndices().length; i++) {
            int idx = chainCompSelList.getSelectedIndices()[i];
            if (idx >= 0 && idx < chainCompSelListModel.getSize()) {
                previouslySelectedChains.add(chainCompSelListModel.getElementAt(idx));
            }
        }

        boolean isUpdatingListOld = isUpdatingList;
        isUpdatingList = true;

        try {
            // Clear the current chain list
            chainCompSelListModel.removeAllElements();

            HashSet<Structure> selectedStructures = getSelectedStructuresFromFirst();

            // Multiple structure selection case
            if (selectedStructures != null && !selectedStructures.isEmpty()) {
                // Collect and display a union of all available chains
                Set<String> allUniqueChains = collectUniqueChains(selectedStructures);

                // Apply chain filtering or other business logic if needed
                // ... (additional filtering logic would go here)
                // Sort the chains for consistent display
                List<String> sortedChains = new ArrayList<>(allUniqueChains);
                Collections.sort(sortedChains);

                // Populate the list model with all unique chains
                for (String chain : sortedChains) {
                    chainCompSelListModel.addElement(chain);
                }

                // Store the chain list content for all selected structures
                for (Structure struct : selectedStructures) {
                    nmaController.setActiveChainComplSelListByStruct(struct, Collections.list(chainCompSelListModel.elements()));
                }

                // Debug log
                log.debug("Multi-structure mode: Set " + sortedChains.size()
                        + " unique chains for " + selectedStructures.size() + " structures");
            } // Single structure selection
            else if (structure != null) {
                // Add all chains from the single structure
                for (Chain chain : structure.getChains()) {
                    chainCompSelListModel.addElement(chain.getIdentifier());
                }

                // Store the chain list content for the single structure
                nmaController.setActiveChainComplSelListByStruct(
                        structure,
                        Collections.list(chainCompSelListModel.elements())
                );

                // Debug log
                log.debug("Single-structure mode: Set " + structure.getChains().size()
                        + " chains for structure " + structure.getName());
            }

            // Restore previous selection when possible
            restoreChainSelection(previouslySelectedChains);

            // Update enabled flags for visualization
            updateChainCompSelListEnabledFlags(selectedStructures, structure);

            // Ensure chain selection state is consistent with the controller
            syncChainSelectionWithController(selectedStructures, structure);
        } finally {
            isUpdatingList = isUpdatingListOld;
        }

        // Add this call after isUpdatingList is restored to false
        ensureChainSelectionRegistered();
    }

    /**
     * Collects all unique chains from the given structures.
     *
     * @param structures The set of structures to collect chains from
     * @return Set of unique chain identifiers
     */
    private Set<String> collectUniqueChains(Set<Structure> structures) {
        // For performance, use caching if we've seen this structure before
        Set<String> result = new HashSet<>();

        // Collect and merge all chain identifiers
        for (Structure struct : structures) {
            result.addAll(getCachedChainsForStructure(struct));
        }

        return result;
    }

    /**
     * Restores chain selection based on previously selected chains.
     *
     * @param previouslySelectedChains The chains that were previously selected
     */
    private void restoreChainSelection(Set<String> previouslySelectedChains) {
        // Skip if no previous selection or empty list
        if (previouslySelectedChains.isEmpty() || chainCompSelListModel.getSize() == 0) {
            return;
        }

        // Clear current selection
        chainCompSelList.clearSelection();

        // Add each previously selected chain if it still exists
        for (int i = 0; i < chainCompSelListModel.getSize(); i++) {
            String chain = chainCompSelListModel.getElementAt(i);
            if (previouslySelectedChains.contains(chain)) {
                chainCompSelList.addSelectionInterval(i, i);
            }
        }

        // If nothing was selected but we have items, select the first one
        if (chainCompSelList.getSelectedIndices().length == 0) {
            chainCompSelList.setSelectedIndex(0);
        }
    }

    /**
     * Updates enabled flags for chain selection list based on structure(s)
     *
     * @param selectedStructures Set of selected structures or null
     * @param singleStructure Single structure or null
     */
    private void updateChainCompSelListEnabledFlags(HashSet<Structure> selectedStructures, Structure singleStructure) {
        // For multiple selected structures
        if (selectedStructures != null && !selectedStructures.isEmpty()) {
            // Track which chains belong to which structures for UI display
            Map<String, Set<Structure>> chainToStructuresMap = new HashMap<>();

            // Build the mapping
            for (Structure struct : selectedStructures) {
                Set<String> structChains = struct.getChains().stream()
                        .map(Chain::getIdentifier)
                        .collect(Collectors.toSet());

                for (String chain : structChains) {
                    chainToStructuresMap.computeIfAbsent(chain, k -> new HashSet<>()).add(struct);
                }

                // Create or update enabled flags for this structure
                boolean[] flags = enabledFlagsChainByStruct.computeIfAbsent(struct,
                        k -> new boolean[chainCompSelListModel.getSize()]);

                // Adjust array size if needed
                if (flags.length != chainCompSelListModel.getSize()) {
                    boolean[] newFlags = new boolean[chainCompSelListModel.getSize()];
                    System.arraycopy(flags, 0, newFlags, 0, Math.min(flags.length, newFlags.length));
                    flags = newFlags;
                    enabledFlagsChainByStruct.put(struct, flags);
                }

                // Update flags based on chain availability
                for (int i = 0; i < chainCompSelListModel.getSize(); i++) {
                    String chainId = chainCompSelListModel.getElementAt(i);
                    flags[i] = structChains.contains(chainId);
                }
            }

            // Store the mapping for renderer use
            chainStructureMapping = chainToStructuresMap;
        } // For single selected structure
        else if (singleStructure != null) {
            boolean[] flags = enabledFlagsChainByStruct.computeIfAbsent(singleStructure,
                    k -> new boolean[chainCompSelListModel.getSize()]);

            // Adjust array size if needed
            if (flags.length != chainCompSelListModel.getSize()) {
                flags = new boolean[chainCompSelListModel.getSize()];
                for (int i = 0; i < flags.length; i++) {
                    flags[i] = true; // All chains should be available for single structure
                }
                enabledFlagsChainByStruct.put(singleStructure, flags);
            }

            // Clear the mapping as it's not needed for single structure
            chainStructureMapping = null;
        }
    }

    /**
     * Synchronizes UI chain selection with controller state.
     *
     * @param selectedStructures Multiple selected structures or null
     * @param singleStructure Single selected structure or null
     */
    private void syncChainSelectionWithController(HashSet<Structure> selectedStructures, Structure singleStructure) {
        if (selectedStructures != null && !selectedStructures.isEmpty()) {
            // For multi-structure: check if any structure has a selection
            boolean hasAnySelection = false;
            Structure firstStructure = selectedStructures.iterator().next();

            for (Structure struct : selectedStructures) {
                Set<Integer> selIndices = nmaController.getActiveSelectedChainCompSelListIndicesByStruct(struct);
                if (selIndices != null && !selIndices.isEmpty()) {
                    hasAnySelection = true;
                    break;
                }
            }

            // If no structure has a selection, create default selection
            if (!hasAnySelection && chainCompSelListModel.getSize() > 0) {
                // Select first item by default
                chainCompSelList.setSelectedIndex(0);

                // Process the selection through normal event handling
                chainCompSelListValueChanged(new ListSelectionEvent(
                        chainCompSelList, 0, 0, false));
            }
        } else if (singleStructure != null) {
            // For single structure: check controller state
            Set<Integer> selIndices = nmaController.getActiveSelectedChainCompSelListIndicesByStruct(singleStructure);

            // If no selection in controller but we have items, select first by default
            if ((selIndices == null || selIndices.isEmpty()) && chainCompSelListModel.getSize() > 0) {
                chainCompSelList.setSelectedIndex(0);

                // Process the selection through normal event handling
                chainCompSelListValueChanged(new ListSelectionEvent(
                        chainCompSelList, 0, 0, false));
            }
        }
    }

    /**
     * Gets chains for a structure with caching
     */
    private List<String> getCachedChainsForStructure(Structure structure) {
        return structureChainCache.computeIfAbsent(structure, s
                -> s.getChains().stream()
                        .map(Chain::getIdentifier)
                        .sorted()
                        .collect(Collectors.toList())
        );
    }

    /**
     * Initializes the chain selection component with custom renderer. Call this
     * from the constructor or initialization method.
     */
    private void initializeChainSelectionComponent() {
        // Apply custom renderer
        chainCompSelList.setCellRenderer(new ChainSelectionRenderer());

        // Initialize cache
        structureChainCache = new HashMap<>();

        // Initialize mapping field
        chainStructureMapping = new HashMap<>();
    }

    /**
     * Clears the chain cache when appropriate. Call this when structures are
     * added/removed or when structure data changes.
     */
    private void clearChainCache() {
        structureChainCache.clear();
    }

    @Override
    public void itemStateChanged(ItemEvent event) {
        for (int index : chainCompSelList.getSelectedIndices()) {
            enabledFlagsChainByStruct.get(nmaController.getSelectedStructure())[index] = true;
        }
        chainList.repaint();
    }

    @Override
    public void onCorrelationThresholdChanged() {
    }

    @Override
    public void onCorrelationsComputed(Structure structure) {
        setGUIEnabled(true, false, true);

        /*        SwingUtilities.invokeLater(() -> {
        updateCorrelationStrategyButtonState();
        });*/
    }

    @Override
    public void onCorrelationSticksChanged(Structure structure) {
        /*        SwingUtilities.invokeLater(() -> {
        updateCorrelationStrategyButtonState();
        });*/
    }

    @Override
    public void onComparativeModeActivated() {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void onComparativeModeDeactivated() {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void onStructuralAlignmentModeActivated() {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void onStructuresAlignmentComputed() {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void onFluctuationsComputed(List<Structure> structureList) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void onFluctuationsChanged(Structure structure) {
        SwingUtilities.invokeLater(() -> {
            Set<Structure> selectedStructures = getSelectedStructuresFromFirst();
            if (selectedStructures == null || selectedStructures.isEmpty()) {
                return;
            }

            updateFluctuationToggleButtonState(selectedStructures);
        });
    }

    private class DisabledItemListCellRenderer extends DefaultListCellRenderer {

        private static final long serialVersionUID = 1L;

        @Override
        public Component getListCellRendererComponent(JList list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
            Component comp = super.getListCellRendererComponent(list, value, index, false, false);
            JComponent jc = (JComponent) comp;
            boolean[] enabledFlags = enabledFlagsChainByStruct.get(nmaController.getSelectedStructure());
            if (enabledFlags != null && index <= enabledFlags.length - 1 && enabledFlags[index]) {
                if (isSelected) {
                    comp.setForeground(Color.black);
                    comp.setBackground(Color.green);
                } else {
                    comp.setForeground(Color.blue);
                }
                return comp;
            }
            comp.setEnabled(false);
            return comp;
        }
    }

    private class DisabledItemSelectionModel extends DefaultListSelectionModel {

        private static final long serialVersionUID = 1L;

        @Override
        public void setSelectionInterval(int index0, int index1) {
            boolean[] enabledFlags = enabledFlagsChainByStruct.get(nmaController.getSelectedStructure());
            if (enabledFlags != null && enabledFlags[index0]) {
                super.setSelectionInterval(index0, index0);
            } else if (enabledFlags != null) {
                /*
                 * The previously selected index is before this one,
                 * so walk forward to find the next selectable item.
                 */
                if (getAnchorSelectionIndex() < index0) {
                    for (int i = index0; i < enabledFlags.length; i++) {
                        if (enabledFlags[i]) {
                            super.setSelectionInterval(i, i);
                            return;
                        }
                    }
                } /*
                 * Otherwise, walk backward to find the next selectable item.
                 */ else {
                    for (int i = index0; i >= 0; i--) {
                        if (enabledFlags[i]) {
                            super.setSelectionInterval(i, i);
                            return;
                        }
                    }
                }
            }
        }
    }

    private void setWindowTitle(final String title) {
        if (title == null) {
            setName(cz.caver.nma.gui.Bundle.CTL_NMATopComponent());
        } else {
            setName(cz.caver.nma.gui.Bundle.CTL_NMATopComponent() + " (" + title + ")");
        }
    }

    public void refresh(boolean isTrajectoryExcluded) {
        if (loading) {
            return;
        }
        refreshGUI(isTrajectoryExcluded);

        Structure structure = getSelectedStructure();
        if (structure == null) {
            setGUIEnabled(false, true, false);
            return;
        }

        // currently active structure is set
        setWindowTitle(structure.getName());
        setComputationEnabled(true, nmaController.getActiveChainCompSelectionByStruct(structure) != null
                && !nmaController.getActiveChainCompSelectionByStruct(structure).isEmpty());

        Lookup.getDefault().lookup(NMAController.class
        ).setVertexThreshold(getPreciseDoubleValue(vertexThresholdSpinner));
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
            return Lookup.getDefault().lookup(StructureController.class
            ).getFirstActiveStructure();
        }
    }

    private HashSet<Structure> getSelectedStructuresFromFirst() {
        if (structureController != null) {
            if (structureController.getActiveStructureCount() == 0) {
                return null;
            }
            return structureController.getActiveStructures();
        } else {
            return Lookup.getDefault().lookup(StructureController.class
            ).getActiveDataItems();
        }
    }

    public int getAmplitudeSliderValue() {
        return ((int) this.nmaSlider.getValue());
    }

    public int getModeRangeSliderValueLower() {
        return ((int) this.modeRangeSlider.getLowerValue());
    }

    public int getModeRangeSliderValueUpper() {
        return ((int) this.modeRangeSlider.getUpperValue());
    }

    public JCheckBox getTrajToAllTunnelsCheckBox() {
        return trajToAllTunnelsCheckBox;
    }

    public JCheckBox getIsTrajMinimized() {
        return isTrajMinimized;
    }

    public ListSelectionListener getTestListSelSelectionListener() {
        return testListSelSelectionListener;
    }

    public void setIsUpdatingTestList(boolean isUpdatingTestList) {
        this.isUpdatingTestList = isUpdatingTestList;
    }

    /**
     * Resets all container panels and disables all GUI components.
     */
    public void refreshGUI(boolean excludeTrajButton) {
        // window title with current structure is cleared
        setWindowTitle(null);

        // advanced settings
        testListSelSelectionPanel.setVisible(advancedSettings);
        nmaNMAPanel.setVisible(advancedSettings);

        revalidate();
        setGUIEnabled(true, false, excludeTrajButton);
    }

    /**
     * Sets the channel computation's window GUI enabled/disabled.
     *
     * @param enabled
     */
    public void setGUIEnabled(boolean enabled, boolean isImportExcluded, boolean isTrajectoryExcluded) {
        Structure selectedStructure = getSelectedStructure();

        setModeSelectionGUIEnabled(enabled);

        if (!isTrajectoryExcluded) {
            nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
                setTrajectoryGUIEnabled(selectedStructure);
            });
        }

        setModeVisualizationGUIEnabled(enabled);

        HashSet<Structure> selectedStructuresFromFirst = getSelectedStructuresFromFirst();
        if (!isImportExcluded) {
            if (selectedStructure != null
                    || (selectedStructuresFromFirst != null && !selectedStructuresFromFirst.isEmpty())) {
                if (selectedStructure != null) {
                    setComputationEnabled(enabled, nmaController.getActiveChainCompSelectionByStruct(selectedStructure) != null
                            && !nmaController.getActiveChainCompSelectionByStruct(selectedStructure).isEmpty());
                } else if (selectedStructuresFromFirst != null) {
                    boolean isAtLeastOneActiveChainCompSelected = selectedStructuresFromFirst.stream().anyMatch(structure -> {
                        return nmaController.getActiveChainCompSelectionByStruct(structure) != null
                                && !nmaController.getActiveChainCompSelectionByStruct(structure).isEmpty();
                    });
                    setComputationEnabled(enabled, isAtLeastOneActiveChainCompSelected);
                }
            } else {
                setComputationEnabled(false, false);
            }
        }

        if (nmaComputationPanel != null) {
            nmaComputationPanel.revalidate();
            nmaComputationPanel.repaint();
        }
    }

    /**
     * Ensures initial chain selection is properly registered with the
     * controller. Call this after chains have been loaded and initially
     * selected.
     */
    private void ensureChainSelectionRegistered() {
        // Skip if the list is empty
        if (chainCompSelListModel.isEmpty()) {
            return;
        }

        // If nothing is visually selected but we have items, select the first one
        if (chainCompSelList.getSelectedIndices().length == 0 && chainCompSelListModel.getSize() > 0) {
            chainCompSelList.setSelectedIndex(0);
        }

        // Important: Force trigger the selection event with isUpdatingList=false
        boolean oldUpdatingValue = isUpdatingList;
        isUpdatingList = false;
        try {
            // Create and dispatch a manual selection event
            ListSelectionEvent event = new ListSelectionEvent(
                    chainCompSelList,
                    0,
                    chainCompSelList.getSelectedIndices().length - 1,
                    false
            );
            chainCompSelListValueChanged(event);

            // Debug output
            System.out.println("Forced chain selection registration: "
                    + Arrays.toString(chainCompSelList.getSelectedIndices()));
        } finally {
            isUpdatingList = oldUpdatingValue;
        }
    }

    public void setComputationEnabled(boolean enabled, boolean isAtLeastOneActiveChainCompSelected) {
        if (importButton != null && modeWizardButton != null && computeModes != null) {
            modeWizardButton.setEnabled(enabled);
            nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
                boolean isMultipleStructures = getSelectedStructuresFromFirst() != null && getSelectedStructuresFromFirst().size() > 1;
                importButton.setEnabled(enabled || isMultipleStructures);
                chainCompSelList.setEnabled(enabled || isMultipleStructures);
                computeModes.setEnabled(enabled
                        && isAtLeastOneActiveChainCompSelected);
            });
        }
    }

    private void updateToggleButtonsState() {
        HashSet<Structure> selectedStructures = getSelectedStructuresFromFirst();
        if (selectedStructures == null || selectedStructures.isEmpty()) {
            return;
        }

        // Update Fluctuation Toggle State
        boolean allFluctuationsActive = selectedStructures.stream()
                .allMatch(structure -> nmaController.getFluctuationBooleanStructMap()
                .getOrDefault(structure, false));
        jToggleFluctuation.setSelected(allFluctuationsActive);

        // Update Vectors Toggle State
        boolean allVectorsActive = selectedStructures.stream()
                .allMatch(structure -> nmaController.getVectorFieldBooleanStructMap()
                .getOrDefault(structure, false));
        jToggleVectors.setSelected(allVectorsActive);
    }

    private void setModeVisualizationGUIEnabled(boolean enabled) {
        // Early validation checks
        if (jToggleFluctuation == null /*|| jToggleCorrButton1 == null*/
                || correlationsSpinnerPos1 == null || jToggleVectors == null) {
            return;
        }

        HashSet<Structure> selectedStructures = getSelectedStructuresFromFirst();
        if (selectedStructures == null || selectedStructures.isEmpty()) {
            // Explicitly disable all components when no structures are selected
            jToggleFluctuation.setEnabled(false);
            jToggleVectors.setEnabled(false);
            jButton1.setEnabled(false);
            //jToggleCorrButton1.setEnabled(false);
            correlationsSpinnerPos1.setEnabled(false);
            correlationsSpinnerNeg1.setEnabled(false);
            return;
        }

        // Cache the controller to avoid repeated lookups
        NMAController controller = Lookup.getDefault().lookup(NMAController.class);
        if (controller == null) {
            jToggleFluctuation.setEnabled(false);
            jToggleVectors.setEnabled(false);
            jButton1.setEnabled(false);
            //jToggleCorrButton1.setEnabled(false);
            correlationsSpinnerPos1.setEnabled(false);
            correlationsSpinnerNeg1.setEnabled(false);
            return;
        }

        // Check if any selected structure has completed NMA results
        boolean hasNMAResults = selectedStructures.stream()
                .anyMatch(structure -> controller.getLatestCompletedNMAResultByStructure(structure).isPresent());

        // ========== CRITICAL FIX: Check for SINGLE active mode (not combination) ==========
        // For vectors, we need a single mode active AND no combination active
        boolean hasSingleActiveMode = selectedStructures.stream()
                .anyMatch(structure -> {
                    NMA activeMode = controller.getActiveModeByStruct(structure);
                    NMACombination activeCombination = controller.getActiveCombinationByStruct(structure);
                    // Only true if there's an active mode AND no active combination
                    return activeMode != null && activeCombination == null;
                });

        // Check if any selected structure has active chains
        boolean hasActiveChains = selectedStructures.stream()
                .anyMatch(structure -> {
                    List<Chain> chains = controller.getActiveChainListByStruct(structure);
                    return chains != null && !chains.isEmpty();
                });

        // Enable/disable GUI components based on computed conditions
        jToggleFluctuation.setEnabled(hasNMAResults);

        // ========== UPDATED: Only enable vectors for single mode (not combination) ==========
        jToggleVectors.setEnabled(
                hasNMAResults
                && hasSingleActiveMode // Changed from hasActiveMode to hasSingleActiveMode
                && !testListSelModel.isEmpty()
                && hasActiveChains
        );

        if (hasNMAResults) {
            updateToggleButtonsState();
        }

        // Check for active tunnels
        boolean hasActiveTunnel = selectedStructures.stream()
                .anyMatch(structure -> controller.getActiveTunnelByStruct(structure) != null);
        jButton1.setEnabled(hasNMAResults && hasActiveTunnel);

        // Check for correlation maps
        boolean hasCorrMap = selectedStructures.stream()
                .anyMatch(structure -> controller.getCorrMapByStruct(structure) != null);
        //jToggleCorrButton1.setEnabled(hasNMAResults /* && hasCorrMap */);

        correlationsSpinnerPos1.setEnabled(hasNMAResults);
        correlationsSpinnerNeg1.setEnabled(hasNMAResults);
    }

    private void setTrajectoryGUIEnabled(Structure selectedStructure) {
        /**
         * If the "Advanced" checkbox is not activated, nmaListSel is actually
         * considered empty
         */
        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(getSelectedStructure());
        if (computeTrajectoryJButton != null && nmaSlider != null && chainList != null && amplitude != null) {
            Boolean nmaListSelModelNotEmpty = true;
            if (advancedSettingsCheckBox.isEnabled() && advancedSettingsCheckBox.isSelected()) {
                nmaListSelModelNotEmpty = !nmaListSelModel.isEmpty();
            }

            nmaSlider.setEnabled((Lookup.getDefault().lookup(NMAController.class
            ).getActiveCombinationByStruct(selectedStructure) != null
                    || Lookup.getDefault().lookup(NMAController.class
                    ).getActiveModeByStruct(selectedStructure) != null)
                    && nmaListSelModelNotEmpty
            );
            computeTrajectoryJButton.setEnabled((Lookup.getDefault().lookup(NMAController.class
            ).getActiveCombinationByStruct(selectedStructure) != null
                    || Lookup.getDefault().lookup(NMAController.class
                    ).getActiveModeByStruct(selectedStructure) != null)
                    && nmaListSelModelNotEmpty
                    && nmaController.getActiveChainListByStruct(selectedStructure) != null && !nmaController.getActiveChainListByStruct(selectedStructure).isEmpty()
            );
            trajToAllTunnelsCheckBox.setEnabled((Lookup.getDefault().lookup(NMAController.class
            ).getActiveCombinationByStruct(selectedStructure) != null
                    || Lookup.getDefault().lookup(NMAController.class
                    ).getActiveModeByStruct(selectedStructure) != null)
                    && nmaListSelModelNotEmpty
                    && nmaController.getActiveTunnelByStruct(selectedStructure) != null);
            isTrajMinimized.setEnabled((Lookup.getDefault().lookup(NMAController.class
            ).getActiveCombinationByStruct(selectedStructure) != null
                    || Lookup.getDefault().lookup(NMAController.class
                    ).getActiveModeByStruct(selectedStructure) != null)
                    && nmaListSelModelNotEmpty
            );
            isTrajMinimized.setEnabled(false);
            chainList.setEnabled(nmaResult != null && nmaResult.isPresent());
            amplitude.setEnabled((Lookup.getDefault().lookup(NMAController.class).getActiveCombinationByStruct(selectedStructure) != null
                    || Lookup.getDefault().lookup(NMAController.class).getActiveModeByStruct(selectedStructure) != null)
                    && nmaListSelModelNotEmpty
            );
            jButton1.setEnabled(Lookup.getDefault().lookup(NMAController.class
            ).getActiveTunnelByStruct(selectedStructure) != null);
        }
    }

    private void setModeSelectionGUIEnabled(boolean enabled) {
        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(getSelectedStructure());

        if (testListSel != null && allAvailableModeList != null && nmaListSel != null && addModeButton != null && removeModeButton != null) {
            allAvailableModeList.setEnabled(nmaResult.isPresent());
            withTestListSelListenerDisabled(() -> {
                testListSel.setEnabled(nmaResult.isPresent());
            });
            withNmaListSelListenerDisabled(() -> {
                nmaListSel.setEnabled(nmaResult.isPresent());
            });
            addModeButton.setEnabled(nmaResult.isPresent());
            removeModeButton.setEnabled(nmaResult.isPresent());

            modeRangeSlider.setEnabled(nmaResult.isPresent());

            modeRangeLowerSpinner.setEnabled(nmaResult.isPresent());
            modeRangeUpperSpinner.setEnabled(nmaResult.isPresent());
        }
    }

    public ModeTrajectory testModeTrajectory() {
        HashSet<Structure> multipleStructures = getSelectedStructuresFromFirst();
        Structure selectedStructure = null;

        // Handle no selection case
        if ((multipleStructures == null || multipleStructures.isEmpty())
                && getSelectedStructure() == null) {
            return null;
        }

        // Multiple structure selection case
        if (multipleStructures != null && !multipleStructures.isEmpty()) {
            selectedStructure = multipleStructures.iterator().next();
        } // Single structure selection case 
        else {
            selectedStructure = getSelectedStructure();
        }

        this.modeTrajectoryTest = new ModeTrajectory.Builder(selectedStructure, nmaController.getActiveTunnelByStruct(selectedStructure))
                .chains(nmaController.getActiveChainListByStruct(selectedStructure))
                .amplitude(this.getAmplitudeSliderValue())
                .build();

        if (this.nmaController.getActiveModeTrajectoryStructSetMap().get(selectedStructure) != null) {
            // BE CARFEUL here the ModeTrajectory equals does not contain any ModeTrajId
            List<Integer> modeTrajInternalIds = this.nmaController.getActiveModeTrajectoryStructSetMap().get(selectedStructure)
                    .stream().map(ModeTrajectory::getInternalId).collect(Collectors.toList());
            if (!modeTrajInternalIds.contains(modeTrajectoryTest.getInternalId())) {
                // TODO filtering out trajectories with empty AtomMapById
                this.nmaController.addActiveModeTrajectorySet(selectedStructure, modeTrajectoryTest);
                return modeTrajectoryTest;
            } else {
                return modeTrajectoryTest;
            }
        } else if (!modeTrajectoryTest.getChains().isEmpty()) {
            this.nmaController.addActiveModeTrajectorySet(selectedStructure, modeTrajectoryTest);
            return modeTrajectoryTest;
        }
        return null;
    }

    public JRadioButton getIsMassWeightedRadioButton() {
        return isMassWeightedRadioButton;
    }

    public JRadioButton getIsNmVecNormalizedRadioButton() {
        return isNmVecNormalizedRadioButton;
    }

    public JRadioButton getIsRawModesRadioButton() {
        return isRawModesRadioButton;
    }

    public JRadioButton getIsWholeSetRadioButton() {
        return isWholeSetRadioButton;
    }

    public JList<String> getChainList() {
        return chainList;
    }

    public JRadioButton getIsOnlyCalphasRadioButton() {
        return isOnlyCalphasRadioButton;
    }

    public JPanel getNmaComputationPanel() {
        return nmaComputationPanel;
    }

    public JList<NMA> getTestListSel() {
        return testListSel;
    }

    @Override
    public void structureAdded(StructureEvent e) {

    }

    @Override
    public void structureRemoved(StructureEvent e) {
        refreshComboBoxes(null, true);
    }

    @Override
    public void structureChanged(StructureEvent e) {
        Structure structure = getSelectedStructure();
        if (structure == null) {
            setWindowTitle(null);
        } else {
            setWindowTitle(structure.getName());
        }
        SwingUtilities.invokeLater(() -> this.refresh(true));
        SwingUtilities.invokeLater(() -> {
            refreshComboBoxes(e.getStructure(), false);
        });
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        if (!isOpened() || structures == null || structures.isEmpty()) {
            refreshComboBoxes(null, true);
            return;
        }

        if (nmaController.getDataset(NMADataType.NMA) != null) {
            nmaController.getDataset(NMADataType.NMA).repaintJFreeChart();
        }

        SwingUtilities.invokeLater(() -> {
            // Existing logic for single structure case
            Structure addingStructure = null;
            if (structureController.getActiveStructureCount() > 1) {
                nmaController.setWereMultipleActiveStructure(true);
            } else if (structures.size() == 1) {
                addingStructure = structures.get(0);
                nmaController.setWereMultipleActiveStructure(false);
            }

            if (addingStructure == null && nmaController.getSelectedStructure() == null) {
                refreshComboBoxes(null, true);
                return;
            }

            // Handle multiple structure selection
            HashSet<Structure> multipleStructures = getSelectedStructuresFromFirst();

            if (multipleStructures != null && multipleStructures.size() > 1) {
                // Multiple structures are now selected - refresh with null to trigger multi-structure path
                refreshComboBoxes(null, true);

                // Clear chain selection cache to force rebuild
                clearChainCache();
            } else if (addingStructure != null) {
                // Handle the rest of the existing code for single structure
                if (nmaController.getActiveCombinationByStruct(addingStructure) != null) {
                    callDiscontinuousCombinationMessage(nmaController.getActiveCombinationByStruct(addingStructure));
                }

                setMaxModeValueToSliderAndLabel(addingStructure);

                // Existing slider logic
                int defaultLower = modeRangeSlider.getMinimum();
                int defaultUpper = 33;

                Integer memoLower = nmaController.getInitialLowerSliderValueMapByStruct().get(addingStructure);
                Integer memoUpper = nmaController.getInitialUpperSliderValueMapByStruct().get(addingStructure);
                if (memoLower != null && memoUpper != null) {
                    defaultLower = memoLower;
                    defaultUpper = memoUpper;
                } else {
                    nmaController.getInitialLowerSliderValueMapByStruct().put(addingStructure, defaultLower);
                    nmaController.getInitialUpperSliderValueMapByStruct().put(addingStructure, defaultUpper);
                }

                if (nmaController.isComparativeModeFlucts) {
                    defaultLower = modeRangeSlider.getLowerValue();
                    defaultUpper = modeRangeSlider.getUpperValue();
                }

                setNmaListSelWholeRangeAsync(addingStructure, defaultLower, defaultUpper);
                updateTestListSelForStructureChange(addingStructure);

                // Rest of existing logic...
                if (!chainListModel.isEmpty()) {
                    if (!enabledFlagsChainByStruct.isEmpty() && enabledFlagsChainByStruct.containsKey(addingStructure)) {
                        refreshDefaultSelectionChainList(addingStructure, false);
                    } else {
                        GUIState updatedState = nmaController.getGuiStateByStruct(addingStructure)
                                .withSelectedChainIndices(Collections.singletonList(0));
                        nmaController.setGuiStateByStruct(updatedState, addingStructure);

                        chainList.setSelectedIndex(0);
                    }
                }

                // Update toggle state whenever structures change
                updateCorrrelationToggleButtonState(getSelectedStructuresFromFirst());
                refresh(false);
            }
        });

        revalidate();
        repaint();
    }

    /*    public void updateCorrelationStrategyButtonState() {
    HashSet<Structure> selectedStructures = getSelectedStructuresFromFirst();
    if (selectedStructures == null || selectedStructures.isEmpty()) {
    jToggleCorrButton1.setSelected(false);
    return;
    }
    
    // Filter to structures that actually *have* correlation data
    Set<Structure> computedStructures = selectedStructures.stream()
    .filter(this::hasCorrelationData)
    .collect(Collectors.toSet());
    
    if (computedStructures.isEmpty()) {
    // None has correlation data, so toggle is off
    jToggleCorrButton1.setSelected(false);
    } else {
    // If ANY has correlation turned on, we show the toggle as selected
    boolean anyOn = computedStructures.stream()
    .anyMatch(s -> nmaController.getCorrelationStickBooleanStructMap()
    .getOrDefault(s, false));
    jToggleCorrButton1.setSelected(anyOn);
    }
    }*/
    private void structureSelected(Structure structure) {
        // backup CAVER 3 starting site parameters
        // force site loading since controllers state may change during the load
        // synchronize with global CAVER 3 parameters
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        if (structures == null || structures.isEmpty() || isMultipleActiveStructuresUnSelected()) {
            refreshComboBoxes(null, true);
            return;
        }

        java.awt.EventQueue.invokeLater(() -> {
            setGUIEnabled(false, true, false);
            refresh(false);

            discontinuousFeedbackLabel.setVisible(false);

            // Check for multiple structures still selected
            HashSet<Structure> remainingStructures = getSelectedStructuresFromFirst();

            if (remainingStructures != null && remainingStructures.size() > 1) {
                // Still have multiple structures - refresh chain list
                refreshComboBoxes(null, true);
            } else if (remainingStructures != null && remainingStructures.size() == 1) {
                // Transitioned from multiple to single structure
                Structure singleStructure = remainingStructures.iterator().next();
                refreshComboBoxes(singleStructure, true);
            } else if (!nmaController.isComparativeModeFlucts) {
                // No structures left, not in comparative mode
                refreshComboBoxes(null, true);
            }

            // Update toggle state whenever structures change
            updateCorrrelationToggleButtonState(getSelectedStructuresFromFirst());
        });
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {

    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {

    }

    @Override
    public void nmaResultAdded(NMAEvent e) {
        // 0. Verify structure and workspace source
        if (!isOpened()) {
            return;
        }

        Structure eventStructure = e.getStructure();
        if (eventStructure == null) {
            refreshComboBoxes(null, true);
            return;
        }

        boolean isFromWorkspace = nmaController.isGlobalLoadingFromWorkspace();

        // Resolve structure
        AtomicReference<Structure> structure = new AtomicReference<>();
        Structure selectedStructure = getSelectedStructure();
        Set<Structure> listSelectedStructure = getSelectedStructuresFromFirst();
        if (selectedStructure != null && eventStructure.equals(selectedStructure)) {
            structure.set(selectedStructure);
        } else if (listSelectedStructure != null && !listSelectedStructure.isEmpty()) {
            structure.set(listSelectedStructure.iterator().next());
        }

        SwingUtilities.invokeLater(() -> {
            // 1. Handle active mode(s) content and reordering based on is from workspace
            if (structure.get() != null) {
                if (!isFromWorkspace && !nmaController.isFromCache(structure.get())) {
                    // Only execute this block when NOT loading from workspace

                    // Original logic for matching structures when not loading from workspace
                    setMaxModeValueToSliderAndLabel(structure.get());
                    nmaController.removeModeInActiveModeStructMap(structure.get(), true);
                    setNmaListSelWholeRangeAsync(structure.get(), getModeRangeSliderValueLower(), getModeRangeSliderValueUpper());

                    // Update testLisstSel equivalent
                    // Refresh content
                    reorderAndRefreshTestListSelContent(structure.get());

                    // Update selection based on current slider values
                    updateTestListSel(structure.get(), true);
                } else if (nmaController.isFromCache(structure.get())) {  // ← NEW
                    // Cache hit - preserve memoization, just refresh UI
                    log.info("Cache hit - preserving memoized state for: " + structure.get().getName());
                    reorderAndRefreshTestListSelContent(structure.get());
                    updateTestListSel(structure.get(), true);

                } else {
                    // is from Workspace
                    reorderAndRefreshAllAvailableModeListContent(structure.get());
                    reorderAndRefreshTestListSelContent(structure.get());
                }

                // Chain list logic
                if (!chainListModel.isEmpty()) {
                    if (!enabledFlagsChainByStruct.isEmpty() && enabledFlagsChainByStruct.containsKey(structure.get())) {
                        refreshDefaultSelectionChainList(structure.get(), false);
                    } else if (!isFromWorkspace) {
                        // Update the state only when not loading from workspace
                        GUIState updatedState = nmaController.getGuiStateByStruct(structure.get())
                                .withSelectedChainIndices(Collections.singletonList(0));
                        nmaController.setGuiStateByStruct(updatedState, structure.get());
                        chainList.setSelectedIndex(0);
                    }
                }
            }

            //updateCorrelationStrategyButtonState();
            refreshGUI(true);
            repaint();
        });
    }

    @Override
    public void nmaResultRemoved(NMAEvent e) {
        SwingUtilities.invokeLater(() -> {
            this.refresh(false);
            HashMap<Structure, Set<Integer>> nmaListSelIndexMapByStruct = nmaController.getNmaListSelIndexMapByStructObject();
            synchronized (nmaListSelIndexMapByStruct) {
                nmaListSelIndexMapByStruct.keySet().removeIf(k -> k.equals(nmaController.getSelectedStructure()));
            }
        });
        SwingUtilities.invokeLater(() -> {
            refreshComboBoxes(e.getStructure(), true);
        });
    }

    @Override
    public void nmaRemoved(NMAEvent e) {
        SwingUtilities.invokeLater(() -> {
            refreshComboBoxes(e.getStructure(), true);
        });
    }

    @Override
    public void activeNMAsChanged(NMAEvent e) {
        SwingUtilities.invokeLater(() -> { //Ensure EDT
            Structure structure = e.getStructure();
            if (structure == null) {
                return;
            }

            setMaxModeValueToSliderAndLabel(structure);

            // Check if the active mode is already in nmaListSelModel
            NMA activeMode = nmaController.getActiveModeByStruct(structure);
            if (activeMode != null && !nmaListSelModel.contains(activeMode)) {
                ADDModesToNmaListSelByStruct(structure,
                        new ArrayList<>(Collections.singleton(activeMode)), true, true);
            }

            updateNmaListSel(structure, true);
            updateTestListSel(structure, false);

            // Finally, synchronize the slider with the active mode.
            syncSliderFromActiveSelection(structure);

            // ========== CRITICAL FIX: Update button enabled/disabled states ==========
            setModeVisualizationGUIEnabled(true);

            // Then update the vector field rendering state
            jToggleVectorsAction(structure, nmaController.getVectorFieldBooleanStructMap().getOrDefault(structure, false));

            discontinuousFeedbackLabel.setVisible(false);
        });
    }

    @Override
    public void activeNMASetsChanged() {
        SwingUtilities.invokeLater(() -> this.refresh(false));
        SwingUtilities.invokeLater(() -> {
            refreshComboBoxes(nmaController.getSelectedStructure(), true);
        });
    }

    @Override
    public void refreshNMAResultEvent(NMAEvent e) {
    }

    @Override
    public void activeNMACombinationsChanged(NMACombinationEvent e) {
        if (isHandlingCombinationChange) {
            return;
        }
        isHandlingCombinationChange = true;

        SwingUtilities.invokeLater(() -> {
            try {
                Structure struct = e.getStructure();
                NMACombination combination = e.getNMACombination();
                if (struct == null) {
                    return;
                }

                if (combination == null) {
                    // Clear selection if no active combination
                    withTestListSelListenerDisabled(() -> testListSel.clearSelection());

                    // In comparative mode, clear for all structures
                    if (nmaController.isComparativeModeFlucts()) {
                        nmaController.propagateNullCombinationInComparativeMode(true);
                    }
                    return;
                }

                // Instead of an identity check, compare by content.
                NMACombination currentlyActive = nmaController.getActiveCombinationByStruct(struct);
                if (currentlyActive == null
                        || !currentlyActive.getNmaSet().equals(combination.getNmaSet())) {
                    // The event is stale; do not re-apply an old combination.
                    return;
                }

                // Handle normal (single structure) case
                nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
                    updateNMAListSelContent(struct, combination, e.isIsFromWorkspace());
                    updateNmaListSel(struct, false);
                    updateTestListSel(struct, false);

                    callDiscontinuousCombinationMessage(combination);

                    refreshGUI(struct);
                });

                // ========== NEW: Update button states when combination changes ==========
                setModeVisualizationGUIEnabled(true);

                // If a combination is now active, ensure vectors are disabled
                if (combination != null) {
                    jToggleVectorsAction(struct, false);
                }

                // Synchronize slider from active combination.
                syncSliderFromActiveSelection(struct);

                // Additional handling for comparative mode - done by the controller
                if (nmaController.isComparativeModeFlucts()) {
                    // The minimum and upper value will be calculated inside the method
                    nmaController.propagateModePatternsInComparativeMode(
                            struct, // Source structure
                            combination, // Source combination
                            null, // No source mode
                            0, 0, // Let the controller calculate slider values
                            false // Don't update the source structure's UI again
                    );

                    // NEW: Ensure testListSel is updated for all structures after propagation
                    /*SwingUtilities.invokeLater(() -> {
                    List<Structure> allStructures = structureController.getStructures();
                    for (Structure s : allStructures) {
                    if (nmaController.hasFluctuationData(s)) {
                    updateTestListSel(s, false);
                    }
                    }
                    });*/
                }
            } finally {
                isHandlingCombinationChange = false;
            }
        });
    }

    /**
     * For NMATopComponent: Add method to handle refreshing after propagation
     */
    public void refreshAfterComparativePropagation() {
        Structure currentStructure = getSelectedStructure();
        if (currentStructure != null) {
            updateNmaListSel(currentStructure, true);
            updateTestListSel(currentStructure, true);
            refreshGUI(currentStructure);
        }
    }

    /**
     * For NMATopComponent: Add method to sync slider from controller
     */
    public void syncComparativeSliderFromController(Structure structure, int lowerValue, int upperValue) {
        isUpdatingFromSlider = true;
        isUpdatingFromOtherComponent = true;
        try {
            modeRangeSlider.setLowerValue(lowerValue);
            modeRangeSlider.setUpperValue(upperValue);
            modeRangeLowerSpinner.setValue(lowerValue);
            modeRangeUpperSpinner.setValue(upperValue);
        } finally {
            isUpdatingFromSlider = false;
            isUpdatingFromOtherComponent = false;
        }
    }

    private void withLowerSpinnerListenerDisabled(Runnable action) {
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

    private void withUpperSpinnerListenerDisabled(Runnable action) {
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

    private void setMaxModeValueToSliderAndLabel(Structure structure) {
        // Initialize the maximum value from the NMA result.
        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
        if (nmaResult.isPresent()) {
            int size = nmaResult.get().getNMAs().getNMAList().size();
            initTextLabel(maxModeSlider1, String.format("%d", size));
            modeRangeSlider.setMaximum(size);
            maxModeValueByStruct.put(structure, size);
        } else {
            initTextLabel(maxModeSlider1, "max");
            return;
        }

        int maxValue = maxModeValueByStruct.get(structure);
        int minValue = modeRangeSlider.getMinimum(); // assuming fixed minimum

        SpinnerNumberModel lowerSpinnerModel = (SpinnerNumberModel) modeRangeLowerSpinner.getModel();
        SpinnerNumberModel upperSpinnerModel = (SpinnerNumberModel) modeRangeUpperSpinner.getModel();

        withLowerSpinnerListenerDisabled(() -> {
            lowerSpinnerModel.setMinimum(minValue);
            lowerSpinnerModel.setMaximum(maxValue);
        });
        withUpperSpinnerListenerDisabled(() -> {
            upperSpinnerModel.setMinimum(minValue);
            upperSpinnerModel.setMaximum(maxValue);
        });

        // Determine new lower and upper values.
        int lowerValue = (Integer) modeRangeLowerSpinner.getValue();
        int upperValue = (Integer) modeRangeUpperSpinner.getValue();

        // If the structure already has memoized slider bounds, use them.
        Integer memoLower = nmaController.getInitialLowerSliderValueMapByStruct().get(structure);
        Integer memoUpper = nmaController.getInitialUpperSliderValueMapByStruct().get(structure);
        if (memoLower != null && memoUpper != null) {
            lowerValue = memoLower;
            upperValue = memoUpper;
        } else {
            boolean valuesAdjusted = false;
            if (lowerValue < minValue) {
                lowerValue = minValue;
                modeRangeLowerSpinner.setValue(lowerValue);
                valuesAdjusted = true;
            } else if (lowerValue > maxValue) {
                lowerValue = maxValue;
                modeRangeLowerSpinner.setValue(lowerValue);
                valuesAdjusted = true;
            }
            if (upperValue < minValue) {
                upperValue = minValue;
                modeRangeUpperSpinner.setValue(upperValue);
                valuesAdjusted = true;
            } else if (upperValue > maxValue) {
                upperValue = maxValue;
                modeRangeUpperSpinner.setValue(upperValue);
                valuesAdjusted = true;
            }
            if (valuesAdjusted) {
                isUpdatingFromSlider = true;
                isUpdatingFromSpinner = true;
                modeRangeSlider.setLowerValue(lowerValue);
                modeRangeSlider.setUpperValue(upperValue);
                isUpdatingFromSlider = false;
                isUpdatingFromSpinner = false;
            }
        }

        // Update memoization with the chosen values.
        nmaController.getInitialLowerSliderValueMapByStruct().put(structure, lowerValue);
        nmaController.getInitialUpperSliderValueMapByStruct().put(structure, upperValue);
    }

    /**
     * All calls are wrapped in waitForState().thenRun()
     */
    private List<NMA> getTempListNMAFromNmaListSelModel() {
        List<NMA> tempNMAList = Arrays.asList(((DefaultListModel<NMA>) nmaListSelModel).toArray())
                .stream()
                .filter(NMA.class::isInstance)
                .map(NMA.class::cast)
                .collect(Collectors.toList());
        return tempNMAList;
    }

    /**
     * Synchronizes the main slider and its spinners based on the currently
     * active selection for the given structure. This method uses the active
     * nmaCombination (or active mode if no combination exists) as the single
     * source of truth.
     */
    private void syncSliderFromActiveSelection(Structure struct) {
        if (struct == null) {
            return;
        }

        int newLower, newUpper;
        NMA activeMode = nmaController.getActiveModeByStruct(struct);
        NMACombination activeComb = nmaController.getActiveCombinationByStruct(struct);

        if (activeComb != null && !activeComb.getNmaSet().isEmpty()) {
            // Compute the span from the combination.
            List<NMA> modes = new ArrayList<>(activeComb.getNmaSet());
            // Sort modes by their mode number
            modes.sort(Comparator.comparingInt(NMA::getNumber));
            // Assume mode.getNumber() is 0-based; if you want 1-based, add one as needed.
            newLower = modes.get(0).getNumber() + 1;
            newUpper = modes.get(modes.size() - 1).getNumber() + 1;
        } else if (activeMode != null) {
            // Single active mode: both lower and upper equal that mode number.
            newLower = newUpper = activeMode.getNumber() + 1;
        } else {
            // No active selection; fall back on the current slider values.
            newLower = modeRangeSlider.getLowerValue();
            newUpper = modeRangeSlider.getUpperValue();
        }

        // If the slider already reflects these bounds, do nothing.
        if (newLower == modeRangeSlider.getLowerValue() && newUpper == modeRangeSlider.getUpperValue()) {
            return;
        }

        // Update slider and spinners (disable listeners to avoid events)
        isUpdatingFromSlider = true;
        isUpdatingFromSpinner = true;
        try {
            modeRangeSlider.setLowerValue(newLower);
            modeRangeSlider.setUpperValue(newUpper);
            modeRangeLowerSpinner.setValue(newLower);
            modeRangeUpperSpinner.setValue(newUpper);
        } finally {
            isUpdatingFromSpinner = false;
            isUpdatingFromSlider = false;
        }

        // Update controller state.
        nmaController.updateSliderRange(struct, newLower, newUpper);
        nmaController.syncFluctuationTopComponent(newLower, newUpper);

        // Also update our memoization maps.
        nmaController.getInitialLowerSliderValueMapByStruct().put(struct, newLower);
        nmaController.getInitialUpperSliderValueMapByStruct().put(struct, newUpper);
    }

    /**
     * The state has to be signal as changing BEFORE this method The state has
     * to be signal as stable AFTER this method
     *
     * @param struct
     */
    public void reorderNmaListSelFromModel(Structure struct) {
        nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
            List<NMA> reorderedList = getTempListNMAFromNmaListSelModel().stream()
                    .filter(p -> p.getStructure().equals(struct))
                    .collect(Collectors.toList());

            final List<NMA> reorderedModeContentList = nmaController.reorderListNmaContent(new ArrayList<>(new LinkedHashSet<>(reorderedList)));

            // Signal that the state is about to change
            nmaController.getAsyncStateHandler().signalStateChange();
            withNmaListSelListenerDisabled(() -> {
                nmaListSelModel.clear();

                // GUIState will be updated in setActiveNamListSel
                ADDModesToNmaListSelByStruct(struct, reorderedModeContentList, true, false);
            });

            // TODO Notify emptying the selections after clear/reorder?
            /*GUIState guiState = nmaController.getGuiStateByStruct(struct);
            if (guiState != null) {
            GUIState updatedStateNmaListSelIndices = guiState.withSelectedNmaListSelIndices(new HashSet<>());
            nmaController.setGuiStateByStruct(updatedStateNmaListSelIndices, struct);
            }*/
            // Signal that the state is stable
            nmaController.getAsyncStateHandler().signalStateStable();
        });
    }

    public List<NMA> reorderAndRefreshAllAvailableModeListContent(Structure structure) {
        if (structure == null || structure != nmaController.getSelectedStructure()) {
            return null; // Abort if it doesn't match the expected structure
        }

        List<NMA> tempNMAList = nmaController.getAllModesForAllAvailableModeList(structure);

        tempNMAList.sort(Comparator.comparing(NMA::getInternalId));

        allAvailableModeListModel.removeAllElements();
        for (NMA mode : tempNMAList) {
            if (!allAvailableModeListModel.contains(mode)) {
                allAvailableModeListModel.addElement(mode);
            }
        }

        return tempNMAList;
    }

    private void reorderAndRefreshADDNmaListSelContentFromArgs(Structure structure, List<NMA> tempNmaListSel,
            Boolean isPreviousNmaListSelContentSaved) {
        // 1. Filter working group by structure
        // Enforce the NMA to belong to the passed structure
        List<NMA> nmaListSelListForStruct = tempNmaListSel.stream().filter(p -> p.getStructure().equals(structure)).collect(Collectors.toList());

        if (structure != null) {
            reorderActiveNmaListSelMapByStructByNumber(structure, nmaListSelListForStruct, isPreviousNmaListSelContentSaved);

            refreshADDModesToNmaListSelForStruct(structure, new LinkedHashSet<>(nmaListSelListForStruct), false, true);
        }
    }

    /**
     * allAvailableModeList reorder
     *
     * @param struct
     * @param allAvailableModeListForStruct
     */
    public void reorderAllAvailableModeListByInternalId(Structure struct, List<NMA> allAvailableModeListForStruct, Boolean isGUIStateUpdated) {
        synchronized (allAvailableModeListForStruct) {
            nmaController.getAsyncStateHandler().signalStateChange();  // Signal that a state is about to change

            allAvailableModeListForStruct.sort(Comparator.comparing(NMA::getInternalId));

            if (isGUIStateUpdated) {
                // Update the state
                GUIState guiState = nmaController.getGuiStateByStruct(struct);
                if (guiState != null) {
                    GUIState updatedState = guiState.withAllAvailableModeList(allAvailableModeListForStruct);
                    nmaController.setGuiStateByStruct(updatedState, struct);
                }
            }

            nmaController.getAsyncStateHandler().signalStateStable(); // Signal that a state is stable
        }
    }

    /**
     * testListSel reorder
     *
     * @param struct
     * @param testListSelForStruct
     */
    public void reorderTestListSelByInternalId(Structure struct, List<NMA> testListSelForStruct, Boolean isGUIStateUpdated) {
        synchronized (testListSelForStruct) {
            nmaController.getAsyncStateHandler().signalStateChange();  // Signal that a state is about to change

            testListSelForStruct.sort(Comparator.comparing(NMA::getInternalId));

            if (isGUIStateUpdated) {
                // Update the state
                GUIState guiState = nmaController.getGuiStateByStruct(struct);
                if (guiState != null) {
                    GUIState updatedState = guiState.withTestListSelContent(testListSelForStruct);
                    nmaController.setGuiStateByStruct(updatedState, struct);
                }
            }

            nmaController.getAsyncStateHandler().signalStateStable(); // Signal that a state is stable
        }
    }

    public void reorderActiveNmaListSelMapByStructByNumber(Structure struct, List<NMA> nmaListSelForStruct,
            Boolean isPreviousNmaListSelContentSaved) {
        synchronized (nmaListSelForStruct) {

            final List<NMA> reorderedModeContentList = nmaController.reorderListNmaContent(new ArrayList<>(new LinkedHashSet<>(nmaListSelForStruct)));

            List<NMA> previousNmaListSelContent = nmaController.getActiveNmaListSelMapByStruct(struct);
            if (isPreviousNmaListSelContentSaved && previousNmaListSelContent != null && !previousNmaListSelContent.isEmpty()) {
                nmaController.setPreviousActiveNmaListSelContentSetStructMap(struct, new HashSet<>(previousNmaListSelContent));
            }

            nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
                nmaController.setActiveNmaListSelMapByStruct(struct, reorderedModeContentList, true);
            });
        }
    }

    public void SETSelectedIndicesTestListSel(Integer[] indices) {
        TreeSet<Integer> targetIndicesSet = new TreeSet<>(Arrays.asList(indices));

        nmaController.getAsyncStateHandler().signalStateChange(); // Singal that the state is about to change
        // Get the current selection and convert it to a reordered set
        TreeSet<Integer> currentIndicesSet = new TreeSet<>();
        for (int i : testListSel.getSelectedIndices()) {
            currentIndicesSet.add(i);
        }

        // Only call setSelectedIndices if the sets are not equal
        if (!targetIndicesSet.equals(currentIndicesSet)) {
            int[] selectedInd = targetIndicesSet.stream().mapToInt(Integer::intValue).toArray();
            withNmaListSelListenerDisabled(() -> {
                testListSel.setSelectedIndices(selectedInd);
            });
        }
        nmaController.getAsyncStateHandler().signalStateStable(); // Signal that the state is stable
    }

    /**
     * Main Selection method as a single point of entry for nmaListSel
     * selection. By default *withListenerDisabled
     *
     *
     * @param indices
     */
    public void SETSelectedIndicesNmaListSel(Integer[] indices) {
        TreeSet<Integer> targetIndicesSet = new TreeSet<>(Arrays.asList(indices));

        nmaController.getAsyncStateHandler().signalStateChange(); // Singal that the state is about to change
        // Get the current selection and convert it to a reordered set
        TreeSet<Integer> currentIndicesSet = new TreeSet<>();
        for (int i : nmaListSel.getSelectedIndices()) {
            currentIndicesSet.add(i);
        }

        // Only call setSelectedIndices if the sets are not equal
        if (!targetIndicesSet.equals(currentIndicesSet)) {
            int[] selectedInd = targetIndicesSet.stream().mapToInt(Integer::intValue).toArray();
            withNmaListSelListenerDisabled(() -> {
                nmaListSel.setSelectedIndices(selectedInd);
            });
        }
        nmaController.getAsyncStateHandler().signalStateStable(); // Signal that the state is stable
    }

    private void withNmaListSelListenerDisabled(Runnable action) {
        ListSelectionModel model = nmaListSel.getSelectionModel();
        try {
            model.removeListSelectionListener(mySelectionListener);
            isUpdatingList = true;
            action.run(); // Execute the passed-in block of code
        } finally {
            isUpdatingList = false;
            model.addListSelectionListener(mySelectionListener);
        }
    }

    /**
     * Enhanced guard to ensure testListSel listener is truly disabled during
     * updates. Adds recursion protection and logging.
     */
    public void withTestListSelListenerDisabled(Runnable action) {
        if (isUpdatingTestList) {
            // Already updating, just run the action
            log.debug("withTestListSelListenerDisabled called recursively - running action directly");
            action.run();
            return;
        }

        boolean hadListener = false;
        try {
            isUpdatingTestList = true;

            // Remove listener if present
            if (testListSelSelectionListener != null) {
                testListSel.removeListSelectionListener(testListSelSelectionListener);
                hadListener = true;
                log.trace("Removed testListSel listener for update");
            }

            // Run the action
            action.run();

        } finally {
            // Always restore listener if we removed it
            if (hadListener && testListSelSelectionListener != null) {
                testListSel.addListSelectionListener(testListSelSelectionListener);
                log.trace("Restored testListSel listener after update");
            }

            isUpdatingTestList = false;
        }
    }

    public void ADDModesToNmaListSelByStruct(Structure structure, List<NMA> modesToAdd, boolean isGUIStateChanged, boolean isEventDisabled) {
        // Only add modes for the correct structure.
        if (isEventDisabled) {
            withNmaListSelListenerDisabled(() -> {
                modesToAdd.stream()
                        .filter(mode -> mode.getStructure().equals(structure))
                        .filter(mode -> !nmaListSelModel.contains(mode))
                        .forEach(nmaListSelModel::addElement);
            });
        } else {
            modesToAdd.stream()
                    .filter(mode -> mode.getStructure().equals(structure))
                    .filter(mode -> !nmaListSelModel.contains(mode))
                    .forEach(nmaListSelModel::addElement);
        }

        if (isGUIStateChanged
                && !modesToAdd.equals(nmaController.getGuiStateByStruct(structure).getNmaListSel())) {
            List<NMA> nmaListSelContent = Collections.list(nmaListSelModel.elements());
            nmaController.setActiveNmaListSelMapByStruct(structure, nmaListSelContent, true); //Keep for now for compatibility
        }
    }

    /**
     * nmaListSel remove
     */
    public void removeAllModesFromNmaListSel() {
        nmaListSelModel.removeAllElements();
    }

    /**
     * allAvailableModeList remove
     */
    public void removeAllModesFromAllAvailableModeList() {
        allAvailableModeListModel.removeAllElements();
    }

    /**
     * Equivalent method but for allAvailableModeList NOT nmaListSel
     *
     * @param struct
     */
    public void removeAllElementsFromAllAvailableModeListForStruct(Structure struct, Boolean isGUIStateUpdated) {
        nmaController.getAsyncStateHandler().signalStateChange();  // Signal that a state change is about to happen

        removeAllModesFromAllAvailableModeList();

        if (isGUIStateUpdated) {
            // Update the state
            GUIState guiState = nmaController.getGuiStateByStruct(struct);
            if (guiState != null) {
                GUIState updatedStateAllAvailableModeList = guiState.withAllAvailableModeList(new ArrayList<>());
                nmaController.setGuiStateByStruct(updatedStateAllAvailableModeList, struct);
            }
        }

        nmaController.getAsyncStateHandler().signalStateStable();  // Signal that a state is stable
    }

    /**
     * testListSel remove
     */
    public void removeAllModesFromTestListSel() {
        testListSelModel.removeAllElements();
    }

    /**
     * Equivalent method but for testListSel NOT nmaListSel
     *
     * @param struct
     */
    private void removeAllElementsFromTestListSelForStruct(Structure struct, Boolean isGUIStateUpdated) {
        nmaController.getAsyncStateHandler().signalStateChange();  // Signal that a state change is about to happen

        removeAllModesFromTestListSel();

        if (isGUIStateUpdated) {
            // Update the state
            GUIState guiState = nmaController.getGuiStateByStruct(struct);
            if (guiState != null) {
                GUIState updatedStateTestListSel = guiState.withTestListSelContent(new ArrayList<>());
                nmaController.setGuiStateByStruct(updatedStateTestListSel, struct);
            }
        }

        nmaController.getAsyncStateHandler().signalStateStable();  // Signal that a state is stable
    }

    /**
     * The GUI State should be cleared for the nmaListSelIndex map BUT NOT the
     * actual active nmaListSelIndex map with previous data
     *
     * @param struct
     */
    public void removeAllElementsFromNmaListSelByStruct(Structure struct,
            boolean isGUIStateUpdated,
            boolean isPreviousNmaListSelContentSaved,
            boolean isNmaListSelListnerDisabled) {
        nmaController.getAsyncStateHandler().signalStateChange();  // Signal that a state change is about to happen

        if (isNmaListSelListnerDisabled) {
            withNmaListSelListenerDisabled(() -> {
                removeAllModesFromNmaListSel();
            });
        } else {
            removeAllModesFromNmaListSel();
        }

        // Update the state
        if (isGUIStateUpdated) {
            GUIState guiState = nmaController.getGuiStateByStruct(struct);
            if (guiState != null) {
                GUIState updatedStateNmaListSEL = guiState.withNmaListSel(new ArrayList<>());
                nmaController.setGuiStateByStruct(updatedStateNmaListSEL, struct);

                GUIState updatedStateNmaListSelIndices = guiState.withSelectedNmaListSelIndices(new HashSet<>());
                nmaController.setGuiStateByStruct(updatedStateNmaListSelIndices, struct);
            }
        }

        nmaController.getAsyncStateHandler().signalStateStable();  // Signal that a state is stable

        nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
            List<NMA> previousNmaListSelContent = nmaController.getActiveNmaListSelMapByStruct(struct);
            if (isPreviousNmaListSelContentSaved && previousNmaListSelContent != null && !previousNmaListSelContent.isEmpty()) {
                nmaController.setPreviousActiveNmaListSelContentSetStructMap(struct, new HashSet<>(previousNmaListSelContent));
            }
            // TODO check for separation of concerns
            //List<NMA> nmaListSELContent = Collections.list(nmaListSelModel.elements());
            //nmaController.setActiveNmaListSelMapByStruct(struct, nmaListSELContent, isGUIStateUpdated);
        });
    }

    public void removeIndexIntervalFromNmaListSel(int index0, int index1) {
        nmaListSel.removeSelectionInterval(index0, index1);
    }

    public void selectModeInNmaListSelFromDatasetSelectionEvent() {
        Structure struct = nmaController.getSelectedStructure();
        if (struct == null) {
            return;
        }

        // Wait for the future to be completed        
        nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {

            Set<Integer> selectedIndexfromGUINmaListSel = Arrays.stream(nmaListSel.getSelectedIndices()).boxed().collect(Collectors.toSet());
            // Selection of Mode(s) in nmaListSel
            // Active single mode
            if (nmaListSel.getSelectedValuesList().size() == 1) {
                NMA value = (NMA) nmaListSelModel.getElementAt(0);
                if (!nmaController.isActiveByStruct(struct, value)) {
                    // This call has a GUI State update
                    nmaController.setNmaListSelIndexMapByStruct(struct, selectedIndexfromGUINmaListSel);

                    nmaController.setActiveModeByStruct(struct, value, true);
                }
            } else {
                /**
                 * Active modeCombination Replace to modeCombination. And remove
                 * activeModeStruct to only consider modeCombination
                 */
                // This call has a GUI State update
                nmaController.setNmaListSelIndexMapByStruct(struct, selectedIndexfromGUINmaListSel);

                nmaController.replaceOrCreateModeListInActiveCombination(struct, nmaListSel.getSelectedValuesList(), false, true);

                if (nmaController.getActiveModeByStruct(struct) != null) {
                    nmaController.removeModeInActiveModeStructMap(struct, true);
                }
            }
        });
    }

    public void deselectModeInNmaListSelFromEvent() {
        Structure struct = nmaController.getSelectedStructure();

        // Wait for the future to be completed        
        nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
            Set<Integer> selectedIndexfromGUINmaListSel = Arrays.stream(nmaListSel.getSelectedIndices()).boxed().collect(Collectors.toSet());

            if (nmaListSel.getSelectedValuesList().size() == 1) {
                nmaController.removeModeInActiveModeStructMap(struct, true);

                int tempInt = selectedIndexfromGUINmaListSel.iterator().next();
                if (!nmaListSelModel.isEmpty() && tempInt <= nmaListSelModel.size() - 1) {

                    nmaController.getAsyncStateHandler().signalStateChange(); // Signal that the state is about to change
                    removeIndexIntervalFromNmaListSel(tempInt, tempInt);
                    nmaController.getAsyncStateHandler().signalStateStable();// Signal that the state is stable

                    // This call has a GUI State update
                    nmaController.removeAllIndicesFromStructSelectedIndices(struct, selectedIndexfromGUINmaListSel);
                }

                nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
                    List<NMA> nmaListSelContent = Collections.list(nmaListSelModel.elements());
                    nmaController.setActiveNmaListSelMapByStruct(struct, nmaListSelContent, true);
                });
            }
        });
    }

    @Override
    public void activeNMACombinationSetsChanged() {
        //To change body of generated methods, choose Tools | Templates.
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public void onWorkspaceSaveStarted() {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public void onWorkspaceSaveFinished() {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public void onWorkspaceLoadStarted() {
        loading = true;
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the GUI will be refreshed.
     */
    @Override
    public void onWorkspaceLoadFinished() {
        loading = false;

        // Init upper mode range slider value
        setMaxModeValueToSliderAndLabel(nmaController.getSelectedStructure());

        for (Structure structure : structureController.getStructures()) {

            // ============= Slider Nma Range Min/Max 
            // Be careful of already loaded combination / single mode here!
            if (nmaController.getLatestCompletedNMAResultByStructure(structure).isPresent()) {
                int lowerValue = nmaController.getModeRangeSliderValue(structure).getKey();
                int upperValue = nmaController.getModeRangeSliderValue(structure).getValue();
                //final boolean isUniqueSliderSelection = lowerValue == upperValue;

                // Update the state
                nmaController.getAsyncStateHandler().signalStateChange();
                GUIState updatedState = nmaController.getGuiStateByStruct(structure)
                        .withModeRangeSliderValues(lowerValue, upperValue);
                nmaController.setGuiStateByStruct(updatedState, structure);
                nmaController.getAsyncStateHandler().signalStateStable();

                SwingUtilities.invokeLater(() -> {
                    // Simply set the mode range slider values
                    modeRangeSlider.setUpperValue(upperValue);
                    modeRangeSlider.setLowerValue(lowerValue);
                });
            }
            // ============= Display the loaded correlation threshold Neg
            float spinnerValueNeg = nmaController.getCorrelationThresholdNegSetVariable() == 0f ? (float) initNumberSpinner(correlationsSpinnerNeg1, 95.0, 100.0, 95.0)
                    : nmaController.getCorrelationThresholdNegSetVariable();
            float spinnerValuePos = nmaController.getCorrelationThresholdPosSetVariable() == 0f ? (float) initNumberSpinner(correlationsSpinnerPos1, 95.0, 100.0, 95.0)
                    : nmaController.getCorrelationThresholdPosSetVariable();

            setPreciseDoubleValue(correlationsSpinnerNeg1, spinnerValueNeg * 100);
            setPreciseDoubleValue(correlationsSpinnerPos1, spinnerValuePos * 100);

            // ============ CorelationStrategyButton state
            //Boolean currentState = nmaController.getCorrelationStickBooleanStructMap().getOrDefault(structure, false);
            //jToggleCorrButton1.setSelected(currentState);
            // ============ Fluctuation JToggleButton state
            Boolean currentStateFluctuations = nmaController.getFluctuationBooleanStructMap().getOrDefault(structure, false);
            if (currentStateFluctuations) {
                jToggleFluctuationAction();
            }

        }
        SwingUtilities.invokeLater(() -> this.refresh(false));
    }

    @Override
    public void structureRenderingStarted() {
    }

    @Override
    public void structureRenderingFinished() {
    }

    @Override
    public void structureRenderingTypeActivated(StructureRenderingEvent e
    ) {
    }

    @Override
    public void structureRenderingTypeDeactivated(StructureRenderingEvent e
    ) {
    }

    @Override
    public void structureVisibilityChanged(StructureRenderingEvent e
    ) {
    }

    @Override
    public void onDatasetReplaced(IDataType dataType, IDataset<? extends IDataItem_OLD> dataset
    ) {
        SwingUtilities.invokeLater(() -> {
            refreshComboBoxes(nmaController.getSelectedStructure(), true);
        });
    }

    @Override
    public IDataType getDataType() {
        return NMADataType.NMA;
    }

    @Override
    public void tunnelResultAdded(TunnelEvent e
    ) {
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                Structure structure = e.getStructure();
                if (structure == null) {
                    return;
                }

                // Refresh and Initialize GUI components before rate limitng on refreshComboBoxes
                refreshComboBoxes(structure, true);

                refresh(false);

                revalidate();
                repaint();
            }
        });
    }

    @Override
    public void tunnelResultRemoved(TunnelEvent e
    ) {
        SwingUtilities.invokeLater(() -> {
            refreshComboBoxes(e.getStructure(), true);
        });
    }

    @Override
    public void tunnelRemoved(TunnelEvent e
    ) {
        SwingUtilities.invokeLater(() -> {
            refreshComboBoxes(e.getStructure(), false);
        });
    }

    @Override
    public void activeTunnelsChanged(TunnelEvent e
    ) {
        SwingUtilities.invokeLater(() -> {
            // TODO strange bug when unselecting ALL structures in structure panel
            refreshComboBoxes(e.getStructure(), false);
        });
    }

    @Override
    public void activeTunnelSetsChanged() {
        SwingUtilities.invokeLater(() -> {
            refreshComboBoxes(nmaController.getSelectedStructure(), false);
        });
    }

    @Override
    public void refreshTunnelResultEvent(TunnelEvent e
    ) {
        SwingUtilities.invokeLater(() -> {
            refreshComboBoxes(e.getStructure(), false);
        });
    }

    @Override
    public void selectionAdded(GlobalSelection selection
    ) {
        SwingUtilities.invokeLater(() -> {
            refreshComboBoxes(nmaController.getSelectedStructure(), false);
        });
    }

    @Override
    public void selectionRemoved(GlobalSelection selection
    ) {
        SwingUtilities.invokeLater(() -> {
            refreshComboBoxes(nmaController.getSelectedStructure(), false);
        });
    }

    @Override
    public void selectionPropertiesChanged(GlobalSelection selection
    ) {
    }

    @Override
    public void onDatasetModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items,
            boolean removed
    ) {

    }

    @Override
    public void onDatasetItemsVisibilityModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items
    ) {

    }

    @Override
    public void onDatasetItemsSelectionModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items
    ) {
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                // Selection is changed from SNMV
                Structure struct = nmaController.getSelectedStructure();

                // Wait for the future to be completed        
                nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
                    Set<Integer> selectedIndexfromGUINmaListSel = Arrays.stream(nmaListSel.getSelectedIndices()).boxed().collect(Collectors.toSet());
                    Set<Integer> selectedIndexfromMapNmaListSel = nmaController.getNmaListSelIndexSetByStruct(struct);

                    if (selectedIndexfromMapNmaListSel == null || !selectedIndexfromMapNmaListSel.containsAll(selectedIndexfromGUINmaListSel)) {
                        // Selection of Mode(s) in nmaListSel
                        selectModeInNmaListSelFromDatasetSelectionEvent();
                    } else {
                        // Deselect mode (in nmaListSel) on click
                        deselectModeInNmaListSelFromEvent();
                    }
                });
            }
        });
    }

    @Override
    public void activeStructuresRemoved() {
        if (isMultipleActiveStructuresUnSelected()) {
            /**
             * This particular case of un-selecting the multiple selected
             * structures by clicking only on one structure
             */
            refreshComboBoxes(null, true);
            return;
        }
        // Only X structure has been un-selected
        // Handle Correlation stick button satus
        if (getSelectedStructure() == null
                && structureController.getActiveStructureCount() == 0) {
            jToggleFluctuation.setSelected(false);
            //jToggleCorrButton1.setSelected(false);
        }
    }

    public Boolean isMultipleActiveStructuresUnSelected() {
        return getSelectedStructure() != null
                && nmaController.wereMultipleActiveStructure()
                && structureController.getActiveStructureCount() == 1;
    }

    @Override
    public void structureLockStateChanged(StructureRenderingEvent event
    ) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

}
