package cz.caver.gui.structure.algorithm.alignment;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.algorithm.alignment.AffineGlobalSequenceAlignment;
import cz.caver.controller.algorithm.alignment.AlignmentBase;
import cz.caver.controller.algorithm.alignment.AlignmentInterval;
import cz.caver.controller.algorithm.alignment.Blosum;
import cz.caver.controller.algorithm.alignment.DynamicIntervalSequenceAlignment;
import cz.caver.controller.algorithm.alignment.NoneSequenceAlignment;
import cz.caver.controller.algorithm.alignment.SequenceAlignmentType;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.gui.functions.Functions;
import cz.caver.gui.pick.StructureElementPickManager;
import cz.caver.gui.pick.StructureElementPicker;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListModel;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.windows.TopComponent;

/**
 * Dialog for structure alignment algorithm control.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ConvertAsProperties(dtd = "-//cz.caver.gui.structure.algorithm.alignment//Alignment//EN", autostore = false)
//@TopComponent.Description(preferredID = "AlignmentTopComponent", iconBase = "resources/alignment.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
//@TopComponent.Registration(mode = "tools", openAtStartup = false, position = 20)
//@ActionID(category = "Window", id = "cz.caver.gui.structure.algorithm.alignment.AlignmentTopComponent")
//@ActionReference(path = "Menu/Structure", position = 30)
//@TopComponent.OpenActionRegistration(displayName = "#CTL_AlignmentAction", preferredID = "AlignmentTopComponent")
@Messages({
    "CTL_AlignmentAction=Alignment",
    "CTL_AlignmentTopComponent=Alignment",
    "HINT_AlignmentTopComponent=Controls alignment"
})
public final class AlignmentTopComponent extends TopComponent implements StructureListener {

    /**
     * Log.
     */
    private Log log = new Log(AlignmentTopComponent.class);
    /**
     * Structure controller.
     */
    private StructureController structureController;
    /**
     * Selection controller.
     */
    private SelectionController selectionController;
    /**
     * Combo box model for first loaded structure.
     */
    private DefaultComboBoxModel<Structure> firstStructureComboBoxModel;
    /**
     * Combo box model for second loaded structure.
     */
    private DefaultComboBoxModel<Structure> secondStructureComboBoxModel;
    /**
     * Anchors list model.
     */
    private DefaultListModel<Anchor> anchorsListModel = new DefaultListModel<>();
    /**
     * Anchor selection.
     */
    private GlobalSelection anchorSelection;
    /**
     * Active anchor residue index.
     */
    private int activeResidueIndex;

    public AlignmentTopComponent() {
        initComponents();
        setName(Bundle.CTL_AlignmentTopComponent());
        setToolTipText(Bundle.HINT_AlignmentTopComponent());
        
        //putClientProperty(TopComponent.PROP_DRAGGING_DISABLED, Boolean.TRUE);
        putClientProperty(TopComponent.PROP_MAXIMIZATION_DISABLED, Boolean.TRUE);
        //putClientProperty(TopComponent.PROP_SLIDING_DISABLED, Boolean.TRUE);
        //putClientProperty(TopComponent.PROP_UNDOCKING_DISABLED, Boolean.TRUE);
        //putClientProperty(TopComponent.PROP_KEEP_PREFERRED_SIZE_WHEN_SLIDED_IN, Boolean.TRUE);

        structureController = Lookup.getDefault().lookup(StructureController.class);
        selectionController = Lookup.getDefault().lookup(SelectionController.class);
        init();

        setGUIEnabled(false);

        firstStructureComboBoxModel = (DefaultComboBoxModel<Structure>) firstStructureComboBox.getModel();
        secondStructureComboBoxModel = (DefaultComboBoxModel<Structure>) secondStructureComboBox.getModel();

        // all currently loaded structure selection are added to the combo box
        for (Structure structure : structureController.getStructures()) {
            firstStructureComboBoxModel.addElement(structure);
            secondStructureComboBoxModel.addElement(structure);
        }

        // load BLOSUM scores
        for (Blosum blosum : Blosum.values()) {
            substitutionComboBox.addItem(blosum);
        }
        substitutionComboBox.setSelectedItem(Blosum.BLOSUM62);
        
        sequenceAlignmentAdvancedPanel.setVisible(false);
        //alignIntervalsPanel.setVisible(false);
        
        activeResidueIndex = -1;
        
        // add residue pickers to manager
        StructureElementPickManager sepm = Lookup.getDefault().lookup(StructureElementPickManager.class);
        sepm.addStructureElementPicker(residuePicker);
        sepm.addStructureElementPicker(toResiduePicker);
    }
    
    private void init() {
        structureController.addStructureListener(this);
        
        // initialization of sequence alignment types
        for (SequenceAlignmentType type : SequenceAlignmentType.values()) {
            seqAlignProcComboBox.addItem(type);
        }
        seqAlignProcComboBox.setSelectedIndex(0);
    }

    public void setStructure(Structure structure) {
        firstStructureComboBoxModel.setSelectedItem(structure);
    }

    private void validateInput() {
        boolean valid = true;
        if (firstStructureComboBoxModel.getSelectedItem() == null) {
            valid = false;
        } else if (secondStructureComboBoxModel.getSelectedItem() == null) {
            valid = false;
        } else if (firstStructureComboBoxModel.getSelectedItem().equals(
                secondStructureComboBoxModel.getSelectedItem())) {
            valid = false;
        }
        
        // button is only enabled when two different structures are selected
        computeStructureAlignmentButton.setEnabled(valid);
        sequenceAlignmentButton.setEnabled(valid);
        seqAlignProcComboBox.setEnabled(valid);
        resetAlignmentButton.setEnabled(valid);
        gapOpenSpinner.setEnabled(valid);
        gapExtendSpinner.setEnabled(valid);
        subsequenceText.setEnabled(valid);
        
        setAdvancedGUIEnabled(valid, true);
    }

    private void setGUIEnabled(boolean enabled) {
        // structures
        firstStructureLabel.setEnabled(enabled);
        firstStructureComboBox.setEnabled(enabled);
        secondStructureLabel.setEnabled(enabled);
        secondStructureComboBox.setEnabled(enabled);
        
        // structure alignment
        computedRMSDLabel.setEnabled(enabled);
        computedRMSDVLabel.setEnabled(enabled);
        computeStructureAlignmentButton.setEnabled(enabled);
        
        // sequence alignment
        sequenceAlignmentButton.setEnabled(enabled);
        seqAlignProcComboBox.setEnabled(enabled);
        scoreLabel.setEnabled(enabled);
        scoreVLabel.setEnabled(enabled);
        resetAlignmentButton.setEnabled(enabled);
        gapOpenSpinner.setEnabled(enabled);
        gapExtendSpinner.setEnabled(enabled);
        
        setAdvancedGUIEnabled(enabled, enabled);
    }

    private void setAdvancedGUIEnabled(boolean enabled, boolean labelEnabled) {
        substitutionLabel.setEnabled(labelEnabled);
        substitutionComboBox.setEnabled(enabled);
        
        alignResidueLabel.setEnabled(labelEnabled);
        residuePicker.setEnabled(enabled);
        residuePicker.setStructureFilter((Structure) firstStructureComboBox.getSelectedItem());
        
        toResidueLabel.setEnabled(labelEnabled);
        toResiduePicker.setEnabled(enabled);
        toResiduePicker.setStructureFilter((Structure) secondStructureComboBox.getSelectedItem());
        
        if (!enabled) {
            residuePicker.setElement(null);
            residuePicker.setIdentifierTextBackground(StructureElementPicker.INACTIVE_BACKGROUND);
            toResiduePicker.setElement(null);
            toResiduePicker.setIdentifierTextBackground(StructureElementPicker.INACTIVE_BACKGROUND);
        } else {
            residuePicker.setIdentifierTextBackground(StructureElementPicker.EMPTY_BACKGROUND);
            toResiduePicker.setIdentifierTextBackground(StructureElementPicker.EMPTY_BACKGROUND);
        }
        
        anchorsList.setEnabled(enabled);
        
        subsequenceLabel.setEnabled(labelEnabled);
        subsequenceText.setEnabled(enabled);
        toSubsequenceLabel.setEnabled(labelEnabled);
        toSubsequenceText.setEnabled(enabled);
    }
    
    /**
     * Enables the RMSD labels and sets the value.
     *
     * @param rmsd
     */
    public void setComputedRMSD(String value) {
        computedRMSDLabel.setEnabled(true);
        computedRMSDVLabel.setEnabled(true);
        computedRMSDVLabel.setText(value);
    }

    /**
     * Enables the score labels and sets the value.
     *
     * @param rmsd
     */
    public void setComputedScore(String value) {
        scoreLabel.setEnabled(true);
        scoreVLabel.setEnabled(true);
        scoreVLabel.setText(value);
    }
    
    /**
     * Selects given residue in sequence panel.
     *
     * @param residue
     */
