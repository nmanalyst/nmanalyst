package cz.visitlab.gui.controls;

import cz.visitlab.gui.controls.actions.AdvancedPopupMenu;
import cz.visitlab.gui.controls.actions.SwitchableButtonAction;
import cz.visitlab.gui.controls.actions.ButtonAction;
import com.caversoft.color.Color;
import cz.visitlab.core.assertion.Assert;
import cz.visitlab.gui.controls.actions.MenuAction;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Map;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.GroupLayout;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import lombok.NonNull;

/**
 * An abstract panel representing and controlling a single data instance (e.g., loaded molecule, computed tunnel, etc.).
 * The class provides a common functionality necessary for registering additional components with custom functionality.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class AbstractControlPanel extends JPanel {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The last 'gridx' value for the GridBagConstraints used when registering a UI action element. The value starts at
     * a hight number and it is gradually decreased to ensure that a new UI action element is always added from left
     * side to the already added components.
     */
    protected int lastUsedGridX = 999;
    /**
     * The outer wrapper panel spanning the whole data panel which is used show a border.
     */
    protected JPanel wrapperPanel = new JPanel();
    /**
     * The inner wrapper panel spanning the whole data panel with all registered components.
     */
    protected JPanel innerPanel = new JPanel();
    /**
     * The popup menu.
     */
    protected AdvancedPopupMenu popupMenu = new AdvancedPopupMenu();
    /**
     * The label showing the name of the data.
     */
    protected JLabel nameLabel = new JLabel();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AbstractDataPanel}.
     */
    public AbstractControlPanel() {
        setBackground(Color.white);
        setBorder(BorderFactory.createEmptyBorder(0, 0, 2, 0));
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

        // ---- wrapperPanel
        GroupLayout wrapperPanelLayout = new GroupLayout(wrapperPanel);
        wrapperPanel.setLayout(wrapperPanelLayout);
        wrapperPanel.setBorder(BorderFactory.createLineBorder(Color.CAVER_LIGHT_BLUE));
        wrapperPanel.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent evt) {
                wrapperPanelMousePressedMy(evt);
            }
        });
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
        innerPanel.setBackground(Color.LIGHT_BLUE_BACKGROUND);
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

        registerButtonAction(this::onPanelClosed, "", "Remove", new ImageIcon(getClass().getResource("/resources/close.png")));

    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Appends a specified component to the list of controls on the right side of this panel. The component is attached
     * from the left side (i.e., to the beginning).
     *
     * @param component the component to be added
     *
     * @return the registered label
     */
    protected void addControls(@NonNull JComponent component) {
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.anchor = GridBagConstraints.NORTHWEST;
        constraints.insets = new Insets(0, 3, 0, 0);
        constraints.gridx = --lastUsedGridX;
        constraints.gridy = 0;

        innerPanel.add(component, constraints);
    }

    /**
     * Registers a new button and a corresponding action and appends it to the list of controls on the right side of
     * this panel.
     *
     * @param action  the action that will be invoked when a user clicks on the label using left mouse button
     * @param text    the text to be displayed by the button (can be {@code null})
     * @param tooltip the string to display as tool tip text (can be {@code null})
     * @param icon    the icon to be displayed by the button (can be {@code null})
     *
     * @return the registered button
     */
    protected ButtonAction registerButtonAction(@NonNull Runnable action, String text, String tooltip, ImageIcon icon) {
        ButtonAction button = new ButtonAction(action, text, tooltip, icon);
        addControls(button);
        return button;
    }

    /**
     * Registers a new button what will show a popup menu and appends it to the list of controls on the right side of
     * this panel.
     *
     * @param text    the text to be displayed by the button (can be {@code null})
     * @param tooltip the string to display as tool tip text (can be {@code null})
     * @param icon    the icon to be displayed by the button (can be {@code null})
     *
     * @return the registered menu
     */
    protected MenuAction registerMenuAction(String text, String tooltip, ImageIcon icon) {
        MenuAction button = new MenuAction(text, tooltip, icon);
        addControls(button);
        return button;
    }

    /**
     * Registers a new switchable button and a corresponding action and appends it to the list of controls on the right
     * side of this panel.
     *
     * @param action     the action that will be invoked when a user clicks on the label using left mouse button
     * @param onText     the text to be displayed by the button when it is in ON state (can be {@code null})
     * @param onTooltip  the string to display as tool tip text when it is in ON state (can be {@code null})
     * @param onIcon     the icon to be displayed by the button when it is in ON state (can be {@code null})
     * @param offText    the text to be displayed by the button when it is in OFF state (can be {@code null})
     * @param offTooltip the string to display as tool tip text when it is in OFF state (can be {@code null})
     * @param offIcon    the icon to be displayed by the button when it is in OFF state (can be {@code null})
     *
     * @return the registered switchable button
     */
    protected SwitchableButtonAction registerSwitchAction(@NonNull Runnable action, String onText, String onTooltip, Icon onIcon, String offText, String offTooltip, Icon offIcon) {
        SwitchableButtonAction button = new SwitchableButtonAction(action, onText, onTooltip, onIcon, offText, offTooltip, offIcon);
        addControls(button);
        return button;
    }

    /**
     * A helper method that returns an icon for specified resource path.
     */
    protected ImageIcon getIcon(@NonNull String path) {
        Assert.nonEmpty(path, "path");
        return new ImageIcon(getClass().getResource(path));
    }

    /**
     * Refreshes the panel title and tool tip.
     *
     * @see #getTitle()
     * @see #getToolTip()
     */
    public void refreshTitleAndToolTip() {
        nameLabel.setText(getTitle());
        nameLabel.repaint();
        wrapperPanel.setToolTipText(getToolTip());
    }

    /**
     * Invoked when a user clicks on the {@link #wrapperPanel}.
     * <p>
     * When invoked a popup menu is shown, assuming the right mouse button was pressed.
     */
    protected void wrapperPanelMousePressedMy(@NonNull MouseEvent evt) {
        if (evt.getButton() == MouseEvent.BUTTON3) {
            popupMenu.show(this, evt.getX(), evt.getY());
        }
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns the instance of the popup menu.
     *
     * @return the popup menu
     */
//    protected AdvancedPopupMenu getPopupMenu() {
//        return popupMenu;
//    }

//==============================================================================
// Abstract Methods
//==============================================================================
    /**
     * Invoked when a user clicks on the close button.
     */
    protected abstract void onPanelClosed();

    /**
     * Returns the title for this panel. The implementation is left to a child class so the title can be properly
     * generated based on the data.
     *
     * @return the panel title
     */
    protected abstract String getTitle();

    /**
     * Returns the tool tip text for this panel. The implementation is left to a child class so the tool tip can be
     * properly generated based on the data.
     *
     * @return the panel tool tip
     */
    protected abstract String getToolTip();
}
