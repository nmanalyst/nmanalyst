package cz.visitlab.gui.controls.actions;

import javax.swing.Icon;

/**
 * The class that represents a settings (for various states) for a button, label, or any other UI component. Each state
 * can be represented by an icon, text, and tool tip text.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class UIStateSettings {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The text that should be used on a component for this state.
     */
    public final String text;
    /**
     * The tool tip text that should be used on a component for this state.
     */
    public final String tooltip;
    /**
     * The icon that should be used on a component for this state.
     */
    public final Icon icon;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ControlUISate}
     *
     * @param text    the text that should be used on a component for this state
     * @param tooltip the tool tip text that should be used on a component for this state
     * @param icon    the icon that should be used on a component for this state
     */
    public UIStateSettings(String text, String tooltip, Icon icon) {
        this.text = text;
        this.tooltip = tooltip;
        this.icon = icon;
    }
}