//    private void setSelectedResidues(Residue residue, Residue toResidue) {
//        StringBuilder sb = new StringBuilder();
//        sb.append("Anchor ");
//        sb.append((residue != null) ? residue.getChainSequenceIdef() : "?");
//        sb.append("@");
//        sb.append((toResidue != null) ? toResidue.getChainSequenceIdef() : "?");
//        
//        if (anchorSelection == null) {
//            anchorSelection = selectionController.addSelection(sb.toString());
//        } else {
//            anchorSelection.setName(sb.toString());
//        }
//        
//        // enable/disable add anchor button
//        boolean enabled = anchorSelection.getResidues().size() == 2;
//        addAnchorButton.setEnabled(enabled);
//    }
    
    private List<AlignmentInterval> getIntervals(String text) {
        if (text.isEmpty()) {
            return null;
        }

        List<AlignmentInterval> intervals = new ArrayList<>();

        String[] splitted = text.replace(" ", "").split(";");

        for (int i = 0; i < splitted.length; i++) {
            String[] ss = splitted[i].split("-");

            AlignmentInterval interval = new AlignmentInterval(ss[0], ss[1]);
            intervals.add(interval);
        }

        return intervals;
    }
    
    private void activateAnchorSelection() {
        if (anchorSelection == null) {
            anchorSelection = selectionController.addSelection("Anchor ?@?");
        }
        selectionController.activateSelectionExclusively(anchorSelection);
    }
    
    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {
        java.awt.GridBagConstraints gridBagConstraints;

        alignIntervalsPanel = new javax.swing.JPanel();
        s1IntervalsAlignmentTextField = new javax.swing.JTextField();
        jLabel1 = new javax.swing.JLabel();
        jLabel2 = new javax.swing.JLabel();
        s2IntervalsAlignmentTextField = new javax.swing.JTextField();
        jLabel3 = new javax.swing.JLabel();
        seqAlignProcComboBox = new javax.swing.JComboBox<>();
        jScrollPane1 = new javax.swing.JScrollPane();
        jPanel1 = new javax.swing.JPanel();
        firstStructureComboBox = new javax.swing.JComboBox<>();
        firstStructureLabel = new javax.swing.JLabel();
        secondStructureComboBox = new javax.swing.JComboBox<>();
        secondStructureLabel = new javax.swing.JLabel();
        structureAlignPanel = new javax.swing.JPanel();
        computedRMSDVLabel = new javax.swing.JLabel();
        computedRMSDLabel = new javax.swing.JLabel();
        computeStructureAlignmentButton = new javax.swing.JButton();
        sequenceAlignPanel = new javax.swing.JPanel();
        sequenceAlignmentButton = new javax.swing.JButton();
        scoreLabel = new javax.swing.JLabel();
        scoreVLabel = new javax.swing.JLabel();
        resetAlignmentButton = new javax.swing.JButton();
        gapOpenLabel = new javax.swing.JLabel();
        gapOpenSpinner = new javax.swing.JSpinner();
        gapExtendLabel = new javax.swing.JLabel();
        gapExtendSpinner = new javax.swing.JSpinner();
        advancedCheckBox = new javax.swing.JCheckBox();
        sequenceAlignmentAdvancedPanel = new javax.swing.JPanel();
        substitutionComboBox = new javax.swing.JComboBox<>();
        substitutionLabel = new javax.swing.JLabel();
        anchorsScrollPane = new javax.swing.JScrollPane();
        anchorsList = new javax.swing.JList<>();
        addAnchorButton = new javax.swing.JButton();
        removeAnchorButton = new javax.swing.JButton();
        anchorResiduesPanel = new javax.swing.JPanel();
        alignResidueLabel = new javax.swing.JLabel();
        residuePicker = new cz.caver.gui.pick.ResiduePicker();
        toResidueLabel = new javax.swing.JLabel();
        toResiduePicker = new cz.caver.gui.pick.ResiduePicker();
        toSubsequenceLabel = new javax.swing.JLabel();
        subsequenceText = new javax.swing.JTextField();
        subsequenceLabel = new javax.swing.JLabel();
        toSubsequenceText = new javax.swing.JTextField();

        alignIntervalsPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.alignIntervalsPanel.border.title"))); // NOI18N

        s1IntervalsAlignmentTextField.setText(org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.s1IntervalsAlignmentTextField.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel1, org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.jLabel1.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel2, org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.jLabel2.text")); // NOI18N

        s2IntervalsAlignmentTextField.setText(org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.s2IntervalsAlignmentTextField.text")); // NOI18N

        jLabel3.setFont(new java.awt.Font("Tahoma", 2, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(jLabel3, org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.jLabel3.text")); // NOI18N

        javax.swing.GroupLayout alignIntervalsPanelLayout = new javax.swing.GroupLayout(alignIntervalsPanel);
        alignIntervalsPanel.setLayout(alignIntervalsPanelLayout);
        alignIntervalsPanelLayout.setHorizontalGroup(
            alignIntervalsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(alignIntervalsPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(alignIntervalsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel3, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(alignIntervalsPanelLayout.createSequentialGroup()
                        .addGroup(alignIntervalsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jLabel2)
                            .addComponent(jLabel1, javax.swing.GroupLayout.PREFERRED_SIZE, 119, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(alignIntervalsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(s2IntervalsAlignmentTextField, javax.swing.GroupLayout.DEFAULT_SIZE, 137, Short.MAX_VALUE)
                            .addComponent(s1IntervalsAlignmentTextField))
                        .addContainerGap())))
        );
        alignIntervalsPanelLayout.setVerticalGroup(
            alignIntervalsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(alignIntervalsPanelLayout.createSequentialGroup()
                .addGroup(alignIntervalsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(s1IntervalsAlignmentTextField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel1))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(alignIntervalsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(s2IntervalsAlignmentTextField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel2))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 9, Short.MAX_VALUE)
                .addComponent(jLabel3))
        );

        jScrollPane1.setAutoscrolls(true);

        jPanel1.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 0, 0));
        jPanel1.setAutoscrolls(true);

        firstStructureComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                firstStructureComboBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(firstStructureLabel, org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.firstStructureLabel.text")); // NOI18N

        secondStructureComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                secondStructureComboBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(secondStructureLabel, org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.secondStructureLabel.text")); // NOI18N

        structureAlignPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.structureAlignPanel.border.title"))); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(computedRMSDVLabel, org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.computedRMSDVLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(computedRMSDLabel, org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.computedRMSDLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(computeStructureAlignmentButton, org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.computeStructureAlignmentButton.text")); // NOI18N
        computeStructureAlignmentButton.setActionCommand(org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.computeStructureAlignmentButton.actionCommand")); // NOI18N
        computeStructureAlignmentButton.setMargin(new java.awt.Insets(0, 2, 0, 2));
        computeStructureAlignmentButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                computeStructureAlignmentButtonActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout structureAlignPanelLayout = new javax.swing.GroupLayout(structureAlignPanel);
        structureAlignPanel.setLayout(structureAlignPanelLayout);
        structureAlignPanelLayout.setHorizontalGroup(
            structureAlignPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(structureAlignPanelLayout.createSequentialGroup()
                .addGap(6, 6, 6)
                .addComponent(computeStructureAlignmentButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(computedRMSDLabel)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(computedRMSDVLabel)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        structureAlignPanelLayout.setVerticalGroup(
            structureAlignPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(structureAlignPanelLayout.createSequentialGroup()
                .addGroup(structureAlignPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(computeStructureAlignmentButton)
                    .addComponent(computedRMSDLabel)
                    .addComponent(computedRMSDVLabel))
                .addGap(6, 6, 6))
        );

        sequenceAlignPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.sequenceAlignPanel.border.title"))); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(sequenceAlignmentButton, org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.sequenceAlignmentButton.text")); // NOI18N
        sequenceAlignmentButton.setMargin(new java.awt.Insets(0, 2, 0, 2));
        sequenceAlignmentButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                sequenceAlignmentButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(scoreLabel, org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.scoreLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(scoreVLabel, org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.scoreVLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(resetAlignmentButton, org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.resetAlignmentButton.text")); // NOI18N
        resetAlignmentButton.setMargin(new java.awt.Insets(0, 2, 0, 2));
        resetAlignmentButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                resetAlignmentButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(gapOpenLabel, org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.gapOpenLabel.text")); // NOI18N

        gapOpenSpinner.setModel(new javax.swing.SpinnerNumberModel(10, 0, null, 1));

        org.openide.awt.Mnemonics.setLocalizedText(gapExtendLabel, org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.gapExtendLabel.text")); // NOI18N

        gapExtendSpinner.setModel(new javax.swing.SpinnerNumberModel(1, 0, null, 1));

        org.openide.awt.Mnemonics.setLocalizedText(advancedCheckBox, org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.advancedCheckBox.text")); // NOI18N
        advancedCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                advancedCheckBoxActionPerformed(evt);
            }
        });

        sequenceAlignmentAdvancedPanel.setOpaque(false);
        sequenceAlignmentAdvancedPanel.setLayout(new java.awt.GridBagLayout());

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 2;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.ABOVE_BASELINE_LEADING;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 0, 6);
        sequenceAlignmentAdvancedPanel.add(substitutionComboBox, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(substitutionLabel, org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.substitutionLabel.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.ABOVE_BASELINE_LEADING;
        gridBagConstraints.insets = new java.awt.Insets(0, 6, 0, 6);
        sequenceAlignmentAdvancedPanel.add(substitutionLabel, gridBagConstraints);

        anchorsList.setModel(anchorsListModel);
        anchorsList.addListSelectionListener(new javax.swing.event.ListSelectionListener() {
            public void valueChanged(javax.swing.event.ListSelectionEvent evt) {
                anchorsListValueChanged(evt);
            }
        });
        anchorsScrollPane.setViewportView(anchorsList);

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.gridwidth = 3;
        gridBagConstraints.gridheight = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.BOTH;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(6, 6, 0, 0);
        sequenceAlignmentAdvancedPanel.add(anchorsScrollPane, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(addAnchorButton, org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.addAnchorButton.text")); // NOI18N
        addAnchorButton.setEnabled(false);
        addAnchorButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                addAnchorButtonActionPerformed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 3;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 6, 0, 6);
        sequenceAlignmentAdvancedPanel.add(addAnchorButton, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(removeAnchorButton, org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.removeAnchorButton.text")); // NOI18N
        removeAnchorButton.setEnabled(false);
        removeAnchorButton.setMargin(new java.awt.Insets(0, 2, 0, 2));
        removeAnchorButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                removeAnchorButtonActionPerformed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 3;
        gridBagConstraints.gridy = 3;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 6, 0, 6);
        sequenceAlignmentAdvancedPanel.add(removeAnchorButton, gridBagConstraints);

        anchorResiduesPanel.setLayout(new java.awt.GridBagLayout());

        org.openide.awt.Mnemonics.setLocalizedText(alignResidueLabel, org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.alignResidueLabel.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.ABOVE_BASELINE_LEADING;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 0, 6);
        anchorResiduesPanel.add(alignResidueLabel, gridBagConstraints);

        residuePicker.addStructureElementDataListener(new cz.caver.gui.pick.StructureElementDataListener() {
            public void structureElementChanged(java.util.EventObject evt) {
                residuePickerStructureElementChanged(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.ABOVE_BASELINE_LEADING;
        gridBagConstraints.weightx = 1.0;
        anchorResiduesPanel.add(residuePicker, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(toResidueLabel, org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.toResidueLabel.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 2;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.ABOVE_BASELINE_LEADING;
        gridBagConstraints.insets = new java.awt.Insets(0, 12, 0, 6);
        anchorResiduesPanel.add(toResidueLabel, gridBagConstraints);

        toResiduePicker.addStructureElementDataListener(new cz.caver.gui.pick.StructureElementDataListener() {
            public void structureElementChanged(java.util.EventObject evt) {
                toResiduePickerStructureElementChanged(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 3;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.ABOVE_BASELINE_LEADING;
        gridBagConstraints.weightx = 1.0;
        anchorResiduesPanel.add(toResiduePicker, gridBagConstraints);

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.gridwidth = 4;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 6, 0, 6);
        sequenceAlignmentAdvancedPanel.add(anchorResiduesPanel, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(toSubsequenceLabel, org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.toSubsequenceLabel.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 5;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.ABOVE_BASELINE_LEADING;
        gridBagConstraints.insets = new java.awt.Insets(6, 6, 0, 6);
        sequenceAlignmentAdvancedPanel.add(toSubsequenceLabel, gridBagConstraints);

        subsequenceText.setText(org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.subsequenceText.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 4;
        gridBagConstraints.gridwidth = 3;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.ABOVE_BASELINE_LEADING;
        gridBagConstraints.insets = new java.awt.Insets(6, 0, 0, 6);
        sequenceAlignmentAdvancedPanel.add(subsequenceText, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(subsequenceLabel, org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.subsequenceLabel.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 4;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.ABOVE_BASELINE_LEADING;
        gridBagConstraints.insets = new java.awt.Insets(6, 6, 0, 6);
        sequenceAlignmentAdvancedPanel.add(subsequenceLabel, gridBagConstraints);

        toSubsequenceText.setText(org.openide.util.NbBundle.getMessage(AlignmentTopComponent.class, "AlignmentTopComponent.toSubsequenceText.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 5;
        gridBagConstraints.gridwidth = 3;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.ABOVE_BASELINE_LEADING;
        gridBagConstraints.insets = new java.awt.Insets(5, 0, 0, 5);
        sequenceAlignmentAdvancedPanel.add(toSubsequenceText, gridBagConstraints);

        javax.swing.GroupLayout sequenceAlignPanelLayout = new javax.swing.GroupLayout(sequenceAlignPanel);
        sequenceAlignPanel.setLayout(sequenceAlignPanelLayout);
        sequenceAlignPanelLayout.setHorizontalGroup(
            sequenceAlignPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(sequenceAlignPanelLayout.createSequentialGroup()
                .addGap(6, 6, 6)
                .addGroup(sequenceAlignPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(sequenceAlignPanelLayout.createSequentialGroup()
                        .addComponent(gapOpenLabel)
                        .addGap(6, 6, 6)
                        .addComponent(gapOpenSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 50, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(gapExtendLabel)
                        .addGap(6, 6, 6)
                        .addComponent(gapExtendSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 50, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(advancedCheckBox)
                    .addGroup(sequenceAlignPanelLayout.createSequentialGroup()
                        .addComponent(sequenceAlignmentButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(resetAlignmentButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(scoreLabel)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(scoreVLabel)))
                .addContainerGap(65, Short.MAX_VALUE))
            .addComponent(sequenceAlignmentAdvancedPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE)
        );
        sequenceAlignPanelLayout.setVerticalGroup(
            sequenceAlignPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(sequenceAlignPanelLayout.createSequentialGroup()
                .addGroup(sequenceAlignPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(sequenceAlignmentButton)
                    .addComponent(scoreLabel)
                    .addComponent(scoreVLabel)
                    .addComponent(resetAlignmentButton))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(sequenceAlignPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(gapOpenLabel)
                    .addComponent(gapOpenSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(gapExtendLabel)
                    .addComponent(gapExtendSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(advancedCheckBox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(sequenceAlignmentAdvancedPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 196, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(6, 6, 6))
        );

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel1Layout.createSequentialGroup()
                .addGap(6, 6, 6)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(secondStructureLabel)
                            .addComponent(firstStructureLabel))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(firstStructureComboBox, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(secondStructureComboBox, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
                    .addComponent(structureAlignPanel, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(sequenceAlignPanel, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(6, 6, 6))
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGap(6, 6, 6)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(firstStructureLabel)
                    .addComponent(firstStructureComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(secondStructureLabel)
                    .addComponent(secondStructureComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(structureAlignPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(sequenceAlignPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        jScrollPane1.setViewportView(jPanel1);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jScrollPane1)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(jScrollPane1)
                .addGap(0, 0, 0))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void resetAlignmentButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_resetAlignmentButtonActionPerformed
        Structure s1 = (Structure) firstStructureComboBoxModel.getSelectedItem();
        Structure s2 = (Structure) secondStructureComboBoxModel.getSelectedItem();

        Functions.computeSequenceAlignment(new NoneSequenceAlignment(s1, s2), this);

        scoreVLabel.setText("-");
    }//GEN-LAST:event_resetAlignmentButtonActionPerformed

    private void sequenceAlignmentButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_sequenceAlignmentButtonActionPerformed
        Structure s1 = (Structure) firstStructureComboBoxModel.getSelectedItem();
        Structure s2 = (Structure) secondStructureComboBoxModel.getSelectedItem();

        // searching for the substring
        if (!subsequenceText.getText().isEmpty() || !toSubsequenceText.getText().isEmpty()) {
            String subsequence = subsequenceText.getText();
            String toSubsequence = toSubsequenceText.getText();

            int s1StartIndex = AlignmentBase.getSequenceStartIndex(s1, subsequence);
            int s2StartIndex = AlignmentBase.getSequenceStartIndex(s2, toSubsequence);

            if (s1StartIndex > -1 && s2StartIndex > -1) {
                int s1EndIndex = s1StartIndex + subsequence.length() - 1;
                int s2EndIndex = s2StartIndex + toSubsequence.length() - 1;

                String s1Interval = s1.getResidues().get(s1StartIndex).getSequenceNumber() + "-" + s1.getResidues().get(s1EndIndex).getSequenceNumber();
                String s2Interval = s2.getResidues().get(s2StartIndex).getSequenceNumber() + "-" + s2.getResidues().get(s2EndIndex).getSequenceNumber();

                s1IntervalsAlignmentTextField.setText(s1Interval);
                s2IntervalsAlignmentTextField.setText(s2Interval);
            } else {
                // TODO notify user
                return;
            }
        }

        AlignmentBase alignProc = null;

        List<AlignmentInterval> s1Intervals = getIntervals(s1IntervalsAlignmentTextField.getText());
        List<AlignmentInterval> s2Intervals = getIntervals(s2IntervalsAlignmentTextField.getText());

        int gop = (int) gapOpenSpinner.getValue();
        int gep = (int) gapExtendSpinner.getValue();
        SequenceAlignmentType alignType = SequenceAlignmentType.DYNAMIC; // (SequenceAlignmentType) seqAlignProcComboBox.getSelectedItem()
        
        Blosum substitution = (Blosum) substitutionComboBox.getSelectedItem();
        
        // get anchors
        Map<Residue, Residue> anchors = new HashMap<>();
        for (Enumeration<Anchor> a = anchorsListModel.elements(); a.hasMoreElements();) {
            Anchor anchor = a.nextElement();
            anchors.put(anchor.alignResidue, anchor.toResidue);
        }
        
        if (s1Intervals == null || s1Intervals.isEmpty()
            || s2Intervals == null || s2Intervals.isEmpty()
            || s1Intervals.size() != s2Intervals.size()) {
            switch (alignType) {
//                case COMBINATORIAL:
//                    alignProc = new CombinatorialSequenceAlignment(s1, s2);
//                    break;
                case DYNAMIC:
                    alignProc = new AffineGlobalSequenceAlignment(s1, s2, gop, gep, substitution, anchors);
                    break;
            }
        } else {
            switch (alignType) {
//                case COMBINATORIAL:
//                    alignProc = new CombinatorialIntervalSequenceAlignment(s1, s2, s1Intervals, s2Intervals);
//                    break;
                case DYNAMIC:
                    alignProc = new DynamicIntervalSequenceAlignment(s1, s2, s1Intervals, s2Intervals);
                    break;
            }
        }

        if (alignProc != null) {
            Functions.computeSequenceAlignment(alignProc, this);
        }
    }//GEN-LAST:event_sequenceAlignmentButtonActionPerformed

    private void computeStructureAlignmentButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_computeStructureAlignmentButtonActionPerformed
        Structure structure = (Structure) firstStructureComboBoxModel.getSelectedItem();
        Structure to = (Structure) secondStructureComboBoxModel.getSelectedItem();
        
        Functions.computeStructureAlignment(to, structure, this);
    }//GEN-LAST:event_computeStructureAlignmentButtonActionPerformed

    private void secondStructureComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_secondStructureComboBoxActionPerformed
        if (secondStructureComboBoxModel.getSelectedItem() != null) {
            secondStructureLabel.setEnabled(true);
            secondStructureComboBox.setEnabled(true);
        }
        validateInput();
    }//GEN-LAST:event_secondStructureComboBoxActionPerformed

    private void firstStructureComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_firstStructureComboBoxActionPerformed
        if (firstStructureComboBoxModel.getSelectedItem() != null) {
            firstStructureLabel.setEnabled(true);
            firstStructureComboBox.setEnabled(true);
        }
        validateInput();
    }//GEN-LAST:event_firstStructureComboBoxActionPerformed

    private void advancedCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_advancedCheckBoxActionPerformed
        sequenceAlignmentAdvancedPanel.setVisible(advancedCheckBox.isSelected());
    }//GEN-LAST:event_advancedCheckBoxActionPerformed

    private void addAnchorButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_addAnchorButtonActionPerformed
        Residue residue = residuePicker.getElement();
        Residue toResidue = toResiduePicker.getElement();
        
        anchorsListModel.addElement(new Anchor(residue, toResidue));
        
        addAnchorButton.setEnabled(false);
        residuePicker.setElement(null);
        residuePicker.setIdentifierTextBackground(StructureElementPicker.EMPTY_BACKGROUND);
        toResiduePicker.setElement(null);
        toResiduePicker.setIdentifierTextBackground(StructureElementPicker.EMPTY_BACKGROUND);
        
        // release current anchor selection
        anchorSelection = null;
    }//GEN-LAST:event_addAnchorButtonActionPerformed

    private void removeAnchorButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_removeAnchorButtonActionPerformed
        List<Anchor> anchors = anchorsList.getSelectedValuesList();
        anchors.forEach(anchorsListModel::removeElement);
    }//GEN-LAST:event_removeAnchorButtonActionPerformed

    private void toResiduePickerStructureElementChanged(java.util.EventObject evt) {//GEN-FIRST:event_toResiduePickerStructureElementChanged
        boolean enabled = residuePicker.getElement() != null && toResiduePicker.getElement() != null;
        addAnchorButton.setEnabled(enabled);
    }//GEN-LAST:event_toResiduePickerStructureElementChanged

    private void residuePickerStructureElementChanged(java.util.EventObject evt) {//GEN-FIRST:event_residuePickerStructureElementChanged
        boolean enabled = residuePicker.getElement() != null && toResiduePicker.getElement() != null;
        addAnchorButton.setEnabled(enabled);
    }//GEN-LAST:event_residuePickerStructureElementChanged

    private void anchorsListValueChanged(javax.swing.event.ListSelectionEvent evt) {//GEN-FIRST:event_anchorsListValueChanged
        boolean enabled = !anchorsList.getSelectionModel().isSelectionEmpty();
        removeAnchorButton.setEnabled(enabled);
    }//GEN-LAST:event_anchorsListValueChanged

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton addAnchorButton;
    private javax.swing.JCheckBox advancedCheckBox;
    private javax.swing.JPanel alignIntervalsPanel;
    private javax.swing.JLabel alignResidueLabel;
    private javax.swing.JPanel anchorResiduesPanel;
    private javax.swing.JList<Anchor> anchorsList;
    private javax.swing.JScrollPane anchorsScrollPane;
    private javax.swing.JButton computeStructureAlignmentButton;
    private javax.swing.JLabel computedRMSDLabel;
    private javax.swing.JLabel computedRMSDVLabel;
    private javax.swing.JComboBox<Structure> firstStructureComboBox;
    private javax.swing.JLabel firstStructureLabel;
    private javax.swing.JLabel gapExtendLabel;
    private javax.swing.JSpinner gapExtendSpinner;
    private javax.swing.JLabel gapOpenLabel;
    private javax.swing.JSpinner gapOpenSpinner;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JButton removeAnchorButton;
    private javax.swing.JButton resetAlignmentButton;
    private cz.caver.gui.pick.ResiduePicker residuePicker;
    private javax.swing.JTextField s1IntervalsAlignmentTextField;
    private javax.swing.JTextField s2IntervalsAlignmentTextField;
    private javax.swing.JLabel scoreLabel;
    private javax.swing.JLabel scoreVLabel;
    private javax.swing.JComboBox<Structure> secondStructureComboBox;
    private javax.swing.JLabel secondStructureLabel;
    private javax.swing.JComboBox<SequenceAlignmentType> seqAlignProcComboBox;
    private javax.swing.JPanel sequenceAlignPanel;
    private javax.swing.JPanel sequenceAlignmentAdvancedPanel;
    private javax.swing.JButton sequenceAlignmentButton;
    private javax.swing.JPanel structureAlignPanel;
    private javax.swing.JLabel subsequenceLabel;
    private javax.swing.JTextField subsequenceText;
    private javax.swing.JComboBox<Blosum> substitutionComboBox;
    private javax.swing.JLabel substitutionLabel;
    private javax.swing.JLabel toResidueLabel;
    private cz.caver.gui.pick.ResiduePicker toResiduePicker;
    private javax.swing.JLabel toSubsequenceLabel;
    private javax.swing.JTextField toSubsequenceText;
    // End of variables declaration//GEN-END:variables

    void writeProperties(java.util.Properties p) {
        // better to version settings since initial version as advocated at
        // http://wiki.apidesign.org/wiki/PropertyFiles
        p.setProperty("version", "1.0");
    }

    void readProperties(java.util.Properties p) {
        String version = p.getProperty("version");
    }
    
    @Override
    public void structureAdded(StructureEvent e) {
        firstStructureComboBoxModel.addElement(e.getStructure());
        secondStructureComboBoxModel.addElement(e.getStructure());
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        firstStructureComboBoxModel.removeElement(e.getStructure());
        secondStructureComboBoxModel.removeElement(e.getStructure());
        if (firstStructureComboBoxModel.getSize() == 0) {
            setGUIEnabled(false);
        }
    }

    @Override
    public void structureChanged(StructureEvent e) {
        // no reaction
    }
    
    private static class Anchor {
        
        Residue alignResidue;
        Residue toResidue;

        public Anchor(Residue alignResidue, Residue toResidue) {
            this.alignResidue = alignResidue;
            this.toResidue = toResidue;
        }

        @Override
        public String toString() {
            return alignResidue.getChainSequenceIdef() + "@" + toResidue.getChainSequenceIdef();
        }
        
    }
    
}
