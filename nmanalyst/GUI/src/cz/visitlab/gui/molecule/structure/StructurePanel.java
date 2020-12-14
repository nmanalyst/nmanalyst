package cz.visitlab.gui.molecule.structure;

import com.caversoft.color.Color;
import com.caversoft.color.gui.ColorTopComponent;
import com.caversoft.configuration.Configuration;
import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.loader.ExportManager;
import com.caversoft.loader.exception.StructureExportException;
import com.caversoft.loader.fasta.FASTAStructureExporter;
import com.caversoft.loader.pdb.PDBStructureFileFilter;
import com.caversoft.loader.stl.STLStructureExporterDlg;
import com.caversoft.sites.Site;
import com.caversoft.sites.SiteSource;
import com.caversoft.structure.Structure;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.io.TunnelImporter;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.settings.SettingsController;
import cz.caver.gui.functions.Functions;
import cz.caver.gui.structure.RemoveLigandsDialog;
import cz.caver.gui.structure.algorithm.hydrogen.TitratableResiduesConfigurationDialog;
import cz.visitlab.gui.molecule.tunnel.TunnelResultPanel;
import cz.visitlab.gui.utilities.GUIUtils;
import cz.caver.gui.utilities.RenameDialog;
import cz.caver.renderer.*;
import cz.caver.renderer.filter.AtomFilter;
import cz.caver.renderer.filter.StructureFilterManager;
import cz.caver.renderer.util.CenteringUtils;
import cz.visitlab.core.assertion.Assert;
import cz.visitlab.gui.controls.actions.MenuAction;
import cz.visitlab.gui.controls.actions.SwitchableButtonAction;
import cz.visitlab.gui.molecule.MolecularDataPanel;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.*;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import javax.swing.filechooser.FileFilter;
import javax.swing.filechooser.FileNameExtensionFilter;
import lombok.NonNull;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * A data panel representing and controlling a single loaded structure.
 */
public final class StructurePanel extends MolecularDataPanel implements StructureListener, StructureRenderingListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The instance of structure controller.
     */
    protected StructureController structureController;
    /**
     * The instance of selection controller.
     */
    private SelectionController selectionController;
    
   
    /**
     * The instance of filter manager.
     */
    private StructureFilterManager filterManager;
    /**
     * The instance of configuration.
     */
    private Configuration configuration;
    /**
     * The parent window.
     */
    private StructureTopComponent structureTopComponent;
    /**
     * The label controlling the structure lock.
     */
    protected final SwitchableButtonAction lockSwitch;
    /**
     * The label controlling the structure symmetry.
     */
    protected final SwitchableButtonAction symmetrySwitch;
    /**
     * The map of currently available structure rendering types and related menu items.
     */
    private Map<RenderingType, JMenuItem> activeStructureViewMenuItems = new HashMap<>();

