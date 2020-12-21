package cz.visitlab.gui.controls;

import cz.visitlab.core.controller.AbstractDataController;
import cz.visitlab.gui.controls.actions.SwitchableActionButton;
import javax.swing.ImageIcon;
import lombok.NonNull;

/**
 * An extension of {@link ActivatableControlPanel} panel providing the common functionality allowing to change the
 * visibility of the controlled data.
 *
 * @param <T> the type of the data item that can be controlled by this panel
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class VisibilityControlPanel<T> extends ActivatableControlPanel<T> {

//==============================================================================
// Variables (UI)
//==============================================================================
    /**
     * The label controlling the visibility of the data.
     */
    protected final SwitchableActionButton visibleSwitch;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link VisibilityControlPanel} with specified settings.
     *
     * @param item                the data item controlled by this panel
     * @param controller          the controller that will be used to control the data activity
     * @param icon                the resource for the icon in front of the name label (can be {@code null})
     * @param height              the requested height of the panel
     * @param showHierarchyBullet the flag determining if an optional label at the beginning of the panel depicting the
     *                            hierarchy bullet will be added
     */
    public VisibilityControlPanel(@NonNull T item,@NonNull AbstractDataController<T> controller, String icon, int height, boolean showHierarchyBullet) {
        super(item, controller, icon, height, showHierarchyBullet);

        ImageIcon visibleIcon = new ImageIcon(this.getClass().getResource("/resources/visible.png"));
        ImageIcon invisibleIcon = new ImageIcon(this.getClass().getResource("/resources/invisible.png"));
        visibleSwitch = registerSwitchableActionButton("", "Hide", visibleIcon, "", "Show", invisibleIcon, ControlsLocation.RIGHT_CONTROLLS_START, this::visibleSwitchMousePressed);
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
    public SwitchableActionButton getVisibleSwitch() {
        return visibleSwitch;
    }

}
