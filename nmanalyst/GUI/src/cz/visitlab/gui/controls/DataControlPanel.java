package cz.visitlab.gui.controls;

import com.caversoft.color.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.HashMap;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.GroupLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.SwingConstants;
import lombok.NonNull;

/**
 * An abstract panel representing and controlling a single data instance. The class provides a common functionality for
 * all data control panels.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class DataControlPanel extends JPanel {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The flag determining if this panel is selected.
     */
    protected boolean selected;
    /**
     * The last 'gridx' value for the GridBagConstraints used when registering a UI action element. The value starts at
     * a hight number and it is gradually decreased to ensure that a new UI action element is always added at the
     * beginning of the list.
     */
    int lastGlobalGridX = 999;

//==============================================================================
// Variables (UI)
//==============================================================================
    /**
     * The outer wrapper panel spanning the whole data panel.
     */
    protected JPanel wrapperPanel = new JPanel();
    /**
     * The inner wrapper panel spanning the whole data panel.
     */
    protected JPanel innerPanel = new JPanel();
    /**
     * The pop-up menu.
     */
    protected JPopupMenu popupMenu = new JPopupMenu();
    /**
     * The label showing the name of the data.
     */
    protected JLabel nameLabel = new JLabel();
    /**
     * The map with all registered components (keys) and their respective actions (values).
     */
    protected final HashMap<JComponent, Consumer<?>> actions = new HashMap<>();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link DataControlPanel}.
     */
    public DataControlPanel() {
        initUI();
    }

    private void initUI() {
        setBackground(Color.white);
        setBorder(BorderFactory.createEmptyBorder(0, 0, 2, 0));
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

        // ---- wrapperPanel
        wrapperPanel.setBorder(BorderFactory.createLineBorder(Color.CAVER_LIGHT_BLUE));
        wrapperPanel.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent evt) {
                wrapperPanelMousePressedMy(evt);
            }
        });
        GroupLayout wrapperPanelLayout = new GroupLayout(wrapperPanel);
        wrapperPanel.setLayout(wrapperPanelLayout);
        wrapperPanelLayout.setHorizontalGroup(
                wrapperPanelLayout.createParallelGroup(GroupLayout.Alignment.LEADING)
                        .addComponent(innerPanel, GroupLayout.DEFAULT_SIZE, GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        wrapperPanelLayout.setVerticalGroup(
                wrapperPanelLayout.createParallelGroup(GroupLayout.Alignment.LEADING)
                        .addComponent(innerPanel, GroupLayout.PREFERRED_SIZE, GroupLayout.DEFAULT_SIZE, GroupLayout.PREFERRED_SIZE)
        );
        add(wrapperPanel);

        // ---- innerPanel
        innerPanel.setBackground(Color.MEDIUM_GRAY);
        innerPanel.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
        innerPanel.setLayout(new GridBagLayout());
        wrapperPanel.add(innerPanel);

        // ---- nameLabel
        nameLabel.setFont(new Font("Tahoma", 1, 11));
        nameLabel.setIcon(new ImageIcon(getClass().getResource("/resources/structure_file.png")));
        nameLabel.setText("-");
        nameLabel.setMinimumSize(new Dimension(150, 16));
        nameLabel.setPreferredSize(new Dimension(150, 16));
        GridBagConstraints gridBagConstraints = new GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.fill = GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = GridBagConstraints.NORTHWEST;
        gridBagConstraints.weightx = 1.0;
        innerPanel.add(nameLabel, gridBagConstraints);

        //registerLabel(this::visiblebutton, "", "", new ImageIcon(getClass().getResource("/resources/zoom.png")));
        //registerLabel(this::visiblebutton, "", "", new ImageIcon(getClass().getResource("/resources/visualization.png")));
        // registerLabel(this::visiblebutton, "", "", new ImageIcon(getClass().getResource("/resources/colors.png")));
        //registerLabel(this::visiblebutton, "", "", new ImageIcon(getClass().getResource("/resources/symmetry_on.png")));
        //registerLabel(this::visiblebutton, "", "", new ImageIcon(getClass().getResource("/resources/unlocked.png")));
        registerButton(this::closeButtonActionPerformedMy, "", "Remove", new ImageIcon(getClass().getResource("/resources/close.png")));
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Registers a new button and corresponding action.
     *
     * @param consumer the action that will be performed when a user clicks on the button
     * @param text     the text depicted on the button
     * @param tooltip  the tool tip text for the button
     * @param icon     the icon depicted on the button
     *
     * @return the registered button
     */
    protected JButton registerButton(@NonNull Consumer<ActionEvent> consumer, String text, String tooltip, @NonNull ImageIcon icon) {
        JButton button = new JButton();

        button.setIcon(icon);
        button.setText(text);
        if (tooltip != null && !tooltip.isEmpty()) {
            button.setToolTipText(tooltip);
        }
        button.setMaximumSize(new Dimension(17, 17));
        button.setMinimumSize(new Dimension(17, 17));
        button.setPreferredSize(new Dimension(17, 17));
        button.setVerifyInputWhenFocusTarget(false);
        button.setVerticalAlignment(SwingConstants.TOP);
        button.addActionListener(consumer::accept);

        GridBagConstraints constraints = new GridBagConstraints();
        constraints.anchor = GridBagConstraints.NORTHWEST;
        constraints.insets = new Insets(0, 3, 0, 0);
        constraints.gridx = --lastGlobalGridX;
        constraints.gridy = 0;

        innerPanel.add(button, constraints);
        actions.put(button, consumer);

        return button;
    }

    /**
     * Registers a new label and corresponding action.
     *
     * @param consumer the action that will be performed when a user clicks on the label
     * @param text     the text depicted on the label
     * @param tooltip  the tool tip text for the label
     * @param icon     the icon depicted on the label
     *
     * @return the registered label
     */
    protected JLabel registerLabel(@NonNull Consumer<MouseEvent> consumer, String text, String tooltip, @NonNull ImageIcon icon) {
        JLabel label = new JLabel();

        label.setIcon(icon);
        label.setText(text);
        if (tooltip != null && !tooltip.isEmpty()) {
            label.setToolTipText(tooltip);
        }
        label.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent evt) {
                if (evt.getButton() == MouseEvent.BUTTON1) {
                    consumer.accept(evt);
                }
            }
        });
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.anchor = GridBagConstraints.NORTHWEST;
        constraints.insets = new Insets(0, 3, 0, 0);
        constraints.gridx = --lastGlobalGridX;
        constraints.gridy = 0;
        innerPanel.add(label, constraints);
        actions.put(label, consumer);

        return label;
    }
    //==============================================================================
    // Methods (UI Actions)
    //==============================================================================

    /**
     * Invoked when the user clicks on the wrapper panel.
     * <p>
     * When invoked either the controlled data is selected/deselected or a pop-up menu is shown, depending on the mouse
     * button that was pressed.
     */
    protected void wrapperPanelMousePressedMy(@NonNull MouseEvent evt) {
        // if left mouse button is pressed, the controled data is selected/deselected
        if (evt.getButton() == MouseEvent.BUTTON1) {
            if (!selected) {
                if (evt.isControlDown()) {
                } else if (evt.isShiftDown()) {
                } else {
                }
            } else {
            }
        } else if (evt.getButton() == MouseEvent.BUTTON3) {
            // right mouse button invokes popup menu
            popupMenu.show(this, evt.getX(), evt.getY());
        }
    }

    /**
     * Invoked when a user clicks on the close button.
     *
     * @param evt the event responsible for invoking this method
     */
    public abstract void closeButtonActionPerformedMy(@NonNull ActionEvent evt);

//==============================================================================
// Methods
//==============================================================================
    /**
     * Selects the panel.
     */
    public void select() {
        selected = true;
        innerPanel.setBackground(Color.LIGHT_ORANGE_BACKGROUND);
//        for (JComponent control : controls.keySet()) {
//            if (control instanceof JButton) {
//                control.setBackground(Color.LIGHT_ORANGE_BACKGROUND);
//            }
//        }
        wrapperPanel.setBorder(BorderFactory.createLineBorder(Color.CAVER_ORANGE));
    }

    /**
     * Deselects the panel.
     */
    public void deselect() {
        selected = false;
        innerPanel.setBackground(Color.LIGHT_BLUE_BACKGROUND);
//        for (JComponent control : controls.keySet()) {
//            if (control instanceof JButton) {
//                control.setBackground(Color.LIGHT_BLUE_BACKGROUND);
//            }
//        }
        wrapperPanel.setBorder(BorderFactory.createLineBorder(Color.CAVER_LIGHT_BLUE));
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns a current value of the selected flag.
     *
     * @return {@code true} if the panel is selected; {@code false} otherwise
     */
    public boolean isSelected() {
        return selected;
    }
}
