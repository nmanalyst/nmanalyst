package cz.visitlab.gui.molecule.tunnel;

import com.caversoft.caverapi.caver2.importexport.TXTExporter;
import com.caversoft.caverapi.caver3.api.Caver3;
import com.caversoft.caverapi.caver3.api.Caver3CalculationSettingsBuilder;
import com.caversoft.caverapi.caver3.api.Caver3Params;
import com.caversoft.color.Color;
import cz.visitlab.color.gui.ColorChooser;
import com.caversoft.color.gui.ColorableComponent;
import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.sites.Site;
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
import cz.caver.renderer.RenderingType;
import cz.caver.renderer.TunnelRenderingListener;
import cz.caver.renderer.TunnelRenderingType;
import cz.visitlab.gui.controls.VisibilityControlPanel;
import java.awt.Component;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.io.IOException;
import java.text.DecimalFormat;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import lombok.NonNull;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 * A data panel representing and controlling a tunnel result computed for single structure and binding site.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:caver@caver.cz">Caver Team</a>
 */
public class TunnelResultPanel extends VisibilityControlPanel<TunnelResult> implements ColorableComponent, TunnelListener, TunnelRenderingListener {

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

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link TunnelResultPanel}.
     *
     * @param sctructure   the corresponding structure
     * @param tunnelResult the tunnel result that will be controlled by this panel
     * @param the          the parent structure panel
     */
    public TunnelResultPanel(@NonNull Structure structure, @NonNull TunnelResult tunnelResult, @NonNull StructurePanel parent) {
        super(tunnelResult, TunnelResultActivityController.getDefault(), null, 20, false);
        originalConstructor(structure, tunnelResult, parent);
    }

//==============================================================================
// AbstractControlPanel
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
            tunnelController.removeTunnelResult(getStructure(), tunnelResult);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * The method returns the name of the corresponding tunnel result.
     */
    @Override
    protected String getTitle() {
        return tunnelResult.getName();
    }

    /**
     * {@inheritDoc}
     * <p>
     * The method returns the tool tip of the corresponding tunnel result.
     */
    @Override
    protected String getToolTip() {
        return tunnelController.getToolTipText(tunnelResult);
    }

