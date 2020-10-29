package cz.caver.bioprodict.gui;

import cz.caver.bioprodict.BioprodictVisualizationHelper;
import cz.caver.bioprodict.Position3dm;
import java.awt.Color;
import java.awt.Component;
import java.util.List;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class BioprodictTableCellRenderer extends DefaultTableCellRenderer {

    private List<Position3dm> positions = null;

    public BioprodictTableCellRenderer(List<Position3dm> positions) {
        this.positions = positions;
    }

    @Override
    public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {

        Object obj = table.getModel().getValueAt(row, column);

        if (obj instanceof Position3dm) {
            Position3dm pos = (Position3dm) obj;
            this.setBackground(BioprodictVisualizationHelper.getColor(pos, positions).toColor());
            this.setForeground(Color.BLACK);
            this.setText(Float.toString(pos.getValue()));
        }
       
        return this;
    }
}
