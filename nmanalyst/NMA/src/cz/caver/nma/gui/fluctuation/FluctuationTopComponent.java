package cz.caver.nma.gui.fluctuation;

import com.caversoft.core.gui.dialog.Dialogs;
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
import cz.caver.nma.NMAController;
import cz.caver.nma.NMAEvent;
import cz.caver.nma.NMAListener;
import cz.caver.nma.gui.GUIState;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.renderer.NMAFluctuationListener;
import cz.caver.visualization.IDataType;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.workspace.WorkspaceStateListener;
import cz.visitlab.structure.controller.IStructureActivityListener;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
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
        SelectionActivityListener, SelectionListener, StructureModificationListener, WorkspaceStateListener {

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

    private volatile HashMap<Structure, Integer> initialLowerSliderValueMapByStruct = new HashMap<>();
    private volatile HashMap<Structure, Integer> initialUpperSliderValueMapByStruct = new HashMap<>();

    // Flags to prevent cyclical updates
    private boolean isUpdatingFromSpinner = false;
    private boolean isUpdatingFromSlider = false;
    private boolean wasAdjusting = false;

    protected HashMap<Structure, Integer> maxModeValueByStruct = new HashMap<>();

    private boolean comparativeMode = false;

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

        init();
        refreshGUI();
        refresh();
    }

    private void init() {
        structureController.addStructureListener(this);
        structureController.addStructureActivityListener(this);
        structureController.addStructureModificationListener(this);

        selectionController.addSelectionListener(this);

        nmaController.registerListener(this);

        fluctuationPanel1.recomputeDataset(false);

        SwingUtilities.invokeLater(() -> {
            Structure structure = getSelectedStructure();

            // Set items for the combo box
            List<String> chainIdentifiers = new ArrayList();
            if (structure != null) {
                chainIdentifiers = getChainIdentifiers(structure);
                multiSelectComboBox1.setItems(chainIdentifiers);
            }

            // Optionally, set initial selections: ALL chains
            List<String> initialSelectedChains = chainIdentifiers.isEmpty() ? Collections.emptyList() : chainIdentifiers;
            multiSelectComboBox1.setSelectedItems(initialSelectedChains);

            // Select the chains a init
            onChainSelectionChanged(initialSelectedChains);

            // Add a property change listener for selection changes
            multiSelectComboBox1.addPropertyChangeListener("selectedItems", evt -> {
                @SuppressWarnings("unchecked")
                List<String> selectedChains = (List<String>) evt.getNewValue();
                onChainSelectionChanged(selectedChains);
            });
        });

        initializeSpinners();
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

    @Override
    protected void componentOpened() {
        super.componentOpened();
        initializeGUIFromData();
    }

    private void initializeGUIFromData() {
        SwingUtilities.invokeLater(() -> {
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
                // Set the max mode value to sliders and labels
                setMaxModeValueToSliderAndLabel(selectedStructure);

                int lowerValue = nmaController.getModeRangeSliderComparativeFluctsValue(selectedStructure).getKey();
                int upperValue = nmaController.getModeRangeSliderComparativeFluctsValue(selectedStructure).getValue();

                // Update the slider state
                /*nmaController.getAsyncStateHandler().signalStateChange();
                GUIState updatedState = nmaController.getGuiStateByStruct(selectedStructure)
                .withModeRangeSliderValues(lowerValue, upperValue);
                nmaController.setGuiStateByStruct(updatedState, selectedStructure);
                nmaController.getAsyncStateHandler().signalStateStable();*/
                // Simply set the mode range slider values
                modeRangeSlider.setUpperValue(upperValue);
                modeRangeSlider.setLowerValue(lowerValue);

                // After setting the initial slider values
                initializeSpinners();

                // Update the NMA list models
                //updateNMALists(selectedStructure);
                // Update selections and active modes
                //updateSelectionsAndActiveModes(selectedStructure);
                // Refresh the GUI
                refresh();
            }
        });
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

    private void setComparativeModeMaxMode() {
        // Find maximum mode number across all structures
        int maxModeValue = structureController.getStructures().stream()
                .map(struct -> nmaController.getLatestCompletedNMAResultByStructure(struct))
                .filter(Optional::isPresent)
                .mapToInt(result -> result.get().getNMAs().getNMAList().size())
                .max()
                .orElse(modeRangeSlider.getMinimum());  // Fallback to minimum if no structures available

        // Update for all structures
        for (Structure struct : structureController.getStructures()) {
            Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(struct);
            if (nmaResult.isPresent()) {
                int structSize = nmaResult.get().getNMAs().getNMAList().size();
                maxModeValueByStruct.put(struct, structSize); // Store individual maximums
            }
        }

        // Update UI with global maximum
        updateSliderAndSpinnersMaxValue(null, maxModeValue);
    }

    private void updateSliderAndSpinnersMaxValue(Structure structure, int maxValue) {
        int minValue = modeRangeSlider.getMinimum();

        // Update slider maximum
        modeRangeSlider.setMaximum(maxValue);

        // Update spinner models
        SpinnerNumberModel lowerSpinnerModel = (SpinnerNumberModel) modeRangeLowerSpinner.getModel();
        SpinnerNumberModel upperSpinnerModel = (SpinnerNumberModel) modeRangeUpperSpinner.getModel();

        lowerSpinnerModel.setMinimum(minValue);
        lowerSpinnerModel.setMaximum(maxValue);
        upperSpinnerModel.setMinimum(minValue);
        upperSpinnerModel.setMaximum(maxValue);

        // Adjust current values if needed
        adjustCurrentValues(structure, minValue, maxValue);
    }

    private void adjustCurrentValues(Structure structure, int minValue, int maxValue) {
        boolean valuesAdjusted = false;

        int lowerValue = (Integer) modeRangeLowerSpinner.getValue();
        int upperValue = (Integer) modeRangeUpperSpinner.getValue();

        if (lowerValue < minValue) {
            lowerValue = minValue;
            valuesAdjusted = true;
        } else if (lowerValue > maxValue) {
            lowerValue = maxValue;
            valuesAdjusted = true;
        }

        if (upperValue < minValue) {
            upperValue = minValue;
            valuesAdjusted = true;
        } else if (upperValue > maxValue) {
            upperValue = maxValue;
            valuesAdjusted = true;
        }

        if (valuesAdjusted) {
            isUpdatingFromSlider = true;
            isUpdatingFromSpinner = true;

            modeRangeLowerSpinner.setValue(lowerValue);
            modeRangeUpperSpinner.setValue(upperValue);
            modeRangeSlider.setLowerValue(lowerValue);
            modeRangeSlider.setUpperValue(upperValue);

            isUpdatingFromSlider = false;
            isUpdatingFromSpinner = false;
        }

        // Update initial values
        if (structure != null) {
            initialLowerSliderValueMapByStruct.put(structure, lowerValue);
            initialUpperSliderValueMapByStruct.put(structure, upperValue);
        }
    }

    private void setSingleStructureMaxMode(Structure structure) {
        // Initialize the maxMode JLabel maxModeSlider1
        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
        if (nmaResult.isPresent()) {
            int size = nmaResult.get().getNMAs().getNMAList().size();
            modeRangeSlider.setMaximum(size);
            maxModeValueByStruct.put(structure, size);
        } else {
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

    private List<String> getChainIdentifiers(Structure structure) {

        // In comparative mode, get chains from all structures
        if (nmaController.isComparativeModeFlucts) {
            return structureController.getStructures().stream()
                    .flatMap(struct -> struct.getChains().stream())
                    .map(Chain::getIdentifier)
                    .distinct() // Remove duplicates
                    .filter(c -> {
                        // Filter chains that have computed modes for ANY structure
                        return structureController.getStructures().stream()
                                .anyMatch(s -> {
                                    List<String> computedChains = nmaController.getTempComputedForChainListByStruct(s);
                                    return computedChains != null && computedChains.contains(c);
                                });
                    })
                    .collect(Collectors.toList());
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

    private void onChainSelectionChanged(List<String> selectedChains) {
        Set<Structure> selectedStructures = nmaController.getSelectedStructuresFromFirst();
        if (selectedStructures == null || selectedStructures.isEmpty()) {
            return;
        }

        if (nmaController.isComparativeModeFlucts) {
            // In comparative mode, apply chain selection to all structures
            for (Structure structure : structureController.getStructures()) {
                updateStructureChains(structure, selectedChains);
            }
        } else {
            // In normal mode, only update active structure
            Structure structure = getSelectedStructure();
            if (structure != null) {
                updateStructureChains(structure, selectedChains);
            }
        }

        // Refresh the fluctuation graph from event
        fluctuationPanel1.recomputeDataset(false);
    }

    private void updateStructureChains(Structure structure, List<String> selectedChains) {
        // Update the state
        GUIState guiState = nmaController.getGuiStateByStruct(structure);
        if (guiState != null) {
            GUIState updatedState = guiState.withChainFluctuationsList(selectedChains);
            nmaController.setGuiStateByStruct(updatedState, structure);
        }

        // Get filtered chains that exist in this structure and have computed modes
        List<Chain> structChains = structure.getChains().stream()
                .filter(c -> {
                    List<String> computedChains = nmaController.getTempComputedForChainListByStruct(structure);
                    return computedChains != null
                            && computedChains.contains(c.getIdentifier())
                            && selectedChains.contains(c.getIdentifier());
                })
                .collect(Collectors.toList());

        nmaController.setActiveChainFluctuationsListByStruct(structure, structChains, true);
    }

    public void refresh() {
        if (loading) {
            return;
        }
        refreshGUI();

        Structure structure = getSelectedStructure();
        if (structure == null) {
            //setGUIEnabled(false, true);
            return;
        }

        // currently active structure is set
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
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 9, Short.MAX_VALUE)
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

        fluctuationPanel1.createSelection();
    }//GEN-LAST:event_newSelectionButtonActionPerformed

    private void comparativeToggleButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_comparativeToggleButtonActionPerformed
        if (comparativeToggleButton.isSelected()) {
            nmaController.setIsComparativeModeFlucts(true);
        } else {
            nmaController.setIsComparativeModeFlucts(false);
        }

        // comparativeMode
        comparativeMode = comparativeToggleButton.isSelected();
        SwingUtilities.invokeLater(() -> this.refresh());

        setGUIEnabled(true);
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

            // Update spinners
            updateSpinnersFromSlider(lowerValue, upperValue);

            boolean isAdjusting = modeRangeSlider.getValueIsAdjusting();

            if (!wasAdjusting && isAdjusting) {
                // Interaction started - store initial values for all structures in comparative mode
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
                // Interaction ended
                if (nmaController.isComparativeModeFlucts) {
                    handleSliderInteractionFinished(null, lowerValue, upperValue); // null indicates comparative mode
                } else {
                    Structure structure = getSelectedStructure();
                    if (structure != null) {
                        handleSliderInteractionFinished(structure, lowerValue, upperValue);
                    }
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

    private void updateSpinnersFromSlider(int lowerValue, int upperValue) {
        try {
            isUpdatingFromSpinner = true;

            // Update lower spinner if necessary
            if ((Integer) modeRangeLowerSpinner.getValue() != lowerValue) {
                modeRangeLowerSpinner.setValue(lowerValue);
            }

            // Update upper spinner if necessary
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
                    Map<NMA, HashMap<Residue, Double>> fluctMap = nmaController.getFluctMapByStruct(s);
                    return fluctMap != null && !fluctMap.isEmpty();
                })
                .forEach(structure -> {
                    initialLowerSliderValueMapByStruct.put(structure, lowerValue);
                    initialUpperSliderValueMapByStruct.put(structure, upperValue);
                });
    }

    @Override
    public void onComparativeModeDeactivated() {
        // Reset to single structure mode
        Structure activeStructure = getSelectedStructure();
        if (activeStructure != null) {
            // Restore individual structure's state
            GUIState state = nmaController.getGuiStateByStruct(activeStructure);
            if (state != null) {
                int lowerValue = state.getModeRangeSliderValueLower() + 1;
                int upperValue = state.getModeRangeSliderValueLower();

                isUpdatingFromSlider = true;
                try {
                    modeRangeSlider.setLowerValue(lowerValue);
                    modeRangeSlider.setUpperValue(upperValue);
                    modeRangeLowerSpinner.setValue(lowerValue);
                    modeRangeUpperSpinner.setValue(upperValue);
                } finally {
                    isUpdatingFromSlider = false;
                }
            }
        }

        // Clear comparative mode state
        initialLowerSliderValueMapByStruct.clear();
        initialUpperSliderValueMapByStruct.clear();

        refresh();
    }

    private void handleSliderInteractionFinished(Structure structure, int lowerValue, int upperValue) {
        // COMPARATIVE Mode
        handleComparativeStructuresSliderInteraction(lowerValue, upperValue);
    }

    private void handleComparativeStructuresSliderInteraction(int lowerValue, int upperValue) {
        int adjustedLowerValue = lowerValue - 1;

        // Get all structures with computed fluctuations
        List<Structure> structuresWithFluctuations = structureController.getStructures().stream()
                .filter(s -> {
                    Map<NMA, HashMap<Residue, Double>> fluctMap = nmaController.getFluctMapByStruct(s);
                    return fluctMap != null && !fluctMap.isEmpty();
                })
                .collect(Collectors.toList());

        // Update each structure's mode range
        for (Structure struct : structuresWithFluctuations) {
            nmaController.setModeRangeSliderComparativeFluctsValue(struct, lowerValue, upperValue);

            // Update the state for each structure
            /*GUIState updatedState = nmaController.getGuiStateByStruct(struct)
            .withModeRangeSliderValues(adjustedLowerValue, upperValue);
            nmaController.setGuiStateByStruct(updatedState, struct);*/
            // Update initial values for each structure
            initialLowerSliderValueMapByStruct.put(struct, lowerValue);
            initialUpperSliderValueMapByStruct.put(struct, upperValue);
        }

        final boolean isUniqueSliderSelection = adjustedLowerValue == upperValue;

        // Batch update UI
        SwingUtilities.invokeLater(() -> {
            nmaController.getAsyncStateHandler().signalStateChange();
            try {
                for (Structure struct : structuresWithFluctuations) {
                    if (isUniqueSliderSelection && nmaController.getActiveModeByStruct(struct) != null) {
                        nmaController.removeModeInActiveModeStructMap(struct, false);
                    }
                    updateNmaListSelFromSlider(struct, isUniqueSliderSelection);
                }
            } finally {
                nmaController.getAsyncStateHandler().signalStateStable();
            }
        });
    }

    private void updateNmaListSelFromSlider(Structure structure, boolean isUniqueSliderSelection) {
        nmaController.getAsyncStateHandler().signalStateChange();
        try {
            List<NMA> newModeList = loadModesFromSliderRange(structure);
            NMACombination activeCombination = nmaController.getActiveCombinationByStruct(structure);
            NMA activeMode = nmaController.getActiveModeByStruct(structure);

            boolean activeStateChanged = false;

            if (isUniqueSliderSelection) {
                // Handle unique slider selection case
                if (!newModeList.isEmpty()) {
                    NMA selectedMode = newModeList.get(0);
                    nmaController.setActiveModeByStruct(structure, selectedMode);
                    // Remove any active combination
                    nmaController.removeActiveCombination(structure, true);
                    activeStateChanged = true;
                }
            } else {
                // Handle normal slider range case
                if (activeCombination != null) {
                    activeStateChanged = updateActiveCombination(structure, newModeList, activeCombination);
                } else if (activeMode != null) {
                    activeStateChanged = updateActiveMode(structure, newModeList, activeMode);
                } else {
                    // No active combination or mode, create new combination or set active mode
                    activeStateChanged = nmaController.createNewActiveState(structure, newModeList);
                }
            }

            /*NMATopComponent ntc = (NMATopComponent) WindowManager.getDefault().findTopComponent(NMATopComponent.UNIQUE_NAME);
            if (ntc != null) {
            ntc.updateNmaListSelContent(structure, newModeList, activeStateChanged, isUniqueSliderSelection);
            }*/
        } finally {
            nmaController.getAsyncStateHandler().signalStateStable();
        }

        refresh();
    }

    private List<NMA> loadModesFromSliderRange(Structure structure) {
        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
        if (!nmaResult.isPresent()) {
            return Collections.emptyList();
        }

        List<NMA> nmaList = nmaResult.get().getNMAs().getNMAList();
        int totalModes = nmaList.size();

        // Calculate bounded indices
        int lowerValue = Math.min(getModeRangeSliderValueLower() - 1, totalModes - 1);
        int upperValue = Math.min(getModeRangeSliderValueUpper(), totalModes);

        // Ensure valid range
        if (lowerValue < 0) {
            lowerValue = 0;
        }
        if (upperValue <= lowerValue) {
            upperValue = lowerValue + 1;
        }

        // Final bounds check
        if (lowerValue >= totalModes) {
            return Collections.emptyList();
        }

        return new ArrayList<>(nmaList.subList(lowerValue, upperValue));
    }

    public int getModeRangeSliderValueLower() {
        return ((int) this.modeRangeSlider.getLowerValue());
    }

    public int getModeRangeSliderValueUpper() {
        return ((int) this.modeRangeSlider.getUpperValue());
    }

    private boolean updateActiveCombination(Structure structure, List<NMA> newModeList, NMACombination activeCombination) {
        // Convert lists to sets for easier comparison
        Set<NMA> currentSet = activeCombination.getNmaSet();
        Set<NMA> newSet = new LinkedHashSet<>(newModeList);

        // Check if either:
        // 1. Some current modes are not in new range (need removal)
        // 2. Some modes in new range are not in current set (need addition)
        boolean needsUpdate = !currentSet.containsAll(newSet) || !newSet.containsAll(currentSet);

        if (needsUpdate) {
            // Create updated set from new mode list
            LinkedHashSet<NMA> updatedSet = new LinkedHashSet<>(newModeList);

            if (updatedSet.size() >= 2) {
                NMACombination newCombination = new NMACombination(
                        nmaController.generateNMACombinationId(),
                        updatedSet,
                        activeCombination.getColor()
                );
                nmaController.setActiveCombinationByStruct(structure, newCombination, true, false);
            } else if (updatedSet.size() == 1) {
                NMA singleNMA = updatedSet.iterator().next();
                nmaController.setActiveModeByStruct(structure, singleNMA);
                nmaController.removeActiveCombination(structure, true);
            } else {
                nmaController.removeActiveCombination(structure, true);
                nmaController.removeModeInActiveModeStructMap(structure, false);
            }
            return true;
        }
        return false;
    }

    private boolean updateActiveMode(Structure structure, List<NMA> newModeList, NMA activeMode) {
        int lowerBound = getModeRangeSliderValueLower() - 1;
        int upperBound = getModeRangeSliderValueUpper() - 1;
        int activeModeNumber = activeMode.getNumber();

        boolean activeModeRemoved = false;

        // Check if active mode is outside the slider range
        if (activeModeNumber < lowerBound || activeModeNumber > upperBound) {
            // Active mode is now out of range
            nmaController.removeModeInActiveModeStructMap(structure, false);
            activeModeRemoved = true;
        } else if (!newModeList.contains(activeMode)) {
            // Active mode is not in the new mode list
            nmaController.removeModeInActiveModeStructMap(structure, true);
            activeModeRemoved = true;
        }

        if (activeModeRemoved) {
            // Decide what to do next based on newModeList
            if (newModeList.size() >= 2) {
                // Create a new NMACombination with the new modes
                NMACombination newCombination = new NMACombination(
                        nmaController.generateNMACombinationId(),
                        new LinkedHashSet<>(newModeList),
                        Color.MAGENTA // Or another default color
                );
                nmaController.setActiveCombinationByStruct(structure, newCombination, true, false);
            } else if (newModeList.size() == 1) {
                // Only one mode available, set it as the active mode
                NMA newActiveMode = newModeList.get(0);
                nmaController.setActiveModeByStruct(structure, newActiveMode);
                // Remove any active combination
                nmaController.removeActiveCombination(structure, true);
            } else {
                // No modes available, remove both active mode and combination
                nmaController.removeActiveCombination(structure, true);
                nmaController.removeModeInActiveModeStructMap(structure, false);
            }
            return true; // Active state changed
        }

        return false; // Active mode remains the same
    }

    /**
     * Resets all container panels and disables all GUI components.
     */
    private void refreshGUI() {
        // window title with current structure is cleared
        setWindowTitle(null);

        // comparativeMode
        allStructModeSelPanel.setVisible(comparativeMode);

        revalidate();
        setGUIEnabled(false);
    }

    private void setGUIEnabled(boolean enabled) {
        Structure activeStructure = getSelectedStructure();
        List<String> chainIdentifiers;
        List<String> initialChains;

        // Update other controls
        if (nmaController.getSelectedStructuresFromFirst() != null
                && comparativeToggleButton != null && structuralAlignmentToggleButton != null
                && alignStructuresJButton != null) {
            boolean multipleSlectedStructures = nmaController.getSelectedStructuresFromFirst().size() > 1;
            boolean multipleStructures = structureController.getStructureCount() > 1;

            structuralAlignmentToggleButton.setEnabled(
                    (nmaController.getReturnAlignment() != null
                    && !nmaController.getReturnAlignment().isEmpty()
                    && multipleStructures)
                    || structuralAlignmentToggleButton.isSelected()
            );

            comparativeToggleButton.setEnabled(
                    (multipleStructures && nmaController.getFluctMapByStruct().size() > 1)
                    || comparativeToggleButton.isSelected()
            );

            alignStructuresJButton.setEnabled(
                    multipleSlectedStructures && nmaController.isAlignmentButtonActivable()
            );

            newSelectionButton.setEnabled(
                    selectionController.getSelections().size() >= 1
                    && structureController.getStructureCount() >= 1
                    && fluctuationPanel1.globalSelection == null
            );
        }

        if (nmaController.isComparativeModeFlucts) {
            // In comparative mode, get chains from all structures regardless of selection
            chainIdentifiers = structureController.getStructures().stream()
                    .flatMap(struct -> struct.getChains().stream())
                    .map(Chain::getIdentifier)
                    .distinct()
                    .filter(c -> {
                        // Filter chains that have computed modes for ANY structure
                        return structureController.getStructures().stream()
                                .anyMatch(s -> {
                                    List<String> computedChains = nmaController.getTempComputedForChainListByStruct(s);
                                    return computedChains != null && computedChains.contains(c);
                                });
                    })
                    .collect(Collectors.toList());

            initialChains = chainIdentifiers.isEmpty() ? Collections.emptyList() : chainIdentifiers;

            // Enable if ANY structure has computed fluctuations
            boolean hasComputedFluctuations = structureController.getStructures().stream()
                    .anyMatch(s -> {
                        Map<NMA, HashMap<Residue, Double>> fluctMap = nmaController.getFluctMapByStruct(s);
                        return fluctMap != null && !fluctMap.isEmpty();
                    });
            multiSelectComboBox1.setEnabled(hasComputedFluctuations);

            // Mode Range Slider for comparative mode
            modeRangeSlider.setEnabled(hasComputedFluctuations);

            modeRangeLowerSpinner.setEnabled(hasComputedFluctuations);
            modeRangeUpperSpinner.setEnabled(hasComputedFluctuations);

        } else {
            // In single mode, we need a valid single structure selection
            if (activeStructure == null) {
                // No single structure selected, disable and clear the combo box
                multiSelectComboBox1.setItems(Collections.emptyList());
                multiSelectComboBox1.setSelectedItems(Collections.emptyList());
                multiSelectComboBox1.setEnabled(false);
                return;
            }

            // Get chains only for the active structure
            chainIdentifiers = activeStructure.getChains().stream()
                    .map(Chain::getIdentifier)
                    .filter(c -> {
                        List<String> computedChains = nmaController.getTempComputedForChainListByStruct(activeStructure);
                        return computedChains != null && computedChains.contains(c);
                    })
                    .collect(Collectors.toList());

            initialChains = chainIdentifiers.isEmpty() ? Collections.emptyList() : chainIdentifiers;

            // Enable only if active structure has computed fluctuations
            Map<NMA, HashMap<Residue, Double>> fluctMap = nmaController.getFluctMapByStruct(activeStructure);
            multiSelectComboBox1.setEnabled(fluctMap != null && !fluctMap.isEmpty());
        }

        // Update combo box items if they've changed
        if (!chainIdentifiers.equals(multiSelectComboBox1.getItems())) {
            multiSelectComboBox1.setItems(initialChains);
        }

        // Preserve valid selected items
        List<String> selectedItems = multiSelectComboBox1.getSelectedItems().stream()
                .filter(initialChains::contains)
                .collect(Collectors.toList());

        if (!selectedItems.isEmpty()) {
            multiSelectComboBox1.setSelectedItems(selectedItems);
        } else {
            multiSelectComboBox1.setSelectedItems(initialChains);
        }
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

            if (addingStructure == null || nmaController.getSelectedStructure() == null) {
                refresh();
                return;
            }

            if (!nmaController.isComparativeModeFlucts) {
                // Single structure mode - update max value for new structure
                setMaxModeValueToSliderAndLabel(addingStructure);
                initialLowerSliderValueMapByStruct.put(addingStructure, modeRangeSlider.getLowerValue());
                initialUpperSliderValueMapByStruct.put(addingStructure, modeRangeSlider.getUpperValue());
            } else {
                // Comparative mode - only refresh visuals for the newly active structure
                refresh();
            }

            repaint();
        });
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        // JB: moved from controller
        //setGUIEnabled(false, true);
        refresh();
    }

    @Override
    public void onComparativeModeActivated() {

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
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void onWorkspaceLoadStarted() {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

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

                SwingUtilities.invokeLater(() -> {
                    // Simply set the mode range slider values
                    modeRangeSlider.setUpperValue(upperValue);
                    modeRangeSlider.setLowerValue(lowerValue);
                });
            }
        }

        comparativeToggleButton.setSelected(nmaController.isComparativeModeFlucts());

        structuralAlignmentToggleButton.setSelected(nmaController.isStructuralAlignmentToggle());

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
                    nmaController.setModeRangeSliderComparativeFluctsValue(struct,
                            lowerValue, spinnerValue);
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
                    nmaController.setModeRangeSliderComparativeFluctsValue(activeStructure,
                            lowerValue, spinnerValue);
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
        }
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

                        // TODO?????
                        //actionSetWholeModeListFromSliderAsync(structure, false, false);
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
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void activeNMASetsChanged() {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void refreshNMAResultEvent(NMAEvent e) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public IDataType getDataType() {
        return null;
    }

    @Override
    public void onDatasetReplaced(IDataType visType, IDataset<? extends IDataItem_OLD> dataset) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void onFluctuationsChanged(Structure structures) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }
}
