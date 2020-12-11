package cz.visitlab.gui.controls;

import cz.visitlab.gui.structure.StructureTopComponent;
import java.awt.event.MouseEvent;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JLabel;

/**
 * An abstract panel representing and controlling data instances in the {@link StructureTopComponent} whose visibility
 * can be turned on and off.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class VisibleDataControlPanel extends DataControlPanel {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The flag determining if the data controlled by this panel are visible or not.
     */
    protected boolean visible = true;

//==============================================================================
// Variables (UI)
//==============================================================================
    /**
     * The label controlling the visibility of the data.
     */
    private JLabel visibleSwitch;

//==============================================================================
// Variables (icons)
//==============================================================================
    /**
     * The icon representing visible data.
     */
    private final Icon visibleIcon = new ImageIcon(this.getClass().getResource("/resources/visible.png"));
    /**
     * The icon representing invisible data.
     */
    private final Icon invisibleIcon = new ImageIcon(this.getClass().getResource("/resources/invisible.png"));

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link MolecularDataControlPanel}.
     */
    public VisibleDataControlPanel() {
        visibleSwitch = registerLabel(this::visibleSwitchMousePressedMy, "", "Hide", new ImageIcon(getClass().getResource("/resources/visible.png")));
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Updates the {@link #visibleSwitch} UI based on a specified value.
     *
     * @param visible the new value for the visible flag
     */
    public void updateVisibilityUI(boolean visible) {
        this.visible = visible;
        if (visible) {
            visibleSwitch.setIcon(visibleIcon);
            visibleSwitch.setToolTipText("Hide");
        } else {
            visibleSwitch.setIcon(invisibleIcon);
            visibleSwitch.setToolTipText("Show");
        }
    }

//==============================================================================
// Methods (UI Actions)
//==============================================================================
    /**
     * Invoked when a user clicks on the {@link #visibleSwitch} using left button.
     *
     * @param evt the event responsible for invoking this method
     */
    protected abstract void visibleSwitchMousePressedMy(MouseEvent evt);
}