//==============================================================================
// ActivatableControlPanel
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * This method directly tests the number of active panels in the parent structure panel.
     */
    @Override
    protected boolean isMultiplePanelsActive() {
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
                tunnelController.addActiveTunnels(tunnelResult);
                break;
            case ACTIVATE_ALL_FROM_LAST_TO_THIS:
                // TODO: move the function from tunnel controller
                List<TunnelResult> tunnelResultsToActivate = tunnelController.getTunnelsToActivate(tunnelResult);
                if (tunnelResultsToActivate != null) {
                    for (TunnelResult res : tunnelResultsToActivate) {
                        tunnelController.addActiveTunnels(res);
                    }
                }
                break;
            case ACTIVATE_THIS_AND_DEACTIVATE_REST:
                tunnelController.setActiveTunnels(tunnelResult);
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
                tunnelController.removeActiveTunnels(tunnelResult);
                break;
            case KEEP_THIS_DEACTIVATE_REST:
                tunnelController.setActiveTunnels(tunnelResult);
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

        renderManager.setRenderableTunnelResultVisible(tunnelResult, !hasVisibleTunnels);
        visibleSwitch.updateState(!hasVisibleTunnels);
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Refreshes the 'active' state of this panel based on the
     */
    public void refreshActiveTunnels() {
        if (tunnelResult.hasAllTunnelsActive()) {
            activate(ActivationRules.UI_UPDATE_ONLY);
            // all tunnel panels are activated
            for (TunnelPanel chp : tunnelPanels.values()) {
                chp.activate(ActivationRules.UI_UPDATE_ONLY);
                chp.updateNameAndToolTip();
            }
        } else {
            deactivate(DeactivationRules.UI_UPDATE_ONLY);
            // all panels for currently active channels are activated
            for (Tunnel t : tunnelResult.getTunnels()) {
                if (tunnelPanels.get(t) == null) {
                    continue;
                }

                if (tunnelController.isActive(t)) {
                    tunnelPanels.get(t).activate(ActivationRules.UI_UPDATE_ONLY);
                } else {
                    tunnelPanels.get(t).deactivate(DeactivationRules.UI_UPDATE_ONLY);
                }
                tunnelPanels.get(t).updateNameAndToolTip();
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

//==============================================================================
// NOT CLEANDED
//==============================================================================
    /**
     * Related structure panel.
     */
    private StructurePanel parentStructurePanel;
    /**
     * Related tunnel result.
     */
    private TunnelResult tunnelResult;
    /**
     * Channel panels.
     */
    private Map<Tunnel, TunnelPanel> tunnelPanels = new HashMap<>();
    /**
     * Map of currently active rendering types and related menu items.
     */
    private Map<RenderingType, JMenuItem> tunnelRenderingMenuItems = new HashMap<>();
    /**
     * Folded flag.
     */
    private boolean folded;
    /**
     * Tunnel graph is on.
     */
    private boolean graphOn;
    /**
     * Popup menu.
     */
    private JMenuItem renameMenuItem;
    private JMenuItem exportMenuItem;
    // sets the data back to TunnelTopComponent
    //private JMenuItem recomputeMenuItem;
    private JMenuItem removeMenuItem;
    private JMenuItem settingsMenuItem;
    private JMenu statisticsMenuItem;
    private JMenuItem statisticsTunnelsMenuItem;
    private JMenuItem statisticsResiduesMenuItem;
    private JMenuItem statisticsBottlenecksMenuItem;
    /**
     * Visualization popup menu.
     */
    private JPopupMenu visualizationPopupMenu;
    private JMenuItem channelDotsViewItem;
    private JMenuItem channelCenterlineViewItem;
    private JMenuItem channelPointsViewItem;
    private JMenuItem channelSpheresViewItem;
    //private JMenuItem channelReducedSurfaceViewItem;
    //private JMenuItem tunnelSurfaceItem;
    //private JMenuItem tunnelSubdivisionSurfaceItem;
    //private JMenuItem tunnelDetailedSurfaceItem;
    private JMenuItem tunnelClusterCenterlineItem;
    /**
     * Icons paths.
     */
    static final String ARROW_DOWN_ICON_PATH = "/resources/arrow_down.png";
    static final String ARROW_UP_ICON_PATH = "/resources/arrow_up.png";
    static final String RENAME_ICON_PATH = "/resources/rename.png";
    static final String CHANNEL_DOTS_ICON_PATH = "/resources/tunnel_points.png";
    static final String CHANNEL_CENTERLINE_ICON_PATH = "/resources/channel_centerline.png";
    static final String CHANNEL_POINTS_ICON_PATH = "/resources/channel_points.png";
    static final String CHANNEL_SPHERES_ICON_PATH = "/resources/channel_spheres.png";
    static final String CHANNEL_DETAILED_SURFACE_ICON_PATH = "/resources/tunnel_detailed_surface.png";
    static final String CHANNEL_SUBDIVISION_SURFACE_ICON_PATH = "/resources/channel_subdivision.png";
    static final String CHANNEL_SURFACE_ICON_PATH = "/resources/tunnel_surface.png";
    static final String CHANNEL_CLUSTERS_ICON_PATH = "/resources/tunnel_clusters.png";
    static final String GRAPH_OFF_ICON_PATH = "/resources/graph_off.png";
    static final String GRAPH_ON_ICON_PATH = "/resources/graph_on.png";
    /**
     * Icons.
     */
    private final Icon arrowDownIcon = new ImageIcon(getClass().getResource(ARROW_DOWN_ICON_PATH));
    private final Icon arrowUpIcon = new ImageIcon(getClass().getResource(ARROW_UP_ICON_PATH));
    private final Icon graphOffIcon = new ImageIcon(getClass().getResource(GRAPH_OFF_ICON_PATH));
    private final Icon graphOnIcon = new ImageIcon(getClass().getResource(GRAPH_ON_ICON_PATH));

    public void originalConstructor(Structure structure, TunnelResult tunnelResult, StructurePanel parent) {

        // Sets the controled tunnel results and refreshes the title and tool tip.
        this.tunnelResult = tunnelResult;
        this.parentStructurePanel = parent;

        /////////////////////////////////////////////////////////////////////////////
        folded = false;

        initComponents();
        /*wrapperPanel = new javax.swing.JPanel();
        channelSetPanel = new javax.swing.JPanel();
        closeButton = new javax.swing.JButton();
        nameLabel = new javax.swing.JLabel();
        descriptionLabel = new javax.swing.JLabel();
        visibleSwitch = new javax.swing.JLabel();
        tunnelGraphSwitch = new javax.swing.JLabel();
        unfoldButton = new javax.swing.JButton();
        colorSwitch = new javax.swing.JPanel();
        visualizationButton = new javax.swing.JLabel();*/

        Site bs = this.tunnelResult.getBindingSite();
        nameLabel.setText(tunnelResult.toString());
        //descriptionLabel.setText(bs.getDescription());
        String probeRadius = "";
        String clusteringThresh = "";

        if (tunnelResult.getCaver3SettingsData() != null) {
            Caver3Params params = Caver3CalculationSettingsBuilder.convert(
                    Caver3CalculationSettingsBuilder.read(tunnelResult.getCaver3SettingsData()));

            DecimalFormat df = new DecimalFormat("#0.0");
            probeRadius = "pr " + df.format(params.getMinProbeRadius());
            clusteringThresh = " ct " + df.format(params.getClusteringThreshold());
        }

        descriptionLabel.setText(probeRadius + clusteringThresh);

        setColorSwitchColor(TunnelUtils.getColor(tunnelResult.getTunnels().get(0)));

        tunnelResult.getTunnels().forEach(t -> {
            addTunnelPanel(t);
        });
        unfoldTunnels(!folded);

        visibleSwitch_OLD.setToolTipText("Hide tunnels");
        // right-click popup menu
        exportMenuItem = new JMenuItem("Export all tunnels");
        renameMenuItem = new JMenuItem("Rename...", new ImageIcon(getClass().getResource(RENAME_ICON_PATH)));
        //recomputeMenuItem = new JMenuItem("Recompute...");
        removeMenuItem = new JMenuItem("Remove");
        settingsMenuItem = new JMenuItem("Settings");
        statisticsMenuItem = new JMenu("Statistics");
        //statisticsMenuItem.setEnabled(tunnelResult.getComputationDirectory() != null);
        statisticsTunnelsMenuItem = new JMenuItem("Overview");
        statisticsResiduesMenuItem = new JMenuItem("Residues");
        statisticsBottlenecksMenuItem = new JMenuItem("Bottlenecks");
        // visualization popup menu
        visualizationPopupMenu = new JPopupMenu();
        channelDotsViewItem = new JCheckBoxMenuItem("Points", new ImageIcon(getClass().getResource(CHANNEL_DOTS_ICON_PATH)));
        channelCenterlineViewItem = new JCheckBoxMenuItem("Centerline", new ImageIcon(getClass().getResource(CHANNEL_CENTERLINE_ICON_PATH)));
        channelPointsViewItem = new JCheckBoxMenuItem("Dots", new ImageIcon(getClass().getResource(CHANNEL_POINTS_ICON_PATH)));
        channelSpheresViewItem = new JCheckBoxMenuItem("Spheres", new ImageIcon(getClass().getResource(CHANNEL_SPHERES_ICON_PATH)));
        //channelReducedSurfaceViewItem = new JCheckBoxMenuItem("Tunnel Reduced Surface", new ImageIcon(this.getClass().getResource(CHANNEL_REDUCED_SURFACE_ICON_PATH)));
        //tunnelSurfaceItem = new JCheckBoxMenuItem("Tunnel Surface", new ImageIcon(this.getClass().getResource(CHANNEL_SURFACE_ICON_PATH)));
        //tunnelSubdivisionSurfaceItem = new JCheckBoxMenuItem("Tunnel Subdivision Surface", new ImageIcon(this.getClass().getResource(CHANNEL_SUBDIVISION_SURFACE_ICON_PATH)));
        //tunnelDetailedSurfaceItem = new JCheckBoxMenuItem("Tunnel Detailed Surface", new ImageIcon(this.getClass().getResource(CHANNEL_DETAILED_SURFACE_ICON_PATH)));
        tunnelClusterCenterlineItem = new JCheckBoxMenuItem("Clusters (all snapshots in one)", new ImageIcon(getClass().getResource(CHANNEL_CLUSTERS_ICON_PATH)));

        tunnelRenderingMenuItems.put(TunnelRenderingType.TUNNEL_DOTS, channelDotsViewItem);
        tunnelRenderingMenuItems.put(TunnelRenderingType.TUNNEL_CENTERLINE, channelCenterlineViewItem);
        tunnelRenderingMenuItems.put(TunnelRenderingType.TUNNEL_POINTS, channelPointsViewItem);
        tunnelRenderingMenuItems.put(TunnelRenderingType.TUNNEL_SPHERES, channelSpheresViewItem);
        //activeChannelViewMenuItems.put(ChannelRenderingType.CHANNEL_REDUCED_SURFACE, channelReducedSurfaceViewItem);
        //activeChannelViewMenuItems.put(ChannelRenderingType.TUNNEL_SURFACE, tunnelSurfaceItem);
        //activeChannelViewMenuItems.put(ChannelRenderingType.TUNNEL_SUBDIVISION_SURFACE, tunnelSubdivisionSurfaceItem);
        //activeChannelViewMenuItems.put(ChannelRenderingType.TUNNEL_DETAILED_SURFACE, tunnelDetailedSurfaceItem);
        tunnelRenderingMenuItems.put(TunnelRenderingType.TUNNEL_CLUSTER_CENTERLINE, tunnelClusterCenterlineItem);

        channelSpheresViewItem.setSelected(true);

        channelDotsViewItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                updateChannelRenderingType(channelDotsViewItem.isSelected(), TunnelRenderingType.TUNNEL_DOTS);
            }
        });

        channelCenterlineViewItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                updateChannelRenderingType(channelCenterlineViewItem.isSelected(), TunnelRenderingType.TUNNEL_CENTERLINE);
            }
        });

        channelPointsViewItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                updateChannelRenderingType(channelPointsViewItem.isSelected(), TunnelRenderingType.TUNNEL_POINTS);
            }
        });

        channelSpheresViewItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                updateChannelRenderingType(channelSpheresViewItem.isSelected(), TunnelRenderingType.TUNNEL_SPHERES);
            }
        });

