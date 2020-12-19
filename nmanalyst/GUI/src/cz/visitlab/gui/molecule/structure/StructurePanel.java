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
import cz.visitlab.core.assertion.Assert;
import cz.visitlab.gui.controls.actions.MenuAction;
import cz.visitlab.gui.controls.actions.SwitchableButtonAction;
import cz.visitlab.gui.molecule.MolecularDataPanel;
import java.awt.event.ActionEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.filechooser.FileFilter;
import javax.swing.filechooser.FileNameExtensionFilter;
import lombok.NonNull;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * A data panel representing and controlling a single loaded structure.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:caver@caver.cz">Caver Team</a>
 */
public final class StructurePanel extends MolecularDataPanel implements StructureListener, StructureRenderingListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The molecule structure associated with this panel.
     */
    private final Structure structure;
    /**
     * The map of related tunnel result panels.
     */
    private Map<TunnelResult, TunnelResultPanel> tunnelResultPanels = new HashMap<>();
    /**
     * The instance of the structure controller.
     */
    protected final StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    /**
     * The instance of the selection controller.
     */
    private final SelectionController selectionController = Lookup.getDefault().lookup(SelectionController.class);
    /**
     * The instance of the filter manager.
     */
    private final StructureFilterManager filterManager = Lookup.getDefault().lookup(StructureFilterManager.class);
    /**
     * The instance of the configuration.
     */
    private final Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
    /**
     * The parent window.
     */
    private final StructureTopComponent structureTopComponent;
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
    private final Map<RenderingType, JMenuItem> renderingMenuItems = new HashMap<>();
    /**
     * The remove menu item.
     */
    private final JMenu removeMenu;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Creates new {@link StructurePanel}. The panel represents a structure in the structure overview window.
     *
     * @param parent
     * @param structure
     *
     * @see StructureTopComponent
     */
    public StructurePanel(StructureTopComponent parent, Structure structure) {
        super("/resources/structure_file.png", 25, false);

        // Sets the controlled structure and refreshes the title and tool tip.
        this.structure = structure;
        refreshTitleAndToolTip();
        structureTopComponent = parent;

        // Adds listeners.
        structureController.addStructureListener(this);
        renderManager.addStructureRenderingListener(this);

        // Locking
        lockSwitch = registerSwitchAction(
                "", "Unlock for zoom and rotation.", getIcon("/resources/locked.png"),
                "", "Lock for zoom and rotation.", getIcon("/resources/unlocked.png"),
                ControlsLocation.RIGHT, this::updateLocks
        );
        lockSwitch.updateState(false);

        // Symmetry
        boolean hasSymmetry = structure.getSymmetryCount() > 1;
        symmetrySwitch = registerSwitchAction(
                "", "Disable Symmetry.", getIcon("/resources/symmetry_on.png"),
                "", hasSymmetry ? "Enable Symmetry" : "Structure has no symmetry.", getIcon("/resources/symmetry_off.png"),
                ControlsLocation.RIGHT, this::updateSymmetry
        );
        symmetrySwitch.updateState(hasSymmetry);
        symmetrySwitch.setEnabled(hasSymmetry);

        // Colors
        registerButtonAction("", "Configure Colors", getIcon("/resources/colors.png"), ControlsLocation.RIGHT, this::openColorTopComponent);

        // Visualizations
        MenuAction visualizationMenu = registerMenuAction("", "Visualization", getIcon("/resources/visualization.png"), ControlsLocation.RIGHT);
        setUpRenderMenuItem(
                visualizationMenu.addCheckBoxMenuItem("Points", getIcon("/resources/structure_points.png")),
                StructureRenderingType.STRUCTURE_POINTS);
        setUpRenderMenuItem(
                visualizationMenu.addCheckBoxMenuItem("Dots", getIcon("/resources/structure_dots.png")),
                StructureRenderingType.STRUCTURE_DOTS);
        setUpRenderMenuItem(
                visualizationMenu.addCheckBoxMenuItem("Wireframe", getIcon("/resources/structure_lines.png")),
                StructureRenderingType.STRUCTURE_LINES,
                StructureRenderingType.STRUCTURE_POINTS_NOBONDS);
        setUpRenderMenuItem(
                visualizationMenu.addCheckBoxMenuItem("Alpha Trace", getIcon("/resources/structure_atrace.png")),
                StructureRenderingType.STRUCTURE_ATRACE);
        setUpRenderMenuItem(
                visualizationMenu.addCheckBoxMenuItem("Sticks", getIcon("/resources/structure_sticks.png")),
                StructureRenderingType.STRUCTURE_STICKS_AO);
        setUpRenderMenuItem(
                visualizationMenu.addCheckBoxMenuItem("Balls & Sticks", getIcon("/resources/structure_bsticks.png")),
                StructureRenderingType.STRUCTURE_BSTICKS_AO,
                StructureRenderingType.STRUCTURE_BSTICKS_PATCH);
        setUpRenderMenuItem(
                visualizationMenu.addCheckBoxMenuItem("Van der Waals Radii", getIcon("/resources/structure_vdw.png")),
                StructureRenderingType.STRUCTURE_VDW_AO,
                StructureRenderingType.STRUCTURE_VDW_PATCH);
        setUpRenderMenuItem(
                visualizationMenu.addCheckBoxMenuItem("Cartoon", getIcon("/resources/structure_ss.png")),
                StructureRenderingType.STRUCTURE_CARTOON);
        setUpRenderMenuItem(
                visualizationMenu.addCheckBoxMenuItem("Surface", getIcon("/resources/structure_surface.png")),
                StructureRenderingType.STRUCTURE_SURFACE);

        // Zoom
        registerButtonAction("", "Zoom", getIcon("/resources/zoom.png"), ControlsLocation.RIGHT, this::centerToStructure);

        // Popup menu (Show)
        JMenu showMenu = popupMenu.registerMenu("Show");
        addFilterMenuItem("Amino Acids", true, AtomFilter.AMINO_ACID, showMenu);
        addFilterMenuItem("Hydrogens", true, AtomFilter.HYDROGEN, showMenu);
        addFilterMenuItem("Waters", true, AtomFilter.WATER, showMenu);
        addFilterMenuItem("Ligands", true, AtomFilter.LIGAND, showMenu);

        // Popup menu (Show Labels)
        setUpRenderMenuItem(
                popupMenu.registerCheckBoxMenuItem("Show Labels", null, false, null),
                StructureRenderingType.STRUCTURE_LABELS);

        // Popup menu (Tunnel Computation)
        popupMenu.addSeparator();
        JMenu tunnelComputationMenu = popupMenu.registerMenu(
                "Tunnel Computation",
                () -> {
                    // we do not want the item to be active when there is multiple stuctures selected
                    return !isMultiplePanelsActive();
                });
        popupMenu.registerMenuItem(
                "Compute Tunnels...", getIcon("/resources/tunnel_computation.png"), tunnelComputationMenu, this::openTunnelTopComponent,
                () -> {
                    // we do not want the item to be active when there is multiple stuctures selected
                    return !isMultiplePanelsActive();
                });
        popupMenu.registerMenuItem(
                "Import Tunnels...", tunnelComputationMenu, this::importTunnels,
                () -> {
                    // we do not want the item to be active when there is multiple stuctures selected
                    return !isMultiplePanelsActive();
                });
        popupMenu.registerMenuItem(
                "Import Caver 3 Outputs...", tunnelComputationMenu, this::importCaver3Outputs,
                () -> {
                    // we do not want the item to be active when there is multiple stuctures selected
                    return !isMultiplePanelsActive();
                });

        // Popup menu (Hydrogen Computation)
        JMenu hydrogenComputationMenu = popupMenu.registerMenu("Hydrogen Computation");
        popupMenu.registerMenuItem("Compute Hydrogens", hydrogenComputationMenu, this::computeHydrogens);
        popupMenu.registerMenuItem(
                "Configure Protonation of Titratable Residues...", hydrogenComputationMenu, this::openTitratableResiduesConfigurationDialog,
                () -> {
                    // we do not want the item to be active when there is multiple stuctures selected
                    return !isMultiplePanelsActive();
                });

        // Popup menu (Align With)
        popupMenu.addSeparator();
        popupMenu.registerMenuItem("Align With...", this::openAlignmentTopComponent,
                () -> {
                    // we do not want the item to be active when there is multiple stuctures selected
                    return !isMultiplePanelsActive();
                });

        // Popup menu (Select)
        popupMenu.addSeparator();
        JMenu selectMenu = popupMenu.registerMenu("Select");
        popupMenu.registerMenuItem("Amino Acids", selectMenu,
                // runs the selection action
                () -> {
                    runOnThisStructureOrActiveStructures((s) -> {
                        selectionController.select(SelectableStructurePart.AMINO_ACIDS, s);
                    });
                });
        popupMenu.registerMenuItem("Backbone", selectMenu,
                // runs the selection action
                () -> {
                    runOnThisStructureOrActiveStructures((s) -> {
                        selectionController.select(SelectableStructurePart.AMINO_ACIDS, s);
                    });
                });
        popupMenu.registerMenuItem("Benzens", selectMenu,
                // runs the selection action
                () -> {
                    runOnThisStructureOrActiveStructures((s) -> {
                        selectionController.select(SelectableStructurePart.AMINO_ACIDS, s);
                    });
                });
        popupMenu.registerMenuItem("Waters", selectMenu,
                // runs the selection action
                () -> {
                    runOnThisStructureOrActiveStructures((s) -> {
                        selectionController.select(SelectableStructurePart.AMINO_ACIDS, s);
                    });
                });
        popupMenu.registerMenuItem("Ligands", selectMenu,
                // runs the selection action
                () -> {
                    runOnThisStructureOrActiveStructures((s) -> {
                        selectionController.select(SelectableStructurePart.AMINO_ACIDS, s);
                    });
                });
        popupMenu.registerMenuItem("Donors", selectMenu,
                // runs the selection action
                () -> {
                    runOnThisStructureOrActiveStructures((s) -> {
                        selectionController.select(SelectableStructurePart.AMINO_ACIDS, s);
                    });
                });
        popupMenu.registerMenuItem("Acceptors", selectMenu,
                // runs the selection action
                () -> {
                    runOnThisStructureOrActiveStructures((s) -> {
                        selectionController.select(SelectableStructurePart.AMINO_ACIDS, s);
                    });
                });

        // Popup menu (Export)
        popupMenu.addSeparator();
        JMenu exportMenu = popupMenu.registerMenu("Export");
        popupMenu.registerMenuItem("Export to PDB...", exportMenu, this::exportPDBMenuItem);
        popupMenu.registerMenuItem("Export Trajectory to PDB...", exportMenu, this::exportTrajectoryToPDBMenuItem,
                () -> {
                    // we do not want the item to be active when there is multiple stuctures selected nor when the stucture is not dynamic
                    return !isMultiplePanelsActive() && structure.isDynamic();
                });
        popupMenu.registerMenuItem("Export to FASTA...", exportMenu, this::exportFASTAMenuItem);
        popupMenu.registerMenuItem("Export to OBJ...", exportMenu, this::exportOBJMenuItem);
        popupMenu.registerMenuItem("Export to PLY...", exportMenu, this::exportPLYMenuItem);
        popupMenu.registerMenuItem("Export to STL...", exportMenu, this::exportSTLMenuItem);

        // Popup menu (Rename)
        popupMenu.registerMenuItem("Rename...", getIcon("/resources/rename.png"), this::openRenameDialog,
                () -> {
                    // we do not want the item to be active when there is multiple stuctures selected
                    return !isMultiplePanelsActive();
                });

        // Popup menu (Properties)
        popupMenu.registerMenuItem("Properties...", getIcon("/resources/properties.png"), this::openPropertiesTopComponent,
                () -> {
                    // we do not want the item to be active when there is multiple stuctures selected
                    return !isMultiplePanelsActive();
                });

        // Popup menu (Remove)
        popupMenu.addSeparator();
        removeMenu = popupMenu.registerMenu("Remove");
        popupMenu.registerMenuItem("Structure", removeMenu, this::removeStructureMenuItem);
        popupMenu.registerMenuItem("Water Molecules", removeMenu, this::removeWaterResiduesMenuItem);
        popupMenu.registerMenuItem("Hydrogens", removeMenu, this::removeHydrogensMenuItem);
        popupMenu.registerMenuItem("All Tunnels", removeMenu, this::removeTunnelsMenuItem);
        popupMenu.registerMenuItem("Ligands...", removeMenu, this::removeLigandsMenuItem);

        // Refresh (creates) the tunnel result panels. 
        if (tunnelController.hasTunnels(structure)) {
            for (TunnelResult result : tunnelController.getTunnelResults(structure)) {
                refreshTunnelSetPanels(result);
            }
        }
    }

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
     * A helper method that applies a specified action either to the structure corresponding to this panel or to all
     * active structures if the corresponding structure is also active.
     *
     * @param action the action to be applied
     */
    protected void runOnThisStructureOrActiveStructures(Consumer<Structure> action) {
        if (structureController.getActiveStructures().contains(structure)) {
            for (Structure cs : structureController.getActiveStructures()) {
                action.accept(cs);
            }
        } else {
            action.accept(structure);
        }
    }

    /**
     * A helper method that returns the structure corresponding to this panel or to all active structures if the
     * corresponding structure is also active.
     *
     * @return the collection of structures
     */
    protected Collection<Structure> getStructuresToRunActionOn() {
        if (structureController.getActiveStructures().contains(structure)) {
            return structureController.getActiveStructures();
        } else {
            return Collections.singleton(structure);
        }
    }

    /**
     * Initialize a specified render menu item.
     *
     * @param item  the item to initialize
     * @param types the array of rendering types to bind with the specified item
     *
     * @throws IllegalArgumentException if the {@code types} is empty
     */
    protected void setUpRenderMenuItem(JCheckBoxMenuItem item, @NonNull StructureRenderingType... types) {
        Assert.nonEmpty(types, "types");

        for (StructureRenderingType type : types) {
            item.addActionListener((ActionEvent evt) -> {
                if (item.isSelected()) {
                    runOnThisStructureOrActiveStructures(structure1 -> {
                        renderManager.activateStructureRenderingType(structure1, type);
                    });
                } else {
                    runOnThisStructureOrActiveStructures(structure2 -> {
                        renderManager.deactivateStructureRenderingType(structure2, type);
                    });
                }
            });
            renderingMenuItems.put(type, item);
        }
    }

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
     * @param menu the menu action where the item will be added
     * @param text the text for the new menu item
     * @param icon the path to the icon resource
     */
    protected void addFilterMenuItem(@NonNull String text, boolean selected, @NonNull AtomFilter filter, @NonNull JMenu menu) {
        JCheckBoxMenuItem item = popupMenu.registerCheckBoxMenuItem(text, null, selected, menu);
        item.addActionListener(event -> {
            filterManager.setFilterEnabled(structure, filter, !item.isSelected());
        });
    }

    /**
     * Enable or disable the close UI based on a specified value.
     *
     * @param enabled the flag determining if the UI will be enabled or disabled.
     */
    public void setCloseEnabled(boolean enabled) {
        closeButton.setEnabled(enabled);
        removeMenu.setEnabled(enabled);
    }

