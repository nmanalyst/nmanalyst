package cz.visitlab.gui.molecule.tunnel;

import com.caversoft.caverapi.caver3.api.Caver3;
import com.caversoft.caverapi.caver3.api.Caver3CalculationSettingsBuilder;
import com.caversoft.caverapi.caver3.api.Caver3Params;
import com.caversoft.color.Color;
import cz.visitlab.color.gui.ColorChooser;
import com.caversoft.color.gui.ColorableComponent;
import com.caversoft.statistics.StatisticsFunctions;
import com.caversoft.statistics.gui.Dialogs;
import com.caversoft.statistics.gui.StatisticsTopComponent;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.util.TunnelUtils;
import cz.caver.gui.settings.SettingsDialog;
import cz.visitlab.gui.molecule.structure.StructurePanel;
import cz.visitlab.gui.utilities.GUIUtils;
import cz.caver.gui.utilities.RenameDialog;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.TunnelRenderingType;
import cz.visitlab.gui.controls.AbstractDataPanel;
import cz.visitlab.gui.controls.ActivatableDataPanel.ActivationRules;
import static cz.visitlab.gui.controls.ActivatableDataPanel.ActivationRules.ACTIVATE_ALL_FROM_LAST_TO_THIS;
import static cz.visitlab.gui.controls.ActivatableDataPanel.ActivationRules.ACTIVATE_THIS_AND_DEACTIVATE_REST;
import static cz.visitlab.gui.controls.ActivatableDataPanel.ActivationRules.ACTIVATE_THIS_AND_KEEP_REST;
import static cz.visitlab.gui.controls.ActivatableDataPanel.ActivationRules.UI_UPDATE_ONLY;
import cz.visitlab.gui.controls.ActivatableDataPanel.DeactivationRules;
import static cz.visitlab.gui.controls.ActivatableDataPanel.DeactivationRules.DEACTIVATE_THIS_AND_KEEP_REST;
import static cz.visitlab.gui.controls.ActivatableDataPanel.DeactivationRules.KEEP_THIS_DEACTIVATE_REST;
import cz.visitlab.gui.controls.FoldableDataPanel;
import static cz.visitlab.gui.controls.actions.AdvancedPopupMenu.MenuItemType.MENU_ITEM;
import static cz.visitlab.gui.controls.actions.AdvancedPopupMenu.MenuItemType.SUB_MENU;
import cz.visitlab.gui.controls.actions.SwitchableActionButton;
import java.awt.Component;
import java.io.File;
import java.text.DecimalFormat;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.*;
import lombok.NonNull;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 * A controlledDataItem panel representing and controlling a tunnel result computed for single structure and binding
 * site.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:caver@caver.cz">Caver Team</a>
 */
