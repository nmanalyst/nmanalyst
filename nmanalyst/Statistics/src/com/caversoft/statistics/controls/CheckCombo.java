package com.caversoft.statistics.controls;

import com.caversoft.color.Color;
import com.caversoft.statistics.table.AbstractStatisticsTableModel;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.table.TableColumn;

/**
 * Class describing ComboBox component whose every item is a checkbox.
 *
 * @author Craig Wood
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @see http://www.coderanch.com/t/343024/GUI/java/Components-JComboBox
 */
public class CheckCombo implements ActionListener {

    private List<CheckComboItem> items = new ArrayList<>();
    private JPanel panel = null;
    private JComboBox<CheckComboItem> baseCombo = null;
    private JButton allButton = null;
    private JButton invertButton = null;
    private boolean initializing = false;
    private List<CheckComboListener> afterListeners = new ArrayList<>();
    private List<CheckComboListener> beforeListeners = new ArrayList<>();
    private List<CheckComboListener> changedListeners = new ArrayList<>();
    private boolean ctrlPressed = false;

    public void addItem(CheckComboItem item) {
        this.items.add(item);
    }

    public void updateItem(int index, boolean state) {
        this.items.get(index).setState(state);
        this.baseCombo.repaint();
    }

    public void setModel(JTable table, AbstractStatisticsTableModel<?> model) {
        this.items.clear();

        for (int i = 0; i < model.getColumnCount(); i++) {
            TableColumn column = model.getColumn(i);

            //int index =  table.getColumnModel().getColumn(index) .getColumnIndex(column.getModelIndex());
            this.items.add(new CheckComboItem(column.getHeaderValue().toString(), column, true));
        }

        // refresh the combobox
        this.getContent();
    }

    public void addAfterCheckComboListener(CheckComboListener listener) {
        this.afterListeners.add(listener);
    }

    public void addBeforeCheckComboListener(CheckComboListener listener) {
        this.beforeListeners.add(listener);
    }

    public void addChangedCheckComboListener(CheckComboListener listener) {
        this.changedListeners.add(listener);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (this.initializing) {
            return;
        }

        JComboBox<?> cb = (JComboBox<?>) e.getSource();
        CheckComboItem item = (CheckComboItem) cb.getSelectedItem();

        for (CheckComboListener listener : this.beforeListeners) {
            listener.beforeItemChangedListener(item);
        }

        CheckComboRenderer ccr = (CheckComboRenderer) cb.getRenderer();
        item.setState(!item.getState());
        ccr.checkBox.setSelected(item.getState());

        for (CheckComboListener listener : this.changedListeners) {
            listener.changedItemChangedListener(item);
        }

        for (CheckComboListener listener : this.afterListeners) {
            listener.afterItemChangedListener(item);
        }

        if (this.ctrlPressed) {
            SwingUtilities.invokeLater(new Runnable() {
                @Override
                public void run() {
                    CheckCombo.this.baseCombo.showPopup();
                }
            });
        }

    }

    private void selectAllActionHandler(ActionEvent e) {

        for (CheckComboItem item : this.items) {
            for (CheckComboListener listener : this.beforeListeners) {
                listener.beforeItemChangedListener(item);
            }

            if (item.getState()) {
                continue;
            } else {
                item.setState(true);
            }

            for (CheckComboListener listener : this.changedListeners) {
                listener.changedItemChangedListener(item);
            }

            for (CheckComboListener listener : this.afterListeners) {
                listener.afterItemChangedListener(item);
            }
        }

        this.baseCombo.updateUI(); // TODO repaint should be enough
    }

    private void invertSelectionActionHandler(ActionEvent e) {
        for (CheckComboItem item : this.items) {
            for (CheckComboListener listener : this.beforeListeners) {
                listener.beforeItemChangedListener(item);
            }

            item.setState(!item.getState());

            for (CheckComboListener listener : this.changedListeners) {
                listener.changedItemChangedListener(item);
            }

            for (CheckComboListener listener : this.afterListeners) {
                listener.afterItemChangedListener(item);
            }
        }

        this.baseCombo.updateUI(); // TODO repaint should be enough
    }

    public JPanel getContent() {
        this.initializing = true;

        if (this.baseCombo == null) {
            this.baseCombo = new JComboBox<>();
            this.baseCombo.setPreferredSize(new Dimension(150, 25));
            this.baseCombo.setRenderer(new CheckComboRenderer());
            this.baseCombo.addActionListener(this);
            this.baseCombo.addKeyListener(new KeyListener() {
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

        if (this.allButton == null) {
            this.allButton = new JButton("Show all");
            this.allButton.setToolTipText("Set all columns to visible");
            this.allButton.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    selectAllActionHandler(e);
                }
            });
        }

        if (this.invertButton == null) {
            this.invertButton = new JButton("Invert visibility");
            this.invertButton.setToolTipText("Invert visibility of columns");
            this.invertButton.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    invertSelectionActionHandler(e);
                }
            });
        }

        this.baseCombo.removeAllItems();

        for (CheckComboItem item : this.items) {
            this.baseCombo.addItem(item);
        }

        if (this.panel == null) {
            this.panel = new JPanel();

            JLabel lbl = new JLabel();
            //lbl.setSize(100, 20);
            lbl.setText("Visible columns:");

            this.panel.add(lbl);
            this.panel.add(this.baseCombo);
            this.panel.add(this.allButton);
            this.panel.add(this.invertButton);
        }

        this.initializing = false;

        return panel;
    }
}

/**
 * adapted from comment section of ListCellRenderer api
 */
class CheckComboRenderer implements ListCellRenderer<CheckComboItem> {

    JCheckBox checkBox;
    JLabel label;

    public CheckComboRenderer() {
        checkBox = new JCheckBox();
        label = new JLabel();
    }

    @Override
    public Component getListCellRendererComponent(JList<? extends CheckComboItem> list,
            CheckComboItem value,
            int index,
            boolean isSelected,
            boolean cellHasFocus) {
        if (index > -1) {
            if (value != null && value.getValue() != null) {
                checkBox.setText(value.getText());
                checkBox.setSelected(value.getState());
                checkBox.setBackground(isSelected ? Color.CAVER_DARK_BLUE : Color.white);
                checkBox.setForeground(isSelected ? Color.CAVER_ORANGE : Color.black);
            }
            return checkBox;
        } else {
            label.setText("Select...");
            return label;
        }
    }
    
}