//==============================================================================
// Methods (UI Actions)
//==============================================================================
    /**
     * Invoked when a user clicks on the {@link #wrapperPanel}.
     * <p>
     * When invoked the corresponding structure or all active structures if there are multiple will be locked/unlocked.
     */
    private void updateLocks() {
        boolean state = !lockSwitch.getState();
        runOnThisStructureOrActiveStructures(structure -> {
            renderManager.setRenderableStructureTransformationLocked(structure, state);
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
            boolean state = !symmetrySwitch.getState();

            Functions.updateStructureSymmetry(structure, state, () -> {
                // Enables GUI again.
                setCloseEnabled(true);
                symmetrySwitch.setEnabled(true);
            });
            symmetrySwitch.updateState(state);
        }
    }

    /**
     * Invoked when a user clicks on the {@link #colorsButton}.
     * <p>
     * When invoked the {@link ColorTopComponent} will be displayed and the structure corresponding to this panel will
     * be selected.
     */
    private void openColorTopComponent() {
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
     * Invoked when a user clicks on the {@link #zoomButton}.
     * <p>
     * When invoked the 3D view will zoom on the structure corresponding to this panel or all active structures if
     * multiple are selected.
     */
    private void centerToStructure() {
        if (structureController.getActiveStructures().size() > 1 && structureController.getActiveStructures().contains(structure)) {
            CenteringUtils.centerStructures(structureController.getActiveStructures());
        } else {
            CenteringUtils.center(structure);
        }
    }

    /**
     * Invoked when a user clicks on the 'Compute Tunnels...' menu item.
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
     * Invoked when a user clicks on the 'Import Tunnels...' menu item.
     * <p>
     * When invoked the user will be presented with a possibility to select and import tunnels from hard disk.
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

    /**
     * Invoked when a user clicks on the 'Import Caver 3 Outputs...' menu item.
     * <p>
     * When invoked the user will be presented with a possibility to select and import results from CAVER algorithm.
     */
    private void importCaver3Outputs() {
        Functions.importCaver3Results(structure);
    }

    /**
     * Invoked when a user clicks on the 'Compute Hydrogens' menu item.
     * <p>
     * When invoked the hydrogen atoms will be computed for the structure corresponding to this panel or all active
     * structures if multiple are selected.
     */
    private void computeHydrogens() {
        Functions.computeHydrogens(getStructuresToRunActionOn());
    }

    /**
     * Invoked when a user clicks on the 'Configure Protonation of Titratable Residues...' menu item.
     * <p>
     * When invoked the {@link TitratableResiduesConfigurationDialog} will be displayed.
     */
    private void openTitratableResiduesConfigurationDialog() {
        TitratableResiduesConfigurationDialog dialog = new TitratableResiduesConfigurationDialog(structure);
        dialog.setVisible(true);
        if (dialog.getReturnStatus() == TitratableResiduesConfigurationDialog.RET_OK) {
            Functions.computeHydrogens(structure, dialog);
        }
    }

    /**
     * Invoked when a user clicks on the 'Align With...' menu item.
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
     * Invoked when a user clicks on the 'Rename...' menu item.
     * <p>
     * When invoked the {@link RenameDialog} will be displayed.
     */
    private void openRenameDialog() {
        RenameDialog dialog = new RenameDialog(WindowManager.getDefault().getMainWindow(), true, "Rename Structure", "resources/rename.png", "New name:");
        dialog.setText(structure.getName());
        dialog.setVisible(true);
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

    /**
     * Invoked when a user clicks on the 'Properties...' menu item.
     * <p>
     * When invoked the {@link StructurePropertiesTopComponent} will be opened.
     */
    private void openPropertiesTopComponent() {
        TopComponent tc = WindowManager.getDefault().findTopComponent(StructurePropertiesTopComponent.UNIQUE_ID);
        if (!tc.isOpened()) {
            tc.open();
        }
        ((StructurePropertiesTopComponent) tc).setStructure(structure);
        tc.requestActive();
    }

    /**
     * Invoked when a user clicks on the 'Export to PDB...' menu item.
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

    /**
     * Invoked when a user clicks on the 'Export Trajectory to PDB...' menu item.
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
            Functions.exportStructureTrajectoryToPDB(structureController.getActiveStructures(), chooser.getSelectedFile());
        }
    }

    /**
     * Invoked when a user clicks on the 'Export to FASTA...' menu item.
     * <p>
     * When invoked the structure will be exported to FASTA file.
     */
    private void exportFASTAMenuItem() {
        try {
            ExportManager.export(new FASTAStructureExporter(), structure);
        } catch (StructureExportException ex) {
            Exceptions.printStackTrace(ex);
        }
    }

    /**
     * Invoked when a user clicks on the 'Export to OBJ...' menu item.
     * <p>
     * When invoked the structure will be exported to OBJ file.
     */
    private void exportOBJMenuItem() {
        Functions.exportStructureSurfaceToOBJ(structure);
    }

    /**
     * Invoked when a user clicks on the 'Export to PLY...' menu item.
     * <p>
     * When invoked the structure will be exported to PLY file.
     */
    private void exportPLYMenuItem() {
        Functions.exportStructureSurfaceToPLY(structure);
    }

    /**
     * Invoked when a user clicks on the 'Export to STL...' menu item.
     * <p>
     * When invoked the structure will be exported to STL file.
     */
    private void exportSTLMenuItem() {
        STLStructureExporterDlg dlg = new STLStructureExporterDlg(null, true);
        dlg.setQualityParameterVisible(false);
        dlg.setVisible(true);

        if (dlg.getDialogResult() == 1) {
            Functions.exportStructureSurfaceToSTL(structure, dlg.getScale());
        }
    }

    /**
     * Invoked when a user clicks on the 'Remove Ligands' menu item.
     * <p>
     * When invoked the ligands within the structure will be removed.
     */
    public void removeLigandsMenuItem() {
        Collection<Structure> structures = getStructuresToRunActionOn();

        RemoveLigandsDialog dialog = new RemoveLigandsDialog(WindowManager.getDefault().getMainWindow(), true, structures);
        dialog.setVisible(true);
        if (dialog.getReturnStatus() == 1) {
            for (Structure structure : structures) {
                Functions.removeLigands(structure, dialog.getIncludedResidueTypeItems(structure));
            }
        }
    }

    /**
     * Invoked when a user clicks on the 'Remove Hydrogens' menu item.
     * <p>
     * When invoked the hydrogen atoms within the structure will be removed.
     */
    public void removeHydrogensMenuItem() {
        Functions.removeHydrogenAtoms(getStructuresToRunActionOn());
    }

    /**
     * Invoked when a user clicks on the 'Remove Water Molecules' menu item.
     * <p>
     * When invoked the water molecules within the structure will be removed.
     */
    public void removeWaterResiduesMenuItem() {
        Functions.removeWaterResidues(getStructuresToRunActionOn());
    }

    /**
     * Invoked when a user clicks on the 'Remove Structure' menu item.
     * <p>
     * When invoked the whole structure will be removed.
     */
    public void removeStructureMenuItem() {
        onPanelClosed();
    }

    /**
     * Invoked when a user clicks on the 'Remove All Tunnels' menu item.
     * <p>
     * When invoked the tunnels within the structure will be removed.
     */
    public void removeTunnelsMenuItem() {
        TunnelController tc = Lookup.getDefault().lookup(TunnelController.class);
        tc.removeTunnelResults(getStructuresToRunActionOn());

        tunnelResultPanels.clear();
        revalidate();
        repaint();
    }

//==============================================================================
// StructureRenderingListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the UI will be updated based on the rendering types that were activated.
     */
    @Override
    public void structureRenderingTypeActivated(StructureRenderingEvent e) {
        if (e.getStructure() == null) {
            if (structureController.isActive(structure)) {
                if (renderingMenuItems.containsKey(e.getRenderingType())) {
                    renderingMenuItems.get(e.getRenderingType()).setSelected(true);
                }
            }
        } else if (e.getStructure() == structure) {
            if (renderingMenuItems.containsKey(e.getRenderingType())) {
                renderingMenuItems.get(e.getRenderingType()).setSelected(true);
            }
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the UI will be updated based on the rendering types that were deactivated.
     */
    @Override
    public void structureRenderingTypeDeactivated(StructureRenderingEvent e) {
        if (e.getStructure() == null) {
            if (structureController.isActive(structure)) {
                if (renderingMenuItems.containsKey(e.getRenderingType())) {
                    renderingMenuItems.get(e.getRenderingType()).setSelected(false);
                }
            }
        } else if (e.getStructure() == structure) {
            if (renderingMenuItems.containsKey(e.getRenderingType())) {
                renderingMenuItems.get(e.getRenderingType()).setSelected(false);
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

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the UI will be updated based on the visibility of the structure.
     */
    @Override
    public void structureVisibilityChanged(StructureRenderingEvent e) {
        if (e.getStructure() == structure) {
            visibleSwitch.updateState(renderManager.getRenderableStructure(e.getStructure()).isVisible());
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the UI will be updated based on the visibility of the structure.
     */
    @Override
    public void structureStateChanged(StructureRenderingEvent e) {
        if (e.getStructure() == structure) {
            lockSwitch.updateState(renderManager.getRenderableStructure(structure).isLocked());
        }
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
     * When invoked the tile and tooltip will be refreshed.
     */
    @Override
    public void structureChanged(StructureEvent e) {
        if (e.getStructure() == structure) {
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
        return structure;
    }

    /**
     * Returns the collection of associated tunnel result panels.
     *
     * @return the tunnel result panels
     */
    public Collection<TunnelResultPanel> getTunnelResultPanels() {
        return Collections.unmodifiableCollection(tunnelResultPanels.values());
    }

    /**
     * Returns the collection of tunnel results associated with this panel.
     *
     * @return the tunnel result panels
     */
    public Collection<TunnelResult> getTunnelResults() {
        return Collections.unmodifiableCollection(this.tunnelResultPanels.keySet());
    }

    /**
     * Returns a tunnel result panel of associated with a specified tunnel result.
     *
     * @param result the tunnel result whose panel is requested
     *
     * @return the tunnel result panels
     */
    public TunnelResultPanel getTunnelResultPanel(TunnelResult result) {
        return tunnelResultPanels.get(result);
    }

    /**
     * Clears border highlights of all tunnel result panels.
     * <p>
     * TODO make generic
     */
    public void clearAllTunnelBorderHighlights() {
        for (StructurePanel panel : structureTopComponent.getStructurePanels()) {
            for (TunnelResultPanel trp : panel.getTunnelResultPanels()) {
                trp.clearBorderHighlights();
            }
        }
    }

    /**
     * Refreshes {@link TunnelResultPanel}s that belong to s specified tunnel result. The old tunnel panel is removed
     * and a new one is created.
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
        renderManager.removeTunnelRenderingListener(tunnelSetPanel);
        tunnelResultPanels.remove(result);
        revalidate();
        repaint();
    }

    /**
     * Removes a tunnel from a tunnel result panel corresponding the a specified tunnel result.
     *
     * @param result the tunnel result identifying a tunnel result panel from which the specified tunnel will be removed
     * @param tunnel the tunnel to remove
     */
    public void removeTunnelPanel(@NonNull TunnelResult result, @NonNull Tunnel tunnel) {
        tunnelResultPanels.get(result).removeTunnel(tunnel);
    }

//==============================================================================
// Generated Code
//==============================================================================
    /**
     * This method is called from within the constructor to initialize the form. WARNING: Do NOT modify this code. The
     * content of this method is always regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 2, 0));
        setLayout(new javax.swing.BoxLayout(this, javax.swing.BoxLayout.Y_AXIS));
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    // End of variables declaration//GEN-END:variables
//==============================================================================
// Deprecated Code
//==============================================================================
//    public void refresResidueSequenceNumbers() {
//        if (!structure.getRemovedResidues().isEmpty()) {
//            int reply = JOptionPane.showConfirmDialog(
//                    null,
//                    "The structure has some removed residues, these residues will be deleted permanently. Do you want to continue?",
//                    "Warning",
//                    JOptionPane.YES_NO_OPTION
//            );
//
//            if (reply == JOptionPane.YES_OPTION) {
//                structure.clearRemovedResidues();
//                structure.refreshResidueSequenceNumbers();
//            }
//        } else {
//            structure.refreshResidueSequenceNumbers();
//        }
//    }
}
