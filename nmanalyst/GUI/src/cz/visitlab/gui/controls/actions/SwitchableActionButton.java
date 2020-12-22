package cz.visitlab.gui.controls.actions;

import cz.visitlab.core.function.Action;
import cz.visitlab.gui.controls.AbstractControlPanel;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.Icon;
import lombok.NonNull;
import org.openide.util.Exceptions;

/**
 * The extension of a {@link ActionButton} GUI component that allows to switch between ON and OFF states.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class SwitchableActionButton extends ActionButton {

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
    private final GUIStateSettings on;
    /**
     * The settings for the OFF state.
     */
    private final GUIStateSettings off;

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
     * @param panel      the parent control panel
     * @param action     the action that will be invoked when a user clicks on the label using left mouse button
     */
    public SwitchableActionButton(String onText, String onTooltip, Icon onIcon, String offText, String offTooltip, Icon offIcon, @NonNull AbstractControlPanel<?> panel, @NonNull Action action) {
        super(onText, onTooltip, onIcon, panel, action); // we use ON state by default but it will be updated anyway
        on = new GUIStateSettings(onText, onTooltip, onIcon);
        off = new GUIStateSettings(offText, offTooltip, offIcon);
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
            setText(on.text);
            setIcon(on.icon);
            setToolTipText(on.tooltip);
        } else {
            setText(off.text);
            setIcon(off.icon);
            setToolTipText(off.tooltip);
        }
    }

//==============================================================================
// ActionButton
//==============================================================================
    /**
     * Registers a new action for the mouse pressed event using the left mouse button.
     *
     * @param action the action that will be invoked when a user clicks on the label using left mouse button
     */
    protected void registerAction(@NonNull Action action) {
        // Adds a reaction that will switch the visual.
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent evt) {
                updateState(!state);
            }
        });

        // Register the provided action so that the state is already switched when it is invoked.
        super.registerAction(action);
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
