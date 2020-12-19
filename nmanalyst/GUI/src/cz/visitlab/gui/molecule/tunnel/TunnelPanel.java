package cz.visitlab.gui.molecule.tunnel;

import com.caversoft.caverapi.caver2.importexport.Exporter;
import com.caversoft.caverapi.caver2.importexport.PDBTunnelExporter;
import com.caversoft.caverapi.caver2.importexport.PyMolExporter;
import com.caversoft.caverapi.caver2.importexport.TXTExporter;
import com.caversoft.caverapi.caver3.api.Caver3Params;
import com.caversoft.caverapi.caver3.api.TunnelMerger;
import com.caversoft.color.Color;
import com.caversoft.color.gui.ColorChooser;
import com.caversoft.color.gui.ColorableComponent;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.graph.GraphController;
import com.caversoft.graph.GraphListener;
import com.caversoft.loader.stl.STLStructureExporterDlg;
import com.caversoft.loader.stl.STLStructureFileFilter;
import com.caversoft.loader.txt.TXTFileFilter;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.color.TunnelColorController;
import com.caversoft.tunnel.color.strategy.TunnelSimpleUniformColoringStrategy;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.util.TunnelUtils;
import cz.caver.asymmetric.renderer.AsymmetricRenderingType;
import cz.caver.controller.info.ChannelInfoDialog;
import cz.caver.gui.functions.Functions;
import cz.visitlab.gui.molecule.structure.StructureTopComponent;
import cz.caver.gui.utilities.RenameDialog;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.RenderingType;
import cz.caver.renderer.TunnelRenderingListener;
import cz.caver.renderer.TunnelRenderingType;
import cz.caver.renderer.renderable.RenderableChannelStateListener;
import cz.caver.tunnelgraph.tunnels.GraphTunnelEvent;
import cz.caver.tunnelgraph.tunnels.GraphTunnelListener;
import cz.caver.tunnelgraph.tunnels.TunnelGraphController;
import cz.visitlab.gui.controls.actions.MenuAction;
import cz.visitlab.gui.controls.actions.SwitchableButtonAction;
import cz.visitlab.gui.molecule.MolecularDataPanel;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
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
import javax.vecmath.Vector4f;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * A data panel which represents and controls a set of tunnels computed for a single structure and binding site (i.e.,
 * starting position).
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:caver@caver.cz">Caver Team</a>
 */
public class TunnelPanel extends MolecularDataPanel implements ColorableComponent, GraphListener, GraphTunnelListener, TunnelListener, TunnelRenderingListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The instance of the graph controller.
     */
    protected final GraphController graphController = Lookup.getDefault().lookup(GraphController.class);
    /**
     * The instance of the tunnel graph controller.
     */
    protected final TunnelGraphController tunnelGraphController = Lookup.getDefault().lookup(TunnelGraphController.class);
    /**
     * The instance of the color controller.
     */
    protected final TunnelColorController tunnelColorController = Lookup.getDefault().lookup(TunnelColorController.class);
    /**
     * The parent tunnel result panel.
     */
    protected final TunnelResultPanel parentTunnelResultPanel;
    /**
     * The label controlling the depiction of the tunnel graph.
     */
    protected final SwitchableButtonAction graphSwitch;

//==============================================================================
// Constructors
//==============================================================================
    public TunnelPanel(final Tunnel tunnel, TunnelResultPanel parent) {
        super("/resources/channel_subdivision.png", 20, true);

        // Sets the controled tunnel and refreshes the title and tool tip.
        this.tunnel = tunnel;
        this.parentTunnelResultPanel = parent;
        refreshTitleAndToolTip();

        graphSwitch = registerSwitchAction(
                "", "Hide graph", getIcon("/resources/graph_on.png"),
                "", "Show graph", getIcon("/resources/graph_off.png"),
                ControlsLocation.RIGHT, this::openGraph
        );
        graphSwitch.updateState(false);

        MenuAction visualization = registerMenuAction("", "Visualization", getIcon("/resources/channel_subdivision.png"), ControlsLocation.RIGHT);

        originalConstructor(tunnel, parent);
    }

