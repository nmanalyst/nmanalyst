package cz.visitlab.gui.controls.actions;

import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.Icon;
import javax.swing.JLabel;
import lombok.NonNull;

/**
 * An UI component that is based on {@code JLabel} and allows to specify a {@link Runnable} action that will be invoked
 * when a users clicks on this component using the left mouse button.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ButtonAction extends JLabel {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The default empty action.
     */
    public static Runnable EMPTY_ACTION = () -> {
    };
    /**
     * The information about the last mouse action that occurred in this component. Note that the event is discarded
     * after the linked action is performed and thus can be {@code null}.
     */
    protected MouseEvent event = null;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ButtonAction} without any specific action. This constructor is primarily designed for
     * child classes where we cannot directly create the action (a.k.a., we cannot reference this before calling super).
     * The action is then specified using {@link #registerAction(Runnable)}.
     *
     * @param text    the text to be displayed by the button (can be {@code null})
     * @param tooltip the string to display as tool tip text (can be {@code null})
     * @param icon    the icon to be displayed by the button (can be {@code null})
     */
    public ButtonAction(String text, String tooltip, Icon icon) {
        this(text, tooltip, icon, EMPTY_ACTION);
    }

    /**
     * Constructs a new {@link ButtonAction} that will be linked with a specified action.
     *
     * @param text    the text to be displayed by the button (can be {@code null})
     * @param tooltip the string to display as tool tip text (can be {@code null})
     * @param icon    the icon to be displayed by the button (can be {@code null})
     * @param action  the action that will be invoked when a user clicks on the label using left mouse button
     */
    public ButtonAction(String text, String tooltip, Icon icon, @NonNull Runnable action) {
        setFont(new Font("Tahoma", 1, 11));
        setText(text);
        setIcon(icon);
        setToolTipText(text == null || text.isEmpty() ? null : text);

        registerAction(action);
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Registers a new action for the mouse pressed event using the left mouse button.
     *
     * @param action the action that will be invoked when a user clicks on the label using left mouse button
     */
    protected void registerAction(@NonNull Runnable action) {
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent evt) {
                event = evt;
                if (evt.getButton() == MouseEvent.BUTTON1) {
                    action.run();
                }
                event = null;
            }
        });
    }

}
