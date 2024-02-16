package com.caversoft.statistics.gui;

import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StorableStructure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.tunnel.model.StorableTunnelResult;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.caverapi.caver3.api.Caver3;
import com.caversoft.configuration.Configuration;
import com.caversoft.log.Log;
import com.caversoft.statistics.table.StatisticsTableClickedEvent;
import com.caversoft.statistics.table.StatisticsTableClickedListener;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.gui.StorablePanel;
import cz.caver.workspace.Priority;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.WorkspaceListener;
import cz.caver.workspace.WorkspaceUtils;
import cz.caver.workspace.annotation.WorkspaceMember;
import cz.visitlab.core.assertion.Assert;
import java.awt.Component;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.windows.TopComponent;

/**
 * Tunnel statistics window.
 */
@ConvertAsProperties(dtd = "-//cz.caver.gui.statistics//ComputationStatistics//EN", autostore = false)
//@TopComponent.Description(preferredID = StatisticsTopComponent.ID, iconBase = "resources/tunnel_statistics.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
//@TopComponent.Registration(mode = "controller", openAtStartup = false, position = 100)
//@ActionID(category = "Window", id = "cz.caver.gui.statistics.ComputationStatisticsTopComponent")
//@ActionReference(path = "Menu/Tunnel", position = 30)
//@TopComponent.OpenActionRegistration(
//        displayName = "#CTL_ComputationStatisticsAction",
//        preferredID = StatisticsTopComponent.ID)
@Messages({
    "CTL_ComputationStatisticsAction=Statistics",
    "CTL_ComputationStatisticsTopComponent=Tunnel Statistics",
    "HINT_ComputationStatisticsTopComponent=Tunnel computation statistics window"
})
//@WorkspaceMember(uuid = "673204f1-0130-49a4-af8b-c67262c552e7",
//        dependecies = { "com.caversoft.loader.LoaderController", "com.caversoft.tunnel.controller.TunnelController" },
//        priority = Priority.LOW)
public final class StatisticsTopComponent extends TopComponent implements TunnelListener, StructureListener, StatisticsTableClickedListener, WorkspaceListener {
    
    public static final String ID = "ComputationStatisticsTopComponent";
    
    private final Log log = new Log(StatisticsTopComponent.class);
    
    private TunnelController tunnelController = null;
    private StructureController structureController = null;
    private static Configuration configuration = null;
    /**
     * Used for saving/loading of statistics state
     */
    private int uniquePanelCounter = 0;
    
    public StatisticsTopComponent() {
        initComponents();
        setName(Bundle.CTL_ComputationStatisticsTopComponent());
        setToolTipText(Bundle.HINT_ComputationStatisticsTopComponent());
        
        tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        structureController = Lookup.getDefault().lookup(StructureController.class);
        configuration = Lookup.getDefault().lookup(Configuration.class);
                
        panelsPane.addChangeListener(e -> {
            //tabPageActivatedHandler(panelsPane.getSelectedComponent());
        });
        
        init();
    }
    
    private void init() {
        tunnelController.addTunnelEventListener(this);
        structureController.addStructureListener(this);
    }

    /**
     * Sets the data into the component.
     *
     * @param structure
     * @param result
     */
    public TunnelStatisticsPanel addTunnelStatisticsPanel(Structure structure, TunnelResult result) {
         Assert.nonNullArgument(structure, "structure");
         Assert.nonNullArgument(result, "result");
        
        if (result.getTunnelCount() == 0) {
            return null;
        }
        
        TunnelStatisticsPanel newPanel = new TunnelStatisticsPanel();
        newPanel.setData(structure, result);
        newPanel.showSummary();
        newPanel.setName(Integer.toString(uniquePanelCounter++));
        newPanel.addTabPageClickedListener(this);
        this.panelsPane.add(newPanel);
        this.addCloseButtonToTabPage(newPanel);
        newPanel.setMode(TunnelStatisticsPanel.Mode.SUMMARY);
        
        this.panelsPane.setSelectedComponent(newPanel);
        
        return newPanel;
    }
    