//        channelReducedSurfaceViewItem.addActionListener(new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e) {
//                if (channelReducedSurfaceViewItem.isSelected()) {
//                    renderManager.activateChannelRenderingType(tunnelResult, ChannelRenderingType.CHANNEL_REDUCED_SURFACE);
//                } else {
//                    renderManager.deactivateTunnelRenderingType(tunnelResult, ChannelRenderingType.CHANNEL_REDUCED_SURFACE);
//                }
//            }
//        });
//        tunnelSurfaceItem.addActionListener(new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e) {
//                if (tunnelSurfaceItem.isSelected()) {
//                    renderManager.activateChannelRenderingType(tunnelResult, ChannelRenderingType.TUNNEL_SURFACE);
//                } else {
//                    renderManager.deactivateTunnelRenderingType(tunnelResult, ChannelRenderingType.TUNNEL_SURFACE);
//                }
//            }
//        });
//        tunnelSubdivisionSurfaceItem.addActionListener(new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e) {
//                if (tunnelSubdivisionSurfaceItem.isSelected()) {
//                    renderManager.activateChannelRenderingType(tunnelResult, ChannelRenderingType.TUNNEL_SUBDIVISION_SURFACE);
//                } else {
//                    renderManager.deactivateTunnelRenderingType(tunnelResult, ChannelRenderingType.TUNNEL_SUBDIVISION_SURFACE);
//                }
//            }
//        });
//        tunnelDetailedSurfaceItem.addActionListener(new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e) {
//                if (tunnelDetailedSurfaceItem.isSelected()) {
//                    renderManager.activateChannelRenderingType(tunnelResult, ChannelRenderingType.TUNNEL_DETAILED_SURFACE);
//                } else {
//                    renderManager.deactivateTunnelRenderingType(tunnelResult, ChannelRenderingType.TUNNEL_DETAILED_SURFACE);
//                }
//            }
//        });
        tunnelClusterCenterlineItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                updateChannelRenderingType(tunnelClusterCenterlineItem.isSelected(), TunnelRenderingType.TUNNEL_CLUSTER_CENTERLINE);
            }
        });

        exportMenuItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent evt) {
                try {
                    exportActionPerformed(evt);
                } catch (IOException ex) {
                    Exceptions.printStackTrace(ex);
                }
            }
        });

        renameMenuItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent evt) {
                renameActionPerformed(evt);
            }
        });

        removeMenuItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent evt) {
                closeButtonActionPerformed(evt);
            }
        });

        settingsMenuItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent evt) {
                settingsButtonActionPerformed(evt);
            }
        });

        visualizationPopupMenu.add(channelDotsViewItem);

        statisticsMenuItem.add(this.statisticsTunnelsMenuItem);
        statisticsMenuItem.add(this.statisticsResiduesMenuItem);
        statisticsMenuItem.add(this.statisticsBottlenecksMenuItem);

        statisticsTunnelsMenuItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent evt) {
                statisticsTunnelsButtonActionPerformed(evt);
            }
        });

        statisticsResiduesMenuItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent evt) {
                statisticsResiduesButtonActionPerformed(evt);
            }
        });

        statisticsBottlenecksMenuItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent evt) {
                statisticsBottlenecksButtonActionPerformed(evt);
            }
        });

        visualizationPopupMenu.add(channelCenterlineViewItem);
        //visualizationPopupMenu.add(channelPointsViewItem);
        visualizationPopupMenu.add(channelSpheresViewItem);
        //visualizationPopupMenu.add(channelReducedSurfaceViewItem);
        //visualizationPopupMenu.add(tunnelSurfaceItem);
        //visualizationPopupMenu.add(tunnelSubdivisionSurfaceItem);
        //visualizationPopupMenu.add(tunnelDetailedSurfaceItem);
        if (structure.isDynamic()) {
            visualizationPopupMenu.add(tunnelClusterCenterlineItem);
        }
        //popupMenu.add(exportMenuItem);
        //popupMenu.addSeparator();
        //popupMenu.add(recomputeMenuItem);
        popupMenu.add(renameMenuItem);
        popupMenu.addSeparator();
        popupMenu.add(settingsMenuItem);
        popupMenu.add(statisticsMenuItem);
        popupMenu.addSeparator();
        popupMenu.add(removeMenuItem);
    }

    private void updateChannelRenderingType(boolean selected, TunnelRenderingType type) {
        if (selected) {
            renderManager.setTunnelRenderingType(tunnelResult.getTunnels(), type);
        } else {
            renderManager.deactivateTunnelRenderingType(tunnelResult.getTunnels(), type);
        }
    }

    public TunnelPanel getTunnelPanel(Tunnel tunnel) {
        if (tunnelPanels.containsKey(tunnel)) {
            return tunnelPanels.get(tunnel);
        } else {
            return null;
        }
    }

    public TunnelResult getTunnelResult() {
        return tunnelResult;
    }

    public Collection<TunnelPanel> getTunnelPanels() {
        return tunnelPanels.values();
    }

    public Structure getStructure() {
        return parentStructurePanel.getStructure();
    }

    public void setTunnelResult(TunnelResult result) {
        tunnelResult = result;
        for (Component c : getComponents()) {
            if (c instanceof TunnelPanel) {
                remove(c);
            }
        }
        for (Tunnel tunnel : result.getTunnels()) {
            addTunnelPanel(tunnel);
        }
        setColorSwitchColor(TunnelUtils.getColor(tunnelResult.getTunnels().get(0)));
        revalidate();
        repaint();
    }

    private void addTunnelPanel(Tunnel tunnel) {
        TunnelPanel tp = new TunnelPanel(tunnel, this);
        tunnelPanels.put(tunnel, tp);
        add(tp);
    }

    public void removeTunnel(Tunnel tunnel) {
        TunnelPanel tunnelPanel = tunnelPanels.get(tunnel);
        //tunnelController.removeTunnelEventListener(tunnelPanel);
        if (tunnelPanel != null) {
            renderManager.removeTunnelRenderingListener(tunnelPanel);
            remove(tunnelPanel);
            tunnelPanels.remove(tunnel);
            revalidate();
            repaint();
        }
    }

    public void setColorSwitchColor(Color color) {
        colorSwitch.setBackground(color.toColor());
    }

    private void unfoldTunnels(boolean visible) {
        if (visible) {
            unfoldButton.setIcon(arrowUpIcon);
            unfoldButton.setToolTipText("Hide tunnels");
        } else {
            unfoldButton.setIcon(arrowDownIcon);
            unfoldButton.setToolTipText("Show tunnels");
        }
        for (Component c : getComponents()) {
            if (c instanceof TunnelPanel) {
                c.setVisible(visible);
            }
        }
        revalidate();
        repaint();
    }

    @Override
    public void applyColor(Color color) {
        colorSwitch.setBackground(color.toColor());
        for (Component c : getComponents()) {
            if (c instanceof TunnelPanel) {
                ((TunnelPanel) c).applyColor(color);
            }
        }
    }

