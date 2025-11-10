package cz.caver.gui.selection;

import com.caversoft.configuration.Configuration;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionActivityListener;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.SelectionListener;
import cz.caver.controller.selection.color.SelectionColorController;
import cz.caver.gui.utilities.RenameDialog;
import cz.caver.renderer.pick.PickManager;
import cz.caver.renderer.pick.PickMode;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collection;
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
import cz.caver.renderer.pick.PickListener;
import cz.caver.renderer.pick.PickResult;

/**
 * Window managing existing selections on structures.
 */
@ConvertAsProperties(dtd = "-//cz.caver.gui.selection//Selection//EN", autostore = false)
@TopComponent.Description(preferredID = "SelectionTopComponent", iconBase = "resources/selection.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "manager", openAtStartup = true, position = 20)
@ActionID(category = "Window", id = "cz.caver.gui.selection.SelectionTopComponent")
@ActionReference(path = "Menu/Structure", position = 20, separatorAfter = 110)
@TopComponent.OpenActionRegistration(displayName = "#CTL_SelectionAction", preferredID = "SelectionTopComponent")
@Messages({
    "CTL_SelectionAction=Selections",
    "CTL_SelectionTopComponent=Structure Selections",
    "HINT_SelectionTopComponent=Manages existing selections on structures"
})
public final class SelectionTopComponent extends TopComponent implements SelectionListener,
        SelectionActivityListener, PickListener {

    public static final String ADDITIVE_MODE = "ADDITIVE_MODE";
    public static final String INCLUSIVE_MODE = "INCLUSIVE_MODE";
    private SelectionController selectionController;
    private SelectionColorController selectionColorController;
    private PickManager pickManager;
    /**
     * Control panels for existing selections.
     */
    private Map<GlobalSelection, SelectionPanel> selectionPanels;
    private List<GlobalSelection> sortedSelections;
    /**
     * Last selected structure panel.
     */
    private GlobalSelection lastSelectedSelection;
    private Configuration configuration = Lookup.getDefault().lookup(Configuration.class);

    public SelectionTopComponent() {
        initComponents();
        setName(Bundle.CTL_SelectionTopComponent());
        setToolTipText(Bundle.HINT_SelectionTopComponent());
        //putClientProperty(TopComponent.PROP_DRAGGING_DISABLED, Boolean.TRUE);
        putClientProperty(TopComponent.PROP_MAXIMIZATION_DISABLED, Boolean.TRUE);
        //putClientProperty(TopComponent.PROP_SLIDING_DISABLED, Boolean.TRUE);
        //putClientProperty(TopComponent.PROP_UNDOCKING_DISABLED, Boolean.TRUE);
        //putClientProperty(TopComponent.PROP_KEEP_PREFERRED_SIZE_WHEN_SLIDED_IN, Boolean.TRUE);

        secondaryStructuresButton.setVisible(true);

        selectionController = Lookup.getDefault().lookup(SelectionController.class);
        selectionColorController = Lookup.getDefault().lookup(SelectionColorController.class);
        pickManager = Lookup.getDefault().lookup(PickManager.class);
        pickManager.addPickListener(this);
        init();

        selectionPanels = new HashMap<>();
        sortedSelections = new ArrayList<>();

        refreshSelections();
        refreshActiveSelections();

        configuration.introduceParameter(ADDITIVE_MODE, Boolean.TRUE);
        configuration.introduceParameter(INCLUSIVE_MODE, Boolean.TRUE);
    }

    private void init() {
        selectionController.addSelectionListener(this);
        selectionController.addSelectionActivityListener(this);
    }

    /**
     * Builds a list of selections between given selections's panel and last
     * activated selections's panel.
     *
     * @param selection
     * @return list of selections to activate
     */
    public List<GlobalSelection> getSelectionsToSelect(GlobalSelection selection) {
        List<GlobalSelection> selectionsToSelect = new ArrayList<>();
        int i = sortedSelections.indexOf(selection), j = sortedSelections.indexOf(lastSelectedSelection);
        if (sortedSelections.indexOf(selection) < sortedSelections.indexOf(lastSelectedSelection)) {
            for (int k = i; k < j; k++) {
                selectionsToSelect.add(sortedSelections.get(k));
            }
        } else {
            for (int k = (j + 1); k < (i + 1); k++) {
                selectionsToSelect.add(sortedSelections.get(k));
            }
        }
        return selectionsToSelect;
    }

    void setLastSelectedSelection(GlobalSelection selection) {
        lastSelectedSelection = selection;
    }

    private void setGUIEnabled(boolean enabled) {
        //newSelectionButton.setEnabled(enabled);
        //toolBarSeparator.setEnabled(enabled);
        //atomsButton.setEnabled(enabled);
        //residuesButton.setEnabled(enabled);
        //chainsButton.setEnabled(enabled);
        //secondaryStructuresButton.setEnabled(enabled);
        selectionsToolBar.setEnabled(enabled);
        selectionsSrollPane.setEnabled(enabled);
        selectionsPanel.setEnabled(enabled);
    }

    private void refreshSelections() {
        // all currently existing selections are added, if not already present
        for (GlobalSelection selection : selectionController.getSelections()) {
            if (!selectionPanels.containsKey(selection)) {
                SelectionPanel selectionPanel = new SelectionPanel(this, selection);
                selectionPanels.put(selection, selectionPanel);
                sortedSelections.add(selection);
                selectionsPanel.add(selectionPanel);
            }
        }
        selectionsPanel.revalidate();
        selectionsPanel.repaint();
        // if any selection is present gui is enabled
        setGUIEnabled(!selectionPanels.isEmpty());
    }

    private void refreshActiveSelections() {
        // all panels for currently active selectios are activated
        for (GlobalSelection selection : selectionPanels.keySet()) {
            if (selectionController.getActiveSelections().contains(selection)) {
                selectionPanels.get(selection).select();
            } else {
                selectionPanels.get(selection).deselect();
            }
        }
        selectionsPanel.repaint();
    }

    public SelectionPanel getSelectionPanel(GlobalSelection selection) {
        if (selectionPanels.containsKey(selection)) {
            return selectionPanels.get(selection);
        } else {
            return null;
        }
    }

    @Override
    public void selectionAdded(GlobalSelection selection) {
        refreshSelections();
        if (!isOpened()) {
            open();
            requestActive();
        }
    }

    @Override
    public void selectionRemoved(GlobalSelection selection) {
        selectionsPanel.remove(selectionPanels.get(selection));
        selectionPanels.remove(selection);
        sortedSelections.remove(selection);
        refreshSelections();
    }

    @Override
    public void selectionPropertiesChanged(GlobalSelection selection) {
        // no reaction
        if (selectionPanels.containsKey(selection)) {
            SelectionPanel panel = selectionPanels.get(selection);
            panel.resetName();
        }
    }

    @Override
    public void activeSelectionsAdded(Collection<GlobalSelection> selections) {
        // all panels for currently active selectios are activated
        for (GlobalSelection selection : selections) {
            selectionPanels.get(selection).select();
        }
        selectionsPanel.repaint();
    }

    @Override
    public void activeSelectionsRemoved(Collection<GlobalSelection> selections) {
        // all panels for currently active selectios are activated
        for (GlobalSelection selection : selections) {
            if (selectionPanels.get(selection) != null) {
                selectionPanels.get(selection).deselect();
            }
        }
        selectionsPanel.revalidate();
        selectionsPanel.repaint();
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        selectionModeButtonGroup = new javax.swing.ButtonGroup();
        selectionsToolBar = new javax.swing.JToolBar();
        newSelectionButton = new javax.swing.JButton();
        toolBarSeparator = new javax.swing.JToolBar.Separator();
        noneButton = new javax.swing.JToggleButton();
        atomsButton = new javax.swing.JToggleButton();
        residuesButton = new javax.swing.JToggleButton();
        chainsButton = new javax.swing.JToggleButton();
        secondaryStructuresButton = new javax.swing.JToggleButton();
        selectionsSrollPane = new javax.swing.JScrollPane();
        selectionsPanel = new javax.swing.JPanel();

        selectionsToolBar.setBorder(javax.swing.BorderFactory.createEtchedBorder());
        selectionsToolBar.setFloatable(false);
        selectionsToolBar.setRollover(true);
        selectionsToolBar.setMinimumSize(new java.awt.Dimension(320, 25));
        selectionsToolBar.setPreferredSize(new java.awt.Dimension(320, 25));

        org.openide.awt.Mnemonics.setLocalizedText(newSelectionButton, org.openide.util.NbBundle.getMessage(SelectionTopComponent.class, "SelectionTopComponent.newSelectionButton.text")); // NOI18N
        newSelectionButton.setToolTipText(org.openide.util.NbBundle.getMessage(SelectionTopComponent.class, "SelectionTopComponent.newSelectionButton.toolTipText")); // NOI18N
        newSelectionButton.setFocusable(false);
        newSelectionButton.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        newSelectionButton.setMargin(new java.awt.Insets(1, 1, 1, 1));
        newSelectionButton.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        newSelectionButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                newSelectionButtonActionPerformed(evt);
            }
        });
        selectionsToolBar.add(newSelectionButton);
        selectionsToolBar.add(toolBarSeparator);

        selectionModeButtonGroup.add(noneButton);
        org.openide.awt.Mnemonics.setLocalizedText(noneButton, org.openide.util.NbBundle.getMessage(SelectionTopComponent.class, "SelectionTopComponent.noneButton.text")); // NOI18N
        noneButton.setToolTipText(org.openide.util.NbBundle.getMessage(SelectionTopComponent.class, "SelectionTopComponent.noneButton.toolTipText")); // NOI18N
        noneButton.setFocusable(false);
        noneButton.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        noneButton.setMargin(new java.awt.Insets(1, 2, 1, 2));
        noneButton.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        noneButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                noneButtonActionPerformed(evt);
            }
        });
        selectionsToolBar.add(noneButton);

        selectionModeButtonGroup.add(atomsButton);
        org.openide.awt.Mnemonics.setLocalizedText(atomsButton, org.openide.util.NbBundle.getMessage(SelectionTopComponent.class, "SelectionTopComponent.atomsButton.text")); // NOI18N
        atomsButton.setToolTipText(org.openide.util.NbBundle.getMessage(SelectionTopComponent.class, "SelectionTopComponent.atomsButton.toolTipText")); // NOI18N
        atomsButton.setFocusable(false);
        atomsButton.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        atomsButton.setMargin(new java.awt.Insets(1, 2, 1, 2));
        atomsButton.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        atomsButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                atomsButtonActionPerformed(evt);
            }
        });
        selectionsToolBar.add(atomsButton);

        selectionModeButtonGroup.add(residuesButton);
        residuesButton.setSelected(true);
        org.openide.awt.Mnemonics.setLocalizedText(residuesButton, org.openide.util.NbBundle.getMessage(SelectionTopComponent.class, "SelectionTopComponent.residuesButton.text")); // NOI18N
        residuesButton.setToolTipText(org.openide.util.NbBundle.getMessage(SelectionTopComponent.class, "SelectionTopComponent.residuesButton.toolTipText")); // NOI18N
        residuesButton.setFocusable(false);
        residuesButton.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        residuesButton.setMargin(new java.awt.Insets(1, 2, 1, 2));
        residuesButton.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        residuesButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                residuesButtonActionPerformed(evt);
            }
        });
        selectionsToolBar.add(residuesButton);

        selectionModeButtonGroup.add(chainsButton);
        org.openide.awt.Mnemonics.setLocalizedText(chainsButton, org.openide.util.NbBundle.getMessage(SelectionTopComponent.class, "SelectionTopComponent.chainsButton.text")); // NOI18N
        chainsButton.setToolTipText(org.openide.util.NbBundle.getMessage(SelectionTopComponent.class, "SelectionTopComponent.chainsButton.toolTipText")); // NOI18N
        chainsButton.setFocusable(false);
        chainsButton.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        chainsButton.setMargin(new java.awt.Insets(1, 2, 1, 2));
        chainsButton.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        chainsButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                chainsButtonActionPerformed(evt);
            }
        });
        selectionsToolBar.add(chainsButton);

        selectionModeButtonGroup.add(secondaryStructuresButton);
        org.openide.awt.Mnemonics.setLocalizedText(secondaryStructuresButton, org.openide.util.NbBundle.getMessage(SelectionTopComponent.class, "SelectionTopComponent.secondaryStructuresButton.text")); // NOI18N
        secondaryStructuresButton.setToolTipText(org.openide.util.NbBundle.getMessage(SelectionTopComponent.class, "SelectionTopComponent.secondaryStructuresButton.toolTipText")); // NOI18N
        secondaryStructuresButton.setFocusable(false);
        secondaryStructuresButton.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        secondaryStructuresButton.setMargin(new java.awt.Insets(1, 2, 1, 2));
        secondaryStructuresButton.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        secondaryStructuresButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                secondaryStructuresButtonActionPerformed(evt);
            }
        });
        selectionsToolBar.add(secondaryStructuresButton);

        selectionsSrollPane.setBorder(null);

        selectionsPanel.setBackground(new java.awt.Color(255, 255, 255));
        selectionsPanel.setBorder(javax.swing.BorderFactory.createEmptyBorder(1, 2, 2, 2));
        selectionsPanel.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                selectionsPanelMousePressed(evt);
            }
        });
        selectionsPanel.setLayout(new javax.swing.BoxLayout(selectionsPanel, javax.swing.BoxLayout.Y_AXIS));
        selectionsSrollPane.setViewportView(selectionsPanel);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(selectionsToolBar, javax.swing.GroupLayout.DEFAULT_SIZE, 390, Short.MAX_VALUE)
            .addComponent(selectionsSrollPane)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(selectionsToolBar, javax.swing.GroupLayout.PREFERRED_SIZE, 25, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, 0)
                .addComponent(selectionsSrollPane, javax.swing.GroupLayout.DEFAULT_SIZE, 263, Short.MAX_VALUE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void atomsButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_atomsButtonActionPerformed
        pickManager.setPickMode(PickMode.ATOM);
    }//GEN-LAST:event_atomsButtonActionPerformed

    private void residuesButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_residuesButtonActionPerformed
        pickManager.setPickMode(PickMode.RESIDUE);
    }//GEN-LAST:event_residuesButtonActionPerformed

    private void chainsButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_chainsButtonActionPerformed
        pickManager.setPickMode(PickMode.CHAIN);
    }//GEN-LAST:event_chainsButtonActionPerformed

    private void newSelectionButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_newSelectionButtonActionPerformed
        RenameDialog dialog = new RenameDialog(WindowManager.getDefault().getMainWindow(), true, "New Selection", "resources/selection.png", "New selection's name:");
        dialog.setText("New Selection");
        dialog.setVisible(true);
        if (dialog.getReturnStatus() == 1) {
            selectionController.addSelection(dialog.getText());
        }
    }//GEN-LAST:event_newSelectionButtonActionPerformed

    private void secondaryStructuresButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_secondaryStructuresButtonActionPerformed
        pickManager.setPickMode(PickMode.SECONDARY_STRUCTURE);
    }//GEN-LAST:event_secondaryStructuresButtonActionPerformed

    private void selectionsPanelMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_selectionsPanelMousePressed
        if (evt.getButton() == MouseEvent.BUTTON1) {
            selectionController.clearActiveSelections();
            refreshSelectionMode();
        }
    }//GEN-LAST:event_selectionsPanelMousePressed

    private void noneButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_noneButtonActionPerformed
        pickManager.setPickMode(PickMode.NONE);
    }//GEN-LAST:event_noneButtonActionPerformed
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JToggleButton atomsButton;
    private javax.swing.JToggleButton chainsButton;
    private javax.swing.JButton newSelectionButton;
    private javax.swing.JToggleButton noneButton;
    private javax.swing.JToggleButton residuesButton;
    private javax.swing.JToggleButton secondaryStructuresButton;
    private javax.swing.ButtonGroup selectionModeButtonGroup;
    private javax.swing.JPanel selectionsPanel;
    private javax.swing.JScrollPane selectionsSrollPane;
    private javax.swing.JToolBar selectionsToolBar;
    private javax.swing.JToolBar.Separator toolBarSeparator;
    // End of variables declaration//GEN-END:variables

    void writeProperties(java.util.Properties p) {
        // better to version settings since initial version as advocated at
        // http://wiki.apidesign.org/wiki/PropertyFiles
        p.setProperty("version", "1.0");
    }

    void readProperties(java.util.Properties p) {
        String version = p.getProperty("version");
    }

    private void refreshSelectionMode() {
        switch (pickManager.getPickMode()) {
            case NONE:
                noneButton.setSelected(true);
                break;
            case ATOM:
                atomsButton.setSelected(true);
                break;
            case RESIDUE:
                residuesButton.setSelected(true);
                break;
            case CHAIN:
                chainsButton.setSelected(true);
                break;
            case SECONDARY_STRUCTURE:
                secondaryStructuresButton.setSelected(true);
                break;
        }
    }

    @Override
    public void pickModeChanged(PickMode mode) {
        refreshSelectionMode();
    }

    @Override
    public void itemPicked(PickResult result) {
        // nothing
    }

}
