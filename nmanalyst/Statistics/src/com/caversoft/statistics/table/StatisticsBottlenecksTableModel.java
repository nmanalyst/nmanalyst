package com.caversoft.statistics.table;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import caver.api.io.BottleneckEntry;
import caver.api.io.ResidueEntry;
import caver.api.io.StatisticsSnapshot;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class StatisticsBottlenecksTableModel<T extends BottleneckEntry> extends AbstractStatisticsTableModel<T> {

    private List<T> currEntries;
    private List<ResidueEntry> bottlenecksResidues = new ArrayList<>();
    private float thresh = 0;
    private boolean sideChainOnly = false;

    public StatisticsBottlenecksTableModel(Structure structure, TunnelResult result, List<T> statResidues) {
        super(structure, result, statResidues);
        
        for(T be : statResidues) {
            be.setSnapHelper(new StatisticsSnapshot(be.getSnapshot(), structure.getSourceFileIndex(structure.getSourceFileByName(be.getSnapshot()))));
        }
    }

    @Override
    public void init() {

        List<String> columnNames = new ArrayList<>();
        columnNames.add("Snapshot");
        columnNames.add("Cluster");
        //columnNames.add("Tunnel");
        //columnNames.add("Throughput");
        //columnNames.add("Cost");
        //columnNames.add("X");
        //columnNames.add("Y");
        //columnNames.add("Z");
        //columnNames.add("Radius [Å]");

        List<Object> columnIdentifiers = new ArrayList<>();
        for (int i = 0; i < columnNames.size(); i++) {
            this.staticColumns.add(i);
            columnIdentifiers.add(columnNames.get(i));
        }

        this.findUniqueResidues();
        for (ResidueEntry residue : this.bottlenecksResidues) {
            Residue r = this.structure.findResidue(residue.getResChainIdef());
            columnNames.add(this.getResidueLabel(r));
            columnIdentifiers.add(r);
        }
        this.constructColumnModel(columnNames, columnIdentifiers);

        this.columnToolTips = new String[columnNames.size()];
        for (int i = 0; i < columnToolTips.length; i++) {
            this.columnToolTips[i] = columnNames.get(i);
        }

        this.update();
    }

    @Override
    public Set<Residue> getSelectedResidues(Set<Integer> rows, Set<Integer> cols) {
        Set<Residue> residues = new HashSet<>();

        for (Integer col : cols) {
            if (this.staticColumns.contains(col)) {
                continue;
            }

            ResidueEntry re = this.bottlenecksResidues.get(col - 2);
            residues.add(this.structure.findResidue(re.getResChainIdef()));
        }

        return residues;
    }

    private void findUniqueResidues() {
        Set<ResidueEntry> uniqueEntries = new TreeSet<>();
        for (T e : this.entries) {
            for (int i = 0; i < Math.min(3, e.getBottleneckResidues().size()); i++) {
                uniqueEntries.add(e.getBottleneckResidues().get(i));
            }
        }
        bottlenecksResidues.clear();
        bottlenecksResidues.addAll(uniqueEntries);
    }

    public float getThresh() {
        return thresh;
    }

    public void setThresh(float thresh) {
        this.thresh = thresh;

        this.update();
    }

    public boolean isSideChainOnly() {
        return sideChainOnly;
    }

    public void setSideChainOnly(boolean sideChainOnly) {
        this.sideChainOnly = sideChainOnly;

        this.update();
    }

    @Override
    public T getEntry(int row) {
        return this.currEntries.get(row);
    }

    @Override
    public int getRowCount() {
        return this.currEntries.size();
    }

    public void removeEntry(int tunnelId) {
        boolean entryRemoved = false;
        for (int i = this.entries.size() - 1; i >= 0; i--) {
            T entry = this.entries.get(i);

            if (entry.getClusterId() == tunnelId) {
                this.entries.remove(i);
                entryRemoved = true;
            }
        }

        if (entryRemoved) {
            this.update();
        }
    }

    public final void update() {
        List<T> selectedEntries = new ArrayList<>();

        for (T entry : this.entries) {
            if (this.result.getTunnelByPriority(entry.getClusterId()) == null) {
                continue;
            }

            int count = this.countTunnelsInCluster(entry.getClusterId());

            for (int i = 0; i < 3; i++) {
                int residuesCount = countResiduesInCluster(entry.getClusterId(), entry.getBottleneckResidues().get(i));

                if (((float) residuesCount / count) >= this.thresh) {
                    selectedEntries.add(entry);
                    break;
                }
            }
        }

        this.currEntries = selectedEntries;


        if (!this.currEntries.isEmpty()) {
            this.fireTableDataChanged();
        } else {
            //this.fireTableStructureChanged();
        }
    }

    private int countTunnelsInCluster(int clusterId) {
        int counter = 0;
        for (BottleneckEntry entry : this.entries) {
            if (entry.getClusterId() == clusterId) {
                counter++;
            }
        }
        return counter;
    }

    private int countResiduesInCluster(int clusterId, ResidueEntry re) {
        int counter = 0;
        for (T entry : this.entries) {
            if (entry.getClusterId() == clusterId) {
                for (int i = 0; i < 3; i++) {
                    if (entry.getBottleneckResidues().get(i).equals(re)) {
                        counter++;
                    }
                }
            }
        }
        return counter;
    }

    @Override
    public Object getValueAt(int row, int col) {

        if (row >= this.currEntries.size()) {
            return null;
        }

        T entry = this.currEntries.get(row);

        //col = this.getProperColumnId(col);

        switch (col) {
            case 0:
                return entry.getSnapHelper(); // .getSnapshot();
            case 1:
                Tunnel t = this.result.getTunnelByPriority(entry.getClusterId());
                if(t == null)
                    return null;
                else
                    return t.getName();
//            case 2:
//                return entry.getTunnelId();
//            case 3:
//                return entry.getThroughput();
//            case 4:
//                return entry.getCost();
//            case 5:
//                return entry.getBottleneckX();
//            case 6:
//                return entry.getBottleneckY();
//            case 7:
//                return entry.getBottleneckZ();
//            case 8:
//                return entry.getBottleneckR();
            default:
                ResidueEntry res = this.bottlenecksResidues.get(col - 2);

                char r = ' ';
                for (int i = 0; i < 3; i++) {
                    if (entry.getBottleneckResidues().get(i).equals(res)) {
                        r = '*';
                    }
                }

                return r;
        }
    }
}
