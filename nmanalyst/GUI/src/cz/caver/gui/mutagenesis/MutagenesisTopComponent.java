package cz.caver.gui.mutagenesis;

import com.caversoft.color.Color;
import com.caversoft.console.command.CommandHelper;
import com.caversoft.core.gui.IconUtils;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.algorithm.mutagenesis.Mutation;
import cz.caver.controller.algorithm.mutagenesis.MutationController;
import cz.caver.controller.algorithm.mutagenesis.RotamerLibraryType;
import cz.caver.controller.algorithm.mutagenesis.RotamerType;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.SelectionHelper;
import cz.caver.controller.selection.SelectionListener;
import cz.caver.controller.sphereIntersection.IntersectionManager;
import cz.caver.gui.functions.Functions;
import cz.caver.gui.pick.StructureElementPickManager;
import cz.caver.gui.structure.sequence.SequenceTopComponent;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.StructureRenderingType;
import cz.caver.renderer.pick.PickManager;
import java.awt.Component;
import java.awt.event.ItemEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.DefaultComboBoxModel;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;
import cz.visitlab.structure.controller.IStructureActivityListener;

/**
 * Computing mutation dialog.
 */
//@ConvertAsProperties(dtd = "-//cz.caver.gui.mutagenesis//Mutagenesis//EN", autostore = false)
//@TopComponent.Description(preferredID = "MutagenesisTopComponent", iconBase = "resources/mutagenesis.png",
//        persistenceType = TopComponent.PERSISTENCE_ALWAYS)
//@TopComponent.Registration(mode = "settings", openAtStartup = false, position = 102)
//@ActionID(category = "Structure", id = "cz.caver.gui.mutagenesis.MutagenesisTopComponent")
//@ActionReference(path = "Menu/Structure", position = 3333)
//@TopComponent.OpenActionRegistration(displayName = "#CTL_MutagenesisAction", preferredID = "MutagenesisTopComponent")
@Messages({
    "CTL_MutagenesisAction=Mutagenesis",
    "CTL_MutagenesisTopComponent=Mutagenesis",
    "HINT_MutagenesisTopComponent=This is a Mutagenesis window"
})
public final class MutagenesisTopComponent extends TopComponent implements StructureListener,
        IStructureActivityListener, StructureModificationListener, SelectionListener {

    private static final String MUTATE_TEXT = "Mutate";
    private static final String RESET_TEXT = "Reset";
    private static final String UNKNOWN_RESIDUE = "(?)";
    
    private static final Pattern RESIDUE_ID_PATTERN = Pattern.compile("([a-zA-Z0-9]*[a-zA-Z0-9]:)?\\d+");
    
    private StructureController structureController;
    private SelectionController selectionController;
    private MutationController mutationController;
    private RenderManager renderManager;
    private PickManager pickManager;
    private IntersectionManager intersectionManager;
    
    private SequenceTopComponent seqTopComponent;
    /**
     * Combo box model for all loaded structures.
     */
    private Map<Structure, Map<Mutation, MutationPanel>> mutationPanels = new HashMap<>();
    private DefaultComboBoxModel<RotamerType> rotamerTypeComboBoxModel;
    private DefaultComboBoxModel<String> libraryComboBoxModel;
    private DefaultComboBoxModel<RotamerItem> rotamerComboBoxModel;
    private Structure selectedStructure;
    private Residue selectedResidue;
    private GlobalSelection selection;
    private Mutation mutation;
    // TODO zbavit to tohoto stavovyho zpusobu
    private boolean ignoreRotamerChangeFlag = false;

    public MutagenesisTopComponent() {
        initComponents();
        setName(Bundle.CTL_MutagenesisTopComponent());
        setToolTipText(Bundle.HINT_MutagenesisTopComponent());
//        putClientProperty(TopComponent.PROP_KEEP_PREFERRED_SIZE_WHEN_SLIDED_IN, Boolean.TRUE);

        structureController = Lookup.getDefault().lookup(StructureController.class);
        mutationController = Lookup.getDefault().lookup(MutationController.class);
        selectionController = Lookup.getDefault().lookup(SelectionController.class);
        renderManager = Lookup.getDefault().lookup(RenderManager.class);
        pickManager = Lookup.getDefault().lookup(PickManager.class);
        intersectionManager = Lookup.getDefault().lookup(IntersectionManager.class);
        
        seqTopComponent = (SequenceTopComponent) WindowManager.getDefault().findTopComponent("SequenceTopComponent");

        rotamerTypeComboBoxModel = (DefaultComboBoxModel<RotamerType>) rotamerTypeComboBox.getModel();
        libraryComboBoxModel = (DefaultComboBoxModel<String>) rotamerLibraryComboBox.getModel();
        rotamerComboBoxModel = (DefaultComboBoxModel<RotamerItem>) rotamerComboBox.getModel();

        structureController.addStructureListener(this);
        structureController.addStructureActivityListener(this);
        structureController.addStructureModificationListener(this);
        selectionController.addSelectionListener(this);

        // activate residue picker
        StructureElementPickManager sepm = Lookup.getDefault().lookup(StructureElementPickManager.class);
        sepm.addStructureElementPicker(residuePicker);
        
        // clear residue error
        residueNameLabel.setText(UNKNOWN_RESIDUE);
        setResiueError("", true);
        
        // init loading of smaller library
        mutationController.loadRPBSBackboneIndependentLibrary();

        // adding rotamer known libraries
        libraryComboBoxModel.addElement("Backbone Independent - RPBS (2003)");
        libraryComboBoxModel.addElement("Backbone Dependent - Dunbrack (2010)");

        // loading available rotamer types
        updateRotamerTypeComboBoxModel();
        rotamerTypeComboBox.setSelectedItem(null);

        // process all existing structures, see structureAdded(...) event
        structureController.getStructures().forEach(s -> {
            mutationPanels.put(s, new LinkedHashMap<>());
        });
        
        // initial enabling/disabling controls
        selectedStructure = structureController.getFirstActiveDataItem();
        if (selectedStructure == null) {
            setStructureMutationsGUIEnabled(false);
            setAddMutationGUIEnabled(false);
            dynamicsTipLabel.setVisible(false);
        } else {
            boolean dynamics = !selectedStructure.isDynamic();
            setStructureMutationsGUIEnabled(!dynamics);
            setSelectResidueGUIEnabled(!dynamics);
            // show/hide dynamics tip
            dynamicsTipLabel.setVisible(dynamics);
        }
    }
    
    /**
     * Enables/disables mutagenesis GUI.
     */
    private void setMutagenesisGUIEnabled(boolean enabled) {
        if (enabled) {
            loadMutations(selectedStructure);

            setStructureMutationsGUIEnabled(true);
            setSelectResidueGUIEnabled(true);

            setMutationControlsGUIEnabled(false);
            setRotamerControlsGUIEnabled(false);
            setSelectRotamerGUIEnabled(false);

            setMutationControlsBlank();
            setMutationInformationBlank();
            
            mutation = null;
        } else {
            mutationsPanel.removeAll();
            mutationsPanel.revalidate();
            mutationsPanel.repaint();

            setAddMutationGUIEnabled(false);
            setStructureMutationsGUIEnabled(false);

            setMutationInformationBlank();
            setMutationControlsBlank();

            rotamerComboBox.setSelectedItem(null);
            
            visualizationToggleButton.setSelected(false);
        }

        updateSphereCollisionsState();
    }

    /**
     * Enables/disables list of mutations in structure GUI.
     *
     * @param enabled
     */
    private void setStructureMutationsGUIEnabled(boolean enabled) {
        mutationsPanel.setEnabled(enabled);
        if (enabled) {
            mutationsPanel.setBackground(Color.white);
        } else {
            mutationsPanel.setBackground(Color.LIGHT_GRAY);
        }
        setRestoreAllButtonEnabled();
        setRestoreCheckedButtonEnabled();
    }

    /**
     * Enables/disables Remove all mutations from structure button.
     *
     * @param enabled
     */
    private void setRestoreAllButtonEnabled() {
        if (mutationsPanel.getComponents().length == 0) {
            restoreAllButton.setEnabled(false);
        } else {
            restoreAllButton.setEnabled(true);
        }
    }

    /**
     * Enables/disables Remove checked mutations from structure button.
     *
     * @param enabled
     */
    protected void setRestoreCheckedButtonEnabled() {
        restoreCheckedButton.setEnabled(false);
        if (restoreAllButton.isEnabled()) {
            for (Component c : mutationsPanel.getComponents()) {
                if (((MutationPanel) c).isChecked()) {
                    restoreCheckedButton.setEnabled(true);
                }
            }
        }
    }

    /**
     * Enables/disables adding new mutation GUI.
     *
     * @param enabled
     */
    private void setAddMutationGUIEnabled(boolean enabled) {
        setSelectResidueGUIEnabled(enabled);
        setSelectRotamerGUIEnabled(enabled);
        setRotamerControlsGUIEnabled(enabled);
        setMutationControlsGUIEnabled(enabled);
    }

    /**
     * Enables/disables picking residue for mutation GUI.
     *
     * @param enabled
     */
    private void setSelectResidueGUIEnabled(boolean enabled) {
        residueLabel.setEnabled(enabled);
        residuePicker.setEnabled(enabled);
        residueNameLabel.setEnabled(enabled);
        residueErrorLabel.setEnabled(enabled);
        validateButton.setEnabled(enabled);
    }

    /**
     * Enables/disables picking rotamer type for mutation GUI.
     *
     * @param enabled
     */
    private void setSelectRotamerGUIEnabled(boolean enabled) {
        rotamerTypeComboBox.setEnabled(enabled);
        rotamerTypeLabel.setEnabled(enabled);
        rotamerLibraryLabel.setEnabled(enabled);
        rotamerLibraryComboBox.setEnabled(enabled);
    }

    /**
     * Enables/disables rotamer controls GUI.
     *
     * @param enabled
     */
    private void setRotamerControlsGUIEnabled(boolean enabled) {
        rotamerLabel.setEnabled(enabled);
        rotamerComboBox.setEnabled(enabled);
        
        boolean hasPrevRotamer = rotamerComboBox.getSelectedIndex() > 0;
        boolean hasNextRotamer = rotamerComboBox.getSelectedIndex() < rotamerComboBox.getItemCount() - 1;
        prevRotamerButton.setEnabled(enabled && hasPrevRotamer);
        nextRotamerButton.setEnabled(enabled && hasNextRotamer);
        
        probabilityLabel.setEnabled(enabled);
        probabilityValueLabel.setEnabled(enabled);
        standardDeviationLabel.setEnabled(enabled);
        standardDeviationValueLabel.setEnabled(enabled);
        collisionScoreLabel.setEnabled(enabled);
        collisionScoreValueLabel.setEnabled(enabled);
    }

    /**
     * Fills rotamer combo box with available rotamers.
     */
    private void updateRotamerComboBoxModel() {
        if (mutation != null) {
            rotamerComboBoxModel.removeAllElements();

            List<RotamerItem> items = new ArrayList<>();
            for (int i = 0; i < mutation.getRotamersCount(); i++) {
                mutation.setRotamerIndex(i);
                mutation.mutateResidue();

                float probability = mutation.getProbability() * 100;
                float collisionPenalty = mutationController.getCollisionPenaltyScore(mutation);
                float standardDeviation = mutation.getStandardDeviation();

                RotamerItem item = new RotamerItem(mutation.getRotamer(i), i, probability, collisionPenalty, standardDeviation);
                items.add(item);
            }

            Collections.sort(items);
            Collections.reverse(items);

            for (RotamerItem item : items) {
                rotamerComboBoxModel.addElement(item);
            }

            rotamerComboBoxModel.setSelectedItem(items.get(0));
            
            refreshMutationInformation();
        }
    }

    /**
     * Enables/disables mutation controls GUI.
     *
     * @param enabled
     */
    private void setMutationControlsGUIEnabled(Boolean enabled) {
        cancelMutationButton.setEnabled(enabled);
        applyMutationButton.setEnabled(enabled);
    }

    /**
     * Returns currently selected rotamer type for mutation.
     *
     * @return
     */
    private RotamerType getSelectedRotamer() {
        return (RotamerType) rotamerTypeComboBoxModel.getSelectedItem();
    }

    private void setResiueError(String error, boolean valid) {
        if (!valid) {
            residueErrorLabel.setText(error);
        }
        residueErrorLabel.setVisible(!valid);
    }

    /**
     * Validates input string from text field for choosing residue.
     *
     * @return True if input is valid and residue was selected, false otherwise
     */
    private boolean validateInput() {
        selectedResidue = null;
        
        setResiueError("Amino acid with given parameters not found!", false);
        
        String resIdef = residuePicker.getIdentifierText();
        Matcher matcher = RESIDUE_ID_PATTERN.matcher(resIdef);
        if (!matcher.matches()) {
            setResiueError("Invalid ID. Use chain:number or number only.", false);
            return false;
        }
        
        Set<StructureElement> elements = SelectionHelper
                .selectStructureElements(selectedStructure, CommandHelper.RESIDUE, resIdef);
        // SelectionHelper.selectResidues(resIdef, getSelectedStructure(), null, null, null);
        //Residue residue = getSelectedStructure().getResidue(resIdef);
        if (elements.isEmpty()) {
            return false;
        }

        Residue residue = (Residue) elements.iterator().next();
        if (residue == null) {
            return false;
        }

        List<Mutation> mutations = mutationController.getStructureMutations(residue.getStructure());

        if (mutations != null) {
            for (Mutation m : mutations) {
                if (m.getOriginalResidue().equals(residue)) {
                    setResiueError("Amino acid already mutated!", false);
                    return false;
                }
            }
        }

        selectedResidue = residue;
        setResiueError("", true);
        selectResidue(residue);

        return true;
    }

    public void createNewMutation() {
        mutation = mutationController.getMutation(selectedStructure, selectedResidue);
        setSelectRotamerGUIEnabled(true);

        setRotamerControlsGUIEnabled(false);
        setMutationInformationBlank();
    }

    /**
     * This method is called from within the constructor to initialize the form. WARNING: Do NOT modify this code. The content of
     * this method is always regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        scrollPane = new javax.swing.JScrollPane();
        mutagenesisPanel = new javax.swing.JPanel();
        addMutationPanel = new javax.swing.JPanel();
        residueLabel = new javax.swing.JLabel();
        rotamerLibraryLabel = new javax.swing.JLabel();
        validateButton = new javax.swing.JButton();
        jSeparator1 = new javax.swing.JSeparator();
        jSeparator2 = new javax.swing.JSeparator();
        probabilityLabel = new javax.swing.JLabel();
        collisionScoreValueLabel = new javax.swing.JLabel();
        rotamerLibraryComboBox = new javax.swing.JComboBox<>();
        rotamerTypeLabel = new javax.swing.JLabel();
        rotamerTypeComboBox = new javax.swing.JComboBox<>();
        standardDeviationLabel = new javax.swing.JLabel();
        probabilityValueLabel = new javax.swing.JLabel();
        standardDeviationValueLabel = new javax.swing.JLabel();
        collisionScoreLabel = new javax.swing.JLabel();
        rotamerComboBox = new javax.swing.JComboBox<>();
        rotamerLabel = new javax.swing.JLabel();
        prevRotamerButton = new javax.swing.JButton();
        nextRotamerButton = new javax.swing.JButton();
        residuePicker = new cz.caver.gui.pick.ResiduePicker();
        residueErrorLabel = new javax.swing.JLabel();
        residueNameLabel = new javax.swing.JLabel();
        cancelMutationButton = new javax.swing.JButton();
        structureMutationsPanel = new javax.swing.JPanel();
        mutationItemsScrollPane = new javax.swing.JScrollPane();
        mutationsPanel = new javax.swing.JPanel();
        restoreAllButton = new javax.swing.JButton();
        restoreCheckedButton = new javax.swing.JButton();
        visualizationToggleButton = new javax.swing.JToggleButton();
        applyMutationButton = new javax.swing.JButton();
        dynamicsTipLabel = new javax.swing.JLabel();

        scrollPane.setMinimumSize(new java.awt.Dimension(353, 23));

        addMutationPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createEtchedBorder(), org.openide.util.NbBundle.getMessage(MutagenesisTopComponent.class, "MutagenesisTopComponent.addMutationPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11), Color.CAVER_DARK_BLUE)); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(residueLabel, org.openide.util.NbBundle.getMessage(MutagenesisTopComponent.class, "MutagenesisTopComponent.residueLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(rotamerLibraryLabel, org.openide.util.NbBundle.getMessage(MutagenesisTopComponent.class, "MutagenesisTopComponent.rotamerLibraryLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(validateButton, org.openide.util.NbBundle.getMessage(MutagenesisTopComponent.class, "MutagenesisTopComponent.validateButton.text")); // NOI18N
        validateButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                validateButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(probabilityLabel, org.openide.util.NbBundle.getMessage(MutagenesisTopComponent.class, "MutagenesisTopComponent.probabilityLabel.text")); // NOI18N
        probabilityLabel.setToolTipText(org.openide.util.NbBundle.getMessage(MutagenesisTopComponent.class, "MutagenesisTopComponent.probabilityLabel.toolTipText")); // NOI18N
        probabilityLabel.setHorizontalTextPosition(javax.swing.SwingConstants.LEADING);

        collisionScoreValueLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(collisionScoreValueLabel, org.openide.util.NbBundle.getMessage(MutagenesisTopComponent.class, "MutagenesisTopComponent.collisionScoreValueLabel.text")); // NOI18N
        collisionScoreValueLabel.setHorizontalTextPosition(javax.swing.SwingConstants.LEADING);

        rotamerLibraryComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                rotamerLibraryComboBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(rotamerTypeLabel, org.openide.util.NbBundle.getMessage(MutagenesisTopComponent.class, "MutagenesisTopComponent.rotamerTypeLabel.text")); // NOI18N

        rotamerTypeComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                rotamerTypeComboBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(standardDeviationLabel, org.openide.util.NbBundle.getMessage(MutagenesisTopComponent.class, "MutagenesisTopComponent.standardDeviationLabel.text")); // NOI18N
        standardDeviationLabel.setHorizontalTextPosition(javax.swing.SwingConstants.LEADING);

        probabilityValueLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        probabilityValueLabel.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        org.openide.awt.Mnemonics.setLocalizedText(probabilityValueLabel, org.openide.util.NbBundle.getMessage(MutagenesisTopComponent.class, "MutagenesisTopComponent.probabilityValueLabel.text")); // NOI18N
        probabilityValueLabel.setHorizontalTextPosition(javax.swing.SwingConstants.LEADING);

        standardDeviationValueLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(standardDeviationValueLabel, org.openide.util.NbBundle.getMessage(MutagenesisTopComponent.class, "MutagenesisTopComponent.standardDeviationValueLabel.text")); // NOI18N
        standardDeviationValueLabel.setHorizontalTextPosition(javax.swing.SwingConstants.LEADING);

        org.openide.awt.Mnemonics.setLocalizedText(collisionScoreLabel, org.openide.util.NbBundle.getMessage(MutagenesisTopComponent.class, "MutagenesisTopComponent.collisionScoreLabel.text")); // NOI18N
        collisionScoreLabel.setHorizontalTextPosition(javax.swing.SwingConstants.LEADING);

        rotamerComboBox.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                rotamerComboBoxItemStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(rotamerLabel, org.openide.util.NbBundle.getMessage(MutagenesisTopComponent.class, "MutagenesisTopComponent.rotamerLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(prevRotamerButton, org.openide.util.NbBundle.getMessage(MutagenesisTopComponent.class, "MutagenesisTopComponent.prevRotamerButton.text")); // NOI18N
        prevRotamerButton.setMargin(new java.awt.Insets(1, 6, 1, 6));
        prevRotamerButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                prevRotamerButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(nextRotamerButton, org.openide.util.NbBundle.getMessage(MutagenesisTopComponent.class, "MutagenesisTopComponent.nextRotamerButton.text")); // NOI18N
        nextRotamerButton.setMargin(new java.awt.Insets(1, 6, 1, 6));
        nextRotamerButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                nextRotamerButtonActionPerformed(evt);
            }
        });

        residuePicker.addStructureElementDataListener(new cz.caver.gui.pick.StructureElementDataListener() {
            public void structureElementChanged(java.util.EventObject evt) {
                residuePickerStructureElementChanged(evt);
            }
        });

        residueErrorLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(residueErrorLabel, org.openide.util.NbBundle.getMessage(MutagenesisTopComponent.class, "MutagenesisTopComponent.residueErrorLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(residueNameLabel, org.openide.util.NbBundle.getMessage(MutagenesisTopComponent.class, "MutagenesisTopComponent.residueNameLabel.text")); // NOI18N

        javax.swing.GroupLayout addMutationPanelLayout = new javax.swing.GroupLayout(addMutationPanel);
        addMutationPanel.setLayout(addMutationPanelLayout);
        addMutationPanelLayout.setHorizontalGroup(
            addMutationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(addMutationPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(addMutationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(addMutationPanelLayout.createSequentialGroup()
                        .addGroup(addMutationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jSeparator1, javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(jSeparator2)
                            .addGroup(addMutationPanelLayout.createSequentialGroup()
                                .addGroup(addMutationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                                    .addComponent(rotamerTypeLabel)
                                    .addComponent(rotamerLibraryLabel))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addGroup(addMutationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(rotamerLibraryComboBox, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                    .addComponent(rotamerTypeComboBox, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
                            .addGroup(addMutationPanelLayout.createSequentialGroup()
                                .addGap(48, 48, 48)
                                .addComponent(residueLabel)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(residuePicker, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(residueNameLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(validateButton, javax.swing.GroupLayout.PREFERRED_SIZE, 75, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(addMutationPanelLayout.createSequentialGroup()
                                .addGap(33, 33, 33)
                                .addComponent(rotamerLabel)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(prevRotamerButton)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(rotamerComboBox, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(nextRotamerButton)))
                        .addContainerGap())
                    .addGroup(addMutationPanelLayout.createSequentialGroup()
                        .addGroup(addMutationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(residueErrorLabel)
                            .addGroup(addMutationPanelLayout.createSequentialGroup()
                                .addGap(26, 26, 26)
                                .addGroup(addMutationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                                    .addComponent(probabilityLabel)
                                    .addComponent(standardDeviationLabel)
                                    .addComponent(collisionScoreLabel))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addGroup(addMutationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(standardDeviationValueLabel, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                    .addComponent(collisionScoreValueLabel, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                    .addComponent(probabilityValueLabel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))))
                        .addGap(12, 12, 12))))
        );
        addMutationPanelLayout.setVerticalGroup(
            addMutationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(addMutationPanelLayout.createSequentialGroup()
                .addGroup(addMutationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(residueLabel)
                    .addComponent(residuePicker, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(validateButton)
                    .addComponent(residueNameLabel))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(residueErrorLabel)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(addMutationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(rotamerLibraryLabel)
                    .addComponent(rotamerLibraryComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(addMutationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(rotamerTypeLabel)
                    .addComponent(rotamerTypeComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(addMutationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(rotamerComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(rotamerLabel)
                    .addComponent(prevRotamerButton)
                    .addComponent(nextRotamerButton))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(addMutationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(probabilityLabel)
                    .addComponent(probabilityValueLabel))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(addMutationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(standardDeviationLabel)
                    .addComponent(standardDeviationValueLabel))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(addMutationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(collisionScoreLabel)
                    .addComponent(collisionScoreValueLabel))
                .addContainerGap())
        );

        org.openide.awt.Mnemonics.setLocalizedText(cancelMutationButton, org.openide.util.NbBundle.getMessage(MutagenesisTopComponent.class, "MutagenesisTopComponent.cancelMutationButton.text")); // NOI18N
        cancelMutationButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                cancelMutationButtonActionPerformed(evt);
            }
        });

        structureMutationsPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createEtchedBorder(), org.openide.util.NbBundle.getMessage(MutagenesisTopComponent.class, "MutagenesisTopComponent.structureMutationsPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11), Color.CAVER_DARK_BLUE)); // NOI18N

        mutationItemsScrollPane.setVerticalScrollBarPolicy(javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS);

        mutationsPanel.setBackground(new java.awt.Color(255, 255, 255));
        mutationsPanel.setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 2, 2, 2));
        mutationsPanel.setLayout(new javax.swing.BoxLayout(mutationsPanel, javax.swing.BoxLayout.PAGE_AXIS));
        mutationItemsScrollPane.setViewportView(mutationsPanel);

        org.openide.awt.Mnemonics.setLocalizedText(restoreAllButton, org.openide.util.NbBundle.getMessage(MutagenesisTopComponent.class, "MutagenesisTopComponent.restoreAllButton.text")); // NOI18N
        restoreAllButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                restoreAllButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(restoreCheckedButton, org.openide.util.NbBundle.getMessage(MutagenesisTopComponent.class, "MutagenesisTopComponent.restoreCheckedButton.text")); // NOI18N
        restoreCheckedButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                restoreCheckedButtonActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout structureMutationsPanelLayout = new javax.swing.GroupLayout(structureMutationsPanel);
        structureMutationsPanel.setLayout(structureMutationsPanelLayout);
        structureMutationsPanelLayout.setHorizontalGroup(
            structureMutationsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(structureMutationsPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(structureMutationsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(mutationItemsScrollPane)
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, structureMutationsPanelLayout.createSequentialGroup()
                        .addGap(0, 0, Short.MAX_VALUE)
                        .addComponent(restoreCheckedButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(restoreAllButton)))
                .addContainerGap())
        );
        structureMutationsPanelLayout.setVerticalGroup(
            structureMutationsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(structureMutationsPanelLayout.createSequentialGroup()
                .addComponent(mutationItemsScrollPane, javax.swing.GroupLayout.PREFERRED_SIZE, 125, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(structureMutationsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(restoreCheckedButton)
                    .addComponent(restoreAllButton))
                .addContainerGap())
        );

        org.openide.awt.Mnemonics.setLocalizedText(visualizationToggleButton, org.openide.util.NbBundle.getMessage(MutagenesisTopComponent.class, "MutagenesisTopComponent.visualizationToggleButton.text")); // NOI18N
        visualizationToggleButton.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                visualizationToggleButtonItemStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(applyMutationButton, org.openide.util.NbBundle.getMessage(MutagenesisTopComponent.class, "MutagenesisTopComponent.applyMutationButton.text")); // NOI18N
        applyMutationButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                applyMutationButtonActionPerformed(evt);
            }
        });

        dynamicsTipLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        dynamicsTipLabel.setIcon(IconUtils.getInfoIcon());
        org.openide.awt.Mnemonics.setLocalizedText(dynamicsTipLabel, org.openide.util.NbBundle.getMessage(MutagenesisTopComponent.class, "MutagenesisTopComponent.dynamicsTipLabel.text")); // NOI18N

        javax.swing.GroupLayout mutagenesisPanelLayout = new javax.swing.GroupLayout(mutagenesisPanel);
        mutagenesisPanel.setLayout(mutagenesisPanelLayout);
        mutagenesisPanelLayout.setHorizontalGroup(
            mutagenesisPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(mutagenesisPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(mutagenesisPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(dynamicsTipLabel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(mutagenesisPanelLayout.createSequentialGroup()
                        .addComponent(visualizationToggleButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(cancelMutationButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(applyMutationButton))
                    .addComponent(structureMutationsPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(addMutationPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap())
        );
        mutagenesisPanelLayout.setVerticalGroup(
            mutagenesisPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, mutagenesisPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(dynamicsTipLabel)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(structureMutationsPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(addMutationPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(mutagenesisPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(applyMutationButton)
                    .addComponent(cancelMutationButton)
                    .addComponent(visualizationToggleButton))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        scrollPane.setViewportView(mutagenesisPanel);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(scrollPane, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(scrollPane, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents

    private void loadMutations(Structure structure) {
        mutationsPanel.removeAll();
        for (MutationPanel mp : mutationPanels.get(structure).values()) {
            mutationsPanel.add(mp);
        }
        mutationsPanel.revalidate();
        mutationsPanel.repaint();
    }

    private void addMutation(Mutation mutation) {
        MutationPanel mp = new MutationPanel(mutation, this);
        
        Map<Mutation, MutationPanel> structurePanels = mutationPanels.get(mutation.getStructure());
        structurePanels.put(mutation, mp);
        
        mutationsPanel.add(mp);
        mutationsPanel.revalidate();
        mutationsPanel.repaint();
    }

    /**
     * Selects given residue in sequence panel.
     *
     * @param residue
     */
    private void selectResidue(Residue residue) {
        if (selection == null) {
            selection = selectionController.addSelection(null);
        }
        selection.clear();
        selection.select(residue);
        selectionController.updateSelection(selection);
    }

    /**
     * Deselects given residue in sequence panel.
     *
     * @param residue
     */
    private void deselectResidue(Residue residue, boolean others) {
        if (residue == null) {
            return;
        }
        
        if (selection != null) {
            // this should clear selection anyway
            selection.deselect(residue);
            selectionController.updateSelection(selection);
        }
        
        // deselect also from all other selections
        if (others) {
            for (GlobalSelection s : selectionController.getSelections()) {
                s.deselect(residue);
                selectionController.updateSelection(s);
            }
        }
    }

    /**
     * Refresh rotamer information labels (probability, stdev, penalty) to current rotamer.
     */
    public void refreshRotamerInformation() {
        probabilityValueLabel.setText(String.format("%.2f", mutation.getProbability() * 100));
        collisionScoreValueLabel.setText(String.format("%.2f", mutationController.getCollisionPenaltyScore(mutation)));
        standardDeviationValueLabel.setText(mutation.getStandardDeviationFormatted());
    }

    /**
     * Refresh visualisation panel after changing structure.
     */
    public void refreshVisualisation() {
        intersectionManager.remove(selectedStructure);
        RenderingRefresher.requestRefresh();

        if (mutation != null && mutation.getOriginalResidue() != null) {
            if (renderManager.isStructureRenderingTypePresent(StructureRenderingType.STRUCTURE_SPHERE_COLLISIONS)) {
                List<List<Integer>> lists = mutationController.getMutationCollisions(mutation);
                intersectionManager.defineList(selectedStructure, lists.get(0), lists.get(1));
            }

            RenderingRefresher.requestRefresh();
        }
    }

    /**
     * Refresh sequence panel after changing structure.
     */
    public void refreshSequencePanel() {
        // FIXME sequence top component should be notified via structure controller
        StructureEvent se = new StructureEvent(this, selectedStructure);
        seqTopComponent.structureChanged(se);
    }

    private void cancelMutationButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_cancelMutationButtonActionPerformed
        mutation.restoreMutation();
        deselectResidue(mutation.getMutatedResidue(), false);
        mutation = null;

        refreshSequencePanel();
        
        setMutationControlsBlank();
        setMutationInformationBlank();

        setRotamerControlsGUIEnabled(false);
        setSelectRotamerGUIEnabled(false);
        setMutationControlsGUIEnabled(false);
        setSelectResidueGUIEnabled(true);
        visualizationToggleButton.setSelected(false);
        
        validateButton.setText(MUTATE_TEXT);
        rotamerComboBox.removeAllItems();

        structureController.updateStructure(selectedStructure);
        
        refreshVisualisation();
    }//GEN-LAST:event_cancelMutationButtonActionPerformed

    private void restoreAllButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_restoreAllButtonActionPerformed
        for (MutationPanel mp : mutationPanels.get(selectedStructure).values()) {
            restoreMutation(mp);
        }
        restoreGUIRefresh();
    }//GEN-LAST:event_restoreAllButtonActionPerformed

    private void restoreCheckedButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_restoreCheckedButtonActionPerformed
        for (MutationPanel mp : mutationPanels.get(selectedStructure).values()) {
            if (mp.isChecked()) {
                restoreMutation(mp);
            }
        }
        restoreGUIRefresh();
    }//GEN-LAST:event_restoreCheckedButtonActionPerformed

    /**
     * Retrieves mutation from given item and removes it from list of structure's mutations and restores it.
     *
     * @param panel
     */
    private void restoreMutation(MutationPanel panel) {
        mutationsPanel.remove(panel);
        mutationPanels.get(selectedStructure).remove(panel.getMutation());
        panel.dispose();
        
        panel.getMutation().restoreMutation();
        mutationController.removeMutation(selectedStructure, panel.getMutation());
        
        selectedStructure.refreshAllAtoms();
        selectedStructure.refreshAtoms();

        structureController.updateStructure(selectedStructure);
    }

    public void restoreGUIRefresh() {
        mutationsPanel.revalidate();
        mutationsPanel.repaint();
        setRestoreAllButtonEnabled();
        setRestoreCheckedButtonEnabled();
        refreshSequencePanel();
        refreshVisualisation();
    }

    /**
     * Sets mutation labels and comboboxes for picking up rotamer/residue blank.
     */
    private void setMutationControlsBlank() {
        residuePicker.clearResidue();
        validateButton.setText(MUTATE_TEXT);
        rotamerTypeComboBox.setSelectedItem(null);
    }

    /**
     * Refresh visualisation and sets information about currently loaded rotamer. If ALA or GLY, then no information - just one
     * defaul rotamer.
     */
    public void refreshMutationInformation() {
        if (rotamerTypeComboBox.getSelectedItem() == RotamerType.ALA || rotamerTypeComboBox.getSelectedItem() == RotamerType.GLY) {
            setMutationInformationBlank();
        } else {
            refreshRotamerInformation();
        }
    }

    /**
     * Sets labels with infromation abou mutation rotamer type to default values.
     */
    private void setMutationInformationBlank() {
        probabilityValueLabel.setText("%");
        collisionScoreValueLabel.setText("Å");
        standardDeviationValueLabel.setText("°");
    }

    private RotamerLibraryType getSelectedRotamerLibrary() {
        String s = (String) rotamerLibraryComboBox.getSelectedItem();
        if (s.equals("Backbone Independent - RPBS (2003)")) {
            return RotamerLibraryType.BACKBONE_INDEPENDENT;
        } else {
            return RotamerLibraryType.BACKBONE_DEPENDENT;
        }
    }
    
    private void setSelectedRotamerLibrary(RotamerLibraryType library) {
        // NOTICE legit as far as only two libraries are present
        if (!mutationController.isRotamerLibraryTypeLoaded(library)) {
            // library not loaded yet
            setSelectRotamerGUIEnabled(false);
            Functions.loadDunbrackBackboneDependentLibrary(() -> {
                // set selected rotamer library again when loaded
                setSelectRotamerGUIEnabled(true);
                setSelectedRotamerLibrary(library);
            });
            return;
        }

        mutationController.setCurrentlyUsedLibraryType(library);

        // loading available rotamers to the combo box
        ignoreRotamerChangeFlag = true;
        updateRotamerTypeComboBoxModel();
        ignoreRotamerChangeFlag = false;

        // update used library in current mutation
        mutation.setRotamerLibrary(mutationController.getCurrentlyUsedLibrary());

        // try to find currently used rotamer type in loaded library
        // case of ALA and GLY, not presented in libraries
        if (mutation.getRotamerType() == RotamerType.ALA || mutation.getRotamerType() == RotamerType.GLY) {
            ignoreRotamerChangeFlag = true;
            rotamerTypeComboBoxModel.setSelectedItem(mutation.getRotamerType());
            ignoreRotamerChangeFlag = false;
            return;
        }

        // if used rotamer type is also in new library then it stays in mutation
        // if its not there, mutation is restored and some rotamer type must be chosen
        if (mutation.getRotamerType() != RotamerType.valueOf(mutation.getOriginalResidue().getIdentifier())) {
            if (mutationController.getCurrentlyUsedLibrary().contains(mutation.getRotamerType())) {
                rotamerTypeComboBoxModel.setSelectedItem(mutation.getRotamerType());
                refreshMutationInformation();
            } else {
                rotamerTypeComboBoxModel.setSelectedItem(null);
                rotamerComboBox.removeAllItems();
                selectResidue(mutation.getMutatedResidue());
            }
        } else {
            ignoreRotamerChangeFlag = true;
            rotamerTypeComboBoxModel.setSelectedItem(null);
            ignoreRotamerChangeFlag = false;
        }
    }

    private void applyMutationButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_applyMutationButtonActionPerformed
        avoidRemutating(mutation);
        addMutation(mutation);

        mutationController.insertMutation(selectedStructure, mutation);

        refreshSequencePanel();
        deselectResidue(mutation.getMutatedResidue(), false);
        intersectionManager.remove(selectedStructure);
        mutation = null;

        setStructureMutationsGUIEnabled(true);
        setMutationControlsBlank();
        setMutationInformationBlank();
        setMutationControlsGUIEnabled(false);
        setSelectRotamerGUIEnabled(false);
        setRotamerControlsGUIEnabled(false);
        setSelectResidueGUIEnabled(true);
        visualizationToggleButton.setSelected(false);
        
        rotamerComboBox.removeAllItems();

        selectedStructure.refreshAllAtoms();
        selectedStructure.refreshAtoms();
    }//GEN-LAST:event_applyMutationButtonActionPerformed

    private void updateSphereCollisionsState() {
        if (visualizationToggleButton.isSelected()) {
            renderManager.activateStructureRenderingType(StructureRenderingType.STRUCTURE_SPHERE_COLLISIONS, false);
        } else {
            renderManager.deactivateStructureRenderingType(StructureRenderingType.STRUCTURE_SPHERE_COLLISIONS, false);
        }
        refreshVisualisation();
    }

    private void updateRotamer() {
        if (rotamerComboBox.getSelectedItem() != null) {
            mutation.setRotamer(((RotamerItem) rotamerComboBox.getSelectedItem()).getRotamer());
            mutation.mutateResidue();
            
            structureController.updateStructure(selectedStructure);
            
            refreshRotamerInformation();
            refreshVisualisation();
        }
    }

    private void rotamerTypeComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_rotamerTypeComboBoxActionPerformed
        if (ignoreRotamerChangeFlag || mutation == null) {
            return;
        }
        
        // TODO ask user whether to remove residue from his selections
        // deselect original residue and select new one if possible
        deselectResidue(mutation.getOriginalResidue(), true);

        setMutationControlsGUIEnabled(true);

        if (selectedStructure == null) {
            return;
        }

        if (getSelectedRotamer() == null) {
            // FIXME mutation is restored in newly loaded structure
            mutation.restoreMutation();
            
            setMutationInformationBlank();
            setRotamerControlsGUIEnabled(false);
            setMutationControlsGUIEnabled(true);
            refreshSequencePanel();
            applyMutationButton.setEnabled(false);

            selectedStructure.refreshAllAtoms();
            selectedStructure.refreshAtoms();

            structureController.updateStructure(selectedStructure);
            return;
        }

        setSelectResidueGUIEnabled(false);

        if (mutation.getRotamerType() != getSelectedRotamer()) {
            structureController.lockStructureWrite(selectedStructure);
            try {
                mutation.setRotamerType(getSelectedRotamer());
                selectedStructure.refreshAllAtoms();
                selectedStructure.refreshAtoms();
            } finally {
                structureController.unlockStructureWrite(selectedStructure);
            }
            
            structureController.updateStructure(selectedStructure);
        }

        refreshSequencePanel();

        if (getSelectedRotamer() == RotamerType.ALA || getSelectedRotamer() == RotamerType.GLY) {
            rotamerComboBox.removeAllItems();
            setRotamerControlsGUIEnabled(false);
            setMutationInformationBlank();
            // visualization will be not refreshed according to selected (none) rotamer
            refreshVisualisation();
        } else {
            updateRotamerComboBoxModel();
            setRotamerControlsGUIEnabled(true);
        }

        // select mutated residue if possible
        selectResidue(mutation.getMutatedResidue());
    }//GEN-LAST:event_rotamerTypeComboBoxActionPerformed

    private void rotamerLibraryComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_rotamerLibraryComboBoxActionPerformed
        RotamerLibraryType library = getSelectedRotamerLibrary();
        if (library != mutationController.getCurrentlyUsedLibraryType()) {
            setSelectedRotamerLibrary(library);
        }
    }//GEN-LAST:event_rotamerLibraryComboBoxActionPerformed

    private void validateButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_validateButtonActionPerformed
        if (residuePicker.isEnabled()) {
            if (validateInput()) {
                // preparing new mutation for amino acid, not mutate yet
                if (selectedResidue.isAminoAcid()) {
                    mutation = mutationController.getMutation(selectedStructure, selectedResidue);
                    setSelectRotamerGUIEnabled(true);
                    setRotamerControlsGUIEnabled(false);
                    setMutationInformationBlank();
                    residuePicker.setEnabled(false);
                    validateButton.setText(RESET_TEXT);
                }
            }
        } else {
            // reset selected residue
            mutation = null;
            setSelectRotamerGUIEnabled(false);
            setRotamerControlsGUIEnabled(false);
            setMutationInformationBlank();
            residuePicker.setEnabled(true);
            validateButton.setText(MUTATE_TEXT);
        }
    }//GEN-LAST:event_validateButtonActionPerformed

    private void nextRotamerButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_nextRotamerButtonActionPerformed
        int itemCount = rotamerComboBoxModel.getSize();
        int index = rotamerComboBox.getSelectedIndex();
        if (index < itemCount - 1) {
            rotamerComboBox.setSelectedIndex(index + 1);
        }
    }//GEN-LAST:event_nextRotamerButtonActionPerformed

    private void prevRotamerButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_prevRotamerButtonActionPerformed
        int index = rotamerComboBox.getSelectedIndex();
        if (index > 0) {
            rotamerComboBox.setSelectedIndex(index - 1);
        }
    }//GEN-LAST:event_prevRotamerButtonActionPerformed

    private void rotamerComboBoxItemStateChanged(java.awt.event.ItemEvent evt) {//GEN-FIRST:event_rotamerComboBoxItemStateChanged
        if (evt.getStateChange() != ItemEvent.SELECTED) {
            return;
        }
        if (rotamerComboBox.getSelectedItem() != null) {
            updateRotamer();
            // enable/disable prev/next buttons on first/last item selections
            int index = rotamerComboBox.getSelectedIndex();
            prevRotamerButton.setEnabled(index > 0);
            nextRotamerButton.setEnabled(index < rotamerComboBoxModel.getSize() - 1);
        }
    }//GEN-LAST:event_rotamerComboBoxItemStateChanged

    private void visualizationToggleButtonItemStateChanged(java.awt.event.ItemEvent evt) {//GEN-FIRST:event_visualizationToggleButtonItemStateChanged
        updateSphereCollisionsState();
        if (visualizationToggleButton.isSelected()) {
            visualizationToggleButton.setText("Hide collisions");
        } else {
            visualizationToggleButton.setText("Show collisions");
        }
    }//GEN-LAST:event_visualizationToggleButtonItemStateChanged

    private void residuePickerStructureElementChanged(java.util.EventObject evt) {//GEN-FIRST:event_residuePickerStructureElementChanged
        Residue residue = residuePicker.getResidue();
        if (residue != null) {
            Structure active = structureController.getFirstActiveDataItem();
            if (!residue.getStructure().equals(active)) {
                structureController.setActiveStructure(residue.getStructure());
                // residue is cleared when another structure activated
                residuePicker.setResidue(residue);
            }
            // update residue identifier
            residueNameLabel.setText(residue.getIdentifier());
        } else {
            residueNameLabel.setText(UNKNOWN_RESIDUE);
        }
    }//GEN-LAST:event_residuePickerStructureElementChanged

    /**
     * Searches in performed mutations mutation on same residue. If there is
     * one, then its merged with new given mutation.
     *
     * @param mutation given mutation
     */
    public void avoidRemutating(Mutation mutation) {
        for (Component c : mutationsPanel.getComponents()) {
            Mutation m = ((MutationPanel) c).getMutation();
            if (m.getMutatedResidue().getSequenceNumber() == mutation.getOriginalResidue().getSequenceNumber()) {
                mutation.setOriginalResidue(m.getOriginalResidue());
                mutationsPanel.remove(c);
                mutationController.removeMutation(selectedStructure, m);
            }
        }
    }
    
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JPanel addMutationPanel;
    private javax.swing.JButton applyMutationButton;
    private javax.swing.JButton cancelMutationButton;
    private javax.swing.JLabel collisionScoreLabel;
    private javax.swing.JLabel collisionScoreValueLabel;
    private javax.swing.JLabel dynamicsTipLabel;
    private javax.swing.JSeparator jSeparator1;
    private javax.swing.JSeparator jSeparator2;
    private javax.swing.JPanel mutagenesisPanel;
    private javax.swing.JScrollPane mutationItemsScrollPane;
    private javax.swing.JPanel mutationsPanel;
    private javax.swing.JButton nextRotamerButton;
    private javax.swing.JButton prevRotamerButton;
    private javax.swing.JLabel probabilityLabel;
    private javax.swing.JLabel probabilityValueLabel;
    private javax.swing.JLabel residueErrorLabel;
    private javax.swing.JLabel residueLabel;
    private javax.swing.JLabel residueNameLabel;
    private cz.caver.gui.pick.ResiduePicker residuePicker;
    private javax.swing.JButton restoreAllButton;
    private javax.swing.JButton restoreCheckedButton;
    private javax.swing.JComboBox<cz.caver.gui.mutagenesis.RotamerItem> rotamerComboBox;
    private javax.swing.JLabel rotamerLabel;
    private javax.swing.JComboBox<String> rotamerLibraryComboBox;
    private javax.swing.JLabel rotamerLibraryLabel;
    private javax.swing.JComboBox<RotamerType> rotamerTypeComboBox;
    private javax.swing.JLabel rotamerTypeLabel;
    private javax.swing.JScrollPane scrollPane;
    private javax.swing.JLabel standardDeviationLabel;
    private javax.swing.JLabel standardDeviationValueLabel;
    private javax.swing.JPanel structureMutationsPanel;
    private javax.swing.JButton validateButton;
    private javax.swing.JToggleButton visualizationToggleButton;
    // End of variables declaration//GEN-END:variables

    void writeProperties(java.util.Properties p) {
        // nothing
    }

    void readProperties(java.util.Properties p) {
        // nothing
    }

    @Override
    protected void componentShowing() {
        // an MD might be active while Mutagenesis window is shown
        updateSelectedStructure();
    }

    @Override
    public void structureAdded(StructureEvent e) {
        if (!mutationPanels.containsKey(e.getStructure())) {
            mutationPanels.put(e.getStructure(), new LinkedHashMap<>());
        }
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        Map<Mutation, MutationPanel> structurePanels = mutationPanels.remove(e.getStructure());
        for (MutationPanel mp : structurePanels.values()) {
            mp.dispose();
        }
    }

    @Override
    public void structureChanged(StructureEvent e) {
        // nothing
    }
    
    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        updateSelectedStructure();
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        updateSelectedStructure();
    }
    
    private void updateSelectedStructure() {
        if (structureController.getActiveDataItemsCount() == 1) {
            Structure structure = structureController.getFirstActiveDataItem();
            selectedStructure = !structure.isDynamic() ? structure : null;
            setMutagenesisGUIEnabled(!structure.isDynamic());
            // show/hide dynamics tip
            dynamicsTipLabel.setVisible(structure.isDynamic());
        } else {
            if (selectedStructure != null) {
                // restore mutation if there was some
                if (mutation != null) {
                    mutation.restoreMutation();
                    structureController.updateStructure(selectedStructure);
                }
            }
            selectedStructure = null;
            setMutagenesisGUIEnabled(false);
            dynamicsTipLabel.setVisible(false);
        }
    }
    
    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {
        refreshVisualisation();
    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {
        refreshVisualisation();
    }
    /**
     * Loads all available types of rotamers from currently used library.
     */
    private void updateRotamerTypeComboBoxModel() {
        if (mutationController.isRotamerLibraryLoaded()) {
            rotamerTypeComboBoxModel.removeAllElements();
            for (RotamerType rt : RotamerType.values()) {
                if (rt == RotamerType.ALA || rt == RotamerType.GLY) {
                    rotamerTypeComboBoxModel.addElement(rt);
                } else if (mutationController.getCurrentlyUsedLibrary().contains(rt)) {
                    rotamerTypeComboBoxModel.addElement(rt);
                }
            }
        }
    }

    @Override
    public void selectionAdded(GlobalSelection selection) {
        // nothing
    }

    @Override
    public void selectionRemoved(GlobalSelection selection) {
        // check if user removed our selection manually
        if (this.selection == selection) {
            this.selection = null;
        }
    }

    @Override
    public void selectionPropertiesChanged(GlobalSelection selection) {
        // nothing
    }
    
}
