package cz.visitlab.gui.molecule.structure;

import com.caversoft.color.gui.ColorTopComponent;
import com.caversoft.configuration.Configuration;
import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.loader.ExportManager;
import com.caversoft.loader.exception.StructureExportException;
import com.caversoft.loader.fasta.FASTAStructureExporter;
import com.caversoft.loader.pdb.PDBStructureFileFilter;
import com.caversoft.loader.stl.STLStructureExporterDlg;
import com.caversoft.log.Log;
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
import cz.caver.controller.selection.SelectionController.SelectableStructurePart;
import cz.caver.controller.settings.SettingsController;
import cz.caver.gui.functions.Functions;
import cz.caver.gui.structure.RemoveLigandsDialog;
import cz.caver.gui.structure.algorithm.alignment.AlignmentTopComponent;
import cz.caver.gui.structure.algorithm.hydrogen.TitratableResiduesConfigurationDialog;
import cz.caver.gui.tunnel.TunnelTopComponent;
import cz.visitlab.gui.molecule.tunnel.TunnelResultPanel;
import cz.visitlab.gui.utilities.GUIUtils;
import cz.caver.gui.utilities.RenameDialog;
import cz.caver.renderer.*;
import cz.caver.renderer.filter.AtomFilter;
import cz.caver.renderer.filter.StructureFilterManager;
import cz.caver.renderer.util.CenteringUtils;
import cz.visitlab.core.events.IDisposableListenerTarget;
import cz.visitlab.gui.controls.ActivatableDataPanel;
import cz.visitlab.gui.controls.RowPressGesture;
import cz.visitlab.gui.controls.VisibilityDataPanel;
import static cz.visitlab.gui.controls.actions.AdvancedPopupMenu.MenuItemType.CHECKBOX_MENU_ITEM;
import static cz.visitlab.gui.controls.actions.AdvancedPopupMenu.MenuItemType.MENU_ITEM;
import static cz.visitlab.gui.controls.actions.AdvancedPopupMenu.MenuItemType.SUB_MENU;
import cz.visitlab.gui.controls.actions.SwitchableActionButton;
import cz.visitlab.renderer.events.IDisposableStructureRenderingListener;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import javax.swing.*;
import javax.swing.filechooser.FileFilter;
import javax.swing.filechooser.FileNameExtensionFilter;
import lombok.NonNull;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;
import org.openide.util.Utilities;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * A structure panel representing and controlling a single loaded structure.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:caver@caver.cz">Caver Team</a>
 */
public final class StructurePanel extends VisibilityDataPanel<Structure> implements StructureListener, IDisposableStructureRenderingListener {

//==============================================================================
// Variables (Controllers & Managers)
//==============================================================================
    private static Log log = new Log(StructurePanel.class);
    /**
     * The instance of the tunnel controller.
     */
    protected final TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
    /**
     * The instance of the render manager. Note that the listener registration
     * is left to the child classes.
     */
    protected final RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
    /**
     * The instance of the structure controller.
     */
    protected final StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    /**
     * The instance of the selection controller.
     */
    protected final SelectionController selectionController = Lookup.getDefault().lookup(SelectionController.class);
    /**
     * The instance of the filter manager.
     */
    protected final StructureFilterManager filterManager = Lookup.getDefault().lookup(StructureFilterManager.class);
    /**
     * The instance of the configuration.
     */
    protected final Configuration configuration = Lookup.getDefault().lookup(Configuration.class);

//==============================================================================
// Variables
//==============================================================================    
    /**
     * The parent window.
     */
    protected final StructureTopComponent structureTopComponent;
    /**
     * The map of related tunnel result panels.
     */
    protected Map<TunnelResult, TunnelResultPanel> tunnelResultPanels = new HashMap<>();
    /**
     * The label controlling the structure lock.
     */
    protected final SwitchableActionButton lockSwitch;
    /**
     * The label controlling the structure symmetry.
     */
    protected final SwitchableActionButton symmetrySwitch;
    /**
     * The remove menu structure.
     */
    protected final JMenu removeMenu;

    /**
     * Flag tracking whether the close button is enabled
     */
    private boolean closeEnabled = true;

