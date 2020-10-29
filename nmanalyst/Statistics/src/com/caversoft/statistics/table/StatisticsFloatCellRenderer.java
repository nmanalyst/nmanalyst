package com.caversoft.statistics.table;

import java.awt.Component;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JLabel;
import javax.swing.JTable;

/**
 * Custom rendering of StatisticsDataTable.
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class StatisticsFloatCellRenderer extends StatisticsDefaultCellRenderer {

    private final static List<String> noDecimals = new ArrayList<>();
    private final static List<String> oneDecimal = new ArrayList<>();
    private final static List<String> twoDecimals = new ArrayList<>();
    private final static List<String> threeDecimals = new ArrayList<>();

    static {
        noDecimals.add("id");
        noDecimals.add("tunnel cluster");
        noDecimals.add("tunnel");
        noDecimals.add("no");
        noDecimals.add("no_snaps");
        noDecimals.add("snapshot");

        oneDecimal.add("length [å]");
        oneDecimal.add("avg_l");

        twoDecimals.add("bottleneck radius [å]");
        twoDecimals.add("curvature");
        twoDecimals.add("max_br");
        twoDecimals.add("radius [å]");
        twoDecimals.add("distance [å]");
        twoDecimals.add("avg_br [å]");
        twoDecimals.add("max_br [å]");
        twoDecimals.add("avg_l [å]");

        threeDecimals.add("priority");
        threeDecimals.add("cost");
        threeDecimals.add("throughput");
    }

    @Override
    public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {

        AbstractStatisticsTableModel<?> model = (AbstractStatisticsTableModel<?>) table.getModel();
        
        if (isSelected) {
            this.setBackground(table.getSelectionBackground());
            this.setForeground(table.getSelectionForeground());
        } else {
            boolean isMergedTunnel = model.isMergedTunnel(table.convertRowIndexToModel(row));
            
            this.setColors(isMergedTunnel);
        }

        String columnName = table.getColumnName(column).toLowerCase();

        if (value != null) {

            if (value.equals(Float.NaN)) {
                this.setText("-");
            } else {

                double dValue = Double.parseDouble(value.toString());

                DecimalFormat df;

                if (noDecimals.contains(columnName)) {
                    df = new DecimalFormat("#0");
                } else if (oneDecimal.contains(columnName)) {
                    df = new DecimalFormat("#0.0");
                } else if (twoDecimals.contains(columnName)) {
                    df = new DecimalFormat("#0.00");
                } else if (threeDecimals.contains(columnName)) {
                    df = new DecimalFormat("#0.000");
                } else {
                    df = new DecimalFormat("#0.000");
                }

                this.setHorizontalAlignment(JLabel.RIGHT);
                this.setText(df.format(dValue));
            }
        } else {
            this.setText("");
        }

        return this;
    }
    
}
