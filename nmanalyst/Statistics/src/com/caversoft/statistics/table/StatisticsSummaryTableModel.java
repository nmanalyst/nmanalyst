package com.caversoft.statistics.table;

import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.Structure;
import caver.api.io.SummaryEntry;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class StatisticsSummaryTableModel<T extends SummaryEntry> extends AbstractStatisticsTableModel<T> {

    private Map<Integer, T> entriesByPriority = null;

    public StatisticsSummaryTableModel(Structure structure, TunnelResult result, List<T> statResidues) {
        super(structure, result, statResidues);
    }

    @Override
    public void init() {

        this.columnToolTips = new String[]{"Cluster identification", "Number of tunnels in given cluster", "Number of snapshots with at least one tunnel with radius >= probe_radius",
            "Average bottleneck radius", "Standard deviation", "Maximum bottleneck radius", "Average tunnel length", "Standard deviation", "Average tunnel curvature",
            "Cluster Priority", "Standard deviation", "Tunnel priority calculated by averaging tunnel throughputs over all snapshots", "Standard deviation"};

        List<String> columnNames = new ArrayList<>(Arrays.asList("ID", "No", "No_snaps", "Avg_BR [Å]", "SD", "Max_BR [Å]", "Avg_L [Å]", "SD", "Avg_C", "SD", "Priority", "Avg_throughput", "SD"));
        this.constructColumnModel(columnNames);

        this.entriesByPriority = new HashMap<>();
        for (T se : entries) {
            this.entriesByPriority.put(se.getId(), se); 
        }
    }

    @Override
    public boolean isMergedTunnel(int row) {
        Tunnel t = this.result.getTunnel(row);

        if (t == null) {
            return false;
        } else {
            return t.isMerged();
        }
    }

    @Override
    public T getEntry(int id) {
        Tunnel tunnel = this.result.getTunnel(id);

        if (tunnel == null) {
            return null;
        } else {
            return this.findEntry(tunnel.getPriority());
        }
    }

    @Override
    public int getRowCount() {
        return this.result.getTunnelCount();
    }

    private T findEntry(int id) {
        return this.entriesByPriority.get(id);
    }

    @Override
    public Object getValueAt(int row, int col) {
        Tunnel tunnel = this.result.getTunnel(row);

        if (tunnel == null) {
            return null;
        }

        SummaryEntry entry = this.findEntry(tunnel.getPriority());

        if (entry == null) {
            return null;
        }

        //col = this.getProperColumnId(col);

        switch (col) {
            case 0:
                return tunnel.toString();
            case 1:
                return entry.getNo();
            case 2:
                return entry.getNo_snaps();
            case 3:
                return entry.getAvg_br();
            case 4:
                return entry.getSd();
            case 5:
                return entry.getMax_br();
            case 6:
                return entry.getAvg_l();
            case 7:
                return entry.getSd2();
            case 8:
                return entry.getAvg_c();
            case 9:
                return entry.getSd3();
            case 10:
                return entry.getPriority();
            case 11:
                return entry.getAvg_throughput();
            case 12:
                return entry.getSd4();
            case 13:
                return entry.getAvg_up_e_br();
            case 14:
                return entry.getSd5();
            case 15:
                return entry.getMax_up_e_br();
            case 16:
                return entry.getAvg_up_e_br();
            case 17:
                return entry.getMax_up_e_tr();
            default:
                return null;
        }
    }

    @Override
    public Set<Residue> getSelectedResidues(Set<Integer> rows, Set<Integer> cols) {
        return new HashSet<>();
    }
}
