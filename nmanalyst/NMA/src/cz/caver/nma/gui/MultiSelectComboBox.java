package cz.caver.nma.gui;

import javax.swing.*;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.ComboPopup;
import java.awt.*;
import java.awt.event.*;
import java.io.Serializable;
import java.util.*;
import java.util.List;

public class MultiSelectComboBox extends JComboBox<String> implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<String> items = new ArrayList<>();
    private Set<String> selectedItems = new LinkedHashSet<>();

    // Move listModel to MultiSelectComboBox
    private DefaultListModel<String> listModel = new DefaultListModel<>();

    public MultiSelectComboBox() {
        super();
        setEditable(false);
        setRenderer(new MultiSelectRenderer());
        // Set the custom UI once during initialization
        setUI(new MultiSelectComboBoxUI());

        // Add mouse listener to the combo box to capture clicks on the entire area
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (isEnabled()) {
                    togglePopup();
                }
                e.consume(); // Prevent default behavior
            }
        });
    }

    public void setItems(List<String> items) {
        System.out.println("setItems called with items: " + items);
        this.items = items;
        selectedItems.clear();

        // Update the list model
        listModel.clear();
        for (String item : items) {
            listModel.addElement(item);
        }

        // Update the display
        updateDisplay();

        // FIX: Clear focus to prevent blue highlight
        clearFocus();
    }

    private void togglePopup() {
        ComboPopup popup = ((MultiSelectComboBoxUI) getUI()).getPopup();
        if (popup != null) {
            if (popup.isVisible()) {
                popup.hide();
            } else {
                popup.show();
            }
        }
    }

    public void clearFocus() {
        // Clear any selection state and repaint
        setSelectedItem(null);
        setFocusable(false);
        SwingUtilities.invokeLater(() -> {
            setFocusable(true);
            repaint();
        });
    }

    public List<String> getItems() {
        return new ArrayList<>(items);
    }

    public List<String> getSelectedItems() {
        return new ArrayList<>(selectedItems);
    }

    public void setSelectedItems(List<String> selectedItems) {
        this.selectedItems = new LinkedHashSet<>(selectedItems);
        updateDisplay();
        // Do not fire property change event here to avoid unwanted triggers
    }

    private void updateDisplay() {
        // The selected item is always null; we rely on the renderer to display the selected items
        setSelectedItem(null);
        repaint();
    }

    // Custom ComboBoxUI to create the popup
    private class MultiSelectComboBoxUI extends BasicComboBoxUI {

        private ComboPopup comboPopup;

        @Override
        protected JButton createArrowButton() {
            JButton arrowButton = super.createArrowButton();
            // Remove existing action listeners
            for (ActionListener al : arrowButton.getActionListeners()) {
                arrowButton.removeActionListener(al);
            }
            // Remove existing mouse listeners
            for (MouseListener ml : arrowButton.getMouseListeners()) {
                arrowButton.removeMouseListener(ml);
            }
            // Add our own listener
            arrowButton.addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    if (MultiSelectComboBox.this.isEnabled()) {
                        MultiSelectComboBox.this.togglePopup();
                    }
                    e.consume(); // Prevent default behavior
                }
            });
            return arrowButton;
        }

        @Override
        protected ComboPopup createPopup() {
            comboPopup = new MultiSelectPopup(comboBox);
            return comboPopup;
        }

        // Method to retrieve the popup instance
        public ComboPopup getPopup() {
            return comboPopup;
        }
    }

    // Custom ComboPopup to display checkboxes
    private class MultiSelectPopup implements ComboPopup {

        private JComboBox<String> comboBox;
        private JList<String> list;
        private JScrollPane scrollPane;
        private Popup popup;
        private AWTEventListener awtEventListener;
        private ComponentListener componentListener;

        public MultiSelectPopup(JComboBox<String> comboBox) {
            this.comboBox = comboBox;

            // Use the listModel from MultiSelectComboBox
            list = new JList<>(listModel);
            list.setCellRenderer(new CheckBoxListCellRenderer());
            list.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);

            list.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (!MultiSelectComboBox.this.isEnabled()) {
                        return;
                    }
                    int index = list.locationToIndex(e.getPoint());
                    if (index >= 0) {
                        String item = listModel.getElementAt(index);
                        if (selectedItems.contains(item)) {
                            selectedItems.remove(item);
                        } else {
                            selectedItems.add(item);
                        }
                        updateDisplay();
                        // Fire property change event when user changes selection
                        MultiSelectComboBox.this.firePropertyChange("selectedItems", null, getSelectedItems());
                        list.repaint();
                    }
                }
            });

            scrollPane = new JScrollPane(list);
            scrollPane.setBorder(BorderFactory.createEmptyBorder());
            scrollPane.setPreferredSize(new Dimension(comboBox.getWidth(), 200));

            // Listen for clicks outside the popup to hide it
            awtEventListener = event -> {
                if (event instanceof MouseEvent) {
                    MouseEvent me = (MouseEvent) event;
                    if (me.getID() == MouseEvent.MOUSE_PRESSED) {
                        if (isVisible() && !SwingUtilities.isDescendingFrom(me.getComponent(), comboBox) && !SwingUtilities.isDescendingFrom(me.getComponent(), list)) {
                            hide();
                        }
                    }
                }
            };
            Toolkit.getDefaultToolkit().addAWTEventListener(awtEventListener, AWTEvent.MOUSE_EVENT_MASK);

            // Listen for component movements and resizing
            componentListener = new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent e) {
                    if (isVisible()) {
                        hide();
                        show();
                    }
                }

                @Override
                public void componentMoved(ComponentEvent e) {
                    if (isVisible()) {
                        hide();
                        show();
                    }
                }
            };
            comboBox.addComponentListener(componentListener);
        }

        @Override
        public void show() {
            if (!MultiSelectComboBox.this.isEnabled()) {
                return;
            }
            if (popup != null) {
                hide();
            }
            Component invoker = comboBox;
            Point location = invoker.getLocationOnScreen();
            Dimension size = comboBox.getSize();
            // Adjust the preferred size of the scroll pane
            scrollPane.setPreferredSize(new Dimension(comboBox.getWidth(), Math.min(200, list.getPreferredSize().height + 5)));
            popup = PopupFactory.getSharedInstance().getPopup(invoker, scrollPane, location.x, location.y + size.height);
            popup.show();
        }

        @Override
        public void hide() {
            if (popup != null) {
                popup.hide();
                popup = null;
            }
        }

        @Override
        public boolean isVisible() {
            return popup != null;
        }

        @Override
        public JList getList() {
            return list;
        }

        @Override
        public MouseListener getMouseListener() {
            return null;
        }

        @Override
        public MouseMotionListener getMouseMotionListener() {
            return null;
        }

        @Override
        public KeyListener getKeyListener() {
            return null;
        }

        @Override
        public void uninstallingUI() {
            comboBox.removeComponentListener(componentListener);
            Toolkit.getDefaultToolkit().removeAWTEventListener(awtEventListener);
        }
    }

    private class CheckBoxListCellRenderer extends JCheckBox implements ListCellRenderer<String> {

        public CheckBoxListCellRenderer() {
            setOpaque(true);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends String> list,
                String value, int index,
                boolean isSelected, boolean cellHasFocus) {
            setText(value);
            setSelected(selectedItems.contains(value));
            setEnabled(MultiSelectComboBox.this.isEnabled());
            setBackground(list.getBackground());
            setForeground(list.getForeground());
            return this;
        }
    }

    private class MultiSelectRenderer extends DefaultListCellRenderer {

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value,
                int index, boolean isSelected, boolean cellHasFocus) {
            // Call super method to ensure proper initialization
            super.getListCellRendererComponent(list, value, index, false, false); // Never show as selected or focused

            if (index == -1) {
                // Combo box displayed value
                String displayText = String.join(", ", selectedItems);
                setText(displayText);
                // Ensure no selection/focus colors
                setBackground(UIManager.getColor("ComboBox.background"));
                setForeground(UIManager.getColor("ComboBox.foreground"));
            } else {
                // Items in the drop-down list (we have none)
                setText("");
            }
            setEnabled(MultiSelectComboBox.this.isEnabled());
            return this;
        }
    }
}
