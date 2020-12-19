package cz.visitlab.gui.controls.actions;

import javax.swing.Icon;
import lombok.NonNull;

/**
 * The extension of a {@link ButtonAction} UI component that allows to switch between ON and OFF states.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class SwitchableButtonAction extends ButtonAction {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The current switch state.
     */
    private boolean state = true;
    /**
     * The settings for the ON state.
     */
    private final UIStateSettings on;
    /**
     * The settings for the OFF state.
     */
    private final UIStateSettings off;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link SwitchableButtonAction} for specified values.
     *
     * @param onText     the text to be displayed by the button when it is in ON state (can be {@code null})
     * @param onTooltip  the string to display as tool tip text when it is in ON state (can be {@code null})
     * @param onIcon     the icon to be displayed by the button when it is in ON state (can be {@code null})
     * @param offText    the text to be displayed by the button when it is in OFF state (can be {@code null})
     * @param offTooltip the string to display as tool tip text when it is in OFF state (can be {@code null})
     * @param offIcon    the icon to be displayed by the button when it is in OFF state (can be {@code null})
     * @param action     the action that will be invoked when a user clicks on the label using left mouse button
     */
    public SwitchableButtonAction(String onText, String onTooltip, Icon onIcon, String offText, String offTooltip, Icon offIcon, @NonNull Runnable action) {
        super(onText, onTooltip, onIcon, action); // we use ON state as default
        on = new UIStateSettings(onText, onTooltip, onIcon);
        off = new UIStateSettings(offText, offTooltip, offIcon);
        updateState(state);
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Updates the a UI based on a specified value.
     *
     * @param state the new value for the state flag ({@code true} for on, {@code false} for off)
     */
    public void updateState(boolean state) {
        this.state = state;
        if (state) {
            setIcon(on.icon);
            setToolTipText(on.tooltip);
        } else {
            setIcon(off.icon);
            setToolTipText(off.tooltip);
        }
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns a current state of the switch.
     *
     * @return the current state of the switch
     */
    public boolean getState() {
        return state;
    }

}
