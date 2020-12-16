package cz.visitlab.gui.controls;

import cz.visitlab.gui.controls.actions.SwitchableButtonAction;
import javax.swing.ImageIcon;

/**
 * An extension of {@link ActivatableControlPanel} panel providing the common functionality allowing to change the
 * visibility of the controlled data.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class VisibilityControlPanel extends ActivatableControlPanel {

//==============================================================================
// Variables (UI)
//==============================================================================
    /**
     * The label controlling the visibility of the data.
     */
    protected final SwitchableButtonAction visibleSwitch;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link VisibilityControlPanel} with specified settings.
     *
     * @param active the flag determining if this panel is active
     * @param height the requested height of the panel
     */
    public VisibilityControlPanel(boolean active, int height) {
        super(active, height);

        ImageIcon visibleIcon = new ImageIcon(this.getClass().getResource("/resources/visible.png"));
        ImageIcon invisibleIcon = new ImageIcon(this.getClass().getResource("/resources/invisible.png"));
        visibleSwitch = registerSwitchAction(this::visibleSwitchMousePressed, "", "Hide", visibleIcon, "", "Show", invisibleIcon);
    }

//==============================================================================
// Methods (UI Actions)
//==============================================================================
    /**
     * Invoked when a user clicks on the {@link #visibleSwitch} using the left mouse button.
     */
    protected abstract void visibleSwitchMousePressed();

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns the instance of the visible switch.
     *
     * @return the visible switch instance
     */
    public SwitchableButtonAction getVisibleSwitch() {
        return visibleSwitch;
    }

}
