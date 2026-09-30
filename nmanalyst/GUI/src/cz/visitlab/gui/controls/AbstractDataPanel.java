package cz.visitlab.gui.controls;

import cz.visitlab.gui.controls.actions.AdvancedPopupMenu;
import cz.visitlab.gui.controls.actions.SwitchableActionButton;
import cz.visitlab.gui.controls.actions.ActionButton;
import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import cz.visitlab.core.function.Action;
import cz.visitlab.data.IData;
import cz.visitlab.gui.controls.actions.ColorActionButton;
import cz.visitlab.gui.controls.actions.ActionMenu;
import cz.visitlab.gui.utilities.GUIUtils;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.GroupLayout;
import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import lombok.NonNull;

/**
 * An abstract panel representing and controlling a single data instance (e.g., loaded molecule, computed tunnel). The
 * class provides a common functionality necessary for registering additional UI components with custom functionality.
 *
 * @param <T> the type of the data item that can be controlled by this panel
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class AbstractDataPanel<T extends IData> extends JPanel {

//==============================================================================
// Enum
//==============================================================================
    /**
     * Defines available locations for registering a new controls.
     */
    public enum ControlsLocation {
        /**
         * The location in front of all existing controlls before the label.
         */
        LEFT_CONTROLLS_START,
        /**
         * The location after all existing controlls before the label.
         */
        LEFT_CONTROLLS_END,
        /**
         * The location in front of all existing controlls on the right side.
         */
        RIGHT_CONTROLLS_START,
        /**
         * The location ater all existing controlls on the right side.
         */
        RIGHT_CONTROLLS_END
    }

//==============================================================================
// Static Variables
//==============================================================================
    /**
     * The last highlighted panel.
     * <p>
     * TODO: This will have to be moved to the TopComponent if there are multiple windows that used control panels.
     */
    private static AbstractDataPanel<?> lastHighlightedPanel = null;