    public ResiduesStatisticsPanel addResiduesStatisticsPanel(Structure structure, TunnelResult result) {
         Assert.nonNullArgument(structure, "structure");
         Assert.nonNullArgument(result, "result");
        
        if (result.getTunnelCount() == 0) {
            return null;
        }

//        File residuesTXT = new File(result.getComputationDirectory() + File.separator + Caver3.RESIDUES_FILE);
//        if (!residuesTXT.exists()) {
//            JOptionPane.showMessageDialog(this, String.format("The file '%s' doesn't exist! Set the 'compute_tunnel_residues' parameter to 'yes' and start the computation again.", residuesTXT.getAbsolutePath()));
//            return null;
//        }

        ResiduesStatisticsPanel newPanel = new ResiduesStatisticsPanel();
        newPanel.setName(Integer.toString(uniquePanelCounter++));
        this.panelsPane.add(newPanel);
        this.addCloseButtonToTabPage(newPanel);
        newPanel.setData(structure, result);
        
        this.panelsPane.setSelectedComponent(newPanel);
        
        return newPanel;
    }
    
    public BottlenecksStatisticsPanel addBottlenecksStatisticsPanel(Structure structure, TunnelResult result) {
         Assert.nonNullArgument(structure, "structure");
         Assert.nonNullArgument(result, "result");
        
        if (result.getTunnelCount() == 0) {
            return null;
        }
        
        if (result.getComputationDirectory() == null) {
            return null;
        }
        
        File analysisDir = new File(result.getComputationDirectory(), Caver3.ANALYSIS_DIR);
        File bottlenecksCSV = new File(analysisDir, Caver3.BOTTLENECKS_FILE);
        if (!bottlenecksCSV.exists()) {
            JOptionPane.showMessageDialog(this, String.format(
                    "The file '%s' doesn't exist! Set the 'compute_tunnel_residues' parameter to 'yes' and start the computation again.",
                    bottlenecksCSV.getAbsolutePath()));
            return null;
        }
        
        BottlenecksStatisticsPanel newPanel = new BottlenecksStatisticsPanel();
        newPanel.setName(Integer.toString(uniquePanelCounter++));
        this.panelsPane.add(newPanel);
        this.addCloseButtonToTabPage(newPanel);
        newPanel.setData(structure, result);
        
        this.panelsPane.setSelectedComponent(newPanel);
        
        return newPanel;
    }