//    public void select() {
//        selected = true;
//        channelSetPanel.setBackground(Color.LIGHT_ORANGE_BACKGROUND);
//        closeButton.setBackground(Color.LIGHT_ORANGE_BACKGROUND);
//        tunnelController.addActiveTunnelResult(tunnelResult);
//        tunnelController.fireActiveTunnelSetsChanged();
//        for (TunnelPanel tp : tunnelPanels.values()) {
//            tp.toggleBorderHighlight(false);
//        }
//    }
//
//    public void deselect() {
//        selected = false;
//        channelSetPanel.setBackground(Color.MEDIUM_GRAY);
//        closeButton.setBackground(Color.MEDIUM_GRAY);
//        tunnelController.removeActiveTunnelResult(tunnelResult);
//        tunnelController.fireActiveTunnelSetsChanged();
//    }
    /**
     * Determines if channel set panel has all graphs enabled.
     *
     * @return true if all channel set's channels are active, false otherwise
     */
    public boolean hasAllGraphsOn() {
        boolean allGraphs = true;
        for (TunnelPanel tp : tunnelPanels.values()) {
            if (!tp.isGraphOn()) {
                allGraphs = false;
                break;
            }
        }
        return allGraphs;
    }

    public void markGraphVisibility(boolean visibility) {
        tunnelGraphSwitch.setIcon(visibility ? graphOnIcon : graphOffIcon);
        tunnelGraphSwitch.setToolTipText(visibility ? "Hide tunnel graph" : "Show tunnel graph");
        graphOn = visibility;
    }

    private void exportActionPerformed(java.awt.event.ActionEvent evt) throws IOException {
        String filename = this.getStructure().getName();

        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(filename));

        FileNameExtensionFilter txtFilter = new FileNameExtensionFilter("TXT - text files (*.txt)", "txt");
        chooser.addChoosableFileFilter(txtFilter);
        chooser.setFileFilter(txtFilter);

        if (chooser.showDialog(this, "Export") == JFileChooser.APPROVE_OPTION) {
            if ((chooser.getCurrentDirectory().isDirectory()) && (chooser.getCurrentDirectory().canWrite())) {

                if (FileUtilities.rewriteFileConfirm(chooser.getSelectedFile())) {
                    String extension = ((FileNameExtensionFilter) chooser.getFileFilter()).getExtensions()[0];
                    filename = chooser.getSelectedFile().getAbsolutePath();

                    if (!chooser.getSelectedFile().getAbsolutePath().endsWith(extension)) {
                        filename += "." + extension;
                    }

                    File file = new File(filename);
                    if (!file.exists()) {
                        file.createNewFile();
                    }

                    TXTExporter txt = new TXTExporter(file);

                    txt.exportStatic(tunnelResult, getStructure());
                    txt.close();
                }
            }
        }
    }

    private void channelRenderingEnabled(boolean enabled) {
        channelDotsViewItem.setEnabled(enabled);
        channelCenterlineViewItem.setEnabled(enabled);
        channelPointsViewItem.setEnabled(enabled);
        channelSpheresViewItem.setEnabled(enabled);
        //channelReducedSurfaceViewItem.setEnabled(enabled);
        //tunnelSurfaceItem.setEnabled(enabled);
        //tunnelSubdivisionSurfaceItem.setEnabled(enabled);
        //tunnelDetailedSurfaceItem.setEnabled(enabled);
        tunnelClusterCenterlineItem.setEnabled(enabled); //TODO test
    }

