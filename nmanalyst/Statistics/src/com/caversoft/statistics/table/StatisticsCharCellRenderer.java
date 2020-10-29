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
public class StatisticsCharCellRenderer extends DefaultTableCellRenderer {

    public static Color GREEN = new Color(49, 163, 84);
    
    @Override
    public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {

        AbstractStatisticsTableModel<?> model = (AbstractStatisticsTableModel<?>) table.getModel();

        this.setBackground(table.getBackground());
        this.setForeground(table.getForeground());

        String tooltip = model.getCellTooltip(table.convertRowIndexToModel(row), table.convertColumnIndexToModel(column));
        
        this.setText("");

        if (tooltip.isEmpty()) {
            this.setToolTipText(null);
        } else {
            this.setToolTipText(tooltip);
        }

        if (model.getColumnModel().getSelectionModel().isSelectedIndex(column)
                && table.isRowSelected(row)) {
            this.setBackground(Color.YELLOW);
        } else {
            if (value != null) {
                switch ((char) value) {
                    case '*':
                        if (model.getColumnModel().getSelectionModel().getMaxSelectionIndex() == model.getColumnModel().getSelectionModel().getMinSelectionIndex()
                                && model.getStaticColumns().contains(model.getColumnModel().getSelectionModel().getMaxSelectionIndex())
                                && isSelected) {
                            this.setBackground(Color.YELLOW);
                        } else {
                            this.setBackground(StatisticsCharCellRenderer.GREEN);
                        }
                        break;
                    case 'y':
                        this.setBackground(Color.YELLOW);
                        break;
                    case 'b':
                        this.setBackground(Color.BLUE);
                        break;
                    case '$':
                        if (isSelected) {
                            this.setBackground(Color.YELLOW);
                        } else {
                            this.setBackground(StatisticsCharCellRenderer.GREEN);
                        }
                        break;
                }
            }
        }

        boolean isMergedTunnel = model.isMergedTunnel(table.convertRowIndexToModel(row));
        if(isMergedTunnel) {
            this.setBackground(Color.lightGray);
        }
        
        return this;
    }
    
}
