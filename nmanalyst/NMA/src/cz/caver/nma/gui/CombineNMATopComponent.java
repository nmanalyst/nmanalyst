package cz.caver.nma.gui;

import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.gui.undertesting.AbstractTopComponent;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import cz.caver.visualization.properties.GenericProperty;
import java.util.ArrayList;
import java.util.List;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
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
@TopComponent.Description(preferredID = CombineNMATopComponent.UNIQUE_NAME, iconBase = "resources/residue_graph.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "settings", openAtStartup = false, position = 10)
@ActionID(category = "Window", id = "#PACKAGE_CombineNMATopComponent" + "." + CombineNMATopComponent.UNIQUE_NAME)
@ActionReferences({
    @ActionReference(path = "Menu/Structure", position = 5, separatorAfter = 6),
    @ActionReference(path = "Toolbars/Computation", position = 5)})
@TopComponent.OpenActionRegistration(displayName = "#CTL_CombineNMATopComponent", preferredID = CombineNMATopComponent.UNIQUE_NAME)
@NbBundle.Messages({
    "CTL_CombineNMATopComponent=Combine Normal Mode Analysis",
    "HINT_CombineNMATopComponent=Combine Normal Mode Analysis",
    "PACKAGE_CombineNMATopComponent=cz.caver.nma.gui"
})
public final class CombineNMATopComponent extends AbstractTopComponent<NMAController> {

    /**
     * The unique name under which this top component is registered in the
     * window manager.
     */
    public final static String UNIQUE_NAME = "CombineNMATopComponent";
    private final NMAController nmaController;
    private final StructureController structureController;
    /**
     * The default model for Combined Chart combo box.
     */
    public final DefaultComboBoxModel<GenericProperty> combinedChartComboBoxModel = new DefaultComboBoxModel<>();

    public CombineNMATopComponent() {
        // The super constructors registers automatically this as a listener.
        super(NMAController.class, Bundle.CTL_CombineNMATopComponent(), "", false);
        nmaController = Lookup.getDefault().lookup(NMAController.class);
        structureController = Lookup.getDefault().lookup(StructureController.class);
        // Initialize all components.
        initComponents();
    }


    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        nmaTunnelPanel = new javax.swing.JPanel();
        combinedChartComboBox = new javax.swing.JComboBox<>();
        compositionButton = new javax.swing.JButton();
        tunnelPropertyCombinedLabel = new javax.swing.JLabel();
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

        javax.swing.GroupLayout nmaTunnelPanelLayout = new javax.swing.GroupLayout(nmaTunnelPanel);
        nmaTunnelPanel.setLayout(nmaTunnelPanelLayout);
        nmaTunnelPanelLayout.setHorizontalGroup(
            nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                .addComponent(tunnelPropertyCombinedLabel)
                .addGap(10, 10, 10)
                .addComponent(combinedChartComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, 106, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(18, 18, 18)
                .addComponent(compositionButton)
                .addContainerGap(234, Short.MAX_VALUE))
        );
        nmaTunnelPanelLayout.setVerticalGroup(
            nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                .addGap(4, 4, 4)
                .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(combinedChartComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(tunnelPropertyCombinedLabel)
                    .addComponent(compositionButton))
                .addGap(5, 5, 5))
        );

        combineNMAPanel1.setBackground(new java.awt.Color(1, 240, 240));

        javax.swing.GroupLayout combineNMAPanel1Layout = new javax.swing.GroupLayout(combineNMAPanel1);
        combineNMAPanel1.setLayout(combineNMAPanel1Layout);
        combineNMAPanel1Layout.setHorizontalGroup(
            combineNMAPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 0, Short.MAX_VALUE)
        );
        combineNMAPanel1Layout.setVerticalGroup(
            combineNMAPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 264, Short.MAX_VALUE)
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addGap(5, 5, 5)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(combineNMAPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, 729, Short.MAX_VALUE)
                    .addComponent(nmaTunnelPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(5, 5, 5))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addComponent(nmaTunnelPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(combineNMAPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, 264, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(5, 5, 5))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void combinedChartComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_combinedChartComboBoxActionPerformed
        if (combinedChartComboBoxModel.getSelectedItem() != null) {
            GenericProperty pro = (GenericProperty) combinedChartComboBoxModel.getSelectedItem();
            nmaController.setActiveCombinationChart(pro);
        }

        //        testUpdateLegendandChart();
        if (nmaController.getDataset(NMADataType.COMBINE) != null) {
            nmaController.getDataset(NMADataType.COMBINE).repaintJFreeChart();
        }
    }//GEN-LAST:event_combinedChartComboBoxActionPerformed

    private void compositionButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_compositionButtonActionPerformed
        NMATopComponent ntc = (NMATopComponent) WindowManager.getDefault().findTopComponent("NMATopComponent");
        if (ntc != null) {
            ntc.testModeExploration(true);
            List<NMA> stockList = new ArrayList<>();
            for (Object o : ((DefaultListModel<NMA>) ntc.getNmaListSel().getModel()).toArray()) {
                stockList.add((NMA) o);
            }
            Tunnel tunnelFromComp = null;
            SingleNMATopComponent snmvTp = (SingleNMATopComponent) WindowManager.getDefault().findTopComponent("SingleNMATopComponent");
            if (snmvTp != null) {
                tunnelFromComp = (Tunnel) snmvTp.getTunnelComboBoxModel().getSelectedItem();
            }
            nmaController.computeCompositionChart_2((NMAResult) nmaController.getFirstActiveNMAResultByStruct(getSelectedStructure()),
                    stockList,
                    tunnelFromComp)
                    .whenComplete((r, t) -> {
                        // either fnished or failed, re-enable all GUI components
                        WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false));
                    });
        }
    }//GEN-LAST:event_compositionButtonActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private cz.caver.nma.gui.CombineNMAPanel combineNMAPanel1;
    private javax.swing.JComboBox<GenericProperty> combinedChartComboBox;
    private javax.swing.JButton compositionButton;
    private javax.swing.JPanel nmaTunnelPanel;
    private javax.swing.JLabel tunnelPropertyCombinedLabel;
    // End of variables declaration//GEN-END:variables

    public void setGUIEnabled(boolean enabled, boolean excludeImport) {
        setTunnelAnalysisGUIEnabled(true);

        NMATopComponent ntc = (NMATopComponent) WindowManager.getDefault().findTopComponent("NMATopComponent");
        if (ntc != null) {
            ntc.getNmaComputationPanel().repaint();
        }
    }

    public void setTunnelAnalysisGUIEnabled(boolean enabled) {
        combinedChartComboBox.setEnabled(nmaController.getActiveTunnel() != null && nmaController.getFirstActiveNMAResultByStruct(getSelectedStructure()) != null);
        compositionButton.setEnabled(nmaController.getActiveTunnel() != null
                && nmaController.getLatestActiveNMAResultByStruct(getSelectedStructure()) != null
                && nmaController.getActiveCombinationNMACountByStruct(getSelectedStructure()) >= 2);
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
            if (structureController.getActiveStructureCount() != 1) {
                return null;
            }
            return structureController.getFirstActiveStructure();
        } else {
            return Lookup.getDefault().lookup(StructureController.class).getFirstActiveStructure();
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
}
