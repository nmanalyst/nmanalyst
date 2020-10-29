package cz.caver.gui.search;

import com.caversoft.core.gui.dialog.AbstractDialog;
import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.core.utilities.strings.StringUtilities;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.StructureHelper;
import com.caversoft.structure.controller.StructureActivityListener;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.SelectionListener;
import cz.caver.controller.selection.StructureSelection;
import cz.caver.renderer.util.CenteringUtils;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import javax.swing.JOptionPane;
import one.util.streamex.EntryStream;
import org.openide.util.Lookup;

/**
 * Search and remove dialog.
 * 
 * @author <a href="mailto:author07@nmanalyst.invalid">Ondřej Strnad</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class SearchDialog extends AbstractDialog implements StructureActivityListener,
        StructureListener, SelectionListener {
    
    private final SelectionController selectionController;
    private final StructureController structureController;
    
    private final String NOTHING = "";
    private final String ALL = "all";
    private final int NOTHING_INDEX = 0;
    private final int ALL_INDEX = 0;
    
    private SearchDialogType type = SearchDialogType.SELECT;
    
    private boolean structureComboBoxUpdating = false;
    private boolean chainComboBoxUpdating = false;
    
    /**
     * Creates new form SearchDialog
     */
    public SearchDialog(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        
        initComponents();

        selectionController = Lookup.getDefault().lookup(SelectionController.class);
        structureController = Lookup.getDefault().lookup(StructureController.class);

        selectionController.addSelectionListener(this);
        structureController.addStructureListener(this);
        structureController.addStructureActivityListener(this);

        setResizable(false);
        updateStructuresAndSelections();

        selectionComboBox.setVisible(false);
        selectionLabel.setVisible(false);
        //zoomButton.setVisible(false);
    }

    public void setType(SearchDialogType type) {
        this.type = type;
        switch (type) {
            case SELECT:
                selectButton.setText("Select");
                selectionPanel.setVisible(true);
                selectionComboBox.setVisible(false);
                selectionLabel.setVisible(false);
                List<GlobalSelection> active = selectionController.getActiveSelections();
                if (active.size() == 1) {
                    toSelectionComboBox.setSelectedItem(active.get(0).getName());
                    addToSelectionButton.setSelected(true);
                    toSelectionComboBox.setEnabled(true);
                    clearSelectionButton.setEnabled(true);
                } else {
                    createSelectionButton.setSelected(true);
                }
                break;
            case DELETE:
                selectButton.setText("Remove");
                selectionPanel.setVisible(false);
                selectionComboBox.setVisible(true);
                selectionLabel.setVisible(true);
                break;
        }
        pack();
        setLocationRelativeTo(getOwner());
    }
    
    private void performAction(boolean zoom) {
        String structureName = (String) structureComboBox.getSelectedItem();
        
        List<Structure> structures = Collections.emptyList();
        if (structureName.equals(ALL)) {
            structures = structureController.getStructures();
        } else {
            Structure structure = structureController.getStructure(structureName);
            if (structure != null) {
                structures = Collections.singletonList(structure);
            }
        }

        if (structures.isEmpty()) {
            return;
        }

        String selectionName = (String) selectionComboBox.getSelectedItem();
        GlobalSelection sel = null;
        
        // selections are visible only when removing
        if (type == SearchDialogType.DELETE && !selectionName.isEmpty()) {
            sel = selectionController.getSelection(selectionName);

            // remove all selected elements
            if (!zoom) {
                Map<Structure, Set<Atom>> elements = EntryStream.of(sel.getStructureSelections())
                        .mapValues(StructureSelection::getAllAtoms)
                        .toMap();
                
                // remove whole structures first
                if (!askRemoveStructures(elements)) {
                    // cancelled
                    return;
                }
                
                if (!elements.isEmpty()) {
                    RemoveHelper.remove(elements);
                }
                
                // remove selection
                selectionController.removeSelection(sel);

                // update the combobox with listed selections
                updateStructuresAndSelections();

                return;
            }
        }

        Set<String> chainIdefs = new HashSet<>();
        String chainIdef = (String) chainComboBox.getSelectedItem();
        if (chainIdef.equals(ALL)) {
            // collect all chain identifiers from selected structures
            for (Structure s : structures) {
                for (Chain ch : s.getChains()) {
                    chainIdefs.add(ch.getIdentifier());
                }
            }
        } else {
            chainIdefs.add(chainIdef);
        }

        String residIdefs = residuesTextBox.getText();
        String atomIdefs = atomsTextBox.getText();

        if (sel != null) {
            for (Atom a : sel.getAtoms()) {
                atomIdefs += "," + a.getSerialNumber();
            }
        }
        
        if (zoom) {
            performZoom(structures, chainIdefs, residIdefs, atomIdefs);
        } else {
            switch (type) {
                case DELETE:
                    performDelete(structures, chainIdefs, residIdefs, atomIdefs);
                    break;
                case SELECT:
                    performSelection(structures, chainIdefs, residIdefs, atomIdefs);
                    break;
            }
        }
    }

    /**
     * Checks if all keys inserted by an user were found. Otherwise pops-up a
     * dialog with unused keys.
     *
     * @param foundIds
     * @param allIds
     * @return
     */
    private boolean checkResult(Set<String> foundIds, Set<String> allIds) {
        if (foundIds.isEmpty() && allIds.isEmpty()) {
            Dialogs.noItemSpecified(this);
            return false;
        }

        if (foundIds.size() != allIds.size()) {
            allIds.removeAll(foundIds);

            String info = StringUtilities.concat("&nbsp;<br />", allIds);
            if (allIds.size() > 1) {
                Dialogs.wereNotFound(info, this);
            } else {
                Dialogs.wasNotFound(info, this);
            }

            return false;
        }

        return true;
    }
    
    private boolean askRemoveStructures(Map<Structure, ? extends Set<? extends StructureElement>> elements) {
        // find structures that would be completely removed
        Set<Structure> remove = EntryStream.of(elements)
                .filterKeyValue((s, e) -> {
                    return s.getAtomCount() <= e.size(); // failsafe due to alternate locations
                }).keys().toSet();
        
        if (!remove.isEmpty()) {
            if (Dialogs.showYesNoConfirmDialog(this, "<html>You are about to remove all atoms from structure(s): "
                    + remove.stream().map(s -> s.getName()).collect(Collectors.joining(", ")) + ".<br/><br/>"
                    + "Do you want to proceed?", "Delete from Structure") == false) {
                // cancelled
                return false;
            }
            
            // remove structures first
            remove.forEach(structureController::removeStructure);
            remove.forEach(elements::remove);
        }
        
        return true;
    }
    
    private void performDelete(List<Structure> structures, Set<String> chainIds, String sRes, String sAtm) {
        Set<String> found = new HashSet<>();
        Set<String> all = new HashSet<>();

        // elements are effectively atoms, see findStructureElements
        Map<Structure, Set<StructureElement>> elements
                = findStructureElements(structures, chainIds, sRes, sAtm, all, found);

        if (!checkResult(found, all)) {
            return;
        }
        
        // remove whole structures first
        if (!askRemoveStructures(elements)) {
            // cancelled
            return;
        }
        
        if (!elements.isEmpty()) {
            RemoveHelper.remove(elements);
        }

        // FIXME wanted empty selections might be also removed
        // remove empty selections if any
        selectionController.removeEmptySelections();
    }

    private void performZoom(List<Structure> structures, Set<String> chainIds, String sRes, String sAtm) {
        Set<String> found = new HashSet<>();
        Set<String> all = new HashSet<>();

        Map<Structure, Set<StructureElement>> elements
                = findStructureElements(structures, chainIds, sRes, sAtm, all, found);
        
        if (checkResult(found, all)) {
            Set<StructureElement> allElements = new HashSet<>();
            for (Set<StructureElement> se : elements.values()) {
                allElements.addAll(se);
            }
            CenteringUtils.centerStructureElements(allElements);
        }
    }
    
    private void performSelection(List<Structure> structures, Set<String> chainIds, String sRes, String sAtm) {
        Set<String> foundKeys = new HashSet<>();
        Set<String> allKeys = new HashSet<>();

        Map<Structure, Set<StructureElement>> elements
                = findStructureElements(structures, chainIds, sRes, sAtm, allKeys, foundKeys);

        if (checkResult(foundKeys, allKeys)) {
            // selection of found items
            GlobalSelection selection = null;
            if (!elements.isEmpty()) {
                if (createSelectionButton.isSelected()) {
                    // create new selection
                    int id = selectionController.getSelectionIdCounter();
                    String name = "Selection" + id;
                    selectionController.addSelection(name);
                    selection = selectionController.getSelection(name);
                } else {
                    String name = (String) toSelectionComboBox.getSelectedItem();
                    selection = selectionController.getSelection(name);
                }

                for (Set<StructureElement> se : elements.values()) {
                    selection.select(se);
                }
                selectionController.updateSelection(selection);
            }

            if (selection != null) {
                selectionController.activateSelection(selection);
            }
        }
    }
    
    /**
     * In fact, this method may return only atoms, but no other elements.
     * TODO returning residues and chains might be more efficient
     */
    private Map<Structure, Set<StructureElement>> findStructureElements(List<Structure> structures, Set<String> chainIds,
            String sRes, String sAtm, Set<String> allIdefs, Set<String> foundIdefs) {
        Map<Structure, Set<StructureElement>> elements = new HashMap<>();

        Set<String> atomIdefs = Arrays.stream(sAtm.split("\\s*,\\s*"))
                .filter(idef -> !idef.isEmpty())
                .collect(Collectors.toSet());
        
        Set<String> residueIdefs = Arrays.stream(sRes.split("\\s*,\\s*"))
                .filter(idef -> !idef.isEmpty())
                .collect(Collectors.toSet());
        
        allIdefs.addAll(atomIdefs);
        allIdefs.addAll(residueIdefs);
        
        // whole chains selection
        boolean chains = false;
        if (allIdefs.isEmpty()) {
            allIdefs.addAll(chainIds);
            chains = true;
        }
        
        for (Structure structure : structures) {
            if (chains) {
                // select whole chain(s)
                Set<StructureElement> chainAtoms = StructureHelper.findChains(structure, chainIds, foundIdefs).stream()
                        .flatMap(ch -> ch.getAtoms().stream())
                        .collect(Collectors.toSet());
                
                elements.put(structure, chainAtoms);
            } else {
                // find atoms
                Set<Atom> atoms = Collections.emptySet();
                if (!atomIdefs.isEmpty()) {
                    atoms = StructureHelper.findAtoms(structure, chainIds, atomIdefs, foundIdefs).stream()
                            .filter(a -> chainIds.contains(a.getChain().getIdentifier()))
                            .collect(Collectors.toSet());
                }

                // find residue atoms
                Set<Atom> residueAtoms = new HashSet<>();
                if (!residueIdefs.isEmpty()) {
                    Set<Residue> residues = StructureHelper.findResidues(structure, chainIds, residueIdefs, foundIdefs).stream()
                            .filter(r -> chainIds.contains(r.getChain().getIdentifier()))
                            .collect(Collectors.toSet());

                    for (Residue r : residues) {
                        residueAtoms.addAll(r.getAtoms());
                    }
                }

                Set<StructureElement> structureElements = new HashSet<>();
                if (!atoms.isEmpty() && !residueAtoms.isEmpty()) {
                    // keep only atoms that are cointained also in residues (AND)
                    for (Atom a : atoms) {
                        if (residueAtoms.contains(a)) {
                            structureElements.add(a);
                        }
                    }
                } else {
                    // add either atoms or residues
                    structureElements.addAll(atoms);
                    structureElements.addAll(residueAtoms);
                }

                elements.put(structure, structureElements);
            }
        }

        return elements;
    }
    
    private void updateStructuresAndSelections() {
        boolean hasStructures = !structureController.getStructures().isEmpty();
        Object activeItem = structureComboBox.getSelectedItem();

        structureComboBoxUpdating = true;
        structureComboBox.removeAllItems();
        if (hasStructures) {
            structureComboBox.addItem(ALL);
            for (Structure struct : structureController.getStructures()) {
                structureComboBox.addItem(struct.getName());
            }
        }
        structureComboBoxUpdating = false;

        if (structureController.getActiveStructures().size() == 1) {
            String name = structureController.getFirstActiveStructure().getName();
            structureComboBox.setSelectedItem(name);
        } else if (hasStructures) {
            structureComboBox.setSelectedIndex(0);
        }
        
        updateChains((String) structureComboBox.getSelectedItem());

        // update all selections
        selectionComboBox.removeAllItems();
        selectionComboBox.addItem(NOTHING);
        toSelectionComboBox.removeAllItems();
        for (GlobalSelection selection : selectionController.getSelections()) {
            selectionComboBox.addItem(selection.getName());
            toSelectionComboBox.addItem(selection.getName());
        }
        
        setGUIEnabled(hasStructures);

        if (activeItem != null) {
            for (int i = 0; i < structureComboBox.getItemCount(); i++) {
                if (structureComboBox.getItemAt(i).equals(activeItem)) {
                    structureComboBox.setSelectedIndex(i);
                    break;
                }
            }
        }
    }

    private void updateChains(String structureName) {
        chainComboBox.removeAllItems();

        List<Structure> structures = Collections.emptyList();
        if (structureName != null) {
            if (structureName.equals(ALL)) {
                structures = structureController.getStructures();
            } else {
                Structure structure = structureController.getStructure(structureName);
                if (structure != null) {
                    structures = Collections.singletonList(structure);
                }
            }
        }
        
        Set<String> chainIds = new TreeSet<>();
        for (Structure structure : structures) {
            for (Chain ch : structure.getChains()) {
                chainIds.add(ch.getIdentifier());
            }
        }
        
        chainComboBoxUpdating = true;
        if (!chainIds.isEmpty()) {
            chainComboBox.addItem(ALL);
            for (String name : chainIds) {
                chainComboBox.addItem(name);
            }
        }
        chainComboBoxUpdating = false;
    }

    private void setGUIEnabled(boolean enabled) {
        selectionComboBox.setEnabled(enabled);
        structureComboBox.setEnabled(enabled);
        chainComboBox.setEnabled(enabled);
        residuesTextBox.setEditable(enabled);
        atomsTextBox.setEditable(enabled);
        
        boolean hasSelections = !selectionController.getSelections().isEmpty();
        createSelectionButton.setEnabled(enabled);
        if (!hasSelections) {
            createSelectionButton.setSelected(true);
        }
        addToSelectionButton.setEnabled(enabled && hasSelections);
        toSelectionComboBox.setEnabled(enabled && addToSelectionButton.isSelected());
        clearSelectionButton.setEnabled(enabled && addToSelectionButton.isSelected());
        
        zoomButton.setEnabled(enabled);
        selectButton.setEnabled(enabled);
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        selectionButtonGroup = new javax.swing.ButtonGroup();
        structureLabel = new javax.swing.JLabel();
        chainLabel = new javax.swing.JLabel();
        atomsLabel = new javax.swing.JLabel();
        structureComboBox = new javax.swing.JComboBox<String>();
        selectionComboBox = new javax.swing.JComboBox<String>();
        closeButton = new javax.swing.JButton();
        selectButton = new javax.swing.JButton();
        zoomButton = new javax.swing.JButton();
        residuesTextBox = new javax.swing.JTextField();
        atomsTextBox = new javax.swing.JTextField();
        residuesLabel1 = new javax.swing.JLabel();
        chainComboBox = new javax.swing.JComboBox<String>();
        selectionLabel = new javax.swing.JLabel();
        selectionPanel = new javax.swing.JPanel();
        createSelectionButton = new javax.swing.JRadioButton();
        addToSelectionButton = new javax.swing.JRadioButton();
        toSelectionComboBox = new javax.swing.JComboBox<String>();
        clearSelectionButton = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowClosed(java.awt.event.WindowEvent evt) {
                formWindowClosed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(structureLabel, org.openide.util.NbBundle.getMessage(SearchDialog.class, "SearchDialog.structureLabel.text")); // NOI18N
        structureLabel.setMaximumSize(new java.awt.Dimension(34, 16));
        structureLabel.setMinimumSize(new java.awt.Dimension(34, 16));
        structureLabel.setPreferredSize(new java.awt.Dimension(34, 16));

        org.openide.awt.Mnemonics.setLocalizedText(chainLabel, org.openide.util.NbBundle.getMessage(SearchDialog.class, "SearchDialog.chainLabel.text")); // NOI18N
        chainLabel.setMaximumSize(new java.awt.Dimension(34, 16));
        chainLabel.setMinimumSize(new java.awt.Dimension(34, 16));
        chainLabel.setPreferredSize(new java.awt.Dimension(34, 16));

        org.openide.awt.Mnemonics.setLocalizedText(atomsLabel, org.openide.util.NbBundle.getMessage(SearchDialog.class, "SearchDialog.atomsLabel.text")); // NOI18N
        atomsLabel.setMaximumSize(new java.awt.Dimension(34, 16));
        atomsLabel.setMinimumSize(new java.awt.Dimension(34, 16));
        atomsLabel.setPreferredSize(new java.awt.Dimension(34, 16));

        structureComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                structureComboBoxActionPerformed(evt);
            }
        });

        selectionComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                selectionComboBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(closeButton, org.openide.util.NbBundle.getMessage(SearchDialog.class, "SearchDialog.closeButton.text")); // NOI18N
        closeButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                closeButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(selectButton, org.openide.util.NbBundle.getMessage(SearchDialog.class, "SearchDialog.selectButton.text")); // NOI18N
        selectButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                selectButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(zoomButton, org.openide.util.NbBundle.getMessage(SearchDialog.class, "SearchDialog.zoomButton.text")); // NOI18N
        zoomButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                zoomButtonActionPerformed(evt);
            }
        });

        residuesTextBox.setText(org.openide.util.NbBundle.getMessage(SearchDialog.class, "SearchDialog.residuesTextBox.text")); // NOI18N
        residuesTextBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                residuesTextBoxActionPerformed(evt);
            }
        });

        atomsTextBox.setText(org.openide.util.NbBundle.getMessage(SearchDialog.class, "SearchDialog.atomsTextBox.text")); // NOI18N
        atomsTextBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                atomsTextBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(residuesLabel1, org.openide.util.NbBundle.getMessage(SearchDialog.class, "SearchDialog.residuesLabel1.text")); // NOI18N
        residuesLabel1.setMaximumSize(new java.awt.Dimension(34, 16));
        residuesLabel1.setMinimumSize(new java.awt.Dimension(34, 16));
        residuesLabel1.setPreferredSize(new java.awt.Dimension(34, 16));

        chainComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                chainComboBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(selectionLabel, org.openide.util.NbBundle.getMessage(SearchDialog.class, "SearchDialog.selectionLabel.text")); // NOI18N
        selectionLabel.setMaximumSize(new java.awt.Dimension(34, 16));
        selectionLabel.setMinimumSize(new java.awt.Dimension(34, 16));
        selectionLabel.setPreferredSize(new java.awt.Dimension(34, 16));

        selectionPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createEtchedBorder(), org.openide.util.NbBundle.getMessage(SearchDialog.class, "SearchDialog.selectionPanel.border.title"))); // NOI18N

        selectionButtonGroup.add(createSelectionButton);
        org.openide.awt.Mnemonics.setLocalizedText(createSelectionButton, org.openide.util.NbBundle.getMessage(SearchDialog.class, "SearchDialog.createSelectionButton.text")); // NOI18N
        createSelectionButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                createSelectionButtonActionPerformed(evt);
            }
        });

        selectionButtonGroup.add(addToSelectionButton);
        org.openide.awt.Mnemonics.setLocalizedText(addToSelectionButton, org.openide.util.NbBundle.getMessage(SearchDialog.class, "SearchDialog.addToSelectionButton.text")); // NOI18N
        addToSelectionButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                addToSelectionButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(clearSelectionButton, org.openide.util.NbBundle.getMessage(SearchDialog.class, "SearchDialog.clearSelectionButton.text")); // NOI18N
        clearSelectionButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                clearSelectionButtonActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout selectionPanelLayout = new javax.swing.GroupLayout(selectionPanel);
        selectionPanel.setLayout(selectionPanelLayout);
        selectionPanelLayout.setHorizontalGroup(
            selectionPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(selectionPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(selectionPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(createSelectionButton)
                    .addComponent(addToSelectionButton)
                    .addComponent(toSelectionComboBox, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(clearSelectionButton)
                .addContainerGap())
        );
        selectionPanelLayout.setVerticalGroup(
            selectionPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(selectionPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(createSelectionButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(addToSelectionButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(selectionPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(toSelectionComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(clearSelectionButton))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(selectionPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                        .addComponent(zoomButton, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(selectButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(closeButton))
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(residuesLabel1, javax.swing.GroupLayout.PREFERRED_SIZE, 78, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(residuesTextBox))
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(atomsLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 78, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(atomsTextBox))
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(chainLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 78, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(selectionLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 78, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(structureLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 78, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(chainComboBox, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(selectionComboBox, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(structureComboBox, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(selectionLabel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(selectionComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(structureLabel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(structureComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(chainComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(chainLabel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(residuesTextBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(residuesLabel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(atomsLabel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(atomsTextBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(selectionPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(closeButton)
                    .addComponent(selectButton)
                    .addComponent(zoomButton))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void closeButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_closeButtonActionPerformed
        setVisible(false);
    }//GEN-LAST:event_closeButtonActionPerformed

    private void selectButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_selectButtonActionPerformed
        performAction(false);
    }//GEN-LAST:event_selectButtonActionPerformed

    private void structureComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_structureComboBoxActionPerformed
        if (structureComboBoxUpdating) {
            return;
        }
        if (type == SearchDialogType.DELETE) {
            // clear chosen selection if specific structure is selected
            if (structureComboBox.getSelectedIndex() >= ALL_INDEX) {
                selectionComboBox.setSelectedIndex(NOTHING_INDEX);
            }
        }
        updateChains((String) structureComboBox.getSelectedItem());
    }//GEN-LAST:event_structureComboBoxActionPerformed

    private void clearSelectionButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_clearSelectionButtonActionPerformed
        String name = (String) toSelectionComboBox.getSelectedItem();
        GlobalSelection selection = selectionController.getSelection(name);
        if (selection != null && !selection.isEmpty()) {
            // ask user whether to really clear selection
            int result = JOptionPane.showConfirmDialog(this,
                    "Are you sure you want to clear selection " + selection.getName() + "?",
                    "Clear selection", JOptionPane.YES_NO_OPTION);
            if (result == JOptionPane.YES_OPTION) {
                selection.clear();
                selectionController.updateSelection(selection);
            }
        }
    }//GEN-LAST:event_clearSelectionButtonActionPerformed

    private void zoomButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_zoomButtonActionPerformed
        performAction(true);
    }//GEN-LAST:event_zoomButtonActionPerformed

    private void selectionComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_selectionComboBoxActionPerformed
        boolean nothing = NOTHING.equals(selectionComboBox.getSelectedItem());
        boolean hasStructures = structureComboBox.getItemCount() > 0;
        residuesTextBox.setEditable(hasStructures && nothing);
        atomsTextBox.setEditable(hasStructures && nothing);
        // clear structure and chain combos to all if a selection was chosen
        if (!nothing && hasStructures && chainComboBox.getItemCount() > 0) {
            structureComboBoxUpdating = true;
            structureComboBox.setSelectedIndex(ALL_INDEX);
            structureComboBoxUpdating = false;
            chainComboBoxUpdating = true;
            chainComboBox.setSelectedIndex(ALL_INDEX);
            chainComboBoxUpdating = false;
        }
    }//GEN-LAST:event_selectionComboBoxActionPerformed

    private void residuesTextBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_residuesTextBoxActionPerformed
        if (!residuesTextBox.getText().isEmpty()) {
            selectionComboBox.setSelectedIndex(NOTHING_INDEX);
            selectionComboBox.setEnabled(true);
        } else {
            selectionComboBox.setEnabled(!atomsTextBox.getText().isEmpty());
        }
    }//GEN-LAST:event_residuesTextBoxActionPerformed

    private void atomsTextBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_atomsTextBoxActionPerformed
        if (!atomsTextBox.getText().isEmpty()) {
            selectionComboBox.setSelectedIndex(NOTHING_INDEX);
            selectionComboBox.setEnabled(true);
        } else {
            selectionComboBox.setEnabled(!residuesTextBox.getText().isEmpty());
        }
    }//GEN-LAST:event_atomsTextBoxActionPerformed

    private void chainComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_chainComboBoxActionPerformed
        if (chainComboBoxUpdating) {
            return;
        }
        if (type == SearchDialogType.DELETE) {
            // clear chosen selection if specific chain is selected
            if (chainComboBox.getSelectedIndex() >= ALL_INDEX) {
                selectionComboBox.setSelectedIndex(NOTHING_INDEX);
            }
        }
    }//GEN-LAST:event_chainComboBoxActionPerformed

    private void createSelectionButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_createSelectionButtonActionPerformed
        toSelectionComboBox.setEnabled(false);
        clearSelectionButton.setEnabled(false);
    }//GEN-LAST:event_createSelectionButtonActionPerformed

    private void addToSelectionButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_addToSelectionButtonActionPerformed
        toSelectionComboBox.setEnabled(true);
        clearSelectionButton.setEnabled(true);
    }//GEN-LAST:event_addToSelectionButtonActionPerformed

    private void formWindowClosed(java.awt.event.WindowEvent evt) {//GEN-FIRST:event_formWindowClosed
        selectionController.removeSelectionListener(this);
        structureController.removeStructureListener(this);
        structureController.removeStructureActivityListener(this);
    }//GEN-LAST:event_formWindowClosed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JRadioButton addToSelectionButton;
    private javax.swing.JLabel atomsLabel;
    private javax.swing.JTextField atomsTextBox;
    private javax.swing.JComboBox<String> chainComboBox;
    private javax.swing.JLabel chainLabel;
    private javax.swing.JButton clearSelectionButton;
    private javax.swing.JButton closeButton;
    private javax.swing.JRadioButton createSelectionButton;
    private javax.swing.JLabel residuesLabel1;
    private javax.swing.JTextField residuesTextBox;
    private javax.swing.JButton selectButton;
    private javax.swing.ButtonGroup selectionButtonGroup;
    private javax.swing.JComboBox<String> selectionComboBox;
    private javax.swing.JLabel selectionLabel;
    private javax.swing.JPanel selectionPanel;
    private javax.swing.JComboBox<String> structureComboBox;
    private javax.swing.JLabel structureLabel;
    private javax.swing.JComboBox<String> toSelectionComboBox;
    private javax.swing.JButton zoomButton;
    // End of variables declaration//GEN-END:variables

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        updateStructuresAndSelections();
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        updateStructuresAndSelections();
    }

    @Override
    public void structureAdded(StructureEvent e) {
        updateStructuresAndSelections();
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        updateStructuresAndSelections();
    }

    @Override
    public void structureChanged(StructureEvent e) {
        updateStructuresAndSelections();
    }

    @Override
    public void selectionAdded(GlobalSelection selection) {
        updateStructuresAndSelections();
    }

    @Override
    public void selectionRemoved(GlobalSelection selection) {
        updateStructuresAndSelections();
    }

    @Override
    public void selectionPropertiesChanged(GlobalSelection selection) {
        // nothing
    }
    
}
