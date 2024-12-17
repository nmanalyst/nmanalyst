package cz.caver.nma.gui.fluctuation;

import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.structure.primary.Chain;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionActivityListener;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.SelectionListener;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMAEvent;
import cz.caver.nma.NMAListener;
import cz.caver.nma.gui.GUIState;
import cz.caver.nma.renderer.NMAFluctuationListener;
import cz.caver.visualization.IDataType;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.workspace.WorkspaceStateListener;
import cz.visitlab.structure.controller.IStructureActivityListener;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Collectors;
import javax.swing.SwingUtilities;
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
            List<String> chainIdentifiers = getChainIdentifiers(structure);
            multiSelectComboBox1.setItems(chainIdentifiers);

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

        if (structure != null) {
            List<String> chainIds = structure.getChains().stream()
                    .map(Chain::getIdentifier)
                    .collect(Collectors.toList());
            List<String> filteredChainIds = chainIds.stream()
                    .filter(c -> {
                        if (nmaController.getTempComputedForChainListByStruct(structure) != null) {
                            return nmaController.getTempComputedForChainListByStruct(structure).contains(c);
                        } else {
                            return false;
                        }
                    }).collect(Collectors.toList());
            return filteredChainIds;
        }
        return Collections.emptyList();
    }

    private void onChainSelectionChanged(List<String> selectedChains) {
        // Update your GUI state and refresh the fluctuation graph
        Structure structure = getSelectedStructure();
        if (structure == null) {
            return;
        }

        // Update the state
        GUIState guiState = nmaController.getGuiStateByStruct(structure);
        if (guiState != null) {
            GUIState updatedState = guiState.withChainFluctuationsList(selectedChains);
            nmaController.setGuiStateByStruct(updatedState, structure);
        }

        // Update active chains
        List<Chain> structChains = structure.getChains().stream()
                .filter(c -> {
                    if (nmaController.getTempComputedForChainListByStruct(structure) != null) {
                        return nmaController.getTempComputedForChainListByStruct(structure).contains(c.getIdentifier());
                    } else {
                        return true;
                    }
                })
                .filter(c -> selectedChains.contains(c.getIdentifier()))
                .collect(Collectors.toList());
        nmaController.setActiveChainFluctuationsListByStruct(structure, structChains, true);

        // Refresh the fluctuation graph from event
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
    }//GEN-LAST:event_comparativeToggleButtonActionPerformed

    private void structuralAlignmentToggleButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_structuralAlignmentToggleButtonActionPerformed
        if (structuralAlignmentToggleButton.isSelected()) {
            nmaController.setIsStructuralAlignmentToggle(true);
        } else {
            nmaController.setIsStructuralAlignmentToggle(false);
        }
    }//GEN-LAST:event_structuralAlignmentToggleButtonActionPerformed

    private void alignStructuresJButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_alignStructuresJButtonActionPerformed
        List<Structure> structList = structureController.getStructures();
        if (structList.contains(null) || structList.size() <= 1) {
            return;
        }

        // Infom the controller that hte button state has changed
        Boolean currenButtonState = nmaController.isAlignStructuresToggleButtonState();
        nmaController.setAlignStructuresToggleButtonState(!currenButtonState);

        for (Iterator<Structure> it = structList.iterator(); it.hasNext();) {
            Structure struc = it.next();
            structureController.lockStructureRead(struc);
        }

        try {
            // Run mustang multiple structure alignment and the actual visual structure alignment
            nmaController.applyMustangMultipleStructureAlignment(structList)
                    .whenComplete((r, t) -> {
                        // either fnished or failed, re-enable all GUI components
                        WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true));
                    });
        } catch (Exception ex) {
            throw new NullPointerException(ex.getMessage());
        } finally {
            // TODO Better manage the exceptions?
            for (Iterator<Structure> it = structList.iterator(); it.hasNext();) {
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

        // Handle the chainFluctuationsList
        Structure structure = getSelectedStructure();
        if (structure != null) {
            List<String> chainIdentifiers = getChainIdentifiers(structure);
            List<String> initialChains = chainIdentifiers.isEmpty() ? Collections.emptyList() : chainIdentifiers;

            // Only update items if they have changed
            if (!chainIdentifiers.equals(multiSelectComboBox1.getItems())) {
                multiSelectComboBox1.setItems(initialChains);
            }

            // Preserve selected items that are still valid
            List<String> selectedItems = multiSelectComboBox1.getSelectedItems().stream()
                    .filter(initialChains::contains)
                    .collect(Collectors.toList());

            if (!selectedItems.isEmpty()) {
                multiSelectComboBox1.setSelectedItems(selectedItems);
            } else {
                // Optionally, select all items or leave it empty
                multiSelectComboBox1.setSelectedItems(initialChains);
            }
        }

        // Set the enabled state
        multiSelectComboBox1.setEnabled(nmaController.getFluctMapByStruct(structure) != null
        && !nmaController.getFluctMapByStruct(structure).isEmpty());

        if (comparativeToggleButton != null && structuralAlignmentToggleButton != null
                && alignStructuresJButton != null) {
            structuralAlignmentToggleButton.setEnabled((nmaController.getReturnAlignment() != null
                    && !nmaController.getReturnAlignment().isEmpty()
                    && structureController.getStructureCount() > 1) || structuralAlignmentToggleButton.isSelected());
            comparativeToggleButton.setEnabled((structureController.getStructureCount() > 1
                    && nmaController.getFluctMapByStruct().size() > 1) || comparativeToggleButton.isSelected());
            alignStructuresJButton.setEnabled(structureController.getStructureCount() > 1
                    && nmaController.isAlignmentButtonActivable());
            newSelectionButton.setEnabled(selectionController.getSelections().size() >= 1
                    && structureController.getStructureCount() >= 1
                    && fluctuationPanel1.globalSelection == null);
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
    public void onFluctuationsComputed(Structure structure) {
        if (structure != null) {
            List<String> chainIdentifiers = getChainIdentifiers(structure);
            List<String> initialChains = chainIdentifiers.isEmpty() ? Collections.emptyList() : chainIdentifiers;
            if (multiSelectComboBox1.getSelectedItems() != null) {
                multiSelectComboBox1.setSelectedItems(initialChains);
                onChainSelectionChanged(initialChains);
            }

            refresh();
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
