package cz.visitlab.gui.controls;

import cz.visitlab.gui.controls.actions.SwitchableButtonAction;
import javax.swing.Icon;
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
     * @param active              the flag determining if this panel is active
     * @param icon                the resource for the icon in front of the name label (can be {@code null})
     * @param height              the requested height of the panel
     * @param showHierarchyBullet the flag determining if an optional label at the beginning of the panel depicting the
     *                            hierarchy bullet will be added
     */
    public VisibilityControlPanel(boolean active, String icon, int height, boolean showHierarchyBullet) {
        super(active, icon, height, showHierarchyBullet);

        ImageIcon visibleIcon = new ImageIcon(this.getClass().getResource("/resources/visible.png"));
        ImageIcon invisibleIcon = new ImageIcon(this.getClass().getResource("/resources/invisible.png"));
        visibleSwitch = registerSwitchAction("", "Hide", visibleIcon, "", "Show", invisibleIcon, ControlsLocation.RIGHT, this::visibleSwitchMousePressed);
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