public class TunnelResultPanel extends FoldableDataPanel<TunnelResult> implements ColorableComponent, TunnelListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The instance of the tunnel controller.
     */
    protected TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
    /**
     * The instance of the render manager. Note that the listener registration is left to the child classes.
     */
    protected RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
    /**
     * The label controlling the depiction of the tunnel graphs.
     */
    protected final SwitchableActionButton graphSwitch;
    /**
     * The parent structure panel.
     */
    private StructurePanel parentStructurePanel;
    /**
     * The map of tunnels and their respective tunnel panels.
     */
    private Map<Tunnel, TunnelPanel> tunnelPanels = new HashMap<>();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link TunnelResultPanel}.
     *
     * @param structure    the corresponding structure
     * @param tunnelResult the tunnel result that will be controlled by this panel
     * @param parent       the parent structure panel
     */
    public TunnelResultPanel(@NonNull Structure structure, @NonNull TunnelResult tunnelResult, @NonNull StructurePanel parent) {
        super(tunnelResult, TunnelResultActivityController.getDefault(), null, 20, false);

        // Sets the visuals.
        setDefaultBackgroundColor(Color.MEDIUM_GRAY);
        setDefaultBorderColor(Color.MEDIUM_GRAY);

        // Sets the parent structure panel.
        updateDescriptionLabel();
        this.parentStructurePanel = parent;

        // Creates the corresponding tunnel panels.
        tunnelResult.getTunnels().forEach(t -> {
            addTunnelPanel(t);
        });

        // graphSwitch
        graphSwitch = registerSwitchableActionButton(
                "", "Hide graph", GUIUtils.getIcon("/resources/graph_on.png"),
                "", "Show graph", GUIUtils.getIcon("/resources/graph_off.png"),
                ControlsLocation.RIGHT_CONTROLLS_START, this::updateChildGraphs
        );
        graphSwitch.updateState(false);

        // color settings
        registerActionButton("", "Color", GUIUtils.getIcon("/resources/colors.png"), ControlsLocation.RIGHT_CONTROLLS_START, this::showColorChooser);

        // visualizationMenu
        TunnelRenderActionMenu visualizationMenu = new TunnelRenderActionMenu(this);
        addControls(visualizationMenu, ControlsLocation.RIGHT_CONTROLLS_START);
        visualizationMenu.setUpRenderMenuItem("Points", GUIUtils.getIcon("/resources/tunnel_points.png"), TunnelRenderingType.TUNNEL_DOTS);
        visualizationMenu.setUpRenderMenuItem("Centerline", GUIUtils.getIcon("/resources/channel_centerline.png"), TunnelRenderingType.TUNNEL_CENTERLINE);
        visualizationMenu.setUpRenderMenuItem("Spheres", GUIUtils.getIcon("/resources/channel_spheres.png"), TunnelRenderingType.TUNNEL_SPHERES);

        // Popup Menu (Rename)
        popupMenu.add(MENU_ITEM, "Rename...", GUIUtils.getIcon("/resources/rename.png"), this::openRenameDialog);

        // Popup Menu (Export)
        popupMenu.addSeparator();
        popupMenu.add(MENU_ITEM, "Settings", this::showConfigFile);

        // Popup Menu (Statistics)
        JMenu statisticsMenu = (JMenu) popupMenu.add(SUB_MENU, "Statistics");
        popupMenu.add(MENU_ITEM, "Overview", statisticsMenu, this::showOverviewStatistics);
        popupMenu.add(MENU_ITEM, "Residues", statisticsMenu, this::showResiduesStatistics);
        popupMenu.add(MENU_ITEM, "Bottlenecks", statisticsMenu, this::showBottleneckStatistics);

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
     * When invoked the tunnel result corresponding to this panel will be removed.
     */
    @Override
    public void onPanelClosed() {
        // try to ask whether to remove
        boolean remove = GUIUtils.tryShowAskRemoveDialog("Do you really want to remove the tunnel computation result?");
        if (remove) {
            tunnelController.removeTunnelResult(getStructure(), controlledDataItem);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * The method returns the name of the corresponding tunnel result.
     */
    @Override
    protected String getTitle() {
        return controlledDataItem.getName();
    }

    /**
     * {@inheritDoc}
     * <p>
     * The method returns the tool tip of the corresponding tunnel result.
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
     * This method directly tests the number of active panels in the parent structure panel.
     */
    @Override
    protected boolean isMultipleDataItemsActive() {
        return parentStructurePanel.computeActiveTunnelResultPanelsCount() > 1;
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the corresponding tunnel result (and potentially some other tunnel results) will be deactivated
     * according to the specified rules.
     */
    @Override
    public void activateImpl(ActivationRules rules) {
        switch (rules) {
            case ACTIVATE_THIS_AND_KEEP_REST:
                tunnelController.addActiveTunnels(controlledDataItem);
                break;
            case ACTIVATE_ALL_FROM_LAST_TO_THIS:
                // TODO: move the function from tunnel controller
                List<TunnelResult> tunnelResultsToActivate = tunnelController.getTunnelsToActivate(controlledDataItem);
                if (tunnelResultsToActivate != null) {
                    for (TunnelResult res : tunnelResultsToActivate) {
                        tunnelController.addActiveTunnels(res);
                    }
                }
                break;
            case ACTIVATE_THIS_AND_DEACTIVATE_REST:
                tunnelController.setActiveTunnels(controlledDataItem);
                break;
            case UI_UPDATE_ONLY:
                // do nothing
                break;
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the corresponding tunnel result (and potentially some other tunnel results) will be deactivated
     * according to the specified rules.
     */
    @Override
    public void deactivateImpl(DeactivationRules rules) {
        switch (rules) {
            case DEACTIVATE_THIS_AND_KEEP_REST:
                tunnelController.removeActiveTunnels(controlledDataItem);
                break;
            case KEEP_THIS_DEACTIVATE_REST:
                tunnelController.setActiveTunnels(controlledDataItem);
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
     * When invoked the visibility of the tunnel result corresponding to this panel will be updated.
     */
    @Override
    protected void visibleSwitchMousePressed() {
        boolean hasVisibleTunnels = hasVisibleTunnels();

        renderManager.setRenderableTunnelResultVisible(controlledDataItem, !hasVisibleTunnels);
        visibleSwitch.updateState(!hasVisibleTunnels);
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Adds a new tunnel panel for a specified tunnel.
     *
     * @param tunnel the tunnel for which a panel will be added
     */
    private void addTunnelPanel(Tunnel tunnel) {
        TunnelPanel tp = new TunnelPanel(tunnel, this); // constructor automaticaly adds the panel component
        tunnelPanels.put(tunnel, tp);

    }

    /**
     * Removes a tunnel panel for a specified tunnel.
     *
     * @param tunnel the tunnel for which a panel will be removed
     */
    public void removeTunnel(Tunnel tunnel) {
        TunnelPanel tunnelPanel = tunnelPanels.get(tunnel);
        //tunnelController.removeTunnelEventListener(tunnelPanel);
        if (tunnelPanel != null) {
            // TODO
            //renderManager.removeTunnelRenderingListener(tunnelPanel);
            unregisterPanel(tunnelPanel);
            tunnelPanels.remove(tunnel);
            revalidate();
            repaint();
        }
    }

    /**
     * Refreshes the 'active' state of the active tunnels.
     */
    public void refreshActiveTunnels() {
        if (controlledDataItem.hasAllTunnelsActive()) {
            activate(ActivationRules.UI_UPDATE_ONLY);
            // all tunnel panels are activated
            for (TunnelPanel chp : tunnelPanels.values()) {
                chp.activate(ActivationRules.UI_UPDATE_ONLY);
                chp.refreshTitleAndToolTip();
            }
        } else {
            deactivate(DeactivationRules.UI_UPDATE_ONLY);
            // all panels for currently active channels are activated
            for (Tunnel t : controlledDataItem.getTunnels()) {
                if (tunnelPanels.get(t) == null) {
                    continue;
                }

                if (tunnelController.isActive(t)) {
                    tunnelPanels.get(t).activate(ActivationRules.UI_UPDATE_ONLY);
                } else {
                    tunnelPanels.get(t).deactivate(DeactivationRules.UI_UPDATE_ONLY);
                }
                tunnelPanels.get(t).refreshTitleAndToolTip();
            }
        }
    }

    /**
     * Checks if the tunnel result corresponding to this panel has any visible tunnels.
     *
     * @return {@code true} if tunnel result has any visible tunnels; {@code false} if there are no visible tunnels
     */
    public boolean hasVisibleTunnels() {
        for (TunnelPanel tunnelPanel : tunnelPanels.values()) {
            if (tunnelPanel.getVisibleSwitch().getState()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Updates the text of the description label.
     */
    public void updateDescriptionLabel() {
        String probeRadius = "";
        String clusteringThresh = "";

        if (controlledDataItem.getCaver3SettingsData() != null) {
            Caver3Params params = Caver3CalculationSettingsBuilder.convert(Caver3CalculationSettingsBuilder.read(controlledDataItem.getCaver3SettingsData()));

            DecimalFormat df = new DecimalFormat("#0.0");
            probeRadius = "pr " + df.format(params.getMinProbeRadius());
            clusteringThresh = " ct " + df.format(params.getClusteringThreshold());
        }

        descriptionLabel.setText(probeRadius + clusteringThresh);
    }

    /**
     * Updates the {@link #graphSwitch} based on the number of currently depicted graphs in the result.
     */
    public void updateGraphUI() {
        boolean allGraphs = true;
        for (TunnelPanel tp : tunnelPanels.values()) {
            if (!tp.isGraphOn()) {
                allGraphs = false;
                break;
            }
        }
        graphSwitch.updateState(allGraphs);
    }

//==============================================================================
// Methods (UI Actions)
//==============================================================================
    /**
     * Invoked when a user clicks on the 'Rename' popup menu item.
     * <p>
     * When invoked the {@link RenameDialog} will be shown.
     */
    private void openRenameDialog() {
        RenameDialog dialog = new RenameDialog(WindowManager.getDefault().getMainWindow(), true, "Rename Tunnel Result", "resources/rename.png", "New name:");
        dialog.setText(controlledDataItem.getName());
        dialog.setVisible(true);
        if (dialog.getReturnStatus() == 1) {
            controlledDataItem.setName(dialog.getText());
            refreshTitleAndToolTip();
        }
    }

    /**
     * Invoked when a user clicks on the 'Settings' popup menu item.
     * <p>
     * When invoked it shows the content of config.txt that was used for the computation of the tunnel result.
     */
    private void showConfigFile() {
        String data = controlledDataItem.getCaver3SettingsData();

        if (data == null || data.isEmpty()) {
            JOptionPane.showMessageDialog(null, "No data available. The file 'config.txt' wasn't found in the output directory!", "", JOptionPane.OK_OPTION);
        } else {
            SettingsDialog sd = new SettingsDialog((JFrame) getTopLevelAncestor(), false, data);
            sd.setTitle("Computation settings");
            sd.setVisible(true);
        }
    }

    /**
     * Invoked when a user clicks on the 'Statistics -> Overview' popup menu item.
     * <p>
     * When invoked the {@link StatisticsTopComponent} is opened and the overview is depicted.
     */
    private void showOverviewStatistics() {
        StatisticsTopComponent stc = (StatisticsTopComponent) WindowManager.getDefault().findTopComponent(StatisticsTopComponent.ID);

        if (controlledDataItem == null) {
            JOptionPane.showMessageDialog(null, "Computation parameters not available!");
        } else if (stc != null) {
            if (!stc.isOpened()) {
                stc.open();
            }
            stc.requestActive();
            stc.addTunnelStatisticsPanel(parentStructurePanel.getStructure(), controlledDataItem);
        }
    }

    /**
     * Invoked when a user clicks on the 'Statistics -> Residues' popup menu item.
     * <p>
     * When invoked the {@link StatisticsTopComponent} is opened and residues are depicted.
     */
    private void showResiduesStatistics() {
        StatisticsTopComponent stc = (StatisticsTopComponent) WindowManager.getDefault().findTopComponent(StatisticsTopComponent.ID);

        if (controlledDataItem == null) {
            JOptionPane.showMessageDialog(null, "Computation parameters not available!");
        } else if (stc != null) {
            if (!stc.isOpened()) {
                stc.open();
            }

            stc.requestActive();
            stc.addResiduesStatisticsPanel(parentStructurePanel.getStructure(), controlledDataItem);
        }
    }

    /**
     * Invoked when a user clicks on the 'Statistics -> Bottlenecks' popup menu item.
     * <p>
     * When invoked the {@link StatisticsTopComponent} is opened and bottlenecks are depicted.
     */
    private void showBottleneckStatistics() {
        StatisticsTopComponent stc = (StatisticsTopComponent) WindowManager.getDefault().findTopComponent(StatisticsTopComponent.ID);

        if (controlledDataItem == null) {
            JOptionPane.showMessageDialog(null, "Computation parameters not available!");
        } else if (stc != null) {
            if (!stc.isOpened()) {
                stc.open();
            }
            stc.requestActive();

            File analysisDir = new File(controlledDataItem.getComputationDirectory(), Caver3.ANALYSIS_DIR);
            File bottlenecks = new File(analysisDir, Caver3.BOTTLENECKS_FILE);
            if (!bottlenecks.exists()) {
                if (Dialogs.showComputeBottlenecksDialog(bottlenecks)) {
                    // compute bottlenecks if requested by user
                    StatisticsFunctions.computeBottlenecks(parentStructurePanel.getStructure(), controlledDataItem);
                }
            } else {
                stc.addBottlenecksStatisticsPanel(parentStructurePanel.getStructure(), controlledDataItem);
            }
        }
    }

    /**
     * Invoked when a user clicks on the {@link #graphSwitch}.
     * <p>
     * When invoked it propagates the current state of the {@link #graphSwitch} to the child panels.
     */
    private void updateChildGraphs() {
        boolean status = graphSwitch.getState(); // graphSwitch.getState() will be changed during the execution
        for (AbstractDataPanel<?> panel : panels) {
            if (panel instanceof TunnelPanel) {
                TunnelPanel tunnelPanel = (TunnelPanel) panel;
                if (!tunnelPanel.showGraph(status)) {
                    break; // if one tunnel failed, others will as well
                }
            }
        }
    }

    /**
     * Invoked when a user clicks on the 'color action button'.
     * <p>
     * When invoked the {@link ColorChooser} will be displayed.
     */
    private void showColorChooser() {
        if (controlledDataItem.getTunnelCount() > 0) {
            Color color = TunnelUtils.getColor(controlledDataItem.getTunnel(0));
            ColorChooser dialog = new ColorChooser("Set color for tunnels at " + controlledDataItem.toString(), this, color.toColor());
            dialog.setVisible(true);
            if (dialog.getReturnStatus() == 1) {
                applyColor(dialog.getColor());
            }
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the color for all tunnels in this tunnel result will be changed.
     */
    @Override
    public void applyColor(Color color) {
        for (Component c : getComponents()) {
            if (c instanceof TunnelPanel) {
                ((TunnelPanel) c).applyColor(color);
            }
        }
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns a tunnel panel corresponding to a specified tunnel.
     *
     * @param tunnel the tunnel whose panel is requested
     *
     * @return the panel corresponding to the specified tunnel
     */
    public TunnelPanel getTunnelPanel(Tunnel tunnel) {
        if (tunnelPanels.containsKey(tunnel)) {
            return tunnelPanels.get(tunnel);
        } else {
            return null;
        }
    }

    /**
     * Returns all tunnel panels.
     *
     * @return the tunnel panels
     */
    public Collection<TunnelPanel> getTunnelPanels() {
        return tunnelPanels.values();
    }

    /**
     * Returns a corresponding structure.
     *
     * @return the structure
     */
    public Structure getStructure() {
        return controlledDataItem.getStructure();
    }

//==============================================================================
// TunnelListener
//==============================================================================
    @Override
    public void activeTunnelsChanged(TunnelEvent e) {
        refreshTitleAndToolTip();
    }

    @Override
    public void refreshTunnelResultEvent(TunnelEvent e) {
        // add tunnel panel for all tunnels that are not already present
        if (controlledDataItem.equals(e.getTunnelResult())) {
            for (Tunnel t : e.getTunnelResult().getTunnels()) {
                if (!tunnelPanels.containsKey(t)) {
                    addTunnelPanel(t);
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
    public void tunnelResultAdded(TunnelEvent e) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void tunnelResultRemoved(TunnelEvent e) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void tunnelRemoved(TunnelEvent e) {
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
     * This method is called from within the constructor to initialize the form. WARNING: Do NOT modify this code. The
     * content of this method is always regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        setBorder(javax.swing.BorderFactory.createEmptyBorder(1, 8, 1, 0));
        setRequestFocusEnabled(false);
        setLayout(new javax.swing.BoxLayout(this, javax.swing.BoxLayout.Y_AXIS));
    }// </editor-fold>//GEN-END:initComponents


    // Variables declaration - do not modify//GEN-BEGIN:variables
    // End of variables declaration//GEN-END:variables
//==============================================================================
// Deprecatd Code
//==============================================================================
//    private void exportActionPerformed(java.awt.event.ActionEvent evt) throws IOException {
//        String filename = this.getStructure().getName();
//
//        JFileChooser chooser = new JFileChooser();
//        chooser.setSelectedFile(new File(filename));
//
//        FileNameExtensionFilter txtFilter = new FileNameExtensionFilter("TXT - text files (*.txt)", "txt");
//        chooser.addChoosableFileFilter(txtFilter);
//        chooser.setFileFilter(txtFilter);
//
//        if (chooser.showDialog(this, "Export") == JFileChooser.APPROVE_OPTION) {
//            if ((chooser.getCurrentDirectory().isDirectory()) && (chooser.getCurrentDirectory().canWrite())) {
//
//                if (FileUtilities.rewriteFileConfirm(chooser.getSelectedFile())) {
//                    String extension = ((FileNameExtensionFilter) chooser.getFileFilter()).getExtensions()[0];
//                    filename = chooser.getSelectedFile().getAbsolutePath();
//
//                    if (!chooser.getSelectedFile().getAbsolutePath().endsWith(extension)) {
//                        filename += "." + extension;
//                    }
//
//                    File file = new File(filename);
//                    if (!file.exists()) {
//                        file.createNewFile();
//                    }
//
//                    TXTExporter txt = new TXTExporter(file);
//
//                    txt.exportStatic(controlledDataItem, getStructure());
//                    txt.close();
//                }
//            }
//        }
//    }
}