//==============================================================================
// AbstractControlPanel
//==============================================================================   
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the tunnel corresponding to this panel will be removed.
     */
    @Override
    public void onPanelClosed() {
        Map<Integer, Tunnel> tunnelsToRemove = new HashMap<>();

        if (tunnelController.getActiveTunnelCount() > 0 && tunnelController.isActive(tunnel)) {
            if (parentTunnelResultPanel.getTunnelResult().hasAllTunnelsActive()) {
                tunnelController.removeTunnelResult(parentTunnelResultPanel.getStructure(), parentTunnelResultPanel.getTunnelResult());
            }
            List<Tunnel> tunnels = new ArrayList<>(tunnelController.getActiveTunnels());

            for (int i = tunnels.size() - 1; i >= 0; i--) {
                Tunnel t = tunnels.get(i);
                // remove only tunnels within the same result
                if (tunnel.getTunnelResult().equals(t.getTunnelResult())) {
                    tunnelsToRemove.put(t.getPriority(), t);
                }
            }
        } else {
            tunnelsToRemove.put(tunnel.getPriority(), tunnel);
        }

        // find merged tunnels if exist and remove them if necessary
        for (Tunnel merged : tunnel.getTunnelResult().getMergedTunnels()) {
            boolean remove = false;
            for (Integer priority : merged.getMergedTunnelsPriorities()) {
                if (tunnelsToRemove.containsKey(priority)) {
                    if (remove || Dialogs.removeMergedTunnelConfirmation(tunnel.getTunnelResult().getTunnelByPriority(priority).toString(), merged.toString())) {
                        tunnelsToRemove.put(merged.getPriority(), merged);
                        remove = true;
                    } else {
                        tunnelsToRemove.remove(priority);
                    }
                }
            }
        }

        // removes all tunnels
        for (Tunnel t : tunnelsToRemove.values()) {
            tunnelController.removeTunnel(parentTunnelResultPanel.getStructure(), parentTunnelResultPanel.getTunnelResult(), t);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * The method returns the name of the corresponding tunnel.
     */
    @Override
    protected String getTitle() {
        return tunnel.getName();
    }

    /**
     * {@inheritDoc}
     * <p>
     * The method returns the tool tip of the corresponding tunnel.
     */
    @Override
    protected String getToolTip() {
        return tunnelController.getToolTipText(tunnel);
    }

//==============================================================================
// ActivatableControlPanel
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the method also activates the merge action if available.
     */
    @Override
    protected void wrapperPanelMousePressedMy(MouseEvent evt) {
        super.wrapperPanelMousePressedMy(evt);

        if (evt.getButton() == MouseEvent.BUTTON3) {
            String tooltipMessage = isMergeAvailable();
            if (tooltipMessage == null || tooltipMessage.isEmpty()) {
                mergeMenuItem.setEnabled(true);
            } else {
                mergeMenuItem.setEnabled(false);
                mergeMenuItem.setToolTipText(tooltipMessage);
            }
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * This method uses the number of active tunnels to determine the number of active panels.
     */
    @Override
    protected boolean isMultiplePanelsActive() {
        return tunnelController.getActiveTunnelCount() > 1;
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the corresponding tunnel (and potentially some other tunnels) will be deactivated according to the
     * specified rules.
     */
    @Override
    public void activateImpl(ActivationRules rules) {
        switch (rules) {
            case ACTIVATE_THIS_AND_KEEP_REST:
                tunnelController.addActiveTunnel(tunnel);
                break;
            case ACTIVATE_ALL_FROM_LAST_TO_THIS:
                List<Tunnel> tunnelsToActivate = tunnelController.getTunnelsToActivate(tunnel);
                if (tunnelsToActivate != null) {
                    tunnelController.addActiveTunnels(tunnelsToActivate);
                }
                break;
            case ACTIVATE_THIS_AND_DEACTIVATE_REST:
                tunnelController.setActiveTunnel(tunnel);
                break;
            case UI_UPDATE_ONLY:
                // do nothing
                break;
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the corresponding tunnel (and potentially some other tunnels) will be deactivated according to the
     * specified rules.
     */
    @Override
    public void deactivateImpl(DeactivationRules rules) {
        switch (rules) {
            case DEACTIVATE_THIS_AND_KEEP_REST:
                tunnelController.removeActiveTunnel(tunnel);
                break;
            case KEEP_THIS_DEACTIVATE_REST:
                tunnelController.setActiveTunnel(tunnel);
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
     * When invoked the visibility of the tunnel corresponding to this panel will be updated.
     */
    @Override
    protected void visibleSwitchMousePressed() {
        boolean state = !visibleSwitch.getState();
        if (tunnelController.isActive(tunnel)) {
            for (Tunnel t : tunnelController.getActiveTunnels()) {
                renderManager.setRenderableTunnelVisible(t, state);
            }
        } else {
            renderManager.setRenderableTunnelVisible(tunnel, state);
        }
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Updates the label name and the panel tool tip.
     */
    public void updateNameAndToolTip() {
        nameLabel.setText(tunnel.getName());
        wrapperPanel_OLD.setToolTipText(tunnelController.getToolTipText(tunnel));
    }

//==============================================================================
// Methods (UI Actions)
//==============================================================================    
    protected void openGraph() {
        boolean state = !graphSwitch.getState();
        if (tunnelController.isActive(tunnel)) {
            StructureTopComponent tc = (StructureTopComponent) WindowManager.getDefault().findTopComponent(StructureTopComponent.UNIQUE_ID);
            Tunnel foreignTunnel = null;
            for (Tunnel t : tunnelController.getActiveTunnels()) {
                if (t.getStructure() == tunnel.getStructure()) {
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
    }

//==============================================================================
// TunnelListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the panel will be activated or deactivated depending on the current state of the corresponding
     * tunnel.
     */
    @Override
    public void activeTunnelsChanged(TunnelEvent e) {
        if (tunnelController.isActive(tunnel)) {
            activate(ActivationRules.UI_UPDATE_ONLY);
        } else {
            deactivate(DeactivationRules.UI_UPDATE_ONLY);
        }
        updateNameAndToolTip();
    }

//==============================================================================
// NOT CLEANDED
//==============================================================================    
    /**
     * Related tunnel.
     */
    private Tunnel tunnel;
    /**
     * Map of currently active channel rendering types and related menu items.
     */
    private Map<RenderingType, JMenuItem> tunnelRenderingMenuItems;
    /**
     * popup menu.
     */
    private JMenuItem renameMenuItem;
    private JMenuItem mergeMenuItem;
    private JMenuItem propertiesMenuItem;
    private JMenuItem removeMenuItem;
    private JMenuItem exportMenuItem;
    /**
     * Visualization popup menu.
     */
    private JPopupMenu visualizationPopupMenu;
    private JCheckBoxMenuItem channelDotsViewItem;
    private JCheckBoxMenuItem channelCenterlineViewItem;
    private JCheckBoxMenuItem channelPointsViewItem;
    private JCheckBoxMenuItem channelSpheresViewItem;
    //private JCheckBoxMenuItem channelReducedSurfaceViewItem;
    //private JCheckBoxMenuItem tunnelSurfaceItem;
    //private JCheckBoxMenuItem tunnelSubdivisionSurfaceItem;
    private JCheckBoxMenuItem tunnelDetailedSurfaceItem;
    private JCheckBoxMenuItem tunnelClusterCenterlineItem;
    private JCheckBoxMenuItem tunnelAsymmetricItem;
    /**
     * Icons paths.
     */
    static final String RENAME_ICON_PATH = "/resources/rename.png";
    static final String PROPERTIES_ICON_PATH = "/resources/properties.png";
    static final String CHANNEL_DOTS_ICON_PATH = "/resources/tunnel_points.png";
    static final String CHANNEL_CENTERLINE_ICON_PATH = "/resources/channel_centerline.png";
    static final String CHANNEL_POINTS_ICON_PATH = "/resources/channel_points.png";
    static final String CHANNEL_SPHERES_ICON_PATH = "/resources/channel_spheres.png";
    static final String CHANNEL_DETAILED_SURFACE_ICON_PATH = "/resources/tunnel_detailed_surface.png";
    static final String CHANNEL_SUBDIVISION_SURFACE_ICON_PATH = "/resources/channel_subdivision.png";
    //static final String CHANNEL_TUBE_ICON_PATH = "/resources/channel_subdivision.png";
    static final String CHANNEL_CLUSTERS_ICON_PATH = "/resources/tunnel_clusters.png";
    static final String CHANNEL_ASYMMETRIC_ICON_PATH = "/resources/channel_subdivision.png";
    static final String GRAPH_OFF_ICON_PATH = "/resources/graph_off.png";
    static final String GRAPH_ON_ICON_PATH = "/resources/graph_on.png";
    /**
     * Icons.
     */
    private final Icon graphOffIcon = new ImageIcon(this.getClass().getResource(GRAPH_OFF_ICON_PATH));
    private final Icon graphOnIcon = new ImageIcon(this.getClass().getResource(GRAPH_ON_ICON_PATH));

    public void originalConstructor(final Tunnel tunnel, TunnelResultPanel parent) {

        ///////////////////////////////////////////////////////////////
        //initComponents();
        wrapperPanel_OLD = new javax.swing.JPanel();
        channelPanel = new javax.swing.JPanel();
        closeButton = new javax.swing.JButton();
        nameLabel_OLD = new javax.swing.JLabel();
        visibleSwitch_OLD = new javax.swing.JLabel();
        treeLabel = new javax.swing.JLabel();
        colorSwitch = new javax.swing.JPanel();
        visualizationButton = new javax.swing.JLabel();
        tunnelGraphSwitch = new javax.swing.JLabel();

        updateNameAndToolTip();
        colorSwitch.setBackground(TunnelUtils.getColor(tunnel).toColor());

        tunnelRenderingMenuItems = new HashMap<>();

        visibleSwitch_OLD.setToolTipText("Hide");

        mergeMenuItem = new JMenuItem("Merge");
        exportMenuItem = new JMenuItem("Export \"" + this.tunnel.getName() + "\"");
        renameMenuItem = new JMenuItem("Rename...", new ImageIcon(this.getClass().getResource(RENAME_ICON_PATH)));
        propertiesMenuItem = new JMenuItem("Properties...", new ImageIcon(this.getClass().getResource(PROPERTIES_ICON_PATH)));
        removeMenuItem = new JMenuItem("Remove");

        visualizationPopupMenu = new JPopupMenu();
        visualizationPopupMenu.addPopupMenuListener(new PopupMenuListener() {
            @Override
            public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
                if (tunnelController.getActiveTunnelCount() > 1 && tunnelController.isActive(tunnel)) {
                    channelPointsViewItem.setEnabled(false);
                    //tunnelSurfaceItem.setEnabled(false);
                    tunnelDetailedSurfaceItem.setEnabled(false);
                } else {
                    channelPointsViewItem.setEnabled(true);
                    //tunnelSurfaceItem.setEnabled(true);
                    tunnelDetailedSurfaceItem.setEnabled(true);
                }
            }

            @Override
            public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {
            }

            @Override
            public void popupMenuCanceled(PopupMenuEvent e) {
            }
        });
        channelDotsViewItem = new JCheckBoxMenuItem("Points", new ImageIcon(this.getClass().getResource(CHANNEL_DOTS_ICON_PATH)));
        channelCenterlineViewItem = new JCheckBoxMenuItem("Centerline", new ImageIcon(this.getClass().getResource(CHANNEL_CENTERLINE_ICON_PATH)));
        channelPointsViewItem = new JCheckBoxMenuItem("Dots", new ImageIcon(this.getClass().getResource(CHANNEL_POINTS_ICON_PATH)));
        channelSpheresViewItem = new JCheckBoxMenuItem("Spheres", new ImageIcon(this.getClass().getResource(CHANNEL_SPHERES_ICON_PATH)));
        //channelReducedSurfaceViewItem = new JCheckBoxMenuItem("Tunnel Reduced Surface", new ImageIcon(this.getClass().getResource(CHANNEL_REDUCED_SURFACE_ICON_PATH)));
        //tunnelSurfaceItem = new JCheckBoxMenuItem("Tube Surface", new ImageIcon(this.getClass().getResource(CHANNEL_TUBE_ICON_PATH)));
        //tunnelSubdivisionSurfaceItem = new JCheckBoxMenuItem("Tunnel Subdivision Surface", new ImageIcon(this.getClass().getResource(CHANNEL_SUBDIVISION_SURFACE_ICON_PATH)));
        tunnelDetailedSurfaceItem = new JCheckBoxMenuItem("Detailed Surface", new ImageIcon(this.getClass().getResource(CHANNEL_DETAILED_SURFACE_ICON_PATH)));
        tunnelClusterCenterlineItem = new JCheckBoxMenuItem("Clusters (all snapshots in one)", new ImageIcon(this.getClass().getResource(CHANNEL_CLUSTERS_ICON_PATH)));
        tunnelAsymmetricItem = new JCheckBoxMenuItem("Asymmetric Surface", new ImageIcon(this.getClass().getResource(CHANNEL_ASYMMETRIC_ICON_PATH)));

        tunnelRenderingMenuItems.put(TunnelRenderingType.TUNNEL_DOTS, channelDotsViewItem);
        tunnelRenderingMenuItems.put(TunnelRenderingType.TUNNEL_CENTERLINE, channelCenterlineViewItem);
        tunnelRenderingMenuItems.put(TunnelRenderingType.TUNNEL_POINTS, channelPointsViewItem);
        tunnelRenderingMenuItems.put(TunnelRenderingType.TUNNEL_SPHERES, channelSpheresViewItem);
        //activeChannelViewMenuItems.put(ChannelRenderingType.CHANNEL_REDUCED_SURFACE, channelReducedSurfaceViewItem);
        //tunnelRenderingMenuItems.put(TunnelRenderingType.TUNNEL_SURFACE, tunnelSurfaceItem);
        //activeChannelViewMenuItems.put(ChannelRenderingType.TUNNEL_SUBDIVISION_SURFACE, tunnelSubdivisionSurfaceItem);
        tunnelRenderingMenuItems.put(TunnelRenderingType.TUNNEL_DETAILED_SURFACE, tunnelDetailedSurfaceItem);
        tunnelRenderingMenuItems.put(TunnelRenderingType.TUNNEL_CLUSTER_CENTERLINE, tunnelClusterCenterlineItem);
        tunnelRenderingMenuItems.put(AsymmetricRenderingType.TUNNEL_ASYMMETRIC, tunnelAsymmetricItem);

        channelDotsViewItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                changeTunnelRenderingStrategy(channelDotsViewItem.isSelected(), TunnelRenderingType.TUNNEL_DOTS);
            }
        });

        channelCenterlineViewItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                changeTunnelRenderingStrategy(channelCenterlineViewItem.isSelected(), TunnelRenderingType.TUNNEL_CENTERLINE);
            }
        });

        channelPointsViewItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                changeTunnelRenderingStrategy(channelPointsViewItem.isSelected(), TunnelRenderingType.TUNNEL_POINTS);
            }
        });

        channelSpheresViewItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                changeTunnelRenderingStrategy(channelSpheresViewItem.isSelected(), TunnelRenderingType.TUNNEL_SPHERES);
            }
        });

//        channelReducedSurfaceViewItem.addActionListener(new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e) {
//                if (channelReducedSurfaceViewItem.isSelected()) {
//                    renderManager.activateTunnelRenderingType(tunnel, ChannelRenderingType.CHANNEL_REDUCED_SURFACE);
//                } else {
//                    renderManager.deactivateTunnelRenderingType(tunnel, ChannelRenderingType.CHANNEL_REDUCED_SURFACE);
//                }
//            }
//        });
//        tunnelSurfaceItem.addActionListener(new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e) {
//                changeTunnelRenderingStrategy(tunnelSurfaceItem.isSelected(), TunnelRenderingType.TUNNEL_SURFACE);
//            }
//        });
//        tunnelSubdivisionSurfaceItem.addActionListener(new ActionListener() {
//            @Override
//            public void actionPerformed(ActionEvent e) {
//                if (tunnelSubdivisionSurfaceItem.isSelected()) {
//                    renderManager.activateTunnelRenderingType(tunnel, ChannelRenderingType.TUNNEL_SUBDIVISION_SURFACE);
//                } else {
//                    renderManager.deactivateTunnelRenderingType(tunnel, ChannelRenderingType.TUNNEL_SUBDIVISION_SURFACE);
//                }
//            }
//        });
        tunnelDetailedSurfaceItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                changeTunnelRenderingStrategy(tunnelDetailedSurfaceItem.isSelected(), TunnelRenderingType.TUNNEL_DETAILED_SURFACE);
            }
        });

        tunnelClusterCenterlineItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                changeTunnelRenderingStrategy(tunnelClusterCenterlineItem.isSelected(), TunnelRenderingType.TUNNEL_CLUSTER_CENTERLINE);
            }
        });

        tunnelAsymmetricItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                changeTunnelRenderingStrategy(tunnelAsymmetricItem.isSelected(), AsymmetricRenderingType.TUNNEL_ASYMMETRIC);
            }
        });

        exportMenuItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                try {
                    exportActionPerformed(evt);
                } catch (IOException ex) {
                    Exceptions.printStackTrace(ex);
                }
            }
        });

        // AJ: tunnel merging disabled
        // probably Ondra's multi site functionality, ask Bara for more info
