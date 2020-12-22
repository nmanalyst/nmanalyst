package cz.visitlab.gui.controls.actions;

import cz.visitlab.gui.controls.AbstractControlPanel;
import javax.swing.Icon;
import lombok.NonNull;

/**
 * An extension of a {@link ActionButton} GUI component that allows to display a popup menu when a user clicks on it.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ActionMenu extends ActionButton {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The popup menu that will be shown when user clicks on this UI component.
     */
    private AdvancedPopupMenu menu = new AdvancedPopupMenu();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ActionMenu}.
     *
     * @param text    the text to be displayed by the button (can be {@code null})
     * @param tooltip the string to display as tool tip text (can be {@code null})
     * @param icon    the icon to be displayed by the button (can be {@code null})
     * @param panel   the parent control panel
     */
    public ActionMenu(String text, String tooltip, Icon icon, @NonNull AbstractControlPanel<?> panel) {
        super(text, tooltip, icon, panel);
        registerAction(() -> {
            menu.show(this, event.getX(), event.getY());
        });
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns the instance of the popup menu corresponding to this action.
     *
     * @return the popup menu corresponding to this action
     */
    public AdvancedPopupMenu getPopupMenu() {
        return menu;
    }
}
