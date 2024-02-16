package cz.caver.visualization.tunnel.aam.gui;

import com.caversoft.color.Color;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.visualization.tunnel.TunnelDataType;
import javax.swing.DefaultComboBoxModel;
import org.openide.awt.ActionID;
import org.openide.util.Lookup;
import org.openide.util.NbBundle;
import org.openide.windows.TopComponent;
import cz.caver.visualization.tunnel.aam.AnimoAminoMinerController;
import cz.caver.visualization.tunnel.gui.StructureTunnelProviderTopComponent;
import cz.caver.visualization.tunnel.molecollar.MoleCollarController;
import cz.caver.visualization.tunnel.properties.AAMPropertyID;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.WorkspaceListener;
import cz.caver.workspace.annotation.WorkspaceMember;
import java.util.HashSet;
import javax.swing.JFileChooser;
import org.openide.windows.WindowManager;
import cz.caver.visualization.IDataType;
import cz.visitlab.visualization.properties.PropertyID;
import cz.caver.visualization.tunnel.workspace.StorableAnimoAminoMinerSettings;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;

/**
 * The {@code AnimoAminoMinerTopComponent} defines a GUI to control
 * AninoAminoMiner visualization. The visualization itself is also rendered
 * directly on top of this component.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
//@TopComponent.Description(preferredID = AnimoAminoMinerTopComponent.UNIQUE_NAME, iconBase = "resources/residue_graph.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
//@TopComponent.Registration(mode = "controller", openAtStartup = false, position = 10)
//@ActionID(category = "Window", id = "#UNIQUE_PACKAGE" + "." + AnimoAminoMinerTopComponent.UNIQUE_NAME)
//@TopComponent.OpenActionRegistration(displayName = "#CTL_AnimoAminoMinerTopComponent", preferredID = AnimoAminoMinerTopComponent.UNIQUE_NAME)
@NbBundle.Messages({
    "CTL_AnimoAminoMinerTopComponent=Residue Graph",
    "UNIQUE_PACKAGE=cz.caver.visualization.tunnel.aam.gui"
})
//@WorkspaceMember(uuid = "7ec9ee64-39a2-471d-9634-1bed28147167", dependecies = {"cz.caver.visualization.tunnel.aam.AnimoAminoMinerController"})
public final class AnimoAminoMinerTopComponent extends StructureTunnelProviderTopComponent<AnimoAminoMinerController> implements WorkspaceListener {

    /**
     * The unique name under which this top component is registered in the
     * window manager.
     */
    public final static String UNIQUE_NAME = "AnimoAminoMinerTopComponent";
    /**
     * The default model for residue property combo box.
     */
    private final DefaultComboBoxModel<GenericProperty> residuePropertyComboBoxModel = new DefaultComboBoxModel<>();
    /**
     * The default model for graph property combo box.
     */
    private final DefaultComboBoxModel<GenericProperty> graphPropertyComboBoxModel = new DefaultComboBoxModel<>();

    /**
     * Constructs and initializes new AnimoAminoMiner top component with default
     * settings.
     */
    public AnimoAminoMinerTopComponent() {
        super(AnimoAminoMinerController.class, Bundle.CTL_AnimoAminoMinerTopComponent(), "");

        // Initialize all components.
        initComponents();

        // Fill the property comboboxes.
        residuePropertyComboBoxModel.addElement(PropertyController_OLD.getDefault().getProperty(PropertyID.HYDROPHOBICITY));
        residuePropertyComboBoxModel.addElement(PropertyController_OLD.getDefault().getProperty(PropertyID.CHARGE));
        residuePropertyComboBoxModel.addElement(PropertyController_OLD.getDefault().getProperty(PropertyID.DONORS_ACCEPTORS));
        residuePropertyComboBoxModel.addElement(PropertyController_OLD.getDefault().getProperty(AAMPropertyID.RESIDUE_INFLUENCE));
        residuePropertyComboBoxModel.addElement(PropertyController_OLD.getDefault().getProperty(AAMPropertyID.TUNNEL_ID));

        graphPropertyComboBoxModel.addElement(PropertyController_OLD.getDefault().getProperty(PropertyID.TIME));
        graphPropertyComboBoxModel.addElement(PropertyController_OLD.getDefault().getProperty(AAMPropertyID.TUNNEL_LENGTH));
        graphPropertyComboBoxModel.addElement(PropertyController_OLD.getDefault().getProperty(AAMPropertyID.TUNNEL_MAXRADIUS));
        graphPropertyComboBoxModel.addElement(PropertyController_OLD.getDefault().getProperty(AAMPropertyID.TUNNEL_ID));

        refreshComboBoxes(true);
        validateAnalyzeButton();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public IDataType getDataType() {
        return TunnelDataType.AAM;
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        computeButton = new javax.swing.JButton();
        tunnelComboBox = new javax.swing.JComboBox<>();
        residueColoredByLabel = new javax.swing.JLabel();
        residuePropertyComboBox = new javax.swing.JComboBox();
        structureLabel = new javax.swing.JLabel();
        structureComboBox = new javax.swing.JComboBox<>();
        tunnelLabel = new javax.swing.JLabel();
        shapeCheckBox = new javax.swing.JCheckBox();
        graphColoredByLabel = new javax.swing.JLabel();
        graphPropertyComboBox = new javax.swing.JComboBox();
        animoAminoMinerPanel = new cz.caver.visualization.tunnel.aam.gui.AnimoAminoMinerPanel();
        compareButton = new javax.swing.JButton();
        importButton = new javax.swing.JButton();

        setMaximumSize(new java.awt.Dimension(360, 2147483647));

        computeButton.setBackground(Color.CAVER_ORANGE);
        org.openide.awt.Mnemonics.setLocalizedText(computeButton, org.openide.util.NbBundle.getMessage(AnimoAminoMinerTopComponent.class, "AnimoAminoMinerTopComponent.computeButton.text")); // NOI18N
        computeButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                computeButtonActionPerformed(evt);
            }
        });

        tunnelComboBox.setModel(tunnelComboBoxModel);
        tunnelComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                tunnelComboBoxActionPerformed(evt);
            }
        });

        residueColoredByLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(residueColoredByLabel, org.openide.util.NbBundle.getMessage(AnimoAminoMinerTopComponent.class, "AnimoAminoMinerTopComponent.residueColoredByLabel.text")); // NOI18N
        residueColoredByLabel.setToolTipText(org.openide.util.NbBundle.getMessage(AnimoAminoMinerTopComponent.class, "AnimoAminoMinerTopComponent.residueColoredByLabel.toolTipText")); // NOI18N

        residuePropertyComboBox.setModel(residuePropertyComboBoxModel);
        residuePropertyComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                residuePropertyComboBoxActionPerformed(evt);
            }
        });

        structureLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(structureLabel, org.openide.util.NbBundle.getMessage(AnimoAminoMinerTopComponent.class, "AnimoAminoMinerTopComponent.structureLabel.text")); // NOI18N
        structureLabel.setToolTipText(org.openide.util.NbBundle.getMessage(AnimoAminoMinerTopComponent.class, "AnimoAminoMinerTopComponent.structureLabel.toolTipText")); // NOI18N

        structureComboBox.setModel(structureComboBoxModel);

        tunnelLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(tunnelLabel, org.openide.util.NbBundle.getMessage(AnimoAminoMinerTopComponent.class, "AnimoAminoMinerTopComponent.tunnelLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(shapeCheckBox, org.openide.util.NbBundle.getMessage(AnimoAminoMinerTopComponent.class, "AnimoAminoMinerTopComponent.shapeCheckBox.text")); // NOI18N
        shapeCheckBox.setActionCommand(org.openide.util.NbBundle.getMessage(AnimoAminoMinerTopComponent.class, "AnimoAminoMinerTopComponent.shapeCheckBox.actionCommand")); // NOI18N
        shapeCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                shapeCheckBoxActionPerformed(evt);
            }
        });

        graphColoredByLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(graphColoredByLabel, org.openide.util.NbBundle.getMessage(AnimoAminoMinerTopComponent.class, "AnimoAminoMinerTopComponent.graphColoredByLabel.text")); // NOI18N

        graphPropertyComboBox.setModel(graphPropertyComboBoxModel);
        graphPropertyComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                graphPropertyComboBoxActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout animoAminoMinerPanelLayout = new javax.swing.GroupLayout(animoAminoMinerPanel);
        animoAminoMinerPanel.setLayout(animoAminoMinerPanelLayout);
        animoAminoMinerPanelLayout.setHorizontalGroup(
            animoAminoMinerPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 884, Short.MAX_VALUE)
        );
        animoAminoMinerPanelLayout.setVerticalGroup(
            animoAminoMinerPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 377, Short.MAX_VALUE)
        );

        org.openide.awt.Mnemonics.setLocalizedText(compareButton, org.openide.util.NbBundle.getMessage(AnimoAminoMinerTopComponent.class, "AnimoAminoMinerTopComponent.compareButton.text")); // NOI18N
        compareButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                compareButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(importButton, org.openide.util.NbBundle.getMessage(AnimoAminoMinerTopComponent.class, "AnimoAminoMinerTopComponent.importButton.text")); // NOI18N
        importButton.setToolTipText(org.openide.util.NbBundle.getMessage(AnimoAminoMinerTopComponent.class, "AnimoAminoMinerTopComponent.importButton.toolTipText")); // NOI18N
        importButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                importButtonActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGap(5, 5, 5)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(structureLabel)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(structureComboBox, 0, 107, Short.MAX_VALUE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(tunnelLabel)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(tunnelComboBox, 0, 97, Short.MAX_VALUE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(computeButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(compareButton)
                        .addGap(4, 4, 4)
                        .addComponent(importButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(graphColoredByLabel)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(graphPropertyComboBox, 0, 107, Short.MAX_VALUE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(residueColoredByLabel)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(residuePropertyComboBox, 0, 107, Short.MAX_VALUE)
                        .addGap(5, 5, 5)
                        .addComponent(shapeCheckBox))
                    .addComponent(animoAminoMinerPanel, javax.swing.GroupLayout.DEFAULT_SIZE, 1084, Short.MAX_VALUE))
                .addGap(5, 5, 5))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGap(5, 5, 5)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(computeButton)
                    .addComponent(tunnelComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(residueColoredByLabel)
                    .addComponent(residuePropertyComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(structureLabel)
                    .addComponent(structureComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(tunnelLabel)
                    .addComponent(shapeCheckBox)
                    .addComponent(graphColoredByLabel)
                    .addComponent(graphPropertyComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(compareButton)
                    .addComponent(importButton))
                .addGap(5, 5, 5)
                .addComponent(animoAminoMinerPanel, javax.swing.GroupLayout.DEFAULT_SIZE, 377, Short.MAX_VALUE)
                .addGap(5, 5, 5))
        );
    }// </editor-fold>//GEN-END:initComponents

    /**
     * Invoked when a user clicks on the 'Compute' button. Starts a computation
     * of a new residue graph for the current tunnel.
     *
     * @param evt the action event responsible for the invocation
     */
    private void computeButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_computeButtonActionPerformed
        // disable all GUI components
        setGUIEnabled(false, false);

        controller.computeAsync((Tunnel) tunnelComboBoxModel.getSelectedItem())
                .whenComplete((r, t) -> {
                    // either fnished or failed, re-enable all GUI components
                    WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true));
                });
    }//GEN-LAST:event_computeButtonActionPerformed

    /**
     * Invoked when a user changes the preferred property used to color
     * residues.
     *
     * @param evt the action event responsible for the invocation
     */
    private void residuePropertyComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_residuePropertyComboBoxActionPerformed
        ((AnimoAminoMinerPlot) animoAminoMinerPanel.getChart().getPlot()).
                setResidueColoringProperty(
                        (GenericProperty) residuePropertyComboBoxModel.getSelectedItem()
                );
    }//GEN-LAST:event_residuePropertyComboBoxActionPerformed

    /**
     * Invoked when a user changes the current active tunnel.
     *
     * @param evt the action event responsible for the invocation
     */
    private void tunnelComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_tunnelComboBoxActionPerformed
        if (notify) {
            controller.setActiveTunnel((Tunnel) tunnelComboBoxModel.getSelectedItem());
        }
    }//GEN-LAST:event_tunnelComboBoxActionPerformed

    /**
     * Invoked when a user changes the preferred shape of the amino acids bars.
     *
     * @param evt the action event responsible for the invocation
     */
    private void shapeCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_shapeCheckBoxActionPerformed
        ((AnimoAminoMinerPlot) animoAminoMinerPanel.getChart().getPlot()).setUseCoarseShape(!shapeCheckBox.isSelected());
    }//GEN-LAST:event_shapeCheckBoxActionPerformed

    /**
     * Invoked when a user changes the preferred property used to color tunnel
     * shape graphs.
     *
     * @param evt the action event responsible for the invocation
     */
    private void graphPropertyComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_graphPropertyComboBoxActionPerformed
        ((AnimoAminoMinerPlot) animoAminoMinerPanel.getChart().getPlot()).
                setGraphColoringProperty(
                        (GenericProperty) graphPropertyComboBoxModel.getSelectedItem()
                );
    }//GEN-LAST:event_graphPropertyComboBoxActionPerformed

    private void compareButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_compareButtonActionPerformed
        // disable all GUI components
        setGUIEnabled(false, false);

        TunnelController tc = Lookup.getDefault().lookup(TunnelController.class);
        controller.compareAsync(new HashSet<>(tc.getActiveDataItems()))
                .whenComplete((r, t) -> {
                    // either fnished or failed, re-enable all GUI components
                    WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true));
                });
    }//GEN-LAST:event_compareButtonActionPerformed

    private void importButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_importButtonActionPerformed
        Tunnel tunnel = (Tunnel) tunnelComboBoxModel.getSelectedItem();
        if (tunnel != null) {
            JFileChooser chooser = new JFileChooser();
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                MoleCollarController.getDefault().setSourceFolder(tunnel, chooser.getSelectedFile());
            }
        }
    }//GEN-LAST:event_importButtonActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private cz.caver.visualization.tunnel.aam.gui.AnimoAminoMinerPanel animoAminoMinerPanel;
    private javax.swing.JButton compareButton;
    private javax.swing.JButton computeButton;
    private javax.swing.JLabel graphColoredByLabel;
    private javax.swing.JComboBox graphPropertyComboBox;
    private javax.swing.JButton importButton;
    private javax.swing.JLabel residueColoredByLabel;
    private javax.swing.JComboBox residuePropertyComboBox;
    private javax.swing.JCheckBox shapeCheckBox;
    private javax.swing.JComboBox<Structure> structureComboBox;
    private javax.swing.JLabel structureLabel;
    private javax.swing.JComboBox<Tunnel> tunnelComboBox;
    private javax.swing.JLabel tunnelLabel;
    // End of variables declaration//GEN-END:variables

    /**
     * {@inheritDoc}
     */
    @Override
    protected void setGUIEnabled(boolean enabled) {
        setGUIEnabled(enabled, true);
    }

    private void setGUIEnabled(boolean enabled, boolean excludeStructureCombo) {
        if (excludeStructureCombo) {
            // enable/disable structure combo box GUI - witout taking into account the given parameter
            if (structureComboBoxModel.getSize() > 0) {
                structureComboBox.setEnabled(true);
            } else {
                structureComboBox.setEnabled(false);
            }
        } else {
            structureComboBox.setEnabled(enabled);
        }

        computeButton.setEnabled(enabled);
        if (!enabled) {
            compareButton.setEnabled(enabled);
        } else {
            validateAnalyzeButton();
        }
        tunnelComboBox.setEnabled(enabled);
        importButton.setEnabled(enabled);
        residuePropertyComboBox.setEnabled(enabled);
        graphPropertyComboBox.setEnabled(enabled);
        shapeCheckBox.setEnabled(enabled);
    }

    /**
     * Enables or disables the 'Analyze Selected Tunnels' based on the number of
     * selected tunnels.
     */
    private void validateAnalyzeButton() {
        compareButton.setEnabled(tunnelController.getActiveDataItemsCount() > 0);
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the 'Analyze Selected Tunnels' will be enabled or disabled
     * based on the number of selected tunnels.
     */
    @Override
    public void activeTunnelsChanged(TunnelEvent e) {
        validateAnalyzeButton();
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the 'Analyze Selected Tunnels' will be enabled or disabled
     * based on the number of selected tunnels.
     */
    @Override
    public void activeTunnelSetsChanged() {
        validateAnalyzeButton();
    }

    //////////////// WorkspaceListener Interface Implementation ////////////////
    /**
     * {@inheritDoc}
     * <p>
     * Stores the current AnimoAminoMiner settings.
     */
    @Override
    public Object save(SaveContext context) throws Exception {
        StorableAnimoAminoMinerSettings storableSettings = new StorableAnimoAminoMinerSettings();
        // TODO somehow move this to the plot;
        storableSettings.graphColoringPropertyID = PropertyController_OLD.getDefault().getIdentifier((GenericProperty) graphPropertyComboBoxModel.getSelectedItem());
        storableSettings.residuesColoringPropertyID = PropertyController_OLD.getDefault().getIdentifier((GenericProperty) residuePropertyComboBoxModel.getSelectedItem());
        storableSettings.useCoarseShape = !shapeCheckBox.isSelected(); // GUI uses Detailed 

        //((GenericProperty) graphPropertyComboBoxModel.getSelectedItem()).getIdentifier();
        return storableSettings;
    }

    /**
     * {@inheritDoc}
     * <p>
     * Loads the current AnimoAminoMiner settings.
     */
    @Override
    public void load(Object data, LoadContext context) throws Exception {
        StorableAnimoAminoMinerSettings storableSettings = (StorableAnimoAminoMinerSettings) data;
        graphPropertyComboBoxModel.setSelectedItem(PropertyController_OLD.getDefault().getProperty(storableSettings.graphColoringPropertyID));
        residuePropertyComboBoxModel.setSelectedItem(PropertyController_OLD.getDefault().getProperty(storableSettings.residuesColoringPropertyID));
        shapeCheckBox.setSelected(!storableSettings.useCoarseShape); // GUI uses Detailed
    }
    //////////////// End of WorkspaceListener Interface Implementation ////////////////
}
