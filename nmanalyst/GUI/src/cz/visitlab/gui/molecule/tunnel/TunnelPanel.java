package cz.visitlab.gui.molecule.tunnel;

import com.caversoft.caverapi.caver2.importexport.Exporter;
import com.caversoft.caverapi.caver2.importexport.PDBTunnelExporter;
import com.caversoft.caverapi.caver2.importexport.PyMolExporter;
import com.caversoft.caverapi.caver2.importexport.TXTExporter;
import com.caversoft.color.Color;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.loader.stl.STLStructureExporterDlg;
import com.caversoft.loader.stl.STLStructureFileFilter;
import com.caversoft.loader.txt.TXTFileFilter;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.color.TunnelColorController;
import com.caversoft.tunnel.color.strategy.TunnelSimpleUniformColoringStrategy;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.util.TunnelUtils;
import cz.caver.asymmetric.renderer.AsymmetricRenderingType;
import cz.caver.gui.functions.Functions;
import cz.caver.gui.utilities.RenameDialog;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.TunnelRenderingType;
import cz.caver.renderer.renderable.RenderableChannelStateListener;
import cz.caver.tunnelgraph.tunnels.GraphTunnelEvent;
import cz.caver.tunnelgraph.tunnels.GraphTunnelListener;
import cz.caver.tunnelgraph.tunnels.TunnelGraphController;
import cz.visitlab.gui.controls.VisibilityDataPanel;
import static cz.visitlab.gui.controls.actions.AdvancedPopupMenu.MenuItemType.MENU_ITEM;
import cz.visitlab.gui.utilities.GUIUtils;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.*;
import javax.swing.filechooser.FileFilter;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.vecmath.Vector4f;
import lombok.NonNull;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 * A tunnel panel which represents and controls a computed tunnel.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:caver@caver.cz">Caver Team</a>
 */
