package com.caversoft.statistics.table;

import java.awt.Color;
import java.awt.Component;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;

/**
 * Custom rendering of StatisticsDataTable.
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class StatisticsDefaultCellRenderer extends DefaultTableCellRenderer {

    protected void setColors(boolean isMergedTunnel) {
        if (isMergedTunnel) {
                this.setBackground(Color.lightGray);
            } else {
                this.setBackground(Color.white);
            }

            this.setForeground(Color.black);
    }
    
    @Override
    public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {

        AbstractStatisticsTableModel<?> model = (AbstractStatisticsTableModel<?>) table.getModel();

        if (isSelected) {
            return super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
        } else {
            boolean isMergedTunnel = model.isMergedTunnel(table.convertRowIndexToModel(row));
            
            this.setColors(isMergedTunnel);
            
            if (value != null) {
                this.setText(value.toString());
            }
        }

        return this;
    }
    
}
