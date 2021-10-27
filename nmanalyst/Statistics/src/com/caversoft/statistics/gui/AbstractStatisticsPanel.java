package com.caversoft.statistics.gui;

import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.structure.dynamics.DynamicsListener;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.controller.TunnelEvent;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionActivityListener;
import cz.caver.controller.selection.SelectionChangeListener;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.SelectionListener;
import com.caversoft.statistics.controls.CheckCombo;
import com.caversoft.statistics.controls.CheckComboItem;
import com.caversoft.statistics.controls.CheckComboListener;
import com.caversoft.statistics.table.AbstractStatisticsTableModel;
import com.caversoft.statistics.table.StatisticsCharCellRenderer;
import com.caversoft.statistics.table.StatisticsFloatCellRenderer;
import com.caversoft.statistics.table.StatisticsRowSorter;
import com.caversoft.statistics.table.StatisticsTableRowSorter;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JTable;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableColumnModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import javax.swing.table.TableColumnModel;
import javax.swing.table.TableModel;
import org.openide.util.Lookup;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public abstract class AbstractStatisticsPanel extends JPanel implements CheckComboListener, SelectionListener, SelectionChangeListener, SelectionActivityListener, DynamicsListener {

    /**
     * Panel type used to store opened state of the panel.
     */
    protected final StatisticsPanelType type;
    protected CheckCombo columnSelectorCB = null;
    protected TunnelResult result = null;
    protected boolean loadStatistics = true;
    protected Structure structure = null;
    protected JLabel titleLabel = null;
    private JPopupMenu removeColumnPopupMenu = null;
    protected int columnToRemove = -1;
    private JMenuItem hideMenuItem = null;
    protected StatisticsRowSorter<TableModel, Integer> sorter;
    protected StatisticsTable dataTable;
    private SelectionController selectionController = null;
    protected DynamicsController dynamicsController = null;
    protected RenderManager renderManager = null;

    /**
     * Creates new form AbstractStatisticsPanel
     */
    public AbstractStatisticsPanel(StatisticsPanelType type) {
        initComponents();

        this.type = type;

        renderManager = Lookup.getDefault().lookup(RenderManager.class);

        dynamicsController = Lookup.getDefault().lookup(DynamicsController.class);
        dynamicsController.registerListener(this);

        // add checkbox dropdownlist for hiding of columns
        columnSelectorCB = new CheckCombo();
        columnSelectorCB.addBeforeCheckComboListener(this);
        columnSelectorCB.addAfterCheckComboListener(this);
        columnSelectorCB.addChangedCheckComboListener(this);

        selectionController = Lookup.getDefault().lookup(SelectionController.class);
        selectionController.addSelectionListener(this);
        this.selectionController.addSelectionChangeListener(this);
        this.selectionController.addSelectionActivityListener(this);
    }
    
    public void sortTable() {
        if(sorter != null) {
            sorter.sort();
        }
    }

    protected void addDataTableHandlers(final JTable dataTable) {
        this.removeColumnPopupMenu = new JPopupMenu();
        this.hideMenuItem = new JMenuItem("Hide column");
        this.removeColumnPopupMenu.add(this.hideMenuItem);

        this.hideMenuItem.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent evt) {
                AbstractStatisticsTableModel<?> astb = (AbstractStatisticsTableModel<?>) dataTable.getModel();

                int colId = dataTable.convertColumnIndexToModel(columnToRemove);

                if (columnToRemove >= 0 && columnToRemove < astb.getColumnCount()) {
                    AbstractStatisticsPanel.this.columnSelectorCB.updateItem(colId, false);
                    AbstractStatisticsPanel.this.makeColumnInvisible(astb.getColumn(columnToRemove));
                }
            }
        });

        dataTable.getTableHeader().addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                columnToRemove = dataTable.columnAtPoint(e.getPoint());
                if (columnToRemove >= 0 && e.getButton() == 3) {
                    removeColumnPopupMenu.show(dataTable, e.getX(), e.getY());
                } else {
                    super.mousePressed(e);
                }
            }
        });

        dataTable.addKeyListener(
                new KeyAdapter() {
            @Override
            public void keyReleased(KeyEvent e) {
                if ((e.isControlDown() && e.getKeyCode() == KeyEvent.VK_A)) {
                    selectAll();
                    onRowClickHandler(new MouseEvent(dataTable, e.getID(), e.getWhen(), e.getModifiers(), 0, 0, e.getKeyLocation(), false));
                } else if (e.getKeyCode() == KeyEvent.VK_UP || e.getKeyCode() == KeyEvent.VK_DOWN) {
                    onRowClickHandler(new MouseEvent(dataTable, e.getID(), e.getWhen(), e.getModifiers(), 0, 0, e.getKeyLocation(), false));
                } else if (e.isControlDown() && e.getKeyCode() == KeyEvent.VK_D) {
                    deselectAll();
                }

                RenderingRefresher.requestRefresh();
            }
        });

    }

    protected void selectAll() {
        this.dataTable.selectAll();

        this.dataTable.repaint();
    }

    protected void deselectAll() {
        this.dataTable.clearSelection();

        StatisticsHelper.clearSelection();

        dataTable.repaint();
    }

    public StatisticsPanelType getType() {
        return type;
    }

    public TunnelResult getTunnelResult() {
        return this.result;
    }

    public Structure getStructure() {
        return this.structure;
    }

    public void tunnelRemoved(TunnelEvent e) {
        // nothing
    }

    public void tunnelAdded(TunnelEvent e) {
        // nothing
    }

    public void setTitleLabel(JLabel label) {
        titleLabel = label;
    }

    protected JLabel getTitleLabel() {
        return titleLabel;
    }

    public void activeTunnelsChanged(TunnelEvent e) {
    }

    public abstract void setData(Structure structure, TunnelResult result);

    /**
     * Sets the preferred width of the visible column specified by vColIndex.
     * The column will be just wide enough to show the column head and the
     * widest cell in the column. margin pixels are added to the left and right
     * (resulting in an additional width of 2*margin pixels).
     *
     * @see
     * http://stackoverflow.com/questions/5820238/how-to-resize-jtable-column-to-string-length
     */
    public static void packColumn(JTable table, int vColIndex, int margin) {
        DefaultTableColumnModel colModel = (DefaultTableColumnModel) table.getColumnModel();
        TableColumn col = colModel.getColumn(vColIndex);
        int width;

        // Get width of column header
        TableCellRenderer renderer = col.getHeaderRenderer();
        if (renderer == null) {
            renderer = table.getTableHeader().getDefaultRenderer();
        }
        java.awt.Component comp = renderer.getTableCellRendererComponent(
                table, col.getHeaderValue(), false, false, 0, 0);
        width = comp.getPreferredSize().width;

        // Get maximum width of column data
        for (int r = 0; r < table.getModel().getRowCount(); r++) {
            try {
//                renderer = table.getCellRenderer(r, vColIndex);
//                Object obj = table.getModel().getValueAt(r, vColIndex);
//                comp = renderer.getTableCellRendererComponent(table, obj, false, false, r, vColIndex);
//                width = Math.max(width, comp.getPreferredSize().width);
                
                comp = table.prepareRenderer(renderer, r, vColIndex);
                //Object obj = table.getModel().getValueAt(r, vColIndex);
                //comp = renderer.getTableCellRendererComponent(table, obj, false, false, r, vColIndex);
                width = Math.max(width, comp.getPreferredSize().width);
            } catch (Exception ex) {
            }
        }

        // Add margin
        width += 5 * margin;

        // Set the width
        col.setPreferredWidth(width);
    }

    /**
     * Sets the basic properties of dataTable.
     *
     * @param table
     * @param model
     * @param defaultSortedColumn
     */
    protected void setTableProperties(JTable table, AbstractTableModel model, TableColumnModel columnModel) {
        table.setColumnModel(new DefaultTableColumnModel());
        table.setModel(model);
        table.setColumnModel(columnModel);

        for (int c = 0; c < columnModel.getColumnCount(); c++) {
            AbstractStatisticsPanel.packColumn(table, c, 4);
        }

        if (model instanceof AbstractStatisticsTableModel) {
            dataTable.setToolTips((AbstractStatisticsTableModel) model);
        } else {
            dataTable.setToolTips(null);
        }

        dataTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        dataTable.getTableHeader().setResizingAllowed(true);
        dataTable.getTableHeader().setReorderingAllowed(false);

        table.setRowSorter(sorter);
        table.setDefaultRenderer(Float.class, new StatisticsFloatCellRenderer());
        table.setDefaultRenderer(Character.class, new StatisticsCharCellRenderer());
    }

    /**
     *
     * @param model
     * @param column
     * @return 
     */
    protected StatisticsRowSorter<TableModel, Integer> createRowSorter(TableModel model, int column) {
        StatisticsRowSorter<TableModel, Integer> sort = new StatisticsTableRowSorter<>(model);
        if (column < model.getColumnCount() && model.getColumnCount() > 0) {
            // default sort by the very first column (residue id)
            ArrayList<RowSorter.SortKey> list = new ArrayList<>();
            list.add(new RowSorter.SortKey(column, SortOrder.ASCENDING));
            sort.setSortKeys(list);
        }
        return sort;
    }

    private void makeColumnInvisible(TableColumn col) {
        this.dataTable.getColumnModel().removeColumn(col);
    }

    private void makeColumnVisible(TableColumn col) {
        this.dataTable.getColumnModel().addColumn(col);

        //this.dataTable.getColumnModel().moveColumn(columnToRemove, WIDTH);
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 787, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 284, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    // End of variables declaration//GEN-END:variables
    @Override
    public void beforeItemChangedListener(CheckComboItem store) {
    }

    @Override
    public void afterItemChangedListener(CheckComboItem store) {
        if (!store.getState()) {
            this.makeColumnInvisible((TableColumn) store.getValue());
        } else {
            this.makeColumnVisible((TableColumn) store.getValue());
        }
    }

    @Override
    public void changedItemChangedListener(CheckComboItem store) {
    }

    protected abstract void onRowClickHandler(MouseEvent evt);

    /**
     * Represents a reaction on a selection addition.
     *
     * @param e event that carries added selection
     */
    @Override
    public void selectionAdded(GlobalSelection selection) {
    }

    /**
     * Represents a reaction on a selection removal.
     *
     * @param e event that carries removed selection
     */
    @Override
    public void selectionRemoved(GlobalSelection selection) {
        if (StatisticsHelper.getSelection() != null && StatisticsHelper.getSelection().equals(selection)) {
            StatisticsHelper.setSelection(null);
            this.dataTable.clearSelection();
            this.dataTable.invalidate();
        }
    }

    @Override
    public void selectionPropertiesChanged(GlobalSelection selections) {
        // no reaction
    }

    @Override
    public void activeSelectionsAdded(Collection<GlobalSelection> selections) {
//        if (StatisticsHelper.getSelection() == null) {
//            StatisticsHelper.setSelection(e.getSelection());
//        } else if (StatisticsHelper.getSelection() != null && e.getSelection() != null) {
//            StatisticsHelper.setSelection(e.getSelection());
//        }
//
//        if (this.dataTable instanceof StatisticsJTable && e.getSelection() != null) {
//            // TODO: transform to columns
//            StatisticsJTable table = (StatisticsJTable) this.dataTable;
//            table.selectResidues(e.getSelection().getResidues());
//            this.dataTable.repaint();
//        }
    }

    @Override
    public void activeSelectionsRemoved(Collection<GlobalSelection> selections) {
//        if (StatisticsHelper.getSelection() == null) {
//            StatisticsHelper.setSelection(e.getSelection());
//        } else if (StatisticsHelper.getSelection() != null && e.getSelection() != null) {
//            StatisticsHelper.setSelection(e.getSelection());
//        }
//
//        if (this.dataTable instanceof StatisticsJTable && e.getSelection() != null) {
//            // TODO: transform to columns
//            StatisticsJTable table = (StatisticsJTable) this.dataTable;
//            table.selectResidues(e.getSelection().getResidues());
//            this.dataTable.repaint();
//        }
    }

    @Override
    public void onDynamicsStateChanged(Structure structure) {
    }

    private void updateDataTableSelection() {
        if (dataTable == null) {
            return;
        }

        Set<Residue> selectedResidues = new HashSet<>();
        for (GlobalSelection sel : this.selectionController.getActiveSelections()) {
            selectedResidues.addAll(sel.getResidues());
        }

        dataTable.selectResidues(selectedResidues);
    }

    @Override
    public void selectionElementsAdded(GlobalSelection selection, Collection<StructureElement> elements) {
        updateDataTableSelection();
    }

    @Override
    public void selectionElementsRemoved(GlobalSelection selection, Collection<StructureElement> elements) {
        updateDataTableSelection();
    }

    @Override
    public void selectionChanged(GlobalSelection selection) {
        updateDataTableSelection();
    }
    
     @Override
    public void selectionNameChanged(GlobalSelection selection) {
        // nothing
    }
    
}
