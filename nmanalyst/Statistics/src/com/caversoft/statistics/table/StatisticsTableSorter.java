package com.caversoft.statistics.table;

import javax.swing.DefaultRowSorter;
import javax.swing.table.TableColumnModel;
import javax.swing.table.TableModel;
import javax.swing.table.TableRowSorter;
import javax.swing.table.TableStringConverter;

/**
 * Sorts a statistics table with the JDK's {@link TableRowSorter}: each column sorts ascending on a first click and
 * descending on a second, numbers as numbers and text as text, ties in model order.
 * <p>
 * A statistics table can hide columns. A hidden column leaves the table's column model but keeps its model index,
 * so this sorter counts every column of the model's {@link StatisticsTableColumnModel}, hidden ones included; for any
 * other model it counts the model's columns.
 *
 * @author Pierre Bedoucha
 */
public class StatisticsTableSorter extends TableRowSorter<TableModel> {

    public StatisticsTableSorter(TableModel model) {
        super(model);
    }

    @Override
    public void setModel(TableModel model) {
        super.setModel(model);
        setModelWrapper(new AllColumns(model));
    }

    /**
     * The number of columns the sorter accepts for the model: every column of a statistics table, hidden or not.
     */
    static int columnCount(TableModel model) {
        if (model instanceof AbstractStatisticsTableModel) {
            TableColumnModel columns = ((AbstractStatisticsTableModel<?>) model).getColumnModel();
            if (columns instanceof StatisticsTableColumnModel) {
                return ((StatisticsTableColumnModel) columns).getAllColumnsCount();
            }
        }
        return model.getColumnCount();
    }

    /** The model as the sorter reads it: rows by model index, values as the model gives them. */
    private final class AllColumns extends DefaultRowSorter.ModelWrapper<TableModel, Integer> {

        private final TableModel model;

        AllColumns(TableModel model) {
            this.model = model;
        }

        @Override
        public TableModel getModel() {
            return model;
        }

        @Override
        public int getColumnCount() {
            return model == null ? 0 : columnCount(model);
        }

        @Override
        public int getRowCount() {
            return model == null ? 0 : model.getRowCount();
        }

        @Override
        public Object getValueAt(int row, int column) {
            return model.getValueAt(row, column);
        }

        @Override
        public String getStringValueAt(int row, int column) {
            TableStringConverter converter = getStringConverter();
            if (converter != null) {
                String text = converter.toString(model, row, column);
                return text == null ? "" : text;
            }
            Object value = getValueAt(row, column);
            String text = value == null ? null : value.toString();
            return text == null ? "" : text;
        }

        @Override
        public Integer getIdentifier(int row) {
            return row;
        }
    }
}