    /**
     * Helper method to update the enabled state of close UI components
     */
    private void updateCloseEnabledState(boolean enabled) {
        closeButton.setEnabled(enabled);
        removeMenu.setEnabled(enabled);
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the structure corresponding to this panel will be removed.
     */
    @Override
    public void onPanelClosed() {
        // If close is disabled, ignore the request
        if (!closeEnabled) {
            log.warn("Ignoring close request for disabled structure: " + controlledDataItem.getName());
            return;
        }

        // try to ask whether to remove
        boolean remove = GUIUtils.tryShowAskRemoveDialog("Do you really want to remove selected structures?");
        if (!remove) {
            return;
        }
        if (structureController.getActiveDataItems().size() > 1
                && structureController.getActiveDataItems().contains(controlledDataItem)) {
            List<Structure> structures = new ArrayList<>(structureController.getActiveDataItems());
            structureController.removeStructures(structures);
        } else {
            structureController.removeStructure(controlledDataItem);
        }
    }

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Creates new {@link StructurePanel}. The panel represents a structure in
     * the structure overview window.
     *
     * @param parent the parent structure top component
     * @param structure the structure that will be controlled by this panel
     *
     * @see StructureTopComponent
     */
    public StructurePanel(@NonNull StructureTopComponent parent, @NonNull Structure structure) {
        super(structure, StructureController.getDefault(), "/resources/structure_file.png", 22, false);

        // Sets the controlled structure.
        structureTopComponent = parent;

        // Adds listeners.
        structureController.addStructureListener(this);
        renderManager.registerListener(this);

        // Locking
        lockSwitch = registerSwitchableActionButton(
                "", "Unlock for zoom and rotation.", GUIUtils.getIcon("/resources/locked.png"),
                "", "Lock for zoom and rotation.", GUIUtils.getIcon("/resources/unlocked.png"),
                ControlsLocation.RIGHT_CONTROLLS_START, this::updateLocks
        );
        lockSwitch.updateState(false);

        // Symmetry
        boolean hasSymmetry = structure.getSymmetryCount() > 1;
        symmetrySwitch = registerSwitchableActionButton(
                "", "Disable Symmetry.", GUIUtils.getIcon("/resources/symmetry_on.png"),
                "", hasSymmetry ? "Enable Symmetry" : "Structure has no symmetry.", GUIUtils.getIcon("/resources/symmetry_off.png"),
                ControlsLocation.RIGHT_CONTROLLS_START, this::updateSymmetry
        );
        symmetrySwitch.updateState(hasSymmetry);
        symmetrySwitch.setEnabled(hasSymmetry);

        // Colors
        registerActionButton("", "Configure Colors", GUIUtils.getIcon("/resources/colors.png"), ControlsLocation.RIGHT_CONTROLLS_START, this::openColorTopComponent);

        // Visualizations
        StructureRenderActionMenu visualizationMenu = new StructureRenderActionMenu(this);
        addControls(visualizationMenu, ControlsLocation.RIGHT_CONTROLLS_START);
        visualizationMenu.setUpRenderMenuItem("Points", GUIUtils.getIcon("/resources/structure_points.png"), StructureRenderingType.STRUCTURE_POINTS);
        visualizationMenu.setUpRenderMenuItem("Dots", GUIUtils.getIcon("/resources/structure_dots.png"), StructureRenderingType.STRUCTURE_DOTS);
        visualizationMenu.setUpRenderMenuItem("Wireframe", GUIUtils.getIcon("/resources/structure_lines.png"), StructureRenderingType.STRUCTURE_LINES, StructureRenderingType.STRUCTURE_POINTS_NOBONDS);
        visualizationMenu.setUpRenderMenuItem("Alpha Trace", GUIUtils.getIcon("/resources/structure_atrace.png"), StructureRenderingType.STRUCTURE_ATRACE);
        visualizationMenu.setUpRenderMenuItem("Sticks", GUIUtils.getIcon("/resources/structure_sticks.png"), StructureRenderingType.STRUCTURE_STICKS_AO);
        visualizationMenu.setUpRenderMenuItem("Balls & Sticks", GUIUtils.getIcon("/resources/structure_bsticks.png"), StructureRenderingType.STRUCTURE_BSTICKS_AO, StructureRenderingType.STRUCTURE_BSTICKS_PATCH);
        visualizationMenu.setUpRenderMenuItem("Van der Waals Radii", GUIUtils.getIcon("/resources/structure_vdw.png"), StructureRenderingType.STRUCTURE_VDW_AO, StructureRenderingType.STRUCTURE_VDW_PATCH);
        visualizationMenu.setUpRenderMenuItem("Cartoon", GUIUtils.getIcon("/resources/structure_ss.png"), StructureRenderingType.STRUCTURE_CARTOON);
        visualizationMenu.setUpRenderMenuItem("Surface", GUIUtils.getIcon("/resources/structure_surface.png"), StructureRenderingType.STRUCTURE_SURFACE);

        // Zoom
        registerActionButton("", "Zoom", GUIUtils.getIcon("/resources/zoom.png"), ControlsLocation.RIGHT_CONTROLLS_START, this::centerToStructure);

        // Popup menu (Show)
        JMenu showMenu = (JMenu) popupMenu.add(SUB_MENU, "Show");
        addFilterMenuItem("Amino Acids", true, AtomFilter.AMINO_ACID, showMenu);
        addFilterMenuItem("Hydrogens", true, AtomFilter.HYDROGEN, showMenu);
        addFilterMenuItem("Waters", true, AtomFilter.WATER, showMenu);
        addFilterMenuItem("Ligands", true, AtomFilter.LIGAND, showMenu);

        // Popup menu (Show Labels)
//        setUpRenderMenuItem(
//                popupMenu.add(CHECKBOX_MENU_ITEM, "Show Labels"),
//                StructureRenderingType.STRUCTURE_LABELS);
        // Popup menu (Tunnel Computation)
        popupMenu.addSeparator();
        //JMenu tunnelComputationMenu = (JMenu) popupMenu.add(SUB_MENU, "Tunnels", singleActivePanelActivator);
        //popupMenu.add(MENU_ITEM, "Compute Tunnels...", GUIUtils.getIcon("/resources/tunnel_computation.png"), tunnelComputationMenu, this::openTunnelTopComponent, singleActivePanelActivator);
        popupMenu.add(MENU_ITEM, "Import Tunnels...", this::importTunnels, singleActivePanelActivator);
        popupMenu.add(MENU_ITEM, "Import Caver 3 Outputs...", this::importCaver3Outputs, singleActivePanelActivator);

        // Popup menu (Hydrogen Computation)
        //JMenu hydrogenComputationMenu = (JMenu) popupMenu.add(SUB_MENU, "Hydrogen Computation");
        //popupMenu.add(MENU_ITEM, "Compute Hydrogens", hydrogenComputationMenu, this::computeHydrogens);
        // popupMenu.add(MENU_ITEM, "Configure Protonation of Titratable Residues...", hydrogenComputationMenu, this::openTitratableResiduesConfigurationDialog, singleActivePanelActivator);
        // Popup menu (Align With)
        //popupMenu.addSeparator();
        //popupMenu.add(MENU_ITEM, "Align With...", this::openAlignmentTopComponent, singleActivePanelActivator);
        // Popup menu (Select)
        popupMenu.addSeparator();
        JMenu selectMenu = (JMenu) popupMenu.add(SUB_MENU, "Select");
        popupMenu.add(MENU_ITEM, "Amino Acids", selectMenu,
                // runs the selection action
                () -> {
                    runOnThisOrAllActive((s) -> {
                        selectionController.select(SelectableStructurePart.AMINO_ACIDS, s);
                    });
                });
        popupMenu.add(MENU_ITEM, "Backbone", selectMenu,
                // runs the selection action
                () -> {
                    runOnThisOrAllActive((s) -> {
                        selectionController.select(SelectableStructurePart.BACKBONE, s);
                    });
                });
        popupMenu.add(MENU_ITEM, "Benzens", selectMenu,
                // runs the selection action
                () -> {
                    runOnThisOrAllActive((s) -> {
                        selectionController.select(SelectableStructurePart.BENZENS, s);
                    });
                });
        popupMenu.add(MENU_ITEM, "Waters", selectMenu,
                // runs the selection action
                () -> {
                    runOnThisOrAllActive((s) -> {
                        selectionController.select(SelectableStructurePart.WATERS, s);
                    });
                });
        popupMenu.add(MENU_ITEM, "Ligands", selectMenu,
                // runs the selection action
                () -> {
                    runOnThisOrAllActive((s) -> {
                        selectionController.select(SelectableStructurePart.LIGANDS, s);
                    });
                });
        popupMenu.add(MENU_ITEM, "Donors", selectMenu,
                // runs the selection action
                () -> {
                    runOnThisOrAllActive((s) -> {
                        selectionController.select(SelectableStructurePart.DONORS, s);
                    });
                });
        popupMenu.add(MENU_ITEM, "Acceptors", selectMenu,
                // runs the selection action
                () -> {
                    runOnThisOrAllActive((s) -> {
                        selectionController.select(SelectableStructurePart.ACCEPTORS, s);
                    });
                });

        // Popup menu (Export)
        popupMenu.addSeparator();
        JMenu exportMenu = (JMenu) popupMenu.add(SUB_MENU, "Export");
        popupMenu.add(MENU_ITEM, "Export to PDB...", exportMenu, this::exportPDBMenuItem);
        popupMenu.add(MENU_ITEM, "Export Trajectory to PDB...", exportMenu, this::exportTrajectoryToPDBMenuItem,
                () -> {
                    // we do not want the structure to be active when there is multiple stuctures selected nor when the stucture is not dynamic
                    return !isMultipleDataItemsActive() && structure.isDynamic();
                });
        popupMenu.add(MENU_ITEM, "Export to FASTA...", exportMenu, this::exportFASTAMenuItem);
        popupMenu.add(MENU_ITEM, "Export to OBJ...", exportMenu, this::exportOBJMenuItem);
        popupMenu.add(MENU_ITEM, "Export to PLY...", exportMenu, this::exportPLYMenuItem);
        popupMenu.add(MENU_ITEM, "Export to STL...", exportMenu, this::exportSTLMenuItem);

        // Popup menu (Rename)
        popupMenu.add(MENU_ITEM, "Rename...", GUIUtils.getIcon("/resources/rename.png"), this::openRenameDialog, singleActivePanelActivator);

        // Popup menu (Properties)
        popupMenu.add(MENU_ITEM, "Properties...", GUIUtils.getIcon("/resources/properties.png"), this::openPropertiesTopComponent, singleActivePanelActivator);

        // Popup menu (Remove)
        popupMenu.addSeparator();
        removeMenu = (JMenu) popupMenu.add(SUB_MENU, "Remove");
        popupMenu.add(MENU_ITEM, "Structure", removeMenu, this::removeStructureMenuItem);
        popupMenu.add(MENU_ITEM, "Water Molecules", removeMenu, this::removeWaterResiduesMenuItem);
        //popupMenu.add(MENU_ITEM, "Hydrogens", removeMenu, this::removeHydrogensMenuItem);
        popupMenu.add(MENU_ITEM, "All Tunnels", removeMenu, this::removeTunnelsMenuItem);
        popupMenu.add(MENU_ITEM, "Ligands...", removeMenu, this::removeLigandsMenuItem);

        // Refresh (creates) the tunnel result panels. 
        if (tunnelController.hasTunnels(structure)) {
            for (TunnelResult result : tunnelController.getTunnelResults(structure)) {
                refreshTunnelSetPanels(result);
            }
        }
    }

//==============================================================================
// AbstractDataPanel
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The method returns the name of the corresponding structure.
     */
    @Override
    protected String getTitle() {
        return controlledDataItem.getName();
    }

    /**
     * {@inheritDoc}
     * <p>
     * The method returns the tool tip of the corresponding structure.
     */
    @Override
    protected String getToolTip() {
        return controlledDataItem.getToolTipText();
    }

//==============================================================================
// ActivatableDataPanel
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * For a structure the press is read by {@link RowPressGesture}: Control, and on macOS, where a press with
     * Control never arrives as a left-button press, also Command or Option.
     */
    @Override
    protected boolean keepsOtherItemsActive(MouseEvent evt) {
        return RowPressGesture.keepsTheRest(evt.getModifiersEx(), Utilities.isMac());
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the corresponding structure (and potentially some other
     * structures) will be activated according to the specified rules.
     * <p>
     * TODO: merge into the {@link ActivatableDataPanel}
     */
    @Override
    public void activateImpl(ActivationRules rules) {
        switch (rules) {
            case ACTIVATE_THIS_AND_KEEP_REST:
                structureController.addActiveStructure(controlledDataItem);
                break;
            case ACTIVATE_ALL_FROM_LAST_TO_THIS:
                structureController.addActiveStructures(structureTopComponent.findStructuresBetween(controlledDataItem));
                break;
            case ACTIVATE_THIS_AND_DEACTIVATE_REST:
                structureController.setActiveStructure(controlledDataItem);
                break;
            case UI_UPDATE_ONLY:
                // do nothing
                break;
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the corresponding structure (and potentially some other
     * structures) will be deactivated according to the specified rules.
     * <p>
     * TODO: merge into the {@link ActivatableDataPanel}
     */
    @Override
    public void deactivateImpl(DeactivationRules rules) {
        switch (rules) {
            case DEACTIVATE_THIS_AND_KEEP_REST:
                structureController.removeActiveStructure(controlledDataItem);
                break;
            case KEEP_THIS_DEACTIVATE_REST:
                structureController.setActiveStructure(controlledDataItem);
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
        boolean state = visibleSwitch.getState();
        if (structureController.getActiveDataItems().contains(controlledDataItem)) {
            structureController.getActiveDataItems().forEach(s -> {
                renderManager.setRenderableStructureVisible(s, state);
            });
        } else {
            renderManager.setRenderableStructureVisible(controlledDataItem, state);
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
     * Adds a new filter menu item that allows changing what should be rendered.
     *
     * @param text the text for the new menu structure
     * @param selected if {@code true} the filter menu is selected; unselected
     * otherwise
     * @param filter the atom filter controlled by the new menu item
     * @param menu the menu action where the structure will be added
     */
    protected void addFilterMenuItem(@NonNull String text, boolean selected, @NonNull AtomFilter filter, @NonNull JMenu menu) {
        JCheckBoxMenuItem item = (JCheckBoxMenuItem) popupMenu.add(CHECKBOX_MENU_ITEM, text, menu);
        item.setSelected(selected);
        item.addActionListener(event -> {
            filterManager.setFilterEnabled(controlledDataItem, filter, !item.isSelected());
        });
    }

    /**
     * Enable or disable the close UI based on a specified value.
     *
     * @param enabled the flag determining if the UI will be enabled or
     * disabled.
     */
    public void setCloseEnabled(boolean enabled) {
        this.closeEnabled = enabled;

        // Update UI components safely on EDT
        if (SwingUtilities.isEventDispatchThread()) {
            updateCloseEnabledState(enabled);
        } else {
            SwingUtilities.invokeLater(() -> {
                updateCloseEnabledState(enabled);
            });
        }
    }

//==============================================================================
// Methods (UI Actions)
//==============================================================================
    /**
     * Invoked when a user clicks on the {@link #wrapperPanel}.
     * <p>
     * When invoked the corresponding structure or all active structures if
     * there are multiple will be locked/unlocked.
     */
    private void updateLocks() {
        runOnThisOrAllActive(structure -> {
            renderManager.setRenderableStructureTransformationLocked(structure, lockSwitch.getState());
        });
    }

    /**
     * Invoked when a user clicks on the {@link #symmetrySwitch}.
     * <p>
     * When invoked the symmetry of the corresponding structure will be updated.
     */
    private void updateSymmetry() {
        if (symmetrySwitch.isEnabled()) {
            // Disables GUI to prevent user from removing the structure during the computation.
            setCloseEnabled(false);
            symmetrySwitch.setEnabled(false);

            Functions.updateStructureSymmetry(controlledDataItem, symmetrySwitch.getState(), () -> {
                // Enables GUI again.
                setCloseEnabled(true);
                symmetrySwitch.setEnabled(true);
            });
            //symmetrySwitch.updateState(state);
        }
    }

    /**
     * Invoked when a user clicks on the {@link #colorsButton}.
     * <p>
     * When invoked the {@link ColorTopComponent} will be displayed and the
     * structure corresponding to this panel will be selected.
     */
    private void openColorTopComponent() {
        ColorTopComponent ctc = (ColorTopComponent) WindowManager.getDefault().findTopComponent("ColorTopComponent");
        if (!ctc.isOpened()) {
            ctc.open();
        }
        ctc.requestActive();

        StructureColorController scc = Lookup.getDefault().lookup(StructureColorController.class);
        scc.setActiveColorable(controlledDataItem);
        ctc.setSelectedColoringPanel(scc.getPanel());
    }

    /**
     * Invoked when a user clicks on the {@link #zoomButton}.
     * <p>
     * When invoked the 3D view will zoom on the structure corresponding to this
     * panel or all active structures if multiple are selected.
     */
    private void centerToStructure() {
        if (structureController.getActiveDataItems().size() > 1 && structureController.getActiveDataItems().contains(controlledDataItem)) {
            CenteringUtils.centerStructures(structureController.getActiveDataItems());
        } else {
            CenteringUtils.center(controlledDataItem);
        }
    }

    /**
     * Invoked when a user clicks on the 'Compute Tunnels...' popup menu item.
     * <p>
     * When invoked the {@link TunnelTopComponent} will be opened.
     */
    private void openTunnelTopComponent() {
        TopComponent tc = WindowManager.getDefault().findTopComponent("TunnelTopComponent");
        if (!tc.isOpened()) {
            tc.open();
        }
        tc.requestActive();
    }

    /**
     * Invoked when a user clicks on the 'Import Tunnels...' popup menu item.
     * <p>
     * When invoked the user will be presented with a possibility to select and
     * import tunnels from hard disk.
     */
    private void importTunnels() {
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
                Site site = new Site(controlledDataItem, SiteSource.CUSTOM);
                TunnelResult result = new TunnelResult(tunnelController.generateTunnelResultId(), site, new HashSet<>());
                List<Tunnel> tunnels = TunnelImporter.importTunnels(chooser.getSelectedFiles(), controlledDataItem);

                for (Tunnel tunnel : tunnels) {
                    result.addTunnel(tunnel);
                }
                tunnelController.addTunnelResult(controlledDataItem, result, null);
            }
        } catch (NullPointerException exc) {
            Exceptions.printStackTrace(exc);
            JOptionPane.showMessageDialog(null, "Unexpected error: " + exc.toString(), "Error", JOptionPane.ERROR_MESSAGE);
        } catch (Exception exc) {
            JOptionPane.showMessageDialog(null, "Unexpected error: " + exc.toString(), "Error", JOptionPane.ERROR_MESSAGE);
        }

        configuration.setParameter("IMPORT_TUNNEL_DIR", chooser.getCurrentDirectory().getAbsolutePath());
    }

    /**
     * Invoked when a user clicks on the 'Import Caver 3 Outputs...' popup menu
     * item.
     * <p>
     * When invoked the user will be presented with a possibility to select and
     * import results from CAVER algorithm.
     */
    private void importCaver3Outputs() {
        Functions.importCaver3Results(controlledDataItem);
    }

    /**
     * Invoked when a user clicks on the 'Compute Hydrogens' popup menu item.
     * <p>
     * When invoked the hydrogen atoms will be computed for the structure
     * corresponding to this panel or all active structures if multiple are
     * selected.
     */
    private void computeHydrogens() {
        Functions.computeHydrogens(getThisOrAllActive());
    }

    /**
     * Invoked when a user clicks on the 'Configure Protonation of Titratable
     * Residues...' popup menu item.
     * <p>
     * When invoked the {@link TitratableResiduesConfigurationDialog} will be
     * displayed.
     */
    private void openTitratableResiduesConfigurationDialog() {
        TitratableResiduesConfigurationDialog dialog = new TitratableResiduesConfigurationDialog(controlledDataItem);
        dialog.setVisible(true);
        if (dialog.getReturnStatus() == TitratableResiduesConfigurationDialog.RET_OK) {
            Functions.computeHydrogens(controlledDataItem, dialog);
        }
    }

    /**
     * Invoked when a user clicks on the 'Align With...' popup menu item.
     * <p>
     * When invoked the {@link AlignmentTopComponent} will be displayed.
     */
    private void openAlignmentTopComponent() {
        TopComponent tc = WindowManager.getDefault().findTopComponent("AlignmentTopComponent");
        if (!tc.isOpened()) {
            tc.open();
        }
        tc.requestActive();
    }

    /**
     * Invoked when a user clicks on the 'Rename...' popup menu item.
     * <p>
     * When invoked the {@link RenameDialog} will be displayed.
     */
    private void openRenameDialog() {
        RenameDialog dialog = new RenameDialog(WindowManager.getDefault().getMainWindow(), true, "Rename Structure", "resources/rename.png", "New name:");
        dialog.setText(controlledDataItem.getName());
        dialog.setVisible(true);
        while (true) {
            if (dialog.getReturnStatus() == 1) {
                if (structureController.renameStructure(controlledDataItem, dialog.getText())) {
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

    /**
     * Invoked when a user clicks on the 'Properties...' popup menu item.
     * <p>
     * When invoked the {@link StructurePropertiesTopComponent} will be opened.
     */
    private void openPropertiesTopComponent() {
        TopComponent tc = WindowManager.getDefault().findTopComponent(StructurePropertiesTopComponent.UNIQUE_ID);
        if (!tc.isOpened()) {
            tc.open();
        }
        ((StructurePropertiesTopComponent) tc).setStructure(controlledDataItem);
        tc.requestActive();
    }

    /**
     * Invoked when a user clicks on the 'Export to PDB...' popup menu item.
     * <p>
     * When invoked the structure will be exported to PDB file.
     */
    private void exportPDBMenuItem() {
        SettingsController settingsController = Lookup.getDefault().lookup(SettingsController.class);

        final JFileChooser chooser;
        chooser = new JFileChooser((settingsController.getPathToPdbExport() == null) ? (String) configuration.getParameter(Configuration.PARAM_CAVER_HOME_DIR) : settingsController.getPathToPdbExport());
        FileFilter filter = new PDBStructureFileFilter().asChooserFilter();

        chooser.setFileFilter(filter);
        chooser.setMultiSelectionEnabled(false);
        chooser.setDialogTitle("Export Structure to PDB File...");

        if (structureController.getActiveDataItems().size() > 1
                && structureController.getActiveDataItems().contains(controlledDataItem)) {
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
        if (structureController.getActiveDataItems().size() > 1
                && structureController.getActiveDataItems().contains(controlledDataItem)) {
            file = chooser.getSelectedFile();
        } else {
            file = FileUtilities.ensureExtension(chooser.getSelectedFile(), ".pdb");
        }

        settingsController.setPathToPdbExport(chooser.getCurrentDirectory().getAbsolutePath());

        if (file.isFile()) {
            if (FileUtilities.rewriteFileConfirm(file)) {
                Functions.exportStructureToPDB(Collections.singleton(controlledDataItem), file);
            }
        } else {
            Functions.exportStructureToPDB(new HashSet<>(structureController.getActiveDataItems()), file);
        }
    }

    /**
     * Invoked when a user clicks on the 'Export Trajectory to PDB...' popup
     * menu item.
     * <p>
     * When invoked the structure trajectory will be exported to PDB files.
     */
    private void exportTrajectoryToPDBMenuItem() {
        SettingsController settingsController = Lookup.getDefault().lookup(SettingsController.class);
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
            Functions.exportStructureTrajectoryToPDB(structureController.getActiveDataItems(), chooser.getSelectedFile());
        }
    }

    /**
     * Invoked when a user clicks on the 'Export to FASTA...' popup menu item.
     * <p>
     * When invoked the structure will be exported to FASTA file.
     */
    private void exportFASTAMenuItem() {
        try {
            ExportManager.export(new FASTAStructureExporter(), controlledDataItem);
        } catch (StructureExportException ex) {
            Exceptions.printStackTrace(ex);
        }
    }

    /**
     * Invoked when a user clicks on the 'Export to OBJ...' popup menu item.
     * <p>
     * When invoked the structure will be exported to OBJ file.
     */
    private void exportOBJMenuItem() {
        Functions.exportStructureSurfaceToOBJ(controlledDataItem);
    }

    /**
     * Invoked when a user clicks on the 'Export to PLY...' popup menu item.
     * <p>
     * When invoked the structure will be exported to PLY file.
     */
    private void exportPLYMenuItem() {
        Functions.exportStructureSurfaceToPLY(controlledDataItem);
    }

    /**
     * Invoked when a user clicks on the 'Export to STL...' popup menu item.
     * <p>
     * When invoked the structure will be exported to STL file.
     */
    private void exportSTLMenuItem() {
        STLStructureExporterDlg dlg = new STLStructureExporterDlg(null, true);
        dlg.setQualityParameterVisible(false);
        dlg.setVisible(true);

        if (dlg.getDialogResult() == 1) {
            Functions.exportStructureSurfaceToSTL(controlledDataItem, dlg.getScale());
        }
    }

    /**
     * Invoked when a user clicks on the 'Remove Ligands' popup menu item.
     * <p>
     * When invoked the ligands within the structure will be removed.
     */
    public void removeLigandsMenuItem() {
        Collection<Structure> structures = getThisOrAllActive();

        RemoveLigandsDialog dialog = new RemoveLigandsDialog(WindowManager.getDefault().getMainWindow(), true, structures);
        dialog.setVisible(true);
        if (dialog.getReturnStatus() == 1) {
            for (Structure structure : structures) {
                Functions.removeLigands(structure, dialog.getIncludedResidueTypeItems(structure));
            }
        }
    }

    /**
     * Invoked when a user clicks on the 'Remove Hydrogens' popup menu item.
     * <p>
     * When invoked the hydrogen atoms within the structure will be removed.
     */
    public void removeHydrogensMenuItem() {
        Functions.removeHydrogenAtoms(getThisOrAllActive());
    }

    /**
     * Invoked when a user clicks on the 'Remove Water Molecules' popup menu
     * item.
     * <p>
     * When invoked the water molecules within the structure will be removed.
     */
    public void removeWaterResiduesMenuItem() {
        Functions.removeWaterResidues(getThisOrAllActive());
    }

    /**
     * Invoked when a user clicks on the 'Remove Structure' popup menu item.
     * <p>
     * When invoked the whole structure will be removed.
     */
    public void removeStructureMenuItem() {
        onPanelClosed();
    }

    /**
     * Invoked when a user clicks on the 'Remove All Tunnels' popup menu item.
     * <p>
     * When invoked the tunnels within the structure will be removed.
     */
    public void removeTunnelsMenuItem() {
        TunnelController tc = Lookup.getDefault().lookup(TunnelController.class);
        tc.removeTunnelResults(getThisOrAllActive());

        tunnelResultPanels.clear();
        revalidate();
        repaint();
    }

//==============================================================================
// IDisposableStructureRenderingListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void structureRenderingTypeActivated(StructureRenderingEvent e) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void structureRenderingTypeDeactivated(StructureRenderingEvent e) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void activeStructuresRemoved() {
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

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the UI will be updated based on the visibility of the
     * structure.
     */
    @Override
    public void structureVisibilityChanged(StructureRenderingEvent e) {
        if (e.getStructure() == controlledDataItem) {
            visibleSwitch.updateState(renderManager.getRenderableStructure(e.getStructure()).isVisible());
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the UI will be updated based on the visibility of the
     * structure.
     */
    @Override
    public void structureLockStateChanged(StructureRenderingEvent e) {
        if (e.getStructure() == controlledDataItem) {
            lockSwitch.updateState(renderManager.getRenderableStructure(controlledDataItem).isLocked());
        }
    }

    @Override
    public IDisposableListenerTarget getDisposableTarget() {
        return this.getControlledDataItem();
    }

//==============================================================================
// StructureListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void structureAdded(StructureEvent e) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void structureRemoved(StructureEvent e) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the tile and tool tip will be refreshed.
     */
    @Override
    public void structureChanged(StructureEvent e) {
        if (e.getStructure() == controlledDataItem) {
            refreshTitleAndToolTip();
        }
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns the structure corresponding to this panel.
     *
     * @return the structure
     */
    public Structure getStructure() {
        return controlledDataItem;
    }

    /**
     * Returns the associated tunnel result panels.
     *
     * @return the tunnel result panels
     */
    public Collection<TunnelResultPanel> getTunnelResultPanels() {
        return Collections.unmodifiableCollection(tunnelResultPanels.values());
    }

    /**
     * Returns the tunnel results associated with this panel.
     *
     * @return the tunnel result panels
     */
    public Collection<TunnelResult> getTunnelResults() {
        return Collections.unmodifiableCollection(this.tunnelResultPanels.keySet());
    }

    /**
     * Returns a tunnel result panel of associated with a specified tunnel
     * result.
     *
     * @param result the tunnel result whose panel is requested
     *
     * @return the tunnel result panels
     */
    public TunnelResultPanel getTunnelResultPanel(TunnelResult result) {
        return tunnelResultPanels.get(result);
    }

    /**
     * Refreshes {@link TunnelResultPanel}s that belong to s specified tunnel
     * result. The old tunnel panel is removed and a new one is created.
     *
     * @param result the tunnel result whose panel will be refreshed
     */
    public void refreshTunnelSetPanels(@NonNull TunnelResult result) {
        if (tunnelResultPanels.get(result) != null) {
            removeTunnelResultPanel(result);
        }

        if (result.getTunnelCount() > 0) {
            TunnelResultPanel tunnelResult = new TunnelResultPanel(controlledDataItem, result, this);
            tunnelResultPanels.put(result, tunnelResult);
            add(tunnelResult);

            if (getParent() != null) {
                getParent().validate();
            }
        }
    }

    /**
     * Removes a tunnel result panel associated with a specified tunnel result.
     *
     * @param result the tunnel result whose panel will be removed
     */
    public void removeTunnelResultPanel(TunnelResult result) {
        TunnelResultPanel tunnelSetPanel = tunnelResultPanels.get(result);
        //if (tunnelSetPanel != null) { // in case that the tunnelSetPannel was removed already
        remove(tunnelSetPanel);
        //}

        //TODO TODO TODO TODO
        //renderManager.removeTunnelRenderingListener(tunnelSetPanel);
        tunnelResultPanels.remove(result);
        revalidate();
        repaint();
    }

    /**
     * Removes a tunnel from a tunnel result panel corresponding the a specified
     * tunnel result.
     *
     * @param result the tunnel result identifying a tunnel result panel from
     * which the specified tunnel will be removed
     * @param tunnel the tunnel to remove
     */
    public void removeTunnelPanel(@NonNull TunnelResult result, @NonNull Tunnel tunnel) {
        tunnelResultPanels.get(result).removeTunnel(tunnel);
    }

//==============================================================================
// Deprecated Code
//==============================================================================
//    public void refresResidueSequenceNumbers() {
//        if (!controlledDataItem.getRemovedResidues().isEmpty()) {
//            int reply = JOptionPane.showConfirmDialog(
//                    null,
//                    "The structure has some removed residues, these residues will be deleted permanently. Do you want to continue?",
//                    "Warning",
//                    JOptionPane.YES_NO_OPTION
//            );
//
//            if (reply == JOptionPane.YES_OPTION) {
//                controlledDataItem.clearRemovedResidues();
//                controlledDataItem.refreshResidueSequenceNumbers();
//            }
//        } else {
//            controlledDataItem.refreshResidueSequenceNumbers();
//        }
//    }
}
