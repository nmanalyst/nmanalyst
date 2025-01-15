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
import cz.caver.nma.renderer.NMAFluctuationListener;
import cz.caver.visualization.IDataType;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.workspace.WorkspaceStateListener;
import cz.visitlab.structure.controller.IStructureActivityListener;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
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

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(fluctuationPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(newSelectionButton)
                .addGap(27, 27, 27)
                .addComponent(jLabel1)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(multiSelectComboBox1, javax.swing.GroupLayout.PREFERRED_SIZE, 146, javax.swing.GroupLayout.PREFERRED_SIZE)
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
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(newSelectionButton)
                    .addComponent(comparativeToggleButton)
                    .addComponent(structuralAlignmentToggleButton)
                    .addComponent(alignStructuresJButton)
                    .addComponent(multiSelectComboBox1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel1))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(fluctuationPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, 360, Short.MAX_VALUE))
        );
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


    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton alignStructuresJButton;
    private javax.swing.JToggleButton comparativeToggleButton;
    private cz.caver.nma.gui.fluctuation.FluctuationPanel fluctuationPanel1;
    private javax.swing.JLabel jLabel1;
    private cz.caver.nma.gui.MultiSelectComboBox multiSelectComboBox1;
    private javax.swing.JButton newSelectionButton;
    private javax.swing.JToggleButton structuralAlignmentToggleButton;
    // End of variables declaration//GEN-END:variables

    /**
     * Resets all container panels and disables all GUI components.
     */
    private void refreshGUI() {
        // window title with current structure is cleared
        setWindowTitle(null);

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
        // isOpened() boolean if TopComponent is opened
        if (!isOpened()) {
            return;
        }

        // JB: moved from controller
        //setGUIEnabled(true, false);
        refresh();
        //refreshComboBoxes(true);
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
    public void onComparativeModeDeactivated() {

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
        comparativeToggleButton.setSelected(nmaController.isComparativeModeFlucts());

        structuralAlignmentToggleButton.setSelected(nmaController.isStructuralAlignmentToggle());
    }

    @Override
    public void onFluctuationsComputed(List<Structure> structureList) {
        if (structureList == null || structureList.isEmpty()) {
            return;
        }

        if (nmaController.isComparativeModeFlucts) {
            // In comparative mode, handle all structures
            handleComparativeModeFluctuations(structureList);
        } else {
            // In single mode, only handle the active structure
            Structure activeStructure = getSelectedStructure();
            if (activeStructure != null && structureList.contains(activeStructure)) {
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
        // refresh handles selection for the moment
        refresh();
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