//        mergeMenuItem.addActionListener(new ActionListener() {
//            @Override
//            public void actionPerformed(java.awt.event.ActionEvent evt) {
//                mergeActionPerformed(evt);
//            }
//        });
        renameMenuItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                renameActionPerformed(evt);
            }
        });

        propertiesMenuItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                propertiesActionPerformed(evt);
            }
        });

        removeMenuItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                closeButtonActionPerformed(evt);
            }
        });

        renderManager.addTunnelStateListener(tunnel, new RenderableChannelStateListener() {
            @Override
            public void visibleChanged(boolean visible) {
                visibleSwitch.updateState(visible);
                parentTunnelResultPanel.getVisibleSwitch().updateState(parentTunnelResultPanel.hasVisibleTunnels());
            }
        });

        visualizationPopupMenu.add(channelDotsViewItem);
        visualizationPopupMenu.add(channelCenterlineViewItem);
        visualizationPopupMenu.add(channelPointsViewItem);
        visualizationPopupMenu.add(channelSpheresViewItem);
        //visualizationPopupMenu.add(channelReducedSurfaceViewItem);
        //visualizationPopupMenu.add(tunnelSurfaceItem);
        //visualizationPopupMenu.add(tunnelSubdivisionSurfaceItem);
        visualizationPopupMenu.add(tunnelDetailedSurfaceItem);
        if (!tunnel.isPore()) {
            visualizationPopupMenu.add(tunnelAsymmetricItem);
        }
        if (parentTunnelResultPanel.getStructure().isDynamic()) {
            visualizationPopupMenu.add(tunnelClusterCenterlineItem);
        }
        popupMenu.add(exportMenuItem);
        popupMenu.addSeparator();
        // AJ: tunnel merging disabled
        // probably Ondra's multi site functionality, ask Bara for more info
