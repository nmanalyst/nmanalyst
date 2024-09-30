package cz.caver.nma.gui;

import javax.swing.*;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.ComboPopup;
import java.awt.*;
import java.awt.event.*;
import java.beans.*;
import java.io.IOException;
import java.io.Serializable;
import java.util.*;
import java.util.List;

public class MultiSelectComboBox extends JComboBox<String> implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<String> items = new ArrayList<>();
    private Set<String> selectedItems = new LinkedHashSet<>();

    private transient PropertyChangeSupport pcs = new PropertyChangeSupport(this);

    // Reference to the popup
    private ComboPopup popup;

    public MultiSelectComboBox() {
        super();
        setEditable(false);
        setRenderer(new MultiSelectRenderer());

        // Add mouse listener to the combo box to capture clicks on the entire area
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                togglePopup();
                e.consume(); // Prevent default behavior
            }
        });
    }

    public void setItems(List<String> items) {
        System.out.println("setItems called with items: " + items);
        this.items = items;
        selectedItems.clear();

        // Clear the combo box model
        setModel(new DefaultComboBoxModel<>());

        // Set the custom UI now that items are initialized
        setUI(new MultiSelectComboBoxUI());

        // Retrieve the popup instance from the UI
        popup = ((MultiSelectComboBoxUI) getUI()).getPopup();

        // Update the display
        updateDisplay();
    }

    private void togglePopup() {
        if (popup != null) {
            if (popup.isVisible()) {
                popup.hide();
            } else {
                popup.show();
            }
        }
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
    }

    private void updateDisplay() {
        // The selected item is always null; we rely on the renderer to display the selected items
        setSelectedItem(null);
        repaint();
    }

    // Implement serialization support
    private void writeObject(java.io.ObjectOutputStream out) throws IOException {
        out.defaultWriteObject();
    }

    private void readObject(java.io.ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        // Reinitialize transient fields after deserialization
        pcs = new PropertyChangeSupport(this);
    }

    @Override
    public void addPropertyChangeListener(PropertyChangeListener listener) {
        if (pcs == null) {
            pcs = new PropertyChangeSupport(this);
        }
        pcs.addPropertyChangeListener(listener);
    }

    @Override
    public void removePropertyChangeListener(PropertyChangeListener listener) {
        if (pcs != null) {
            pcs.removePropertyChangeListener(listener);
        }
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
                    MultiSelectComboBox.this.togglePopup();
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
            if (items == null) {
                items = new ArrayList<>();
            }
            list = new JList<>(new Vector<>(items));
            list.setCellRenderer(new CheckBoxListCellRenderer());
            list.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);

            list.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    int index = list.locationToIndex(e.getPoint());
                    if (index >= 0) {
                        String item = items.get(index);
                        if (selectedItems.contains(item)) {
                            selectedItems.remove(item);
                        } else {
                            selectedItems.add(item);
                        }
                        updateDisplay();
                        pcs.firePropertyChange("selectedItems", null, getSelectedItems());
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
            if (popup != null) {
                hide();
            }
            Component invoker = comboBox;
            Point location = invoker.getLocationOnScreen();
            Dimension size = comboBox.getSize();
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
            setBackground(list.getBackground());
            setForeground(list.getForeground());
            return this;
        }
    }

    private class MultiSelectRenderer extends DefaultListCellRenderer {

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value,
                int index, boolean isSelected, boolean cellHasFocus) {
            if (index == -1) {
                // Combo box displayed value
                String displayText = String.join(", ", selectedItems);
                setText(displayText);
            } else {
                // Items in the drop-down list (we have none)
                setText("");
            }
            return this;
        }
    }
}