//==============================================================================
// Variables
//==============================================================================
    /**
     * The data item controlled by this panel.
     */
    protected T controlledDataItem;
    /**
     * The set of all sub panels per object they represent.
     */
    //protected Set<AbstractDataPanel<?>> subPanels = new HashSet<>();
    /**
     * The list of all registered action buttons.
     */
    protected final ArrayList<ActionButton> buttons = new ArrayList<>();
    /**
     * The last 'gridx' value for GridBagConstraints used when registering a UI action for a particular location. The
     * value is gradually decreased (or increased) to ensure that a new UI action element is always added from the
     * correct side to the already added components.
     */
    protected final HashMap<ControlsLocation, Integer> lastUsedGridX = new HashMap<>();
    /**
     * The outer wrapper panel spanning the whole panel which is used show a border.
     */
    protected final JPanel wrapperPanel = new JPanel();
    /**
     * The inner wrapper panel spanning the whole panel with all registered components.
     */
    protected final JPanel innerPanel = new JPanel();
    /**
     * The popup menu.
     */
    protected final AdvancedPopupMenu popupMenu = new AdvancedPopupMenu();
    /**
     * The close button.
     */
    protected final ActionButton closeButton;
    /**
     * The label showing the name of the controlled data item.
     */
    protected final JLabel nameLabel = new JLabel();
    /**
     * The label showing the description of the controlled data item.
     */
    protected final JLabel descriptionLabel = new JLabel();
    /**
     * The default background color.
     */
    protected java.awt.Color defaultBackgroundColor = Color.LIGHT_BLUE_BACKGROUND;
    /**
     * The default border color.
     */
    protected java.awt.Color defaultBorderColor = Color.CAVER_LIGHT_BLUE;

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
    public AbstractDataPanel(@NonNull T item, String icon, int height, boolean showHierarchyBullet) {
        this.controlledDataItem = item;

        // initialize the controlls gridx locations
        // the initial values can be the same since it will be decreased before registering the component
        // TODO use the list to rearange the components;
        lastUsedGridX.put(ControlsLocation.LEFT_CONTROLLS_START, 100);
        lastUsedGridX.put(ControlsLocation.LEFT_CONTROLLS_END, 100);
        lastUsedGridX.put(ControlsLocation.RIGHT_CONTROLLS_START, 1000);
        lastUsedGridX.put(ControlsLocation.RIGHT_CONTROLLS_END, 1000);

        setBackground(Color.white);
        setBorder(BorderFactory.createEmptyBorder(0, 0, 2, 0));
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

        // wrapperPanel
        GroupLayout wrapperPanelLayout = new GroupLayout(wrapperPanel);
        wrapperPanel.setLayout(wrapperPanelLayout);
        wrapperPanel.setBorder(BorderFactory.createLineBorder(defaultBorderColor));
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
        innerPanel.setBackground(defaultBackgroundColor);
        innerPanel.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
        innerPanel.setLayout(new GridBagLayout());
        wrapperPanel.add(innerPanel);

        // nameLabel
        nameLabel.setFont(GUIUtils.DEFAULT_FONT.deriveFont(1));
        if (icon != null && !icon.isEmpty()) {
            nameLabel.setIcon(GUIUtils.getIcon(icon));
        }
        nameLabel.setText("-");
        nameLabel.setPreferredSize(new Dimension(120, 17));
        GridBagConstraints nameLabelConstraints = new GridBagConstraints();
        nameLabelConstraints.gridx
                = lastUsedGridX.get(ControlsLocation.LEFT_CONTROLLS_END)
                + lastUsedGridX.get(ControlsLocation.RIGHT_CONTROLLS_START)
                / 2; // safe margin in between
        nameLabelConstraints.gridy = 0;
        nameLabelConstraints.anchor = GridBagConstraints.CENTER;
        nameLabelConstraints.insets = new Insets(0, 3, 0, 15);
        //nameLabelConstraints.fill = GridBagConstraints.HORIZONTAL;
        //nameLabelConstraints.weightx = 1.0;
        innerPanel.add(nameLabel, nameLabelConstraints);

        // descriptionLabel
        descriptionLabel.setText("");
        descriptionLabel.setPreferredSize(new Dimension(80, 17));
        descriptionLabel.setFont(GUIUtils.DEFAULT_FONT.deriveFont(0, 9.f));
        descriptionLabel.setVerticalTextPosition(SwingConstants.BOTTOM);
        GridBagConstraints descriptionLabelConstraints = new GridBagConstraints();
        descriptionLabelConstraints.gridx = nameLabelConstraints.gridx + 1;
        descriptionLabelConstraints.gridy = 0;
        descriptionLabelConstraints.anchor = GridBagConstraints.CENTER;
        descriptionLabelConstraints.fill = GridBagConstraints.HORIZONTAL;
        descriptionLabelConstraints.weightx = 1.0;
        innerPanel.add(descriptionLabel, descriptionLabelConstraints);

        // closeButton
        closeButton = registerActionButton("", "Remove", GUIUtils.getIcon("/resources/close.png"), ControlsLocation.RIGHT_CONTROLLS_END, this::onPanelClosed);
        applyButtonVisuals(new Dimension(15, 15), closeButton);

        // Updates the labels.
        refreshTitleAndToolTip();
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Registers a new sub panel and adds to to the parent top component.
     *
     * @param panel the sub panel to register
     */
//    public void addSubPanel(AbstractDataPanel<?> panel) {
//        //subPanels.put(panel.getControlledDataItem(), panel); // this will not work for residues as their IDs can change
//        subPanels.add(panel);
//        add(panel);
//        revalidate();
//        repaint();
//    }

    /**
     * Removes a specified sub panel.
     *
     * @param panel the panel to remove
     */
//    public void removeSubPanel(AbstractDataPanel<?> panel) {
//        subPanels.remove(panel);
//        remove(panel);
//        revalidate();
//        repaint();
//    }

    /**
     * Appends a specified component to the list of controls on the right side of this panel. The component is attached
     * from a specified side.
     *
     * @param component the component to be added
     * @param location  the location where the component will be added
     *
     * @throws UnsupportedOperationException if the specified {@code location} is not yet supported
     */
    protected void addControls(@NonNull ActionButton component, ControlsLocation location) {
        buttons.add(component);

        // update last used location
        int gridx = lastUsedGridX.get(location);
        Insets insets = new Insets(0, 1, 0, 1);
        switch (location) {
            case LEFT_CONTROLLS_END:
            case RIGHT_CONTROLLS_END:
                ++gridx;
                break;
            case LEFT_CONTROLLS_START:
            case RIGHT_CONTROLLS_START:
                --gridx;
                break;
            default:
                throw new UnsupportedOperationException("The location '" + location + "' is not yet supported.");
        }
        lastUsedGridX.put(location, gridx);

        GridBagConstraints constraints = new GridBagConstraints();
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
    protected ActionButton registerActionButton(String text, String tooltip, Icon icon, @NonNull ControlsLocation location, @NonNull Action action) {
        ActionButton button = new ActionButton(text, tooltip, icon, this, action);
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
    protected ActionMenu registerActionMenu(String text, String tooltip, Icon icon, @NonNull ControlsLocation location) {
        ActionMenu button = new ActionMenu(text, tooltip, icon, this);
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
    protected SwitchableActionButton registerSwitchableActionButton(String onText, String onTooltip, Icon onIcon, String offText, String offTooltip, Icon offIcon, @NonNull ControlsLocation location, @NonNull Action action) {
        SwitchableActionButton button = new SwitchableActionButton(onText, onTooltip, onIcon, offText, offTooltip, offIcon, this, action);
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
    protected ColorActionButton registerColorActionButton(String text, String tooltip, @NonNull ControlsLocation location, @NonNull ColorController controller, @NonNull Supplier<Color> supplier, @NonNull Consumer<Color> consumer) {
        ColorActionButton button = new ColorActionButton(text, tooltip, this, controller, supplier, consumer);
        addControls(button, location);
        return button;
    }

    /**
     * Unregisters the color action buttons of this panel from the color controllers they listen to. A panel that is
     * being discarded has to call this, because the controllers never release their listeners by themselves.
     */
    protected void disposeColorActionButtons() {
        for (ActionButton button : buttons) {
            if (button instanceof ColorActionButton) {
                ((ColorActionButton) button).dispose();
            }
        }
    }

    /**
     * Updates a specified button action such that it looks like a real button.
     *
     * @param size   the size of the button
     * @param button the button on which the settings should be applied
     */
    protected void applyButtonVisuals(Dimension size, ActionButton button) {
        button.setPreferredSize(size);
        button.setMaximumSize(size);
        button.setMinimumSize(size);
        button.setOpaque(true);
        button.setBackground(Color.LIGHT_GRAY);
        button.setBorder(BorderFactory.createLineBorder(Color.DARK_GRAY));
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
     * Activates (or deactivates) the border highlight.
     *
     * @param highlight if {@code true} the highlight will be activated; deactivated otherwise
     */
    public void setBorderHighlight(boolean highlight) {
        if (lastHighlightedPanel != null && lastHighlightedPanel != this) {
            lastHighlightedPanel.setBorderHighlight(false);
        }

        if (highlight) {
            wrapperPanel.setBorder(BorderFactory.createLineBorder(Color.DARK_GRAY));
            lastHighlightedPanel = this;
        } else {
            wrapperPanel.setBorder(BorderFactory.createLineBorder(defaultBorderColor));
        }
    }

    /**
     * Invoked when a user clicks on the {@link #wrapperPanel}.
     * <p>
     * When invoked a popup menu is shown, assuming the right mouse button was pressed.
     *
     * @param evt the event responsible for invoking this method
     */
    protected void wrapperPanelMousePressedMy(@NonNull MouseEvent evt) {
        if (evt.getButton() == MouseEvent.BUTTON3) {
            setBorderHighlight(true);
            popupMenu.show(this, evt.getX(), evt.getY());
        }
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns the controlled data item corresponding to this panel.
     *
     * @return the controlled data item corresponding to this panel
     */
    public T getControlledDataItem() {
        return controlledDataItem;
    }

    /**
     * Sets a new default background color.
     *
     * @param color the color to be set
     */
    public void setDefaultBackgroundColor(java.awt.Color color) {
        defaultBackgroundColor = color;
        wrapperPanel.setBackground(color);
        repaint();
    }

    /**
     * Sets a new default border color.
     *
     * @param color the color to be set
     */
    public void setDefaultBorderColor(java.awt.Color color) {
        defaultBorderColor = color;
        wrapperPanel.setBorder(BorderFactory.createLineBorder(color));
        repaint();
    }

    /**
     * Returns an unmodifiable list of action buttons registered with this panel.
     *
     * @return the action buttons registered with this panel
     */
    public List<ActionButton> getActionButtons() {
        return Collections.unmodifiableList(buttons);
    }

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