//==============================================================================
// AbstractControlPanel
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the structure corresponding to this panel will be removed.
     */
    @Override
    public void onPanelClosed() {
        // try to ask whether to remove
        boolean remove = GUIUtils.tryShowAskRemoveDialog("Do you really want to remove selected structures?");
        if (!remove) {
            return;
        }

        if (structureController.getActiveStructures().size() > 1 && structureController.getActiveStructures().contains(structure)) {
            List<Structure> structures = new ArrayList<>(structureController.getActiveStructures());
            structureController.removeStructures(structures);
        } else {
            structureController.removeStructure(structure);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * The method returns the name of the corresponding structure.
     */
    @Override
    protected String getTitle() {
        return structure.getName();
    }

    /**
     * {@inheritDoc}
     * <p>
     * The method returns the tool tip of the corresponding structure.
     */
    @Override
    protected String getToolTip() {
        return structure.getToolTipText();
    }

//==============================================================================
// Constructors
//==============================================================================
//==============================================================================
// ActivatableControlPanel
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * This method uses the number of active structures to determine the number of active panels.
     */
    @Override
    protected boolean isMultiplePanelsActive() {
        return structureController.getActiveStructureCount() > 1;
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the corresponding structure (and potentially some other structures) will be activated according to
     * the specified rules.
     */
    @Override
    public void activateImpl(ActivationRules rules) {
        switch (rules) {
            case ACTIVATE_THIS_AND_KEEP_REST:
                structureController.addActiveStructure(structure);
                break;
            case ACTIVATE_ALL_FROM_LAST_TO_THIS:
                structureController.addActiveStructures(structureTopComponent.findStructuresBetween(structure));
                break;
            case ACTIVATE_THIS_AND_DEACTIVATE_REST:
                structureController.setActiveStructure(structure);
                break;
            case UI_UPDATE_ONLY:
                // do nothing
                break;
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the corresponding structure (and potentially some other structures) will be deactivated according to
     * the specified rules.
     */
    @Override
    public void deactivateImpl(DeactivationRules rules) {
        switch (rules) {
            case DEACTIVATE_THIS_AND_KEEP_REST:
                structureController.removeActiveStructure(structure);
                break;
            case KEEP_THIS_DEACTIVATE_REST:
                structureController.setActiveStructure(structure);
                break;
            case UI_UPDATE_ONLY:
                // do nothing
                break;
        }
    }

//==============================================================================
// VisibleDataControlPanel
//==============================================================================    
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the visibility of all active structures will be updated.
     */
    @Override
    protected void visibleSwitchMousePressed() {
        if (structureController.getActiveStructures().contains(structure)) {
            boolean state = !visibleSwitch.getState();
            structureController.getActiveStructures().forEach(s -> {
                renderManager.setRenderableStructureVisible(s, state);
            });
        } else {
            renderManager.setRenderableStructureVisible(structure, !visibleSwitch.getState());
        }
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Refreshes the 'active' state of all tunnel result panels.
     */
    public void refreshActiveTunnelResults() {
        for (TunnelResultPanel trp : tunnelResultPanels.values()) {
            trp.refreshActiveTunnels();
            trp.refreshTitleAndToolTip();
        }
    }

    /**
     * Counts currently active tunnel result panels.
     *
     * @return the number of active tunnel result panels
     */
    public int computeActiveTunnelResultPanelsCount() {
        int count = 0;
        for (TunnelResultPanel csp : tunnelResultPanels.values()) {
            if (csp.isActive()) {
                count++;
            }
        }
        return count;
    }

    /**
     * Adds a new menu item allowing to change the visualization of the structure corresponding to this panel.
     *
     * @param the TODO
     */
    public void addStructureVisualizatonMenuItem(@NonNull MenuAction menu, @NonNull String text, @NonNull String iconPath, @NonNull StructureRenderingType... types) {
        Assert.nonEmpty(text, "text");
        Assert.nonEmpty(iconPath, "iconPath");

        JCheckBoxMenuItem item = menu.addCheckBoxMenuItem(text, new ImageIcon(this.getClass().getResource(iconPath)));
        item.addActionListener((event) -> {
            for (StructureRenderingType type : types) {
                changeStructureRenderingType(structure, type, item.isSelected());
                activeStructureViewMenuItems.put(type, item);
            }
        });
    }

//==============================================================================
// Methods (UI Actions)
//==============================================================================
    /**
     * Invoked when a user clicks on the {@link #wrapperPanel} using left mouse button.
     * <p>
     * When invoked the corresponding structure or all active structures if there are multiple will be locked/unlocked.
     */
    private void lockedSwitchMousePressed() {
        boolean state = !lockSwitch.getState();
        if (structureController.getActiveStructures().contains(structure)) {
            for (Structure cs : structureController.getActiveStructures()) {
                renderManager.setRenderableStructureTransformationLocked(cs, state);
            }
        } else {
            renderManager.setRenderableStructureTransformationLocked(structure, state);
        }
    }

    /**
     * Invoked when a user clicks on the {@link #symmetrySwitch} using left mouse button.
     * <p>
     * When invoked the symmetry of the corresponding structure will be updated.
     */
    private void symmetrySwitchMousePressed() {
        if (symmetrySwitch.isEnabled()) {
            // Disables GUI
            setCloseEnabled(false);
            symmetrySwitch_OLD.setEnabled(false);
            boolean state = !symmetrySwitch.getState();

            Functions.updateStructureSymmetry(structure, state, () -> {
                // Enables GUI
                setCloseEnabled(true);
                symmetrySwitch_OLD.setEnabled(true);
            });

            symmetrySwitch.updateState(state);
        }
    }

    /**
     * Invoked when a user clicks on the {@link #colorsButton} using left mouse button.
     * <p>
     * When invoked the coloring panel will be activated and the structure corresponding to this panel will be selected.
     */
    private void colorsButtonMousePressed() {
        ColorTopComponent ctc = (ColorTopComponent) WindowManager.getDefault().findTopComponent("ColorTopComponent");
        if (!ctc.isOpened()) {
            ctc.open();
        }
        ctc.requestActive();

        StructureColorController scc = Lookup.getDefault().lookup(StructureColorController.class);
        scc.setActiveColorable(structure);
        ctc.setSelectedColoringPanel(scc.getPanel());
    }

    /**
     * Invoked when a user clicks on the {@link #zoomButton} using left mouse button.
     * <p>
     * When invoked the 3D view will zoom on the structure corresponding to this panel or all active structures if
     * multiple are selected.
     */
    private void zoomButtonMousePressed() {
        if (structureController.getActiveStructures().size() > 1 && structureController.getActiveStructures().contains(structure)) {
            CenteringUtils.centerStructures(structureController.getActiveStructures());
        } else {
            CenteringUtils.center(structure);
        }
    }

//==============================================================================
// TO BE CLEANED
//==============================================================================
    /**
     * The molecule structure associated with this panel.
     */
    private final Structure structure;

    /**
     * Related tunnel result panels.
     */
    private Map<TunnelResult, TunnelResultPanel> tunnelResultPanels = new HashMap<>();

    /**
     * Right-click popup menu.
     */
    private JCheckBoxMenuItem labelsMenuItem;
    private JCheckBoxMenuItem gizmoMenuItem;
    private JMenuItem zoomMenuItem;
    private JMenu hydrogensSubmenu;
    /**
     * A sub-menu for actions regarding tunnels.
     */
    private JMenu tunnelsSubmenu;
    private JMenu exportSubmenu;
    private JMenu selectionSubmenu;
    private JMenu removeSubmenu;
    private JMenuItem alignmentMenuItem;
    private JMenuItem measurementMenuItem;
    private JMenuItem aminoAcidsSelectionMenuItem;
    private JMenuItem backboneSelectionMenuItem;
    private JMenuItem benzensSelectionMenuItem;
    private JMenuItem waterSelectionMenuItem;
    private JMenuItem ligandSelectionMenuItem;
    private JMenuItem donorsSelectionMenuItem;
    private JMenuItem acceptorsSelectionMenuItem;
    private JMenuItem propertiesMenuItem;
    private JMenuItem remarksMenuItem;
    private JMenuItem renameMenuItem;
    private JMenuItem removeStructureMenuItem;
    /**
     * Visualization popup menu.
     */

//    private JCheckBoxMenuItem channelDotsViewItem;
//    private JCheckBoxMenuItem channelCenterlineViewItem;
//    private JCheckBoxMenuItem channelPointsViewItem;
//    private JCheckBoxMenuItem channelSpheresViewItem;
//    //private JCheckBoxMenuItem channelSubdivisionViewItem;
//    private JCheckBoxMenuItem channelReducedSurfaceViewItem;
//    private JCheckBoxMenuItem channelSurfaceViewItem;
//    private JCheckBoxMenuItem channelClustersViewItem;
    //private JCheckBoxMenuItem cavitiesViewItem;
    /**
     * Hydrogens sub-menu items.
     */
    private JMenuItem hydrogenComputationMenuItem;
    private JMenuItem titrableResiduesProtonationMenuItem;
    private JMenuItem removeHydrogensMenuItem;
    private JMenuItem removeWaterResiduesMenuItem;
    /**
     * Tunnels sub-menu items.
     */
    private JMenuItem computeTunnelsMenuItem;
    private JMenuItem importTunnelsMenuItem;
    private JMenuItem importCaver3OutputMenuItem;
    private JMenuItem removeTunnelsMenuItem;
    private JMenuItem removeLigandsMenuItem;
    /**
     * Export sub-menu items.
     */
    private JMenuItem exportPDBMenuItem;
    private JMenuItem exportFASTAMenuItem;
    private JMenuItem exportSTLMenuItem;
    private JMenuItem exportPLYMenuItem;
    private JMenuItem exportOBJMenuItem;
    private JMenuItem exportTrajectoryToPDBMenuItem;
    private JMenuItem exportPositionsMenuItem;
    /**
     * Show sub-menu items.
     */
    private JMenu showSubmenu;
    private JCheckBoxMenuItem showAminoAcidsItem;
    private JCheckBoxMenuItem showHydrogensItem;
    private JCheckBoxMenuItem showWatersItem;
    private JCheckBoxMenuItem showLigandsItem;
    /**
     * Tools sub-menu items.
     */
    private JMenu toolsSubMenu;
    private JMenuItem refresResidueSequenceNumbers;
    /**
     * Icons paths.
     */

//    static final String CHANNEL_DOTS_ICON_PATH = "/resources/tunnel_points.png";
//    static final String CHANNEL_CENTERLINE_ICON_PATH = "/resources/channel_centerline.png";
//    static final String CHANNEL_POINTS_ICON_PATH = "/resources/channel_points.png";
//    static final String CHANNEL_SPHERES_ICON_PATH = "/resources/channel_spheres.png";
    static final String COMPUTE_TUNNELS_ICON_PATH = "/resources/tunnel_computation.png";
//    static final String CHANNEL_REDUCED_SURFACE_ICON_PATH = "/resources/channel_reduced_surface.png";
//    static final String CHANNEL_SURFACE_ICON_PATH = "/resources/channel_surface.png";
//    static final String CHANNEL_CLUSTERS_ICON_PATH = "/resources/tunnel_clusters.png";
//    static final String CAVITIES_ICON_PATH = "/resources/cavity_surface.png";
    static final String ALIGNMENT_ICON_PATH = "/resources/alignment.png";
    static final String MEASUREMENT_ICON_PATH = "/resources/measurement.png";
    static final String PROPERTIES_ICON_PATH = "/resources/properties.png";
    static final String REMARKS_ICON_PATH = "/resources/remarks.png";
    static final String RENAME_ICON_PATH = "/resources/rename.png";
    static final String ZOOM_ICON_PATH = "/resources/zoom.png";

    /**
     * Creates new {@link StructurePanel}. The panel represents a structure in the structure overview window. See
     * {@link StructureTopComponent}.
     *
     * @param parent
     * @param structure
     */
    public StructurePanel(StructureTopComponent parent, Structure structure) {

        // Initializes controllers.
        structureController = Lookup.getDefault().lookup(StructureController.class);
        selectionController = Lookup.getDefault().lookup(SelectionController.class);
        
        filterManager = Lookup.getDefault().lookup(StructureFilterManager.class);
        configuration = Lookup.getDefault().lookup(Configuration.class);

        // Sets the controlled structure and refreshes the title and tool tip.
        this.structure = structure;
        refreshTitleAndToolTip();
        structureTopComponent = parent;

        // Adds listeners.
        structureController.addStructureListener(this);

        // Locking
        lockSwitch = registerSwitchAction(this::lockedSwitchMousePressed,
                "", "Unlock for zoom and rotation.", new ImageIcon(this.getClass().getResource("/resources/locked.png")),
                "", "Lock for zoom and rotation.", new ImageIcon(this.getClass().getResource("/resources/unlocked.png")));
        lockSwitch.updateState(false);

        // Symmetry
        boolean hasSymmetry = structure.getSymmetryCount() > 1;
        symmetrySwitch = registerSwitchAction(this::symmetrySwitchMousePressed,
                "", "Disable Symmetry.", new ImageIcon(this.getClass().getResource("/resources/symmetry_on.png")),
                "", hasSymmetry ? "Enable Symmetry" : "Structure has no symmetry.", new ImageIcon(this.getClass().getResource("/resources/symmetry_off.png"))
        );
        symmetrySwitch.updateState(hasSymmetry);
        symmetrySwitch.setEnabled(hasSymmetry);

        // Colors
        registerButtonAction(this::colorsButtonMousePressed, "", "Configure Colors", new ImageIcon(getClass().getResource("/resources/colors.png")));

        // Visualizations
        MenuAction visualizationMenu = registerMenuAction("", "Visualization", new ImageIcon(getClass().getResource("/resources/visualization.png")));
        addStructureVisualizatonMenuItem(visualizationMenu, "Points", "/resources/structure_points.png",
                StructureRenderingType.STRUCTURE_POINTS);
        addStructureVisualizatonMenuItem(visualizationMenu, "Dots", "/resources/structure_dots.png",
                StructureRenderingType.STRUCTURE_DOTS);
        addStructureVisualizatonMenuItem(visualizationMenu, "Wireframe", "/resources/structure_lines.png",
                StructureRenderingType.STRUCTURE_LINES,
                StructureRenderingType.STRUCTURE_POINTS_NOBONDS);
        addStructureVisualizatonMenuItem(visualizationMenu, "Alpha Trace", "/resources/structure_atrace.png",
                StructureRenderingType.STRUCTURE_ATRACE);
        addStructureVisualizatonMenuItem(visualizationMenu, "Sticks", "/resources/structure_sticks.png",
                StructureRenderingType.STRUCTURE_STICKS_AO);
        addStructureVisualizatonMenuItem(visualizationMenu, "Balls & Sticks", "/resources/structure_bsticks.png",
                StructureRenderingType.STRUCTURE_BSTICKS_AO,
                StructureRenderingType.STRUCTURE_BSTICKS_PATCH);
        addStructureVisualizatonMenuItem(visualizationMenu, "Van der Waals Radii", "/resources/structure_vdw.png",
                StructureRenderingType.STRUCTURE_VDW_AO,
                StructureRenderingType.STRUCTURE_VDW_PATCH);
        addStructureVisualizatonMenuItem(visualizationMenu, "Cartoon", "/resources/structure_ss.png",
                StructureRenderingType.STRUCTURE_CARTOON);
        addStructureVisualizatonMenuItem(visualizationMenu, "Surface", "/resources/structure_surface.png",
                StructureRenderingType.STRUCTURE_SURFACE);

        // Zoom
        registerButtonAction(this::zoomButtonMousePressed, "", "Zoom", new ImageIcon(getClass().getResource("/resources/zoom.png")));

        // NOT CLEANED-------------------
        initComponents();

        // right-click popup menu
        popupMenu = new JPopupMenu();
        aminoAcidsSelectionMenuItem = new JMenuItem("Amino Acids");
        backboneSelectionMenuItem = new JMenuItem("Backbone");
        benzensSelectionMenuItem = new JMenuItem("Benzens");
        waterSelectionMenuItem = new JMenuItem("Waters");
        ligandSelectionMenuItem = new JMenuItem("Ligands");
        donorsSelectionMenuItem = new JMenuItem("Donors");
        acceptorsSelectionMenuItem = new JMenuItem("Acceptors");
        alignmentMenuItem = new JMenuItem("Align With...", new ImageIcon(this.getClass().getResource(ALIGNMENT_ICON_PATH)));
        measurementMenuItem = new JMenuItem("Measure...", new ImageIcon(this.getClass().getResource(MEASUREMENT_ICON_PATH)));
        propertiesMenuItem = new JMenuItem("Properties...", new ImageIcon(this.getClass().getResource(PROPERTIES_ICON_PATH)));
        remarksMenuItem = new JMenuItem("View Remarks...", new ImageIcon(this.getClass().getResource(REMARKS_ICON_PATH)));
        renameMenuItem = new JMenuItem("Rename...", new ImageIcon(this.getClass().getResource(RENAME_ICON_PATH)));
        // remove submenu
        selectionSubmenu = new JMenu("Select");
        removeSubmenu = new JMenu("Remove");
        removeStructureMenuItem = new JMenuItem("Structure");
        removeHydrogensMenuItem = new JMenuItem("Hydrogens");
        removeWaterResiduesMenuItem = new JMenuItem("Waters");
        removeTunnelsMenuItem = new JMenuItem("All Tunnels");
        removeLigandsMenuItem = new JMenuItem("Ligands...");
        labelsMenuItem = new JCheckBoxMenuItem("Show Labels");
        gizmoMenuItem = new JCheckBoxMenuItem("Show Gizmo");
        zoomMenuItem = new JMenuItem("Zoom to Structure", new ImageIcon(this.getClass().getResource(ZOOM_ICON_PATH)));
        // hydrogen computation submenu
        hydrogensSubmenu = new JMenu("Hydrogen Computation");
        hydrogenComputationMenuItem = new JMenuItem("Compute Hydrogens");
        titrableResiduesProtonationMenuItem = new JMenuItem("Configure Protonation of Titratable Residues...");
        // tunnels computation submenu
        tunnelsSubmenu = new JMenu("Tunnel Computation");
        computeTunnelsMenuItem = new JMenuItem("Compute Tunnels...", new ImageIcon(this.getClass().getResource(COMPUTE_TUNNELS_ICON_PATH)));
        importTunnelsMenuItem = new JMenuItem("Import Tunnels...");
        importCaver3OutputMenuItem = new JMenuItem("Import Caver 3 Outputs...");
        // export submenu
        exportSubmenu = new JMenu("Export");
        exportPDBMenuItem = new JMenuItem("Export to PDB...");
        exportFASTAMenuItem = new JMenuItem("Export to FASTA...");
        exportSTLMenuItem = new JMenuItem("Export to STL...");
        exportOBJMenuItem = new JMenuItem("Export to OBJ...");
        exportPLYMenuItem = new JMenuItem("Export to PLY...");
        exportTrajectoryToPDBMenuItem = new JMenuItem("Export Trajectory to PDB...");
        exportPositionsMenuItem = new JMenuItem("Export atom positions...");
        // show submenu
        showSubmenu = new JMenu("Show");
        showAminoAcidsItem = new JCheckBoxMenuItem("Amino Acids", true);
        showHydrogensItem = new JCheckBoxMenuItem("Hydrogens", true);
        showWatersItem = new JCheckBoxMenuItem("Waters", true);
        showLigandsItem = new JCheckBoxMenuItem("Ligands", true);
        // tool submenu
        toolsSubMenu = new JMenu("Tools");
        refresResidueSequenceNumbers = new JMenuItem("Refresh Residue Sequence Numbers");
        // visualization popup menu

//        channelDotsViewItem = new JCheckBoxMenuItem("Tunnel Points", new ImageIcon(this.getClass().getResource(CHANNEL_DOTS_ICON_PATH)));
//        channelCenterlineViewItem = new JCheckBoxMenuItem("Tunnel Centerline", new ImageIcon(this.getClass().getResource(CHANNEL_CENTERLINE_ICON_PATH)));
//        channelPointsViewItem = new JCheckBoxMenuItem("Tunnel Dots", new ImageIcon(this.getClass().getResource(CHANNEL_POINTS_ICON_PATH)));
//        channelSpheresViewItem = new JCheckBoxMenuItem("Tunnel Spheres", new ImageIcon(this.getClass().getResource(CHANNEL_SPHERES_ICON_PATH)));
//        //channelSubdivisionViewItem = new JCheckBoxMenuItem("Tunnel Surface", new ImageIcon(this.getClass().getResource(COMPUTE_TUNNELS_ICON_PATH)));
//        channelReducedSurfaceViewItem = new JCheckBoxMenuItem("Tunnel Reduced Surface", new ImageIcon(this.getClass().getResource(CHANNEL_REDUCED_SURFACE_ICON_PATH)));
//        channelSurfaceViewItem = new JCheckBoxMenuItem("Tunnel Detailed Surface", new ImageIcon(this.getClass().getResource(CHANNEL_SURFACE_ICON_PATH)));
//        channelClustersViewItem = new JCheckBoxMenuItem("Tunnel Clusters (all snapshots in one)", new ImageIcon(this.getClass().getResource(CHANNEL_CLUSTERS_ICON_PATH)));
//        //cavitiesViewItem = new JCheckBoxMenuItem("Cavities", new ImageIcon(this.getClass().getResource(CAVITIES_ICON_PATH)));
        //channelRenderingEnabled(false);
//        activeStructureViewMenuItems.put(StructureRenderingType.STRUCTURE_POINTS, structurePointsViewItem);
//
//        activeStructureViewMenuItems.put(StructureRenderingType.STRUCTURE_DOTS, structureDotsViewItem);
//
//        activeStructureViewMenuItems.put(StructureRenderingType.STRUCTURE_LINES, structureLinesViewItem);
//
//        activeStructureViewMenuItems.put(StructureRenderingType.STRUCTURE_ATRACE, structureAtraceViewItem);
//
//        activeStructureViewMenuItems.put(StructureRenderingType.STRUCTURE_STICKS_AO, structureSticksViewItem);
//
//        activeStructureViewMenuItems.put(StructureRenderingType.STRUCTURE_BSTICKS_AO, structureBsticksViewItem);
//
//        activeStructureViewMenuItems.put(StructureRenderingType.STRUCTURE_VDW_AO, structureVDWViewItem);
//
//        activeStructureViewMenuItems.put(StructureRenderingType.STRUCTURE_CARTOON, structureCartoonViewItem);
//
//        activeStructureViewMenuItems.put(StructureRenderingType.STRUCTURE_SURFACE, structureSurfaceViewItem);
        // activeStructureViewMenuItems.put(StructureRenderingType.STRUCTURE_CAVITIES, cavitiesViewItem);
        activeStructureViewMenuItems.put(StructureRenderingType.STRUCTURE_LABELS, labelsMenuItem);

        activeStructureViewMenuItems.put(StructureRenderingType.STRUCTURE_GIZMO, gizmoMenuItem);
//        activeChannelViewMenuItems.put(TunnelRenderingType.CHANNEL_DOTS, channelDotsViewItem);
//        activeChannelViewMenuItems.put(TunnelRenderingType.CHANNEL_CENTERLINE, channelCenterlineViewItem);
//        activeChannelViewMenuItems.put(TunnelRenderingType.CHANNEL_POINTS, channelPointsViewItem);
//        activeChannelViewMenuItems.put(TunnelRenderingType.CHANNEL_SPHERES, channelSpheresViewItem);
//        //activeChannelViewMenuItems.put(ChannelRenderingType.TUNNEL_SUBDIVISION_SURFACE, channelSubdivisionViewItem);
//        activeChannelViewMenuItems.put(TunnelRenderingType.CHANNEL_REDUCED_SURFACE, channelReducedSurfaceViewItem);
//        activeChannelViewMenuItems.put(TunnelRenderingType.TUNNEL_DETAILED_SURFACE, channelSurfaceViewItem);
//        activeChannelViewMenuItems.put(TunnelRenderingType.TUNNEL_CLUSTER_CENTERLINE, channelClustersViewItem);

//        structurePointsViewItem.addActionListener(
//                new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e
//            ) {
//                changeStructureRenderingType(structure, StructureRenderingType.STRUCTURE_POINTS, structurePointsViewItem.isSelected());
////                if (structurePointsViewItem.isSelected()) {
////                    renderManager.activateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_POINTS);
////                } else {
////                    renderManager.deactivateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_POINTS);
////                }
//            }
//        }
//        );
//
//        structureDotsViewItem.addActionListener(
//                new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e
//            ) {
//                changeStructureRenderingType(structure, StructureRenderingType.STRUCTURE_DOTS, structureDotsViewItem.isSelected());
////                if (structureDotsViewItem.isSelected()) {
////                    renderManager.activateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_DOTS);
////                } else {
////                    renderManager.deactivateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_DOTS);
////                }
//            }
//        }
//        );
//
//        structureLinesViewItem.addActionListener(
//                new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e
//            ) {
//                changeStructureRenderingType(structure, StructureRenderingType.STRUCTURE_LINES, structureLinesViewItem.isSelected());
//                changeStructureRenderingType(structure, StructureRenderingType.STRUCTURE_POINTS_NOBONDS, structureLinesViewItem.isSelected());
////                if (structureLinesViewItem.isSelected()) {
////                    renderManager.activateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_LINES);
////                    renderManager.activateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_POINTS_NOBONDS);
////                } else {
////                    renderManager.deactivateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_LINES);
////                    renderManager.deactivateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_POINTS_NOBONDS);
////                }
//            }
//        }
//        );
//
//        structureAtraceViewItem.addActionListener(
//                new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e
//            ) {
//                changeStructureRenderingType(structure, StructureRenderingType.STRUCTURE_ATRACE, structureAtraceViewItem.isSelected());
////                if (structureAtraceViewItem.isSelected()) {
////                    renderManager.activateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_ATRACE);
////                } else {
////                    renderManager.deactivateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_ATRACE);
////                }
//            }
//        }
//        );
//
//        structureSticksViewItem.addActionListener(
//                new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e
//            ) {
//                changeStructureRenderingType(structure, StructureRenderingType.STRUCTURE_STICKS_AO, structureSticksViewItem.isSelected());
////                if (structureSticksViewItem.isSelected()) {
////                    renderManager.activateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_STICKS_AO);
////                } else {
////                    renderManager.deactivateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_STICKS_AO);
////                }
//            }
//        }
//        );
//
//        structureBsticksViewItem.addActionListener(
//                new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e
//            ) {
//                changeStructureRenderingType(structure, StructureRenderingType.STRUCTURE_BSTICKS_AO, structureBsticksViewItem.isSelected());
//                changeStructureRenderingType(structure, StructureRenderingType.STRUCTURE_BSTICKS_PATCH, structureBsticksViewItem.isSelected());
////                if (structureBsticksViewItem.isSelected()) {
////                    renderManager.activateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_BSTICKS_AO);
////                    renderManager.activateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_BSTICKS_PATCH);
////                } else {
////                    renderManager.deactivateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_BSTICKS_AO);
////                    renderManager.deactivateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_BSTICKS_PATCH);
////                }
//            }
//        }
//        );
//
//        structureVDWViewItem.addActionListener(
//                new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e
//            ) {
//                changeStructureRenderingType(structure, StructureRenderingType.STRUCTURE_VDW_AO, structureVDWViewItem.isSelected());
//                changeStructureRenderingType(structure, StructureRenderingType.STRUCTURE_VDW_PATCH, structureVDWViewItem.isSelected());
////                if (structureVDWViewItem.isSelected()) {
////                    renderManager.activateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_VDW_AO);
////                    renderManager.activateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_VDW_PATCH);
////                } else {
////                    renderManager.deactivateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_VDW_AO);
////                    renderManager.deactivateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_VDW_PATCH);
////                }
//            }
//        }
//        );
//
//        structureCartoonViewItem.addActionListener(
//                new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e
//            ) {
//                changeStructureRenderingType(structure, StructureRenderingType.STRUCTURE_CARTOON, structureCartoonViewItem.isSelected());
////                if (structureSSViewItem.isSelected()) {
////                    renderManager.activateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_CARTOON);
////                } else {
////                    renderManager.deactivateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_CARTOON);
////                }
//            }
//        }
//        );
//
//        structureSurfaceViewItem.addActionListener(
//                new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e
//            ) {
//                changeStructureRenderingType(structure, StructureRenderingType.STRUCTURE_SURFACE, structureSurfaceViewItem.isSelected());
////                if (structureSurfaceViewItem.isSelected()) {
////                    renderManager.activateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_SURFACE);
////                } else {
////                    renderManager.deactivateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_SURFACE);
////                }
//            }
//        }
//        );
//        cavitiesViewItem.addActionListener(new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e) {
        //changeStructureRenderingType(structure, StructureRenderingType.STRUCTURE_CAVITIES, cavitiesViewItem.isSelected());
////                if (cavitiesViewItem.isSelected()) {
////                    renderManager.activateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_CAVITIES);
////                } else {
////                    renderManager.deactivateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_CAVITIES);
////                }
//            }
//        });
        labelsMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e
            ) {
                changeStructureRenderingType(structure, StructureRenderingType.STRUCTURE_LABELS, labelsMenuItem.isSelected());
//                if (labelsMenuItem.isSelected()) {
//                    renderManager.activateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_LABELS);
//                } else {
//                    renderManager.deactivateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_LABELS);
//                }
            }
        }
        );

        gizmoMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e
            ) {
                changeStructureRenderingType(structure, StructureRenderingType.STRUCTURE_GIZMO, gizmoMenuItem.isSelected());
//                if (gizmoMenuItem.isSelected()) {
//                    renderManager.activateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_GIZMO);
//                } else {
//                    renderManager.deactivateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_GIZMO);
//                }
            }
        }
        );

//        channelDotsViewItem.addActionListener(new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e) {
//                if (channelDotsViewItem.isSelected()) {
//                    renderManager.activateTunnelRenderingType(structure, TunnelRenderingType.CHANNEL_DOTS);
//                } else {
//                    renderManager.deactivateTunnelRenderingType(structure, TunnelRenderingType.CHANNEL_DOTS);
//                }
//            }
//        });
//
//        channelCenterlineViewItem.addActionListener(new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e) {
//                if (channelCenterlineViewItem.isSelected()) {
//                    renderManager.activateTunnelRenderingType(structure, TunnelRenderingType.CHANNEL_CENTERLINE);
//                } else {
//                    renderManager.deactivateTunnelRenderingType(structure, TunnelRenderingType.CHANNEL_CENTERLINE);
//                }
//            }
//        });
//
//        channelPointsViewItem.addActionListener(new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e) {
//                if (channelPointsViewItem.isSelected()) {
//                    renderManager.activateTunnelRenderingType(structure, TunnelRenderingType.CHANNEL_POINTS);
//                } else {
//                    renderManager.deactivateTunnelRenderingType(structure, TunnelRenderingType.CHANNEL_POINTS);
//                }
//            }
//        });
//
//        channelSpheresViewItem.addActionListener(new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e) {
//                if (channelSpheresViewItem.isSelected()) {
//                    renderManager.activateTunnelRenderingType(structure, TunnelRenderingType.CHANNEL_SPHERES);
//                } else {
//                    renderManager.deactivateTunnelRenderingType(structure, TunnelRenderingType.CHANNEL_SPHERES);
//                }
//            }
//        });
//        channelSubdivisionViewItem.addActionListener(new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e) {
//                if (channelSubdivisionViewItem.isSelected()) {
//                    renderManager.activateTunnelRenderingType(structure, ChannelRenderingType.TUNNEL_SUBDIVISION_SURFACE);
//                } else {
//                    renderManager.deactivateTunnelRenderingType(structure, ChannelRenderingType.TUNNEL_SUBDIVISION_SURFACE);
//                }
//            }
//        });
//        channelReducedSurfaceViewItem.addActionListener(new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e) {
//                if (channelReducedSurfaceViewItem.isSelected()) {
//                    renderManager.activateTunnelRenderingType(structure, TunnelRenderingType.CHANNEL_REDUCED_SURFACE);
//                } else {
//                    renderManager.deactivateTunnelRenderingType(structure, TunnelRenderingType.CHANNEL_REDUCED_SURFACE);
//                }
//            }
//        });
//
//        channelSurfaceViewItem.addActionListener(new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e) {
//                if (channelSurfaceViewItem.isSelected()) {
//                    renderManager.activateTunnelRenderingType(structure, TunnelRenderingType.TUNNEL_DETAILED_SURFACE);
//                } else {
//                    renderManager.deactivateTunnelRenderingType(structure, TunnelRenderingType.TUNNEL_DETAILED_SURFACE);
//                }
//            }
//        });
//
//        channelClustersViewItem.addActionListener(new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e) {
//                if (channelClustersViewItem.isSelected()) {
//                    renderManager.activateTunnelRenderingType(structure, TunnelRenderingType.TUNNEL_CLUSTER_CENTERLINE);
//                } else {
//                    renderManager.deactivateTunnelRenderingType(structure, TunnelRenderingType.TUNNEL_CLUSTER_CENTERLINE);
//                }
//            }
//        });
        zoomMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e
            ) {
                CenteringUtils.center(structure);
            }
        }
        );

        computeTunnelsMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent evt
            ) {
                TopComponent tc = WindowManager.getDefault().findTopComponent("TunnelTopComponent");
                if (!tc.isOpened()) {
                    tc.open();
                }
                //((TunnelTopComponent) tc).setStructure(structure);
                tc.requestActive();
            }
        }
        );

        importTunnelsMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent evt
            ) {
                try {
                    importTunnelsActionPerformed(evt);
                } catch (Exception ex) {
                    Exceptions.printStackTrace(ex);
                }
            }
        }
        );

        importCaver3OutputMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent evt
            ) {
                try {
                    importCaver3OutputActionPerformed(evt);
                } catch (Exception ex) {
                    Exceptions.printStackTrace(ex);
                }
            }
        }
        );

        removeLigandsMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e
            ) {
                Set<Structure> structures;
                if (structureController.getActiveStructures().contains(structure)) {
                    structures = structureController.getActiveStructures();
                } else {
                    structures = Collections.singleton(structure);
                }

                RemoveLigandsDialog dialog = new RemoveLigandsDialog(WindowManager.getDefault().getMainWindow(), true, structures);
                dialog.setVisible(true);
                if (dialog.getReturnStatus() == 1) {
                    for (Structure structure : structures) {
                        Functions.removeLigands(structure, dialog.getIncludedResidueTypeItems(structure));
                    }
                }
            }
        }
        );

        alignmentMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent evt
            ) {
                TopComponent tc = WindowManager.getDefault().findTopComponent("AlignmentTopComponent");
                if (!tc.isOpened()) {
                    tc.open();
                }
                //((AlignmentTopComponent) tc).setStructure(structure);
                tc.requestActive();
            }
        }
        );

        measurementMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent evt
            ) {
                TopComponent tc = WindowManager.getDefault().findTopComponent("MeasurementTopComponent");
                if (!tc.isOpened()) {
                    tc.open();
                }
                //((MeasurementTopComponent) tc).setStructure(structure);
                tc.requestActive();
            }
        }
        );

        hydrogenComputationMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent evt
            ) {
                if (structureController.getActiveStructures().contains(structure)) {
                    Functions.computeHydrogens(structureController.getActiveStructures());
                } else {
                    Functions.computeHydrogens(Collections.singleton(structure));
                }
            }
        }
        );

        removeHydrogensMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e
            ) {
                if (structureController.getActiveStructures().contains(structure)) {
                    Functions.removeHydrogenAtoms(structureController.getActiveStructures());
                } else {
                    Functions.removeHydrogenAtoms(Collections.singleton(structure));
                }
            }
        }
        );

        removeWaterResiduesMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e
            ) {
                if (structureController.getActiveStructures().contains(structure)) {
                    Functions.removeWaterResidues(structureController.getActiveStructures());
                } else {
                    Functions.removeWaterResidues(Collections.singleton(structure));
                }
            }
        }
        );

        aminoAcidsSelectionMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e
            ) {
                if (structureController.getActiveStructures().contains(structure)) {
                    selectionController.selectAminoAcids(structureController.getActiveStructures());
                } else {
                    selectionController.selectAminoAcids(Collections.singleton(structure));
                }
            }
        }
        );

        backboneSelectionMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e
            ) {
                if (structureController.getActiveStructures().contains(structure)) {
                    selectionController.selectBackbone(structureController.getActiveStructures());
                } else {
                    selectionController.selectBackbone(Collections.singleton(structure));
                }
            }
        }
        );

        ligandSelectionMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e
            ) {
                if (structureController.getActiveStructures().contains(structure)) {
                    selectionController.selectLigands(structureController.getActiveStructures());
                } else {
                    selectionController.selectLigands(Collections.singleton(structure));
                }
            }
        }
        );
        donorsSelectionMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e
            ) {
                if (structureController.getActiveStructures().contains(structure)) {
                    selectionController.selectDonors(structureController.getActiveStructures());
                } else {
                    selectionController.selectDonors(Collections.singleton(structure));
                }
            }
        }
        );
        acceptorsSelectionMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e
            ) {
                if (structureController.getActiveStructures().contains(structure)) {
                    selectionController.selectAcceptors(structureController.getActiveStructures());
                } else {
                    selectionController.selectAcceptors(Collections.singleton(structure));
                }
            }
        }
        );

        benzensSelectionMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e
            ) {
                if (structureController.getActiveStructures().contains(structure)) {
                    selectionController.selectBenzens(structureController.getActiveStructures());
                } else {
                    selectionController.selectBenzens(Collections.singleton(structure));
                }
            }
        }
        );

        waterSelectionMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e
            ) {
                if (structureController.getActiveStructures().contains(structure)) {
                    selectionController.selectWaters(structureController.getActiveStructures());
                } else {
                    selectionController.selectWaters(Collections.singleton(structure));
                }
            }
        }
        );

        titrableResiduesProtonationMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent evt
            ) {
                TitratableResiduesConfigurationDialog dialog = new TitratableResiduesConfigurationDialog(structure);
                dialog.setVisible(true);
                if (dialog.getReturnStatus() == TitratableResiduesConfigurationDialog.RET_OK) {
                    // je třeba vyvolat structurechanged event
//                    if (structureController.getActiveStructures().contains(structure)) {
                    // xjurc: protonation change is not supported for multiple structures
//                        Functions.computeHydrogens(structureController.getActiveStructures()/*, dialog*/);
//                    } else {
                    Functions.computeHydrogens(structure, dialog);
//                    }
                }
            }
        }
        );

        exportPDBMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e
            ) {

                SettingsController settingsController = Lookup.getDefault().lookup(SettingsController.class
                );
                final JFileChooser chooser;
                chooser = new JFileChooser((settingsController.getPathToPdbExport() == null) ? (String) configuration.getParameter(Configuration.PARAM_CAVER_HOME_DIR) : settingsController.getPathToPdbExport());
                FileFilter filter = new PDBStructureFileFilter().asChooserFilter();

                chooser.setFileFilter(filter);
                chooser.setMultiSelectionEnabled(false);
                chooser.setDialogTitle("Export Structure to PDB File...");

                if (structureController.getActiveStructures().size() > 1
                        && structureController.getActiveStructures().contains(structure)) {
                    chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
                } else {
                    chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
                }

                //Selection of file, and exporting
                int returnVal = chooser.showDialog(null, "Export");
                if (returnVal == JFileChooser.CANCEL_OPTION) {
                    return;
                }

                File file;
                if (structureController.getActiveStructures().size() > 1
                        && structureController.getActiveStructures().contains(structure)) {
                    file = chooser.getSelectedFile();
                } else {
                    file = FileUtilities.ensureExtension(chooser.getSelectedFile(), ".pdb");
                }

                settingsController.setPathToPdbExport(chooser.getCurrentDirectory().getAbsolutePath());

                if (file.isFile()) {
                    if (FileUtilities.rewriteFileConfirm(file)) {
                        Functions.exportStructureToPDB(Collections.singleton(structure), file);
                    }
                } else {
                    Functions.exportStructureToPDB(new HashSet<>(structureController.getActiveStructures()), file);
                }
            }
        }
        );

        exportTrajectoryToPDBMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e
            ) {

                SettingsController settingsController = Lookup.getDefault().lookup(SettingsController.class
                );
                final JFileChooser chooser;
                chooser = new JFileChooser((settingsController.getPathToPdbExport() == null) ? (String) configuration.getParameter(Configuration.PARAM_CAVER_HOME_DIR) : settingsController.getPathToPdbExport());
                FileFilter filter = new PDBStructureFileFilter().asChooserFilter();

                chooser.setFileFilter(filter);
                chooser.setMultiSelectionEnabled(false);
                chooser.setDialogTitle("Export Structure Trajectory to PDB File...");

                chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);

                //Selection of file, and exporting
                int returnVal = chooser.showDialog(null, "Export");
                if (returnVal == JFileChooser.CANCEL_OPTION) {
                    return;
                }

                if (!chooser.getSelectedFile().exists()) {
                    Dialogs.directoryDoesntExist(chooser.getSelectedFile());
                } else {
                    settingsController.setPathToPdbExport(chooser.getCurrentDirectory().getAbsolutePath());

                    Functions.exportStructureTrajectoryToPDB(structureController.getActiveStructures(), chooser.getSelectedFile());
                }
            }
        }
        );

        exportFASTAMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e
            ) {
                try {
                    ExportManager.export(new FASTAStructureExporter(), StructurePanel.this.structure);
                } catch (StructureExportException ex) {
                    Exceptions.printStackTrace(ex);
                }
            }
        }
        );

        exportSTLMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e
            ) {
                STLStructureExporterDlg dlg = new STLStructureExporterDlg(null, true);
                dlg.setQualityParameterVisible(false);
                dlg.setVisible(true);

                if (dlg.getDialogResult() == 1) {
                    Functions.exportStructureSurfaceToSTL(StructurePanel.this.structure, dlg.getScale());
                }
            }
        }
        );

        exportOBJMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e
            ) {
                Functions.exportStructureSurfaceToOBJ(StructurePanel.this.structure);
            }
        }
        );

        exportPLYMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e
            ) {
                Functions.exportStructureSurfaceToPLY(StructurePanel.this.structure);
            }
        }
        );

        renameMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent evt
            ) {
                renameActionPerformed();
            }
        }
        );

        propertiesMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent evt
            ) {
                TopComponent tc = WindowManager.getDefault().findTopComponent("PropertiesTopComponent");
                if (!tc.isOpened()) {
                    tc.open();
                }
                //((PropertiesTopComponent) tc).setStructure(structure);
                tc.requestActive();
            }
        }
        );

        removeStructureMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent evt
            ) {
                closeButton_OLDActionPerformed(evt);
            }
        }
        );

        removeTunnelsMenuItem.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e
            ) {
                TunnelController tc = Lookup.getDefault().lookup(TunnelController.class
                );
                if (structureController.getActiveStructures().contains(structure)) {
                    tc.removeTunnelResults(structureController.getActiveStructures());
                } else {
                    tc.removeTunnelResults(new HashSet<>(Arrays.asList(getStructure())));
                }

                tunnelResultPanels.clear();
                revalidate();
                repaint();
            }
        }
        );

        showAminoAcidsItem.addActionListener(
                (ActionEvent e) -> {
                    filterManager.setFilterEnabled(structure, AtomFilter.AMINO_ACID, !showAminoAcidsItem.isSelected());
                }
        );

        showHydrogensItem.addActionListener(
                (ActionEvent e) -> {
                    filterManager.setFilterEnabled(structure, AtomFilter.HYDROGEN, !showHydrogensItem.isSelected());
                }
        );

        showWatersItem.addActionListener(
                (ActionEvent e) -> {
                    filterManager.setFilterEnabled(structure, AtomFilter.WATER, !showWatersItem.isSelected());
                }
        );

        showLigandsItem.addActionListener(
                (ActionEvent e) -> {
                    filterManager.setFilterEnabled(structure, AtomFilter.LIGAND, !showLigandsItem.isSelected());
                }
        );

        refresResidueSequenceNumbers.addActionListener(
                new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e
            ) {
                if (!structure.getRemovedResidues().isEmpty()) {
                    int reply = JOptionPane.showConfirmDialog(
                            null,
                            "The structure has some removed residues, these residues will be deleted permanently. Do you want to continue?",
                            "Warning",
                            JOptionPane.YES_NO_OPTION
                    );

                    if (reply == JOptionPane.YES_OPTION) {
                        structure.clearRemovedResidues();
                        structure.refreshResidueSequenceNumbers();
                    }
                } else {
                    structure.refreshResidueSequenceNumbers();
                }
            }
        }
        );

