package com.caversoft.statistics.table;

import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.chemistry.ResidueType;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.Structure;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.TableColumn;
import javax.swing.table.TableColumnModel;

/**
 * @param <T> table model data type
 * 
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public abstract class AbstractStatisticsTableModel<T> extends AbstractTableModel {

    protected List<T> entries = null;
    protected Structure structure = null;
    protected TunnelResult result = null;
    protected String[] columnToolTips;
    protected StatisticsTableColumnModel columnModel = null;
    protected Set<Integer> staticColumns = new HashSet<>();
    protected Set<Integer> selectedNonStaticColumns = new HashSet<>();

    public AbstractStatisticsTableModel(Structure structure, TunnelResult result, List<T> entries) {
        this.structure = structure;
        this.result = result;
        this.entries = entries;
    }

    public Set<Integer> getStaticColumns() {
        return staticColumns;
    }

    public Set<Integer> getSelectedNonStaticColumns() {
        return selectedNonStaticColumns;
    }

    public String getColumnTooltip(int colId) {
        if (colId < columnToolTips.length) {
            return columnToolTips[colId];
        } else {
            return "";
        }
    }

    public TableColumnModel getColumnModel() {
        return columnModel;
    }

    protected String getResidueLabel(Residue residue) {
        if (residue.isLigand()) {
            return String.format("%s%d", residue.getIdentifier(), residue.getSequenceNumber());
        } else {
            ResidueType rt = Chemistry.getResidueType(residue.getIdentifier());
            return String.format("%s%d", (rt == null ? "X" : rt.getShortcut()), residue.getSequenceNumber());
        }
    }

    protected void init() {
        // default empty implementation
    }

    protected void constructColumnModel(List<String> columnNames, List<Object> columnIdentifiers) {
        int counter = 0;
        columnModel = new StatisticsTableColumnModel();
        
        for (int i = 0; i < columnNames.size(); i++) {
            String str = columnNames.get(i);
            TableColumn col = new TableColumn();
            col.setHeaderValue(str);

            if (columnIdentifiers == null || i > columnIdentifiers.size() - 1) {
                col.setIdentifier(str);
            } else {
                col.setIdentifier(columnIdentifiers.get(i));
            }
            col.setModelIndex(counter++);
            columnModel.addColumn(col);
        }
    }

    protected void constructColumnModel(List<String> names) {
        constructColumnModel(names, null);
    }

    public void refreshColumnModel() {
    }

    public TableColumn getColumn(int index) {
        return columnModel.getColumn(index);
    }

    @Override
    public String getColumnName(int index) {
        return columnModel.getAllColumns(index).getHeaderValue().toString();
    }

    @Override
    public int getColumnCount() {
        if (columnModel == null) {
            return 1;
        }
        return columnModel.getColumnCount();
    }

    /*
     * Don't need to implement this method unless your table's
     * editable.
     */
    @Override
    public boolean isCellEditable(int row, int col) {
        return false;
    }

    /*
     * Don't need to implement this method unless your table's
     * data can change.
     */
    @Override
    public void setValueAt(Object value, int row, int col) {
        //fireTableCellUpdated(row, col);
    }

    @Override
    public Class<?> getColumnClass(int c) {
        Object value = getValueAt(0, c);
        if (value == null) {
            return null;
        } else {
            return value.getClass();
        }
    }

    public String getCellTooltip(int row, int column) {
        return "";
    }
    
    public boolean isMergedTunnel(int row) {
        return false;
    }
    
    public abstract T getEntry(int row);

    public abstract Set<Residue> getSelectedResidues(Set<Integer> rows, Set<Integer> cols);
    
}
