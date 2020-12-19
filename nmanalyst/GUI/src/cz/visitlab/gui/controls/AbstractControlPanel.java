package cz.visitlab.gui.controls;

import cz.visitlab.gui.controls.actions.AdvancedPopupMenu;
import cz.visitlab.gui.controls.actions.SwitchableButtonAction;
import cz.visitlab.gui.controls.actions.ButtonAction;
import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import cz.visitlab.core.assertion.Assert;
import static cz.visitlab.gui.controls.actions.ButtonAction.EMPTY_ACTION;
import cz.visitlab.gui.controls.actions.ColorAction;
import cz.visitlab.gui.controls.actions.MenuAction;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.HashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.GroupLayout;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import lombok.NonNull;

/**
 * An abstract panel representing and controlling a single data instance (e.g., loaded molecule, computed tunnel). The
 * class provides a common functionality necessary for registering additional UI components with custom functionality.
 *
 * @param <T> the type of the data item that can be controlled by this panel
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class AbstractControlPanel<T> extends JPanel {

//==============================================================================
// Enum
//==============================================================================
    /**
     * Defines available locations for registering a new controls.
     */
    public enum ControlsLocation {
        LEFT, RIGHT
    }

//==============================================================================
// Variables
//==============================================================================
    /**
     * The data item controlled by this panel.
     */
    protected T item;
    /**
     * The last 'gridx' value for the GridBagConstraints used when registering a UI action element for a particular
     * location. The value is gradually decreased (or increased) to ensure that a new UI action element is always added
     * from the correct side to the already added components.
     */
    HashMap<ControlsLocation, Integer> lastUsedGridX = new HashMap<>();
    /**
     * The outer wrapper panel spanning the whole data panel which is used show a border.
     */
    protected final JPanel wrapperPanel = new JPanel();
    /**
     * The inner wrapper panel spanning the whole data panel with all registered components.
     */
    protected final JPanel innerPanel = new JPanel();
    /**
     * The popup menu.
     */
    protected final AdvancedPopupMenu popupMenu = new AdvancedPopupMenu();
    /**
     * The close button.
     */
    protected final ButtonAction closeButton;
    /**
     * The label showing the name of the data.
     */
    protected final JLabel nameLabel = new JLabel();

    //==============================================================================
    // Constructors
    //==============================================================================
    /**
     * Constructs a new {@link AbstractDataPanel}.
     *
     * @param item                the data item controlled by this panel
     * @param icon                the resource for the icon in front of the name label (can be {@code null})
     * @param height              the requested height of the panel
     * @param showHierarchyBullet the flag determining if an optional label at the beginning of the panel depicting the
     *                            hierarchy bullet will be added
     */
    public AbstractControlPanel(@NonNull T item, String icon, int height, boolean showHierarchyBullet) {
        this.item = item;

        // initialize the controlls gridx locations
        lastUsedGridX.put(ControlsLocation.LEFT, -1);
        lastUsedGridX.put(ControlsLocation.RIGHT, 1000);

        setBackground(Color.white);
        setBorder(BorderFactory.createEmptyBorder(0, 0, 2, 0));
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

        // wrapperPanel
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
                        .addComponent(innerPanel, GroupLayout.PREFERRED_SIZE, height, GroupLayout.PREFERRED_SIZE)
        );
        add(wrapperPanel);

        // innerPanel
        innerPanel.setBackground(Color.LIGHT_BLUE_BACKGROUND);
        innerPanel.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
        innerPanel.setLayout(new GridBagLayout());
        wrapperPanel.add(innerPanel);

        // treeLabel
        //if (showHierarchyBullet) {
        ButtonAction bullet = registerButtonAction("", "", getIcon("/resources/tree.png"), ControlsLocation.LEFT, EMPTY_ACTION);

        // nameLabel
        nameLabel.setFont(new Font("Tahoma", 1, 11));
        if (icon != null && !icon.isEmpty()) {
            nameLabel.setIcon(getIcon(icon));
        }
        nameLabel.setText("-");
        nameLabel.setMinimumSize(new Dimension(150, 17));
        nameLabel.setPreferredSize(new Dimension(150, 17));
        GridBagConstraints nameLabeConstraints = new GridBagConstraints();
        nameLabeConstraints.gridx = 500; // safe margin in between left (>0) and right (<1000) controls
        nameLabeConstraints.gridy = 0;
        nameLabeConstraints.fill = GridBagConstraints.HORIZONTAL;
        nameLabeConstraints.anchor = GridBagConstraints.NORTHWEST;
        nameLabeConstraints.weightx = 1.0;
        innerPanel.add(nameLabel, nameLabeConstraints);

        // GridBagConstraints nameLabeConstraints = new GridBagConstraints();
        //  nameLabeConstraints.fill = GridBagConstraints.HORIZONTAL;
        //  nameLabeConstraints.weightx = 1.0;
        // closeButton
        closeButton = registerButtonAction("", "Remove", getIcon("/resources/close.png"), ControlsLocation.RIGHT, this::onPanelClosed);
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Appends a specified component to the list of controls on the right side of this panel. The component is attached
     * from a specified side.
     *
     * @param component the component to be added
     * @param location  the location where the component will be added
     *
     * @return the registered label
     *
     * @throws UnsupportedOperationException if the specified {@code location} is not yet supported
     */
    protected void addControls(@NonNull JComponent component, ControlsLocation location) {
        GridBagConstraints constraints = new GridBagConstraints();

        // update last used location
        int gridx = lastUsedGridX.get(location);
        Insets insets = null;
        switch (location) {
            case LEFT:
                ++gridx;
                insets = new Insets(0, 0, 0, 3);
                break;
            case RIGHT:
                --gridx;
                insets = new Insets(0, 3, 0, 0);
                break;
            default:
                throw new UnsupportedOperationException("The location '" + location + "' is not yet supported.");
        }
        lastUsedGridX.put(location, gridx);

        constraints.anchor = GridBagConstraints.CENTER;
        constraints.insets = insets;
        constraints.gridx = gridx;
        constraints.gridy = 0;

        innerPanel.add(component, constraints);
    }

    /**
     * Registers a new button with a corresponding action and appends it to the list of controls on the right side of
     * this panel.
     *
     * @param text     the text to be displayed by the button (can be {@code null})
     * @param tooltip  the string to display as tool tip text (can be {@code null})
     * @param icon     the icon to be displayed by the button (can be {@code null})
     * @param location the location where the component will be added
     * @param action   the action that will be invoked when a user clicks on the label using left mouse button
     *
     * @return the registered button
     */
    protected ButtonAction registerButtonAction(String text, String tooltip, ImageIcon icon, @NonNull ControlsLocation location, @NonNull Runnable action) {
        ButtonAction button = new ButtonAction(text, tooltip, icon, action);
        addControls(button, location);
        return button;
    }

    /**
     * Registers a new button what will show a popup menu and appends it to the list of controls on the right side of
     * this panel.
     *
     * @param location the location where the component will be added
     * @param text     the text to be displayed by the button (can be {@code null})
     * @param tooltip  the string to display as tool tip text (can be {@code null})
     * @param icon     the icon to be displayed by the button (can be {@code null})
     *
     * @return the registered menu
     */
    protected MenuAction registerMenuAction(String text, String tooltip, ImageIcon icon, @NonNull ControlsLocation location) {
        MenuAction button = new MenuAction(text, tooltip, icon);
        addControls(button, location);
        return button;
    }

    /**
     * Registers a new switchable button with a corresponding action and appends it to the list of controls on the right
     * side of this panel.
     *
     * @param onText     the text to be displayed by the button when it is in ON state (can be {@code null})
     * @param onTooltip  the string to display as tool tip text when it is in ON state (can be {@code null})
     * @param onIcon     the icon to be displayed by the button when it is in ON state (can be {@code null})
     * @param offText    the text to be displayed by the button when it is in OFF state (can be {@code null})
     * @param offTooltip the string to display as tool tip text when it is in OFF state (can be {@code null})
     * @param offIcon    the icon to be displayed by the button when it is in OFF state (can be {@code null})
     * @param location   the location where the component will be added
     * @param action     the action that will be invoked when a user clicks on the label using left mouse button
     *
     * @return the registered switchable button
     */
    protected SwitchableButtonAction registerSwitchAction(String onText, String onTooltip, Icon onIcon, String offText, String offTooltip, Icon offIcon, @NonNull ControlsLocation location, @NonNull Runnable action) {
        SwitchableButtonAction button = new SwitchableButtonAction(onText, onTooltip, onIcon, offText, offTooltip, offIcon, action);
        addControls(button, location);
        return button;
    }

    /**
     * Registers a new switchable button with a corresponding action and appends it to the list of controls on the right
     * side of this panel.
     *
     * @param text       the text for the popup color chooser
     * @param tooltip    the string to display as tool tip text (can be {@code null})
     * @param location   the location where the component will be added
     * @param controller the controller that the color action will listen to for color updates
     * @param supplier   the color supplier that can be used to customize how the color is computed
     * @param consumer   the color consumer that can be used to customize how the selected color is applied
     *
     * @return the registered switchable button
     */
    protected ColorAction registerColorAction(String text, String tooltip, @NonNull ControlsLocation location, @NonNull ColorController controller, @NonNull Supplier<Color> supplier, @NonNull Consumer<Color> consumer) {
        ColorAction button = new ColorAction(text, tooltip, controller, supplier, consumer);
        addControls(button, location);
        return button;
    }

    /**
     * A helper method that returns an icon for specified resource path.
     *
     * @param resource the resource path
     */
    protected ImageIcon getIcon(@NonNull String resource) {
        Assert.nonEmpty(resource, "path");
        return new ImageIcon(getClass().getResource(resource));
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
