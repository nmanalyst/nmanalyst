package com.caversoft.statistics.table;

import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import caver.api.io.TunnelCharacteristicsEntry;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class StatisticsClustersTableModel<T extends TunnelCharacteristicsEntry> extends AbstractStatisticsTableModel<T> {

    private List<T> validEntries;
    private Set<Integer> clusterIds;

    public StatisticsClustersTableModel(Structure structure, TunnelResult result, List<T> statResidues) {
        super(structure, result, statResidues);
    }

    @Override
    public void init() {
        List<String> columnNames = new ArrayList<>();
        columnNames.add("Snapshot");
        columnNames.add("Tunnel cluster");
        columnNames.add("Tunnel");
        columnNames.add("Throughput");
        columnNames.add("Cost");
        columnNames.add("Bottleneck radius [Å]");
        columnNames.add("Length [Å]");
        columnNames.add("Curvature");        
        super.constructColumnModel(columnNames);

        this.columnToolTips = new String[]{"Name of input structure", "Cluster identification", "Tunnel identification", "Tunnel throughput",
            "Tunnel cost defined as the balance between its width and length", "Radius of bottleneck", "Tunnel length", "Ratio between tunnel length an d shortest possible distance between the tunnel starting and ending point"};

    }

    public void setVisibleClusters(Set<Integer> clusterIds) {
        boolean equals = true;

        if (this.clusterIds != null && clusterIds != null) {
            for (Integer i : clusterIds) {
                if (!this.clusterIds.contains(i)) {
                    equals = false;
                }
            }
        }

        if (this.clusterIds == null || !equals) {

            this.clusterIds = clusterIds;
            this.findValidEntries();
        }
    }

    @Override
    public int getRowCount() {
        return this.validEntries.size();
    }

    private void findValidEntries() {
        validEntries = new ArrayList<>();

        for (T entry : this.entries) {
            if (this.clusterIds.contains(entry.getPriority())) {
                validEntries.add(entry);
            }
        }
    }

    @Override
    public Object getValueAt(int row, int col) {

        TunnelCharacteristicsEntry entry = this.validEntries.get(row);

        switch (col) {
            case 0:
                return entry.getSnapshot();
            //case 1:
            //    return this.result.getFilenames().indexOf(entry.getSnapshot()) + 1; // .getTunnelById(entry.getClusterId()).getTunnelSnapshotByName(entry.getSnapshot()).getSnapshotId() + 1; // this.result.getTunnel(col) entry.getSnapshotId();
            case 1:
                Tunnel t = this.result.getTunnelByPriority(entry.getPriority());
                if(t == null)
                    return null;
                else
                    return t.getName();
            case 2:
                return entry.getTunnelId();
            case 3:
                return entry.getThroughput();
            case 4:
                return entry.getCost();
            case 5:
                return entry.getBottleneck();
            //case 6:
            //    return entry.getBottleneckRErrorBound();
            case 6:
                return entry.getLength();
            case 7:
                return entry.getCurvature();
            default:
                return null;
        }
    }

    @Override
    public T getEntry(int row) {
        return this.validEntries.get(row);
    }

    @Override
    public Set<Residue> getSelectedResidues(Set<Integer> rows, Set<Integer> cols) {
        return new HashSet<>();
    }
}