public class TunnelPanel extends VisibilityDataPanel<Tunnel> implements /*GraphListener,*/ GraphTunnelListener, TunnelListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The instance of the tunnel controller.
     */
    protected TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
    /**
     * The instance of the render manager. Note that the listener registration
     * is left to the child classes.
     */
    protected RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
    /**
     * The instance of the graph controller. JB: I believe that we do not need
     * the old graph listener anymore
     */
    //protected final GraphController graphController = Lookup.getDefault().lookup(GraphController.class);
    /**
     * The instance of the tunnel graph controller.
     */
    protected final TunnelGraphController tunnelGraphController = Lookup.getDefault().lookup(TunnelGraphController.class);
    /**
     * The parent tunnel result panel.
     */
    protected final TunnelResultPanel parentTunnelResultPanel;

    /**
     * The label controlling the depiction of the tunnel graph.
     */
    //protected final SwitchableActionButton graphSwitch;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link TunnelPanel}.
     *
     * @param tunnel the tunnel that will be controlled by this panel
     * @param parent the tunnel result parent
     */
    public TunnelPanel(@NonNull Tunnel tunnel, @NonNull TunnelResultPanel parent) {
        super(tunnel, TunnelController.getDefault(), "/resources/channel_subdivision.png", 20, true);

        // Sets the visuals.
        setDefaultBackgroundColor(Color.LIGHT_GRAY);
        setDefaultBorderColor(Color.LIGHT_GRAY);

        // Sets the controled tunnel.
        this.parentTunnelResultPanel = parent;
        parent.registerPanel(this);

        // Registers the listeners.
        tunnelGraphController.addListener(this);
        tunnelController.addTunnelEventListener(this);

        // Adds the vibility state listener.
        renderManager.addTunnelStateListener(tunnel, new RenderableChannelStateListener() {
            @Override
            public void visibleChanged(boolean visible) {
                visibleSwitch.updateState(visible);
                parentTunnelResultPanel.getVisibleSwitch().updateState(parentTunnelResultPanel.hasVisibleTunnels());
            }
        });

        // graphSwitch
        /*        graphSwitch = registerSwitchableActionButton(
        "", "Hide graph", GUIUtils.getIcon("/resources/graph_on.png"),
        "", "Show graph", GUIUtils.getIcon("/resources/graph_off.png"),
        ControlsLocation.RIGHT_CONTROLLS_START, this::openGraph
        );
        graphSwitch.updateState(false);*/
        // colorSwitch
        registerColorActionButton("Set color for " + tunnel.toString(), "Color", ControlsLocation.RIGHT_CONTROLLS_START, Lookup.getDefault().lookup(TunnelColorController.class),
                () -> {
                    return TunnelUtils.getColor(tunnel);
                }, this::applyColor);

        // visualizationMenu
        TunnelRenderActionMenu visualizationMenu = new TunnelRenderActionMenu(this);
        addControls(visualizationMenu, ControlsLocation.RIGHT_CONTROLLS_START);
        visualizationMenu.setUpRenderMenuItem("Points", GUIUtils.getIcon("/resources/tunnel_points.png"), TunnelRenderingType.TUNNEL_DOTS);
        visualizationMenu.setUpRenderMenuItem("Centerline", GUIUtils.getIcon("/resources/channel_centerline.png"), TunnelRenderingType.TUNNEL_CENTERLINE);
        visualizationMenu.setUpRenderMenuItem("Spheres", GUIUtils.getIcon("/resources/channel_spheres.png"), TunnelRenderingType.TUNNEL_SPHERES);
        visualizationMenu.setUpRenderMenuItem("Detailed Surface", GUIUtils.getIcon("/resources/tunnel_detailed_surface.png"), TunnelRenderingType.TUNNEL_DETAILED_SURFACE);
        visualizationMenu.setUpRenderMenuItem("Asymmetric Surface", GUIUtils.getIcon("/resources/channel_subdivision.png"), () -> {
            // we do not want this to be active on pores or 
            // if multiple tunnels are selected and the tunnel controled by this panel is one of them
            return !tunnel.isPore() && (tunnelController.getActiveDataItemsCount() < 2 || !tunnelController.isActive(tunnel));
        }, AsymmetricRenderingType.TUNNEL_ASYMMETRIC);

        // Popup Menu (Export)
        popupMenu.add(MENU_ITEM, "Export " + this.controlledDataItem.getName(), this::export);

        // Popup Menu (Export)
        popupMenu.addSeparator();
        popupMenu.add(MENU_ITEM, "Rename...", GUIUtils.getIcon("/resources/rename.png"), this::openRenameDialog);

        // Popup Menu (Remove)
        popupMenu.addSeparator();
        popupMenu.add(MENU_ITEM, "Remove ", this::onPanelClosed);
    }

