package cz.caver.gui.selection;

import com.caversoft.color.Color;
import com.caversoft.color.gui.ColorTopComponent;
import com.caversoft.color.gui.ColorableComponent;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.sites.Site;
import com.caversoft.sites.SiteController;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionChangeListener;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.color.SelectionColorController;
import cz.caver.controller.selection.color.SelectionUniformColoringStrategy;
import cz.caver.gui.tunnel.TunnelTopComponent;
import cz.caver.gui.functions.Functions;
import cz.caver.gui.search.RemoveHelper;
import cz.visitlab.gui.utilities.GUIUtils;
import cz.caver.gui.utilities.RenameDialog;
import cz.caver.renderer.util.CenteringUtils;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.RenderingType;
import cz.caver.renderer.SelectionRenderingEvent;
import cz.caver.renderer.SelectionRenderingListener;
import cz.caver.renderer.SelectionRenderingType;
import cz.caver.renderer.renderable.RenderableStructureSelection;
import java.awt.Frame;
import java.awt.event.ActionEvent;
import java.awt.event.MouseEvent;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.*;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 * Panel representing and controlling a single selection.
 */
public final class SelectionPanel extends javax.swing.JPanel implements ColorableComponent,
        SelectionChangeListener, SelectionRenderingListener {

    private StructureController structureController;
    private SelectionController selectionController;
    private SelectionColorController selectionColorController;
    private RenderManager renderManager;
    /**
     * Parent window.
     */
    SelectionTopComponent selectionTopComponent;
    /**
     * Related selection.
     */
    private GlobalSelection selection;
    /**
     * Selection flag.
     */
    private boolean selected;
    /**
     * Structue visibility flag.
     */
    private boolean visible;
    /**
     * Structure locked flag.
     */
    private boolean locked;
    /**
     * Popup menu.
     */
    private JPopupMenu popupMenu;
    //private JCheckBoxMenuItem selectionBoundingBoxViewItem;
    private JCheckBoxMenuItem selectionDotsViewItem;
    private JCheckBoxMenuItem selectionSurfaceItem;
    private JCheckBoxMenuItem labelsMenuItem;
    private JCheckBoxMenuItem showResidueLabels;
    private JMenuItem invertMenuItem;
    private JMenuItem clearMenuItem;
    private JMenuItem renameMenuItem;
    private JMenuItem propertiesMenuItem;
    private JMenuItem removeSelectionMenuItem;
    private JMenuItem removeAtomsMenuItem;
    private JMenuItem showOverviewMenuItem;
    private JMenuItem createStructure;
    /**
     * Binding site creation.
     */
    private JMenuItem convertToBindingSiteMenuItem;
    /**
     * Visualization popup menu.
     */
    private JPopupMenu visualizationPopupMenu;
    private JCheckBoxMenuItem selectionSticksViewItem;
    private JCheckBoxMenuItem selectionBSticksViewItem;
    private JCheckBoxMenuItem selectionVDWViewItem;
    static final String VISIBLE_ICON_PATH = "/resources/visible.png";
    static final String INVISIBLE_ICON_PATH = "/resources/invisible.png";
    static final String LOCKED_ICON_PATH = "/resources/locked.png";
    static final String UNLOCKED_ICON_PATH = "/resources/unlocked.png";
    static final String RENAME_ICON_PATH = "/resources/rename.png";
    static final String PROPERTIES_ICON_PATH = "/resources/properties.png";
    static final String SELECTION_DOTS_ICON_PATH = "/resources/structure_dots.png";
    static final String SELECTION_BOUNDING_BOX_ICON_PATH = "/resources/selection_bounding_box.png";
    static final String SELECTION_STICKS_ICON_PATH = "/resources/structure_sticks.png";
    static final String SELECTION_BSTICKS_ICON_PATH = "/resources/structure_bsticks.png";
    static final String SELECTION_VDW_ICON_PATH = "/resources/structure_vdw.png";
    static final String SELECTION_SURFACE_ICON_PATH = "/resources/structure_surface.png";
    private final Icon visibleIcon = new ImageIcon(this.getClass().getResource(VISIBLE_ICON_PATH));
    private final Icon invisibleIcon = new ImageIcon(this.getClass().getResource(INVISIBLE_ICON_PATH));
    private final Icon lockedIcon = new ImageIcon(this.getClass().getResource(LOCKED_ICON_PATH));
    private final Icon unlockedIcon = new ImageIcon(this.getClass().getResource(UNLOCKED_ICON_PATH));

    public SelectionPanel(SelectionTopComponent parent, final GlobalSelection selection) {
        initComponents();

        renderManager = Lookup.getDefault().lookup(RenderManager.class);
        
        selectionController = Lookup.getDefault().lookup(SelectionController.class);
        selectionColorController = Lookup.getDefault().lookup(SelectionColorController.class);
        renderManager = Lookup.getDefault().lookup(RenderManager.class);
        structureController = Lookup.getDefault().lookup(StructureController.class);
        selectionTopComponent = parent;
        this.selection = selection;
        visible = true;
        locked = false;

        visibleSwitch.setToolTipText("Hide");
        lockedSwitch.setToolTipText("Lock");
        resetName();
        updateVisible(selection.isVisible());
        setZoomButtonEnabled(selection.getAtomCount() > 0);

        // right-click popup menu
        popupMenu = new JPopupMenu();

        labelsMenuItem = new JCheckBoxMenuItem("Show Labels");
        invertMenuItem = new JMenuItem("Invert");
        clearMenuItem = new JMenuItem("Clear");
        renameMenuItem = new JMenuItem("Rename...", new ImageIcon(this.getClass().getResource(RENAME_ICON_PATH)));
        propertiesMenuItem = new JMenuItem("Properties...", new ImageIcon(this.getClass().getResource(PROPERTIES_ICON_PATH)));
        removeSelectionMenuItem = new JMenuItem("Remove Selection");
        removeAtomsMenuItem = new JMenuItem("Remove Atoms From Structure");
        showOverviewMenuItem = new JMenuItem("What's Selected?");
        createStructure = new JMenuItem("Structure From Selection");
        showResidueLabels = new JCheckBoxMenuItem("Show Residue Labels");
        // visualization popup menu
        visualizationPopupMenu = new JPopupMenu();
        selectionDotsViewItem = new JCheckBoxMenuItem("Dots", new ImageIcon(this.getClass().getResource(SELECTION_DOTS_ICON_PATH)));
        //selectionDotsViewItem.setSelected(true);
        selectionSticksViewItem = new JCheckBoxMenuItem("Sticks", new ImageIcon(this.getClass().getResource(SELECTION_STICKS_ICON_PATH)));
        selectionBSticksViewItem = new JCheckBoxMenuItem("Balls & Sticks", new ImageIcon(this.getClass().getResource(SELECTION_BSTICKS_ICON_PATH)));
        selectionBSticksViewItem.setSelected(true);
        selectionVDWViewItem = new JCheckBoxMenuItem("Van der Waals Radii", new ImageIcon(this.getClass().getResource(SELECTION_VDW_ICON_PATH)));
        selectionSurfaceItem = new JCheckBoxMenuItem("Surface", new ImageIcon(this.getClass().getResource(SELECTION_SURFACE_ICON_PATH)));
        //selectionBoundingBoxViewItem = new JCheckBoxMenuItem("Bounding Boxes", new ImageIcon(this.getClass().getResource(SELECTION_BOUNDING_BOX_ICON_PATH)));
        convertToBindingSiteMenuItem = new JMenuItem("Convert To Starting Point...");

        visualizationPopupMenu.add(selectionDotsViewItem);
        visualizationPopupMenu.add(selectionSticksViewItem);
        visualizationPopupMenu.add(selectionBSticksViewItem);
        visualizationPopupMenu.add(selectionVDWViewItem);
        visualizationPopupMenu.add(selectionSurfaceItem);
        //visualizationPopupMenu.add(selectionBoundingBoxViewItem);
        
        invertMenuItem.addActionListener((ActionEvent evt) -> {
            selectionController.invert(selection);
        });

        clearMenuItem.addActionListener((ActionEvent evt) -> {
            selectionController.clear(selection);
        });

        propertiesMenuItem.addActionListener((ActionEvent evt) -> {
            propertiesActionPerformed();
        });

        renameMenuItem.addActionListener((ActionEvent evt) -> {
            renameActionPerformed();
        });

        removeSelectionMenuItem.addActionListener((ActionEvent evt) -> {
            closeButtonActionPerformed(evt);
        });

        removeAtomsMenuItem.addActionListener((ActionEvent evt) -> {
            removeAtomsActionPerformed(evt);
        });

        showOverviewMenuItem.addActionListener((ActionEvent evt) -> {
            showOverviewButtonActionPerformed(evt);
        });

        createStructure.addActionListener((ActionEvent e) -> {
            createStructureButtonActionPerformed(e);
        });

        showResidueLabels.addActionListener((ActionEvent e) -> {
            changeSelectionRenderingType(selection, SelectionRenderingType.SELECTION_RESIDUE_LABELS, showResidueLabels.isSelected());
        });

        selectionDotsViewItem.addActionListener((ActionEvent e) -> {
            changeSelectionRenderingType(selection, SelectionRenderingType.SELECTION_DOTS, selectionDotsViewItem.isSelected());
        });

//        selectionBoundingBoxViewItem.addActionListener(new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e) {
//                changeSelectionRenderingType(selection, SelectionRenderingType.SELECTION_BOUNDING_BOX, selectionBoundingBox.isSelected());
//                if (selectionBoundingBoxViewItem.isSelected()) {
//                    renderManager.activateSelectionRenderingType(selection, SelectionRenderingType.SELECTION_BOUNDING_BOX);
//                } else {
//                    renderManager.deactivateSelectionRenderingType(selection, SelectionRenderingType.SELECTION_BOUNDING_BOX);
//                }
//            }
//        });

        selectionSticksViewItem.addActionListener((ActionEvent e) -> {
            changeSelectionRenderingType(selection, SelectionRenderingType.SELECTION_STICKS, selectionSticksViewItem.isSelected());
        });

        selectionBSticksViewItem.addActionListener((ActionEvent e) -> {
            changeSelectionRenderingType(selection, SelectionRenderingType.SELECTION_BSTICKS, selectionBSticksViewItem.isSelected());
            changeSelectionRenderingType(selection, SelectionRenderingType.SELECTION_BSTICKS_PATCH, selectionBSticksViewItem.isSelected());
        });

        selectionVDWViewItem.addActionListener((ActionEvent e) -> {
            changeSelectionRenderingType(selection, SelectionRenderingType.SELECTION_VDW, selectionVDWViewItem.isSelected());
            changeSelectionRenderingType(selection, SelectionRenderingType.SELECTION_VDW_PATCH, selectionVDWViewItem.isSelected());
        });

        selectionSurfaceItem.addActionListener((ActionEvent e) -> {
            changeSelectionRenderingType(selection, SelectionRenderingType.SELECTION_SURFACE, selectionSurfaceItem.isSelected());
        });

        labelsMenuItem.addActionListener((ActionEvent e) -> {
            if (labelsMenuItem.isSelected()) {
                //renderManager.activateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_LABELS);
            } else {
                //renderManager.deactivateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_LABELS);
            }
        });

        convertToBindingSiteMenuItem.addActionListener((ActionEvent e) -> {
            SelectionToActiveSiteDialog dialog = new SelectionToActiveSiteDialog(selection);
            dialog.setVisible(true);
            if (dialog.getReturnStatus() == 1) {
                Site bs = selection.toSite(dialog.getStructure());
                //SiteFunctions.addSite(dialog.getStructure(), bs);
                SiteController sc = Lookup.getDefault().lookup(SiteController.class);
                sc.addSite(dialog.getStructure(), bs);
                structureController.setActiveStructure(dialog.getStructure());
                // select newly created binding site
                TunnelTopComponent ttc =
                        (TunnelTopComponent) WindowManager.getDefault().findTopComponent("TunnelTopComponent");
                if (!ttc.isOpened()) {
                    ttc.open();
                }
                ttc.requestActive();
                ttc.setSelectedBindingSite(bs);
            }
        });

        //popupMenu.add(selectionDotsViewItem);
        //popupMenu.add(selectionBoundingBoxViewItem);
        //popupMenu.add(labelsMenuItem);
        //popupMenu.addSeparator();        
        popupMenu.add(showResidueLabels);
        popupMenu.add(invertMenuItem);
        popupMenu.add(clearMenuItem);
        popupMenu.addSeparator();
        //popupMenu.add(convertToBindingSiteMenuItem);
        //popupMenu.add(convertToStructureMenuItem);
        //popupMenu.addSeparator();
        //popupMenu.add(propertiesMenuItem);
        popupMenu.add(renameMenuItem);
        popupMenu.addSeparator();
        //popupMenu.add(removeAtomsMenuItem);
        popupMenu.add(removeSelectionMenuItem);
        popupMenu.addSeparator();
        popupMenu.add(showOverviewMenuItem);
        popupMenu.addSeparator();
        popupMenu.add(createStructure);

        init();
    }

    private void init() {
        renderManager.addSelectionRenderingListener(this);
        selectionController.addSelectionChangeListener(this);
    }

    private void changeSelectionRenderingType(GlobalSelection selection, SelectionRenderingType type, boolean selected) {
        if (this.selectionController.getActiveSelections().contains(selection)) {
            for (GlobalSelection sel : this.selectionController.getActiveSelections()) {
                if (selected) {
                    renderManager.activateSelectionRenderingType(sel, type);
                } else {
                    renderManager.deactivateSelectionRenderingType(sel, type);
                }
            }
        } else {
            if (selected) {
                renderManager.activateSelectionRenderingType(selection, type);
            } else {
                renderManager.deactivateSelectionRenderingType(selection, type);
            }
        }
    }

    public void resetName() {
        wrapperPanel.setToolTipText(selection.getToolTipText());
        nameLabel.setText(selection.getName());
    }

    public void select() {
        this.selected = true;
        selectionPanel.setBackground(Color.LIGHT_ORANGE_BACKGROUND);
        wrapperPanel.setBorder(javax.swing.BorderFactory.createLineBorder(Color.CAVER_ORANGE));
        selectionTopComponent.setLastSelectedSelection(selection);
        renderManager.activateSelectionRenderingType(selection, SelectionRenderingType.SELECTION_DOTS);
        selectionDotsViewItem.setSelected(true);
    }

    public void deselect() {
        selected = false;
        selectionPanel.setBackground(Color.LIGHT_BLUE_BACKGROUND);
        wrapperPanel.setBorder(javax.swing.BorderFactory.createLineBorder(Color.CAVER_LIGHT_BLUE));
        renderManager.deactivateSelectionRenderingType(selection, SelectionRenderingType.SELECTION_DOTS);
        selectionDotsViewItem.setSelected(false);
    }

    private void updateLocked(boolean locked) {
        this.locked = locked;
        if (locked) {
            lockedSwitch.setIcon(lockedIcon);
            lockedSwitch.setToolTipText("Unlock (enable change)");
        } else {
            lockedSwitch.setIcon(unlockedIcon);
            lockedSwitch.setToolTipText("Lock (disable change)");
        }
    }

    private void updateVisible(boolean visible) {
        this.visible = visible;
        if (visible) {
            visibleSwitch.setIcon(visibleIcon);
            visibleSwitch.setToolTipText("Hide");
        } else {
            visibleSwitch.setIcon(invisibleIcon);
            visibleSwitch.setToolTipText("Show");
        }
    }
    
    private void setZoomButtonEnabled(boolean enabled) {
        zoomButton.setEnabled(enabled);
        if (enabled) {
            zoomButton.setToolTipText("Zoom");
        } else {
            zoomButton.setToolTipText("Contains no elements");
        }
    }

    private void propertiesActionPerformed() {
        //TODO
//        TopComponent tc = WindowManager.getDefault().findTopComponent("StructurePropertiesTopComponent");
//        if (!tc.isOpened()) {
//            tc.open();
//        }
//        ((StructurePropertiesTopComponent) tc).setSelection(selection);
//        tc.requestActive();
    }

    private void renameActionPerformed() {
        RenameDialog dialog = new RenameDialog(WindowManager.getDefault().getMainWindow(), true, "Rename Selection", "resources/selection.png", "Selection's name:");
        dialog.setText(selection.getName());
        dialog.setVisible(true);
        if (dialog.getReturnStatus() == 1) {
            selection.setName(dialog.getText());
        }
    }

    @Override
    public void renderingStarted() {
        // no reaction
    }

    @Override
    public void renderingFinished() {
        // no reaction
    }

    @Override
    public void renderingTypeActivated(SelectionRenderingEvent e) {
        // no reaction
    }

    @Override
    public void renderingTypeDeactivated(SelectionRenderingEvent e) {
        // no reaction
    }

    @Override
    public void renderingTypesChanged() {
        // no reaction
    }

    @Override
    public void visibilityChanged(SelectionRenderingEvent e) {
        if (e.getSelection() == selection) {
            updateVisible(selection.isVisible());
        }
    }

    @Override
    public void stateChanged(SelectionRenderingEvent e) {
        if (e.getSelection() == selection) {
            updateLocked(selection.isLocked());
        }
    }

    @Override
    public void applyColor(Color color) {
        ColoringStrategy uniform = selectionColorController.getColoringStrategy(SelectionColorController.getDefault().UNIFORM_COLORING_TYPE,
                SelectionUniformColoringStrategy.NAME);
        
        if (selectionController.getActiveSelections().contains(selection)) {
            selectionColorController.applyColoringStrategy(uniform);
            for (GlobalSelection sel : selectionController.getActiveSelections()) {
                selectionColorController.setColor(sel.getId(), color);
            }
        } else {
            selectionColorController.setColoringStrategy(uniform, selection);
            selectionColorController.setColor(selection, SelectionColorController.getDefault().UNIFORM_COLORING_TYPE, selection.getId(), color);
        }
        
        // TODO remove, react to some event in RenderManager
        RenderingRefresher.requestRefresh();
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {
        java.awt.GridBagConstraints gridBagConstraints;

        wrapperPanel = new javax.swing.JPanel();
        selectionPanel = new javax.swing.JPanel();
        nameLabel = new javax.swing.JLabel();
        zoomButton = new javax.swing.JLabel();
        visualizationButton = new javax.swing.JLabel();
        colorsButton = new javax.swing.JLabel();
        visibleSwitch = new javax.swing.JLabel();
        lockedSwitch = new javax.swing.JLabel();
        closeButton = new javax.swing.JButton();

        setBackground(new java.awt.Color(255, 255, 255));
        setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 2, 0));
        setLayout(new javax.swing.BoxLayout(this, javax.swing.BoxLayout.Y_AXIS));

        wrapperPanel.setBorder(javax.swing.BorderFactory.createLineBorder(Color.CAVER_LIGHT_BLUE));
        wrapperPanel.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                wrapperPanelMousePressed(evt);
            }
        });

        selectionPanel.setBackground(Color.LIGHT_BLUE_BACKGROUND);
        selectionPanel.setBorder(javax.swing.BorderFactory.createEmptyBorder(3, 3, 3, 3));
        selectionPanel.setLayout(new java.awt.GridBagLayout());

        nameLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        nameLabel.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/structure_file.png"))); // NOI18N
        nameLabel.setText(org.openide.util.NbBundle.getMessage(SelectionPanel.class, "SelectionPanel.nameLabel.text")); // NOI18N
        nameLabel.setMinimumSize(new java.awt.Dimension(150, 16));
        nameLabel.setPreferredSize(new java.awt.Dimension(150, 16));
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.weightx = 1.0;
        selectionPanel.add(nameLabel, gridBagConstraints);

        zoomButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/zoom.png"))); // NOI18N
        zoomButton.setText(org.openide.util.NbBundle.getMessage(SelectionPanel.class, "SelectionPanel.zoomButton.text")); // NOI18N
        zoomButton.setToolTipText(org.openide.util.NbBundle.getMessage(SelectionPanel.class, "SelectionPanel.zoomButton.toolTipText")); // NOI18N
        zoomButton.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                zoomButtonMousePressed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 18, 0, 0);
        selectionPanel.add(zoomButton, gridBagConstraints);

        visualizationButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/visualization.png"))); // NOI18N
        visualizationButton.setText(org.openide.util.NbBundle.getMessage(SelectionPanel.class, "SelectionPanel.visualizationButton.text")); // NOI18N
        visualizationButton.setToolTipText(org.openide.util.NbBundle.getMessage(SelectionPanel.class, "SelectionPanel.visualizationButton.toolTipText")); // NOI18N
        visualizationButton.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                visualizationButtonMousePressed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 2;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 3, 0, 0);
        selectionPanel.add(visualizationButton, gridBagConstraints);

        colorsButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/colors.png"))); // NOI18N
        colorsButton.setText(org.openide.util.NbBundle.getMessage(SelectionPanel.class, "SelectionPanel.colorsButton.text")); // NOI18N
        colorsButton.setToolTipText(org.openide.util.NbBundle.getMessage(SelectionPanel.class, "SelectionPanel.colorsButton.toolTipText")); // NOI18N
        colorsButton.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                colorsButtonMousePressed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 3;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 3, 0, 0);
        selectionPanel.add(colorsButton, gridBagConstraints);

        visibleSwitch.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/visible.png"))); // NOI18N
        visibleSwitch.setText(org.openide.util.NbBundle.getMessage(SelectionPanel.class, "SelectionPanel.visibleSwitch.text")); // NOI18N
        visibleSwitch.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                visibleSwitchMousePressed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 4;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 3, 0, 0);
        selectionPanel.add(visibleSwitch, gridBagConstraints);

        lockedSwitch.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/unlocked.png"))); // NOI18N
        lockedSwitch.setText(org.openide.util.NbBundle.getMessage(SelectionPanel.class, "SelectionPanel.lockedSwitch.text")); // NOI18N
        lockedSwitch.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                lockedSwitchMousePressed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 5;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 3, 0, 0);
        selectionPanel.add(lockedSwitch, gridBagConstraints);

        closeButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/close.png"))); // NOI18N
        closeButton.setText(org.openide.util.NbBundle.getMessage(SelectionPanel.class, "SelectionPanel.closeButton.text")); // NOI18N
        closeButton.setToolTipText(org.openide.util.NbBundle.getMessage(SelectionPanel.class, "SelectionPanel.closeButton.toolTipText")); // NOI18N
        closeButton.setMaximumSize(new java.awt.Dimension(17, 17));
        closeButton.setMinimumSize(new java.awt.Dimension(17, 17));
        closeButton.setPreferredSize(new java.awt.Dimension(17, 17));
        closeButton.setVerticalAlignment(javax.swing.SwingConstants.TOP);
        closeButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                closeButtonActionPerformed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 6;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 3, 0, 0);
        selectionPanel.add(closeButton, gridBagConstraints);

        javax.swing.GroupLayout wrapperPanelLayout = new javax.swing.GroupLayout(wrapperPanel);
        wrapperPanel.setLayout(wrapperPanelLayout);
        wrapperPanelLayout.setHorizontalGroup(
            wrapperPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(selectionPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        wrapperPanelLayout.setVerticalGroup(
            wrapperPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, wrapperPanelLayout.createSequentialGroup()
                .addGap(0, 0, 0)
                .addComponent(selectionPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
        );

        add(wrapperPanel);
    }// </editor-fold>//GEN-END:initComponents

    private void visualizationButtonMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_visualizationButtonMousePressed
        if (evt.getButton() == MouseEvent.BUTTON1) {
            for (Structure s : structureController.getStructures()) {
                RenderableStructureSelection rss = renderManager.getRenderableStructure(s).getRenderableStructureSelections().get(selection.getId());
                if (rss != null) {
                    Set<RenderingType> rt = rss.getRenderingTypes();
                    selectionDotsViewItem.setSelected(rt.contains(SelectionRenderingType.SELECTION_DOTS));
                    selectionSticksViewItem.setSelected(rt.contains(SelectionRenderingType.SELECTION_STICKS));
                    selectionBSticksViewItem.setSelected(rt.contains(SelectionRenderingType.SELECTION_BSTICKS));
                    selectionVDWViewItem.setSelected(rt.contains(SelectionRenderingType.SELECTION_VDW));
                    selectionSurfaceItem.setSelected(rt.contains(SelectionRenderingType.SELECTION_SURFACE));
                    break;
                }
            }

            visualizationPopupMenu.show(visualizationButton, evt.getX(), evt.getY());
        }
    }//GEN-LAST:event_visualizationButtonMousePressed

    private void colorsButtonMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_colorsButtonMousePressed
        if (evt.getButton() == MouseEvent.BUTTON1) {
            ColorTopComponent ctc = (ColorTopComponent) WindowManager.getDefault().findTopComponent("ColorTopComponent");
            if (!ctc.isOpened()) {
                ctc.open();
            }
            ctc.requestActive();
            ctc.setSelectedColoringPanel(selectionColorController.getPanel());
        }
    }//GEN-LAST:event_colorsButtonMousePressed

    private void visibleSwitchMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_visibleSwitchMousePressed
        if (evt.getButton() == MouseEvent.BUTTON1) {
            boolean state = !visible;
            if (selectionController.getActiveSelections().contains(selection)) {
                for (GlobalSelection sel : selectionController.getActiveSelections()) {
                    renderManager.setRenderableSelectionVisible(sel, state);
                }
            } else {
                renderManager.setRenderableSelectionVisible(selection, state);
            }
        }
    }//GEN-LAST:event_visibleSwitchMousePressed

    private void lockedSwitchMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_lockedSwitchMousePressed
        if (evt.getButton() == MouseEvent.BUTTON1) {
            boolean state = !locked;
            if (selectionController.getActiveSelections().contains(selection)) {
                for (GlobalSelection sel : selectionController.getActiveSelections()) {
                    renderManager.setRenderableSelectionLocked(sel, state);
                }
            } else {
                renderManager.setRenderableSelectionLocked(selection, state);
            }
        }
    }//GEN-LAST:event_lockedSwitchMousePressed

    private void removeAtomsActionPerformed(java.awt.event.ActionEvent evt) {
        boolean remove = GUIUtils.tryShowAskRemoveDialog(
                "Do you really want to remove selected atoms?"); // Dialogs.removeStructureElementsConfirmation()
        if (!remove) {
            return;
        }

        Map<Structure, Set<StructureElement>> elements = new HashMap<>();

        List<GlobalSelection> activeSelection = selectionController.getActiveSelections();
        if (activeSelection.size() > 1 && activeSelection.contains(selection)) {
            for (int i = selectionController.getActiveSelections().size() - 1; i >= 0; i--) {
                GlobalSelection gs = selectionController.getActiveSelections().get(i);

                // obtain what to remove - sorted by structure
                for (Atom atom : gs.getAtoms()) {
                    if (!elements.containsKey(atom.getStructure())) {
                        elements.put(atom.getStructure(), new HashSet<>());
                    }
                    elements.get(atom.getStructure()).add(atom);
                }
            }
            // remove active selections since they are empty
            for (int i = selectionController.getActiveSelections().size() - 1; i >= 0; i--) {
                GlobalSelection gs = selectionController.getActiveSelections().get(i);
                selectionController.removeSelection(gs);
            }
        } else {
            for (Atom atom : selection.getAtoms()) {
                if (!elements.containsKey(atom.getStructure())) {
                    elements.put(atom.getStructure(), new HashSet<>());
                }
                elements.get(atom.getStructure()).add(atom);
            }
            selectionController.removeSelection(selection);
        }

        // removes all elements
        RemoveHelper.remove(elements);
    }

    private void closeButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_closeButtonActionPerformed
        // try to ask whether remove
        boolean remove = GUIUtils.tryShowAskRemoveDialog("Do you really want to remove chosen selections?");
        if (!remove) {
            return;
        }
        
        if (selectionController.getActiveSelections().size() > 1 && selectionController.getActiveSelections().contains(selection)) {
            for (int i = selectionController.getActiveSelections().size() - 1; i >= 0; i--) {
                GlobalSelection sel = selectionController.getActiveSelections().get(i);
                selectionController.removeSelection(sel);
            }
        } else {
            selectionController.removeSelection(selection);
        }
    }//GEN-LAST:event_closeButtonActionPerformed

    private void showOverviewButtonActionPerformed(java.awt.event.ActionEvent evt) {
        Frame mainWindow = WindowManager.getDefault().getMainWindow();
        SelectionOverviewDialog dlg = new SelectionOverviewDialog(mainWindow, true);
        dlg.setSelection(selection);
        dlg.setVisible(true);
    }

    private void createStructureButtonActionPerformed(java.awt.event.ActionEvent evt) {
        if (selection.getAtoms().isEmpty() && selection.getResidues().isEmpty() && selection.getChains().isEmpty()) {
            Dialogs.selectionCannotBeEmpty(this);
            return;
        }

        Functions.createStructureFromSelection(selection);
    }

    private void wrapperPanelMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_wrapperPanelMousePressed
        // if left mouse button is pressed, structure is selected/deselected
        if (evt.getButton() == MouseEvent.BUTTON1) {
            if (!selected) {
                if (evt.isControlDown()) {
                    selectionController.activateSelection(selection);
                } else if (evt.isShiftDown()) {
                    selectionController.activateSelections(selectionTopComponent.getSelectionsToSelect(selection));
                } else {
                    selectionController.activateSelectionExclusively(selection);
                }
                select();
            } else {
                if ((selectionController.getActiveSelections().size() > 1) && (!evt.isControlDown())) {
                    selectionController.activateSelectionExclusively(selection);
                } else {
                    selectionController.deactivateSelection(selection);
                    deselect();
                }
            }
        } else if (evt.getButton() == MouseEvent.BUTTON3) {
            // right mouse button invokes popup menu
            popupMenu.show(this, evt.getX(), evt.getY());
        }
    }//GEN-LAST:event_wrapperPanelMousePressed

    private void zoomButtonMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_zoomButtonMousePressed
        if (!zoomButton.isEnabled()) {
            // event is not prevented when disabled - see JComponent.setEnabled
            return;
        }
        if (selectionController.getActiveSelections().size() > 1
                && selectionController.getActiveSelections().contains(selection)) {
            CenteringUtils.centerSelections(selectionController.getActiveSelections());
        } else {
            CenteringUtils.center(selection);
        }
    }//GEN-LAST:event_zoomButtonMousePressed
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton closeButton;
    private javax.swing.JLabel colorsButton;
    private javax.swing.JLabel lockedSwitch;
    private javax.swing.JLabel nameLabel;
    private javax.swing.JPanel selectionPanel;
    private javax.swing.JLabel visibleSwitch;
    private javax.swing.JLabel visualizationButton;
    private javax.swing.JPanel wrapperPanel;
    private javax.swing.JLabel zoomButton;
    // End of variables declaration//GEN-END:variables

    @Override
    public void selectionElementsAdded(GlobalSelection selection, Collection<StructureElement> elements) {
        // no action needed
    }

    @Override
    public void selectionElementsRemoved(GlobalSelection selection, Collection<StructureElement> elements) {
        // no action needed
    }

    @Override
    public void selectionChanged(GlobalSelection selection) {
        if (this.selection.equals(selection)) {
            boolean zoomEnabled = selection.getAtomCount() > 0;
            setZoomButtonEnabled(zoomEnabled);
        }
    }

    @Override
    public void selectionNameChanged(GlobalSelection gs) {
        resetName();
    }
    
    
    
}