//    private void propertiesActionPerformed(java.awt.event.ActionEvent evt) {
//        TopComponent tc = WindowManager.getDefault().findTopComponent("StructurePropertiesTopComponent");
//        if (!tc.isOpened()) {
//            tc.open();
//        }
//        ((StructurePropertiesTopComponent) tc).setStructure(structure);
//        tc.requestActive();
//    }
    private void renameActionPerformed(java.awt.event.ActionEvent evt) {
        RenameDialog dialog = new RenameDialog(WindowManager.getDefault().getMainWindow(), true, "Rename Channel Set", "resources/rename.png", "New name:");
        dialog.setText(tunnelResult.getName());
        dialog.setVisible(true);
        if (dialog.getReturnStatus() == 1) {
            tunnelResult.setName(dialog.getText());
            refreshTitleAndToolTip();
        }
    }

    private boolean updateChildGraphs(boolean visibility) {
        for (Component c : getComponents()) {
            if (c instanceof TunnelPanel) {
                TunnelPanel panel = (TunnelPanel) c;
                if (!panel.showGraph(visibility)) {
                    return false;
                }
            }
        }
        return true;
    }

    public void setTunnelGraphVisibility(boolean visibility) {
        if (updateChildGraphs(visibility)) {
            markGraphVisibility(visibility);
            graphOn = visibility;
        }
    }

    public StructurePanel getParentStructurePanel() {
        return parentStructurePanel;
    }

    private void deactivateAllTunnelRenderingMenuItems() {
        for (RenderingType renderingType : tunnelRenderingMenuItems.keySet()) {
            tunnelRenderingMenuItems.get(renderingType).setSelected(false);
        }
    }

    public void toggleBorderHighlight(boolean highlight) {
        if (highlight) {
            wrapperPanel.setBorder(BorderFactory.createLineBorder(Color.DARK_GRAY, 1));
        } else {
            wrapperPanel.setBorder(BorderFactory.createLineBorder(Color.LIGHT_GRAY, 1));
        }
    }

    public void clearBorderHighlights() {
        toggleBorderHighlight(false);
        for (TunnelPanel tp : tunnelPanels.values()) {
            tp.toggleBorderHighlight(false);
        }
    }

    private void highlightPanel() {
        parentStructurePanel.clearAllTunnelBorderHighlights();
        toggleBorderHighlight(true);
    }

    @Override
    public void tunnelRenderingTypeActivated(Collection<Tunnel> tunnels, RenderingType type) {
        if (tunnelRenderingMenuItems.containsKey(type) && tunnels.containsAll(tunnelResult.getTunnels())) {
            tunnelRenderingMenuItems.get(type).setSelected(true);
        }
    }

    @Override
    public void tunnelRenderingTypeSet(Collection<Tunnel> tunnels, RenderingType type) {
        if (tunnelRenderingMenuItems.containsKey(type) && tunnels.containsAll(tunnelResult.getTunnels())) {
            deactivateAllTunnelRenderingMenuItems();
            tunnelRenderingMenuItems.get(type).setSelected(true);
        }
    }

    @Override
    public void tunnelRenderingTypeDeactivated(Collection<Tunnel> tunnels, RenderingType type) {
        if (tunnelRenderingMenuItems.containsKey(type) && tunnels.containsAll(tunnelResult.getTunnels())) {
            //Check if no tunnel is using this rendering strategy
//            for (TunnelPanel tp : tunnelPanels.values()) {
//                Map<?, JMenuItem> map = tp.getActiveChannelViewMenuItems();
//                if (map.containsKey(type) && map.get(type).isSelected()) {
//                    return;
//                }
//            }
            tunnelRenderingMenuItems.get(type).setSelected(false);
        }
    }

    /**
     * This method is called from within the constructor to initialize the form. WARNING: Do NOT modify this code. The
     * content of this method is always regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        wrapperPanel = new javax.swing.JPanel();
        channelSetPanel = new javax.swing.JPanel();
        closeButton = new javax.swing.JButton();
        nameLabel = new javax.swing.JLabel();
        descriptionLabel = new javax.swing.JLabel();
        visibleSwitch_OLD = new javax.swing.JLabel();
        tunnelGraphSwitch = new javax.swing.JLabel();
        unfoldButton = new javax.swing.JButton();
        colorSwitch = new javax.swing.JPanel();
        visualizationButton = new javax.swing.JLabel();

        setBorder(javax.swing.BorderFactory.createEmptyBorder(1, 8, 1, 0));
        setRequestFocusEnabled(false);
        setLayout(new javax.swing.BoxLayout(this, javax.swing.BoxLayout.Y_AXIS));

        wrapperPanel.setBackground(Color.LIGHT_GRAY);
        wrapperPanel.setBorder(javax.swing.BorderFactory.createLineBorder(Color.LIGHT_GRAY));
        wrapperPanel.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                wrapperPanelMousePressed(evt);
            }
        });

        channelSetPanel.setBackground(Color.MEDIUM_GRAY);
        channelSetPanel.setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 2, 2, 2));

        closeButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/close.png"))); // NOI18N
        closeButton.setText(org.openide.util.NbBundle.getMessage(TunnelResultPanel.class, "TunnelResultPanel.closeButton.text")); // NOI18N
        closeButton.setToolTipText(org.openide.util.NbBundle.getMessage(TunnelResultPanel.class, "TunnelResultPanel.closeButton.toolTipText")); // NOI18N
        closeButton.setMaximumSize(new java.awt.Dimension(17, 17));
        closeButton.setMinimumSize(new java.awt.Dimension(17, 17));
        closeButton.setPreferredSize(new java.awt.Dimension(17, 17));
        closeButton.setVerifyInputWhenFocusTarget(false);
        closeButton.setVerticalAlignment(javax.swing.SwingConstants.TOP);
        closeButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                closeButtonActionPerformed(evt);
            }
        });

        nameLabel.setFont(new java.awt.Font("Tahoma", 1, 10)); // NOI18N
        nameLabel.setText(org.openide.util.NbBundle.getMessage(TunnelResultPanel.class, "TunnelResultPanel.nameLabel.text")); // NOI18N
        nameLabel.setPreferredSize(new java.awt.Dimension(100, 17));
        nameLabel.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);

        descriptionLabel.setFont(new java.awt.Font("Tahoma", 0, 9)); // NOI18N
        descriptionLabel.setText(org.openide.util.NbBundle.getMessage(TunnelResultPanel.class, "TunnelResultPanel.descriptionLabel.text")); // NOI18N
        descriptionLabel.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);

        visibleSwitch_OLD.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/visible.png"))); // NOI18N
        visibleSwitch_OLD.setText(org.openide.util.NbBundle.getMessage(TunnelResultPanel.class, "TunnelResultPanel.visibleSwitch_OLD.text")); // NOI18N
        visibleSwitch_OLD.setToolTipText(org.openide.util.NbBundle.getMessage(TunnelResultPanel.class, "TunnelResultPanel.visibleSwitch_OLD.toolTipText")); // NOI18N
        visibleSwitch_OLD.setMaximumSize(new java.awt.Dimension(18, 16));
        visibleSwitch_OLD.setMinimumSize(new java.awt.Dimension(18, 16));
        visibleSwitch_OLD.setPreferredSize(new java.awt.Dimension(18, 16));
        visibleSwitch_OLD.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                visibleSwitch_OLDMousePressed(evt);
            }
        });

        tunnelGraphSwitch.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/graph_off.png"))); // NOI18N
        tunnelGraphSwitch.setText(org.openide.util.NbBundle.getMessage(TunnelResultPanel.class, "TunnelResultPanel.tunnelGraphSwitch.text")); // NOI18N
        tunnelGraphSwitch.setToolTipText(org.openide.util.NbBundle.getMessage(TunnelResultPanel.class, "TunnelResultPanel.tunnelGraphSwitch.toolTipText")); // NOI18N
        tunnelGraphSwitch.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                tunnelGraphSwitchMouseClicked(evt);
            }
        });

        unfoldButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/arrow_down.png"))); // NOI18N
        unfoldButton.setText(org.openide.util.NbBundle.getMessage(TunnelResultPanel.class, "TunnelResultPanel.unfoldButton.text")); // NOI18N
        unfoldButton.setToolTipText(org.openide.util.NbBundle.getMessage(TunnelResultPanel.class, "TunnelResultPanel.unfoldButton.toolTipText")); // NOI18N
        unfoldButton.setMaximumSize(new java.awt.Dimension(17, 17));
        unfoldButton.setMinimumSize(new java.awt.Dimension(17, 17));
        unfoldButton.setPreferredSize(new java.awt.Dimension(17, 17));
        unfoldButton.setVerifyInputWhenFocusTarget(false);
        unfoldButton.setVerticalAlignment(javax.swing.SwingConstants.TOP);
        unfoldButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                unfoldButtonActionPerformed(evt);
            }
        });

        colorSwitch.setBorder(javax.swing.BorderFactory.createLineBorder(Color.DARK_GRAY));
        colorSwitch.setToolTipText(org.openide.util.NbBundle.getMessage(TunnelResultPanel.class, "TunnelResultPanel.colorSwitch.toolTipText")); // NOI18N
        colorSwitch.setMaximumSize(new java.awt.Dimension(13, 13));
        colorSwitch.setMinimumSize(new java.awt.Dimension(13, 13));
        colorSwitch.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                colorSwitchMouseClicked(evt);
            }
        });

        javax.swing.GroupLayout colorSwitchLayout = new javax.swing.GroupLayout(colorSwitch);
        colorSwitch.setLayout(colorSwitchLayout);
        colorSwitchLayout.setHorizontalGroup(
            colorSwitchLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 11, Short.MAX_VALUE)
        );
        colorSwitchLayout.setVerticalGroup(
            colorSwitchLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 11, Short.MAX_VALUE)
        );

        visualizationButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/channel_subdivision.png"))); // NOI18N
        visualizationButton.setText(org.openide.util.NbBundle.getMessage(TunnelResultPanel.class, "TunnelResultPanel.visualizationButton.text")); // NOI18N
        visualizationButton.setToolTipText(org.openide.util.NbBundle.getMessage(TunnelResultPanel.class, "TunnelResultPanel.visualizationButton.toolTipText")); // NOI18N
        visualizationButton.setMaximumSize(new java.awt.Dimension(18, 16));
        visualizationButton.setMinimumSize(new java.awt.Dimension(18, 16));
        visualizationButton.setPreferredSize(new java.awt.Dimension(18, 16));
        visualizationButton.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                visualizationButtonMousePressed(evt);
            }
        });

        javax.swing.GroupLayout channelSetPanelLayout = new javax.swing.GroupLayout(channelSetPanel);
        channelSetPanel.setLayout(channelSetPanelLayout);
        channelSetPanelLayout.setHorizontalGroup(
            channelSetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(channelSetPanelLayout.createSequentialGroup()
                .addComponent(unfoldButton, javax.swing.GroupLayout.PREFERRED_SIZE, 17, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(1, 1, 1)
                .addComponent(nameLabel, javax.swing.GroupLayout.DEFAULT_SIZE, 25, Short.MAX_VALUE)
                .addGap(2, 2, 2)
                .addComponent(descriptionLabel, javax.swing.GroupLayout.DEFAULT_SIZE, 84, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 33, Short.MAX_VALUE)
                .addComponent(visualizationButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(2, 2, 2)
                .addComponent(colorSwitch, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(5, 5, 5)
                .addComponent(tunnelGraphSwitch)
                .addGap(3, 3, 3)
                .addComponent(visibleSwitch_OLD, javax.swing.GroupLayout.PREFERRED_SIZE, 16, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(3, 3, 3)
                .addComponent(closeButton, javax.swing.GroupLayout.PREFERRED_SIZE, 17, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(1, 1, 1))
        );
        channelSetPanelLayout.setVerticalGroup(
            channelSetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(unfoldButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
            .addGroup(channelSetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                .addComponent(closeButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(colorSwitch, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(visibleSwitch_OLD, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(visualizationButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(descriptionLabel)
                .addComponent(tunnelGraphSwitch))
            .addComponent(nameLabel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
        );

        javax.swing.GroupLayout wrapperPanelLayout = new javax.swing.GroupLayout(wrapperPanel);
        wrapperPanel.setLayout(wrapperPanelLayout);
        wrapperPanelLayout.setHorizontalGroup(
            wrapperPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(channelSetPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        wrapperPanelLayout.setVerticalGroup(
            wrapperPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(wrapperPanelLayout.createSequentialGroup()
                .addComponent(channelSetPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, 0))
        );

        add(wrapperPanel);
    }// </editor-fold>//GEN-END:initComponents

    private void wrapperPanelMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_wrapperPanelMousePressed
        // if left mouse button is pressed, channel set is selected/deselected
//        if (evt.getButton() == 1) {
//            if (!selected) {
//                if (evt.isControlDown()) {
//                    tunnelController.addActiveTunnels(tunnelResult);
//                } else if (evt.isShiftDown()) {
//                    List<TunnelResult> tunnelResultsToActivate = tunnelController.getTunnelsToActivate(tunnelResult);
//                    if (tunnelResultsToActivate != null) {
//                        for (TunnelResult res : tunnelResultsToActivate) {
//                            tunnelController.addActiveTunnels(res);
//                        }
//                    }
//                } else {
//                    tunnelController.setActiveTunnels(tunnelResult);
//                }
//                select();
//            } else {
//                if (parentStructurePanel.getSelectedChannelSetPanelsCount() > 1) {
//                    tunnelController.setActiveTunnels(tunnelResult);
//                } else {
//                    tunnelController.removeActiveTunnels(tunnelResult);
//                    deselect();
//                }
//            }
//        } else if (evt.getButton() == 3) {
//            popupMenu.show(this, evt.getX(), evt.getY());
//        }
    }//GEN-LAST:event_wrapperPanelMousePressed

    private void settingsButtonActionPerformed(java.awt.event.ActionEvent evt) {
        if (tunnelResult == null) {
            return;
        }

        String data = tunnelResult.getCaver3SettingsData();

        if (data == null || data.isEmpty()) {
            JOptionPane.showMessageDialog(null, "No data available. The file 'config.txt' wasn't found in the output directory!", "", JOptionPane.OK_OPTION);
        } else {
            SettingsDialog sd = new SettingsDialog((JFrame) getTopLevelAncestor(), false, data);
            sd.setTitle("Computation settings");

            sd.setVisible(true);
//            JTextArea textArea = new JTextArea(data);
//            JScrollPane scrollPane = new JScrollPane(textArea);
//            textArea.setEditable(false);
//            textArea.setLineWrap(true);
//            textArea.setWrapStyleWord(true);
//            scrollPane.setPreferredSize(new Dimension(500, 500));
//            JOptionPane.showMessageDialog(null, scrollPane, "Computation settings", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private void statisticsTunnelsButtonActionPerformed(java.awt.event.ActionEvent evt) {
        StatisticsTopComponent stc = (StatisticsTopComponent) WindowManager.getDefault().findTopComponent(StatisticsTopComponent.ID);

        if (tunnelResult == null) {
            JOptionPane.showMessageDialog(null, "Computation parameters not available!");
        } else if (stc != null) {
            if (!stc.isOpened()) {
                stc.open();
            }
            stc.requestActive();
            stc.addTunnelStatisticsPanel(parentStructurePanel.getStructure(), tunnelResult);
        }
    }

    /**
     *
     * @param evt
     */
    private void statisticsResiduesButtonActionPerformed(java.awt.event.ActionEvent evt) {
        StatisticsTopComponent stc = (StatisticsTopComponent) WindowManager.getDefault().findTopComponent(StatisticsTopComponent.ID);

        if (tunnelResult == null) {
            JOptionPane.showMessageDialog(null, "Computation parameters not available!");
        } else if (stc != null) {
            if (!stc.isOpened()) {
                stc.open();
            }

            stc.requestActive();

//            File residuesTXT = new File(this.tunnelResult.getComputationDirectory() + File.separator + Caver3.RESIDUES_FILE);
//            if (!residuesTXT.exists()) {
//                if (JOptionPane.showConfirmDialog(
//                        null,
//                        String.format("The file '%s' doesn't exist! Do you want to compute it?", residuesTXT.getAbsolutePath()),
//                        "",
//                        JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
//                    Functions.computeTunnelsResidues(this.parentStructurePanel.getStructure(), this.tunnelResult);
//                }
//            } else {
            stc.addResiduesStatisticsPanel(parentStructurePanel.getStructure(), tunnelResult);
            //}
        }
    }

    /**
     *
     * @param evt
     */
    private void statisticsBottlenecksButtonActionPerformed(java.awt.event.ActionEvent evt) {
        StatisticsTopComponent stc = (StatisticsTopComponent) WindowManager.getDefault().findTopComponent(StatisticsTopComponent.ID);

        if (tunnelResult == null) {
            JOptionPane.showMessageDialog(null, "Computation parameters not available!");
        } else if (stc != null) {
            if (!stc.isOpened()) {
                stc.open();
            }
            stc.requestActive();

            File analysisDir = new File(tunnelResult.getComputationDirectory(), Caver3.ANALYSIS_DIR);
            File bottlenecks = new File(analysisDir, Caver3.BOTTLENECKS_FILE);
            if (!bottlenecks.exists()) {
                if (Dialogs.showComputeBottlenecksDialog(bottlenecks)) {
                    // compute bottlenecks if requested by user
                    StatisticsFunctions.computeBottlenecks(parentStructurePanel.getStructure(), tunnelResult);
                }
            } else {
                stc.addBottlenecksStatisticsPanel(parentStructurePanel.getStructure(), tunnelResult);
            }
        }
    }

    private void unfoldButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_unfoldButtonActionPerformed
        folded = !folded;
        unfoldTunnels(!folded);
    }//GEN-LAST:event_unfoldButtonActionPerformed

    private void colorSwitchMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_colorSwitchMouseClicked
        if (evt.getButton() == 1) {
            ColorChooser dialog = new ColorChooser("Set color for tunnels at " + tunnelResult.toString(), this, colorSwitch.getBackground());
            dialog.setVisible(true);
            if (dialog.getReturnStatus() == 1) {
                applyColor(dialog.getColor());
            }
        }
    }//GEN-LAST:event_colorSwitchMouseClicked

    private void visualizationButtonMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_visualizationButtonMousePressed
        if (evt.getButton() == 1) {
            visualizationPopupMenu.show(visualizationButton, evt.getX(), evt.getY());
            highlightPanel();
        }
    }//GEN-LAST:event_visualizationButtonMousePressed

    private void tunnelGraphSwitchMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_tunnelGraphSwitchMouseClicked
        setTunnelGraphVisibility(!graphOn);