//==============================================================================
// AbstractDataPanel
//==============================================================================   
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the tunnel corresponding to this panel will be removed.
     */
    @Override
    public void onPanelClosed() {
        Map<Integer, Tunnel> tunnelsToRemove = new HashMap<>();

        if (tunnelController.getActiveDataItemsCount() > 0 && tunnelController.isActive(controlledDataItem)) {
            if (parentTunnelResultPanel.getControlledDataItem().hasAllTunnelsActive()) {
                tunnelController.removeTunnelResult(parentTunnelResultPanel.getStructure(), parentTunnelResultPanel.getControlledDataItem());
            }
            List<Tunnel> tunnels = new ArrayList<>(tunnelController.getActiveDataItems());

            for (int i = tunnels.size() - 1; i >= 0; i--) {
                Tunnel t = tunnels.get(i);
                // remove only tunnels within the same result
                if (controlledDataItem.getTunnelResult().equals(t.getTunnelResult())) {
                    tunnelsToRemove.put(t.getPriority(), t);
                }
            }
        } else {
            tunnelsToRemove.put(controlledDataItem.getPriority(), controlledDataItem);
        }

        // find merged tunnels if exist and remove them if necessary
        for (Tunnel merged : controlledDataItem.getTunnelResult().getMergedTunnels()) {
            boolean remove = false;
            for (Integer priority : merged.getMergedTunnelsPriorities()) {
                if (tunnelsToRemove.containsKey(priority)) {
                    if (remove || Dialogs.removeMergedTunnelConfirmation(controlledDataItem.getTunnelResult().getTunnelByPriority(priority).toString(), merged.toString())) {
                        tunnelsToRemove.put(merged.getPriority(), merged);
                        remove = true;
                    } else {
                        tunnelsToRemove.remove(priority);
                    }
                }
            }
        }

        // removes all tunnels
        for (Tunnel tunnel : tunnelsToRemove.values()) {
            tunnelController.removeTunnel(tunnel);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * The method returns the name of the corresponding tunnel.
     */
    @Override
    protected String getTitle() {
        return controlledDataItem.getName();
    }

    /**
     * {@inheritDoc}
     * <p>
     * The method returns the tool tip of the corresponding tunnel.
     */
    @Override
    protected String getToolTip() {
        // the local variable tunnelController may not be initialized yet when this is called from the super constructor
        return TunnelController.getDefault().getToolTipText(controlledDataItem);
    }

//==============================================================================
// ActivatableDataPanel
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the method also activates the merge action if available.
     */
    @Override
    protected void wrapperPanelMousePressedMy(MouseEvent evt) {
        super.wrapperPanelMousePressedMy(evt);

//        if (evt.getButton() == MouseEvent.BUTTON3) {
//            String tooltipMessage = isMergeAvailable();
//            if (tooltipMessage == null || tooltipMessage.isEmpty()) {
//                mergeMenuItem.setEnabled(true);
//            } else {
//                mergeMenuItem.setEnabled(false);
//                mergeMenuItem.setToolTipText(tooltipMessage);
//            }
//        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the corresponding tunnel (and potentially some other
     * tunnels) will be deactivated according to the specified rules.
     */
    @Override
    public void activateImpl(ActivationRules rules) {
        switch (rules) {
            case ACTIVATE_THIS_AND_KEEP_REST:
                tunnelController.addActiveTunnel(controlledDataItem);
                break;
            case ACTIVATE_ALL_FROM_LAST_TO_THIS:
                List<Tunnel> tunnelsToActivate = tunnelController.getTunnelsToActivate(controlledDataItem);
                if (tunnelsToActivate != null) {
                    tunnelController.addActiveTunnels(tunnelsToActivate);
                }
                break;
            case ACTIVATE_THIS_AND_DEACTIVATE_REST:
                tunnelController.setActiveTunnel(controlledDataItem);
                break;
            case UI_UPDATE_ONLY:
                // do nothing
                break;
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the corresponding tunnel (and potentially some other
     * tunnels) will be deactivated according to the specified rules.
     */
    @Override
    public void deactivateImpl(DeactivationRules rules) {
        switch (rules) {
            case DEACTIVATE_THIS_AND_KEEP_REST:
                tunnelController.removeActiveTunnel(controlledDataItem);
                break;
            case KEEP_THIS_DEACTIVATE_REST:
                tunnelController.setActiveTunnel(controlledDataItem);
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
     * When invoked the visibility of the tunnel corresponding to this panel
     * will be updated.
     */
    @Override
    protected void visibleSwitchMousePressed() {
        boolean state = visibleSwitch.getState();
        if (tunnelController.isActive(controlledDataItem)) {
            for (Tunnel t : tunnelController.getActiveDataItems()) {
                renderManager.setRenderableTunnelVisible(t, state);
            }
        } else {
            renderManager.setRenderableTunnelVisible(controlledDataItem, state);
        }
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Checks if the graph is activated for this panel.
     *
     * @return {@code true} if the graph is on; {@code false} otherwise
     */
    /*    public boolean isGraphOn() {
    return graphSwitch.getState();
    }*/
//==============================================================================
// Methods (UI Actions)
//==============================================================================    
    /**
     * Invoked when a user clicks on the {@link #graphSwitch}.
     * <p>
     * When invoked the method adds the corresponding tunnel or all active
     * tunnels to the graph.
     */
    /*    protected void openGraph() {
    boolean state = graphSwitch.getState();
    if (tunnelController.isActive(controlledDataItem)) {
    StructureTopComponent tc = (StructureTopComponent) WindowManager.getDefault().findTopComponent(StructureTopComponent.UNIQUE_ID);
    Tunnel foreignTunnel = null;
    for (Tunnel t : tunnelController.getActiveDataItems()) {
    if (t.getStructure() == controlledDataItem.getStructure()) {
    TunnelPanel tp = tc.getStructurePanel(t.getStructure()).getTunnelResultPanel(t.getTunnelResult()).getTunnelPanel(t);
    tp.showGraph(state);
    } else {
    foreignTunnel = t;
    }
    }
    if (foreignTunnel != null) {
    TunnelPanel ftp = tc.getStructurePanel(foreignTunnel.getStructure()).getTunnelResultPanel(foreignTunnel.getTunnelResult()).getTunnelPanel(foreignTunnel);
    ftp.showGraph(state);
    }
    } else {
    this.showGraph(state);
    }
    }*/
    /**
     * Shows or hides the graph for a tunnel corresponding to this panel.
     *
     * @param visibility if {@code true} the graph will be shown, if
     * {@code false} the graph will be hidden
     *
     * @return {@code true} if the action succeeded; {@code false} otherwise
     */
    /*public boolean showGraph(boolean visibility) {
    if (!prepareGraph()) {
    return false;
    }
    // If graph wasn't already active and we want it to be, send request.
    if (!graphSwitch.getState() && visibility) {
    if (tunnelGraphController != null) {
    // TODO ensure call on EDT, remove invoke
    WindowManager.getDefault().invokeWhenUIReady(() -> {
    TopComponent tgtc = WindowManager.getDefault().findTopComponent("TunnelGraphTopComponent");
    if (!tgtc.isOpened()) {
    tgtc.open();
    }
    tgtc.requestActive();
    });
    }
    }
    
    if (visibility) {
    if (tunnelGraphController != null) {
    tunnelGraphController.addTunnel(controlledDataItem.getStructure(), controlledDataItem);
    }
    // JB: we do not need the old graph listener anymore
    //graphController.addTunnel(tunnel);
    } else {
    if (tunnelGraphController != null) {
    tunnelGraphController.removeTunnel(controlledDataItem);
    }
    // JB: we do not need the old graph listener anymore
    //graphController.removeTunnel(tunnel);
    }
    parentTunnelResultPanel.updateGraphUI();
    return true;
    }*/
    /**
     * Check whether the new tunnel belongs to same structure as the ones
     * already in graph and if not a message dialog suggesting to use Freeze is
     * depicted.
     *
     * @return {@code true} if the check succeeds; {@code false} otherwise
     */
    private boolean prepareGraph() {
        Structure structure = tunnelGraphController.getCurrentStruture();
        if (structure == null || structure == parentTunnelResultPanel.getStructure()) {
            return true;
        }
        JOptionPane.showMessageDialog(null,
                "Tip: For comparsion of tunnels from different structures use the Freeze button.",
                "Information", JOptionPane.INFORMATION_MESSAGE);
        return false;
    }

    /**
     * Applies a specified color either to the tunnel corresponding to this
     * panel or to all active data items if the tunnel corresponding to this
     * panel is also active
     *
     * @param color the color that will be applied
     */
    public void applyColor(Color color) {
        runOnThisOrAllActive((t) -> {
            applyColorImpl(color, t);
        });
    }

    /**
     * Applies a specified color to the corresponding tunnel.
     *
     * @param color the color that will be applied
     * @param tunnel the tunnel to which the color will be applied
     */
    protected void applyColorImpl(Color color, Tunnel tunnel) {
        TunnelColorController tunnelColorController = Lookup.getDefault().lookup(TunnelColorController.class);

        ColoringStrategy uniform = tunnelColorController.getColoringStrategy(
                TunnelColorController.getDefault().UNIFORM_COLORING_TYPE,
                TunnelSimpleUniformColoringStrategy.NAME);

        if (tunnelController.isActive(tunnel)) {
            tunnelColorController.applyColoringStrategy(uniform);
            for (Tunnel t : tunnelController.getActiveDataItems()) {
                tunnelColorController.setColoringStrategy(uniform, t);
                tunnelColorController.setColor(t, TunnelColorController.getDefault().UNIFORM_COLORING_TYPE, t.getId(), color);
            }
        } else {
            tunnelColorController.setColoringStrategy(uniform, tunnel);
            tunnelColorController.setColor(tunnel, TunnelColorController.getDefault().UNIFORM_COLORING_TYPE, tunnel.getId(), color);
        }
    }

    /**
     * Invoked when a user clicks on the 'Export' popup menu item.
     * <p>
     * When invoked the method exports the tunnel to a selected file format.
     */
    protected void export() throws IOException {
        Structure structure = this.parentTunnelResultPanel.getStructure();

        String filename = structure.getName() + "_" + this.controlledDataItem.getName().replace(" ", "");

        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(filename));

        FileNameExtensionFilter pdbFilter = new FileNameExtensionFilter("PDB - protein databank file (*.pdb)", "pdb");
        chooser.addChoosableFileFilter(pdbFilter);
        FileNameExtensionFilter pyMolFilter = new FileNameExtensionFilter("PyMol - PyMol scripts (*.py)", "py");
        chooser.addChoosableFileFilter(pyMolFilter);
        FileFilter txtFilter = new TXTFileFilter().asChooserFilter();
        chooser.addChoosableFileFilter(txtFilter);
        FileFilter stlFilter = new STLStructureFileFilter().asChooserFilter();
        chooser.addChoosableFileFilter(stlFilter);

        chooser.setFileFilter(pdbFilter);

        if (chooser.showDialog(this, "Export") == JFileChooser.APPROVE_OPTION) {
            if ((chooser.getCurrentDirectory().isDirectory()) && (chooser.getCurrentDirectory().canWrite())) {
                FileFilter filter = chooser.getFileFilter();
                File selectedFile = chooser.getSelectedFile();

                String extension;
                if (filter.equals(pyMolFilter)) {
                    extension = "py";
                } else if (filter.equals(txtFilter)) {
                    extension = "txt";
                } else if (filter.equals(stlFilter)) {
                    extension = "stl";
                } else {
                    extension = "pdb";
                }

                if (!selectedFile.getName().contains(".")) {
                    selectedFile = new File(selectedFile.getAbsoluteFile() + "." + extension);
                }

                if (FileUtilities.rewriteFileConfirm(selectedFile)) {
                    filename = chooser.getSelectedFile().getAbsolutePath();

                    if (!chooser.getSelectedFile().getAbsolutePath().endsWith(extension)) {
                        filename += "." + extension;
                    }

                    File file = new File(filename);

                    if (!file.exists()) {
                        file.createNewFile();
                    }

                    int currSnap = this.controlledDataItem.getStructure().getCurrentKeyframe();

                    Exporter exporter = null;
                    if (chooser.getSelectedFile().getName().contains(".py") || chooser.getFileFilter().equals(pyMolFilter)) {
                        exporter = new PyMolExporter(file);

                        ((PyMolExporter) exporter).exportChannel(this.controlledDataItem.getTunnelSnapshotById(currSnap));

                    } else if (chooser.getSelectedFile().getName().contains(".txt") || chooser.getFileFilter().equals(txtFilter)) {
                        exporter = new TXTExporter(file);

                        TunnelResult result = this.parentTunnelResultPanel.getControlledDataItem();

                        ((TXTExporter) exporter).exportStatic(this.controlledDataItem, this.controlledDataItem.getStructure(), result.getIncludedItems(), result.getBindingSite().getPosition());
                    } else if (chooser.getSelectedFile().getName().contains(".stl") || chooser.getFileFilter().equals(stlFilter)) {
                        List<Vector4f> spheres = this.controlledDataItem.getTunnelSnapshots().get(0).getSpheres();

                        STLStructureExporterDlg dlg = new STLStructureExporterDlg(null, true);
                        dlg.setVisible(true);

                        if (dlg.getDialogResult() == 1) {
                            Functions.exportTunnelSurfaceToSTL(file, this.controlledDataItem.getStructure(), spheres, dlg.getScale());
                        }
                    } else if (chooser.getSelectedFile().getName().contains(".pdb") || chooser.getFileFilter().equals(pdbFilter)) {
                        exporter = new PDBTunnelExporter(file);
                        ((PDBTunnelExporter) exporter).saveToFile(this.controlledDataItem);
                    }

                    if (exporter != null) {
                        exporter.close();
                    }
                }
            }
        }
    }

    /**
     * Invoked when a user clicks on the 'Rename' popup menu item.
     * <p>
     * When invoked the {@link RenameDialog} will be shown.
     */
    protected void openRenameDialog() {
        RenameDialog dialog = new RenameDialog(WindowManager.getDefault().getMainWindow(), true, "Rename Tunnel", "resources/rename.png", "New name:");
        dialog.setText(controlledDataItem.getName());
        dialog.setVisible(true);
        if (dialog.getReturnStatus() == 1) {
            if (isValidTunnelName(dialog.getText())) {
                controlledDataItem.setName(dialog.getText());
                tunnelController.fireActiveTunnelsChangedEvent(controlledDataItem.getTunnelResult(), controlledDataItem);
            } else {
                Dialogs.tunnelWithTheSameNameAlreadyExists(dialog.getText());
            }
        }
    }

    /**
     * Checks if a tunnel with the same name within the result already exists.
     *
     * @param name the name to check
     *
     * @return {@code true} if the name is already used; {@code false} otherwise
     */
    protected boolean isValidTunnelName(String name) {
        for (Tunnel t : controlledDataItem.getTunnelResult().getTunnels()) {
            if (t.getName().toLowerCase().equals(name.toLowerCase())) {
                return false;
            }
        }

        return true;
    }

//==============================================================================
// TunnelListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the panel will be activated or deactivated depending on the
     * current state of the corresponding tunnel.
     */
    @Override
    public void activeTunnelsChanged(TunnelEvent e) {
        if (tunnelController.isActive(controlledDataItem)) {
            activate(ActivationRules.UI_UPDATE_ONLY);
        } else {
            deactivate(DeactivationRules.UI_UPDATE_ONLY);
        }
        refreshTitleAndToolTip();
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void refreshTunnelResultEvent(TunnelEvent e) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void tunnelResultAdded(TunnelEvent e) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked and the removed tunnel result is the one of this panel, the panel is released from the controllers.
     */
    @Override
    public void tunnelResultRemoved(TunnelEvent e) {
        if (controlledDataItem.getTunnelResult() == e.getTunnelResult()) {
            releaseFromControllers();
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked and the removed tunnel is the one of this panel, the panel is released from the controllers.
     */
    @Override
    public void tunnelRemoved(TunnelEvent e) {
        if (controlledDataItem == e.getTunnel()) {
            releaseFromControllers();
        }
    }

    /**
     * Releases this panel from the controllers it registered with in its constructor: its color swatch, and the panel
     * itself as a tunnel listener and as a tunnel graph listener. The controllers never release a listener by
     * themselves, so otherwise they keep every removed panel, and through it its tunnel and its structure, for the
     * whole session. TunnelController tolerates a listener that unregisters itself while it is being notified. A panel
     * built without its constructor (as in the unit tests) may have no controllers to leave.
     */
    private void releaseFromControllers() {
        disposeColorActionButtons();
        if (tunnelController != null) {
            tunnelController.removeTunnelEventListener(this);
        }
        if (tunnelGraphController != null) {
            tunnelGraphController.removeListener(this);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void activeTunnelSetsChanged() {
    }

//==============================================================================
// GraphTunnelListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked {@link graphSwitch} will be activated.
     */
    @Override
    public void tunnelAdded(GraphTunnelEvent event) {
        /*        if (event.getTunnel() == controlledDataItem) {
        graphSwitch.updateState(true);
        }*/
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked {@link graphSwitch} will be deactivated.
     */
    @Override
    public void tunnelRemoved(GraphTunnelEvent event) {
        /*        if (event.getTunnel() == controlledDataItem) {
        graphSwitch.updateState(false);
        }*/
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void tunnelChanged(GraphTunnelEvent event) {
    }

//==============================================================================
// Deprecated Code
//==============================================================================
//    @Override
//    public void tunnelsAddedToGraph(List<Tunnel> tunnels) {
//        if (tunnels.contains(tunnel)) {
//            graphSwitch.updateState(true);
//        }
//    }
//
//    @Override
//    public void tunnelsRemovedFromGraph(List<Tunnel> tunnels) {
//        if (tunnels.contains(tunnel)) {
//            graphSwitch.updateState(false);
//        }
//    }
//    
//    public void setSelected(boolean selected) {
//        this.selected = selected;
//        channelPanel.setBackground(selected ? Color.LIGHT_ORANGE_BACKGROUND : Color.LIGHT_GRAY);
//        closeButton.setBackground(selected ? Color.LIGHT_ORANGE_BACKGROUND : Color.LIGHT_GRAY);
//        // xjurc - never visible (bug), but caused slowness when removing hundreds of tunnel
//        parentTunnelSetPanel.getParentStructurePanel().clearAllTunnelBorderHighlights();
//    }
//    
//    private void highlightPanel() {
//        // xjurc - never visible (bug), but could cause slowness (see above)
//        // parentTunnelSetPanel.getParentStructurePanel().clearAllTunnelBorderHighlights();
//        toggleBorderHighlight(true);
//    }
//
//    private void propertiesActionPerformed(java.awt.event.ActionEvent evt) {
//        ChannelInfoDialog dialog = new ChannelInfoDialog(WindowManager.getDefault().getMainWindow(), this.parentTunnelResultPanel.getStructure());
//        dialog.setChannel(this.controlledDataItem.getTunnelSnapshotById(0));
//        dialog.setVisible(true);
//    }
//
//    private void mergeActionPerformed(java.awt.event.ActionEvent evt) {
//        List<Tunnel> tunnels = new ArrayList<>(tunnelController.getActiveDataItems());
//
//        Tunnel mergedTunnel = TunnelMerger.merge(tunnels.get(0), tunnels.get(1));
//
//        if (mergedTunnel != null) {
//            Caver3Params params = tunnelController.getParams(tunnel.getTunnelResult());
//            //tunnelController.removeTunnelResult(tunnel.getStructure(), tunnel.getTunnelResult());
//            //tunnelController.addTunnelResult(tunnel.getStructure(), tunnel.getTunnelResult(), params);
//            tunnelController.refreshTunnelResult(tunnel.getStructure(), tunnel.getTunnelResult(), params);
//
//            RenderingRefresher.requestRefresh();
//        }
//    }
//    
//    public String isMergeAvailable() {
//        Set<TunnelResult> results = new HashSet<>();
//        Set<Tunnel> tunnels = tunnelController.getActiveDataItems();
//
//        for (Tunnel t : tunnels) {
//            results.add(t.getTunnelResult());
//        }
//
//        for (Tunnel t : tunnels) {
//            if (t.isMerged()) {
//                return "Tunnels cannot be merged! A tunnel created by merging cannot be merged again.";
//            }
//        }
//
//        if (results.size() > 1) {
//            return "Tunnels cannot be merged! Only tunnels from within one set can be merged.";
//        }
//
//        if (tunnels.size() != 2) {
//            return "You have to select exactly two tunnels.";
//        }
//
//        return "";
//    }
}
