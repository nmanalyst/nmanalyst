package com.caversoft.statistics.gui;

import com.caversoft.statistics.table.AbstractStatisticsTableModel;
import com.caversoft.statistics.table.StatisticsDefaultCellRenderer;
import com.caversoft.structure.primary.Residue;
import java.awt.Component;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.util.HashSet;
import java.util.Set;
import javax.swing.JComponent;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;

/**
 * Statistics table component.
 * 
 * @author <a href="mailto:author07@nmanalyst.invalid">Ondřej Strnad</a>
 */
public class StatisticsTable extends JTable {

    private boolean ctrlPressed = false;

    public StatisticsTable() {
        DefaultTableCellRenderer rightRederer = new StatisticsDefaultCellRenderer(); // DefaultCellRenderer();
        rightRederer.setHorizontalAlignment(SwingConstants.RIGHT);

        this.setDefaultRenderer(String.class, rightRederer);
        //this.setDefaultRenderer(Float.class, rightRederer); // StatisticsFloatCellRenderer
        this.setDefaultRenderer(Integer.class, rightRederer);
        this.setDefaultRenderer(Double.class, rightRederer);

        this.addListeners();
    }

    /**
     *
     */
    private void addListeners() {
        this.addKeyListener(new KeyListener() {
            @Override
            public void keyTyped(KeyEvent e) {
            }

            @Override
            public void keyPressed(KeyEvent e) {
                ctrlPressed = ((e.getModifiers() & ActionEvent.CTRL_MASK) == ActionEvent.CTRL_MASK);
            }

            @Override
            public void keyReleased(KeyEvent e) {
                ctrlPressed = ((e.getModifiers() & ActionEvent.CTRL_MASK) == ActionEvent.CTRL_MASK);
            }
        });
    }

    public Set<Integer> getSelectedRowsSet() {
        Set<Integer> rows = new HashSet<>();
        for (int i = 0; i < this.getSelectedRows().length; i++) {
            if (this.getRowSorter() != null) {
                rows.add(this.getRowSorter().convertRowIndexToModel(this.getSelectedRows()[i]));
            } else {
                rows.add(this.getSelectedRows()[i]);
            }
        }
        return rows;
    }

    public Set<Integer> getSelectedColumnsSet() {
        Set<Integer> columns = new HashSet<>();
        for (int i = 0; i < this.getSelectedColumnCount(); i++) {
            int index = this.convertColumnIndexToModel(this.getSelectedColumns()[i]);
            //index = this.convertColumnIndexToView(index);
            columns.add(index);
        }
        return columns;
    }

    public void setToolTips(final AbstractStatisticsTableModel<?> model) {
        getTableHeader().setDefaultRenderer(new TableCellRenderer() {
            final TableCellRenderer defaultRenderer = getTableHeader().getDefaultRenderer();

            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row,
                    int column) {
                JComponent component = (JComponent) defaultRenderer.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);

                if (model == null) {
                    component.setToolTipText(null);
                } else {
                    component.setToolTipText(model.getColumnTooltip(column));
                }
                return component;
            }
        });
    }

    /**
     *
     * @param rowIndex
     * @param columnIndex
     * @param toggle
     * @param extend
     */
    @Override
    public void changeSelection(int rowIndex, int columnIndex, boolean toggle, boolean extend) {
        AbstractStatisticsTableModel<?> model = (AbstractStatisticsTableModel<?>) getModel();

        ListSelectionModel csm = getColumnModel().getSelectionModel();

        columnIndex = this.convertColumnIndexToModel(columnIndex);
        columnIndex = this.convertColumnIndexToView(columnIndex);

        //System.out.println(String.format("toggle: %d, extend: %d", toggle ? 1 : 0, extend ? 1 : 0));

        if (this.ctrlPressed && this.getSelectedRowCount() > 0) {
            if (this.isRowSelected(rowIndex)) {
                if (!model.getStaticColumns().contains(columnIndex)) {
                    if (csm.isSelectedIndex(columnIndex) && !extend) {
                        model.getSelectedNonStaticColumns().remove(columnIndex);
                        csm.removeSelectionInterval(columnIndex, columnIndex);

                        if (this.getSelectedRowCount() > 1 || this.getSelectedColumnCount() == 0) {
                            this.removeRowSelectionInterval(rowIndex, rowIndex);
                        }
                    } else {
                        model.getSelectedNonStaticColumns().add(columnIndex);
                        csm.addSelectionInterval(columnIndex, columnIndex);
                    }
                } else if (!extend) {
                    this.removeRowSelectionInterval(rowIndex, rowIndex);
                }
            } else {
                super.changeSelection(rowIndex, columnIndex, toggle, extend);
            }
        } else {
            if (this.isRowSelected(rowIndex) && this.getSelectedRowCount() == 1 && model.getStaticColumns().contains(columnIndex)) {
                this.removeRowSelectionInterval(rowIndex, rowIndex);
            } else {
                super.changeSelection(rowIndex, columnIndex, toggle, extend);

                // only one row is selected -> select only desired items
                if (this.isRowSelected(rowIndex) && this.getSelectedRowCount() == 1 && model.getStaticColumns().contains(columnIndex)) {
                    this.selectResidues(rowIndex);
                }
            }
        }
    }

    /**
     * Select all residue on a row, that are highlighted.
     *
     * @param rowIndex
     */
    public void selectResidues(int rowIndex) {
        for (int column = 0; column < this.getColumnCount(); column++) {
            Object obj = this.getValueAt(rowIndex, column);

            if ((obj instanceof Character) && ((char) obj != ' ')) {
                this.columnModel.getSelectionModel().addSelectionInterval(column, column);
            }
        }
    }

    /**
     * Selects all columns by given residues.
     *
     * @param residues
     */
    public void selectResidues(Set<Residue> residues) {
        if (this.getRowCount() == 0) {
            return;
        }

        if (this.getSelectedRowCount() == 0) {
            this.getSelectionModel().addSelectionInterval(0, 0);
        }

        this.getColumnModel().getSelectionModel().clearSelection();
        for (int i = 0; i < this.columnModel.getColumnCount(); i++) {
            TableColumn col = this.columnModel.getColumn(i);

            if (!(col.getIdentifier() instanceof Residue)) {
                continue;
            }

            if (residues.contains((Residue) col.getIdentifier())) {
                this.columnModel.getSelectionModel().addSelectionInterval(i, i);
            }
        }
    }
    
}