    /**
     *
     * @param panel
     */
    private void addCloseButtonToTabPage(AbstractStatisticsPanel panel) {
        int index = panelsPane.indexOfTab(panel.getName());
        JPanel pnlTab = new JPanel(new GridBagLayout());
        pnlTab.setOpaque(false);
        JLabel lblTitle = new JLabel(panel.getName());
        panel.setTitleLabel(lblTitle);
        JLabel btnClose = new JLabel();
        btnClose.setText("");
        btnClose.setAlignmentX(RIGHT_ALIGNMENT);
        btnClose.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/close.png")));
        btnClose.setName(panel.getName() + "CLOSE");
        //btnClose.setPreferredSize(new Dimension(20, 16));
        btnClose.setBorder(new EmptyBorder(0, 10, 0, 0));
        
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 1;
        
        pnlTab.add(lblTitle, gbc);
        
        gbc.gridx++;
        gbc.weightx = 0;
        pnlTab.add(btnClose, gbc);
        
        panelsPane.setTabComponentAt(index, pnlTab);
        
        btnClose.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                {
                    JLabel btn = (JLabel) e.getSource();
                    String tabName = btn.getName().replace("CLOSE", "");
                    panelsPane.remove(panelsPane.indexOfTab(tabName));
                }
            }
        });
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        panelsPane = new javax.swing.JTabbedPane();

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(panelsPane, javax.swing.GroupLayout.DEFAULT_SIZE, 1030, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(panelsPane, javax.swing.GroupLayout.DEFAULT_SIZE, 427, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JTabbedPane panelsPane;
    // End of variables declaration//GEN-END:variables

    @Override
    public void componentOpened() {
        // TODO add custom code on component opening
    }
    
    @Override
    public void componentClosed() {
        // TODO add custom code on component closing
    }
    
    void writeProperties(java.util.Properties p) {
        // better to version settings since initial version as advocated at
        // http://wiki.apidesign.org/wiki/PropertyFiles
        p.setProperty("version", "1.0");
        // TODO store your settings
    }
    
    void readProperties(java.util.Properties p) {
        String version = p.getProperty("version");
        // TODO read your settings according to their version
    }
    
    @Override
    public void tunnelResultAdded(TunnelEvent e) {
        addTunnelStatisticsPanel(e.getStructure(), e.getTunnelResult());

        // cross-thread if uncommented
//        if (!isOpened()) {
//            open();
//        }
//        requestActive();
    }
    
    @Override
    public void tunnelResultRemoved(TunnelEvent e) {
        List<AbstractStatisticsPanel> panelsToRemove = new ArrayList<>();
        
        for (int i = panelsPane.getComponentCount() - 1; i >= 0; i--) {
            if (panelsPane.getComponent(i) instanceof AbstractStatisticsPanel) {
                AbstractStatisticsPanel panel = (AbstractStatisticsPanel) panelsPane.getComponent(i);
                
                if (panel.getTunnelResult().equals(e.getTunnelResult())) {
                    panelsToRemove.add(panel);
                }
            }
        }
        
        for (AbstractStatisticsPanel spi : panelsToRemove) {
            panelsPane.remove((JPanel) spi);
        }
        
        if (e.getTunnelResult() != null) {
            Caver3.removeTunnelResultFromStorage(e.getTunnelResult());
        }
    }
    
    @Override
    public void tunnelRemoved(TunnelEvent e) {
        Component activeComp = panelsPane.getSelectedComponent();
        
        for (int i = panelsPane.getComponentCount() - 1; i >= 0; i--) {
            Component component = panelsPane.getComponent(i);
            
            if (component instanceof AbstractStatisticsPanel) {
                if (((AbstractStatisticsPanel) component).getTunnelResult().equals(e.getTunnelResult())) {
                    
                    if (e.getTunnelResult().getTunnelCount() == 0) {
                        if (component.equals(activeComp)) {
                            activeComp = null;
                        }
                        panelsPane.remove(component);
                    } else {
                        
                        if (component instanceof TunnelStatisticsPanel) {
                            TunnelStatisticsPanel panel = (TunnelStatisticsPanel) component;
                            
                            switch (panel.getMode()) {
                                case SUMMARY:
                                    panel.tunnelRemoved(e);
                                    
                                    if (panel.getRowCount() == 0) {
                                        panelsPane.remove(component);
                                    }
                                    break;
                                case CLUSTER_DETAIL:
                                case TUNNEL_DETAIL:
                                    if (panel.isTunnelActive(e.getTunnel().getPriority())) {
                                        panelsPane.remove(component);
                                        
                                        if (component.equals(activeComp)) {
                                            activeComp = null;
                                        }
                                    } else {
                                        panel.tunnelRemoved(e);
                                    }
                                    break;
                            }
                        } else {
                            ((AbstractStatisticsPanel) component).tunnelRemoved(e);
                        }
                    }
                }
            }
        }
        
        if (activeComp != null) {
            panelsPane.setSelectedComponent(activeComp);
        }

        // if no tabpages remaining - open the summary
        if (panelsPane.getComponentCount() == 1 && e.getTunnelResult().getTunnelCount() > 0) {
            addTunnelStatisticsPanel(e.getStructure(), e.getTunnelResult());
        }
    }
    
    @Override
    public void activeTunnelsChanged(TunnelEvent e) {
        handleTunnelChangedEvent(e);
    }
    
    @Override
    public void structureAdded(StructureEvent e) {
        // nothing
    }
    
    @Override
    public void structureRemoved(StructureEvent e) {
        List<AbstractStatisticsPanel> panelsToRemove = new ArrayList<>();
        
        for (int i = panelsPane.getComponentCount() - 1; i >= 0; i--) {
            if (panelsPane.getComponent(i) instanceof AbstractStatisticsPanel) {
                AbstractStatisticsPanel panel = (AbstractStatisticsPanel) panelsPane.getComponent(i);
                
                if (panel.getStructure().equals(e.getStructure())) {
                    panelsToRemove.add(panel);
                }
            }
        }
        
        for (AbstractStatisticsPanel spi : panelsToRemove) {
            panelsPane.remove((JPanel) spi);
        }
    }
    
    @Override
    public void structureChanged(StructureEvent e) {
        // nothing
    }
    
    @Override
    public void tabPageTableClicked(StatisticsTableClickedEvent e) {
        TunnelStatisticsPanel panel = e.getStatisticsPanel();
        
        if (e.getPanelMode() == TunnelStatisticsPanel.Mode.SUMMARY) {
            
            for (int i : (Collection<Integer>) e.getValue()) {
                TunnelStatisticsPanel newPanel = this.addTunnelStatisticsPanel(panel.getStructure(), panel.getTunnelResult());
                //newPanel.setPanelMode(e.getPanelMode());
                panelsPane.setSelectedComponent(newPanel);
                newPanel.handleEvent(new StatisticsTableClickedEvent(e.getStatisticsPanel(), e.getPanelMode(), new HashSet<>(Arrays.asList(i))));
            }
            
        } else {
            TunnelStatisticsPanel newPanel = this.addTunnelStatisticsPanel(panel.getStructure(), panel.getTunnelResult());
            //newPanel.setPanelMode(e.getPanelMode());
            panelsPane.setSelectedComponent(newPanel);
            newPanel.handleEvent(e);
        }
    }
    
    @Override
    public Object save(SaveContext context) throws Exception {
        List<StorablePanel> panels = new ArrayList<>();
        for (Component component : panelsPane.getComponents()) {
            if (component instanceof AbstractStatisticsPanel) {
                AbstractStatisticsPanel panel = (AbstractStatisticsPanel) component;
                // get storable structure and storable tunnel results from save context
                StorableStructure structure = context.getStorable(panel.getStructure(), StorableStructure.class);
                StorableTunnelResult tunnelResult = context.getStorable(panel.getTunnelResult(), StorableTunnelResult.class);
                // create storable panel for the opened statistics panel
                panels.add(new StorablePanel(panel.getType(), structure, tunnelResult));
            }
        }
        return panels;
    }
    
    @Override
    public void load(Object data, final LoadContext context) throws Exception {
        @SuppressWarnings("unchecked")
        List<StorablePanel> panels = (ArrayList<StorablePanel>) data;
        
        WorkspaceUtils.invokeAndWait(() -> {
            // remove all current panels
            panelsPane.removeAll();
            for (StorablePanel panel : panels) {
                // get structure and tunnel result from load context
                Structure structure = context.getObject(panel.getStructure(), Structure.class);
                if (structure == null) {
                    // structure may not have been loaded, missing sources or error
                    log.info("Statistics not loaded. Missing structure " + panel.getStructure().name);
                    continue;
                }
                
                TunnelResult tunnelResult = context.getObject(panel.getTunnelResult(), TunnelResult.class);
                
                if (tunnelResult.getComputationDirectory() == null) {
                    continue;
                }
                
                File caver3Dir = new File((String) configuration.getParameter(Configuration.PARAM_CAVER_HOME_DIR), Caver3.CAVER_3_DIR);
                String computationDirectory = tunnelResult.getComputationDirectory().getName();
                
                if (computationDirectory.contains(":")) {
                    computationDirectory = computationDirectory.replace("\\", "/");
                    
                    if (computationDirectory.contains("/")) {
                        computationDirectory = computationDirectory.substring(computationDirectory.lastIndexOf("/") + 1);
                    }
                }
                
                File localComputationDirectory = new File(caver3Dir, computationDirectory);
                tunnelResult.setComputationDirectory(localComputationDirectory);
                
                if (!Caver3.isResultStoredInHelperObjects(tunnelResult)) {
                    Caver3.fillHelperObjects(tunnelResult, structure);
                }
                
                if (panel.getType() == StatisticsPanelType.TUNNELS) {
                    addTunnelStatisticsPanel(structure, tunnelResult);
                } else if (panel.getType() == StatisticsPanelType.RESIDUES) {
                    addResiduesStatisticsPanel(structure, tunnelResult);
                } else if (panel.getType() == StatisticsPanelType.BOTTLENECKS) {
                    addBottlenecksStatisticsPanel(structure, tunnelResult);
                }
            }
        });
    }
    
    @Override
    public void activeTunnelSetsChanged() {
        // no reaction
    }
    
    @Override
    public void refreshTunnelResultEvent(TunnelEvent e) {
        // have to refresh panel for the case tunnel has been added - merge function
        for (int i = panelsPane.getComponentCount() - 1; i >= 0; i--) {
            Component c = panelsPane.getComponent(i);
            
            if (c instanceof TunnelStatisticsPanel) {
                TunnelStatisticsPanel panel = (TunnelStatisticsPanel) c;
                if (panel.getTunnelResult().equals(e.getTunnelResult())) {
                    panel.tunnelAdded(e);
                }
            }
        }
    }
    
    private void handleTunnelChangedEvent(TunnelEvent e) {
        for (Component c : panelsPane.getComponents()) {
            if (c instanceof AbstractStatisticsPanel) {
                AbstractStatisticsPanel p = (AbstractStatisticsPanel) c;
                
                if (p.getTunnelResult().equals(e.getTunnelResult())) {
                    //this.panelsPane.setSelectedComponent(p);
                    p.activeTunnelsChanged(e);
                }

                // update the table sorting - maybe a tunnel has been renamed
                p.sortTable();
            }
        }
    }
    
}
