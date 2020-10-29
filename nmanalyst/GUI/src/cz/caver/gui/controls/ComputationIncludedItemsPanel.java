package cz.caver.gui.controls;

import caver.CalculationSettings;
import com.caversoft.caverapi.caver3.api.Caver3;
import com.caversoft.caverapi.caver3.api.Caver3Params;
import com.caversoft.color.Color;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionActivityListener;
import cz.caver.controller.selection.SelectionChangeListener;
import cz.caver.controller.selection.SelectionController;
import cz.caver.gui.tunnel.ResidueTypePanel;
import java.awt.Component;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.openide.util.Lookup;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class ComputationIncludedItemsPanel extends javax.swing.JPanel implements
        SelectionChangeListener, SelectionActivityListener {

    private final static String AA = "AA";
    private final static String HOH = "HOH";
    
    private final StructureController structureController;
    private final SelectionController selectionController;
    private final TunnelController tunnelController;
    private final Caver3Params caverParams;
    
    private boolean forceDetailedList = false;
    private boolean forceExcludedAtoms = false;
    
    /**
     * Creates new form ComputationIncludedItemsPanel
     */
    public ComputationIncludedItemsPanel() {
        initComponents();

        structureController = Lookup.getDefault().lookup(StructureController.class);
        selectionController = Lookup.getDefault().lookup(SelectionController.class);
        tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        
        // this checks are here due to NetBeans designer when designing TunnelTopComponent
        if (selectionController != null) {
            selectionController.addSelectionChangeListener(this);
            selectionController.addSelectionActivityListener(this);
        }
        caverParams = tunnelController != null ? tunnelController.getParams() : null;
    }

    public void updateSelected(Set<String> items) {
        for (int i = 0; i < includedResidueTypesPanel.getComponentCount(); i++) {
            ResidueTypePanel rti = (ResidueTypePanel) includedResidueTypesPanel.getComponent(i);
            if (items.contains(rti.getLabel())) {
                rti.setSelected(true);
            }
        }
    }

    /**
     * Determines, which residue types are included into channel computation and
     * refreshes them in the global CAVER 3 parameters.
     */
    public void updateIncludedExcludedResidues() {
        if (detailedListCheckBox.isSelected()) {
            // excluded mode
            ExcludedResidues er = getExcludedResiduesImpl();
            caverParams.setExcludedResidueTypes(er.residueTypes);
            caverParams.setExcludedResidues(er.residues);
        } else {
            // included mode
            Set<String> includedResidueTypes = new HashSet<>();
            for (int i = 0; i < includedResidueTypesPanel.getComponentCount(); i++) {
                ResidueTypePanel rti = (ResidueTypePanel) includedResidueTypesPanel.getComponent(i);
                if (rti.isSelected()) {
                    includedResidueTypes.add(rti.getLabel());
                }
            }
            // update included residue types GUI manually if needed
            boolean emptyBefore = caverParams.getIncludedResidueTypes().isEmpty();
            caverParams.setIncludedResidueTypes(includedResidueTypes);
            if (emptyBefore && includedResidueTypes.isEmpty()) {
                setIncludedResidueTypes(includedResidueTypes);
            }
        }
    }
    
    /**
     *
     * @param enabled
     */
    public void setGUIEnabled(boolean enabled) {
        includedResidueTypesLabel.setEnabled(enabled);
        detailedListCheckBox.setEnabled(enabled);
        excludeSelectionCheckBox.setEnabled(enabled);

        //includedResidueTypesPanel.removeAll();
        includedResidueTypesPanel.setEnabled(enabled);

        if (enabled) {
            includedResidueTypesPanel.setBackground(Color.white);
        } else {
            includedResidueTypesPanel.setBackground(Color.LIGHT_GRAY);
        }

        for (int i = 0; i < includedResidueTypesPanel.getComponentCount(); i++) {
            includedResidueTypesPanel.getComponent(i).setEnabled(enabled);
        }
    }

    public void clear() {
        includedResidueTypesPanel.removeAll();
    }

    /**
     * Checks, if residue type with given label is already present.
     *
     * @param label
     * @return
     */
    private ResidueTypePanel getResidueTypePanel(String label) {
        for (int i = 0; i < includedResidueTypesPanel.getComponentCount(); i++) {
            ResidueTypePanel rti = (ResidueTypePanel) includedResidueTypesPanel.getComponent(i);
            if (rti.getLabel().equals(label)) {
                return rti;
            }
        }
        return null;
    }

    /**
     * Returns currently selected structure for channel computation.
     *
     * @return
     */
    private Structure getSelectedStructure() {
        if (structureController.getActiveStructureCount() != 1) {
            return null;
        }
        return structureController.getFirstActiveStructure();
    }
    
    /**
     * Gets selected residue type names.
     *
     * @return
     */
    public Set<String> getIncludedResidueTypes() {
        Set<String> items = new LinkedHashSet<>();

        // detailed list = ligands + residues (HOH, A:25, ...)
        if (!detailedListCheckBox.isSelected()) {
            for (Component component : includedResidueTypesPanel.getComponents()) {
                ResidueTypePanel rtp = ((ResidueTypePanel) component);

                if (rtp.isSelected()) {
                    items.add(rtp.getIdef());
                }
            }
        }

        return items;
    }

    /**
     * Sets selected residue type names.
     * 
     * @param residueTypes 
     */
    public void setIncludedResidueTypes(Set<String> residueTypes) {
        if (forceDetailedList) {
            return;
        }
        
        // switch to not detailed selection
        if (detailedListCheckBox.isSelected()) {
            detailedListCheckBox.setSelected(false);
            switchResidueTypeItems();
        }
        
        // select included residue types, deselect others
        for (Component component : includedResidueTypesPanel.getComponents()) {
            ResidueTypePanel rtp = ((ResidueTypePanel) component);
            boolean selected = residueTypes.contains(rtp.getLabel());
            rtp.setSelected(selected);
        }
    }
    
    public Set<String> getExcludedResidueTypes() {
        return getExcludedResiduesImpl().residueTypes;
    }

    public void setExcludedResidueTypes(Set<String> residueTypeIdefs) {
        Structure structure = getSelectedStructure();
        
        if (!detailedListCheckBox.isSelected()) {
            // non-detailed selection
            for (Component component : includedResidueTypesPanel.getComponents()) {
                ResidueTypePanel rtp = ((ResidueTypePanel) component);
                boolean selected = !residueTypeIdefs.contains(rtp.getIdef());
                rtp.setSelected(selected);
            }
            return;
        }
        
        // get already excluded residues
        Set<String> excludedResidues = getExcludedResidues();
        Set<String> residues = new HashSet<>();
        
        // exclude residues by type
        for (Residue r : structure.getResidues()) {
            String type = getResidueType(r);
            if (residueTypeIdefs.contains(type)) {
                residues.add(r.getChainSequenceIdef());
            }
        }
        
        // exclude residues by identifier
        residues.addAll(excludedResidues);
        
        // select included, deselect exluded
        for (Component component : includedResidueTypesPanel.getComponents()) {
            ResidueTypePanel rtp = ((ResidueTypePanel) component);
            boolean selected = !residues.contains(rtp.getIdef());
            rtp.setSelected(selected);
        }
        
        // switch back to non-detailed selection if there are no excluded residues
//        if (excludedResidues.isEmpty() && detailedListCheckBox.isSelected()) {
//            detailedListCheckBox.setSelected(false);
//            refreshResidueTypeItems();
//        }
    }
    
    public Set<String> getExcludedResidues() {
        return getExcludedResiduesImpl().residues;
    }
    
    public void setExcludedResidues(Set<String> residueIdefs) {
        // switch to detailed selection
        if (!residueIdefs.isEmpty() && !detailedListCheckBox.isSelected()) {
            detailedListCheckBox.setSelected(true);
            switchResidueTypeItems();
        }
        
        Structure structure = getSelectedStructure();
        
        // get already excluded residue types
        Set<String> excludedTypes = getExcludedResidueTypes();
        Set<String> residues = new HashSet<>();
        
        // exclude residues by type
        for (Residue r : structure.getResidues()) {
            String type = getResidueType(r);
            if (excludedTypes.contains(type)) {
                residues.add(r.getChainSequenceIdef());
            }
        }
        
        // exclude residues by identifier
        for (String idef : residueIdefs) {
            Set<Residue> found = structure.findResidues(idef);
            for (Residue f : found) {
                residues.add(f.getChainSequenceIdef());
            }
        }
        
        // select included, deselect exluded
        for (Component component : includedResidueTypesPanel.getComponents()) {
            ResidueTypePanel rtp = ((ResidueTypePanel) component);
            boolean selected = !residues.contains(rtp.getIdef());
            rtp.setSelected(selected);
        }
        
        // switch back to non-detailed selection if there are no excluded residues
        Set<String> excludedResidues = getExcludedResidues();
        if (excludedResidues.isEmpty() && detailedListCheckBox.isSelected()) {
            detailedListCheckBox.setSelected(false);
            switchResidueTypeItems();
        }
    }

    public Set<Integer> getExcludedAtoms() {
        Set<Integer> items = new TreeSet<>();

        if (excludeSelectionCheckBox.isSelected()) {
            List<GlobalSelection> selections = selectionController.getActiveSelections();

            for (GlobalSelection sel : selections) {
                for (Atom a : sel.getAtoms()) {
                    items.add(a.getSerialNumber());
                }
            }
        }

        return items;
    }

    public void setExcludedAtoms(Set<String> atomIdefs) {
        if (atomIdefs.isEmpty()) {
            // clear excluded atoms
            excludeSelectionCheckBox.setSelected(forceExcludedAtoms);
            return;
        }
        
        Set<String> prevAtomIdefs = getExcludedAtoms().stream()
                .map(i -> i.toString()).collect(Collectors.toSet());
        if (atomIdefs.equals(prevAtomIdefs)) {
            // the GUI should not change
            return;
        }
        
        // enable exclusion using active selections
        excludeSelectionCheckBox.setSelected(true);
        
        // find atoms
        Structure structure = getSelectedStructure();
        Set<Atom> atoms = new HashSet<>();
        for (String idef : atomIdefs) {
            Set<Atom> found = structure.findAtoms(idef);
            atoms.addAll(found);
        }
        
        // add selection and activate it        
        GlobalSelection gs = selectionController.addSelection("Excluded atoms (" + structure.getName() + ")");
        gs.select(atoms);
        
        selectionController.updateSelection(gs);
        selectionController.clearActiveSelections();
        selectionController.activateSelection(gs);
    }
    
    /**
     * Refreshes residue items included in tunnel computation.
     */
    public void refreshResidueTypeItems() {
        boolean reload = includedResidueTypesPanel.getComponentCount() == 0;
        
        refreshResidueTypeItems(false);
        
        if (reload) {
            // reload included residue types from global CAVER 3 parameters
            if (caverParams.getExcludedResidues().isEmpty()) {
                setIncludedResidueTypes(caverParams.getIncludedResidueTypes());
            } else {
                setExcludedResidueTypes(caverParams.getExcludedResidueTypes());
                setExcludedResidues(caverParams.getExcludedResidues());
            }
            Set<String> excludedAtomIdefs = caverParams.getExcludedAtoms().stream()
                    .map(a -> Integer.toString(a))
                    .collect(Collectors.toSet());
            setExcludedAtoms(excludedAtomIdefs);
        } else if (getSelectedStructure() != null) {
            // update global CAVER 3 parameters
            updateIncludedExcludedResidues();
        }
    }
    
    private void switchResidueTypeItems() {
        refreshResidueTypeItems(true);
    }
    
    /**
     * Determines residue items included into channel computation.
     * 
     * @param considerPrevious whether to consider previously checked items. Use
     * when switching residue type mode to residue mode
     */
    public void refreshResidueTypeItems(boolean considerPrevious) {
        Set<String> previouslyCheckedItems = new HashSet<>();

        if (considerPrevious) {
            for (Component comp : includedResidueTypesPanel.getComponents()) {
                ResidueTypePanel item = (ResidueTypePanel) comp;
                if (item.isSelected()) {
                    previouslyCheckedItems.add(item.getLabel());
                }
            }
        }

        // all previous residue type items are removed
        includedResidueTypesPanel.removeAll();
        // if water residues are present in the structure
        if (getSelectedStructure() == null) {
            includedResidueTypesPanel.revalidate();
            includedResidueTypesPanel.repaint();
            return;
        }

        if (detailedListCheckBox.isSelected()) {
            for (Residue r : getSelectedStructure().getResidues()) {
                String idef = Caver3.getResidueUILabel(r);
                String type = getResidueType(r);
                
                boolean selected = previouslyCheckedItems.contains(type);

                includedResidueTypesPanel.add(new ResidueTypePanel(this, idef, selected, r.getChainSequenceIdef(), r.getIdentifier()));
            }
        } else {
            boolean selected;
            if (getSelectedStructure().getWaterResidueCount() > 0) {
                selected = caverParams.getIncludedResidueTypes().contains(HOH);

                if (!previouslyCheckedItems.isEmpty()) {
                    selected = true;
                    for (Residue r : getSelectedStructure().getWaterResidues()) {
                        if (!previouslyCheckedItems.contains(Caver3.getResidueUILabel(r))) {
                            selected = false;
                            break;
                        }
                    }
                }

                includedResidueTypesPanel.add(new ResidueTypePanel(this, HOH, selected, HOH, null));
            }

            // if amino acids are present in the getSelectedStructure()
            if (getSelectedStructure().getAminoAcidResidueCount() > 0) {
                // detailed specification of residues
                selected = caverParams.getIncludedResidueTypes().contains(AA);
                
                if (!previouslyCheckedItems.isEmpty()) {
                    selected = true;
                    for (Residue r : getSelectedStructure().getResidues()) {
                        if (CalculationSettings.SHORT_NAMES.contains(r.getIdentifier().toUpperCase())) {
                            if (!previouslyCheckedItems.contains(Caver3.getResidueUILabel(r))) {
                                selected = false;
                                break;
                            }
                        }
                    }
                }
                
                includedResidueTypesPanel.add(new ResidueTypePanel(this, AA, selected, AA, null));

                // find all non-standard residues (from ALL_SHORT_NAMES - SHORT_NAMES)
                for (Residue r : getSelectedStructure().getResidues()) {
                    String label = r.getIdentifier().toUpperCase();
                    if (/*CalculationSettings.ALL_SHORT_NAMES.contains(label) // xjurc: FIXME FIXME FIXME
                            &&*/ !CalculationSettings.SHORT_NAMES.contains(label)
                            && getResidueTypePanel(label) == null) {
                        selected = previouslyCheckedItems.contains(label);
                        includedResidueTypesPanel.add(new ResidueTypePanel(this, label, selected, label, r.getIdentifier()));
                    }
                }
            }

            // if other residue types are present in the strucure
            // TODO refactor to be built from present residue types (Structure)
            if (getSelectedStructure().getResidueCount() > (getSelectedStructure().getAminoAcidResidueCount() + getSelectedStructure().getWaterResidueCount())) {
                for (Residue r : getSelectedStructure().getResidues()) {
                    // if residue is not found in data manager and is not already present in the panel, it is added
                    if (((r.isLigand()) || (!Chemistry.verifyResidue(r.getIdentifier())))) {
                        selected = caverParams.getIncludedResidueTypes().contains(r.getIdentifier());
                        if (!previouslyCheckedItems.isEmpty()) {
                            selected= true;
                            if (!previouslyCheckedItems.contains(Caver3.getResidueUILabel(r))) {
                                selected = false;
                            }
                        }

                        ResidueTypePanel item = getResidueTypePanel(r.getIdentifier());

                        if (item == null) {
                            includedResidueTypesPanel.add(new ResidueTypePanel(this, r.getIdentifier(), selected, r.getIdentifier().toUpperCase(), null));
                        } else {
                            // effectively does AND on selected properties
                            if (item.isSelected()) {
                                item.setSelected(selected);
                            }
                        }
                    }
                }
            }
        }

        includedResidueTypesPanel.revalidate();
        includedResidueTypesPanel.repaint();
    }
    
    private String getResidueType(Residue r) {
        String idef = r.getIdentifier().toUpperCase();
        if (r.isSolvent()) {
            return HOH;
        } else if (r.isLigand()) {
            return idef;
        } else if (r.isAminoAcid()) {
            if (/*CalculationSettings.ALL_SHORT_NAMES.contains(idef) // xjurc: FIXME FIXME FIXME
                    &&*/ !CalculationSettings.SHORT_NAMES.contains(idef)) {
                // special AA
                return idef;
            } else {
                return AA;
            }
        }
        return idef;
    }
    
    private ExcludedResidues getExcludedResiduesImpl() {
        if (!detailedListCheckBox.isSelected()) {
            // excluded by types only
            Set<String> types = new LinkedHashSet<>();
            for (Component component : includedResidueTypesPanel.getComponents()) {
                ResidueTypePanel rtp = ((ResidueTypePanel) component);
                if (!rtp.isSelected()) {
                    types.add(rtp.getIdef());
                }
            }
            return new ExcludedResidues(types, Collections.emptySet());
        }
        
        Structure structure = getSelectedStructure();
        
        // count all residues by their types
        Map<String, Integer> residueTypeCounts = new HashMap<>();
        for (Residue r : structure.getResidues()) {
            String type = getResidueType(r);
            int count = residueTypeCounts.getOrDefault(type, 0);
            residueTypeCounts.put(type, ++count);
        }
        
        // count excluded residues by types
        List<Residue> excludedResidues = new ArrayList<>();
        Map<String, Integer> excludedResidueTypeCounts = new HashMap<>();
        for (Component component : includedResidueTypesPanel.getComponents()) {
            ResidueTypePanel rtp = ((ResidueTypePanel) component);
            if (!rtp.isSelected()) {
                Residue r = structure.findResidue(rtp.getIdef());
                excludedResidues.add(r);
                // increment type count
                String type = getResidueType(r);
                int count = excludedResidueTypeCounts.getOrDefault(type, 0);
                excludedResidueTypeCounts.put(type, ++count);
            }
        }
        
        // determine excluded types
        Set<String> types = new LinkedHashSet<>();
        for (Map.Entry<String, Integer> rtc : residueTypeCounts.entrySet()) {
            int excludedCount = excludedResidueTypeCounts.getOrDefault(rtc.getKey(), 0);
            if (rtc.getValue() == excludedCount) {
                // all residues of type are excluded
                types.add(rtc.getKey());
            }
        }
        
        // determine remaining excluded residues
        Set<String> residues = new LinkedHashSet<>();
        for (Residue r : excludedResidues) {
            String type = getResidueType(r);
            if (!types.contains(type)) {
                residues.add(r.getChainSequenceIdef());
            }
        }
        
        return new ExcludedResidues(types, residues);
    }
    
    private static class ExcludedResidues {
        
        Set<String> residueTypes;
        Set<String> residues;

        public ExcludedResidues(Set<String> residueTypes, Set<String> residues) {
            this.residueTypes = residueTypes;
            this.residues = residues;
        }
        
    }

    @Override
    public void selectionElementsAdded(GlobalSelection selection, Collection<StructureElement> elements) {
        if (isGUIEnabled() && excludeSelectionCheckBox.isSelected()) {
            updateExcludedAtoms();
        }
    }

    @Override
    public void selectionElementsRemoved(GlobalSelection selection, Collection<StructureElement> elements) {
        if (isGUIEnabled() && excludeSelectionCheckBox.isSelected()) {
            updateExcludedAtoms();
        }
    }

    @Override
    public void selectionChanged(GlobalSelection selection) {
        if (isGUIEnabled() && excludeSelectionCheckBox.isSelected()) {
            updateExcludedAtoms();
        }
    }
    
    @Override
    public void activeSelectionsAdded(Collection<GlobalSelection> selections) {
        if (isGUIEnabled() && excludeSelectionCheckBox.isSelected()) {
            updateExcludedAtoms();
        }
    }

    @Override
    public void activeSelectionsRemoved(Collection<GlobalSelection> selections) {
        if (isGUIEnabled() && excludeSelectionCheckBox.isSelected()) {
            updateExcludedAtoms();
        }
    }
    
    private boolean isGUIEnabled() {
        return getSelectedStructure() != null;
    }
    
    private void updateExcludedAtoms() {
        forceExcludedAtoms = true;
        caverParams.setExcludedAtoms(getExcludedAtoms());
        forceExcludedAtoms = false;
    }
            
    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        includedResidueTypesLabel = new javax.swing.JLabel();
        detailedListCheckBox = new javax.swing.JCheckBox();
        excludeSelectionCheckBox = new javax.swing.JCheckBox();
        includedResidueTypesScrollPane = new javax.swing.JScrollPane();
        includedResidueTypesPanel = new javax.swing.JPanel();

        org.openide.awt.Mnemonics.setLocalizedText(includedResidueTypesLabel, org.openide.util.NbBundle.getMessage(ComputationIncludedItemsPanel.class, "ComputationIncludedItemsPanel.includedResidueTypesLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(detailedListCheckBox, org.openide.util.NbBundle.getMessage(ComputationIncludedItemsPanel.class, "ComputationIncludedItemsPanel.detailedListCheckBox.text")); // NOI18N
        detailedListCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                detailedListCheckBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(excludeSelectionCheckBox, org.openide.util.NbBundle.getMessage(ComputationIncludedItemsPanel.class, "ComputationIncludedItemsPanel.excludeSelectionCheckBox.text")); // NOI18N
        excludeSelectionCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                excludeSelectionCheckBoxActionPerformed(evt);
            }
        });

        includedResidueTypesScrollPane.setVerticalScrollBarPolicy(javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS);

        includedResidueTypesPanel.setBackground(new java.awt.Color(255, 255, 255));
        includedResidueTypesPanel.setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 2, 2, 2));
        includedResidueTypesPanel.setLayout(new javax.swing.BoxLayout(includedResidueTypesPanel, javax.swing.BoxLayout.Y_AXIS));
        includedResidueTypesScrollPane.setViewportView(includedResidueTypesPanel);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(includedResidueTypesLabel)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(detailedListCheckBox)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(excludeSelectionCheckBox))
                    .addComponent(includedResidueTypesScrollPane, javax.swing.GroupLayout.DEFAULT_SIZE, 353, Short.MAX_VALUE))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addGap(5, 5, 5)
                .addComponent(includedResidueTypesLabel)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(detailedListCheckBox)
                    .addComponent(excludeSelectionCheckBox))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(includedResidueTypesScrollPane, javax.swing.GroupLayout.DEFAULT_SIZE, 135, Short.MAX_VALUE)
                .addContainerGap())
        );
    }// </editor-fold>//GEN-END:initComponents

    private void detailedListCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_detailedListCheckBoxActionPerformed
        switchResidueTypeItems();
        forceDetailedList = detailedListCheckBox.isSelected();
        updateIncludedExcludedResidues();
        forceDetailedList = false;
    }//GEN-LAST:event_detailedListCheckBoxActionPerformed

    private void excludeSelectionCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_excludeSelectionCheckBoxActionPerformed
        caverParams.setExcludedAtoms(getExcludedAtoms());
    }//GEN-LAST:event_excludeSelectionCheckBoxActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JCheckBox detailedListCheckBox;
    private javax.swing.JCheckBox excludeSelectionCheckBox;
    private javax.swing.JLabel includedResidueTypesLabel;
    private javax.swing.JPanel includedResidueTypesPanel;
    private javax.swing.JScrollPane includedResidueTypesScrollPane;
    // End of variables declaration//GEN-END:variables
}