//        visualizationPopupMenu.add(structurePointsViewItem);
//
//        visualizationPopupMenu.add(structureDotsViewItem);
//
//        visualizationPopupMenu.add(structureLinesViewItem);
//
//        visualizationPopupMenu.add(structureAtraceViewItem);
//
//        visualizationPopupMenu.add(structureSticksViewItem);
//
//        visualizationPopupMenu.add(structureBsticksViewItem);
//
//        visualizationPopupMenu.add(structureVDWViewItem);
//
//        visualizationPopupMenu.add(structureCartoonViewItem);
//
//        visualizationPopupMenu.add(structureSurfaceViewItem);
//        visualizationPopupMenu.addSeparator();
//        visualizationPopupMenu.add(channelDotsViewItem);
//        visualizationPopupMenu.add(channelCenterlineViewItem);
//        visualizationPopupMenu.add(channelPointsViewItem);
//        visualizationPopupMenu.add(channelSpheresViewItem);
//        //visualizationPopupMenu.add(channelSubdivisionViewItem);
//        //visualizationPopupMenu.add(channelReducedSurfaceViewItem);
//        if (structure.isDynamic()) {
//            visualizationPopupMenu.add(channelClustersViewItem);
//        } else {
//            visualizationPopupMenu.add(channelSurfaceViewItem);
//        }
        //visualizationPopupMenu.addSeparator();
        //visualizationPopupMenu.add(cavitiesViewItem);
        //popupMenu.add(zoomMenuItem);
        popupMenu.add(showSubmenu);

        showSubmenu.add(showAminoAcidsItem);

        showSubmenu.add(showHydrogensItem);

        showSubmenu.add(showWatersItem);

        showSubmenu.add(showLigandsItem);

        popupMenu.add(labelsMenuItem);
        //popupMenu.add(gizmoMenuItem);

        popupMenu.addSeparator();

        tunnelsSubmenu.add(computeTunnelsMenuItem);

        tunnelsSubmenu.add(importTunnelsMenuItem);

        tunnelsSubmenu.add(importCaver3OutputMenuItem);

        popupMenu.add(tunnelsSubmenu);

        hydrogensSubmenu.add(hydrogenComputationMenuItem);

        hydrogensSubmenu.add(titrableResiduesProtonationMenuItem);

        popupMenu.add(hydrogensSubmenu);

        popupMenu.add(alignmentMenuItem);
        //popupMenu.add(measurementMenuItem);
        //popupMenu.addSeparator();
        //popupMenu.add(backboneSelectionMenuItem);
        //popupMenu.add(waterSelectionMenuItem);
        //popupMenu.add(ligandSelectionMenuItem);

        popupMenu.addSeparator();

        selectionSubmenu.add(aminoAcidsSelectionMenuItem);

        selectionSubmenu.add(backboneSelectionMenuItem);

        selectionSubmenu.add(waterSelectionMenuItem);
        //selectionSubmenu.add(benzensSelectionMenuItem);

        selectionSubmenu.add(ligandSelectionMenuItem);

        selectionSubmenu.add(donorsSelectionMenuItem);

        selectionSubmenu.add(acceptorsSelectionMenuItem);

        popupMenu.add(selectionSubmenu);
        //popupMenu.add(BioprodictMenuFactory.createMenu(this.structure.getStructure()));

        popupMenu.addSeparator();

        exportSubmenu.add(exportPDBMenuItem);

        exportSubmenu.add(exportTrajectoryToPDBMenuItem);

        exportSubmenu.add(exportFASTAMenuItem);

        exportSubmenu.add(exportOBJMenuItem);

        exportSubmenu.add(exportPLYMenuItem);

        exportSubmenu.add(exportSTLMenuItem);
        //exportSubmenu.add(exportPositionsMenuItem);

        popupMenu.add(exportSubmenu);

        popupMenu.add(propertiesMenuItem);
        //popupMenu.add(remarksMenuItem);

        popupMenu.add(renameMenuItem);

        popupMenu.addSeparator();

        popupMenu.add(removeSubmenu);

        removeSubmenu.add(removeStructureMenuItem);

        removeSubmenu.add(removeWaterResiduesMenuItem);

        removeSubmenu.add(removeHydrogensMenuItem);

        removeSubmenu.add(removeTunnelsMenuItem);

        removeSubmenu.add(removeLigandsMenuItem);
        // tools
        //popupMenu.add(toolsSubMenu);
        //toolsSubMenu.add(refresResidueSequenceNumbers);

        popupMenu.addPopupMenuListener(
                new PopupMenuListener() {
            @Override
            public void popupMenuWillBecomeVisible(PopupMenuEvent e
            ) {
                setPopUpMenu();
            }

            @Override
            public void popupMenuWillBecomeInvisible(PopupMenuEvent e
            ) {
            }

            @Override
            public void popupMenuCanceled(PopupMenuEvent e
            ) {
            }
        });

        init();

        if (tunnelController.hasTunnels(structure)) {
            for (TunnelResult result : tunnelController.getTunnelResults(structure)) {
                refreshTunnelSetPanels(result);
            }
        }
    }

    private void setPopUpMenu() {
        List<Structure> structures = new ArrayList<>(structureController.getActiveStructures());

        if (structures.isEmpty()) {
            structures.add(structure);
        }

        boolean multiple = structures.size() > 1;

        this.titrableResiduesProtonationMenuItem.setEnabled(!multiple);
        this.importCaver3OutputMenuItem.setEnabled(!multiple);
        this.importTunnelsMenuItem.setEnabled(!multiple);
        this.alignmentMenuItem.setEnabled(!multiple);
        this.propertiesMenuItem.setEnabled(!multiple);
        this.renameMenuItem.setEnabled(!multiple);
        this.computeTunnelsMenuItem.setEnabled(!multiple);

        this.exportTrajectoryToPDBMenuItem.setEnabled(!multiple && structures.get(0).isDynamic());
    }

    private void init() {
        renderManager.addStructureRenderingListener(this);
        //renderManager.addChannelRenderingEventListener(this);
    }

    private void changeStructureRenderingType(Structure structure, StructureRenderingType type, boolean selected) {
        if (structureController.getActiveStructures().contains(structure)) {
            for (Structure cs : structureController.getActiveStructures()) {
                if (selected) {
                    renderManager.activateStructureRenderingType(cs, type);
                } else {
                    renderManager.deactivateStructureRenderingType(cs, type);
                }
            }
        } else if (selected) {
            renderManager.activateStructureRenderingType(structure, type);
        } else {
            renderManager.deactivateStructureRenderingType(structure, type);
        }
    }

    public Structure getStructure() {
        return structure;
    }

    public void setCloseEnabled(boolean enabled) {
        closeButton_OLD.setEnabled(enabled);
        removeSubmenu.setEnabled(enabled);
    }

    /**
     * Refreshes {@link TunnelResultPanel}s that belong to s specified tunnel result.
     *
     * @param result the tunnel result whose panel will be refreshed
     */
    public void refreshTunnelSetPanels(@NonNull TunnelResult result) {
        if (tunnelResultPanels.get(result) != null) {
            removeTunnelResultPanel(result);
        }

        if (result.getTunnelCount() > 0) {
            TunnelResultPanel tunel = new TunnelResultPanel(structure, result, this);
            tunnelResultPanels.put(result, tunel);
            add(tunel);

            if (getParent() != null) {
                getParent().validate();
            }
        }
    }

    private void renameActionPerformed() {
        RenameDialog dialog = new RenameDialog(WindowManager.getDefault().getMainWindow(), true, "Rename Structure", "resources/rename.png", "New name:");
        dialog.setText(structure.getName());
        dialog.setVisible(true);
        //structure.setName(dialog.getText());
        while (true) {
            if (dialog.getReturnStatus() == 1) {
                if (structureController.renameStructure(structure, dialog.getText())) {
                    return;
                } else {
                    JOptionPane.showMessageDialog(null, "Structure with name " + dialog.getText() + " already exists! Choose a unique structure name!");
                    dialog.setVisible(true);
                }
            } else {
                return;
            }
        }
    }

    public Collection<TunnelResultPanel> getTunnelResultPanels() {
        return Collections.unmodifiableCollection(tunnelResultPanels.values());
    }

    public TunnelResultPanel getTunnelResultPanel(TunnelResult result) {
        return tunnelResultPanels.get(result);
    }

    public Collection<TunnelResult> getTunnelResults() {
        return Collections.unmodifiableCollection(this.tunnelResultPanels.keySet());
    }

    public void clearAllTunnelBorderHighlights() {
        for (StructurePanel panel : structureTopComponent.getStructurePanels()) {
            for (TunnelResultPanel trp : panel.getTunnelResultPanels()) {
                trp.clearBorderHighlights();
            }
        }
    }

