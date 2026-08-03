package cz.caver.nma.gui;

import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelListener;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionListener;
import cz.caver.nma.NMACombinationEvent;
import cz.caver.nma.NMACombinationListener;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMAEvent;
import cz.caver.nma.NMAListener;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.IDataType;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.WorkspaceStateListener;
import cz.visitlab.structure.controller.IStructureActivityListener;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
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
@TopComponent.Description(preferredID = CombineNMATopComponent.UNIQUE_NAME, iconBase = "resources/logo-COMB.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "settings", openAtStartup = false, position = 10)
@ActionID(category = "Window", id = "#PACKAGE_CombineNMATopComponent" + "." + CombineNMATopComponent.UNIQUE_NAME)
@ActionReferences({
    @ActionReference(path = "Menu/NMA", position = 5, separatorAfter = 6),
    @ActionReference(path = "Toolbars/Computation", position = 7)})
@TopComponent.OpenActionRegistration(displayName = "#CTL_CombineNMATopComponent", preferredID = CombineNMATopComponent.UNIQUE_NAME)
@NbBundle.Messages({
    "CTL_CombineNMATopComponent=Combine Normal Mode Analysis",
    "HINT_CombineNMATopComponent=Combine Normal Mode Analysis",
    "PACKAGE_CombineNMATopComponent=cz.caver.nma.gui"
})
public final class CombineNMATopComponent extends TopComponent implements NMAListener, NMACombinationListener, StructureListener, IStructureActivityListener, StructureModificationListener,
        WorkspaceStateListener, TunnelListener, SelectionListener {

    private static final com.caversoft.log.Log LOG = new com.caversoft.log.Log(CombineNMATopComponent.class);

    /**
     * The unique name under which this top component is registered in the
     * window manager.
     */
    public final static String UNIQUE_NAME = "CombineNMATopComponent";
    private final NMAController nmaController;
    private final StructureController structureController;
    private final WorkspaceController workspaceController;
    protected final TunnelController tunnelController;
    /**
     * The default model for Combined Chart combo box.
     */
    public final DefaultComboBoxModel<GenericProperty> combinedChartComboBoxModel = new DefaultComboBoxModel<>();

    public CombineNMATopComponent() {
        // The super constructors registers automatically this as a listener.
        //super(NMAController.class, Bundle.CTL_CombineNMATopComponent(), "", false);
        nmaController = Lookup.getDefault().lookup(NMAController.class);
        structureController = Lookup.getDefault().lookup(StructureController.class);
        workspaceController = Lookup.getDefault().lookup(WorkspaceController.class);
        tunnelController = Lookup.getDefault().lookup(TunnelController.class);

        setName(Bundle.CTL_CombineNMATopComponent());
        setToolTipText(Bundle.HINT_CombineNMATopComponent());
        // Initialize all components.
        initComponents();
        init();

        refresh();
        refreshComboBoxes(true);
    }

    private void init() {
        structureController.addStructureListener(this);
        structureController.addStructureActivityListener(this);
        structureController.addStructureModificationListener(this);
//        nmaController.addNMAEventListener(this);
        tunnelController.addTunnelEventListener(this);
        nmaController.registerListener(this);
        workspaceController.addWorkspaceStateListener(this);

        java.awt.Container p = combineNMAPanel1.getParent();
        LOG.debug("CNMV parent = " + (p != null ? p.getClass().getName() : "null"));
        LOG.debug("CNMV parent layout = " + (p != null && p.getLayout() != null ? p.getLayout().getClass().getName() : "null"));
        LOG.debug("CNMV parent's parent = " + (p != null && p.getParent() != null ? p.getParent().getClass().getName() : "null"));

        // Two-decimal display for the conformer amplitude spinner. Set here rather
        // than in the form because the form owns the MODEL and regenerating
        // initComponents() would drop an editor property added there by hand.
        conformerAmplitudeSpinner.setEditor(
                new javax.swing.JSpinner.NumberEditor(conformerAmplitudeSpinner, "0.00"));

        // Publish the initial value so the controller and the widget agree before
        // the user touches anything.
        nmaController.setConformerAmplitude(getConformerAmplitudeValue());

        // Static tooltips, harmonised into Bundle.properties (see installTooltips()).
        installTooltips();
    }

    /**
     * @return the TRAJECTORY amplitude currently shown in the spinner
     */
    public float getConformerAmplitudeValue() {
        return ((Number) conformerAmplitudeSpinner.getValue()).floatValue();
    }

    /**
     * Suppresses {@link #conformerAmplitudeSpinnerStateChanged} while the spinner
     * is written programmatically. See setConformerAmplitudeValue.
     */
    private boolean suppressConformerAmplitudeEvents = false;

    /**
     * Writes a trajectory amplitude into the spinner, for workspace restore.
     * <p>
     * Same treatment as the SNMV screening slider: a suppression flag so the
     * restore does not bounce back into the controller, clamping to the model's
     * own bounds rather than throwing, and a WARN naming the offending value.
     *
     * @param value the restored trajectory amplitude
     */
    public void setConformerAmplitudeValue(float value) {
        if (conformerAmplitudeSpinner == null) {
            return;
        }
        javax.swing.SpinnerNumberModel model
                = (javax.swing.SpinnerNumberModel) conformerAmplitudeSpinner.getModel();
        double min = ((Number) model.getMinimum()).doubleValue();
        double max = ((Number) model.getMaximum()).doubleValue();

        double clamped = value;
        if (clamped < min || clamped > max) {
            clamped = Math.max(min, Math.min(max, clamped));
            LOG.warn("Restored trajectory amplitude " + value + " is outside the spinner range ["
                    + min + ", " + max + "]; clamped to " + clamped
                    + ". Conformers generated at the stored value are not reproducible"
                    + " from this workspace.");
        }

        suppressConformerAmplitudeEvents = true;
        try {
            conformerAmplitudeSpinner.setValue(clamped);
        } finally {
            suppressConformerAmplitudeEvents = false;
        }

        nmaController.setConformerAmplitude((float) clamped);
    }

    /**
     * Resolves a static tooltip string from {@code Bundle.properties} by component
     * name, i.e. the {@code CombineNMATopComponent.<name>.toolTipText} key.
     */
    private static String tip(String componentName) {
        return org.openide.util.NbBundle.getMessage(
                CombineNMATopComponent.class, "CombineNMATopComponent." + componentName + ".toolTipText");
    }

    /**
     * Installs every static tooltip from {@code Bundle.properties}, keeping all fixed
     * tooltip text in one place. There are no state-dependent tooltips here.
     */
    private void installTooltips() {
        tunnelPropertyCombinedLabel.setToolTipText(tip("tunnelPropertyCombinedLabel"));
        combinedChartComboBox.setToolTipText(tip("combinedChartComboBox"));
        compositionButton.setToolTipText(tip("compositionButton"));
        detailedHeadersCheckBox.setToolTipText(tip("detailedHeadersCheckBox"));
        combinationReadoutLabel.setToolTipText(tip("combinationReadoutLabel"));
    }

    public void updateCombinationReadout() {
        if (combinationReadoutLabel == null) {
            return;
        }
        String text = " Combination: — ";
        if (combineNMAPanel1 != null
                && combineNMAPanel1.getChart() != null
                && combineNMAPanel1.getChart().getPlot() instanceof CombineNMAPlot) {
            CombineNMAPlot plot = (CombineNMAPlot) combineNMAPanel1.getChart().getPlot();
            NMACombination combo = plot.getHoveredCombination();
            if (combo == null) {
                combo = plot.findSelectedCombination();
            }
            if (combo != null) {
                text = " Combination: " + plot.formatCombination(combo) + " ";
            }
        }
        final String finalText = text;
        if (javax.swing.SwingUtilities.isEventDispatchThread()) {
            combinationReadoutLabel.setText(finalText);
        } else {
            javax.swing.SwingUtilities.invokeLater(() -> combinationReadoutLabel.setText(finalText));
        }
    }

    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        nmaTunnelPanel = new javax.swing.JPanel();
        combinedChartComboBox = new javax.swing.JComboBox<>();
        compositionButton = new javax.swing.JButton();
        tunnelPropertyCombinedLabel = new javax.swing.JLabel();
        detailedHeadersCheckBox = new javax.swing.JCheckBox();
        includeRigidWallMotionCheckBox = new javax.swing.JCheckBox();
        conformerAmplitudeLabel = new javax.swing.JLabel();
        conformerAmplitudeSpinner = new javax.swing.JSpinner();
        combinationReadoutLabel = new javax.swing.JLabel();
        combineNMAPanel1 = new cz.caver.nma.gui.CombineNMAPanel();

        setMaximumSize(new java.awt.Dimension(360, 2147483647));

        nmaTunnelPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.nmaTunnelPanel.border.title"))); // NOI18N

        combinedChartComboBox.setModel(combinedChartComboBoxModel);
        combinedChartComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                combinedChartComboBoxActionPerformed(evt);
            }
        });

        compositionButton.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(compositionButton, org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.compositionButton.text")); // NOI18N
        compositionButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                compositionButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(tunnelPropertyCombinedLabel, org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.tunnelPropertyCombinedLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(detailedHeadersCheckBox, org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.detailedHeadersCheckBox.text")); // NOI18N
        detailedHeadersCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                detailedHeadersCheckBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(includeRigidWallMotionCheckBox, org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.includeRigidWallMotionCheckBox.text")); // NOI18N
        includeRigidWallMotionCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                includeRigidWallMotionCheckBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(conformerAmplitudeLabel, org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.conformerAmplitudeLabel.text")); // NOI18N
        conformerAmplitudeLabel.setToolTipText(org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.conformerAmplitudeLabel.toolTipText")); // NOI18N

        conformerAmplitudeSpinner.setModel(new javax.swing.SpinnerNumberModel(5.0d, -30.0d, 30.0d, 0.01d));
        conformerAmplitudeSpinner.setToolTipText(org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.conformerAmplitudeSpinner.toolTipText")); // NOI18N
        conformerAmplitudeSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                conformerAmplitudeSpinnerStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(combinationReadoutLabel, org.openide.util.NbBundle.getMessage(CombineNMATopComponent.class, "CombineNMATopComponent.combinationReadoutLabel.text")); // NOI18N

        javax.swing.GroupLayout nmaTunnelPanelLayout = new javax.swing.GroupLayout(nmaTunnelPanel);
        nmaTunnelPanel.setLayout(nmaTunnelPanelLayout);
        nmaTunnelPanelLayout.setHorizontalGroup(
            nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                        .addComponent(tunnelPropertyCombinedLabel)
                        .addGap(10, 10, 10)
                        .addComponent(combinedChartComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, 141, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(compositionButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 33, Short.MAX_VALUE)
                        .addComponent(detailedHeadersCheckBox))
                    .addComponent(includeRigidWallMotionCheckBox)
                    .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                        .addComponent(conformerAmplitudeLabel)
                        .addGap(10, 10, 10)
                        .addComponent(conformerAmplitudeSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(0, 0, Short.MAX_VALUE))
                    .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                        .addComponent(combinationReadoutLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 254, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addContainerGap())
        );
        nmaTunnelPanelLayout.setVerticalGroup(
            nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                .addGap(4, 4, 4)
                .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(detailedHeadersCheckBox)
                    .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(combinedChartComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addComponent(tunnelPropertyCombinedLabel)
                        .addComponent(compositionButton)))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(includeRigidWallMotionCheckBox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(conformerAmplitudeLabel)
                    .addComponent(conformerAmplitudeSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(combinationReadoutLabel))
        );

        javax.swing.GroupLayout combineNMAPanel1Layout = new javax.swing.GroupLayout(combineNMAPanel1);
        combineNMAPanel1.setLayout(combineNMAPanel1Layout);
        combineNMAPanel1Layout.setHorizontalGroup(
            combineNMAPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 0, Short.MAX_VALUE)
        );
        combineNMAPanel1Layout.setVerticalGroup(
            combineNMAPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 431, Short.MAX_VALUE)
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addGap(5, 5, 5)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(combineNMAPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(nmaTunnelPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(5, 5, 5))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(nmaTunnelPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(combineNMAPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void combinedChartComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_combinedChartComboBoxActionPerformed
        if (combinedChartComboBoxModel.getSelectedItem() != null) {
            GenericProperty pro = (GenericProperty) combinedChartComboBoxModel.getSelectedItem();
            nmaController.setSelGenericPropCombinedByStruct(nmaController.getSelectedStructure(), pro);
        }

        //        testUpdateLegendandChart();
        if (nmaController.getDataset(NMADataType.COMBINE) != null) {
            nmaController.getDataset(NMADataType.COMBINE).repaintJFreeChart();
        }
        refreshWallSwayCheckbox();
    }//GEN-LAST:event_combinedChartComboBoxActionPerformed

    private void compositionButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_compositionButtonActionPerformed
        Structure selectedStructure = getSelectedStructure();
        if (selectedStructure == null) {
            return;
        }

        nmaController.testModeExploration(selectedStructure, true);

        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(selectedStructure);
        if (nmaResult.isPresent()) {
            nmaController.computeCompositionChart_2(nmaResult.get(),
                    // =================== tunnelController.getLastActiveTunnel()
                    nmaController.getActiveTunnelByStruct(selectedStructure))
                    .whenComplete((r, t) -> {
                        // either fnished or failed, re-enable all GUI components
                        WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false));
                    });
        }
    }//GEN-LAST:event_compositionButtonActionPerformed

    private void detailedHeadersCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_detailedHeadersCheckBoxActionPerformed
        if (combineNMAPanel1 == null
                || combineNMAPanel1.getChart() == null
                || !(combineNMAPanel1.getChart().getPlot() instanceof CombineNMAPlot)) {
            return;
        }
        CombineNMAPlot plot = (CombineNMAPlot) combineNMAPanel1.getChart().getPlot();
        plot.setDetailedHeaders(detailedHeadersCheckBox.isSelected());
    }//GEN-LAST:event_detailedHeadersCheckBoxActionPerformed

    private void includeRigidWallMotionCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_includeRigidWallMotionCheckBoxActionPerformed
        WallSwaySupport.applyToggle(nmaController, includeRigidWallMotionCheckBox.isSelected());
    }//GEN-LAST:event_includeRigidWallMotionCheckBoxActionPerformed

    private void conformerAmplitudeSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_conformerAmplitudeSpinnerStateChanged
        // Programmatic writes (workspace restore) must not bounce back.
        if (suppressConformerAmplitudeEvents) {
            return;
        }
        // Publish to the controller ONLY. Deliberately no chart recompute, no cache
        // invalidation and no repaint: this amplitude governs generated conformers,
        // and the chart cells were computed at the SNMV screening amplitude. Making
        // this trigger a rebuild would invalidate the very chart the user is about
        // to select a column from.
        nmaController.setConformerAmplitude(getConformerAmplitudeValue());
        // The hover readout multiplies K by this value, so refresh it in place.
        updateCombinationReadout();
    }//GEN-LAST:event_conformerAmplitudeSpinnerStateChanged

    /**
     * Re-evaluates the wall-sway checkbox enabled state, tooltip and tick from the
     * current combined property, COMBINE dataset and shared flag. Called on
     * property-combo change, on activation and on refresh, and by the shared toggle
     * completion so both charts stay in sync. Enabled only for SPHERE OVERLAP on a
     * chart that carries totals.
     */
    public void refreshWallSwayCheckbox() {
        GenericProperty selected = (GenericProperty) combinedChartComboBoxModel.getSelectedItem();
        WallSwaySupport.updateCheckbox(includeRigidWallMotionCheckBox, nmaController, selected, NMADataType.COMBINE);
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JLabel combinationReadoutLabel;
    private cz.caver.nma.gui.CombineNMAPanel combineNMAPanel1;
    private javax.swing.JComboBox<GenericProperty> combinedChartComboBox;
    private javax.swing.JButton compositionButton;
    private javax.swing.JCheckBox detailedHeadersCheckBox;
    private javax.swing.JLabel conformerAmplitudeLabel;
    private javax.swing.JSpinner conformerAmplitudeSpinner;
    private javax.swing.JCheckBox includeRigidWallMotionCheckBox;
    private javax.swing.JPanel nmaTunnelPanel;
    private javax.swing.JLabel tunnelPropertyCombinedLabel;
    // End of variables declaration//GEN-END:variables

    public void refreshComboBoxes(boolean refreshNma) {
        Structure structure = getSelectedStructure();
        if (refreshNma) {
            // get selected genericproperty           
            nmaController.setSelGenericPropCombinedByStruct(structure, (GenericProperty) combinedChartComboBoxModel.getSelectedItem());
            combinedChartComboBoxModel.removeAllElements();
            combinedChartComboBoxModel.addElement((GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_OVERLAP));
            combinedChartComboBoxModel.addElement((GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS));
            combinedChartComboBoxModel.addElement((GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS_CHANGE));
            combinedChartComboBoxModel.addElement((GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_FLUCTUATION));

            if (nmaController.getSelGenericPropCombinedByStruct(structure) != null) {
                combinedChartComboBoxModel.setSelectedItem(nmaController.getSelGenericPropCombinedByStruct(structure));
            }
        }
        // enable/disable rest of GUI
        if (nmaController.getTempComputedForChainListByStruct(structure) != null
                && new ArrayList<>(structure.getChains(new HashSet(nmaController.getTempComputedForChainListByStruct(structure)))).size() > 0) {
            setGUIEnabled(true, true);
        } else {
            setGUIEnabled(false, true);
        }
    }

    public void setGUIEnabled(boolean enabled, boolean excludeImport) {
        setTunnelAnalysisGUIEnabled(true);

        combineNMAPanel1.repaint();
    }

    public void setTunnelAnalysisGUIEnabled(boolean enabled) {
        Structure structure = nmaController.getSelectedStructure();
        Boolean combBool = nmaController.getActiveTunnelByStruct(structure) != null
                && nmaController.getLatestCompletedNMAResultByStructure(getSelectedStructure()).isPresent()
                && nmaController.getActiveCombinationNMACountByStruct(getSelectedStructure()) >= 2
                && nmaController.getSelGenericPropCombinedByStruct(getSelectedStructure()) != null;
        combinedChartComboBox.setEnabled(combBool);

        compositionButton.setEnabled(combBool);
    }

    public CombineNMAPanel getCombineNMAPanel1() {
        return combineNMAPanel1;
    }

    /**
     * Returns currently selected structure for channel computation.
     *
     * @return
     */
    private Structure getSelectedStructure() {
        if (structureController != null) {
            if (structureController.getActiveDataItemsCount() != 1) {
                return null;
            }
            return structureController.getFirstActiveDataItem();
        } else {
            return Lookup.getDefault().lookup(StructureController.class).getFirstActiveDataItem();
        }
    }

    public DefaultComboBoxModel<GenericProperty> getCombinedChartComboBoxModel() {
        return combinedChartComboBoxModel;
    }

    public JComboBox<GenericProperty> getCombinedChartComboBox() {
        return combinedChartComboBox;
    }

    public JButton getCompositionButton() {
        return compositionButton;
    }

    @Override
    public void nmaResultAdded(NMAEvent e) {
        if (!structureController.getActiveDataItems().isEmpty()) {
            setGUIEnabled(true, false);
        }

        refresh();
        refreshComboBoxes(true);
        repaint();
    }

    @Override
    public void nmaResultRemoved(NMAEvent e) {
        refreshComboBoxes(true);
    }

    @Override
    public void nmaRemoved(NMAEvent e) {
        refreshComboBoxes(true);
    }

    @Override
    public void activeNMAsChanged(NMAEvent e) {
        refreshComboBoxes(true);
    }

    @Override
    public void activeNMASetsChanged() {

    }

    @Override
    public void refreshNMAResultEvent(NMAEvent e) {

    }

    @Override
    public IDataType getDataType() {
        return NMADataType.COMBINE;
    }

    @Override
    public void onDatasetReplaced(IDataType visType, IDataset<? extends IDataItem_OLD> dataset) {
        // Only this chart's dataset. Re-evaluate the wall-sway checkbox as soon as a
        // recomputed dataset is set, so it enables on a fresh compute (including
        // after a workspace load) without needing the component closed and reopened.
        if (!NMADataType.COMBINE.equals(visType)) {
            return;
        }
        SwingUtilities.invokeLater(this::refreshWallSwayCheckbox);
    }

    @Override
    public void structureAdded(StructureEvent e) {

    }

    @Override
    public void structureRemoved(StructureEvent e) {
        refreshComboBoxes(true);
    }

    private void setWindowTitle(final String title) {
        if (title == null) {
            setName(cz.caver.nma.gui.Bundle.CTL_CombineNMATopComponent());
        } else {
            setName(cz.caver.nma.gui.Bundle.CTL_CombineNMATopComponent() + " (" + title + ")");
        }
    }

    /**
     * Resets all container panels and disables all GUI components.
     */
    private void refreshGUI() {
        // window title with current structure is cleared
        setWindowTitle(null);

        revalidate();
        setGUIEnabled(false, false);
    }

    public void refresh() {
        refreshGUI();

        Structure structure = getSelectedStructure();
        if (structure == null) {
            setGUIEnabled(false, true);
            refreshWallSwayCheckbox();
            return;
        }

        // currently active structure is set
        setWindowTitle(structure.getName());

        refreshWallSwayCheckbox();
    }

    @Override
    protected void componentActivated() {
        super.componentActivated();
        refreshWallSwayCheckbox();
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
        refreshComboBoxes(false);
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        refresh();
        refreshComboBoxes(true);
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        refresh();
        refreshComboBoxes(true);
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {

    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {

    }

    @Override
    public void onWorkspaceSaveStarted() {

    }

    @Override
    public void onWorkspaceSaveFinished() {

    }

    @Override
    public void onWorkspaceLoadStarted() {

    }

    @Override
    public void onWorkspaceLoadFinished() {

    }

    @Override
    public void tunnelResultAdded(TunnelEvent e) {
        refreshComboBoxes(false);
    }

    @Override
    public void tunnelResultRemoved(TunnelEvent e) {
        refreshComboBoxes(false);
    }

    @Override
    public void tunnelRemoved(TunnelEvent e) {
        refreshComboBoxes(false);
    }

    @Override
    public void activeTunnelsChanged(TunnelEvent e) {
        refreshComboBoxes(false);
    }

    @Override
    public void activeTunnelSetsChanged() {
        refreshComboBoxes(false);
    }

    @Override
    public void refreshTunnelResultEvent(TunnelEvent e) {
        refreshComboBoxes(false);
    }

    @Override
    public void selectionAdded(GlobalSelection selection) {
        refreshComboBoxes(false);
    }

    @Override
    public void selectionRemoved(GlobalSelection selection) {
        refreshComboBoxes(false);
    }

    @Override
    public void selectionPropertiesChanged(GlobalSelection selection) {

    }

    @Override
    public void activeNMACombinationsChanged(NMACombinationEvent e) {
        refreshComboBoxes(false);
    }

    @Override
    public void activeNMACombinationSetsChanged() {

    }

    @Override
    public void nmaBatchProcessingComplete() {

    }
}