//        popupMenu.add(mergeMenuItem);
        popupMenu.add(renameMenuItem);
        //popupMenu.add(propertiesMenuItem);
        popupMenu.addSeparator();
        popupMenu.add(removeMenuItem);

        updateVisualizationMenu();

        init();
    }

    private void init() {
        graphController.addListener(this);
        //tunnelController.addTunnelEventListener(this);
        tunnelGraphController.addListener(this);
        renderManager.addTunnelRenderingListener(this);
    }

    private void changeTunnelRenderingStrategy(boolean state, RenderingType type) {
        if (state) {
            if (tunnelController.isActive(tunnel)) {
                renderManager.activateTunnelRenderingType(tunnelController.getActiveTunnels(), type);
            } else {
                renderManager.activateTunnelRenderingType(tunnel, type);
            }
        } else {
            if (tunnelController.isActive(tunnel)) {
                renderManager.deactivateTunnelRenderingType(tunnelController.getActiveTunnels(), type);
            } else {
                renderManager.deactivateTunnelRenderingType(tunnel, type);
            }
        }
    }

    public boolean isGraphOn() {
        return graphSwitch.getState();
    }

    public Map<RenderingType, JMenuItem> getActiveChannelViewMenuItems() {
        return Collections.unmodifiableMap(tunnelRenderingMenuItems);
    }

    @Override
    public void applyColor(Color color) {
        ColoringStrategy uniform = tunnelColorController.getColoringStrategy(
                TunnelColorController.getDefault().UNIFORM_COLORING_TYPE,
                TunnelSimpleUniformColoringStrategy.NAME);

        if (tunnelController.isActive(tunnel)) {
            tunnelColorController.applyColoringStrategy(uniform);
            for (Tunnel t : tunnelController.getActiveTunnels()) {
                tunnelColorController.setColoringStrategy(uniform, t);
                tunnelColorController.setColor(t, TunnelColorController.getDefault().UNIFORM_COLORING_TYPE, t.getId(), color);
            }
        } else {
            tunnelColorController.setColoringStrategy(uniform, tunnel);
            tunnelColorController.setColor(tunnel, TunnelColorController.getDefault().UNIFORM_COLORING_TYPE, tunnel.getId(), color);
        }

        if (tunnel.getTunnelResult().getTunnels().indexOf(tunnel) == 0) {
            parentTunnelResultPanel.setColorSwitchColor(color);
        }
    }

    public Color refreshColorSwitch() {
        Color color = TunnelUtils.getColor(tunnel);
        colorSwitch.setBackground(color.toColor());
        return color;
    }