//        if (!graphOn) {
//            graphController.removeTunnels(tunnelResult.getTunnels());
//        } else {
//            graphController.addTunnels(tunnelResult.getTunnels());
//        }
    }//GEN-LAST:event_tunnelGraphSwitchMouseClicked

    private void visibleSwitch_OLDMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_visibleSwitch_OLDMousePressed
        if (evt.getButton() == 1) {
            renderManager.setRenderableTunnelResultVisible(tunnelResult, !hasVisibleTunnels());
            visibleSwitch.updateState(!hasVisibleTunnels());
        }
    }//GEN-LAST:event_visibleSwitch_OLDMousePressed

    private void closeButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_closeButtonActionPerformed
        // try to ask whether to remove
        boolean remove = GUIUtils.tryShowAskRemoveDialog(
                "Do you really want to remove the tunnel computation result?");
        if (remove) {
            tunnelController.removeTunnelResult(getStructure(), tunnelResult);
        }
    }//GEN-LAST:event_closeButtonActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JPanel channelSetPanel;
    private javax.swing.JButton closeButton;
    private javax.swing.JPanel colorSwitch;
    private javax.swing.JLabel descriptionLabel;
    private javax.swing.JLabel nameLabel;
    private javax.swing.JLabel tunnelGraphSwitch;
    private javax.swing.JButton unfoldButton;
    private javax.swing.JLabel visibleSwitch_OLD;
    private javax.swing.JLabel visualizationButton;
    private javax.swing.JPanel wrapperPanel;
    // End of variables declaration//GEN-END:variables

    @Override
    public void activeTunnelsChanged(TunnelEvent e) {
        refreshTitleAndToolTip();
    }

    @Override
    public void refreshTunnelResultEvent(TunnelEvent e) {
        // add tunnel panel for all tunnels that are not already present
        if (tunnelResult.equals(e.getTunnelResult())) {
            for (Tunnel t : e.getTunnelResult().getTunnels()) {
                if (!tunnelPanels.containsKey(t)) {
                    addTunnelPanel(t);
                }
            }
        }
    }

    @Override
    public void tunnelResultAdded(TunnelEvent e) {
    }

    @Override
    public void tunnelResultRemoved(TunnelEvent e) {
    }

    @Override
    public void tunnelRemoved(TunnelEvent e) {
    }

    @Override
    public void activeTunnelSetsChanged() {
    }

    @Override
    public void tunnelRenderingTypesChanged() {
    }

    @Override
    public void tunnelRenderingStarted() {
    }

    @Override
    public void tunnelRenderingFinished() {
    }

}
