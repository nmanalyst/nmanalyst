package com.caversoft.statistics.table;

import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.Structure;
import caver.api.io.ResidueEntry;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class StatisticsResiduesTableModel<T extends ResidueEntry> extends AbstractStatisticsTableModel<T> {

    private List<T> currResidues;
    private float thresh = 0;
    private boolean sideChainOnly = false;

    public StatisticsResiduesTableModel(Structure structure, TunnelResult result, List<T> statResidues) {
        super(structure, result, statResidues);

        this.currResidues = new ArrayList<>(new TreeSet<>(this.entries));
    }

    @Override
    public Set<Residue> getSelectedResidues(Set<Integer> rows, Set<Integer> cols) {
        Set<Residue> residues = new HashSet<>();

        for (Integer col : cols) {
            if (col > 0) {
                T entry = this.currResidues.get(col - 1);
                residues.add(this.structure.findResidue(entry.getResChainIdef()));
            }
        }

        return residues;
    }

    @Override
    public void init() {

        List<String> columnNames = this.getColumnNames();
        List<Object> columnIdentifiers = new ArrayList<>();
        columnIdentifiers.add("Cluster");

        for (T entry : this.currResidues) {
            columnIdentifiers.add(this.structure.findResidue(entry.getResChainIdef()));
        }

        this.constructColumnModel(columnNames, columnIdentifiers);

        this.staticColumns.clear();
        this.staticColumns.add(0);
        this.columnToolTips = new String[columnNames.size()];
        for (int i = 0; i < columnNames.size(); i++) {
            this.columnToolTips[i] = columnNames.get(i);
        }
    }

    @Override
    public String getCellTooltip(int row, int column) {

        column = column - 1;

        if (column < 0) {
            return "";
        }

        T entry = this.getEntry(column);
        Tunnel t = this.result.getTunnel(row);

        if (entry.getAtoms().containsKey(t.getPriority())) {
            return entry.getAtoms().get(t.getPriority());
        } else {
            return "";
        }
    }

    private List<String> getColumnNames() {
        List<String> columnNames = new ArrayList<>();
        columnNames.add("Cluster");
        this.staticColumns.add(0);

        Set<Residue> residues = new TreeSet<>();

        for (ResidueEntry entry : this.currResidues) {
            Residue r = this.structure.findResidue(entry.getResChainIdef());
            
            residues.add(r);
        }

        for (Residue r : residues) {
            columnNames.add(this.getResidueLabel(r));
        }

        return columnNames;
    }

    @Override
    public void refreshColumnModel() {
        List<String> columnNames = this.getColumnNames();
        this.constructColumnModel(columnNames);
    }

    @Override
    public T getEntry(int row) {
        return this.currResidues.get(row);
    }

    public float getThresh() {
        return thresh;
    }

    public void setThresh(float thresh) {
        this.thresh = thresh;

        //this.filter();
    }

    public boolean isSideChainOnly() {
        return sideChainOnly;
    }

    public void setSideChainOnly(boolean sideChainOnly) {
        this.sideChainOnly = sideChainOnly;

        //this.filter();
    }

    @Override
    public int getColumnCount() {
        return 1 + this.currResidues.size();
    }

    @Override
    public int getRowCount() {
        return this.result.getTunnelCount();
    }

    public void filter() {
        Set<T> selectedResidues = new TreeSet<>();

        for (T residue : this.entries) {
            for (Tunnel tunnel : this.result.getTunnels()) {
                if (residue.getAvailability(tunnel.getPriority(), thresh, sideChainOnly) != ' ') {
                    selectedResidues.add(residue);
                    break;
                }
            }
        }

        this.currResidues = new ArrayList<>(selectedResidues);

        this.init();
    }

    @Override
    public Object getValueAt(int row, int col) {
        Tunnel t = this.result.getTunnel(row);

        Object value;
        if (col == 0) {
            value = t.toString(); // res.getId();
        } else {
            if (col <= currResidues.size()) {
                ResidueEntry res = this.currResidues.get(col - 1);
                value = res.getAvailability(t.getPriority(), this.thresh, this.sideChainOnly);
            } else {
                //TODO fix properly
                value = " ";
            }
        }

        return value;
    }
}