//    public void setSelected(boolean selected) {
//        this.selected = selected;
//        channelPanel.setBackground(selected ? Color.LIGHT_ORANGE_BACKGROUND : Color.LIGHT_GRAY);
//        closeButton.setBackground(selected ? Color.LIGHT_ORANGE_BACKGROUND : Color.LIGHT_GRAY);
//        // xjurc - never visible (bug), but caused slowness when removing hundreds of tunnel
////        parentTunnelSetPanel.getParentStructurePanel().clearAllTunnelBorderHighlights();
//    }
    public boolean showGraph(boolean visibility) {
        if (!prepareGraph()) {
            return false;
        }
        //If graph wasn't already active and we want it to be, send request.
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
                //graphController.requestGraphTopComponentOpen();
            }
        }

        if (visibility) {
            if (tunnelGraphController != null) {
                tunnelGraphController.addTunnel(tunnel.getStructure(), tunnel);
            }
            graphController.addTunnel(tunnel);
        } else {
            if (tunnelGraphController != null) {
                tunnelGraphController.removeTunnel(tunnel);
            }
            graphController.removeTunnel(tunnel);
        }

        parentTunnelResultPanel.markGraphVisibility(parentTunnelResultPanel.hasAllGraphsOn());

        return true;
    }

    private void mergeActionPerformed(java.awt.event.ActionEvent evt) {
        List<Tunnel> tunnels = new ArrayList<>(tunnelController.getActiveTunnels());

        Tunnel mergedTunnel = TunnelMerger.merge(tunnels.get(0), tunnels.get(1));

        if (mergedTunnel != null) {
            Caver3Params params = tunnelController.getParams(tunnel.getTunnelResult());
            //tunnelController.removeTunnelResult(tunnel.getStructure(), tunnel.getTunnelResult());
            //tunnelController.addTunnelResult(tunnel.getStructure(), tunnel.getTunnelResult(), params);
            tunnelController.refreshTunnelResult(tunnel.getStructure(), tunnel.getTunnelResult(), params);

            RenderingRefresher.requestRefresh();
        }
    }

    /**
     * Invoked when a user clicks on the export tunnel popup menu item. When invoked the method exports the tunnel to
     * PDB.
     *
     * @param evt the event responsible for invocation of this method.
     */
    private void exportActionPerformed(java.awt.event.ActionEvent evt) throws IOException {
        Structure structure = this.parentTunnelResultPanel.getStructure();

        String filename = structure.getName() + "_" + this.tunnel.getName().replace(" ", "");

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

                    int currSnap = this.tunnel.getStructure().getCurrentKeyframe();

                    Exporter exporter = null;
                    if (chooser.getSelectedFile().getName().contains(".py") || chooser.getFileFilter().equals(pyMolFilter)) {
                        exporter = new PyMolExporter(file);

                        ((PyMolExporter) exporter).exportChannel(this.tunnel.getTunnelSnapshotById(currSnap));

                    } else if (chooser.getSelectedFile().getName().contains(".txt") || chooser.getFileFilter().equals(txtFilter)) {
                        exporter = new TXTExporter(file);

                        TunnelResult result = this.parentTunnelResultPanel.getTunnelResult();

                        ((TXTExporter) exporter).exportStatic(this.tunnel, this.tunnel.getStructure(), result.getIncludedItems(), result.getBindingSite().getPosition());
                    } else if (chooser.getSelectedFile().getName().contains(".stl") || chooser.getFileFilter().equals(stlFilter)) {
                        List<Vector4f> spheres = this.tunnel.getTunnelSnapshots().get(0).getSpheres();

                        STLStructureExporterDlg dlg = new STLStructureExporterDlg(null, true);
                        dlg.setVisible(true);

                        if (dlg.getDialogResult() == 1) {
                            Functions.exportTunnelSurfaceToSTL(file, tunnel.getStructure(), spheres, dlg.getScale());
                        }
                    } else if (chooser.getSelectedFile().getName().contains(".pdb") || chooser.getFileFilter().equals(pdbFilter)) {
                        exporter = new PDBTunnelExporter(file);
                        ((PDBTunnelExporter) exporter).saveToFile(this.tunnel);
                    }

                    if (exporter != null) {
                        exporter.close();
                    }
                }
            }
        }
    }

    /**
     * Checks if a tunnel with the same name already exists.
     *
     * @param name
     *
     * @return
     */
    private boolean isValidTunnelName(String name) {
        for (Tunnel t : tunnel.getTunnelResult().getTunnels()) {
            if (t.getName().toLowerCase().equals(name.toLowerCase())) {
                return false;
            }
        }

        return true;
    }

    private void propertiesActionPerformed(java.awt.event.ActionEvent evt) {
        ChannelInfoDialog dialog = new ChannelInfoDialog(WindowManager.getDefault().getMainWindow(), this.parentTunnelResultPanel.getStructure());
        dialog.setChannel(this.tunnel.getTunnelSnapshotById(0));
        dialog.setVisible(true);
    }

    private void renameActionPerformed(java.awt.event.ActionEvent evt) {
        RenameDialog dialog = new RenameDialog(WindowManager.getDefault().getMainWindow(), true, "Rename Channel", "resources/rename.png", "New name:");
        dialog.setText(tunnel.getName());
        dialog.setVisible(true);
        if (dialog.getReturnStatus() == 1) {
            if (isValidTunnelName(dialog.getText())) {
                tunnel.setName(dialog.getText());
                tunnelController.fireActiveTunnelsChangedEvent(tunnel.getTunnelResult(), tunnel);
            } else {
                Dialogs.tunnelWithTheSameNameAlreadyExists(dialog.getText());
            }
        }
    }

    /**
     * This method is called from within the constructor to initialize the form. WARNING: Do NOT modify this code. The
     * content of this method is always regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        wrapperPanel_OLD = new javax.swing.JPanel();
        channelPanel = new javax.swing.JPanel();
        closeButton = new javax.swing.JButton();
        nameLabel_OLD = new javax.swing.JLabel();
        visibleSwitch_OLD = new javax.swing.JLabel();
        treeLabel = new javax.swing.JLabel();
        colorSwitch = new javax.swing.JPanel();
        visualizationButton = new javax.swing.JLabel();
        tunnelGraphSwitch = new javax.swing.JLabel();

        setBorder(javax.swing.BorderFactory.createEmptyBorder(1, 0, 0, 0));

        wrapperPanel_OLD.setBackground(Color.LIGHT_GRAY);
        wrapperPanel_OLD.setBorder(javax.swing.BorderFactory.createLineBorder(Color.LIGHT_GRAY));
        wrapperPanel_OLD.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                wrapperPanel_OLDMousePressed(evt);
            }
        });

        channelPanel.setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 7, 2, 2));

        closeButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/close.png"))); // NOI18N
        closeButton.setToolTipText(org.openide.util.NbBundle.getMessage(TunnelPanel.class, "TunnelPanel.closeButton.toolTipText")); // NOI18N
        closeButton.setMaximumSize(new java.awt.Dimension(17, 17));
        closeButton.setMinimumSize(new java.awt.Dimension(17, 17));
        closeButton.setPreferredSize(new java.awt.Dimension(17, 17));
        closeButton.setVerticalAlignment(javax.swing.SwingConstants.TOP);
        closeButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                closeButtonActionPerformed(evt);
            }
        });

        nameLabel_OLD.setFont(new java.awt.Font("Tahoma", 2, 10)); // NOI18N
        nameLabel_OLD.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/channel_subdivision.png"))); // NOI18N
        nameLabel_OLD.setText(org.openide.util.NbBundle.getMessage(TunnelPanel.class, "TunnelPanel.nameLabel_OLD.text")); // NOI18N
        nameLabel_OLD.setMaximumSize(new java.awt.Dimension(500, 17));
        nameLabel_OLD.setMinimumSize(new java.awt.Dimension(100, 17));
        nameLabel_OLD.setPreferredSize(new java.awt.Dimension(100, 17));
        nameLabel_OLD.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);

        visibleSwitch_OLD.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/visible.png"))); // NOI18N
        visibleSwitch_OLD.setText(org.openide.util.NbBundle.getMessage(TunnelPanel.class, "TunnelPanel.visibleSwitch_OLD.text")); // NOI18N
        visibleSwitch_OLD.setMaximumSize(new java.awt.Dimension(18, 16));
        visibleSwitch_OLD.setMinimumSize(new java.awt.Dimension(18, 16));
        visibleSwitch_OLD.setPreferredSize(new java.awt.Dimension(18, 16));
        visibleSwitch_OLD.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                visibleSwitch_OLDMousePressed(evt);
            }
        });

        treeLabel.setFont(new java.awt.Font("Tahoma", 1, 10)); // NOI18N
        treeLabel.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/tree.png"))); // NOI18N
        treeLabel.setVerticalAlignment(javax.swing.SwingConstants.BOTTOM);
        treeLabel.setMaximumSize(new java.awt.Dimension(500, 17));
        treeLabel.setMinimumSize(new java.awt.Dimension(100, 14));
        treeLabel.setPreferredSize(new java.awt.Dimension(100, 14));

        colorSwitch.setBorder(javax.swing.BorderFactory.createLineBorder(Color.DARK_GRAY));
        colorSwitch.setToolTipText(org.openide.util.NbBundle.getMessage(TunnelPanel.class, "TunnelPanel.colorSwitch.toolTipText")); // NOI18N
        colorSwitch.setMaximumSize(new java.awt.Dimension(13, 13));
        colorSwitch.setMinimumSize(new java.awt.Dimension(13, 13));
        colorSwitch.setPreferredSize(new java.awt.Dimension(13, 13));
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
        visualizationButton.setText(org.openide.util.NbBundle.getMessage(TunnelPanel.class, "TunnelPanel.visualizationButton.text")); // NOI18N
        visualizationButton.setToolTipText(org.openide.util.NbBundle.getMessage(TunnelPanel.class, "TunnelPanel.visualizationButton.toolTipText")); // NOI18N
        visualizationButton.setMaximumSize(new java.awt.Dimension(18, 16));
        visualizationButton.setMinimumSize(new java.awt.Dimension(18, 16));
        visualizationButton.setPreferredSize(new java.awt.Dimension(18, 16));
        visualizationButton.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                visualizationButtonMousePressed(evt);
            }
        });

        tunnelGraphSwitch.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/graph_off.png"))); // NOI18N
        tunnelGraphSwitch.setText(org.openide.util.NbBundle.getMessage(TunnelPanel.class, "TunnelPanel.tunnelGraphSwitch.text")); // NOI18N
        tunnelGraphSwitch.setToolTipText(org.openide.util.NbBundle.getMessage(TunnelPanel.class, "TunnelPanel.tunnelGraphSwitch.toolTipText")); // NOI18N
        tunnelGraphSwitch.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                tunnelGraphSwitchMouseClicked(evt);
            }
        });

        javax.swing.GroupLayout channelPanelLayout = new javax.swing.GroupLayout(channelPanel);
        channelPanel.setLayout(channelPanelLayout);
        channelPanelLayout.setHorizontalGroup(
            channelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(channelPanelLayout.createSequentialGroup()
                .addComponent(treeLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 9, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(nameLabel_OLD, javax.swing.GroupLayout.DEFAULT_SIZE, 116, Short.MAX_VALUE)
                .addGap(18, 36, Short.MAX_VALUE)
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
        channelPanelLayout.setVerticalGroup(
            channelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(nameLabel_OLD, javax.swing.GroupLayout.Alignment.CENTER, javax.swing.GroupLayout.PREFERRED_SIZE, 17, javax.swing.GroupLayout.PREFERRED_SIZE)
            .addComponent(visibleSwitch_OLD, javax.swing.GroupLayout.Alignment.CENTER, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
            .addComponent(colorSwitch, javax.swing.GroupLayout.Alignment.CENTER, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
            .addComponent(visualizationButton, javax.swing.GroupLayout.Alignment.CENTER, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
            .addComponent(tunnelGraphSwitch, javax.swing.GroupLayout.Alignment.CENTER)
            .addComponent(closeButton, javax.swing.GroupLayout.Alignment.CENTER, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
            .addComponent(treeLabel, javax.swing.GroupLayout.Alignment.CENTER, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
        );

        javax.swing.GroupLayout wrapperPanel_OLDLayout = new javax.swing.GroupLayout(wrapperPanel_OLD);
        wrapperPanel_OLD.setLayout(wrapperPanel_OLDLayout);
        wrapperPanel_OLDLayout.setHorizontalGroup(
            wrapperPanel_OLDLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(channelPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        wrapperPanel_OLDLayout.setVerticalGroup(
            wrapperPanel_OLDLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(channelPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(wrapperPanel_OLD, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(wrapperPanel_OLD, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
        );
    }// </editor-fold>//GEN-END:initComponents

    private void wrapperPanel_OLDMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_wrapperPanel_OLDMousePressed
        // if left mouse button is pressed, chanel is selected/deselected
//        if (evt.getButton() == 1) {
//            if (!active) {
//                if (evt.isControlDown()) {
//                    tunnelController.addActiveTunnel(tunnel);
//                    //channelController.addActiveTunnels(structure);
//                } else if (evt.isShiftDown()) {
//                    List<Tunnel> tunnelsToActivate = tunnelController.getTunnelsToActivate(tunnel);
//                    if (tunnelsToActivate != null) {
//                        tunnelController.addActiveTunnels(tunnelsToActivate);
//                    }
//                } else {
//                    tunnelController.setActiveTunnel(tunnel);
//                }
//            } else {
//                if ((tunnelController.getActiveTunnelCount() > 1) && (!evt.isControlDown())) {
//                    tunnelController.setActiveTunnel(tunnel);
//                } else {
//                    tunnelController.removeActiveTunnel(tunnel);
//                }
//            }
//        } else if (evt.getButton() == 3) {
//
//            String tooltipMessage = isMergeAvailable();
//
//            if (tooltipMessage == null || tooltipMessage.isEmpty()) {
//                mergeMenuItem.setEnabled(true);
//            } else {
//                mergeMenuItem.setEnabled(false);
//                mergeMenuItem.setToolTipText(tooltipMessage);
//            }
//
//            popupMenu.show(this, evt.getX(), evt.getY());
//        }
    }//GEN-LAST:event_wrapperPanel_OLDMousePressed

    private void colorSwitchMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_colorSwitchMouseClicked
        if (evt.getButton() == 1) {
            ColorChooser dialog = new ColorChooser("Set color for " + tunnel.toString(), this, colorSwitch.getBackground());
            dialog.setVisible(true);
            if (dialog.getReturnStatus() == 1) {
                if (tunnelController.isActive(tunnel)) {
                    StructureTopComponent tc = (StructureTopComponent) WindowManager.getDefault().findTopComponent(StructureTopComponent.UNIQUE_ID);
                    for (Tunnel t : tunnelController.getActiveTunnels()) {
                        TunnelPanel tp = tc.getStructurePanel(t.getStructure()).getTunnelResultPanel(t.getTunnelResult()).getTunnelPanel(t);
                        tp.applyColor(dialog.getColor());
                    }
                } else {
                    applyColor(dialog.getColor());
                }
            }
        }
    }//GEN-LAST:event_colorSwitchMouseClicked

    private void visualizationButtonMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_visualizationButtonMousePressed
        if (evt.getButton() == 1) {
            //updateVisualizationMenu();
            visualizationPopupMenu.show(visualizationButton, evt.getX(), evt.getY());
            highlightPanel();
        }
    }//GEN-LAST:event_visualizationButtonMousePressed

    private void tunnelGraphSwitchMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_tunnelGraphSwitchMouseClicked
        if (evt.getButton() == 1) {
            boolean state = !graphSwitch.getState();
            if (tunnelController.isActive(tunnel)) {
                StructureTopComponent tc = (StructureTopComponent) WindowManager.getDefault().findTopComponent(StructureTopComponent.UNIQUE_ID);
                Tunnel foreignTunnel = null;
                for (Tunnel t : tunnelController.getActiveTunnels()) {
                    if (t.getStructure() == tunnel.getStructure()) {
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
        }
    }//GEN-LAST:event_tunnelGraphSwitchMouseClicked

    private void closeButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_closeButtonActionPerformed
        Map<Integer, Tunnel> tunnelsToRemove = new HashMap<>();

        if (tunnelController.getActiveTunnelCount() > 0 && tunnelController.isActive(tunnel)) {
            if (parentTunnelResultPanel.getTunnelResult().hasAllTunnelsActive()) {
                tunnelController.removeTunnelResult(parentTunnelResultPanel.getStructure(), parentTunnelResultPanel.getTunnelResult());
            }
            List<Tunnel> tunnels = new ArrayList<>(tunnelController.getActiveTunnels());

            for (int i = tunnels.size() - 1; i >= 0; i--) {
                Tunnel t = tunnels.get(i);
                // remove only tunnels within the same result
                if (tunnel.getTunnelResult().equals(t.getTunnelResult())) {
                    tunnelsToRemove.put(t.getPriority(), t);
                }
            }
        } else {
            tunnelsToRemove.put(tunnel.getPriority(), tunnel);
        }

        // find merged tunnels if exist and remove them if necessary
        for (Tunnel merged : tunnel.getTunnelResult().getMergedTunnels()) {
            boolean remove = false;
            for (Integer priority : merged.getMergedTunnelsPriorities()) {
                if (tunnelsToRemove.containsKey(priority)) {
                    if (remove || Dialogs.removeMergedTunnelConfirmation(tunnel.getTunnelResult().getTunnelByPriority(priority).toString(), merged.toString())) {
                        tunnelsToRemove.put(merged.getPriority(), merged);
                        remove = true;
                    } else {
                        tunnelsToRemove.remove(priority);
                    }
                }
            }
        }

        // removes all tunnels
        for (Tunnel t : tunnelsToRemove.values()) {
            tunnelController.removeTunnel(parentTunnelResultPanel.getStructure(), parentTunnelResultPanel.getTunnelResult(), t);
        }
    }//GEN-LAST:event_closeButtonActionPerformed

    private void visibleSwitch_OLDMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_visibleSwitch_OLDMousePressed
        if (evt.getButton() == 1) {
            boolean state = !visibleSwitch.getState();
            if (tunnelController.isActive(tunnel)) {
                for (Tunnel t : tunnelController.getActiveTunnels()) {
                    renderManager.setRenderableTunnelVisible(t, state);
                }
            } else {
                renderManager.setRenderableTunnelVisible(tunnel, state);
            }
        }
    }//GEN-LAST:event_visibleSwitch_OLDMousePressed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JPanel channelPanel;
    private javax.swing.JButton closeButton;
    private javax.swing.JPanel colorSwitch;
    private javax.swing.JLabel nameLabel_OLD;
    private javax.swing.JLabel treeLabel;
    private javax.swing.JLabel tunnelGraphSwitch;
    private javax.swing.JLabel visibleSwitch_OLD;
    private javax.swing.JLabel visualizationButton;
    private javax.swing.JPanel wrapperPanel_OLD;
    // End of variables declaration//GEN-END:variables

    public void toggleBorderHighlight(boolean highlight) {
        if (highlight) {
            wrapperPanel_OLD.setBorder(BorderFactory.createLineBorder(Color.DARK_GRAY, 1));
        } else {
            wrapperPanel_OLD.setBorder(BorderFactory.createLineBorder(Color.LIGHT_GRAY, 1));
        }
    }

    private void highlightPanel() {
        // xjurc - never visible (bug), but could cause slowness (see above)
//        parentTunnelSetPanel.getParentStructurePanel().clearAllTunnelBorderHighlights();
        toggleBorderHighlight(true);
    }

    @Override
    public void tunnelsAddedToGraph(List<Tunnel> tunnels) {
        if (tunnels.contains(tunnel)) {
            graphSwitch.updateState(true);
        }
    }

    @Override
    public void tunnelsRemovedFromGraph(List<Tunnel> tunnels) {
        if (tunnels.contains(tunnel)) {
            graphSwitch.updateState(false);
        }
    }

    private boolean prepareGraph() {
        //Check whether the new tunnel belongs to same structure as the ones already in graph
        Structure structure = tunnelGraphController.getCurrentStruture();
        if (structure == null || structure == parentTunnelResultPanel.getStructure()) {
            return true;
        }
        JOptionPane.showMessageDialog(null, "Tip: For comparsion of tunnels from different structures use the Freeze button.",
                "Information", JOptionPane.INFORMATION_MESSAGE);
        return false;
    }

    /**
     * Activates items corresponding to active rendering strategies.
     */
    private void updateVisualizationMenu() {
        for (JMenuItem item : tunnelRenderingMenuItems.values()) {
            item.setSelected(false);
        }
        for (RenderingType rt : renderManager.getRenderableTunnel(tunnel).getRenderingTypes()) {
            if (tunnelRenderingMenuItems.containsKey(rt)) {
                tunnelRenderingMenuItems.get(rt).setSelected(true);
            }
        }
    }

    @Override
    public void tunnelRenderingTypeActivated(Collection<Tunnel> tunnels, RenderingType type) {
        if (tunnelRenderingMenuItems.containsKey(type) && tunnels.contains(tunnel)) {
            tunnelRenderingMenuItems.get(type).setSelected(true);
        }
    }

    private void deactivateAllTunnelRenderingMenuItems() {
        for (RenderingType renderingType : tunnelRenderingMenuItems.keySet()) {
            tunnelRenderingMenuItems.get(renderingType).setSelected(false);
        }
    }

    @Override
    public void tunnelRenderingTypeSet(Collection<Tunnel> tunnels, RenderingType type) {
        if (tunnelRenderingMenuItems.containsKey(type) && tunnels.contains(tunnel)) {
            deactivateAllTunnelRenderingMenuItems();
            tunnelRenderingMenuItems.get(type).setSelected(true);
            //updateVisualizationMenu();
        }
    }

    @Override
    public void tunnelRenderingTypeDeactivated(Collection<Tunnel> tunnels, RenderingType type) {
        if (tunnelRenderingMenuItems.containsKey(type) && tunnels.contains(tunnel)) {
            tunnelRenderingMenuItems.get(type).setSelected(false);
        }
    }

    @Override
    public void tunnelRenderingTypesChanged() {
        // no reaction
    }

    @Override
    public void tunnelRenderingStarted() {
        // no reaction
    }

    @Override
    public void tunnelRenderingFinished() {
        // no reaction
    }

    @Override
    public void tunnelAdded(GraphTunnelEvent event) {
        if (event.getTunnel() == tunnel) {
            graphSwitch.updateState(true);
        }
    }

    @Override
    public void tunnelRemoved(GraphTunnelEvent event) {
        if (event.getTunnel() == tunnel) {
            graphSwitch.updateState(false);
        }
    }

    @Override
    public void tunnelChanged(GraphTunnelEvent event) {
        // nothing
    }

    /**
     * Test whether tunnels merging is possible. Merged can be only two tunnels from within one tunnel result.
     *
     * @return
     */
    public String isMergeAvailable() {
        Set<TunnelResult> results = new HashSet<>();
        Set<Tunnel> tunnels = tunnelController.getActiveTunnels();

        for (Tunnel t : tunnels) {
            results.add(t.getTunnelResult());
        }

        for (Tunnel t : tunnels) {
            if (t.isMerged()) {
                return "Tunnels cannot be merged! A tunnel created by merging cannot be merged again.";
            }
        }

        if (results.size() > 1) {
            return "Tunnels cannot be merged! Only tunnels from within one set can be merged.";
        }

        if (tunnels.size() != 2) {
            return "You have to select exactly two tunnels.";
        }

        return "";
    }

    @Override
    public void refreshTunnelResultEvent(TunnelEvent e) {
        // nothing
    }

    @Override
    public void tunnelResultAdded(TunnelEvent e) {
        throw new UnsupportedOperationException("Not supported yet.");
    }

    @Override
    public void tunnelResultRemoved(TunnelEvent e) {
        throw new UnsupportedOperationException("Not supported yet.");
    }

    @Override
    public void tunnelRemoved(TunnelEvent e) {
        throw new UnsupportedOperationException("Not supported yet.");
    }

    @Override
    public void activeTunnelSetsChanged() {
        throw new UnsupportedOperationException("Not supported yet.");
    }

}
