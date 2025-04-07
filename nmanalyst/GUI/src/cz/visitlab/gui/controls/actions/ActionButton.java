package cz.visitlab.gui.controls.actions;

import cz.visitlab.core.function.Action;
import cz.visitlab.gui.controls.AbstractDataPanel;
import cz.visitlab.gui.utilities.GUIUtils;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.SwingConstants;
import lombok.NonNull;
import org.openide.util.Exceptions;

/**
 * A GUI component that is based on {@code JLabel} and allows to specify an {@link Action} that will be invoked when a
 * users clicks on this component using the left mouse button.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ActionButton extends JLabel {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The information about the last mouse action that occurred in this component. Note that the event is discarded
     * after the linked action is performed and thus can be {@code null}.
     */
    protected MouseEvent event = null;
    /**
     * The parent panel.
     */
    protected final AbstractDataPanel panel;
    /**
     * Timestamp of the last action execution to prevent rapid clicks
     */
    private long lastActionTime = 0;
    /**
     * Minimum time between action executions (milliseconds)
     */
    private static final long MIN_ACTION_INTERVAL = 300;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ActionButton} without any specific action. This constructor is primarily designed for
     * child classes where we cannot directly create the action (a.k.a., we cannot reference 'this' before calling
     * 'super'). The action is then specified using {@link #registerAction(Action)}.
     *
     * @param text    the text to be displayed by the button (can be {@code null})
     * @param tooltip the string to display as tool tip text (can be {@code null})
     * @param icon    the icon to be displayed by the button (can be {@code null})
     * @param panel   the parent control panel
     */
    public ActionButton(String text, String tooltip, Icon icon, @NonNull AbstractDataPanel<?> panel) {
        this(text, tooltip, icon, panel, Action.EMPTY_ACTION);
    }

    /**
     * Constructs a new {@link ActionButton} that will be linked with a specified action.
     *
     * @param text    the text to be displayed by the button (can be {@code null})
     * @param tooltip the string to display as tool tip text (can be {@code null})
     * @param icon    the icon to be displayed by the button (can be {@code null})
     * @param panel   the parent control panel
     * @param action  the action that will be invoked when a user clicks on the label using left mouse button (can be
     *                {@code null})
     */
    public ActionButton(String text, String tooltip, Icon icon, @NonNull AbstractDataPanel<?> panel, @NonNull Action action) {
        this.panel = panel;

        setFont(GUIUtils.DEFAULT_FONT);
        setText(text);
        setIcon(icon);
        setToolTipText(text == null || text.isEmpty() ? null : text);
        setHorizontalAlignment(SwingConstants.CENTER);
        setVerticalAlignment(SwingConstants.CENTER);
        if (action != Action.EMPTY_ACTION) {
            registerAction(action);
        }
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Registers a new action for the mouse pressed event using the left mouse button.
     *
     * @param action the action that will be invoked when a user clicks on the label using left mouse button
     */
    protected void registerAction(@NonNull Action action) {
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent evt) {
                event = evt;
                panel.setBorderHighlight(true);
                
                // Only execute if enabled and not too soon after last action
                long currentTime = System.currentTimeMillis();
                if (evt.getButton() == MouseEvent.BUTTON1 && 
                    isEnabled() && 
                    (currentTime - lastActionTime > MIN_ACTION_INTERVAL)) {
                    
                    lastActionTime = currentTime;
                    try {
                        action.run();
                    } catch (Exception ex) {
                        Exceptions.printStackTrace(ex);
                    }
                }
                event = null;
            }
        });
    }
}