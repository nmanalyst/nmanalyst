package cz.visitlab.gui.molecule.structure;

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
import cz.caver.gui.structure.RemoveActiveItemsDialog;
import cz.visitlab.gui.molecule.tunnel.TunnelPanel;
import cz.visitlab.gui.molecule.tunnel.TunnelResultPanel;
import cz.visitlab.gui.utilities.GUIUtils;
import cz.visitlab.gui.AbstractTopComponent;
import cz.visitlab.gui.controls.ActivatableControlPanel.ActivationRules;
import cz.visitlab.gui.controls.ActivatableControlPanel.DeactivationRules;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.NonNull;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.util.Lookup;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * The TopComponent managing loaded molecular structures and computed tunnels.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:caver@caver.cz">Caver Team</a>
 */
//@ConvertAsProperties(dtd = "-//cz.caver.gui.structure//Structure//EN", autostore = false)
@TopComponent.Description(preferredID = StructureTopComponent.UNIQUE_ID, iconBase = "resources/structure.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "manager", openAtStartup = true, position = 10)
@ActionID(category = "Window", id = StructureTopComponent.UNIQUE_ID)
@ActionReference(path = "Menu/Structure", position = 10)
@TopComponent.OpenActionRegistration(displayName = StructureTopComponent.DISPLAY_NAME, preferredID = StructureTopComponent.UNIQUE_ID)
public final class StructureTopComponent extends AbstractTopComponent<StructureController> implements StructureListener, StructureActivityListener, TunnelListener, ColorListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The unique ID under which this top component is registered in the window manager.
     */
    public final static String UNIQUE_ID = "cz_visitlab_gui_molecule_structure_StructureTopComponent";
    /**
     * The human friendly name of this top component.
     */
    public final static String DISPLAY_NAME = "Structures Overview";
    /**
     * The instance of tunnel controller.
     */
    private final TunnelController tunnelController;
    /**
     * The instance of tunnel color controller.
     */
    private final TunnelColorController tunnelColorController;
    /**
     * The map of structure panels for all loaded structures.
     */
    private final Map<Structure, StructurePanel> structurePanels = new HashMap<>();
    /**
     * The last selected structure panel.
     */
    private Structure lastSelectedStructure;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link StructureTopComponent}.
     */
    public StructureTopComponent() {
        super(StructureController.class, DISPLAY_NAME, "Manages loaded structures", false);

        initComponents();
        setMinimumSize(new Dimension(320, 20));

        //putClientProperty(TopComponent.PROP_DRAGGING_DISABLED, Boolean.TRUE);
        putClientProperty(TopComponent.PROP_MAXIMIZATION_DISABLED, Boolean.TRUE);
        putClientProperty(TopComponent.PROP_SLIDING_DISABLED, Boolean.TRUE);
        //putClientProperty(TopComponent.PROP_UNDOCKING_DISABLED, Boolean.TRUE);

        // Stors the references to all required controllers. 
        tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        tunnelColorController = Lookup.getDefault().lookup(TunnelColorController.class);

        // Registers all required listeners.
        controller.addStructureListener(this);
        controller.addStructureActivityListener(this);
        tunnelController.addTunnelEventListener(this);
        tunnelColorController.addColorListener(this);

        // Updates UI.
        refreshStructures();
        refreshActiveStructures();
    }

    /**
     * This method is called from within the constructor to initialize the form. WARNING: Do NOT modify this code. The
     * content of this method is always regenerated by the Form Editor.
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

//==============================================================================
// Methods
//==============================================================================
    /**
     * Finds all structures that are between a given structure's panel and last selected structure's panel.
     *
     * @param structure the structure whose panel forms one of the boundaries
     *
     * @return list of structures which panels are in between the specified structure and the last selected structure
     */
    public List<Structure> findStructuresBetween(@NonNull Structure structure) {
        List<Structure> structures = new ArrayList<>();
        int i = controller.getStructures().indexOf(structure), j = controller.getStructures().indexOf(lastSelectedStructure);
        if (controller.getStructures().indexOf(structure) < controller.getStructures().indexOf(lastSelectedStructure)) {
            for (int k = i; k < j; k++) {
                structures.add(controller.getStructures().get(k));
            }
        } else {
            for (int k = (j + 1); k < (i + 1); k++) {
                structures.add(controller.getStructures().get(k));
            }
        }
        return structures;
    }

    /**
     * Enables or disables the UI.
     *
     * @param enabled if {@code true} the UI will be enabled; if {@code false} it will be disabled
     */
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
     * Refreshes the UI with the currently loaded structures.
     */
    private void refreshStructures() {
        // all currently loaded structure are added, if not already present
        for (Structure structure : controller.getStructures()) {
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
     * Refreshes the active state for all structure panels based on the current state of all loaded structures.
     */
    private void refreshActiveStructures() {
        for (Structure structure : structurePanels.keySet()) {
            if (controller.getActiveStructures().contains(structure)) {
                activateStructure(structure);
            } else {
                deactivateStructure(structure);
            }
        }
        structureContainer.repaint();
    }

    /**
     * Refreshes the 'active' state for all tunnel result panels.
     */
    private void refreshActiveTunnels() {
        for (StructurePanel structurePanel : structurePanels.values()) {
            structurePanel.refreshActiveTunnelResults();
        }
    }

    /**
     * Activates a structure panel belonging to a specified structure.
     *
     * @param structure the structure which panel should be activated
     */
    private void activateStructure(@NonNull Structure structure) {
        structurePanels.get(structure).activate(ActivationRules.UI_UPDATE_ONLY);
    }

    /**
     * Deactivates a structure panel belonging to a specified structure.
     *
     * @param structure the structure which panel should be deactivated
     */
    private void deactivateStructure(@NonNull Structure structure) {
        if (structurePanels.containsKey(structure)) {
            structurePanels.get(structure).deactivate(DeactivationRules.UI_UPDATE_ONLY);
        }
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Sets a new structure as the last selected one.
     *
     * @param structure the structure that will be considered to be last selected
     */
    public void setLastSelectedStructure(@NonNull Structure structure) {
        lastSelectedStructure = structure;
    }

    /**
     * Returns a structure panel belonging to a specified structure.
     *
     * @param structure the structure whose panel is requested
     *
     * @return the panel belonging to the specified structure
     */
    public StructurePanel getStructurePanel(@NonNull Structure structure) {
        return structurePanels.get(structure);
    }

    /**
     * Returns a collection of all structure panels.
     *
     * @return the list of structure panels
     */
    public Collection<StructurePanel> getStructurePanels() {
        return Collections.unmodifiableCollection(structurePanels.values());
    }

//==============================================================================
// StructureListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the UI will be refreshed.
     */
    @Override
    public void structureAdded(@NonNull StructureEvent e) {
        refreshStructures();
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the {@link StructurePanel} corresponding to the removed structure will be removed as well and the
     * whole UI will be refreshed.
     */
    @Override
    public void structureRemoved(@NonNull StructureEvent e) {
        StructurePanel panel = structurePanels.get(e.getStructure());
        controller.removeStructureListener(panel);
        structureContainer.remove(panel);
        structurePanels.remove(e.getStructure());
        if (lastSelectedStructure == e.getStructure()) {
            lastSelectedStructure = null;
        }
        refreshStructures();
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void structureChanged(@NonNull StructureEvent e) {
    }

//==============================================================================
// StructureActivityListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the {@link StructurePanel}s corresponding the activated structures will be activated as well.
     */
    @Override
    public void activeStructuresAdded(@NonNull List<Structure> structures) {
        structures.forEach(structure -> {
            activateStructure(structure);
        });
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the {@link StructurePanel}s corresponding to the deactivated structures will be deactivated as well.
     */
    @Override
    public void activeStructuresRemoved(@NonNull List<Structure> structures) {
        structures.forEach(structure -> {
            deactivateStructure(structure);
        });
    }

//==============================================================================
// TunnelListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked a new {@link TunnelResultPanel} corresponding to the added tunnel result is added.
     */
    @Override
    public void tunnelResultAdded(@NonNull TunnelEvent e) {
        if (e.getTunnelResult() != null) {
            structurePanels.get(e.getStructure()).refreshTunnelSetPanels(e.getTunnelResult());
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked a {@link TunnelPanel} corresponding to the removed tunnel is also removed.
     */
    @Override
    public void tunnelRemoved(@NonNull TunnelEvent e) {
        structurePanels.get(e.getStructure()).removeTunnelPanel(e.getTunnelResult(), e.getTunnel());
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked a {@link TunnelResultPanel} corresponding to the removed tunnel result is also removed.
     */
    @Override
    public void tunnelResultRemoved(@NonNull TunnelEvent e) {
        structurePanels.get(e.getStructure()).removeTunnelResultPanel(e.getTunnelResult());
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the active state of all sub panels will be refreshed.
     */
    @Override
    public void activeTunnelsChanged(@NonNull TunnelEvent e) {
        refreshActiveTunnels();
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void activeTunnelSetsChanged() {
    }

    /**
     * {@inheritDoc}
     * <p>
     * When activated the panel will be repainted.
     */
    @Override
    public void refreshTunnelResultEvent(@NonNull TunnelEvent e) {
        //structureContainer.revalidate();
        structureContainer.repaint();
    }

//==============================================================================
// ColorListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void colorableAdded(@NonNull Colorable colorable) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void colorableRemoved(@NonNull Colorable colorable) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void activeColorableChanged(Colorable colorable /*can be null*/) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the color of all tunnel panel results will be refreshed.
     */
    @Override
    public void coloringChanged(@NonNull ColoringGlobalType type) {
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

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void coloringGroupRegistered() {
    }

//==============================================================================
//  Auto Generated Code
//==============================================================================
    /**
     * This method is invoked when user clicks on the 'Remove All' button.
     * <p>
     * When invoked all structures will be removed.
     */
    private void removeAllButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_removeAllButtonActionPerformed
        // try to ask whether to remove
        boolean remove = GUIUtils.tryShowAskRemoveDialog("Do you really want to remove all loaded structures?");
        if (remove) {
            controller.clearStructures();
        }
    }//GEN-LAST:event_removeAllButtonActionPerformed

    /**
     * This method is invoked when user clicks on the 'Activate All' button.
     * <p>
     * When invoked all structures will be activated.
     */
    private void activateAllButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_activateAllButtonActionPerformed
        controller.setAllStructuresActive();
        tunnelController.setAllTunnelsActive();
    }//GEN-LAST:event_activateAllButtonActionPerformed

    /**
     * When invoked all structures will be activated.
     */
    private void structureContainerMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_structureContainerMousePressed
        if (evt.getButton() == 1) {
            controller.clearActiveStructures();
            tunnelController.clearActiveTunnels();
            revalidate();
            repaint();
        }
    }//GEN-LAST:event_structureContainerMousePressed

    /**
     * This method is invoked when user clicks on the 'Remove Active' button.
     * <p>
     * When invoked all active structures will be removed.
     */
    private void removeActiveButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_removeActiveButtonActionPerformed
        RemoveActiveItemsDialog dialog = new RemoveActiveItemsDialog(WindowManager.getDefault().getMainWindow(), true, "Do you really want to remove all active items?");
        dialog.setVisible(true);
        if (dialog.getReturnStatus() > 0) {
//            if (dialog.getReturnStatus() == 2) {
//                SaveWorkspaceAction swa = new SaveWorkspaceAction();
//                swa.actionPerformed(evt);
//            }
            if (dialog.removeStructures()) {
                List<Structure> structuresToRemove = new ArrayList<>(controller.getActiveStructures());
                for (Structure structure : structuresToRemove) {
                    controller.removeStructure(structure);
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

    /**
     * This method is invoked when user clicks on the 'Invert Active' button.
     * <p>
     * When invoked all currently active structures will be deactivated and all currently inactive structure will be
     * activated.
     */
    private void invertActiveButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_invertActiveButtonActionPerformed
        controller.invertSelection();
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

//==============================================================================
// Deprecated Code
//==============================================================================
//    void writeProperties(java.util.Properties p) {
//        // better to version settings since initial version as advocated at
//        // http://wiki.apidesign.org/wiki/PropertyFiles
//        p.setProperty("version", "1.0");
//    }
//
//    void readProperties(java.util.Properties p) {
//        String version = p.getProperty("version");
//    }
}
