package com.caversoft.statistics.table;

import com.caversoft.statistics.StatisticsTunnelProfileEntry;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.Structure;
import caver.api.io.TunnelProfileEntrySphere;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class StatisticsProfilesTableModel<T extends StatisticsTunnelProfileEntry> extends AbstractStatisticsTableModel<T> {

    private List<Set<Residue>> residuesBySpheres = null;
    private List<Residue> tunnelResidues = null;
    private List<Residue> snapshotResidues = null;
    private T tunnelEntry = null;
    private String[] columnToolTipsCache = null;

    public StatisticsProfilesTableModel(Structure structure, TunnelResult result, List<T> statResidues) {
        super(structure, result, statResidues);

    }

    @Override
    public void init() {
        columnToolTipsCache = new String[] {
            "Tunnel length",
            "X-coordinate of sphere centre",
            "Y-coordinate of sphere centre",
            "Z-coordinate of sphere centre",
            "Distance of the current sphere from the first tunnel sphere",
            "Sphere radius"
        };
    }

    @Override
    public T getEntry(int row) {
        return tunnelEntry;
    }

    public T findEntry(int clusterId, String snapName, int tunnelId) {
        for (T entry : entries) {
            if ((entry.getSnapshot() == null || entry.getSnapshot().contains(snapName))
                    && entry.getClusterId() == clusterId
                    && entry.getTunnelId() == tunnelId) {
                return entry;
            }
        }

        return null;
    }

    @Override
    public Set<Residue> getSelectedResidues(Set<Integer> rows, Set<Integer> cols) {
        Set<Residue> residues = new HashSet<>();

        for (Integer col : cols) {
            if (staticColumns.contains(col)) {
                continue;
            }

            if (col - 1 < snapshotResidues.size()) {
                Residue residue = snapshotResidues.get(col - 1);
                residues.add(residue);
            }
        }

        return residues;
    }

    public T setTunnel(int clusterId, String snapName, int tunnelId,
            List<Set<Residue>> residuesBySpheres, List<Residue> tunnelResidues, boolean currSnapResidsOnly) {
        
        T entry = findEntry(clusterId, snapName, tunnelId);
        if (entry == null) {
            return null;
        }

        if (tunnelEntry == null || !tunnelEntry.equals(entry)) {
            this.residuesBySpheres = residuesBySpheres;
            this.tunnelResidues = tunnelResidues;
            this.snapshotResidues = new ArrayList<>();
            this.tunnelEntry = entry;
            this.staticColumns.clear();

            List<String> columnNames = new ArrayList<>(Arrays.asList("Length [Å]"));
            List<Object> columnIdentifiers = new ArrayList<>();
            columnIdentifiers.add(columnNames.get(0));
            this.staticColumns.add(0);

            // creation of tooltips
            Set<Residue> mergedSnapshotResidues = new HashSet<>();
            if (currSnapResidsOnly) {
                for (Set<Residue> set : residuesBySpheres) {
                    mergedSnapshotResidues.addAll(set);
                }
            }

            List<String> tooltips = new ArrayList<>();
            tooltips.add(this.columnToolTipsCache[0]);
            for (Residue r : this.tunnelResidues) {
                if (mergedSnapshotResidues.isEmpty() || mergedSnapshotResidues.contains(r)) {
                    tooltips.add(String.format("%s %s", r.getIdentifier(), r.getChainSequenceIdef()));
                    columnNames.add(this.getResidueLabel(r));
                    columnIdentifiers.add(r);
                    this.snapshotResidues.add(r);
                }
            }
            for (int i = 1; i < this.columnToolTipsCache.length; i++) {
                tooltips.add(this.columnToolTipsCache[i]);
            }
            for (String str : Arrays.asList("X", "Y", "Z", "Distance [Å]", "Radius [Å]")) {
                this.staticColumns.add(columnNames.size());
                columnNames.add(str);
                columnIdentifiers.add(str);
            }
            this.columnToolTips = tooltips.toArray(new String[0]);
            
            constructColumnModel(columnNames, columnIdentifiers);
        }

        return entry;
    }

    @Override
    public int getRowCount() {
        if (this.tunnelEntry == null) {
            return 0;
        }

        return this.tunnelEntry.getSpheres().size();
    }

    @Override
    public Object getValueAt(int row, int col) {
        if (this.tunnelEntry == null) {
            return null;
        }

        T entry = this.tunnelEntry;

        if (col == 0) {
            TunnelProfileEntrySphere sphere = entry.getSphere(row);

            return sphere.getDistance();
        } else if (col <= this.snapshotResidues.size()) {
            if (row >= this.residuesBySpheres.size()) {
                return 'e';
            }

            Set<Residue> snapResidues = this.residuesBySpheres.get(row);

            Residue residue = this.snapshotResidues.get(col - 1);

            if (snapResidues.contains(residue)) {
                if (entry.isBottleneckResidue(row, residue)) {
                    return 'b';
                } else {
                    return '*';
                }
            } else {
                return ' ';
            }
        } else {
            TunnelProfileEntrySphere sphere = entry.getSphere(row);

            switch (col - this.snapshotResidues.size()) {
                case 1:
                    return sphere.getX();
                case 2:
                    return sphere.getY();
                case 3:
                    return sphere.getZ();
                //case 4:
                //    return sphere.getDistance();
                case 4:
                    return sphere.getLength();
                case 5:
                    return sphere.getR();
                //case 7:
                //    return sphere.getUpperLimitOfROverestimation();
            }
        }

        return null;
    }
    
}
