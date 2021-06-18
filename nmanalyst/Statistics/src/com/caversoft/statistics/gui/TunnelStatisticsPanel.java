package com.caversoft.statistics.gui;

import caver.api.io.BottleneckEntry;
import caver.api.io.ResidueEntry;
import caver.api.io.SummaryEntry;
import caver.api.io.TunnelCharacteristicsEntry;
import caver.api.io.TunnelProfileEntry;
import caver.api.io.TunnelProfileEntrySphere;
import com.caversoft.caverapi.caver3.api.Caver3;
import com.caversoft.caverapi.caver3.api.parsers.StatisticsParser;
import com.caversoft.color.Color;
import com.caversoft.core.gui.IconUtils;
import com.caversoft.log.Log;
import com.caversoft.statistics.StatisticsCalculator;
import com.caversoft.statistics.StatisticsFunctions;
import com.caversoft.statistics.StatisticsTunnelProfileEntry;
import com.caversoft.statistics.table.StatisticsCharCellRenderer;
import com.caversoft.statistics.table.StatisticsClustersTableModel;
import com.caversoft.statistics.table.StatisticsProfilesTableModel;
import com.caversoft.statistics.table.StatisticsSummaryTableModel;
import com.caversoft.statistics.table.StatisticsTableClickedEvent;
import com.caversoft.statistics.table.StatisticsTableClickedListener;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.TunnelRenderingType;
import cz.caver.renderer.renderable.RenderableTunnel;
import java.awt.Point;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.swing.DefaultListSelectionModel;
import javax.swing.JButton;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableColumnModel;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.vecmath.Vector4f;
import net.tascalate.concurrent.CompletableTask;
import net.tascalate.concurrent.Promise;
import net.tascalate.concurrent.Promises;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 * Tunnel statistics panel.
 * <p>
 * This panel displays three kinds (or levels) of tunnel statistics:
 * <ol>
 *   <li>Tunnels (or clusters in CAVER 3) summary</li>
 *   <li>Tunnel (or cluster in CAVER 3) details</li>
 *   <li>Tunnel snapshot (or tunnel in CAVER 3) details</li>
 * </ol>
 * 
 * @author <a href="mailto:author07@nmanalyst.invalid">Ondřej Strnad</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public final class TunnelStatisticsPanel extends AbstractStatisticsPanel {

    private Log log = new Log(TunnelStatisticsPanel.class);
    
    public static enum Mode {
        SUMMARY, CLUSTER_DETAIL, TUNNEL_DETAIL
    }
    
    private File outputDir;
    private int lastSelectedClusterPriority = -1;
    private int lastSelectedSnapId = -1;
    private int lastSelectedTunnelId = -1;
    private boolean preventCallback = false;
    private Set<Integer> lastSelectedClustersIds;
    private Mode mode = Mode.SUMMARY;
    private JPopupMenu copyTabPopupMenu = null;
    private StatisticsSummaryTableModel<SummaryEntry> summaryModel = null;
    private StatisticsProfilesTableModel<StatisticsTunnelProfileEntry> profilesModel = null;
    private StatisticsClustersTableModel<TunnelCharacteristicsEntry> characteristicsModel = null;
    private TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
    private List<StatisticsTableClickedListener> listeners = new ArrayList<>();
    protected Map<Mode, Integer[]> COL_WIDTHS = new HashMap<>();

    /**
     * Creates new form StatisticsPanel
     */
    public TunnelStatisticsPanel() {
        super(StatisticsPanelType.TUNNELS);

        initComponents();

        copyTabPopupMenu = new JPopupMenu();
        JMenuItem menuItem = new JMenuItem("Open in a new tab");
        copyTabPopupMenu.add(menuItem);

        menuItem.addActionListener(evt -> {
            copyTableRequestHandler(evt);
            copyTabPopupMenu.setVisible(false);
        });

        dataTable = new StatisticsTable();
        dataTable.setAutoCreateRowSorter(true);
        dataTablePane.setViewportView(dataTable);

        dataTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (e.getButton() == 3) {
                    // get the coordinates of the mouse click
                    Point p = e.getPoint();

                    // get the row index that contains that coordinate
                    int rowNumber = dataTable.rowAtPoint(p);

                    // Get the ListSelectionModel of the JTable
                    ListSelectionModel model = dataTable.getSelectionModel();

                    // set the selected interval of rows. Using the "rowNumber"
                    // variable for the beginning and end selects only that one row.
                    model.setSelectionInterval(rowNumber, rowNumber);
                }
            }

            @Override
            public void mouseClicked(MouseEvent e) {

                if (copyTabPopupMenu != null) {
                    copyTabPopupMenu.setVisible(false);
                }

                if (e.getButton() == 3) {
                    if (TunnelStatisticsPanel.this.getMode() != Mode.TUNNEL_DETAIL) {
                        copyTabPopupMenu.show(TunnelStatisticsPanel.this, e.getX() + 20, e.getY() + 60);
                    }
                } else {
                    if (e.getClickCount() > 1) {
                        onRowDoubleClickHandler(e);
                    }
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (e.getButton() != 3) {
                    onRowClickHandler(e);
                }
            }
        });

        JPanel panel = columnSelectorCB.getContent();
        columnsPanel.add(panel);

        addDataTableHandlers(dataTable);

        // prepare for data visuliazation
        clear();

        // always disable - only for information
        detailButton.setEnabled(false);

        setEnabled(false); // enabling is done after contact atoms/residues are computed
    }

    private void selectButton(JButton btn, boolean state) {
        btn.setForeground(Color.black);
    }

    public int getRowCount() {
        return dataTable.getModel().getRowCount();
    }

    @Override
    protected void deselectAll() {
        super.deselectAll();

        switch (mode) {
            case SUMMARY:
                clusterButton.setEnabled(false);
                break;
            case CLUSTER_DETAIL:
                detailButton.setEnabled(false);
                break;
        }
    }

    /**
     * Updates tabpage's title.
     */
    private void updateTitle() {
        if (titleLabel == null || structure == null || result == null) {
            return;
        }
        
        switch (mode) {
            case SUMMARY:
                // sets the title of the tabpage
                titleLabel.setText(String.format("%s %s", structure.getName(), result.getName()));
                break;
                
            case CLUSTER_DETAIL:
                // sets the title of the tabpage
                if (lastSelectedClustersIds.size() > 0) {
                    int clusterID = lastSelectedClustersIds.iterator().next();
                    Tunnel tunnel = result.getTunnelByPriority(clusterID);

                    if (tunnel != null) {
                        titleLabel.setText(String.format("%s %s: %s",
                                structure.getName(), result.getName(), tunnel.getName()));
                    }
                }
                break;
                
            case TUNNEL_DETAIL:
                // sets the title of the tabpage
                int clusterID = lastSelectedClustersIds.iterator().next();
                Tunnel tunnel = result.getTunnelByPriority(clusterID);

                if (tunnel != null) {
                    if ((lastSelectedSnapId - 1) < structure.getSources().size()) {
                        File file = structure.getSources().get(Math.max(0, lastSelectedSnapId - 1));
                        String snapName = file.getName();

                        titleLabel.setText(String.format("%s %s: %s, %s, %s",
                                structure.getName(), result.getName(), tunnel.getName(), snapName, lastSelectedTunnelId));
                    }
                }
                break;
        }
    }

    /**
     * Gets the indication whether the user wants to hide other tunnels then
     * those that are active.
     *
     * @return
     */
    private boolean hideInactive() {
        return hideInactiveCHB.isSelected();
    }

    /**
     * Clears all data in the component.
     */
    private void clear() {
        // disable all controls
        saveButton.setEnabled(false);
        //this.clusterButton.setSelected(false);
        selectButton(clusterButton, false);
        clusterButton.setEnabled(false);
        //this.detailButton.setSelected(false);
        selectButton(detailButton, false);
        detailButton.setEnabled(false);
        //this.summaryButton.setSelected(false);
        selectButton(summaryButton, false);
        summaryButton.setEnabled(false);
        
        // clear warning
        clearWarning();
    }

    /**
     * Refresh current view according to the state the panel is in.
     */
    private void refresh() {
        clearWarning();
        
        if (result == null) {
            return;
        }

        saveButton.setEnabled(true);

        switch (mode) {
            case SUMMARY:
                // refresh the main screen for possible changes
                showSummary();
                break;
            case CLUSTER_DETAIL:
                // have to go through last opened clusters ids and filter those
                // that could be possibly removed from TunnelResult
                for (Integer id : lastSelectedClustersIds) {
                    if (result.getTunnelById(id) == null) {
                        lastSelectedClustersIds.remove(id);
                    }
                }

                if (lastSelectedClustersIds.size() > 0) {
                    showClusterDetails(lastSelectedClustersIds);
                } else {
                    showSummary();
                }
                break;
            case TUNNEL_DETAIL:
                // the same as CLUSTER_DETAIL case
                Tunnel tunnel = result.getTunnelById(lastSelectedClusterPriority);

                if (tunnel != null) {
                    TunnelSnapshot snap = tunnel.getTunnelSnapshotByTunnelId(lastSelectedTunnelId, lastSelectedSnapId);

                    if (snap != null) {
                        showTunnelDetail(lastSelectedClusterPriority, lastSelectedTunnelId, lastSelectedSnapId);
                    } else {
                        setMode(Mode.CLUSTER_DETAIL);
                        refresh();
                    }
                } else {
                    setMode(Mode.SUMMARY);
                    refresh();
                }
        }
    }

    private void fireTabPageClicked(StatisticsTableClickedEvent evt) {
        for (StatisticsTableClickedListener l : listeners) {
            l.tabPageTableClicked(evt);
        }
    }

    public void addTabPageClickedListener(StatisticsTableClickedListener listener) {
        listeners.add(listener);
    }

    /**
     * Entrance point. After the panel is created, this method should be called.
     * The panel should always start in "summary" mode.
     *
     * @param structure
     * @param result
     */
    @Override
    public void setData(Structure structure, TunnelResult result) {
        this.result = result;
        this.structure = structure;
        this.outputDir = result.getComputationDirectory();
        this.lastSelectedClustersIds = new HashSet<>();
        this.lastSelectedTunnelId = -1;
        this.saveButton.setEnabled(true);
        this.synchronizeCheckBox.setEnabled(!result.isComputedFromStatic());
        this.residuesInCurrSnapOnlyCheckbox.setEnabled(!result.isComputedFromStatic());

//        if (outputDir != null) {
//            this.showSummary();
//        }
    }

    /**
     * Gets the panel mode.
     *
     * @return panel mode [SUMMARY, CLUSTER_DETAIL, TUNNEL_DETAIL]
     */
    public Mode getMode() {
        return mode;
    }

    /**
     * Sets the panel mode and switch to appropriate view.
     *
     * @param mode
     */
    public void setMode(Mode mode) {
        this.mode = mode;

        // setting the UI components
        summaryButton.setEnabled(false);
        clusterButton.setEnabled(false);
        detailButton.setEnabled(false);

        //summaryButton.setSelected(false);
        //clusterButton.setSelected(false);
        //detailButton.setSelected(false);
        selectButton(summaryButton, false);
        selectButton(clusterButton, false);
        selectButton(detailButton, false);

        contactCLBL.setVisible(false);
        contactLBL.setVisible(false);
        bottleneckLBL.setVisible(false);
        bottleneckCLBL.setVisible(false);

        switch (mode) {
            case SUMMARY:
                renderManager.deactivateTunnelRenderingType(TunnelRenderingType.TUNNEL_HIGHLIGHT);

                summaryButton.setEnabled(true);
                //summaryButton.setSelected(true);
                selectButton(this.summaryButton, true);

                // the user can select more than one tunnel sphere
                dataTable.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
                break;
            case CLUSTER_DETAIL:
                renderManager.deactivateTunnelRenderingType(TunnelRenderingType.TUNNEL_HIGHLIGHT);

                summaryButton.setEnabled(true);

                clusterButton.setEnabled(true);
                //this.clusterButton.setSelected(true);
                selectButton(this.clusterButton, true);

                // the user can select only one snapshot in a time interval
                dataTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
                break;
            case TUNNEL_DETAIL:
                renderManager.activateTunnelRenderingType(TunnelRenderingType.TUNNEL_HIGHLIGHT);

                synchronizeCheckBox.setEnabled(!result.isComputedFromStatic());
                residuesInCurrSnapOnlyCheckbox.setEnabled(!result.isComputedFromStatic());
                summaryButton.setEnabled(true);
                clusterButton.setEnabled(true);

                //detailButton.setEnabled(true);
                //detailButton.setSelected(true);
                selectButton(detailButton, true);

                contactCLBL.setVisible(true);
                contactLBL.setVisible(true);

                bottleneckLBL.setVisible(true);
                bottleneckCLBL.setVisible(true);

                // the user can select more than one tunnel sphere
                dataTable.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
                break;
        }

        updateTitle();
    }

    /**
     * Processing of summary.txt.
     *
     * @param file
     */
    public void showSummary() {
        // sumarry file to be parsed
        File summaryFile = null;

        if (outputDir != null) {
            summaryFile = new File(outputDir, Caver3.SUMMARY_FILE);
        }

        setMode(Mode.SUMMARY);
        clearWarning();

        summaryModel = null;
        if (summaryModel == null) {
            List<SummaryEntry> summaryEntries = null;

            if (summaryFile != null && summaryFile.exists()) { // summary.txt file exists - lets try loading it            
                try {
                    summaryEntries = StatisticsParser.parseSummaryTxtData(summaryFile, this.result);
                } catch (IOException ex) {
                    log.error("Failed to parse summary.txt file", ex);
                }
            } else { // create summary entry by our own
                summaryEntries = StatisticsCalculator.createSummaryEntries(this.result);
            }

            summaryModel = new StatisticsSummaryTableModel<>(this.structure, this.result, summaryEntries);
            summaryModel.init();
        }

        if (result.getTunnelCount() > 0) {
            sorter = createRowSorter(summaryModel, 0);
            setTableProperties(dataTable, summaryModel, summaryModel.getColumnModel());

            columnSelectorCB.setModel(dataTable, summaryModel);
        } else {
            // set empty table
            dataTable.setTableHeader(new JTableHeader());
            setTableProperties(dataTable, new DefaultTableModel(), new DefaultTableColumnModel());
        }
    }

    public void showClusterDetails() {
        showClusterDetails(lastSelectedClustersIds);
    }

    /**
     *
     * @param file
     * @param result
     */
    private void showClusterDetails(Set<Integer> clusterPriorities) {
        if (clusterPriorities == null || clusterPriorities.isEmpty()) {
            return;
        }

        lastSelectedClustersIds = clusterPriorities;

        setMode(Mode.CLUSTER_DETAIL);
        clearWarning();

        File characteristicsFile = null;

        if (outputDir != null) {
            File analysisDir = new File(outputDir, Caver3.ANALYSIS_DIR);
            characteristicsFile = new File(analysisDir, Caver3.TUNNEL_CHARACTERISTICS);
        }

        characteristicsModel = null;
        if (characteristicsModel == null) {
            List<TunnelCharacteristicsEntry> entries = null;

            if (characteristicsFile != null && characteristicsFile.exists()) {
                try {
                    entries = StatisticsParser.parseTunnelCharacteristicsData(structure, characteristicsFile, result);
                } catch (IOException ex) {
                    log.error("Failed to parse characteristics file " + characteristicsFile, ex);
                }
            } else {
                entries = StatisticsCalculator.createTunnelCharacteristicsEntries(structure, result);
            }

            characteristicsModel = new StatisticsClustersTableModel<>(structure, result, entries);
            characteristicsModel.init();
        }

        characteristicsModel.setVisibleClusters(clusterPriorities);
        highlightTunnels(clusterPriorities);

        if (result.getTunnelCount() > 0) {
            sorter = createRowSorter(characteristicsModel, 1);
            setTableProperties(dataTable, characteristicsModel, characteristicsModel.getColumnModel());

            columnSelectorCB.setModel(dataTable, characteristicsModel);
        } else {
            dataTable.setTableHeader(new JTableHeader());
            setTableProperties(dataTable, new DefaultTableModel(), new DefaultTableColumnModel());
        }
    }

    public void showTunnelDetail() {
        showTunnelDetail(lastSelectedClusterPriority, lastSelectedTunnelId, lastSelectedSnapId);
    }

    /**
     *
     * @param tunnelId
     * @param result
     */
    private void showTunnelDetail(int clusterPriority, int tunnelId, int snapId) {
        if (clusterPriority < 0 || tunnelId < 0 || result == null) {
            return;
        }

        clearWarning();
        
        lastSelectedClustersIds = new HashSet<>(Arrays.asList(clusterPriority));

        lastSelectedClusterPriority = clusterPriority;
        lastSelectedTunnelId = tunnelId;
        lastSelectedSnapId = snapId;

        Tunnel tunnel = result.getTunnelByPriority(clusterPriority);

        if ((snapId - 1) >= result.getFilenames().size()) {
            setTableProperties(dataTable, new DefaultTableModel(), new DefaultTableColumnModel());
            return;
        }

        boolean customComputation = outputDir == null;

        File tunnelProfilesFile = null;

        if (!customComputation) {
            File analysisDir = new File(outputDir, Caver3.ANALYSIS_DIR);
            tunnelProfilesFile = new File(analysisDir, Caver3.TUNNEL_PROFILES);
        }

        // wrap tunnel profile entries
        Promise<List<StatisticsTunnelProfileEntry>> statisticsEntriesPromise;

        // load statistics entries, compute bottlenecks (optional)
        if (tunnelProfilesFile != null && tunnelProfilesFile.exists()) {
            // load tunnel profile entries
            List<TunnelProfileEntry> entries;
            try {
                entries = StatisticsParser.parseTunnelProfilesData(tunnelProfilesFile, result);
            } catch (IOException ex) {
                log.error("Failed to load " + Caver3.TUNNEL_PROFILES, ex);
                showClusterDetails();
                return;
            }

            // load information about bottlenecks
            File analysisDir = new File(outputDir, Caver3.ANALYSIS_DIR);
            File bottlenecksFile = new File(analysisDir, Caver3.BOTTLENECKS_FILE);

            Promise<?> bottlenecksPromise = Promises.success(null);

            if (!bottlenecksFile.exists()) {
                if (Dialogs.showComputeBottlenecksDialog(bottlenecksFile)) {
                    // compute bottlenecks if requested by user
                    bottlenecksPromise = StatisticsFunctions.computeBottlenecks(
                            tunnel.getStructure(), tunnel.getTunnelResult());
                }
            }

            statisticsEntriesPromise = bottlenecksPromise.handle((r, t) -> {
                // load bottlenecks and update tunnel profile entries
                Map<String, BottleneckEntry> bMap = new HashMap<>();
                
                if (bottlenecksFile.exists()) {
                    try {
                        List<ResidueEntry> rEntries = StatisticsParser.parseResidueEntries(outputDir, result);
                        
                        List<BottleneckEntry> bottlenecks =
                                StatisticsParser.parseBottlenecksFile(bottlenecksFile, rEntries, result);

                        for (BottleneckEntry b : bottlenecks) {
                            String bKey = String.format("%d:%d:%s",
                                    b.getClusterId(), b.getTunnelId(), b.getSnapshot());
                            bMap.put(bKey, b);
                        }
                    } catch (IOException ex) {
                        log.warn("Failed to parse 'bottlenecks.csv' file", ex);
                    }
                }

                // set warning if bottlenecks are missing
                if (bMap.isEmpty()) {
                    WindowManager.getDefault().invokeWhenUIReady(() -> {
                        setWarning("Missing 'bottlenecks.csv'");
                    });
                }

                // wrap tunnel profile entries
                List<StatisticsTunnelProfileEntry> se = new ArrayList<>();
                
                // set the bottleneck to the closest profile sphere
                for (TunnelProfileEntry tpe : entries) {
                    StatisticsTunnelProfileEntry stpe = new StatisticsTunnelProfileEntry(tpe);

                    String key = String.format("%d:%d:%s",
                            tpe.getClusterId(), tpe.getTunnelId(), tpe.getSnapshot());

                    // add bottleneck information if available
                    if (bMap.containsKey(key)) {
                        BottleneckEntry b = bMap.get(key);

                        Set<Residue> bResidues = new HashSet<>();
                        for (int i = 0; i < 3 && i < b.getBottleneckResidues().size(); i++) {
                            bResidues.add(structure.findResidue(b.getBottleneckResidues().get(i).getResChainIdef()));
                        }

                        stpe.setBottleneckResidues(b.getPosition(), bResidues);
                    }

                    se.add(stpe);
                }

                return se;
            });
        } else {
            // compute tunnel profile entries
            List<TunnelProfileEntry> entries = StatisticsCalculator.createTunnelProfilesData(result);
            // wrap tunnel profile entries
            statisticsEntriesPromise = Promises.success(
                    entries.stream()
                        .map(StatisticsTunnelProfileEntry::new)
                        .collect(Collectors.toList()));
        }

        statisticsEntriesPromise.thenAccept(se -> {
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                showTunnelProfile(tunnel, clusterPriority, tunnelId, snapId, se);
            });
        });
    }

    private void showTunnelProfile(Tunnel tunnel, int clusterPriority,
            int tunnelId, int snapId, List<StatisticsTunnelProfileEntry> se) {
        
        setMode(Mode.TUNNEL_DETAIL);
        
        profilesModel = new StatisticsProfilesTableModel<>(structure, result, se);
        profilesModel.init();
        
        TunnelSnapshot snapshot = tunnel.getTunnelSnapshotByTunnelId(tunnelId, snapId - 1); // .getTunnelSnapshotByTunnelId(tunnelID); // getTunnelSnapshotByID(snapID);
        
        if (snapshot == null) {
            setTableProperties(dataTable, new DefaultTableModel(), new DefaultTableColumnModel());
        } else {
            // if contact atoms are not available, lets compute them
            if (tunnel.isMerged()) {
                computeContactAtomsForMergedTunnels(result, tunnel, snapId - 1);
            } else {
                boolean customComputation = outputDir == null;
                StatisticsHelper.computeContactAtoms(structure, result, snapshot, tunnel.getId(), tunnelId, customComputation);
            }
            
            // determine all contact atoms
            List<Set<Residue>> snapResids = StatisticsHelper.getSurroundingResiduesInSnapshot(snapshot);
            List<Residue> tunResids = new ArrayList<>(StatisticsHelper.getTunnelSurroundingResidues(tunnel));
            
            boolean currSnapResidsOnly = residuesInCurrSnapOnlyCheckbox.isSelected();
            
            StatisticsTunnelProfileEntry entry = profilesModel
                    .setTunnel(clusterPriority, snapshot.getName(), tunnelId, snapResids, tunResids, currSnapResidsOnly);
            
            // correction of surrounding items and statistics table
            if (tunnel.isMerged()) {
                int t1p = tunnel.getMergedTunnelsPriorities().get(0);
                int t2p = tunnel.getMergedTunnelsPriorities().get(1);
                
                StatisticsTunnelProfileEntry t1e = profilesModel.findEntry(t1p, snapshot.getName(), t1p);
                StatisticsTunnelProfileEntry t2e = profilesModel.findEntry(t2p, snapshot.getName(), t2p);
                
                entry.getSpheres().clear();
                
                // add spheres to entry;
                for (TunnelProfileEntrySphere s : t1e.getSpheres()) {
                    entry.addSphere(s);
                }
                
                float length = t1e.getSpheres().get(t1e.getSpheres().size() - 1).getLength();
                float distance = t1e.getSpheres().get(t1e.getSpheres().size() - 1).getDistance();
                for (TunnelProfileEntrySphere s : t2e.getSpheres()) {
                    TunnelProfileEntrySphere newS = new TunnelProfileEntrySphere(s);
                    newS.setLength(length + newS.getLength());
                    newS.setDistance(distance + newS.getDistance());
                    entry.addSphere(newS);
                }
            }

            sorter = createRowSorter(profilesModel, 0);
            setTableProperties(dataTable, profilesModel, profilesModel.getColumnModel());
            
            columnSelectorCB.setModel(dataTable, profilesModel);
        }
    }

    private void clearWarning() {
        setWarning(null);
    }
    
    private void setWarning(String message) {
        warningLabel.setIcon(IconUtils.getWarningIcon());
        warningLabel.setText(message != null ? message : "");
        warningLabel.setVisible(message != null);
    }
    
    private void computeContactAtomsForMergedTunnels(TunnelResult result, Tunnel tunnel, int snapID) {
        if (!tunnel.isMerged()) {
            return;
        }

        List<Set<Atom>> contactAtoms = new ArrayList<>();

        File analysisDir = new File(outputDir, Caver3.ANALYSIS_DIR);
        File tunnelCharacteristicsFile = new File(analysisDir, Caver3.TUNNEL_CHARACTERISTICS);
        List<TunnelCharacteristicsEntry> entries = null;

        try {
            entries = StatisticsParser.parseTunnelCharacteristicsData(structure, tunnelCharacteristicsFile, result);
        } catch (Exception ex) {
        }

        // compute contact atoms for all original tunnels
        int counter = 0;
        for (Integer priority : tunnel.getMergedTunnelsPriorities()) {
            Tunnel t = result.getTunnelByPriority(priority);
            TunnelSnapshot ts = t.getTunnelSnapshotById(snapID);

            StatisticsClustersTableModel<TunnelCharacteristicsEntry> tmpModel
                    = new StatisticsClustersTableModel<>(structure, result, entries);
            
            tmpModel.init();
            tmpModel.setVisibleClusters(new HashSet<>(Arrays.asList(priority)));

            TunnelCharacteristicsEntry entry = tmpModel.getEntry(0);

            StatisticsHelper.computeContactAtoms(structure, result, ts, t.getId(), entry.getTunnelId(), !tunnelCharacteristicsFile.exists());

            if (counter++ % 2 == 0) {
                contactAtoms.addAll(ts.getContactAtoms());
            } else {
                for (int i = ts.getContactAtoms().size() - 1; i >= 0; i--) {
                    Set<Atom> atoms = ts.getContactAtoms().get(i);
                    contactAtoms.add(atoms);
                }
            }
        }

        // add surrounding atoms and residues to the merged tunnel
        TunnelSnapshot resultedSnap = tunnel.getTunnelSnapshotById(snapID);
        resultedSnap.setContactAtoms(contactAtoms);
    }

    /**
     * Highlights tunnels in renderer.
     *
     * @param tunnelIDs
     */
    private void highlightTunnels(Set<Integer> priorities) {
        Set<Tunnel> tunnels = new HashSet<>();

        // find all tunnels according to given tunnel ids.
        if (this.result != null) {
            for (Integer priority : priorities) {
                tunnels.add(this.result.getTunnelByPriority(priority));
            }

            // hide inactive tunnels if necessary
            for (Tunnel tun : this.result.getTunnels()) {
                if (!tunnels.contains(tun)) {
                    RenderableTunnel rt = renderManager.getRenderableTunnel(tun);
                    if (rt != null && rt.isVisible()) {
                        renderManager.setRenderableTunnelVisibleWithoutRefreshing(tun, !this.hideInactive());
                    }
                }
            }
        }

        // refresh the set of active tunnels
        tunnelController.clearActiveTunnels();
        this.preventCallback = true;
        for (Tunnel tunnel : tunnels) {
            tunnelController.addActiveTunnel(tunnel);

            renderManager.setRenderableTunnelVisibleWithoutRefreshing(tunnel, true);
        }

        RenderingRefresher.requestRefresh();

        this.preventCallback = false;
    }

    /**
     * Make all tunnels visible in renderer.
     */
    public void showAllTunnels() {
        for (Tunnel tun : this.result.getTunnels()) {
            renderManager.setRenderableTunnelVisibleWithoutRefreshing(tun, true);
        }

        RenderingRefresher.requestRefresh();
    }

    /**
     * Make tunnels that are not active invisible in renderer.
     */
    public void hideInactiveTunnels() {
        for (Tunnel tunnel : this.result.getTunnels()) {
            if (!tunnelController.isActive(tunnel)) {

                if (this.hideInactive()) {
                    renderManager.setRenderableTunnelVisibleWithoutRefreshing(tunnel, false);
                }
            }
        }

        RenderingRefresher.requestRefresh();
    }

    /**
     * Activates provided tunnels.
     *
     * @param tunnels
     */
    public void activateTunnels(Set<Tunnel> tunnels) {
        // I'm not in the summary mode
        if (this.getMode() != Mode.SUMMARY) {
            return;
        }

        ListSelectionModel selectionModel = new DefaultListSelectionModel();

        // FIXME slowness here (probably) when removing hundreds of tunnels
        for (int i = 0; i < this.dataTable.getModel().getRowCount(); i++) {
            String clusterName = (String) this.dataTable.getModel().getValueAt(i, 0);

            for (Tunnel tunnel : tunnels) {
                if (tunnel.getTunnelResult().equals(this.result) && tunnel.getName().equals(clusterName)) {
                    int rowId = this.dataTable.convertRowIndexToView(i);
                    selectionModel.addSelectionInterval(rowId, rowId);
                    break;
                }
            }
        }

        this.dataTable.setSelectionModel(selectionModel);
        this.dataTable.repaint();
    }

    /**
     * Highlight given tunnel in a given snapshot. The animation is set the
     * given snapshot.
     *
     * @param tunnelID tunnel to highlight
     * @param snapID snapshot where the tunnel will be highlighted in
     */
    private void highlightTunnelSnapshot(int clusterID, int tunnelID, int snapID) {

        if (this.result != null) {
            // finds the tunel
            Tunnel tunnel = this.result.getTunnelById(clusterID);

            this.lastSelectedClusterPriority = clusterID;
            this.lastSelectedTunnelId = tunnelID;
            this.lastSelectedSnapId = snapID;

            // 1. set scene to snapID snapshot
            if (dynamicsController.getStructure() != null) {
                // static computation doesn't have a CurrentStructure set
                dynamicsController.setCurentFrame(this.lastSelectedSnapId - 1); // this.result.getFilenames().indexOf(snapshot.getName()));
            }

            // 2. show tunnelID tunnel
            // hides inactive tunnels if required
            if (this.hideInactive()) {
                for (Tunnel tun : this.result.getTunnels()) {
                    if (!tun.equals(tunnel)) {
                        renderManager.setRenderableTunnelVisibleWithoutRefreshing(tun, false);
                    }
                }
            }

            // show and highlight selected tunnel
            if (tunnel != null) {
                tunnelController.clearActiveTunnels();
                tunnelController.setActiveTunnel(tunnel);

                renderManager.setRenderableTunnelVisibleWithoutRefreshing(tunnel, true);
            }

            RenderingRefresher.requestRefresh();
        }
    }

    /**
     * Highlights surrounding residues of all given spheres.
     *
     * @param tunnelID tunnel whose spheres to highlight
     * @param snapshotID snapshot in which spheres are to be highlighted
     * @param sphereID a set of spheres to highlight
     */
    private void highlightSpheres(int clusterID, int tunnelID, int snapId, Set<Integer> arr) {
        // detemine tunnel and snashot
        Tunnel tunnel = this.result.getTunnelByPriority(clusterID);
        TunnelSnapshot snap = tunnel.getTunnelSnapshotByTunnelId(tunnelID, snapId);

        // obtain surrounding residues in the snapshot
        List<Set<Residue>> resids = StatisticsHelper.getSurroundingResiduesInSnapshot(snap);

        //Set<Residue> selectedResidues = new HashSet<>();
        List<Vector4f> spheres = new ArrayList<>();

        // go through all spheres and determine surrounding residues for each sphere
        //this.selectedItems.clear();
        for (int sphereID : arr) {
            if (sphereID >= resids.size()) {
                continue;
            }

            spheres.add(snap.getSphere(sphereID));
            //  Set<Residue> residues = resids.get(sphereID);

            //  for (Residue r : residues) {
            //      selectedResidues.add(r);
            //      this.selectedItems.add(r);
            //  }
        }

        // start highlighting
        StatisticsHelper.highlightSpheres(tunnel, spheres);

        //this.highlightSurroundingResidues(tunnelID, selectedResidues);
    }

    /**
     * Highlights selected residues of a tunnel.
     *
     * @param selectedResidues
     */
    private void highlightSurroundingResidues(int clusterID, Set<Residue> selectedResidues) {
        StatisticsHelper.highlightResidues(this.result.getTunnelById(clusterID), selectedResidues);

        this.dataTable.repaint();
    }

    /**
     * Highlights one residue.
     *
     * @param tunnelID
     * @param snapshotID
     * @param sphereId
     * @param residue
     */
    private void highlightSurroundingResidue(int clusterID, int tunnelID, int snapId, int sphereId, Residue residue) {
        if (residue == null) {
            return;
        }

        Tunnel tunnel = this.result.getTunnelById(clusterID);

        TunnelSnapshot snap = tunnel.getTunnelSnapshotByTunnelId(tunnelID, snapId);
        Vector4f sphere = snap.getSphere(sphereId);
        StatisticsHelper.highlightSpheres(tunnel, Arrays.asList(sphere));

        Set<Residue> residues = new HashSet<>();
        residues.add(residue);
        StatisticsHelper.highlightResidues(tunnel, residues);
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        dataTablePane = new javax.swing.JScrollPane();
        statisticsPanel = new javax.swing.JPanel();
        hideInactiveCHB = new javax.swing.JCheckBox();
        bottleneckLBL = new javax.swing.JLabel();
        bottleneckCLBL = new javax.swing.JLabel();
        contactLBL = new javax.swing.JLabel();
        contactCLBL = new javax.swing.JLabel();
        columnsPanel = new javax.swing.JPanel();
        summaryButton = new javax.swing.JButton();
        clusterButton = new javax.swing.JButton();
        detailButton = new javax.swing.JButton();
        synchronizeCheckBox = new javax.swing.JCheckBox();
        residuesInCurrSnapOnlyCheckbox = new javax.swing.JCheckBox();
        warningLabel = new javax.swing.JLabel();
        saveButton = new javax.swing.JButton();

        setBorder(javax.swing.BorderFactory.createTitledBorder(""));

        dataTablePane.setBorder(javax.swing.BorderFactory.createTitledBorder(""));

        statisticsPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(TunnelStatisticsPanel.class, "TunnelStatisticsPanel.statisticsPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11))); // NOI18N
        statisticsPanel.setMaximumSize(new java.awt.Dimension(32767, 48));
        statisticsPanel.setMinimumSize(new java.awt.Dimension(0, 48));

        org.openide.awt.Mnemonics.setLocalizedText(hideInactiveCHB, org.openide.util.NbBundle.getMessage(TunnelStatisticsPanel.class, "TunnelStatisticsPanel.hideInactiveCHB.text")); // NOI18N
        hideInactiveCHB.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                hideInactiveCHBActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(bottleneckLBL, org.openide.util.NbBundle.getMessage(TunnelStatisticsPanel.class, "TunnelStatisticsPanel.bottleneckLBL.text")); // NOI18N

        bottleneckCLBL.setBackground(new java.awt.Color(0, 0, 153));
        org.openide.awt.Mnemonics.setLocalizedText(bottleneckCLBL, org.openide.util.NbBundle.getMessage(TunnelStatisticsPanel.class, "TunnelStatisticsPanel.bottleneckCLBL.text")); // NOI18N
        bottleneckCLBL.setMaximumSize(new java.awt.Dimension(20, 20));
        bottleneckCLBL.setMinimumSize(new java.awt.Dimension(20, 20));
        bottleneckCLBL.setOpaque(true);
        bottleneckCLBL.setPreferredSize(new java.awt.Dimension(20, 20));

        org.openide.awt.Mnemonics.setLocalizedText(contactLBL, org.openide.util.NbBundle.getMessage(TunnelStatisticsPanel.class, "TunnelStatisticsPanel.contactLBL.text")); // NOI18N

        contactCLBL.setBackground(StatisticsCharCellRenderer.GREEN);
        org.openide.awt.Mnemonics.setLocalizedText(contactCLBL, org.openide.util.NbBundle.getMessage(TunnelStatisticsPanel.class, "TunnelStatisticsPanel.contactCLBL.text")); // NOI18N
        contactCLBL.setMaximumSize(new java.awt.Dimension(20, 20));
        contactCLBL.setMinimumSize(new java.awt.Dimension(20, 20));
        contactCLBL.setOpaque(true);
        contactCLBL.setPreferredSize(new java.awt.Dimension(20, 20));

        columnsPanel.setLayout(new javax.swing.BoxLayout(columnsPanel, javax.swing.BoxLayout.LINE_AXIS));

        summaryButton.setBackground(Color.CAVER_ORANGE);
        org.openide.awt.Mnemonics.setLocalizedText(summaryButton, org.openide.util.NbBundle.getMessage(TunnelStatisticsPanel.class, "TunnelStatisticsPanel.summaryButton.text")); // NOI18N
        summaryButton.setMargin(new java.awt.Insets(2, 5, 2, 5));
        summaryButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                summaryButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(clusterButton, org.openide.util.NbBundle.getMessage(TunnelStatisticsPanel.class, "TunnelStatisticsPanel.clusterButton.text")); // NOI18N
        clusterButton.setMargin(new java.awt.Insets(2, 5, 2, 5));
        clusterButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                clusterButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(detailButton, org.openide.util.NbBundle.getMessage(TunnelStatisticsPanel.class, "TunnelStatisticsPanel.detailButton.text")); // NOI18N
        detailButton.setMargin(new java.awt.Insets(2, 5, 2, 5));
        detailButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                detailButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(synchronizeCheckBox, org.openide.util.NbBundle.getMessage(TunnelStatisticsPanel.class, "TunnelStatisticsPanel.synchronizeCheckBox.text")); // NOI18N
        synchronizeCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                synchronizeCheckBoxActionPerformed(evt);
            }
        });

        residuesInCurrSnapOnlyCheckbox.setSelected(true);
        org.openide.awt.Mnemonics.setLocalizedText(residuesInCurrSnapOnlyCheckbox, org.openide.util.NbBundle.getMessage(TunnelStatisticsPanel.class, "TunnelStatisticsPanel.residuesInCurrSnapOnlyCheckbox.text")); // NOI18N

        warningLabel.setFont(warningLabel.getFont().deriveFont(warningLabel.getFont().getStyle() | java.awt.Font.BOLD));
        warningLabel.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        org.openide.awt.Mnemonics.setLocalizedText(warningLabel, org.openide.util.NbBundle.getMessage(TunnelStatisticsPanel.class, "TunnelStatisticsPanel.warningLabel.text")); // NOI18N

        javax.swing.GroupLayout statisticsPanelLayout = new javax.swing.GroupLayout(statisticsPanel);
        statisticsPanel.setLayout(statisticsPanelLayout);
        statisticsPanelLayout.setHorizontalGroup(
            statisticsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, statisticsPanelLayout.createSequentialGroup()
                .addGap(1, 1, 1)
                .addComponent(summaryButton)
                .addGap(3, 3, 3)
                .addComponent(clusterButton)
                .addGap(3, 3, 3)
                .addComponent(detailButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(hideInactiveCHB)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(synchronizeCheckBox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(residuesInCurrSnapOnlyCheckbox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(warningLabel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(columnsPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(contactCLBL, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(2, 2, 2)
                .addComponent(contactLBL)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(bottleneckCLBL, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(2, 2, 2)
                .addComponent(bottleneckLBL))
        );
        statisticsPanelLayout.setVerticalGroup(
            statisticsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(statisticsPanelLayout.createSequentialGroup()
                .addGap(0, 0, 0)
                .addGroup(statisticsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(columnsPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(synchronizeCheckBox)
                    .addComponent(hideInactiveCHB)
                    .addComponent(detailButton)
                    .addComponent(clusterButton)
                    .addComponent(summaryButton)
                    .addComponent(contactLBL)
                    .addComponent(bottleneckCLBL, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(bottleneckLBL)
                    .addComponent(contactCLBL, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(residuesInCurrSnapOnlyCheckbox)
                    .addComponent(warningLabel))
                .addGap(2, 2, 2))
        );

        saveButton.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(saveButton, org.openide.util.NbBundle.getMessage(TunnelStatisticsPanel.class, "TunnelStatisticsPanel.saveButton.text")); // NOI18N
        saveButton.setMargin(new java.awt.Insets(2, 7, 2, 7));
        saveButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                saveButtonActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGap(3, 3, 3)
                .addComponent(saveButton)
                .addGap(1, 1, 1)
                .addComponent(statisticsPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addComponent(dataTablePane)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(statisticsPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGroup(layout.createSequentialGroup()
                        .addGap(5, 5, 5)
                        .addComponent(saveButton, javax.swing.GroupLayout.PREFERRED_SIZE, 37, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGap(0, 0, 0)
                .addComponent(dataTablePane, javax.swing.GroupLayout.DEFAULT_SIZE, 210, Short.MAX_VALUE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void hideInactiveCHBActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_hideInactiveCHBActionPerformed
        if (hideInactiveCHB.isSelected()) {
            hideInactiveTunnels();
        } else {
            showAllTunnels();
        }
    }//GEN-LAST:event_hideInactiveCHBActionPerformed

    private void saveButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_saveButtonActionPerformed
        StatisticsHelper.saveData(this.dataTable.getModel());
    }//GEN-LAST:event_saveButtonActionPerformed

    private void summaryButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_summaryButtonActionPerformed
        showSummary();
    }//GEN-LAST:event_summaryButtonActionPerformed

    private void clusterButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_clusterButtonActionPerformed
        showClusterDetails();
    }//GEN-LAST:event_clusterButtonActionPerformed

    private void detailButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_detailButtonActionPerformed
        showTunnelDetail();
    }//GEN-LAST:event_detailButtonActionPerformed

    private void synchronizeCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_synchronizeCheckBoxActionPerformed
        onDynamicsStateChanged(dynamicsController.getStructure());
    }//GEN-LAST:event_synchronizeCheckBoxActionPerformed
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JLabel bottleneckCLBL;
    private javax.swing.JLabel bottleneckLBL;
    private javax.swing.JButton clusterButton;
    private javax.swing.JPanel columnsPanel;
    private javax.swing.JLabel contactCLBL;
    private javax.swing.JLabel contactLBL;
    private javax.swing.JScrollPane dataTablePane;
    private javax.swing.JButton detailButton;
    private javax.swing.JCheckBox hideInactiveCHB;
    private javax.swing.JCheckBox residuesInCurrSnapOnlyCheckbox;
    private javax.swing.JButton saveButton;
    private javax.swing.JPanel statisticsPanel;
    private javax.swing.JButton summaryButton;
    private javax.swing.JCheckBox synchronizeCheckBox;
    private javax.swing.JLabel warningLabel;
    // End of variables declaration//GEN-END:variables

    /**
     * After the user clicks on a row of datatable an highlight action occur
     * according to the panel mode.
     *
     * @param evt
     */
    @Override
    protected void onRowClickHandler(MouseEvent evt) {
        //JTable table = this.dataTable;

        Set<Integer> rowsSet = this.dataTable.getSelectedRowsSet();
        Set<Integer> colsSet = this.dataTable.getSelectedColumnsSet();

        if (rowsSet.isEmpty()) {
            this.deselectAll();
            return;
        }

        this.preventCallback = true;

        int clusterID, snapID, tunnelID;
        switch (this.getMode()) {
            case SUMMARY:
                Set<Integer> clustersIDs = new HashSet<>();

                for (Integer i : rowsSet) {
                    SummaryEntry entry = this.summaryModel.getEntry(i);
                    clustersIDs.add(entry.getId());
                }

                this.clusterButton.setEnabled(clustersIDs.size() > 0);
                this.lastSelectedClustersIds = clustersIDs;

                this.highlightTunnels(clustersIDs);
                break;
            case CLUSTER_DETAIL:
                TunnelCharacteristicsEntry entry = this.characteristicsModel.getEntry(rowsSet.iterator().next());

                if (entry != null) {
                    this.detailButton.setEnabled(true);

                    this.highlightTunnelSnapshot(entry.getPriority(), entry.getTunnelId(), entry.getSnapshotId()); // clusterID, tunnelID, snapID);
                }
                break;
            case TUNNEL_DETAIL:
                Set<Residue> residues = this.profilesModel.getSelectedResidues(rowsSet, colsSet);

                clusterID = this.lastSelectedClusterPriority;
                tunnelID = this.lastSelectedTunnelId;
                snapID = this.lastSelectedSnapId - 1;

                this.highlightSpheres(clusterID, tunnelID, snapID, rowsSet);
                StatisticsHelper.highlightResidues(residues);
        }

        this.preventCallback = false;
    }

    /**
     * After the user double-clicks on a row a transition is processed. SUMMARY
     * -> CLUSTER_DETAIL -> TUNNEL_DETAIL
     *
     * @param evt
     */
    private void onRowDoubleClickHandler(MouseEvent evt) {
        JTable table = (JTable) evt.getSource();
        int[] rows = new int[table.getSelectedRows().length];
        for (int i = 0; i < table.getSelectedRows().length; i++) {
            rows[i] = table.getRowSorter().convertRowIndexToModel(table.getSelectedRows()[i]);
        }

        if (rows.length == 0) {
            return;
        }

        switch (this.getMode()) {
            case SUMMARY:
                Set<Integer> clusterPriorities = new HashSet<>();

                for (int i = 0; i < rows.length; i++) {
                    SummaryEntry entry = this.summaryModel.getEntry(rows[i]);
                    clusterPriorities.add(entry.getId());
                }

                // highglight all clusters
                this.showClusterDetails(clusterPriorities);
                break;
            case CLUSTER_DETAIL:
                TunnelCharacteristicsEntry entry = this.characteristicsModel.getEntry(rows[0]);

                if (entry != null) {
                    this.showTunnelDetail(entry.getPriority(), entry.getTunnelId(), entry.getSnapshotId());
                }
                break;
            case TUNNEL_DETAIL:
                // nothing to be done here, other transition doesn't exist
                break;
        }
    }

    /**
     *
     * @param tunnelId
     * @return
     */
    public boolean isTunnelActive(int tunnelId) {
        return this.lastSelectedClustersIds.contains(tunnelId);
    }

    public void tunnelResultRemove(TunnelEvent e) {
        if (e.getTunnelResult().equals(result)) {
            clear();
        }
    }

    @Override
    public void tunnelRemoved(TunnelEvent e) {
        if (e.getTunnelResult().equals(result)) {
            this.refresh();
        }
    }

    @Override
    public void tunnelAdded(TunnelEvent e) {
        if (e.getTunnelResult().equals(result)) {
            this.refresh();
        }
    }

    @Override
    public void activeTunnelsChanged(TunnelEvent e) {
        if (!this.preventCallback) {
            // activates all tunnels that were activated via control panel
            this.activateTunnels(this.tunnelController.getActiveTunnels(this.result));

            if (this.hideInactive() && tunnelController.isActive(e.getTunnel())) {
                Set<Integer> tunnelIds = new HashSet<>();

                for (Tunnel tunnel : tunnelController.getActiveDataItems()) {
                    if (tunnel.getTunnelResult().equals(this.result)) {
                        tunnelIds.add(tunnel.getPriority());
                    }

                }

                highlightTunnels(tunnelIds);

                // updates the tabpage's title in case of tunnel's renaming
                this.updateTitle();

                this.dataTable.repaint();
            }
        }
    }

    /**
     * Open a new tabpage and set provided data. This action occur after the
     * user click on "Open in new panel" option from context menu that is pop up
     * after right click on a data table.
     *
     * @param e
     */
    private void copyTableRequestHandler(ActionEvent e) {
        if (this.getMode() == Mode.TUNNEL_DETAIL) {
            return;
        }

        JTable table = this.dataTable;
        int[] rows = new int[table.getSelectedRows().length];
        for (int i = 0; i < table.getSelectedRows().length; i++) {
            rows[i] = table.getRowSorter().convertRowIndexToModel(table.getSelectedRows()[i]);
        }

        StatisticsTableClickedEvent se;
        if (this.getMode() == Mode.SUMMARY) {

            Set<Integer> clustersToOpen = new HashSet<>();

            for (int i = 0; i < rows.length; i++) {
                SummaryEntry entry = this.summaryModel.getEntry(rows[i]);

                clustersToOpen.add(entry.getId());
            }

            se = new StatisticsTableClickedEvent(TunnelStatisticsPanel.this, Mode.SUMMARY, clustersToOpen);
        } else {
            se = new StatisticsTableClickedEvent(TunnelStatisticsPanel.this, Mode.CLUSTER_DETAIL, new ArrayList<>(Arrays.asList(this.lastSelectedClusterPriority, this.lastSelectedTunnelId, this.lastSelectedSnapId)));
        }

        fireTabPageClicked(se);
    }

    /**
     *
     * @param e
     */
    public void handleEvent(StatisticsTableClickedEvent e) {
        switch (e.getPanelMode()) {
            case SUMMARY:
                this.showClusterDetails((Set<Integer>) e.getValue());
                break;
            case CLUSTER_DETAIL:
                List<Integer> arr = (List<Integer>) e.getValue();

                this.showTunnelDetail(arr.get(0), arr.get(1), arr.get(2));
                break;
        }
    }

    @Override
    public void onDynamicsStateChanged(Structure structure) {
        if (structure == null) {
            return;
        }

        int currFrame = (int) (structure.getCurrentFrame()) % structure.getSnapshotCount();

        // fix of smooth animation - when getCurrentFrame() is over real range
        // have to check whether have to stay at the end of the interval
        if ((structure.getCurrentFrame() / structure.getSnapshotCount()) == 1) {
            currFrame = structure.getSnapshotCount() - 1;
        }

        if ((currFrame + 1) != this.lastSelectedSnapId) {
            StatisticsHelper.highlightSpheres(null, null);

            if (this.synchronizeCheckBox.isEnabled() && this.synchronizeCheckBox.isSelected()) {

                if (!structure.equals(this.structure)) {
                    // TODO: reload?
                    return;
                }

                switch (this.getMode()) {
                    case SUMMARY:
                        break;
                    case CLUSTER_DETAIL:
                        break;
                    case TUNNEL_DETAIL:
                        Tunnel t = this.result.getTunnelByPriority(this.lastSelectedClusterPriority);
                        TunnelSnapshot ts = t.getTunnelSnapshotById(currFrame);
                        this.showTunnelDetail(this.lastSelectedClusterPriority, (ts == null ? 1 : ts.getId()), currFrame + 1);
                        break;
                }
            }
        }
    }

}
