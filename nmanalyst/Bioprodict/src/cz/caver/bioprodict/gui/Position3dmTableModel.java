package cz.caver.bioprodict.gui;

import cz.caver.bioprodict.Position3dm;
import com.caversoft.structure.primary.Residue;
import java.util.List;
import javax.swing.table.AbstractTableModel;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class Position3dmTableModel extends AbstractTableModel {

    private List<String> columnNames;
    private List<Position3dm> positions;
    private List<Residue> residues;

    public Position3dmTableModel(List<String> columns, List<Position3dm> positions, List<Residue> residues) {
        this.columnNames = columns;
        this.positions = positions;
        this.residues = residues;
    }

    public List<Position3dm> getPositions() {
        return this.positions;
    }

    public List<Residue> getResidues() {
        return this.residues;
    }

    @Override
    public int getRowCount() {
        return this.positions.size();
    }

    @Override
    public int getColumnCount() {
        return this.columnNames.size();
    }

    @Override
    public String getColumnName(int col) {
        return columnNames.get(col);
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        switch (columnIndex) {
            case 0: // pos
                return this.positions.get(rowIndex).getAligmentPosition();
            case 1: // residue idef
                Residue residue = this.residues.get(rowIndex);
                return residue.toString(); // residue.getSequenceIdef() + " " + residue.getIdentifier();                
            case 2: // value
                return this.positions.get(rowIndex);
        }

        return "";
    }

    @Override
    public Class<? extends Object> getColumnClass(int c) {
        switch (c) {
            case 0:
                return Integer.class;
            case 1:
                return String.class;
            case 2:
                return Position3dm.class;
        }
        
        return String.class;
    }
}