//    private void channelRenderingEnabled(boolean enabled) {
//        channelDotsViewItem.setEnabled(enabled);
//        channelCenterlineViewItem.setEnabled(enabled);
//        channelPointsViewItem.setEnabled(enabled);
//        channelSpheresViewItem.setEnabled(enabled);
//        //channelSubdivisionViewItem.setEnabled(enabled);
//        channelReducedSurfaceViewItem.setEnabled(enabled);
//        channelSurfaceViewItem.setEnabled(enabled);
//        channelClustersViewItem.setEnabled(enabled);
//    }
    /**
     * Invoked when user tries to import tunnels from file(s).
     *
     * @param evt an event responsible for this invocation
     */
    private void importTunnelsActionPerformed(java.awt.event.ActionEvent evt) {
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class
        );

        String path;
        if (configuration.getParameter("IMPORT_TUNNEL_DIR") == null) {
            path = (String) configuration.getParameter("CAVER_HOME_DIR");
            configuration.introduceParameter("IMPORT_TUNNEL_DIR", path);
        } else {
            path = (String) configuration.getParameter("IMPORT_TUNNEL_DIR");
        }

        JFileChooser chooser = new JFileChooser(path);
        chooser.setMultiSelectionEnabled(true);

        FileNameExtensionFilter pdbFilter = new FileNameExtensionFilter("PDB - protein databank file (*.pdb)", "pdb");
        chooser.addChoosableFileFilter(pdbFilter);
        FileNameExtensionFilter pyMolFilter = new FileNameExtensionFilter("PyMol - PyMol scripts (*.py)", "py");
        chooser.addChoosableFileFilter(pyMolFilter);
        FileNameExtensionFilter txtFilter = new FileNameExtensionFilter("TXT - text files (*.txt)", "txt");
        chooser.addChoosableFileFilter(txtFilter);

        chooser.setFileFilter(pdbFilter);

        try {
            if (chooser.showDialog(null, "Import") == JFileChooser.APPROVE_OPTION) {
                Site site = new Site(structure, SiteSource.CUSTOM);
                TunnelResult result = new TunnelResult(tunnelController.generateTunnelResultId(), site, new HashSet<>());
                List<Tunnel> tunnels = TunnelImporter.importTunnels(chooser.getSelectedFiles(), structure);

                for (Tunnel tunnel : tunnels) {
                    result.addTunnel(tunnel);
                }
                tunnelController.addTunnelResult(structure, result, null);
            }
        } catch (NullPointerException exc) {
            Exceptions.printStackTrace(exc);
            JOptionPane.showMessageDialog(null, "Unexpected error: " + exc.toString(), "Error", JOptionPane.ERROR_MESSAGE);
        } catch (Exception exc) {
            JOptionPane.showMessageDialog(null, "Unexpected error: " + exc.toString(), "Error", JOptionPane.ERROR_MESSAGE);
        }

        configuration.setParameter("IMPORT_TUNNEL_DIR", chooser.getCurrentDirectory().getAbsolutePath());
    }

    private void importCaver3OutputActionPerformed(java.awt.event.ActionEvent evt) {
        Functions.importCaver3Results(structure);
    }

    public void removeTunnelPanel(TunnelResult result, Tunnel tunnel) {
        tunnelResultPanels.get(result).removeTunnel(tunnel);
    }

    public void removeTunnelResultPanel(TunnelResult result) {
        TunnelResultPanel tunnelSetPanel = tunnelResultPanels.get(result);
        //if (tunnelSetPanel != null) { // in case that the tunnelSetPannel was removed already
        remove(tunnelSetPanel);
        //}
        renderManager.removeTunnelRenderingListener(tunnelSetPanel);
        tunnelResultPanels.remove(result);
        revalidate();
        repaint();
    }

    @Override
    public void structureRenderingTypeActivated(StructureRenderingEvent e) {
        if (e.getStructure() == null) {
            if (structureController.isActive(structure)) {
                if (activeStructureViewMenuItems.containsKey(e.getRenderingType())) {
                    activeStructureViewMenuItems.get(e.getRenderingType()).setSelected(true);
                }
            }
        } else if (e.getStructure() == structure) {
            if (activeStructureViewMenuItems.containsKey(e.getRenderingType())) {
                activeStructureViewMenuItems.get(e.getRenderingType()).setSelected(true);
            }
        }
    }

    @Override
    public void structureRenderingTypeDeactivated(StructureRenderingEvent e) {
        if (e.getStructure() == null) {
            if (structureController.isActive(structure)) {
                if (activeStructureViewMenuItems.containsKey(e.getRenderingType())) {
                    activeStructureViewMenuItems.get(e.getRenderingType()).setSelected(false);
                }
            }
        } else if (e.getStructure() == structure) {
            if (activeStructureViewMenuItems.containsKey(e.getRenderingType())) {
                activeStructureViewMenuItems.get(e.getRenderingType()).setSelected(false);
            }
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void structureRenderingTypesChanged() {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void structureRenderingStarted() {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void structureRenderingFinished() {
    }

    @Override
    public void structureVisibilityChanged(StructureRenderingEvent e) {
        if (e.getStructure() == structure) {
            visibleSwitch.updateState(renderManager.getRenderableStructure(e.getStructure()).isVisible());
        }
    }

    @Override
    public void structureStateChanged(StructureRenderingEvent e) {
        if (e.getStructure() == structure) {
            lockSwitch.updateState(renderManager.getRenderableStructure(structure).isLocked());
        }
    }

//    @Override
//    public void channelRenderingTypeActivated(TunnelRenderingEvent e) {
//        if (e.getRelation() instanceof Structure) {
//            if (((Structure) e.getRelation()) == structure) {
//                //if (activeChannelViewMenuItems.containsKey(e.getRenderingType())) {
//                activeChannelViewMenuItems.get(e.getRenderingType()).setSelected(true);
//                //}
//            }
//        }
//    }
//
//    @Override
//    public void channelRenderingTypeDeactivated(TunnelRenderingEvent e) {
//        if (e.getRelation() instanceof Structure) {
//            if (((Structure) e.getRelation()) == structure) {
//                //if (activeChannelViewMenuItems.containsKey(e.getRenderingType())) {
//                activeChannelViewMenuItems.get(e.getRenderingType()).setSelected(false);
//                //}
//            }
//        }
//    }
//    @Override
//    public void channelRenderingTypesChanged() {
//        // no reaction
//    }
//
//    @Override
//    public void channelRenderingStarted() {
//        if (structure.hasTunnels()) {
//            channelRenderingEnabled(true);
//        }
//    }
//
//    @Override
//    public void channelRenderingFinished() {
//        if (!structure.hasTunnels()) {
//            channelRenderingEnabled(false);
//        }
//    }
    /**
     * This method is called from within the constructor to initialize the form. WARNING: Do NOT modify this code. The
     * content of this method is always regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {
        java.awt.GridBagConstraints gridBagConstraints;

        wrapperPanel_OLD = new javax.swing.JPanel();
        structurePanel = new javax.swing.JPanel();
        nameLabel = new javax.swing.JLabel();
        zoomButton_OLD = new javax.swing.JLabel();
        visualizationButton_OLD = new javax.swing.JLabel();
        colorsButton_OLD = new javax.swing.JLabel();
        symmetrySwitch_OLD = new javax.swing.JLabel();
        lockedSwitch_OLD = new javax.swing.JLabel();
        visibleSwitch_OLD = new javax.swing.JLabel();
        closeButton_OLD = new javax.swing.JButton();

        setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 2, 0));
        setLayout(new javax.swing.BoxLayout(this, javax.swing.BoxLayout.Y_AXIS));

        wrapperPanel_OLD.setBorder(javax.swing.BorderFactory.createLineBorder(Color.CAVER_LIGHT_BLUE));
        wrapperPanel_OLD.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                wrapperPanel_OLDMousePressed(evt);
            }
        });

        structurePanel.setBackground(Color.LIGHT_BLUE_BACKGROUND);
        structurePanel.setBorder(javax.swing.BorderFactory.createEmptyBorder(3, 3, 3, 3));
        structurePanel.setLayout(new java.awt.GridBagLayout());

        nameLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        nameLabel.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/structure_file.png"))); // NOI18N
        nameLabel.setText(org.openide.util.NbBundle.getMessage(StructurePanel.class, "StructurePanel.nameLabel.text")); // NOI18N
        nameLabel.setMinimumSize(new java.awt.Dimension(150, 16));
        nameLabel.setPreferredSize(new java.awt.Dimension(150, 16));
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.weightx = 1.0;
        structurePanel.add(nameLabel, gridBagConstraints);

        zoomButton_OLD.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/zoom.png"))); // NOI18N
        zoomButton_OLD.setText(org.openide.util.NbBundle.getMessage(StructurePanel.class, "StructurePanel.zoomButton_OLD.text")); // NOI18N
        zoomButton_OLD.setToolTipText(org.openide.util.NbBundle.getMessage(StructurePanel.class, "StructurePanel.zoomButton_OLD.toolTipText")); // NOI18N
        zoomButton_OLD.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                zoomButton_OLDMousePressed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 18, 0, 0);
        structurePanel.add(zoomButton_OLD, gridBagConstraints);

        visualizationButton_OLD.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/visualization.png"))); // NOI18N
        visualizationButton_OLD.setText(org.openide.util.NbBundle.getMessage(StructurePanel.class, "StructurePanel.visualizationButton_OLD.text")); // NOI18N
        visualizationButton_OLD.setToolTipText(org.openide.util.NbBundle.getMessage(StructurePanel.class, "StructurePanel.visualizationButton_OLD.toolTipText")); // NOI18N
        visualizationButton_OLD.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                visualizationButton_OLDMousePressed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 2;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 3, 0, 0);
        structurePanel.add(visualizationButton_OLD, gridBagConstraints);

        colorsButton_OLD.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/colors.png"))); // NOI18N
        colorsButton_OLD.setText(org.openide.util.NbBundle.getMessage(StructurePanel.class, "StructurePanel.colorsButton_OLD.text")); // NOI18N
        colorsButton_OLD.setToolTipText(org.openide.util.NbBundle.getMessage(StructurePanel.class, "StructurePanel.colorsButton_OLD.toolTipText")); // NOI18N
        colorsButton_OLD.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                colorsButton_OLDMousePressed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 3;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 3, 0, 0);
        structurePanel.add(colorsButton_OLD, gridBagConstraints);

        symmetrySwitch_OLD.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/symmetry_on.png"))); // NOI18N
        symmetrySwitch_OLD.setText(org.openide.util.NbBundle.getMessage(StructurePanel.class, "StructurePanel.symmetrySwitch_OLD.text")); // NOI18N
        symmetrySwitch_OLD.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                symmetrySwitch_OLDMousePressed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 4;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 3, 0, 0);
        structurePanel.add(symmetrySwitch_OLD, gridBagConstraints);
        symmetrySwitch_OLD.getAccessibleContext().setAccessibleName(org.openide.util.NbBundle.getMessage(StructurePanel.class, "StructurePanel.symmetrySwitch_OLD.AccessibleContext.accessibleName")); // NOI18N

        lockedSwitch_OLD.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/unlocked.png"))); // NOI18N
        lockedSwitch_OLD.setText(org.openide.util.NbBundle.getMessage(StructurePanel.class, "StructurePanel.lockedSwitch_OLD.text")); // NOI18N
        lockedSwitch_OLD.setToolTipText(org.openide.util.NbBundle.getMessage(StructurePanel.class, "StructurePanel.lockedSwitch_OLD.toolTipText")); // NOI18N
        lockedSwitch_OLD.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                lockedSwitch_OLDMousePressed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 5;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 3, 0, 0);
        structurePanel.add(lockedSwitch_OLD, gridBagConstraints);
        lockedSwitch_OLD.getAccessibleContext().setAccessibleDescription(org.openide.util.NbBundle.getMessage(StructurePanel.class, "StructurePanel.lockedSwitch_OLD.AccessibleContext.accessibleDescription")); // NOI18N

        visibleSwitch_OLD.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/visible.png"))); // NOI18N
        visibleSwitch_OLD.setText(org.openide.util.NbBundle.getMessage(StructurePanel.class, "StructurePanel.visibleSwitch_OLD.text")); // NOI18N
        visibleSwitch_OLD.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                visibleSwitch_OLDMousePressed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 6;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 3, 0, 0);
        structurePanel.add(visibleSwitch_OLD, gridBagConstraints);

        closeButton_OLD.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/close.png"))); // NOI18N
        closeButton_OLD.setText(org.openide.util.NbBundle.getMessage(StructurePanel.class, "StructurePanel.closeButton_OLD.text")); // NOI18N
        closeButton_OLD.setToolTipText(org.openide.util.NbBundle.getMessage(StructurePanel.class, "StructurePanel.closeButton_OLD.toolTipText")); // NOI18N
        closeButton_OLD.setEnabled(false);
        closeButton_OLD.setFocusable(false);
        closeButton_OLD.setMaximumSize(new java.awt.Dimension(17, 17));
        closeButton_OLD.setMinimumSize(new java.awt.Dimension(17, 17));
        closeButton_OLD.setPreferredSize(new java.awt.Dimension(17, 17));
        closeButton_OLD.setVerticalAlignment(javax.swing.SwingConstants.TOP);
        closeButton_OLD.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                closeButton_OLDActionPerformed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 7;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 3, 0, 0);
        structurePanel.add(closeButton_OLD, gridBagConstraints);

        javax.swing.GroupLayout wrapperPanel_OLDLayout = new javax.swing.GroupLayout(wrapperPanel_OLD);
        wrapperPanel_OLD.setLayout(wrapperPanel_OLDLayout);
        wrapperPanel_OLDLayout.setHorizontalGroup(
            wrapperPanel_OLDLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(structurePanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        wrapperPanel_OLDLayout.setVerticalGroup(
            wrapperPanel_OLDLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(structurePanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
        );

        add(wrapperPanel_OLD);
    }// </editor-fold>//GEN-END:initComponents

    private void wrapperPanel_OLDMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_wrapperPanel_OLDMousePressed
//        // if left mouse button is pressed, structure is selected/deselected
//        if (evt.getButton() == MouseEvent.BUTTON1) {
//            if (!selected) {
//                if (evt.isControlDown()) {
//                    structureController.addActiveStructure(structure);
//                } else if (evt.isShiftDown()) {
//                    structureController.addActiveStructures(structureTopComponent.findStructuresBetween(structure));
//                } else {
//                    structureController.setActiveStructure(structure);
//                }
//                select();
//            } else if ((structureController.getActiveStructures().size() > 1) && (!evt.isControlDown())) {
//                structureController.setActiveStructure(structure);
//            } else {
//                structureController.removeActiveStructure(structure);
//                deselect();
//            }
//        } else if (evt.getButton() == MouseEvent.BUTTON3) {
//            // right mouse button invokes popup menu
//            popupMenu.show(this, evt.getX(), evt.getY());
//        }
    }//GEN-LAST:event_wrapperPanel_OLDMousePressed

    private void closeButton_OLDActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_closeButton_OLDActionPerformed
        // try to ask whether remove
        boolean remove = GUIUtils.tryShowAskRemoveDialog("Do you really want to remove selected structures?");
        if (!remove) {
            return;
        }

        if (structureController.getActiveStructures().size() > 1 && structureController.getActiveStructures().contains(structure)) {
            List<Structure> structures = new ArrayList<>(structureController.getActiveStructures());
            structureController.removeStructures(structures);
        } else {
            structureController.removeStructure(structure);
        }
    }//GEN-LAST:event_closeButton_OLDActionPerformed

    private void visibleSwitch_OLDMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_visibleSwitch_OLDMousePressed
        if (evt.getButton() == MouseEvent.BUTTON1) {
            if (structureController.getActiveStructures().contains(structure)) {
                boolean state = !visibleSwitch.getState();
                for (Structure cs : structureController.getActiveStructures()) {
                    renderManager.setRenderableStructureVisible(cs, state);
                }
            } else {
                renderManager.setRenderableStructureVisible(structure, !visibleSwitch.getState());
            }
            //            for (TunnelResult tr : tunnelResultPanels.keySet()) {
                //                renderManager.setRenderableTunnelResultVisible(tr, !visible);
                //            }
        }
    }//GEN-LAST:event_visibleSwitch_OLDMousePressed

    private void lockedSwitch_OLDMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_lockedSwitch_OLDMousePressed
        if (evt.getButton() == MouseEvent.BUTTON1) {
            if (structureController.getActiveStructures().contains(structure)) {
                boolean state = !lockSwitch.getState();
                for (Structure cs : structureController.getActiveStructures()) {
                    renderManager.setRenderableStructureTransformationLocked(cs, state);
                }
            } else {
                renderManager.setRenderableStructureTransformationLocked(structure, !lockSwitch.getState());
            }
        }
    }//GEN-LAST:event_lockedSwitch_OLDMousePressed

    private void symmetrySwitch_OLDMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_symmetrySwitch_OLDMousePressed
        if (evt.getButton() == MouseEvent.BUTTON1 && symmetrySwitch_OLD.isEnabled()) {
            //updateSymmetry(structure, !symmetrySwitch.getState());
            //symmetrySwitch.updateState(!symmetrySwitch.getState());
        }
    }//GEN-LAST:event_symmetrySwitch_OLDMousePressed

    private void colorsButton_OLDMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_colorsButton_OLDMousePressed
        if (evt.getButton() == MouseEvent.BUTTON1) {
            ColorTopComponent ctc = (ColorTopComponent) WindowManager.getDefault().findTopComponent("ColorTopComponent");
            if (!ctc.isOpened()) {
                ctc.open();
            }
            ctc.requestActive();

            StructureColorController scc = Lookup.getDefault().lookup(StructureColorController.class
            );
            ctc.setSelectedColoringPanel(scc.getPanel());
        }
    }//GEN-LAST:event_colorsButton_OLDMousePressed

    private void visualizationButton_OLDMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_visualizationButton_OLDMousePressed
        //        if (evt.getButton() == MouseEvent.BUTTON1) {
            //            visualizationPopupMenu.show(visualizationButton_OLD, evt.getX(), evt.getY());
            //        }
    }//GEN-LAST:event_visualizationButton_OLDMousePressed

    private void zoomButton_OLDMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_zoomButton_OLDMousePressed
        if (structureController.getActiveStructures().size() > 1
            && structureController.getActiveStructures().contains(structure)) {
            CenteringUtils.centerStructures(structureController.getActiveStructures());
        } else {
            CenteringUtils.center(structure);
        }
    }//GEN-LAST:event_zoomButton_OLDMousePressed


    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton closeButton_OLD;
    private javax.swing.JLabel colorsButton_OLD;
    private javax.swing.JLabel lockedSwitch_OLD;
    private javax.swing.JLabel nameLabel;
    private javax.swing.JPanel structurePanel;
    private javax.swing.JLabel symmetrySwitch_OLD;
    private javax.swing.JLabel visibleSwitch_OLD;
    private javax.swing.JLabel visualizationButton_OLD;
    private javax.swing.JPanel wrapperPanel_OLD;
    private javax.swing.JLabel zoomButton_OLD;
    // End of variables declaration//GEN-END:variables

    @Override
    public void structureAdded(StructureEvent e) {
    }

    @Override
    public void structureRemoved(StructureEvent e) {
    }

    @Override
    public void structureChanged(StructureEvent e) {
        if (e.getStructure() == structure) {
            refreshTitleAndToolTip();
        }
    }

}
