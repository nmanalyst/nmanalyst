package cz.caver.gui.structure;

import com.caversoft.color.Color;
import com.caversoft.color.ColorListener;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureActivityListener;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.tunnel.color.TunnelColorController;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.gui.tunnel.TunnelPanel;
import cz.caver.gui.tunnel.TunnelResultPanel;
import cz.caver.gui.utilities.GUIUtils;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * Window managing loaded structures and computed channels.
 */
@ConvertAsProperties(dtd = "-//cz.caver.gui.structure//Structure//EN", autostore = false)
@TopComponent.Description(preferredID = StructureTopComponent.ID, iconBase = "resources/structure.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "manager", openAtStartup = true, position = 10)
@ActionID(category = "Window", id = "cz.caver.gui.structure.StructureTopComponent")
@ActionReference(path = "Menu/Structure", position = 10)
@TopComponent.OpenActionRegistration(displayName = "#CTL_StructureAction", preferredID = StructureTopComponent.ID)
@Messages({
    "CTL_StructureAction=Overview",
    "CTL_StructureTopComponent=Structures Overview",
    "HINT_StructureTopComponent=Manages loaded structures"
})
public final class StructureTopComponent extends TopComponent implements StructureListener,
        StructureActivityListener, TunnelListener, ColorListener {

    public static final String ID = "StructureTopComponent";
    
    private StructureController structureController;
    private TunnelController tunnelController;
    private TunnelColorController tunnelColorController;
    /**
     * Structure panels for loaded structures.
     */
    private Map<Structure, StructurePanel> structurePanels;
    /**
     * Last selected structure panel.
     */
    private Structure lastSelectedStructure;

    public StructureTopComponent() {
        initComponents();
        setName(Bundle.CTL_StructureTopComponent());
        setToolTipText(Bundle.HINT_StructureTopComponent());
        //putClientProperty(TopComponent.PROP_DRAGGING_DISABLED, Boolean.TRUE);
        putClientProperty(TopComponent.PROP_MAXIMIZATION_DISABLED, Boolean.TRUE);
        putClientProperty(TopComponent.PROP_SLIDING_DISABLED, Boolean.TRUE);
        //putClientProperty(TopComponent.PROP_UNDOCKING_DISABLED, Boolean.TRUE);

        structureController = Lookup.getDefault().lookup(StructureController.class);
        tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        tunnelColorController = Lookup.getDefault().lookup(TunnelColorController.class);
        init();

        structurePanels = new HashMap<>();

        refreshStructures();
        refreshActiveStructures();
    }

    private void init() {
        structureController.addStructureListener(this);
        structureController.addStructureActivityListener(this);
        tunnelController.addTunnelEventListener(this);
        tunnelColorController.addColorListener(this);
        
        setMinimumSize(new Dimension(320, 20));
    }

    /**
     * Builds a list of structures between given structure's panel and last
     * activated structure's panel.
     *
     * @param structure
     * @return list of structures to activate
     */
    public List<Structure> getStructuresToSelect(Structure structure) {
        List<Structure> structuresToSelect = new ArrayList<>();
        int i = structureController.getStructures().indexOf(structure), j = structureController.getStructures().indexOf(lastSelectedStructure);
        if (structureController.getStructures().indexOf(structure) < structureController.getStructures().indexOf(lastSelectedStructure)) {
            for (int k = i; k < j; k++) {
                structuresToSelect.add(structureController.getStructures().get(k));
            }
        } else {
            for (int k = (j + 1); k < (i + 1); k++) {
                structuresToSelect.add(structureController.getStructures().get(k));
            }
        }
        return structuresToSelect;
    }

    public void setLastSelectedStructure(Structure structure) {
        lastSelectedStructure = structure;
    }

    private void setGUIEnabled(boolean enabled) {
        structureToolBar.setEnabled(enabled);
        activateAllButton.setEnabled(enabled);
        invertActiveButton.setEnabled(enabled);
        removeActiveButton.setEnabled(enabled);
        removeAllButton.setEnabled(enabled);
        structureScrollPane.setEnabled(enabled);
        structureContainer.setEnabled(enabled);
    }

    /**
     * Refreshes present structures.
     */
    private void refreshStructures() {
        // all currently loaded structure are added, if not already present
        for (Structure structure : structureController.getStructures()) {
            if (!structurePanels.containsKey(structure)) {
                StructurePanel panel = new StructurePanel(this, structure);
                structurePanels.put(structure, panel);
                structureContainer.add(panel);
            }
        }
        // if any structure is present gui is enabled
        setGUIEnabled(!structurePanels.isEmpty());
        structureContainer.revalidate();
        structureContainer.repaint();
    }

    /**
     * Activates structure panel belonging to given structure.
     *
     * @param structure
     */
    private void activateStructure(Structure structure) {
        structurePanels.get(structure).select();
        //channelController.addActiveTunnels(structure);
    }

    /**
     * Deactivates structure panel belonging to given structure.
     *
     * @param structure
     */
    private void deactivateStructure(Structure structure) {
        if (structurePanels.containsKey(structure)) {
            structurePanels.get(structure).deselect();
            //channelController.removeActiveTunnels(structure);
        }
    }

    /**
     * Refreshes active structures.
     */
    private void refreshActiveStructures() {
        // panels for all structures are activated or deactivated accordint to current state
        for (Structure structure : structurePanels.keySet()) {
            if (structureController.getActiveStructures().contains(structure)) {
                activateStructure(structure);
            } else {
                deactivateStructure(structure);
            }
        }
        structureContainer.repaint();
    }

    private void refreshActiveChannels() {
        for (StructurePanel structurePanel : structurePanels.values()) {
            structurePanel.refreshActiveChannels();
        }
    }

    public StructurePanel getStructurePanel(Structure structure) {
        return structurePanels.get(structure);
    }

    public List<StructurePanel> getStructurePanels() {
        return new ArrayList<>(this.structurePanels.values());
    }

    @Override
    public void structureAdded(StructureEvent e) {
        refreshStructures();
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        StructurePanel panel = structurePanels.get(e.getStructure());
        structureController.removeStructureListener(panel);
        structureContainer.remove(panel);
        structurePanels.remove(e.getStructure());
        if (lastSelectedStructure == e.getStructure()) {
            setLastSelectedStructure(null);
        }
        refreshStructures();
    }

    @Override
    public void structureChanged(StructureEvent e) {
        // no reaction
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        for (Structure structure : structures) {
            activateStructure(structure);
        }
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
//        if (e.getStructures() == null) {
//            refreshActiveStructures();
//        } else {
        for (Structure structure : structures) {
            deactivateStructure(structure);
        }
//        }
    }

    @Override
    public void tunnelResultAdded(TunnelEvent e) {
        if (e.getTunnelResult() != null) {
            structurePanels.get(e.getStructure()).refreshTunnelSetPanels(e.getTunnelResult(), e.getCaver3Params());
        }
    }

    @Override
    public void tunnelRemoved(TunnelEvent e) {
        structurePanels.get(e.getStructure()).removeTunnelPanel(e.getTunnelResult(), e.getTunnel());
    }

    @Override
    public void tunnelResultRemoved(TunnelEvent e) {
        structurePanels.get(e.getStructure()).removeTunnelResultPanel(e.getTunnelResult());
    }

    @Override
    public void activeTunnelsChanged(TunnelEvent e) {
        refreshActiveChannels();
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        structureToolBar = new javax.swing.JToolBar();
        activateAllButton = new javax.swing.JButton();
        invertActiveButton = new javax.swing.JButton();
        removeActiveButton = new javax.swing.JButton();
        removeAllButton = new javax.swing.JButton();
        structureScrollPane = new javax.swing.JScrollPane();
        structureContainer = new javax.swing.JPanel();

        structureToolBar.setBorder(javax.swing.BorderFactory.createEtchedBorder());
        structureToolBar.setFloatable(false);
        structureToolBar.setRollover(true);
        structureToolBar.setMaximumSize(new java.awt.Dimension(500, 25));
        structureToolBar.setMinimumSize(new java.awt.Dimension(320, 25));
        structureToolBar.setPreferredSize(new java.awt.Dimension(320, 25));

        org.openide.awt.Mnemonics.setLocalizedText(activateAllButton, org.openide.util.NbBundle.getMessage(StructureTopComponent.class, "StructureTopComponent.activateAllButton.text")); // NOI18N
        activateAllButton.setToolTipText(org.openide.util.NbBundle.getMessage(StructureTopComponent.class, "StructureTopComponent.activateAllButton.toolTipText")); // NOI18N
        activateAllButton.setFocusable(false);
        activateAllButton.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        activateAllButton.setMargin(new java.awt.Insets(1, 1, 1, 1));
        activateAllButton.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        activateAllButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                activateAllButtonActionPerformed(evt);
            }
        });
        structureToolBar.add(activateAllButton);

        org.openide.awt.Mnemonics.setLocalizedText(invertActiveButton, org.openide.util.NbBundle.getMessage(StructureTopComponent.class, "StructureTopComponent.invertActiveButton.text")); // NOI18N
        invertActiveButton.setToolTipText(org.openide.util.NbBundle.getMessage(StructureTopComponent.class, "StructureTopComponent.invertActiveButton.toolTipText")); // NOI18N
        invertActiveButton.setFocusable(false);
        invertActiveButton.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        invertActiveButton.setMargin(new java.awt.Insets(1, 1, 1, 1));
        invertActiveButton.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        invertActiveButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                invertActiveButtonActionPerformed(evt);
            }
        });
        structureToolBar.add(invertActiveButton);

        org.openide.awt.Mnemonics.setLocalizedText(removeActiveButton, org.openide.util.NbBundle.getMessage(StructureTopComponent.class, "StructureTopComponent.removeActiveButton.text")); // NOI18N
        removeActiveButton.setToolTipText(org.openide.util.NbBundle.getMessage(StructureTopComponent.class, "StructureTopComponent.removeActiveButton.toolTipText")); // NOI18N
        removeActiveButton.setFocusable(false);
        removeActiveButton.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        removeActiveButton.setMargin(new java.awt.Insets(1, 1, 1, 1));
        removeActiveButton.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        removeActiveButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                removeActiveButtonActionPerformed(evt);
            }
        });
        structureToolBar.add(removeActiveButton);

        org.openide.awt.Mnemonics.setLocalizedText(removeAllButton, org.openide.util.NbBundle.getMessage(StructureTopComponent.class, "StructureTopComponent.removeAllButton.text_1")); // NOI18N
        removeAllButton.setToolTipText(org.openide.util.NbBundle.getMessage(StructureTopComponent.class, "StructureTopComponent.removeAllButton.toolTipText")); // NOI18N
        removeAllButton.setFocusable(false);
        removeAllButton.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        removeAllButton.setMargin(new java.awt.Insets(1, 1, 1, 1));
        removeAllButton.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        removeAllButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                removeAllButtonActionPerformed(evt);
            }
        });
        structureToolBar.add(removeAllButton);

        structureScrollPane.setBorder(null);

        structureContainer.setBackground(new java.awt.Color(255, 255, 255));
        structureContainer.setBorder(javax.swing.BorderFactory.createEmptyBorder(1, 2, 2, 2));
        structureContainer.setToolTipText(org.openide.util.NbBundle.getMessage(StructureTopComponent.class, "StructureTopComponent.structureContainer.toolTipText")); // NOI18N
        structureContainer.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                structureContainerMousePressed(evt);
            }
        });
        structureContainer.setLayout(new javax.swing.BoxLayout(structureContainer, javax.swing.BoxLayout.Y_AXIS));
        structureScrollPane.setViewportView(structureContainer);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(structureToolBar, javax.swing.GroupLayout.DEFAULT_SIZE, 400, Short.MAX_VALUE)
            .addComponent(structureScrollPane)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(structureToolBar, javax.swing.GroupLayout.PREFERRED_SIZE, 25, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, 0)
                .addComponent(structureScrollPane, javax.swing.GroupLayout.DEFAULT_SIZE, 228, Short.MAX_VALUE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void removeAllButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_removeAllButtonActionPerformed
        // try to ask whether to remove
        boolean remove = GUIUtils.tryShowAskRemoveDialog("Do you really want to remove all loaded structures?");
        if (remove) {
            structureController.clearStructures();
        }
    }//GEN-LAST:event_removeAllButtonActionPerformed

    private void activateAllButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_activateAllButtonActionPerformed
        structureController.setAllStructuresActive();
        tunnelController.setAllTunnelsActive();
    }//GEN-LAST:event_activateAllButtonActionPerformed

    private void structureContainerMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_structureContainerMousePressed
        if (evt.getButton() == 1) {
            structureController.clearActiveStructures();
            tunnelController.clearActiveTunnels();
            revalidate();
            repaint();
        }
    }//GEN-LAST:event_structureContainerMousePressed

    private void removeActiveButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_removeActiveButtonActionPerformed
        RemoveActiveItemsDialog dialog = new RemoveActiveItemsDialog(WindowManager.getDefault().getMainWindow(), true, "Do you really want to remove all active items?");
        dialog.setVisible(true);
        if (dialog.getReturnStatus() > 0) {
//            if (dialog.getReturnStatus() == 2) {
//                SaveWorkspaceAction swa = new SaveWorkspaceAction();
//                swa.actionPerformed(evt);
//            }
            if (dialog.removeStructures()) {
                List<Structure> structuresToRemove = new ArrayList<>(structureController.getActiveStructures());
                for (Structure structure : structuresToRemove) {
                    structureController.removeStructure(structure);
                }
            }
            if (dialog.removeTunnels()) {
                List<Tunnel> tunnelsToRemove = new ArrayList<>(tunnelController.getActiveTunnels());
                for (Tunnel tunnel : tunnelsToRemove) {
                    //System.out.println(tunnel.getStructure() + " " + tunnel.getTunnelResult() + " " + tunnel);
                    tunnelController.removeTunnel(tunnel);
                }
            }
        }
    }//GEN-LAST:event_removeActiveButtonActionPerformed

    private void invertActiveButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_invertActiveButtonActionPerformed
        structureController.invertSelection();
        tunnelController.invertSelection();
    }//GEN-LAST:event_invertActiveButtonActionPerformed
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton activateAllButton;
    private javax.swing.JButton invertActiveButton;
    private javax.swing.JButton removeActiveButton;
    private javax.swing.JButton removeAllButton;
    private javax.swing.JPanel structureContainer;
    private javax.swing.JScrollPane structureScrollPane;
    private javax.swing.JToolBar structureToolBar;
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
    public void activeTunnelSetsChanged() {
        // no reaction
    }

    @Override
    public void refreshTunnelResultEvent(TunnelEvent e) {
        structureContainer.revalidate(); // TODO is it necessary?
        structureContainer.repaint();
    }

    @Override
    public void colorableAdded(Colorable colorable) {
        // nothing
    }

    @Override
    public void colorableRemoved(Colorable colorable) {
        // nothing
    }
    
    @Override
    public void activeColorableChanged(Colorable colorable) {
        // nothing
    }
    
    @Override
    public void coloringChanged(ColoringGlobalType type) {
        for (StructurePanel sp : structurePanels.values()) {
            for (TunnelResultPanel trp : sp.getTunnelResultPanels()) {
                boolean resultPanelRefreshed = false;
                for (TunnelPanel tp : trp.getTunnelPanels()) {
                    Color color = tp.refreshColorSwitch();
                    if (!resultPanelRefreshed) {
                        trp.setColorSwitchColor(color);
                        resultPanelRefreshed = true;
                    }
                }
            }
        }
    }

    @Override
    public void coloringGroupRegistered() {
        // no reaction
    }
    
}
