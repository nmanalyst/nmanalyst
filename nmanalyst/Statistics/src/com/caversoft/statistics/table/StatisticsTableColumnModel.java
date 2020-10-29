/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package com.caversoft.statistics.table;

import java.util.ArrayList;
import java.util.List;
import javax.swing.table.DefaultTableColumnModel;
import javax.swing.table.TableColumn;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class StatisticsTableColumnModel extends DefaultTableColumnModel {

    List<TableColumn> allColumns = new ArrayList<>();

    public StatisticsTableColumnModel() {
    }

    public int getAllColumnsCount() {
        return allColumns.size();
    }
    
    @Override
    public void addColumn(TableColumn column) {
        super.addColumn(column);

        for (int i = 0; i < this.getColumnCount(); i++) {
            TableColumn col = this.getColumn(i);

            if (col.getModelIndex() < column.getModelIndex()) {
                continue;
            } else {
                this.moveColumn(this.getColumnCount() - 1, i);
                break;
            }
        }

        if (!this.allColumns.contains(column)) {
            this.allColumns.add(column);
        }
    }

    public TableColumn getAllColumns(int index) {
        return this.allColumns.get(index);
    }
}
