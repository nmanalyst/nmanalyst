package cz.caver.asymmetric.gui;

import com.caversoft.caverapi.caver3.api.Caver3Params;
import com.caversoft.color.Color;
import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Residue;
import com.caversoft.sites.Site;
import com.caversoft.sites.SiteSource;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.asymmetric.macrogrid.MacroGrid;
import cz.caver.asymmetric.macrogrid.MacroGridController;
import cz.caver.asymmetric.macrogrid.MacroGridEvent;
import cz.caver.asymmetric.macrogrid.MacroGridEventListener;
import cz.caver.asymmetric.macrogrid.MacroGridSimilarityEvent;
import cz.caver.asymmetric.search.LiningResidues;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.renderer.RenderingRefresher;
import cz.visitlab.asymmetric.crosssection.Volume;
import java.awt.Dimension;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import javax.vecmath.Vector4f;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.awt.ActionID;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;
import org.openide.util.NbBundle;
import org.openide.util.RequestProcessor;
import org.openide.util.actions.SystemAction;
import org.openide.windows.TopComponent;

@ConvertAsProperties(dtd = "-//cz.caver.asymmetric.gui//Asymmetric//EN", autostore = false)
//@TopComponent.Description(preferredID = "AsymmetricTopComponent", iconBase = "resources/tunnel_asymetric_computation.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
//@TopComponent.Registration(mode = "settings", openAtStartup = false, position = 60)
//@ActionID(category = "Window", id = "com.caversoft.asymmetric.gui.AsymmetricTopComponent")
//@TopComponent.OpenActionRegistration(displayName = "#CTL_AsymmetricAction", preferredID = "AsymmetricTopComponent")
@NbBundle.Messages({
    "CTL_AsymmetricAction=Asymmetric Tunnels",
    "CTL_AsymmetricTopComponent=Asymmetric Tunnel Computation",
    "HINT_AsymmetricTopComponent=Asymmetric Tunnel Computation"
})
/**
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public final class AsymmetricTopComponent extends TopComponent implements TunnelListener, MacroGridEventListener {

    private final MacroGridController macroGridController;
    private final TunnelController tunnelController;
    private final StructureController structureController;
    private final SelectionController selectionController;
    private Structure activeStructure;
    private final List<Tunnel> activeTunnels;
    private final List<Tunnel> computedTunnels;

    public AsymmetricTopComponent() {
        initComponents();
        setName(Bundle.CTL_AsymmetricTopComponent());
        setToolTipText(Bundle.HINT_AsymmetricTopComponent());

        macroGridController = Lookup.getDefault().lookup(MacroGridController.class);
        tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        structureController = Lookup.getDefault().lookup(StructureController.class);
        selectionController = Lookup.getDefault().lookup(SelectionController.class);

        macroGridController.registerEventListener(this);
        tunnelController.addTunnelEventListener(this);

        activeTunnels = new ArrayList<>();
        computedTunnels = new ArrayList<>();

        extrudeTextField.setText(String.valueOf(macroGridController.getExtrude()));
        cubeSizeTextField.setText(String.valueOf(macroGridController.getCubeSize()));
        probeTextField.setText(String.valueOf(macroGridController.getProbe()));
        surfaceCheckBox.setSelected(macroGridController.isUseSurface());
        labelingCheckBox.setSelected(macroGridController.isUseLabeling());
        probeCheckBox.setSelected(macroGridController.isAutomaticProbe());
        thresholdTextField.setText(String.valueOf(macroGridController.getThreshold()));

        DefaultComboBoxModel modelROI = (DefaultComboBoxModel) roiComboBox.getModel();
        modelROI.addElement(MacroGridController.ROITYPE.AUTOMATIC_SPHERES);
        //modelROI.addElement(MacroGridController.ROITYPE.ONLY_ROI);
        modelROI.addElement(MacroGridController.ROITYPE.MANUAL_EXTRUDE);
        roiComboBox.getModel().setSelectedItem(macroGridController.getROIType());

        putClientProperty(TopComponent.PROP_MAXIMIZATION_DISABLED, Boolean.TRUE);
        putClientProperty(TopComponent.PROP_SLIDING_DISABLED, Boolean.TRUE);
        putClientProperty(TopComponent.PROP_UNDOCKING_DISABLED, Boolean.TRUE);
        putClientProperty(TopComponent.PROP_KEEP_PREFERRED_SIZE_WHEN_SLIDED_IN, Boolean.TRUE);

        // hide development
        developmentPanel.setVisible(false);
        statisticsTabbedPane.removeTabAt(2);
        statisticsTabbedPane.removeTabAt(1);
        
        this.setMinimumSize(new Dimension(470,0));
        this.setPreferredSize(new Dimension(530,0));
    }
    
    @Override
    protected void componentOpened() {
        super.componentOpened();
        SystemAction.get(AssymetricTunnelsToggleAction.class).setBooleanState(true);
    }
    
    @Override
    protected void componentClosed() {
        super.componentClosed();
        SystemAction.get(AssymetricTunnelsToggleAction.class).setBooleanState(false);
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {
        java.awt.GridBagConstraints gridBagConstraints;

        developmentPanel = new javax.swing.JPanel();
        intersectionButton = new javax.swing.JButton();
        unionButton = new javax.swing.JButton();
        intersectionMatrixButton = new javax.swing.JButton();
        thresholdCheckBox = new javax.swing.JCheckBox();
        thresholdTextField = new javax.swing.JTextField();
        componentsCheckBox = new javax.swing.JCheckBox();
        similarityButton = new javax.swing.JButton();
        probabilityButton = new javax.swing.JButton();
        compareMoleButton = new javax.swing.JButton();
        comparePoreWalker = new javax.swing.JButton();
        showResiduesPoreWalker = new javax.swing.JButton();
        surfaceCheckBox = new javax.swing.JCheckBox();
        labelingCheckBox = new javax.swing.JCheckBox();
        exportButton = new javax.swing.JButton();
        startSpinner = new javax.swing.JSpinner();
        endSpinner = new javax.swing.JSpinner();
        settingsPanel = new javax.swing.JPanel();
        extrudeLabel = new javax.swing.JLabel();
        probeLabel = new javax.swing.JLabel();
        cubeSizeLabel = new javax.swing.JLabel();
        extrudeTextField = new javax.swing.JTextField();
        cubeSizeTextField = new javax.swing.JTextField();
        probeTextField = new javax.swing.JTextField();
        angstromLabel1 = new javax.swing.JLabel();
        angstromLabel2 = new javax.swing.JLabel();
        angstromLabel3 = new javax.swing.JLabel();
        changeSettingsButton = new javax.swing.JButton();
        probeCheckBox = new javax.swing.JCheckBox();
        roiComboBox = new javax.swing.JComboBox();
        showResiduesButton = new javax.swing.JButton();
        statisticsTabbedPane = new javax.swing.JTabbedPane();
        jScrollPane3 = new javax.swing.JScrollPane();
        volumeTable = new javax.swing.JTable();
        jScrollPane2 = new javax.swing.JScrollPane();
        similarityTable = new javax.swing.JTable();
        jScrollPane1 = new javax.swing.JScrollPane();
        residueSimilarityTable = new javax.swing.JTable();

        setMaximumSize(new java.awt.Dimension(360, 2147483647));
        setLayout(new java.awt.GridBagLayout());

        developmentPanel.setBackground(new java.awt.Color(255, 255, 255));
        developmentPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.border.title"))); // NOI18N
        developmentPanel.setMinimumSize(new java.awt.Dimension(360, 260));
        developmentPanel.setName(""); // NOI18N
        developmentPanel.setPreferredSize(new java.awt.Dimension(360, 290));

        org.openide.awt.Mnemonics.setLocalizedText(intersectionButton, org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.intersectionButton.text")); // NOI18N
        intersectionButton.setEnabled(false);
        intersectionButton.setMaximumSize(new java.awt.Dimension(105, 23));
        intersectionButton.setMinimumSize(new java.awt.Dimension(105, 23));
        intersectionButton.setPreferredSize(new java.awt.Dimension(105, 23));
        intersectionButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                intersectionButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(unionButton, org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.unionButton.text")); // NOI18N
        unionButton.setEnabled(false);
        unionButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                unionButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(intersectionMatrixButton, org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.intersectionMatrixButton.text")); // NOI18N
        intersectionMatrixButton.setEnabled(false);
        intersectionMatrixButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                intersectionMatrixButtonActionPerformed(evt);
            }
        });

        thresholdCheckBox.setBackground(new java.awt.Color(255, 255, 255));
        thresholdCheckBox.setSelected(true);
        org.openide.awt.Mnemonics.setLocalizedText(thresholdCheckBox, org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.thresholdCheckBox.text")); // NOI18N

        thresholdTextField.setText(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.thresholdTextField.text")); // NOI18N
        thresholdTextField.setMinimumSize(new java.awt.Dimension(80, 20));
        thresholdTextField.setPreferredSize(new java.awt.Dimension(80, 20));

        componentsCheckBox.setBackground(new java.awt.Color(255, 255, 255));
        org.openide.awt.Mnemonics.setLocalizedText(componentsCheckBox, org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.componentsCheckBox.text")); // NOI18N
        componentsCheckBox.setEnabled(false);

        org.openide.awt.Mnemonics.setLocalizedText(similarityButton, org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.similarityButton.text")); // NOI18N
        similarityButton.setEnabled(false);
        similarityButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                similarityButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(probabilityButton, org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.probabilityButton.text")); // NOI18N
        probabilityButton.setEnabled(false);
        probabilityButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                probabilityButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(compareMoleButton, org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.compareMoleButton.text")); // NOI18N
        compareMoleButton.setEnabled(false);
        compareMoleButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                compareMoleButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(comparePoreWalker, org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.comparePoreWalker.text")); // NOI18N
        comparePoreWalker.setActionCommand(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.comparePoreWalker.actionCommand")); // NOI18N
        comparePoreWalker.setEnabled(false);
        comparePoreWalker.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                comparePoreWalkerActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(showResiduesPoreWalker, org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.showResiduesPoreWalker.text")); // NOI18N
        showResiduesPoreWalker.setEnabled(false);
        showResiduesPoreWalker.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                showResiduesPoreWalkerActionPerformed(evt);
            }
        });

        surfaceCheckBox.setBackground(new java.awt.Color(255, 255, 255));
        surfaceCheckBox.setSelected(true);
        org.openide.awt.Mnemonics.setLocalizedText(surfaceCheckBox, org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.surfaceCheckBox.text")); // NOI18N

        labelingCheckBox.setBackground(new java.awt.Color(255, 255, 255));
        labelingCheckBox.setSelected(true);
        org.openide.awt.Mnemonics.setLocalizedText(labelingCheckBox, org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.labelingCheckBox.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(exportButton, org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.exportButton.text")); // NOI18N
        exportButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                exportButtonActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout developmentPanelLayout = new javax.swing.GroupLayout(developmentPanel);
        developmentPanel.setLayout(developmentPanelLayout);
        developmentPanelLayout.setHorizontalGroup(
            developmentPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(developmentPanelLayout.createSequentialGroup()
                .addGroup(developmentPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(developmentPanelLayout.createSequentialGroup()
                        .addGap(54, 54, 54)
                        .addComponent(intersectionButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(unionButton))
                    .addGroup(developmentPanelLayout.createSequentialGroup()
                        .addGap(4, 4, 4)
                        .addComponent(similarityButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(intersectionMatrixButton))
                    .addGroup(developmentPanelLayout.createSequentialGroup()
                        .addGap(24, 24, 24)
                        .addComponent(probabilityButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(componentsCheckBox))
                    .addGroup(developmentPanelLayout.createSequentialGroup()
                        .addGap(67, 67, 67)
                        .addComponent(thresholdCheckBox)
                        .addGap(5, 5, 5)
                        .addComponent(thresholdTextField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(developmentPanelLayout.createSequentialGroup()
                        .addGap(164, 164, 164)
                        .addComponent(comparePoreWalker, javax.swing.GroupLayout.PREFERRED_SIZE, 168, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(developmentPanelLayout.createSequentialGroup()
                        .addComponent(surfaceCheckBox)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(labelingCheckBox))
                    .addGroup(developmentPanelLayout.createSequentialGroup()
                        .addGroup(developmentPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(exportButton)
                            .addComponent(compareMoleButton, javax.swing.GroupLayout.PREFERRED_SIZE, 153, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(10, 10, 10)
                        .addGroup(developmentPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(showResiduesPoreWalker, javax.swing.GroupLayout.PREFERRED_SIZE, 169, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addGroup(developmentPanelLayout.createSequentialGroup()
                                .addComponent(startSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 55, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(endSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 55, javax.swing.GroupLayout.PREFERRED_SIZE)))))
                .addGap(14, 106, Short.MAX_VALUE))
        );
        developmentPanelLayout.setVerticalGroup(
            developmentPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(developmentPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(developmentPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(surfaceCheckBox)
                    .addComponent(labelingCheckBox))
                .addGap(7, 7, 7)
                .addGroup(developmentPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(intersectionButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(unionButton))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(developmentPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(similarityButton)
                    .addComponent(intersectionMatrixButton))
                .addGap(0, 0, 0)
                .addGroup(developmentPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(componentsCheckBox)
                    .addComponent(probabilityButton))
                .addGap(0, 0, 0)
                .addGroup(developmentPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(thresholdCheckBox)
                    .addGroup(developmentPanelLayout.createSequentialGroup()
                        .addGap(1, 1, 1)
                        .addComponent(thresholdTextField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGap(5, 5, 5)
                .addComponent(comparePoreWalker)
                .addGap(5, 5, 5)
                .addGroup(developmentPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(compareMoleButton)
                    .addComponent(showResiduesPoreWalker))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(developmentPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(endSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGroup(developmentPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(exportButton)
                        .addComponent(startSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap())
        );

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.fill = java.awt.GridBagConstraints.BOTH;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 1.0;
        add(developmentPanel, gridBagConstraints);

        settingsPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.settingsPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11), Color.CAVER_DARK_BLUE)); // NOI18N
        settingsPanel.setMaximumSize(new java.awt.Dimension(360, 2147483647));
        settingsPanel.setMinimumSize(new java.awt.Dimension(360, 150));
        settingsPanel.setPreferredSize(new java.awt.Dimension(485, 150));

        org.openide.awt.Mnemonics.setLocalizedText(extrudeLabel, org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.extrudeLabel.text")); // NOI18N
        extrudeLabel.setToolTipText(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.extrudeLabel.toolTipText")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(probeLabel, org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.probeLabel.text")); // NOI18N
        probeLabel.setToolTipText(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.probeLabel.toolTipText")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(cubeSizeLabel, org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.cubeSizeLabel.text")); // NOI18N
        cubeSizeLabel.setToolTipText(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.cubeSizeLabel.toolTipText")); // NOI18N

        extrudeTextField.setText(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.extrudeTextField.text")); // NOI18N
        extrudeTextField.setToolTipText(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.extrudeTextField.toolTipText")); // NOI18N
        extrudeTextField.setEnabled(false);
        extrudeTextField.setMinimumSize(new java.awt.Dimension(50, 23));
        extrudeTextField.setPreferredSize(new java.awt.Dimension(50, 23));

        cubeSizeTextField.setText(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.cubeSizeTextField.text")); // NOI18N
        cubeSizeTextField.setToolTipText(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.cubeSizeTextField.toolTipText")); // NOI18N
        cubeSizeTextField.setMinimumSize(new java.awt.Dimension(50, 23));
        cubeSizeTextField.setPreferredSize(new java.awt.Dimension(50, 23));

        probeTextField.setText(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.probeTextField.text")); // NOI18N
        probeTextField.setToolTipText(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.probeTextField.toolTipText")); // NOI18N
        probeTextField.setEnabled(false);
        probeTextField.setMinimumSize(new java.awt.Dimension(50, 23));
        probeTextField.setPreferredSize(new java.awt.Dimension(50, 23));

        org.openide.awt.Mnemonics.setLocalizedText(angstromLabel1, org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.angstromLabel1.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(angstromLabel2, org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.angstromLabel2.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(angstromLabel3, org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.angstromLabel3.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(changeSettingsButton, org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.changeSettingsButton.text")); // NOI18N
        changeSettingsButton.setToolTipText(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.changeSettingsButton.toolTipText")); // NOI18N
        changeSettingsButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                changeSettingsButtonActionPerformed(evt);
            }
        });

        probeCheckBox.setSelected(true);
        org.openide.awt.Mnemonics.setLocalizedText(probeCheckBox, org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.probeCheckBox.text")); // NOI18N
        probeCheckBox.setToolTipText(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.probeCheckBox.toolTipText")); // NOI18N
        probeCheckBox.setActionCommand(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.probeCheckBox.actionCommand")); // NOI18N
        probeCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                probeCheckBoxActionPerformed(evt);
            }
        });

        roiComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                roiComboBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(showResiduesButton, org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.showResiduesButton.text")); // NOI18N
        showResiduesButton.setToolTipText(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.showResiduesButton.toolTipText")); // NOI18N
        showResiduesButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                showResiduesButtonActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout settingsPanelLayout = new javax.swing.GroupLayout(settingsPanel);
        settingsPanel.setLayout(settingsPanelLayout);
        settingsPanelLayout.setHorizontalGroup(
            settingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(settingsPanelLayout.createSequentialGroup()
                .addGroup(settingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(settingsPanelLayout.createSequentialGroup()
                        .addGroup(settingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(extrudeLabel)
                            .addComponent(probeLabel)
                            .addComponent(cubeSizeLabel))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(settingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(settingsPanelLayout.createSequentialGroup()
                                .addComponent(probeTextField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(angstromLabel3)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(probeCheckBox))
                            .addGroup(settingsPanelLayout.createSequentialGroup()
                                .addGroup(settingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                                    .addGroup(settingsPanelLayout.createSequentialGroup()
                                        .addComponent(cubeSizeTextField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(angstromLabel2))
                                    .addGroup(settingsPanelLayout.createSequentialGroup()
                                        .addComponent(extrudeTextField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                        .addComponent(angstromLabel1)))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(roiComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, 172, javax.swing.GroupLayout.PREFERRED_SIZE))))
                    .addGroup(settingsPanelLayout.createSequentialGroup()
                        .addComponent(changeSettingsButton, javax.swing.GroupLayout.PREFERRED_SIZE, 163, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(showResiduesButton)))
                .addContainerGap(62, Short.MAX_VALUE))
        );
        settingsPanelLayout.setVerticalGroup(
            settingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(settingsPanelLayout.createSequentialGroup()
                .addGap(0, 0, 0)
                .addGroup(settingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(roiComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGroup(settingsPanelLayout.createSequentialGroup()
                        .addGap(3, 3, 3)
                        .addGroup(settingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(extrudeLabel)
                            .addComponent(extrudeTextField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(angstromLabel1))))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(settingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(cubeSizeLabel)
                    .addComponent(cubeSizeTextField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(angstromLabel2))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(settingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(probeLabel)
                    .addComponent(probeTextField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(angstromLabel3)
                    .addComponent(probeCheckBox))
                .addGap(7, 7, 7)
                .addGroup(settingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(changeSettingsButton)
                    .addComponent(showResiduesButton)))
        );

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.weightx = 1.0;
        add(settingsPanel, gridBagConstraints);

        statisticsTabbedPane.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.statisticsTabbedPane.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11), Color.CAVER_DARK_BLUE)); // NOI18N
        statisticsTabbedPane.setToolTipText(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.statisticsTabbedPane.toolTipText")); // NOI18N
        statisticsTabbedPane.setMinimumSize(new java.awt.Dimension(217, 100));

        volumeTable.setBackground(new java.awt.Color(240, 240, 240));
        volumeTable.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Tunnel", "Volume"
            }
        ) {
            Class[] types = new Class [] {
                java.lang.Object.class, java.lang.String.class
            };
            boolean[] canEdit = new boolean [] {
                false, false
            };

            public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
            }

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane3.setViewportView(volumeTable);
        if (volumeTable.getColumnModel().getColumnCount() > 0) {
            volumeTable.getColumnModel().getColumn(0).setHeaderValue(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.volumeTable.columnModel.title0")); // NOI18N
            volumeTable.getColumnModel().getColumn(1).setHeaderValue(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.volumeTable.columnModel.title1")); // NOI18N
        }

        statisticsTabbedPane.addTab(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.jScrollPane3.TabConstraints.tabTitle"), jScrollPane3); // NOI18N

        similarityTable.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Tunnel #1", "Tunnel #2", "Similarity", "Intervals"
            }
        ) {
            Class[] types = new Class [] {
                java.lang.Object.class, java.lang.Object.class, java.lang.String.class, java.lang.String.class
            };
            boolean[] canEdit = new boolean [] {
                false, false, false, true
            };

            public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
            }

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane2.setViewportView(similarityTable);
        if (similarityTable.getColumnModel().getColumnCount() > 0) {
            similarityTable.getColumnModel().getColumn(0).setHeaderValue(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.similarityTable.columnModel.title0")); // NOI18N
            similarityTable.getColumnModel().getColumn(1).setHeaderValue(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.similarityTable.columnModel.title1")); // NOI18N
            similarityTable.getColumnModel().getColumn(2).setHeaderValue(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.similarityTable.columnModel.title2")); // NOI18N
            similarityTable.getColumnModel().getColumn(3).setHeaderValue(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.similarityTable.columnModel.title3")); // NOI18N
        }

        statisticsTabbedPane.addTab(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.jScrollPane2.TabConstraints.tabTitle"), jScrollPane2); // NOI18N

        residueSimilarityTable.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Tunnel #1", "Tunnel #2", "Similarity"
            }
        ) {
            Class[] types = new Class [] {
                java.lang.Object.class, java.lang.Object.class, java.lang.String.class
            };
            boolean[] canEdit = new boolean [] {
                false, false, false
            };

            public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
            }

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane1.setViewportView(residueSimilarityTable);
        if (residueSimilarityTable.getColumnModel().getColumnCount() > 0) {
            residueSimilarityTable.getColumnModel().getColumn(0).setHeaderValue(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.residueSimilarityTable.columnModel.title0")); // NOI18N
            residueSimilarityTable.getColumnModel().getColumn(1).setHeaderValue(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.residueSimilarityTable.columnModel.title1")); // NOI18N
            residueSimilarityTable.getColumnModel().getColumn(2).setHeaderValue(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.residueSimilarityTable.columnModel.title2")); // NOI18N
        }

        statisticsTabbedPane.addTab(org.openide.util.NbBundle.getMessage(AsymmetricTopComponent.class, "AsymmetricTopComponent.jScrollPane1.TabConstraints.tabTitle"), jScrollPane1); // NOI18N

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridy = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.BOTH;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 1.0;
        add(statisticsTabbedPane, gridBagConstraints);
    }// </editor-fold>//GEN-END:initComponents

    private void changeSettingsButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_changeSettingsButtonActionPerformed
        try {
            if (Float.parseFloat(extrudeTextField.getText()) < 0 || Float.parseFloat(cubeSizeTextField.getText()) < 0 || Float.parseFloat(probeTextField.getText()) < 0) {
                JOptionPane.showMessageDialog(null, "Some computation parameters are invalid!", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(null, "Some computation parameters are invalid!", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        macroGridController.setParameters(
                Float.parseFloat(extrudeTextField.getText()),
                Float.parseFloat(cubeSizeTextField.getText()),
                Float.parseFloat(probeTextField.getText()),
                (MacroGridController.ROITYPE) roiComboBox.getSelectedItem(),
                surfaceCheckBox.isSelected(),
                labelingCheckBox.isSelected(),
                probeCheckBox.isSelected());

        // remove all computed computedTunnels
        List<Tunnel> list = new ArrayList<>(computedTunnels);
        for (Tunnel tunnel : list) {
            macroGridController.removeComputedGrids(tunnel);
            // remove the tunnel - because of the event the intersection will be remove from the intersection list as well
            if (tunnel.getTunnelResult().getTunnelCount() == 0) {
                tunnelController.removeTunnelResult(tunnel.getStructure(), tunnel.getTunnelResult());
            }
        }

        RenderingRefresher.requestRefresh();
    }//GEN-LAST:event_changeSettingsButtonActionPerformed

    private void probeCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_probeCheckBoxActionPerformed
        if (probeCheckBox.isSelected()) {
            probeTextField.setEnabled(false);
        } else {
            probeTextField.setEnabled(true);
        }
    }//GEN-LAST:event_probeCheckBoxActionPerformed

    private void roiComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_roiComboBoxActionPerformed
        if ((MacroGridController.ROITYPE) roiComboBox.getModel().getSelectedItem() == MacroGridController.ROITYPE.MANUAL_EXTRUDE) {
            extrudeTextField.setEnabled(true);
        } else {
            extrudeTextField.setEnabled(false);
        }
    }//GEN-LAST:event_roiComboBoxActionPerformed

    private void showResiduesPoreWalkerActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_showResiduesPoreWalkerActionPerformed
        try {
            JFileChooser chooser = new JFileChooser();
            chooser.setCurrentDirectory(new File(FileUtilities.CAVER_HOME_FOLDER + "/PoreWalker Test Data/"));
            chooser.setMultiSelectionEnabled(false);

            FileNameExtensionFilter txtFilter = new FileNameExtensionFilter("TXT - text files (*.txt)", "txt");
            chooser.addChoosableFileFilter(txtFilter);

            Structure structure = structureController.getActiveDataItems().iterator().next();

            if (chooser.showDialog(null, "Select Residues") == JFileChooser.APPROVE_OPTION) {
                File file = chooser.getSelectedFile();

                BufferedReader reader = new BufferedReader(new FileReader(file));
                String line;
                while ((line = reader.readLine()) != null) {
                    for (Residue r : structure.getResidues()) {
                        if (Integer.parseInt(r.getSequenceIdef()) == Integer.parseInt(line.substring(3, 7).trim())) {
                            selectionController.select(r);
                        }
                    }
                }
            }
        } catch (FileNotFoundException ex) {
            Exceptions.printStackTrace(ex);
        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        }
    }//GEN-LAST:event_showResiduesPoreWalkerActionPerformed

    private void comparePoreWalkerActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_comparePoreWalkerActionPerformed
        try {
            for (Structure s : structureController.getStructures()) {
                Tunnel tunnel = tunnelController.getTunnelResults(s).iterator().next().getTunnel(0);
                String molecule = s.getName().substring(0, 4).trim().toUpperCase();

                FileNameExtensionFilter txtFilter = new FileNameExtensionFilter("TXT - text files (*.txt)", "txt");

                File poreFile = new File(FileUtilities.CAVER_HOME_FOLDER + "\\CAVER TESTS\\PoreWalker Test Data\\" + molecule + "\\pore.txt");
                File residuesFile = new File(FileUtilities.CAVER_HOME_FOLDER + "\\CAVER TESTS\\PoreWalker Test Data\\" + molecule + "\\resid.txt");

                //GlobalSelection selection = selectionController.getActiveSelections().get(0);
                //Structure structure = structureController.getActiveStructures().iterator().next();
                // create tunnel from selection
                GlobalSelection ge = new GlobalSelection(selectionController.generateSelectionId(), "residues of " + tunnel.getName());

                BufferedReader poreReader = new BufferedReader(new FileReader(poreFile));

                float diameter = 0, prevDiameter = 0;
                for (Vector4f sph : tunnel.getTunnelSnapshotByIndex(0).getSpheres()) {
                    String line = poreReader.readLine();
                    if (line == null) {
                        diameter = prevDiameter;
                    } else {
                        String[] splited = line.split(":");
                        diameter = Float.parseFloat(splited[1].trim());
                    }
                    prevDiameter = diameter;
                    sph.w = diameter / 2;
                }

                // find residues
                LiningResidues liningResidues = new LiningResidues();
                //Set<Atom> atoms = liningResidues.getAtoms(structure, tunnel, 0);
                Set<Residue> residues = liningResidues.getResidues(tunnel.getStructure(), tunnel, 0);
                for (Residue element : residues) {
                    ge.select(element);
                }
                List<Residue> remain = new ArrayList<>(residues);

                selectionController.addSelection("residues of " + tunnel.getName(), ge);

                FileWriter writer = new FileWriter(new File("results - porewalker.txt"), true);
                //writer.write("====================== " + structure.getName() + " ======================\n");

                BufferedReader residueReader = new BufferedReader(new FileReader(residuesFile));
                String line;
                int notFoundCount = 0, foundCount = 0, additionalCount = 0;
                while ((line = residueReader.readLine()) != null) {
                    boolean found = false;
                    for (Residue r : residues) {
                        //selection.select(r);
                        if (Integer.parseInt(r.getSequenceIdef()) == Integer.parseInt(line.substring(3, 7).trim())) {
                            found = true;
                            //writer.write(line.substring(0, 7).trim() + ", found\n");
                            remain.remove(r);
                            foundCount++;
                            break;
                        }
                    }
                    if (!found) {
                        notFoundCount++;
                        //writer.write(line.substring(0, 7).trim() + ", not found\n");
                    }
                }

                // additional residues
                for (Residue r : remain) {
                    //writer.write(r.getSequenceIdef() + " " + r.getIdentifier() + ", additional\n");
                    additionalCount++;
                }
                //writer.write(tunnel.getStructure().getName() + ": notfound: " + notFoundCount + ", found: " + foundCount + ", additional: " + additionalCount + "\n");
                writer.write(tunnel.getStructure().getName() + " & " + notFoundCount + " & " + foundCount + " & " + additionalCount + " \\\\\n");
                writer.flush();
                writer.close();
            }
        } catch (FileNotFoundException ex) {
            Exceptions.printStackTrace(ex);
        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        }
    }//GEN-LAST:event_comparePoreWalkerActionPerformed

    private void compareMoleButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_compareMoleButtonActionPerformed
        for (Structure s : structureController.getStructures()) {
            List<Tunnel> tunnels = new ArrayList<>();
            for (TunnelResult tr : tunnelController.getTunnelResults(s)) {
                tunnels.addAll(tr.getTunnels());
            }

            final ProgressHandle ph = ProgressHandleFactory.createHandle("Testing against MOLE");
            ph.start();
            ph.switchToIndeterminate();

            int notFoundTotalCount = 0, foundTotalCount = 0, additionalTotalCount = 0;
            try {
                FileWriter writer = new FileWriter(new File("results - mole.txt"), true);
                for (Tunnel tunnel : tunnels) {
                    String molecule = tunnel.getName().substring(0, 4).trim();
                    String cavity = tunnel.getName().substring(4, tunnel.getName().length()).trim();

                    //File file = chooser.getSelectedFile();
                    File file = new File(FileUtilities.CAVER_HOME_FOLDER + "\\CAVER TESTS\\Mole Test Data\\" + molecule + "\\resid " + molecule + " " + cavity + ".txt");

                    LiningResidues liningResidues = new LiningResidues();
                    Set<Residue> residues = liningResidues.getResidues(tunnel.getStructure(), tunnel, 0);
                    Set<Residue> remain = new HashSet<>(residues);

                    SelectionController selection = Lookup.getDefault().lookup(SelectionController.class);
                    //writer.write("====================== " + tunnel.getName() + " ======================\n");

                    BufferedReader reader = new BufferedReader(new FileReader(file));
                    String line;
                    int notFoundCount = 0, foundCount = 0, additionalCount = 0;
                    while ((line = reader.readLine()) != null) {
                        boolean found = false;

                        for (Residue r : residues) {
                            //selection.select(r);
                            if (r.getSequenceIdef().equals(line.substring(0, 3).trim())) {
                                found = true;
                                //writer.write(line.substring(0, 7).trim() + ", found\n");
                                remain.remove(r);
                                foundCount++;
                                break;
                            }
                        }
                        if (!found) {
                            //writer.write(line.substring(0, 7).trim() + ", not found\n");
                            notFoundCount++;
                        }
                    }

                    // additional residues
                    for (Residue r : remain) {
                        //writer.write(r.getSequenceIdef() + " " + r.getIdentifier() + ", additional\n");
                        additionalCount++;
                    }

                    //writer.write(tunnel.getName() + ": notfound: " + notFoundCount + " found: " + foundCount + ", additional: " + additionalCount + "\n");
                    notFoundTotalCount += notFoundCount;
                    foundTotalCount += foundCount;
                    additionalTotalCount += additionalCount;
                }
                //writer.write("Total: " + tunnelController.getActiveDataItems().size() + " notfound: " + notFoundTotalCount + " found: " + foundTotalCount + ", additional: " + additionalTotalCount + "\n");
                writer.write(s.getName() + " & " + tunnels.size() + " & " + notFoundTotalCount + " & " + foundTotalCount + " & " + additionalTotalCount + " \\\\\n");

                writer.flush();
                writer.close();
                ph.finish();
            } catch (FileNotFoundException ex) {
                Exceptions.printStackTrace(ex);
            } catch (IOException ex) {
                Exceptions.printStackTrace(ex);
            }
        }
        //}
    }//GEN-LAST:event_compareMoleButtonActionPerformed

    private void showResiduesButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_showResiduesButtonActionPerformed
        //        try {
        //            BufferedWriter out = new BufferedWriter(new FileWriter("C:\\Users\\Jan Byska\\caver\\CAVER TESTS\\From Bc\\load script.txt"));
        //            final File folder = new File("C:\\Users\\Jan Byska\\caver\\CAVER TESTS\\From Bc");
        //            List<String> later = new ArrayList<>();
        //            for (final File fileEntry : folder.listFiles()) {
        //                String pdb = fileEntry.getName();
        //                String molecule = pdb.substring(0, pdb.length() - 4);
        //                out.write("load \"CAVER TESTS\\From Bc\\" + pdb + "\" \n");
        //                out.write("hide " + molecule + " all\n");
        //                later.add("#compute " + molecule + " tunnels\n");
        //            }
        //
        //            for (String l : later) {
        //                out.write(l);
        //            }
        //            out.close();
        //        } catch (IOException ex) {
        //            Exceptions.printStackTrace(ex);
        //        }

        for (Tunnel tunnel : tunnelController.getActiveDataItems()) {
            GlobalSelection ge = new GlobalSelection(selectionController.generateSelectionId(), "residues of " + tunnel.getName());

            LiningResidues liningResidues = new LiningResidues();
            Set<Residue> elements = liningResidues.getResidues(tunnel.getStructure(), tunnel, 0);

            for (Residue element : elements) {
                ge.select(element);
            }
            selectionController.addSelection("residues of " + tunnel.getName(), ge);
        }
    }//GEN-LAST:event_showResiduesButtonActionPerformed

    private void probabilityButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_probabilityButtonActionPerformed
        macroGridController.computeProbability(activeTunnels.get(0));
    }//GEN-LAST:event_probabilityButtonActionPerformed

    private void similarityButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_similarityButtonActionPerformed
        // clear similarity table
        DefaultTableModel model = (DefaultTableModel) similarityTable.getModel();
        if (model.getRowCount() > 0) {
            for (int i = model.getRowCount() - 1; i > -1; i--) {
                model.removeRow(i);
            }
        }
        // clear residue similarity table
        model = (DefaultTableModel) residueSimilarityTable.getModel();
        for (int i = model.getRowCount() - 1; i >= 0; i--) {
            model.removeRow(i);
        }

        macroGridController.asyncSimilarity(new ArrayList<>(activeTunnels), Float.parseFloat(thresholdTextField.getText()));
        macroGridController.asyncResidueSimilarity(activeTunnels, 0.0f);
    }//GEN-LAST:event_similarityButtonActionPerformed

    private void intersectionMatrixButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_intersectionMatrixButtonActionPerformed
        // get all the selected tunnels
        Set<String> involvedTunnels = new HashSet<>();
        for (Tunnel tunnel : activeTunnels) {
            involvedTunnels.add(tunnel.getName());
        }

        // create the binding site
        Site site = new Site(activeStructure, SiteSource.CUSTOM);
        // create the tunnel set
        TunnelResult tResult = new TunnelResult(tunnelController.generateTunnelResultId(), site, involvedTunnels);
        tResult.setName("INTERSECTION MATRIX");

        Map<Tunnel, AbstractMap.SimpleEntry<Tunnel, Tunnel>> mapping = new HashMap<>();
        Tunnel t1, t2;
        for (int i = 0; i < activeTunnels.size(); i++) {
            for (int j = i + 1; j < activeTunnels.size(); j++) {
                t1 = activeTunnels.get(i);
                t2 = activeTunnels.get(j);

                // create the tunnel
                Tunnel tunnel = new Tunnel();
                tunnel.setId(tunnelController.generateTunnelId());
                tunnel.setName(t1.getName() + ", " + t2.getName()); // setName must be called after setId()
                tunnel.setTunnelResult(tResult);
                tResult.addTunnel(tunnel);

                // create mapping
                mapping.put(tunnel, new AbstractMap.SimpleEntry<>(t1, t2));

                // add the computed tunnel - the grid is not computed yet!!
                computedTunnels.add(tunnel);
            }
        }

        macroGridController.asyncIntersectionMatrix(new ArrayList<>(activeTunnels), mapping, componentsCheckBox.isSelected(), thresholdCheckBox.isSelected(), Float.parseFloat(thresholdTextField.getText()));

        // add tunnel set
        tunnelController.addTunnelResult(activeStructure, tResult, new Caver3Params());
        // activate the rendering strategy
        //renderManager.activateTunnelRenderingType(TunnelRenderingType.CHANNEL_MACROGRID);
    }//GEN-LAST:event_intersectionMatrixButtonActionPerformed

    private void unionButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_unionButtonActionPerformed
        // get all the selected tunnels
        Set<String> involvedTunnels = new HashSet<>();
        for (Tunnel tunnel : activeTunnels) {
            involvedTunnels.add(tunnel.getName());
        }

        // create the binding site
        Site site = new Site(activeStructure, SiteSource.CUSTOM);
        // create the tunnel set
        TunnelResult tResult = new TunnelResult(tunnelController.generateTunnelResultId(), site, involvedTunnels);
        tResult.setName("UNION");
        // create the tunnel
        Tunnel tunnel = new Tunnel();
        tunnel.setId(tunnelController.generateTunnelId());
        tunnel.setName(involvedTunnels.toString()); // setName must be called after setId()
        tunnel.setTunnelResult(tResult);
        tResult.addTunnel(tunnel);

        // compute macrogrid
        macroGridController.asyncUnion(tunnel, new ArrayList<>(activeTunnels));
        // add the computed tunnel - the grid is not computed yet!!
        computedTunnels.add(tunnel);
        // add tunnel set
        tunnelController.addTunnelResult(activeStructure, tResult, new Caver3Params());
        // activate the rendering strategy
        // renderManager.activateTunnelRenderingType(TunnelRenderingType.CHANNEL_MACROGRID);
    }//GEN-LAST:event_unionButtonActionPerformed

    private void intersectionButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_intersectionButtonActionPerformed
        // get all the selected tunnels
        Set<String> involvedTunnels = new HashSet<>();
        for (Tunnel tunnel : activeTunnels) {
            involvedTunnels.add(tunnel.getName());
        }

        // create the binding site
        Site site = new Site(activeStructure, SiteSource.CUSTOM);
        // create the tunnel set
        TunnelResult tResult = new TunnelResult(tunnelController.generateTunnelResultId(), site, involvedTunnels);
        tResult.setName("INTERSECTION");
        // create the tunnel
        Tunnel tunnel = new Tunnel();
        tunnel.setId(tunnelController.generateTunnelId());
        tunnel.setName(involvedTunnels.toString()); // setName must be called after setId()
        tunnel.setTunnelResult(tResult);
        tResult.addTunnel(tunnel);

        // compute macrogrid
        macroGridController.asyncIntersection(tunnel, new ArrayList<>(activeTunnels));
        // add the computed tunnel - the grid is not computed yet!!
        computedTunnels.add(tunnel);
        // add tunnel set
        tunnelController.addTunnelResult(activeStructure, tResult, new Caver3Params());
        // activate the rendering strategy
        // renderManager.activateTunnelRenderingType(TunnelRenderingType.CHANNEL_MACROGRID);
    }//GEN-LAST:event_intersectionButtonActionPerformed

    private void exportButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_exportButtonActionPerformed

        if (tunnelController.getActiveDataItemsCount() != 1) {
            JOptionPane.showMessageDialog(null, "Select one tunnel only!", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        final int startF = (int) startSpinner.getValue();
        final int endF = (int) endSpinner.getValue();

        JFileChooser chooser = new JFileChooser(FileUtilities.CAVER_HOME_FOLDER);
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);

        if ((chooser.showDialog(null, "Select Folder") != JFileChooser.CANCEL_OPTION)) {
            // check if the file already exists
            final File exportFile = chooser.getSelectedFile();
            final Tunnel tunnel = tunnelController.getActiveDataItems().iterator().next();
            if (tunnel != null) {
                RequestProcessor.Task task;
                // init progress bar
                final ProgressHandle ph = ProgressHandleFactory.createHandle("Exporting LSMS.");
                ph.start();
                ph.switchToIndeterminate();

                Runnable runnable = new Runnable() {
                    @Override
                    public void run() {
                        for (TunnelSnapshot ts : tunnel.getTunnelSnapshots()) {
                            int frame = ts.getSnapshotId();
                            if (frame < startF || frame > endF) {
                                continue;
                            }
                            
                            tunnel.getStructure().setCurrentFrame(frame);
                            ph.setDisplayName("Exporting LSMS " + tunnel.getStructure().getName() + " (frame: " + frame + ").");

                            try {
                                Volume.save(exportFile, tunnel, ts);
                            } catch (IOException ex) {
                                Exceptions.printStackTrace(ex);
                            }
                        }
                        
                        ph.finish();
                        JOptionPane.showMessageDialog(null, "Export successfull!", "Success", JOptionPane.INFORMATION_MESSAGE);
                    }
                };

                RequestProcessor requestProcessor = new RequestProcessor("Export LSMS");
                task = requestProcessor.create(runnable);
                task.schedule(0);
            }
        }

    }//GEN-LAST:event_exportButtonActionPerformed


    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JLabel angstromLabel1;
    private javax.swing.JLabel angstromLabel2;
    private javax.swing.JLabel angstromLabel3;
    private javax.swing.JButton changeSettingsButton;
    private javax.swing.JButton compareMoleButton;
    private javax.swing.JButton comparePoreWalker;
    private javax.swing.JCheckBox componentsCheckBox;
    private javax.swing.JLabel cubeSizeLabel;
    private javax.swing.JTextField cubeSizeTextField;
    private javax.swing.JPanel developmentPanel;
    private javax.swing.JSpinner endSpinner;
    private javax.swing.JButton exportButton;
    private javax.swing.JLabel extrudeLabel;
    private javax.swing.JTextField extrudeTextField;
    private javax.swing.JButton intersectionButton;
    private javax.swing.JButton intersectionMatrixButton;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JScrollPane jScrollPane2;
    private javax.swing.JScrollPane jScrollPane3;
    private javax.swing.JCheckBox labelingCheckBox;
    private javax.swing.JButton probabilityButton;
    private javax.swing.JCheckBox probeCheckBox;
    private javax.swing.JLabel probeLabel;
    private javax.swing.JTextField probeTextField;
    private javax.swing.JTable residueSimilarityTable;
    private javax.swing.JComboBox roiComboBox;
    private javax.swing.JPanel settingsPanel;
    private javax.swing.JButton showResiduesButton;
    private javax.swing.JButton showResiduesPoreWalker;
    private javax.swing.JButton similarityButton;
    private javax.swing.JTable similarityTable;
    private javax.swing.JSpinner startSpinner;
    private javax.swing.JTabbedPane statisticsTabbedPane;
    private javax.swing.JCheckBox surfaceCheckBox;
    private javax.swing.JCheckBox thresholdCheckBox;
    private javax.swing.JTextField thresholdTextField;
    private javax.swing.JButton unionButton;
    private javax.swing.JTable volumeTable;
    // End of variables declaration//GEN-END:variables

    /**
     * Sets the asymmetric tunnel computation's window GUI enabled/disabled.
     *
     * @param enabled
     */
    private void setGUIEnabled(boolean enabled) {
        setAnalysisGUIEnabled(enabled);
    }

    private void setSettingsGUIEnabled(boolean enabled) {
        changeSettingsButton.setEnabled(enabled);
        // settings filelds
        probeLabel.setEnabled(enabled);
        probeTextField.setEnabled(enabled);
        cubeSizeLabel.setEnabled(enabled);
        cubeSizeTextField.setEnabled(enabled);
        extrudeLabel.setEnabled(enabled);
        extrudeTextField.setEnabled(enabled);

        // labels
        angstromLabel1.setEnabled(enabled);
        angstromLabel2.setEnabled(enabled);
        angstromLabel3.setEnabled(enabled);
    }

    private void setAnalysisGUIEnabled(boolean enabled) {
        intersectionButton.setEnabled(enabled);
        unionButton.setEnabled(enabled);
        intersectionMatrixButton.setEnabled(enabled);
        componentsCheckBox.setEnabled(enabled);
        similarityButton.setEnabled(enabled);
    }

    private void setResiduesGUIEnabled(boolean enabled) {
        compareMoleButton.setEnabled(enabled);
        showResiduesButton.setEnabled(enabled);
    }

    private void setDynamicsGUIEnabled(boolean enabled) {
        probabilityButton.setEnabled(enabled);
    }

    private void refresh() {
        //refreshGUI();
        // if single structure is selected
//        if (structureController.getActiveStructures().size() == 1) {
//            activeStructure = structureController.getActiveStructures().get(0);
//            setName("Asymmetric (" + activeStructure.getName() + ")");
//            setGUIEnabled(true);
//        } else {
//            activeStructure = null;
//            setName("Asymmetric");
//            setGUIEnabled(false);
//        }

        // set active tunnels
        activeTunnels.clear();
        activeStructure = null;
        for (Tunnel tunnel : tunnelController.getActiveDataItems()) {
            if (activeStructure == null) {
                // set active structure
                activeStructure = tunnel.getStructure();
            }
            if (tunnel.getStructure().equals(activeStructure)) {
                activeTunnels.add(tunnel);
            } else {
                // if there are selected tunnels from more then one structure break;
                activeTunnels.clear();
                break;
            }
        }

        if (activeTunnels.size() > 1) {
            setAnalysisGUIEnabled(true);
            //setResiduesGUIEnabled(false);
        } else if (activeTunnels.size() == 1) {
            //setResiduesGUIEnabled(true);
            if (activeStructure.getSnapshotCount() > 1) {
                setDynamicsGUIEnabled(true);
            } else {
                setDynamicsGUIEnabled(false);
            }
        } else {
            //setResiduesGUIEnabled(false);
            setAnalysisGUIEnabled(false);
        }
    }

    private void refreshVolumeTable() {
        // clear table
        DefaultTableModel model = (DefaultTableModel) volumeTable.getModel();
        if (model.getRowCount() > 0) {
            for (int i = model.getRowCount() - 1; i > -1; i--) {
                model.removeRow(i);
            }
        }

        // display the computed tunnels volumes
        for (Tunnel tunnel : macroGridController.getMacrogrids().keySet()) {
            Set<Integer> frames = macroGridController.getMacrogrids().get(tunnel).keySet();
            for (Integer keyframe : frames) {
                MacroGrid grid = macroGridController.getComputedGrid(tunnel, keyframe);
                model.addRow(new Object[]{
                    tunnel.getName() + (frames.size() > 1 ? " (frame: " + keyframe + ")" : ""),
                    grid == null ? "not computed" : String.format("%.2f A", grid.getRealVolume())
                });
            }
        }
    }
    // read & write the properties

    void writeProperties(java.util.Properties p) {
        p.setProperty("version", "1.0");
    }

    void readProperties(java.util.Properties p) {
        String version = p.getProperty("version");
    }

    @Override
    public void tunnelResultAdded(TunnelEvent e) {
        refresh();
    }

    @Override
    public void tunnelResultRemoved(TunnelEvent e) {
        refresh();
        TunnelResult set = e.getTunnelResult();
        if (set != null) {
            for (Tunnel tunnel : set.getTunnels()) {
                // remove the source tunnel
                computedTunnels.remove(tunnel);
                macroGridController.removeComputedGrids(tunnel);
            }
        }
    }

    @Override
    public void tunnelRemoved(TunnelEvent e) {
        refresh();
        if (e.getTunnel() != null) {
            // remove the intersection tunnel
            computedTunnels.remove(e.getTunnel());
            macroGridController.removeComputedGrids(e.getTunnel());
        }
    }

    @Override
    public void activeTunnelsChanged(TunnelEvent e) {
        refresh();
    }

    @Override
    public void activeTunnelSetsChanged() {
        refresh();
    }

    @Override
    public void gridComputed(MacroGridEvent event) {
//        try {
//            FileWriter fstream = new FileWriter("results - volumes.txt", true);
//            BufferedWriter out = new BufferedWriter(fstream);
//            out.write("Struct: " + event.getStructure().getName()
//                    + ", AutomaticROI: " + String.valueOf(macroGridController.getROIType())
//                    + ", Volume: " + String.format("%.2f", event.getGrid().getRealVolume())
//                    + ", Probe:" + String.valueOf(event.getGrid().getProbe())
//                    + ", Extrude:" + String.valueOf(event.getGrid().getExtrude()) + "\n");
//            out.flush();
//            out.close();
//        } catch (IOException ex) {
//            Exceptions.printStackTrace(ex);
//        }
        refreshVolumeTable();
    }

    @Override
    public void gridRemoved(MacroGridEvent event) {
        refreshVolumeTable();
    }

    @Override
    public void similarityComputed(MacroGridSimilarityEvent event) {
        DefaultTableModel model = (DefaultTableModel) similarityTable.getModel();
        model.addRow(new Object[]{event.getT1(), event.getT2(), event.getSimilarity(), event.getIntervals()});
    }

    @Override
    public void residueSimilarityComputed(MacroGridSimilarityEvent event) {
        DefaultTableModel model = (DefaultTableModel) residueSimilarityTable.getModel();
        model.addRow(new Object[]{event.getT1(), event.getT2(), event.getSimilarity()});
    }

    @Override
    public void refreshTunnelResultEvent(TunnelEvent e) {
        // no action
    }
}
