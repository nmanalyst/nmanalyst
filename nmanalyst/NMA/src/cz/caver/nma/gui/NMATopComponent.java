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
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.SelectionListener;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.NMACombinationEvent;
import cz.caver.nma.NMACombinationListener;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMAEvent;
import cz.caver.nma.NMAListener;
import static cz.caver.nma.gui.OpenModeFileWizardAction.showOpenWizard;
import cz.caver.nma.gui.correlation.CorrelationDataset;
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
import cz.visitlab.gui.molecule.structure.StructureTopComponent;
import cz.visitlab.renderer.events.IStructureRenderingListener;
import cz.visitlab.structure.controller.IStructureActivityListener;
import java.awt.Color;
import java.awt.Component;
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
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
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
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.text.NumberFormatter;
import net.tascalate.concurrent.Promise;
import net.tascalate.concurrent.Promises;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.tuple.Pair;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.util.Exceptions;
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
    private static final Log log = new Log(Functions.class);

    private final ListSelectionListener mySelectionListener;
    private final ListSelectionListener testListSelSelectionListener;

    private volatile boolean ctrlPressed = false; // Thread-safe flag to track CTRL key state
    private volatile boolean isUpdatingList = false;
    private volatile boolean isUpdatingTestList = false;
    private volatile boolean isHandlingCombinationChange = false;
    private volatile HashMap<Structure, Integer> initialLowerSliderValueMapByStruct = new HashMap<>();
    private volatile HashMap<Structure, Integer> initialUpperSliderValueMapByStruct = new HashMap<>();

    private volatile boolean isUpdatingFromOtherComponent = false;

    // Flags to prevent cyclical updates
    private boolean isUpdatingFromSpinner = false;
    private boolean isUpdatingFromSlider = false;
    private boolean wasAdjusting = false;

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
                if (!evt.getValueIsAdjusting() && !isHandlingCombinationChange && !isUpdatingList) {
                    handleNmaListSelValueChanged(nmaController.getSelectedStructure());
                }
            }
        };

        nmaListSel.addListSelectionListener(mySelectionListener);

        testListSelSelectionListener = new ListSelectionListener() {
            @Override
            public void valueChanged(ListSelectionEvent evt) {
                if (!evt.getValueIsAdjusting() && !isHandlingCombinationChange && !isUpdatingTestList) {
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
            withListenerDisabled(() -> {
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
                withListenerDisabled(() -> {
                    SETSelectedIndicesNmaListSel(new Integer[]{index});
                });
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
                withListenerDisabled(() -> {
                    SETSelectedIndicesNmaListSel(ArrayUtils.toObject(indices.stream().mapToInt(Integer::intValue).toArray()));
                });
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

        jScrollPane4 = new javax.swing.JScrollPane();
        nmaComputationPanel = new javax.swing.JPanel();
        nmaGetPanel = new javax.swing.JPanel();
        jPanel5 = new javax.swing.JPanel();
        importButton = new javax.swing.JButton();
        computeModes = new javax.swing.JButton();
        modeWizardButton = new javax.swing.JButton();
        jPanel3 = new javax.swing.JPanel();
        jLabel7 = new javax.swing.JLabel();
        modeRangeSlider = new cz.caver.gui.rangeslider.RangeSlider();
        jLabel8 = new javax.swing.JLabel();
        maxModeSlider1 = new javax.swing.JLabel();
        computedForChainsjLabel = new javax.swing.JLabel();
        jLabel1 = new javax.swing.JLabel();
        modeRangeLowerSpinner = new javax.swing.JSpinner();
        modeRangeUpperSpinner = new javax.swing.JSpinner();
        jLabel3 = new javax.swing.JLabel();
        jScrollPane5 = new javax.swing.JScrollPane();
        chainCompSelList = new javax.swing.JList<>();
        advancedSettingsCheckBox = new javax.swing.JCheckBox();
        nmaTrajectoryPanel = new javax.swing.JPanel();
        jPanel8 = new javax.swing.JPanel();
        computeTrajButton = new javax.swing.JButton();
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
        jScrollPane7 = new javax.swing.JScrollPane();
        testListSel = new javax.swing.JList<>();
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
        chartButton = new javax.swing.JButton();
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

        org.openide.awt.Mnemonics.setLocalizedText(jLabel7, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel7.text")); // NOI18N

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

        computedForChainsjLabel.setBackground(new java.awt.Color(204, 204, 204));
        org.openide.awt.Mnemonics.setLocalizedText(computedForChainsjLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.computedForChainsjLabel.text")); // NOI18N
        computedForChainsjLabel.setToolTipText(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.computedForChainsjLabel.toolTipText")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel1, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel1.text")); // NOI18N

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

        javax.swing.GroupLayout jPanel3Layout = new javax.swing.GroupLayout(jPanel3);
        jPanel3.setLayout(jPanel3Layout);
        jPanel3Layout.setHorizontalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel3Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel3Layout.createSequentialGroup()
                        .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jLabel7)
                            .addGroup(jPanel3Layout.createSequentialGroup()
                                .addGap(23, 23, 23)
                                .addComponent(modeRangeSlider, javax.swing.GroupLayout.PREFERRED_SIZE, 238, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(jPanel3Layout.createSequentialGroup()
                                .addGap(63, 63, 63)
                                .addComponent(modeRangeLowerSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 47, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(70, 70, 70)
                                .addComponent(modeRangeUpperSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 47, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addComponent(jLabel8, javax.swing.GroupLayout.PREFERRED_SIZE, 19, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(maxModeSlider1))
                    .addGroup(jPanel3Layout.createSequentialGroup()
                        .addComponent(jLabel1)
                        .addGap(18, 18, 18)
                        .addComponent(computedForChainsjLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 76, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap(127, Short.MAX_VALUE))
        );
        jPanel3Layout.setVerticalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel3Layout.createSequentialGroup()
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel3Layout.createSequentialGroup()
                        .addGap(4, 4, 4)
                        .addComponent(jLabel1))
                    .addComponent(computedForChainsjLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 23, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jLabel7)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(modeRangeSlider, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel8)
                    .addComponent(maxModeSlider1))
                .addGap(3, 3, 3)
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(modeRangeUpperSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(modeRangeLowerSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap())
        );

        org.openide.awt.Mnemonics.setLocalizedText(jLabel3, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel3.text")); // NOI18N

        chainCompSelList.setModel(chainCompSelListModel);
        chainCompSelList.addListSelectionListener(new javax.swing.event.ListSelectionListener() {
            public void valueChanged(javax.swing.event.ListSelectionEvent evt) {
                chainCompSelListValueChanged(evt);
            }
        });
        jScrollPane5.setViewportView(chainCompSelList);

        javax.swing.GroupLayout jPanel5Layout = new javax.swing.GroupLayout(jPanel5);
        jPanel5.setLayout(jPanel5Layout);
        jPanel5Layout.setHorizontalGroup(
            jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel5Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(jPanel3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGroup(javax.swing.GroupLayout.Alignment.LEADING, jPanel5Layout.createSequentialGroup()
                        .addComponent(jLabel3, javax.swing.GroupLayout.PREFERRED_SIZE, 107, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(8, 8, 8)
                        .addComponent(jScrollPane5, javax.swing.GroupLayout.PREFERRED_SIZE, 85, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(computeModes, javax.swing.GroupLayout.PREFERRED_SIZE, 200, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(javax.swing.GroupLayout.Alignment.LEADING, jPanel5Layout.createSequentialGroup()
                        .addComponent(importButton, javax.swing.GroupLayout.PREFERRED_SIZE, 200, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(modeWizardButton, javax.swing.GroupLayout.PREFERRED_SIZE, 200, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jPanel5Layout.setVerticalGroup(
            jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel5Layout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(importButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(modeWizardButton, javax.swing.GroupLayout.PREFERRED_SIZE, 23, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(jLabel3, javax.swing.GroupLayout.DEFAULT_SIZE, 47, Short.MAX_VALUE)
                    .addComponent(computeModes, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jScrollPane5, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jPanel3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(32, 32, 32))
        );

        org.openide.awt.Mnemonics.setLocalizedText(advancedSettingsCheckBox, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.advancedSettingsCheckBox.text")); // NOI18N
        advancedSettingsCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                advancedSettingsCheckBoxActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout nmaGetPanelLayout = new javax.swing.GroupLayout(nmaGetPanel);
        nmaGetPanel.setLayout(nmaGetPanelLayout);
        nmaGetPanelLayout.setHorizontalGroup(
            nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaGetPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(advancedSettingsCheckBox)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addComponent(jPanel5, javax.swing.GroupLayout.DEFAULT_SIZE, 896, Short.MAX_VALUE)
        );
        nmaGetPanelLayout.setVerticalGroup(
            nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, nmaGetPanelLayout.createSequentialGroup()
                .addComponent(advancedSettingsCheckBox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jPanel5, javax.swing.GroupLayout.PREFERRED_SIZE, 217, Short.MAX_VALUE))
        );

        nmaTrajectoryPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaTrajectoryPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11))); // NOI18N
        nmaTrajectoryPanel.setPreferredSize(new java.awt.Dimension(458, 205));

        jPanel8.setBorder(new javax.swing.border.SoftBevelBorder(javax.swing.border.BevelBorder.RAISED));

        computeTrajButton.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(computeTrajButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.computeTrajButton.text")); // NOI18N
        computeTrajButton.setPreferredSize(new java.awt.Dimension(200, 23));
        computeTrajButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                computeTrajButtonActionPerformed(evt);
            }
        });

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

        testListSel.setModel(testListSelModel);
        jScrollPane7.setViewportView(testListSel);

        javax.swing.GroupLayout jPanel8Layout = new javax.swing.GroupLayout(jPanel8);
        jPanel8.setLayout(jPanel8Layout);
        jPanel8Layout.setHorizontalGroup(
            jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel8Layout.createSequentialGroup()
                .addGap(6, 6, 6)
                .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addGroup(jPanel8Layout.createSequentialGroup()
                        .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(computeTrajButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(isTrajMinimized))
                        .addGap(26, 26, 26)
                        .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addGroup(jPanel8Layout.createSequentialGroup()
                                .addComponent(jLabel5, javax.swing.GroupLayout.PREFERRED_SIZE, 8, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(4, 4, 4)
                                .addComponent(nmaSlider, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(jPanel8Layout.createSequentialGroup()
                                .addComponent(amplitudeLabel)
                                .addGap(6, 6, 6)
                                .addComponent(amplitude)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(modeInfoLabel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                        .addGap(4, 4, 4)
                        .addComponent(jLabel6))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel8Layout.createSequentialGroup()
                        .addComponent(jPanel7, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(jPanel6, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGap(18, 18, 18)
                .addComponent(jScrollPane7, javax.swing.GroupLayout.PREFERRED_SIZE, 76, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jPanel8Layout.setVerticalGroup(
            jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel8Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jScrollPane7, javax.swing.GroupLayout.PREFERRED_SIZE, 176, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGroup(jPanel8Layout.createSequentialGroup()
                        .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jPanel8Layout.createSequentialGroup()
                                .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addGroup(jPanel8Layout.createSequentialGroup()
                                        .addGap(5, 5, 5)
                                        .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addComponent(amplitudeLabel)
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
                                .addComponent(computeTrajButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(isTrajMinimized)))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(jPanel6, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(jPanel7, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))))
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
                .addComponent(jPanel8, javax.swing.GroupLayout.PREFERRED_SIZE, 210, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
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
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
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
            .addComponent(nmaVisualizationPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, 605, Short.MAX_VALUE)
            .addComponent(nmaVisualizationPanel, javax.swing.GroupLayout.DEFAULT_SIZE, 605, Short.MAX_VALUE)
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

        org.openide.awt.Mnemonics.setLocalizedText(chartButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.chartButton.text")); // NOI18N
        chartButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                chartButtonActionPerformed(evt);
            }
        });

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
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(isOnlyCalphasRadioButton)
                            .addComponent(isWholeSetRadioButton)
                            .addComponent(isRawModesRadioButton)
                            .addComponent(isMassWeightedRadioButton))))
                .addGap(179, 179, 179))
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                    .addComponent(solutionComboBox, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(chartButton, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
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
                    .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(chartButton)
                        .addComponent(VoronoiButton))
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

        javax.swing.GroupLayout nmaComputationPanelLayout = new javax.swing.GroupLayout(nmaComputationPanel);
        nmaComputationPanel.setLayout(nmaComputationPanelLayout);
        nmaComputationPanelLayout.setHorizontalGroup(
            nmaComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaComputationPanelLayout.createSequentialGroup()
                .addGroup(nmaComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(nmaComputationPanelLayout.createSequentialGroup()
                        .addGap(27, 27, 27)
                        .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, 392, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(0, 0, Short.MAX_VALUE))
                    .addComponent(nmaGetPanel, javax.swing.GroupLayout.DEFAULT_SIZE, 908, Short.MAX_VALUE)
                    .addComponent(nmaTrajectoryPanel, javax.swing.GroupLayout.DEFAULT_SIZE, 908, Short.MAX_VALUE)
                    .addGroup(nmaComputationPanelLayout.createSequentialGroup()
                        .addComponent(nmaSelectionPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 285, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(nmaNMAPanel, javax.swing.GroupLayout.DEFAULT_SIZE, 617, Short.MAX_VALUE)))
                .addGap(2, 2, 2))
        );
        nmaComputationPanelLayout.setVerticalGroup(
            nmaComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, nmaComputationPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(nmaGetPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 265, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(nmaTrajectoryPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 232, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(nmaComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(nmaSelectionPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE)
                    .addComponent(nmaNMAPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 321, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, 89, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(22, 22, 22))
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
                        List<NMA> wholeNMAList = nmaController.loadModesFromSliderRange(struct, getModeRangeSliderValueLower(), getModeRangeSliderValueUpper());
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

        if (activeCombination != null && !activeCombination.getNmaSet().isEmpty() && activeMode == null) {
            // Add modes to existing combination, and fire event.
            nmaController.addModeInActiveCombinationOrCreate(struct, modesToAdd); //Controller takes care of events
        } else if (activeCombination != null && activeMode != null) { //Simplified condition
            // Create new combination from active mode and selected modes
            List<NMA> newCombinationModes = new ArrayList<>(modesToAdd);
            newCombinationModes.add(activeMode);
            nmaController.removeModeInActiveModeStructMap(struct, false); //No event, managed in controller
            nmaController.addModeInActiveCombinationOrCreate(struct, newCombinationModes); //Controller takes care of events.
        } else { //Case where there is no active mode and no active combination
            nmaController.addModeInActiveCombinationOrCreate(struct, modesToAdd);
        }
    }

    private List<NMA> reorderNmaListSelContent(List<NMA> listNMA) {
        return listNMA.stream()
                .sorted(Comparator.comparingInt(NMA::getNumber))
                .collect(Collectors.toList());
    }

    private void updateGUIAfterModeAddition(Structure struct) {
        // Prepare updated nmaListSel content
        List<NMA> currentContent = Collections.list(nmaListSelModel.elements());

        NMACombination activeCombination = nmaController.getActiveCombinationByStruct(struct);

        final List<NMA> updatedNmaListSelContent = activeCombination != null
                ? reorderNmaListSelContent(new ArrayList<>(new LinkedHashSet<NMA>(currentContent) {
                    {
                        addAll(activeCombination.getNmaSet());
                    }
                }))
                : new ArrayList<>(currentContent);

        // Update nmaListSel model with reordered content
        withListenerDisabled(() -> {
            nmaListSelModel.clear();
            ADDModesToNmaListSelByStruct(struct, updatedNmaListSelContent, true/*, true*/);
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
        withListenerDisabled(() -> {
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
                    withListenerDisabled(() -> SETSelectedIndicesNmaListSel(ArrayUtils.toObject(remainingSelectedIndices.stream().mapToInt(Number::intValue).toArray())));
                }
            }

            refreshGUI(selectedStructure);
            setGUIEnabled(true, true, true);
        });
    }

    private void chartButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_chartButtonActionPerformed
        // disable all GUI components
        setGUIEnabled(false, false, false);
        nmaController.setBoolSR(false);
        Tunnel tunnelFromComp = null;

        Structure structure = nmaController.getSelectedStructure();
        if (structure == null) {
            return;
        }

        nmaController.testModeExploration(structure, false);

        tunnelFromComp = nmaController.getActiveTunnelByStruct(structure);

        Optional<NMAResult> latestResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
        if (latestResult.isPresent()) {
            nmaController.computeChart(latestResult.get(), nmaController.getTempComputedForChainListByStruct(structure),
                    tunnelFromComp)
                    .whenComplete((r, t) -> {
                        // either fnished or failed, re-enable all GUI components
                        WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false, false));
                    });
        }
        SwingUtilities.invokeLater(() -> this.refresh(false));
    }//GEN-LAST:event_chartButtonActionPerformed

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

    private void handleTestListSelValueChanged(Structure struct) {
        if (struct == null || isHandlingCombinationChange) {
            return;
        }
        List<NMA> selectedModes = testListSel.getSelectedValuesList();
        // Create a set of indices from the testListSel
        Set<Integer> selectedIndices = new TreeSet<>();
        for (int idx : testListSel.getSelectedIndices()) {
            selectedIndices.add(idx);
        }
        if (selectedModes.size() == 1) {
            // Use the testList index for the active selection.
            nmaController.userSelectedSingleModeFromTestList(struct, selectedModes.get(0), testListSel.getSelectedIndex());
        } else if (!selectedModes.isEmpty()) {
            nmaController.userSelectedModeCombinationFromTestList(struct, selectedModes, selectedIndices);
        } else {
            nmaController.userClearedSelection(struct);
        }
        // No GUI state update here.
    }

    private void handleNmaListSelValueChanged(Structure struct) {
        if (struct == null || isHandlingCombinationChange) {
            return;
        }

        // No need to disable the listener here; this method *only* responds to user actions.
        List<NMA> selectedModes = nmaListSel.getSelectedValuesList();

        if (selectedModes.size() == 1) {
            // Single mode selection
            nmaController.userSelectedSingleMode(struct, selectedModes.get(0)); // Controller method
        } else if (!selectedModes.isEmpty()) {
            // Multiple modes (combination)
            nmaController.userSelectedModeCombination(struct, selectedModes); //Controller Method
        } else {
            // No selection:  Treat current range as combination.
            nmaController.userClearedSelection(struct); //Controller Method
        }
        //NO GUI STATE update here
    }

    private void updateNmaListSel(Structure struct, boolean reloadContent) {
        if (struct == null) {
            return;
        }

        // 1. Determine the slider range content.
        List<NMA> sliderRangeContent = nmaController.loadModesForSliderRange(
                struct, getModeRangeSliderValueLower(), getModeRangeSliderValueUpper());

        // Get current model content (if any).
        final AtomicReference<List<NMA>> currentModelContent = new AtomicReference<>(reorderNmaListSelContent(Collections.list(nmaListSelModel.elements())));

        // 2. Retrieve the active mode and active combination.
        NMA activeMode = nmaController.getActiveModeByStruct(struct);
        NMACombination activeCombination = nmaController.getActiveCombinationByStruct(struct);

        withListenerDisabled(() -> {
            // (A) If we want to reload the content (e.g. due to a slider change),
            // then clear and repopulate the model.
            if (reloadContent) {
                nmaListSelModel.clear();
                ADDModesToNmaListSelByStruct(struct, sliderRangeContent, false);
                // Refresh our view of the current content after reloading.
                currentModelContent.set(reorderNmaListSelContent(Collections.list(nmaListSelModel.elements())));
            }

            // (B) Handle the Active Mode case first.
            if (activeMode != null) {
                int index = currentModelContent.get().indexOf(activeMode);
                if (index >= 0) {
                    SETSelectedIndicesNmaListSel(new Integer[]{index});
                    nmaController.setNmaListSelIndexMapByStruct(struct, Collections.singleton(index));
                } else {
                    // The active mode is missing—add it and then select.
                    ADDModesToNmaListSelByStruct(struct, new ArrayList<>(Collections.singleton(activeMode)), false);
                    currentModelContent.set(reorderNmaListSelContent(Collections.list(nmaListSelModel.elements())));
                    index = currentModelContent.get().indexOf(activeMode);
                    if (index >= 0) {
                        SETSelectedIndicesNmaListSel(new Integer[]{index});
                        nmaController.setNmaListSelIndexMapByStruct(struct, Collections.singleton(index));
                    } else {
                        // As a fallback, clear selection using our single point of entry.
                        nmaListSelClearSelection(struct, false, true);
                    }
                }
                return; // Done with active mode.
            }

            // (C) Handle the Active Combination case.
            if (activeCombination != null) {
                // Compute the combination list (sorted) from the active combination.
                final List<NMA> combinationList = reorderNmaListSelContent(new ArrayList<>(activeCombination.getNmaSet()));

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
                        ADDModesToNmaListSelByStruct(struct, new ArrayList<>(modesToAdd), false);
                    }
                    // Refresh our view of the current model content.
                    currentModelContent.set(reorderNmaListSelContent(Collections.list(nmaListSelModel.elements())));
                    List<Integer> indices = combinationList.stream()
                            .map(currentModelContent.get()::indexOf)
                            .filter(idx -> idx >= 0)
                            .collect(Collectors.toList());
                    SETSelectedIndicesNmaListSel(indices.toArray(new Integer[0]));
                    nmaController.setNmaListSelIndexMapByStruct(struct, new HashSet<>(indices));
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
            withListenerDisabled(() -> nmaListSel.clearSelection());
        }
        if (isNmaListIndexRemoved) {
            nmaController.removeStructInNmaListSelIndexMapByStruct(structure);
        }
    }

    private void testListSelClearSelection(Structure structure, boolean isTestListSelListenerNotified, boolean isTestListIndexRemoved) {
        if (isTestListSelListenerNotified) {
            testListSel.clearSelection();
        } else {
            withListenerDisabled(() -> testListSel.clearSelection());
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

    private void jToggleFluctuationAction() {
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
                                return !nmaController.getFluctMapByStruct(structure).isEmpty();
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
                if (!nmaController.getFluctMapByStruct(structure).isEmpty()) {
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
                .filter(structure -> !nmaController.getFluctMapByStruct(structure).isEmpty())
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

    /**
     * If none of the structures have correlation data, turn toggle off;
     * otherwise, if ANY structure is set to "on," we keep the toggle selected.
     * Adjust if prefer a strictly "all on" approach
     */
    private void updateCorrrelationToggleButtonState(Set<Structure> selectedStructures) {
        // Only consider structures that have correlation data
        Set<Structure> computedStructures = selectedStructures.stream()
                .filter(this::hasCorrelationData)
                .collect(Collectors.toSet());

        if (computedStructures.isEmpty()) {
            jToggleCorrButton1.setSelected(false);
        } else {
            // If at least one structure is "on," we show the toggle as selected
            boolean anyStructureOn = computedStructures.stream()
                    .anyMatch(s -> nmaController.getCorrelationStickBooleanStructMap()
                    .getOrDefault(s, false));
            jToggleCorrButton1.setSelected(anyStructureOn);
        }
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
        initialLowerSliderValueMapByStruct.put(selectedStructure, this.modeRangeSlider.getLowerValue());
        initialUpperSliderValueMapByStruct.put(selectedStructure, this.modeRangeSlider.getUpperValue());
    }//GEN-LAST:event_modeRangeSliderMousePressed

    private void modeRangeSliderStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_modeRangeSliderStateChanged
        if (isUpdatingFromSlider) {
            return;
        }

        try {
            isUpdatingFromSlider = true;

            int lowerValue = modeRangeSlider.getLowerValue();
            int upperValue = modeRangeSlider.getUpperValue();

            // Update spinners if necessary
            if ((Integer) modeRangeLowerSpinner.getValue() != lowerValue) {
                isUpdatingFromSpinner = true;
                modeRangeLowerSpinner.setValue(lowerValue);
            }
            if ((Integer) modeRangeUpperSpinner.getValue() != upperValue) {
                isUpdatingFromSpinner = true;
                modeRangeUpperSpinner.setValue(upperValue);
            }

            boolean isAdjusting = modeRangeSlider.getValueIsAdjusting();

            Structure structure = getSelectedStructure();
            if (structure == null) {
                wasAdjusting = isAdjusting;
                return;
            }

            if (!wasAdjusting && isAdjusting) {
                // Interaction started
                initialLowerSliderValueMapByStruct.put(structure, lowerValue);
                initialUpperSliderValueMapByStruct.put(structure, upperValue);
            } else if (wasAdjusting && !isAdjusting) {
                // Interaction ended
                handleSliderInteractionFinished(structure, lowerValue, upperValue);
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
        if (multipleStructures == null) {
            return;
        }

        // Wait for the future to be completed
        nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
            Set<Integer> listSel = Arrays.stream(chainCompSelList.getSelectedIndices()).boxed().collect(Collectors.toSet());
            List<String> chainCompSelListContent = Collections.list(chainCompSelListModel.elements());

            for (Structure structure : multipleStructures) {
                nmaController.setActiveChainComplSelListByStruct(structure, chainCompSelListContent);
                if (!chainCompSelListContent.isEmpty()) {
                    nmaController.setActiveSelectedChainCompSelListIndicesByStruct(structure, listSel, true);
                }
            }

            refreshGUI(false);

        });
    }//GEN-LAST:event_chainCompSelListValueChanged

    private void modeWizardButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_modeWizardButtonActionPerformed
        showOpenWizard(null);
    }//GEN-LAST:event_modeWizardButtonActionPerformed

    private void computeModesActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_computeModesActionPerformed
        // disable all GUI components
        setGUIEnabled(false, false, false);

        HashSet<Structure> selectedStructures = getSelectedStructuresFromFirst();
        if (selectedStructures == null) {
            return;
        }

        for (Structure selectedStructure : selectedStructures) {
            // Invoke the computation
            Promise<LinkedHashSet<NMAResult>> promisedComputation = nmaController.computeNormalModesAsync(selectedStructure, result -> {

                withListenerDisabled(() -> {
                    setNmaListSelWholeRangeAsync(selectedStructure,
                            getModeRangeSliderValueLower(),
                            getModeRangeSliderValueUpper()
                    /*,true, true*/);
                });

                nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
                    List<NMA> nmaListSelContent = Collections.list(nmaListSelModel.elements());
                    if (!nmaListSelModel.isEmpty()) {
                        nmaController.setActiveNmaListSelMapByStruct(result.getStructure(), nmaListSelContent, true);
                    }
                });
                // re-enable all GUI components
                WindowManager.getDefault().invokeWhenUIReady(() -> {
                    setGUIEnabled(true, false, false);
                });
            });

            if (promisedComputation != null) {
                promisedComputation.handle((result, error) -> {

                    // re-enable GUI components
                    WindowManager.getDefault().invokeWhenUIReady(() -> {
                        setGUIEnabled(true, false, false);
                    });

                    return result;
                });
            }
        }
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
            StructureTopComponent stp = (StructureTopComponent) WindowManager.getDefault().findTopComponent("StructureTopComponent");
            if (stp != null) {
                stp.getStructurePanel(structure).setCloseEnabled(false);
            }

            // disable all GUI components
            setGUIEnabled(false, false, false);

            // Invoke the computation
            nmaController.loadNormalModesAsync(structure, chooser.getSelectedFile(), result -> {
                if (result != null) {
                    setNmaListSelWholeRangeAsync(structure, getModeRangeSliderValueLower(),
                            getModeRangeSliderValueUpper());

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

        if (jToggleCorrButton1.isSelected()) {
            // 1) Separate structures into "needs correlation" vs. "already has correlation"
            Map<Boolean, Set<Structure>> structuresByCorrState = selectedStructures.stream()
                    .filter(structure -> nmaController.getLatestCompletedNMAResultByStructure(structure)
                    .isPresent())
                    .collect(Collectors.groupingBy(
                            this::hasCorrelationData,
                            Collectors.toSet()));

            Set<Structure> structuresWithCorrelation
                    = structuresByCorrState.getOrDefault(true, Collections.emptySet());
            Set<Structure> structuresNeedingComputation
                    = structuresByCorrState.getOrDefault(false, Collections.emptySet());

            // 2) Enable correlation for structures that already have data
            if (!structuresWithCorrelation.isEmpty()) {
                for (Structure structure : structuresWithCorrelation) {
                    try {
                        nmaController.setCorrelationStickStateForStructure(structure, true);
                    } catch (Exception ex) {
                        log.error("Error applying cached correlation to structure: "
                                + structure.getName(), ex);
                    }
                }
                RenderingRefresher.requestRefresh();
            }

            // Update toggle button state for structures with existing correlations
            updateCorrrelationToggleButtonState(selectedStructures);

            // 3) Compute correlations in parallel for structures that need them
            if (!structuresNeedingComputation.isEmpty()) {
                setGUIEnabled(false, false, false);

                nmaController.computeCorrelations(
                        structuresNeedingComputation,
                        () -> {
                            RenderingRefresher.requestRefresh();
                            updateCorrrelationToggleButtonState(selectedStructures);
                            setGUIEnabled(true, true, true);
                        }
                ).whenComplete((r, t) -> {
                    if (t == null) {
                        for (Pair<Structure, CorrelationDataset> resultCorelationDataset : r) {

                            WindowManager.getDefault().invokeWhenUIReady(() -> {
                                try {
                                    nmaController.processComputationResult(resultCorelationDataset.getValue(), resultCorelationDataset.getKey());
                                } catch (Exception e) {
                                    log.error("Error processing result for structure: " + resultCorelationDataset.getKey().getName(), e);
                                }
                            });
                        }
                    } else {
                        Throwable rootCause = t;
                        while (rootCause instanceof CompletionException && rootCause.getCause() != null) {
                            rootCause = rootCause.getCause();
                        }
                        if (rootCause instanceof InterruptedException) {
                            log.log(SeverityLevel.WARN, "Operation was interrupted.");
                        } else {
                            log.log(SeverityLevel.ERROR, "An error occurred: " + t.getMessage());
                        }
                    }
                });
            }
        } else {
            // Turn off correlations for all selected structures with correlation data
            for (Structure structure : selectedStructures) {
                if (hasCorrelationData(structure)) {
                    nmaController.setCorrelationStickStateForStructure(structure, false);
                }
            }
            RenderingRefresher.requestRefresh();
            updateCorrrelationToggleButtonState(selectedStructures);
        }
    }//GEN-LAST:event_jToggleCorrButton1ActionPerformed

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
    private javax.swing.JButton chartButton;
    private javax.swing.JButton computeModes;
    private javax.swing.JButton computeTrajButton;
    private javax.swing.JLabel computedForChainsjLabel;
    private javax.swing.JToggleButton correlationStrategyButton1;
    private javax.swing.JSpinner correlationsSpinnerNeg1;
    private javax.swing.JSpinner correlationsSpinnerPos1;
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
    private javax.swing.JLabel jLabel1;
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
    private javax.swing.JLabel jLabel7;
    private javax.swing.JLabel jLabel8;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel10;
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
    private javax.swing.JCheckBox trajToAllTunnelsCheckBox;
    private javax.swing.JSpinner vertexThresholdSpinner;
    // End of variables declaration//GEN-END:variables

    /**
     * Utility method that checks if a structure already has correlation data in
     * the NMAController.
     */
    private boolean hasCorrelationData(Structure structure) {
        // Example: correlation map is non-null & non-empty
        return nmaController.getCorrMapByStruct(structure) != null
                && !nmaController.getCorrMapByStruct(structure).isEmpty();
    }

    private void handleSliderInteractionFinished(Structure structure, int lowerValue, int upperValue) {
        // 1) Check if anything actually changed
        Integer initialLowerValue = initialLowerSliderValueMapByStruct.get(structure);
        Integer initialUpperValue = initialUpperSliderValueMapByStruct.get(structure);
        if (initialLowerValue == null || initialUpperValue == null) {
            initialLowerValue = lowerValue;
            initialUpperValue = upperValue;
        }
        boolean lowerValueChanged = !initialLowerValue.equals(lowerValue);
        boolean upperValueChanged = !initialUpperValue.equals(upperValue);
        if (!lowerValueChanged && !upperValueChanged) {
            return;
        }

        // 2.5) Set the flag to ensure we are coming from the main slider in nmaCombination event
        nmaController.setComingFromMainSlider(true);

        // 4) Figure out the new list of NMAs from that range
        List<NMA> newModeList = nmaController.loadModesForSliderRange(structure, lowerValue, upperValue);

        // 5) Pick single vs. multi combination logic
        final boolean isUniqueSliderSelection = (/*adjustedLowerValue*/lowerValue == upperValue);

        // 6) Temporarily suppress combination‐changed events to avoid re‐triggering the old combination
        boolean originalVal = isHandlingCombinationChange;
        isHandlingCombinationChange = true;
        try {
            // 6a) Clear the old active combination or active mode if it’s no longer relevant
            //     *Set fireEvent=false* so you do NOT trigger activeNMACombinationsChanged yet
            if (nmaController.getActiveCombinationByStruct(structure) != null) {
                nmaController.removeActiveCombination(structure, false); // no event
            }
            if (nmaController.getActiveModeByStruct(structure) != null) {
                nmaController.removeModeInActiveModeStructMap(structure, false); // no event
            }

            // 6b) Create or set the new combination/mode, again with fireEvent=false
            if (isUniqueSliderSelection) {
                if (!newModeList.isEmpty()) {
                    NMA singleNma = newModeList.get(0);
                    nmaController.setActiveModeByStruct(structure, singleNma, false);
                }
                // else no modes -> effectively nothing is active
            } else {
                if (newModeList.size() > 1) {
                    LinkedHashSet<NMA> set = new LinkedHashSet<>(newModeList);
                    NMACombination newComb = new NMACombination(
                            nmaController.generateNMACombinationId(),
                            set,
                            Color.CYAN // or your color
                    );
                    // setActiveCombinationByStruct => pass fireEvent=false
                    nmaController.setActiveCombinationByStruct(structure, newComb, false, false);
                } else if (newModeList.size() == 1) {
                    nmaController.setActiveModeByStruct(structure, newModeList.get(0), false);
                }
                // else no modes
            }

            // 6c) Now update the JList exactly once with the final combination/mode
            SwingUtilities.invokeLater(() -> {
                removeAllElementsFromNmaListSelByStruct(structure, false, false, true);
                if (!newModeList.isEmpty()) {
                    reorderAndRefreshADDNmaListSelContentFromArgs(structure, newModeList, true);
                }

                updateNmaListSel(structure, true);

                // Update the testListSel selection based on slider values
                updateTestListSelFromSlider(structure, lowerValue, upperValue);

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
            nmaController.waitForActiveCombinationChanged(structure, finalComb)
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
            initialLowerSliderValueMapByStruct.put(structure, lowerValue);
            initialUpperSliderValueMapByStruct.put(structure, upperValue);

            // One-way sync from main slider to the ad-hoc slider:
            if (!isUpdatingFromOtherComponent) {
                nmaController.syncFluctuationTopComponent(lowerValue, upperValue);
            }

        } finally {
            // 7) Re‐enable combination‐change events
            isHandlingCombinationChange = originalVal;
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

            // Apply the standard finalization logic for local combos/modes:
            handleSliderInteractionFinished(structure, mainLower, mainUpper);
        } finally {
            isUpdatingFromSlider = false;
            isUpdatingFromOtherComponent = false;
        }
    }

    private void computeTrajetory() {
        try {
            nmaController.computeTraj(getSelectedStructure())
                    .whenComplete((r, t) -> {
                        // either fnished or failed, re-enable all GUI components
                        WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false, false));
                        TopComponent dtc = WindowManager.getDefault().findTopComponent("DynamicsTopComponent");
                        if (!dtc.isOpened()) {
                            dtc.open();
                        }
                        dtc.requestActive();
                        DynamicsController.getDefault().play();
                    });
        } catch (Exception ex) {
            Exceptions.printStackTrace(ex);
        } finally {
            structureController.unlockStructureWrite(getSelectedStructure());
            // re-enable structure removing
            StructureTopComponent stc = (StructureTopComponent) WindowManager.getDefault()
                    .findTopComponent(StructureTopComponent.UNIQUE_ID);
            if (stc != null) {
                stc.getStructurePanel(getSelectedStructure()).setCloseEnabled(true);
            }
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

    /**
     * Sets up the working group (nmaListSel) for the given structure. If a
     * memoized GUI state exists (from a previous computation), then that state
     * is restored. Otherwise, the slider range is used to load the modes and
     * update the active selection.
     */
    private void setNmaListSelWholeRangeAsync(Structure structure, int lowerValue, int upperValue) {
        if (structure == null) {
            return;
        }

        // Try to retrieve the memoized but from data maps innstead of GUI state.     
        List<NMA> memoStateNmaListSelContent = nmaController.getActiveNmaListSelMapByStruct(structure);
        Set<Integer> memoStateNmaListSelIndices = nmaController.getNmaListSelIndexSetByStruct(structure);

        GUIState memoState = nmaController.getGuiStateByStruct(structure);

        // Check if we have a memoized state with a non-empty nmaListSel.
        if (memoStateNmaListSelContent != null && !memoStateNmaListSelContent.isEmpty()) {
            // Restore the memoized state:
            withListenerDisabled(() -> {
                nmaListSelModel.clear();
                // Populate from memoized list.
                ADDModesToNmaListSelByStruct(structure, memoStateNmaListSelContent, true);
                // Restore the memoized selection indices.
                if (memoStateNmaListSelIndices != null && !memoStateNmaListSelIndices.isEmpty()) {
                    int[] idxArray = memoStateNmaListSelIndices.stream().mapToInt(Integer::intValue).toArray();
                    SETSelectedIndicesNmaListSel(ArrayUtils.toObject(idxArray));
                } else {
                    nmaListSelClearSelection(structure, false, true);
                }
            });
            // Also restore slider values, if stored in the GUI state.
            initialLowerSliderValueMapByStruct.put(structure, memoState.getModeRangeSliderValueLower());
            initialUpperSliderValueMapByStruct.put(structure, memoState.getModeRangeSliderValueUpper());
        } else {
            // No memoized state exists: update slider range and recompute modes.
            nmaController.updateSliderRange(structure, lowerValue, upperValue);
            List<NMA> newModeList = nmaController.loadModesForSliderRange(structure, lowerValue, upperValue);
            nmaController.updateActiveSelectionFromSlider(structure, newModeList);
            withListenerDisabled(() -> {
                removeAllElementsFromNmaListSelByStruct(structure, true, false, false);
                if (!newModeList.isEmpty()) {
                    ADDModesToNmaListSelByStruct(structure, newModeList, true);
                }
            });
            // Update the nmaListSel (both content and selection) based on the new active selection.
            updateNmaListSel(structure, true);

            nmaController.syncFluctuationTopComponent(lowerValue, upperValue);
            initialLowerSliderValueMapByStruct.put(structure, lowerValue);
            initialUpperSliderValueMapByStruct.put(structure, upperValue);
        }
        // Refresh combo boxes to update other UI components.
        refreshComboBoxes(structure, true);
        setGUIEnabled(true, true, false);
    }

    private void updateTestListSelFromSlider(Structure struct, int lowerValue, int upperValue) {
        if (struct == null) {
            return;
        }

        withTestListSelListenerDisabled(() -> {
            // Clear current selection
            testListSel.clearSelection();

            // Create a map of mode numbers to list indices
            Map<Integer, Integer> modeToIndexMap = new HashMap<>();
            for (int i = 0; i < testListSelModel.getSize(); i++) {
                NMA mode = testListSelModel.getElementAt(i);
                modeToIndexMap.put(mode.getNumber(), i);
            }

            // Find the actual list indices corresponding to the mode numbers
            TreeSet<Integer> indicesToSelect = new TreeSet<>(); // Using TreeSet for ordered indices
            for (int modeNum = lowerValue; modeNum <= upperValue; modeNum++) {
                Integer listIndex = modeToIndexMap.get(modeNum - 1); // corrected for 0 based
                if (listIndex != null) {
                    indicesToSelect.add(listIndex);
                }
            }

            // Apply the selection
            if (!indicesToSelect.isEmpty()) {
                if (lowerValue == upperValue) {
                    // Single mode selection
                    Integer index = indicesToSelect.first(); // Safe since set is not empty
                    testListSel.setSelectedIndex(index);
                } else {
                    // Range selection
                    testListSel.addSelectionInterval(indicesToSelect.first(), indicesToSelect.last());
                }
            }

            // Update controller state
            nmaController.setTestListSelIndexMapByStruct(struct, indicesToSelect);
        });
    }

// Content and Structure handling methods
    private void reorderAndRefreshTestListSelContent(Structure structure) {
        if (structure == null) {
            return;
        }

        // TODO channge to testListSel here?
        List<NMA> allNmas = getAllModesForAllAvailableModeList(structure);

        withTestListSelListenerDisabled(() -> {
            testListSelModel.clear();
            allNmas.forEach(testListSelModel::addElement);

            // Update selection based on current slider values
            updateTestListSelFromSlider(structure,
                    getModeRangeSliderValueLower(),
                    getModeRangeSliderValueUpper());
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

        // Reload content
        reorderAndRefreshTestListSelContent(newStructure);

        // Restore selection state if exists
        Set<Integer> savedSelection = nmaController.getTestListSelIndexSetByStruct(newStructure);
        if (savedSelection != null && !savedSelection.isEmpty()) {
            withTestListSelListenerDisabled(() -> {
                testListSel.clearSelection();
                savedSelection.forEach(idx
                        -> testListSel.addSelectionInterval(idx, idx));
            });
        }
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
        removeAllModesFromTestListSel();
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

        withListenerDisabled(() -> {
            // 1. Update the *content* of the list.
            nmaListSelModel.clear();

            // GUIState will be updated in setActiveNamListSel
            ADDModesToNmaListSelByStruct(structure, expectedNmas, isGUIStateUpdated);
            int[] indices = expectedSelectedIndices.stream().mapToInt(Integer::intValue).toArray();
            SETSelectedIndicesNmaListSel(ArrayUtils.toObject(indices));
        });

        setGUIEnabled(true, true, false); // TODO Keep for now, will refactor later.
    }

    public void refreshADDModesToNmaListSelForStruct(Structure structure, Set<NMA> modesToAdd,
            Boolean isGUIStateChanged,
            Boolean isNmaListSelListenerDisable) {

        // This call has a GUI State update
        removeAllElementsFromNmaListSelByStruct(structure, isGUIStateChanged, false, true);

        // This call has a GUI State update
        ADDModesToNmaListSelByStruct(structure, reorderNmaListSelContent(new ArrayList<>(modesToAdd)), isGUIStateChanged/*, isNmaListSelListenerDisable*/);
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

    protected void refreshChainCompSelList(Structure structure) {
        DefaultListModel<String> listModel = (DefaultListModel<String>) chainCompSelList.getModel();

        List<String> structListString = structure.getChains().stream().map(Chain::getIdentifier).collect(Collectors.toList());

        Set<Integer> ind = new HashSet<>();

        List<String> selectedChains = chainCompSelList.getSelectedValuesList();

        // check if some selection where made from another structure
        Set<Integer> activeChainCompSelListSelectionInd = nmaController.getActiveSelectedChainCompSelListIndicesByStruct(structure);
        if (activeChainCompSelListSelectionInd != null) {
            ind = activeChainCompSelListSelectionInd;
        } else {
            for (String st : selectedChains) {
                ind.add(structListString.indexOf(st));
            }
        }

        // refresh the list based on structure chains
        // TODO be careful here, removeAllElements calls list valueChanged
        try {
            isUpdatingList = true;
            listModel.removeAllElements();
            for (Chain ch : structure.getChains()) {
                listModel.addElement(ch.getIdentifier());
            }
        } finally {
            isUpdatingList = false;
        }

        Integer[] indices = new Integer[ind.size()];
        ind.toArray(indices);
        int[] chainIndArray = Arrays.stream(indices).mapToInt(Integer::intValue).toArray();
        chainCompSelList.setSelectedIndices(chainIndArray);

        final Set<Integer> newFinalSet = ind;

        nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
            nmaController.setActiveChainComplSelListByStruct(structure, structListString);
            nmaController.setActiveSelectedChainCompSelListIndicesByStruct(structure, newFinalSet, true);
        });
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

        SwingUtilities.invokeLater(() -> {
            updateCorrelationStrategyButtonState();
        });
    }

    @Override
    public void onCorrelationSticksChanged(Structure structure) {
        SwingUtilities.invokeLater(() -> {
            updateCorrelationStrategyButtonState();
        });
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

    private int getAmplitudeSliderValue() {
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

    /**
     * Resets all container panels and disables all GUI components.
     */
    private void refreshGUI(boolean excludeTrajButton) {
        // window title with current structure is cleared
        setWindowTitle(null);

        // advanced settings
        nmaSelectionPanel.setVisible(advancedSettings);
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
        if (jToggleFluctuation == null || jToggleCorrButton1 == null
                || correlationsSpinnerPos1 == null || jToggleVectors == null) {
            return;
        }

        HashSet<Structure> selectedStructures = getSelectedStructuresFromFirst();
        if (selectedStructures == null || selectedStructures.isEmpty()) {
            return;
        }

        // Determine if NMAResult is present for any of the selected structures
        boolean resultPresent = selectedStructures.stream()
                .anyMatch(structure -> nmaController.getLatestCompletedNMAResultByStructure(structure).isPresent());

        jToggleFluctuation.setEnabled(resultPresent);

        nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
            boolean vectorfieldCondition = resultPresent && selectedStructures.stream()
                    .anyMatch(structure -> nmaController.getActiveModeByStruct(structure) != null && !nmaListSelModel.isEmpty());
            jToggleVectors.setEnabled(vectorfieldCondition);
        });

        if (resultPresent) {
            updateToggleButtonsState();
        }

        // Enable or disable other GUI components
        boolean activeTunnelPresent = selectedStructures.stream()
                .anyMatch(structure -> nmaController.getActiveTunnelByStruct(structure) != null);
        jButton1.setEnabled(resultPresent && activeTunnelPresent);

        boolean hasCorrMap = selectedStructures.stream()
                .anyMatch(structure -> nmaController.getCorrMapByStruct(structure) != null);
        jToggleCorrButton1.setEnabled(resultPresent /*&& hasCorrMap*/);

        correlationsSpinnerPos1.setEnabled(resultPresent);
        correlationsSpinnerNeg1.setEnabled(resultPresent);
    }

    private void setTrajectoryGUIEnabled(Structure selectedStructure) {
        /**
         * If the "Advanced" checkbox is not activated, nmaListSel is actually
         * considered empty
         */
        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(getSelectedStructure());
        if (computeTrajButton != null && nmaSlider != null && chainList != null && amplitude != null) {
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
            computeTrajButton.setEnabled((Lookup.getDefault().lookup(NMAController.class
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
            testListSel.setEnabled(nmaResult.isPresent());
            withListenerDisabled(() -> {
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
        Structure selectedStructure = getSelectedStructure();
        if (selectedStructure == null) {
            return null;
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

        // No need for AsyncStateHandler; UI updates are on EDT.
        SwingUtilities.invokeLater(() -> { // Ensure UI updates on EDT
            Structure addingStructure = null;
            if (structureController.getActiveStructureCount() > 1) {
                nmaController.setWereMultipleActiveStructure(true);
            } else if (structures.size() == 1) {
                addingStructure = structures.get(0);
                nmaController.setWereMultipleActiveStructure(false);
            }

            if (addingStructure == null || nmaController.getSelectedStructure() == null) {
                refreshComboBoxes(null, true);
                return;
            }

            setMaxModeValueToSliderAndLabel(addingStructure);

            // Reset the initial lower/uppper bounds of the mode Slider
            initialLowerSliderValueMapByStruct.put(addingStructure, modeRangeSlider.getLowerValue());
            initialUpperSliderValueMapByStruct.put(addingStructure, modeRangeSlider.getUpperValue());

            //This should take care of updating the GUI state appropriately.
            int modeRangeSliderValueLower = 0;
            int modeRangeSliderValueUpper = 0;

            if (nmaController.isComparativeModeFlucts) {
                modeRangeSliderValueLower = nmaController.getModeRangeSliderComparativeFluctsValue(addingStructure).getKey();
                modeRangeSliderValueUpper = nmaController.getModeRangeSliderComparativeFluctsValue(addingStructure).getValue();
                if (nmaController.getModeRangeSliderComparativeFluctsValue(addingStructure) != null) {
                    setGUIEnabled(true, true, false);
                }
            } else {
                modeRangeSliderValueLower = modeRangeSlider.getLowerValue();
                modeRangeSliderValueUpper = modeRangeSlider.getUpperValue();
            }
            setNmaListSelWholeRangeAsync(addingStructure, modeRangeSliderValueLower,
                    modeRangeSliderValueUpper);

            // update the testListSel equivalent
            updateTestListSelForStructureChange(addingStructure);

            // Refresh and Initialize GUI components before rate limitng on refreshComboBoxes
            // force first time selection of chainList for default mode actions
            if (!chainListModel.isEmpty()) {
                if (!enabledFlagsChainByStruct.isEmpty() && enabledFlagsChainByStruct.containsKey(addingStructure)) {
                    refreshDefaultSelectionChainList(addingStructure, false);
                } else {
                    // Update the state
                    GUIState updatedState = nmaController.getGuiStateByStruct(addingStructure).withSelectedChainIndices(new ArrayList<Integer>() {
                        {
                            add(0);
                        }
                    });
                    nmaController.setGuiStateByStruct(updatedState, addingStructure);

                    chainList.setSelectedIndex(0);
                }
            }

            updateCorrelationStrategyButtonState();

            refresh(false); // TODO Check if really necessary, setNmaListSelWholeRangeAsync does refresh
        });

        revalidate();
        repaint();
    }

    public void updateCorrelationStrategyButtonState() {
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
    }

    private void structureSelected(Structure structure) {
        // backup CAVER 3 starting site parameters
        // force site loading since controllers state may change during the load
        // synchronize with global CAVER 3 parameters
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {

        if (structures == null || structures.isEmpty()
                || isMultipleActiveStructuresUnSelected()) {
            refreshComboBoxes(null, true);
            return;
        }

        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                setGUIEnabled(false, true, false);
                refresh(false);
                if (!nmaController.isComparativeModeFlucts
                        || (getSelectedStructuresFromFirst() == null
                        || getSelectedStructuresFromFirst().isEmpty())) {
                    refreshComboBoxes(null, true);
                }
            }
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

        Structure structure = e.getStructure();
        if (structure == null) {
            refreshComboBoxes(null, true);
            return;
        }

        boolean isFromWorkspace = nmaController.isGlobalLoadingFromWorkspace();

        // 1. Handle active mode(s) content and reordering based on is from workspace
        if (!isFromWorkspace) {
            // Only execute this block when NOT loading from workspace
            Structure selectedStructure = getSelectedStructure();
            if (structure.equals(selectedStructure)) {
                // Original logic for matching structures when not loading from workspace
                setMaxModeValueToSliderAndLabel(structure);
                nmaController.removeModeInActiveModeStructMap(structure, true);
                setNmaListSelWholeRangeAsync(structure, getModeRangeSliderValueLower(), getModeRangeSliderValueUpper());

                // Update testLisstSel equivalent
                // Refresh content
                reorderAndRefreshTestListSelContent(structure);

                // Update selection based on current slider values
                updateTestListSelFromSlider(structure,
                        getModeRangeSliderValueLower(),
                        getModeRangeSliderValueUpper());
            }
        } else {
            // is from Workspace
            reorderAndRefreshAllAvailableModeListContent(structure);
            reorderAndRefreshTestListSelContent(structure);
        }

        // Chain list logic
        if (!chainListModel.isEmpty()) {
            if (!enabledFlagsChainByStruct.isEmpty() && enabledFlagsChainByStruct.containsKey(structure)) {
                refreshDefaultSelectionChainList(structure, false);
            } else if (!isFromWorkspace) {
                // Update the state only when not loading from workspace
                GUIState updatedState = nmaController.getGuiStateByStruct(structure)
                        .withSelectedChainIndices(Collections.singletonList(0));
                nmaController.setGuiStateByStruct(updatedState, structure);
                chainList.setSelectedIndex(0);
            }
        }

        updateCorrelationStrategyButtonState();

        refreshGUI(true);
        repaint();
    }

    @Override
    public void nmaResultRemoved(NMAEvent e) {
        SwingUtilities.invokeLater(() -> {
            this.refresh(false);
            HashMap<Structure, Set<Integer>> nmaListSelIndexMapByStruct = nmaController.getNmaListSelIndexMapByStruct();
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
                // Add the active mode to the nmaListSelModel, maintaining sorted order
                ADDModesToNmaListSelByStruct(structure, new ArrayList<>(Collections.singleton(activeMode)), false); // Use existing method, no GUIState
            }

            // Update the nmaListSel, handling selection and potential additions
            updateNmaListSel(structure, false);

            // update the testListSel equivalent
            int index = testListSelModel.indexOf(activeMode);
            if (index >= 0) {
                withTestListSelListenerDisabled(() -> {
                    testListSel.clearSelection();
                    testListSel.setSelectedIndex(index);
                });
                nmaController.setTestListSelIndexMapByStruct(structure,
                        Collections.singleton(index));
            }

            // Handle vector field visibility
            jToggleVectorsAction(structure,
                    nmaController.getVectorFieldBooleanStructMap().getOrDefault(structure, false));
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
                    return;
                }

                // This next check ensures that if the combination
                // is not actually the active one in the controller anymore,
                // we do not forcibly reapply it:
                NMACombination currentlyActive = nmaController.getActiveCombinationByStruct(struct);
                if (combination != currentlyActive) {
                    // The event is stale; do not re-apply an old combination
                    return;
                }

                nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
                    /*if (combination != null) {
                    updateNMAListSelContent(struct, combination, e.isIsFromWorkspace());
                    }*/

                    updateNmaListSel(struct, false);

                    // Update selection to match combination
                    Set<Integer> indices = combination.getNmaSet().stream()
                            .map(nma -> testListSelModel.indexOf(nma))
                            .filter(idx -> idx >= 0)
                            .collect(Collectors.toSet());

                    withTestListSelListenerDisabled(() -> {
                        testListSel.clearSelection();
                        indices.forEach(idx -> testListSel.addSelectionInterval(idx, idx));
                    });

                    nmaController.setTestListSelIndexMapByStruct(struct, indices);

                    refreshGUI(struct);
                });
            } finally {
                isHandlingCombinationChange = false;
            }
        });
    }

    private void updateNMAListSelContent(Structure struct, NMACombination combination, boolean isFromWorkspace) {
        nmaController.getAsyncStateHandler().signalStateChange();

        // Set selection mode (same as before)
        withListenerDisabled(() -> {
            nmaListSel.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        });

        // 1. Update JList model from the current memoized nmaListSel.
        // TODO and from the GUIState directly?
        /*GUIState currentState = nmaController.getGuiStateByStruct(struct);
        List<NMA> nmaListSelModes = currentState.getNmaListSel();*/
        List<NMA> nmaListSelModes = nmaController.getActiveNmaListSelMapByStruct(struct);

        if (isFromWorkspace && nmaListSelModes.isEmpty()) {
            // If from workspace and no items are present, use the combination's set.
            nmaListSelModes = new ArrayList<>(combination.getNmaSet());
        }

        // Apply reordering to ensure a sorted list.
        List<NMA> sortedList = reorderNmaListSelContent(nmaListSelModes);

        // Create a new model (we use an ArrayList here to preserve order)
        DefaultListModel<NMA> newModel = new DefaultListModel<>();
        for (NMA mode : sortedList) {
            newModel.addElement(mode);
        }

        // Update the nmaListSel model if it has changed.
        if (!newModel.equals(nmaListSelModel)) {
            // Use a LinkedHashSet to preserve ordering when updating the active content.
            //Set<NMA> orderedSet = new LinkedHashSet<>(sortedList);
            withListenerDisabled(() -> {
                nmaListSelModel.clear();
                // Add the modes in the order of sortedList.
                ADDModesToNmaListSelByStruct(struct, sortedList, true/*, true*/);
            });
        }
    }

    private void setMaxModeValueToSliderAndLabel(Structure structure) {
        // Initialize the maxMode JLabel maxModeSlider1
        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
        if (nmaResult.isPresent()) {
            int size = nmaResult.get().getNMAs().getNMAList().size();
            initTextLabel(maxModeSlider1, String.format("%d", size));
            modeRangeSlider.setMaximum(size);
            maxModeValueByStruct.put(structure, size);
        } else {
            initTextLabel(maxModeSlider1, "max");
            return; // If there's no NMAResult, we cannot proceed further
        }

        int maxValue = maxModeValueByStruct.get(structure);
        int minValue = modeRangeSlider.getMinimum(); // Assuming the minimum is always the same

        // Update the spinners' models
        SpinnerNumberModel lowerSpinnerModel = (SpinnerNumberModel) modeRangeLowerSpinner.getModel();
        SpinnerNumberModel upperSpinnerModel = (SpinnerNumberModel) modeRangeUpperSpinner.getModel();

        // Update the spinners' models with new min and max
        lowerSpinnerModel.setMinimum(minValue);
        lowerSpinnerModel.setMaximum(maxValue);
        upperSpinnerModel.setMinimum(minValue);
        upperSpinnerModel.setMaximum(maxValue);

        // Ensure spinners' values are within the new range
        int lowerValue = (Integer) modeRangeLowerSpinner.getValue();
        int upperValue = (Integer) modeRangeUpperSpinner.getValue();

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

        // Update the slider's values if necessary
        if (valuesAdjusted) {
            // Prevent triggering events during programmatic updates
            isUpdatingFromSlider = true;
            isUpdatingFromSpinner = true;

            modeRangeSlider.setLowerValue(lowerValue);
            modeRangeSlider.setUpperValue(upperValue);

            isUpdatingFromSlider = false;
            isUpdatingFromSpinner = false;
        }

        // Update initial values in case they are used elsewhere
        initialLowerSliderValueMapByStruct.put(structure, lowerValue);
        initialUpperSliderValueMapByStruct.put(structure, upperValue);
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

            final List<NMA> reorderedModeContentList = reorderNmaListSelContent(new ArrayList<>(new LinkedHashSet<>(reorderedList)));

            // Signal that the state is about to change
            nmaController.getAsyncStateHandler().signalStateChange();
            withListenerDisabled(() -> {
                nmaListSelModel.clear();

                // GUIState will be updated in setActiveNamListSel
                ADDModesToNmaListSelByStruct(struct, reorderedModeContentList, true);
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

    public List<NMA> getAllModesForTestListSel(Structure structure) {
        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
        List<NMA> tempNMAList = new ArrayList<>();
        if (nmaResult.isPresent()) {
            tempNMAList = nmaResult.get().getNMAs().getNMAList()
                    .stream()
                    .filter(NMA.class::isInstance)
                    .filter(p -> p.getNumber() > 5)
                    .map(NMA.class::cast)
                    .collect(Collectors.toList());
        }
        return tempNMAList;
    }

    public List<NMA> getAllModesForAllAvailableModeList(Structure structure) {
        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
        List<NMA> tempNMAList = new ArrayList<>();
        if (nmaResult.isPresent()) {
            tempNMAList = nmaResult.get().getNMAs().getNMAList()
                    .stream()
                    .filter(NMA.class::isInstance)
                    .filter(p -> p.getNumber() > 5)
                    .map(NMA.class::cast)
                    .collect(Collectors.toList());
        }
        return tempNMAList;
    }

    public List<NMA> reorderAndRefreshAllAvailableModeListContent(Structure structure) {
        List<NMA> tempNMAList = getAllModesForAllAvailableModeList(structure);

        tempNMAList.sort(Comparator.comparing(NMA::getInternalId));

        allAvailableModeListModel.removeAllElements();
        for (NMA mode : tempNMAList) {
            if (!allAvailableModeListModel.contains(mode)) {
                allAvailableModeListModel.addElement(mode);
            }
        }

        return tempNMAList;
    }

    public void reorderAndRefreshADDNmaListSelContentFromArgs(Structure structure, List<NMA> tempNmaListSel,
            Boolean isPreviousNmaListSelContentSaved) {
        // 1. Filter working group by structure
        // Enforce the NMA to belong to the passed structure
        List<NMA> nmaListSelListForStruct = tempNmaListSel.stream().filter(p -> p.getStructure().equals(structure)).collect(Collectors.toList());

        if (structure != null) {
            reorderActiveNmaListSelMapByStructByNumber(structure, nmaListSelListForStruct, isPreviousNmaListSelContentSaved);

            refreshADDModesToNmaListSelForStruct(structure, new LinkedHashSet<>(nmaListSelListForStruct), false, true/*, false*/);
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

            final List<NMA> reorderedModeContentList = reorderNmaListSelContent(new ArrayList<>(new LinkedHashSet<>(nmaListSelForStruct)));

            List<NMA> previousNmaListSelContent = nmaController.getActiveNmaListSelMapByStruct(struct);
            if (isPreviousNmaListSelContentSaved && previousNmaListSelContent != null && !previousNmaListSelContent.isEmpty()) {
                nmaController.setPreviousActiveNmaListSelContentSetStructMap(struct, new HashSet<>(previousNmaListSelContent));
            }

            nmaController.getAsyncStateHandler().waitForState().thenRun(() -> {
                nmaController.setActiveNmaListSelMapByStruct(struct, reorderedModeContentList, true);
            });
        }
    }

    // GUIState integration
    private void updateGUIStateForTestListSel(Structure structure) {
        if (structure == null) {
            return;
        }

        GUIState currentState = nmaController.getGuiStateByStruct(structure);
        if (currentState == null) {
            return;
        }

        // Update test list content in state
        List<NMA> testListContent = Collections.list(testListSelModel.elements());
        GUIState updatedState = currentState.withTestListSelContent(testListContent);

        // Update selection in state
        Set<Integer> selectedIndices = Arrays.stream(testListSel.getSelectedIndices())
                .boxed()
                .collect(Collectors.toSet());
        updatedState = updatedState.withSelectedTestListSelIndices(selectedIndices);

        nmaController.setGuiStateByStruct(updatedState, structure);
    }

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
            withListenerDisabled(() -> {
                nmaListSel.setSelectedIndices(selectedInd);
            });
        }
        nmaController.getAsyncStateHandler().signalStateStable(); // Signal that the state is stable
    }

    private void withListenerDisabled(Runnable action) {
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

    private void withTestListSelListenerDisabled(Runnable action) {
        ListSelectionModel model = testListSel.getSelectionModel();
        try {
            model.removeListSelectionListener(testListSelSelectionListener);
            isUpdatingTestList = true;
            action.run();
        } finally {
            isUpdatingTestList = false;
            model.addListSelectionListener(testListSelSelectionListener);
        }
    }

    public void ADDModesToNmaListSelByStruct(Structure structure, List<NMA> modesToAdd, boolean isGUIStateChanged) {
        // Only add modes for the correct structure.
        modesToAdd.stream()
                .filter(mode -> mode.getStructure().equals(structure))
                .filter(mode -> !nmaListSelModel.contains(mode))
                .forEach(nmaListSelModel::addElement);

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
    public void removeAllElementsFromTestListSelForStruct(Structure struct, Boolean isGUIStateUpdated) {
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
            withListenerDisabled(() -> {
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

    public void selectModeInNmaListSelFromEvent() {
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
            Boolean currentState = nmaController.getCorrelationStickBooleanStructMap().getOrDefault(structure, false);
            jToggleCorrButton1.setSelected(currentState);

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
                        selectModeInNmaListSelFromEvent();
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
            jToggleCorrButton1.setSelected(false);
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
