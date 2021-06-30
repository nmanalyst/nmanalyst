package cz.visitlab.gui.controls;

import static cz.visitlab.core.function.Action.EMPTY_ACTION;
import cz.visitlab.data.AbstractActivityController;
import cz.visitlab.data.IData;
import cz.visitlab.data.removable.RemovableData;
import cz.visitlab.gui.controls.actions.SwitchableActionButton;
import cz.visitlab.gui.utilities.GUIUtils;
import java.awt.Dimension;
import java.util.HashSet;
import java.util.Set;
import lombok.NonNull;

/**
 *
 * @param <T> the type of the data item that can be controlled by this panel
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class FoldableDataPanel<T extends IData> extends VisibilityDataPanel<T> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The unfold switch button.
     */
    protected final SwitchableActionButton unfoldSwitch;
    /**
     * The set of panels that can be folded / unfolded by the {@link #unfoldSwitch} on this panel.
     */
    protected final Set<AbstractDataPanel<?>> panels = new HashSet<>();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link VisibilityDataPanel} with specified settings.
     *
     * @param item                the data item controlled by this panel
     * @param controller          the controller that will be used to control the data activity
     * @param icon                the resource for the icon in front of the name label (can be {@code null})
     * @param height              the requested height of the panel
     * @param showHierarchyBullet the flag determining if an optional label at the beginning of the panel depicting the
     *                            hierarchy bullet will be added
     */
    public FoldableDataPanel(@NonNull T item, @NonNull AbstractActivityController<T> controller, String icon, int height, boolean showHierarchyBullet) {
        super(item, controller, icon, height, showHierarchyBullet);
        
        unfoldSwitch = registerSwitchableActionButton(
                "", "Collapse", GUIUtils.getIcon("/resources/arrow_down.png"),
                "", "Expand", GUIUtils.getIcon("/resources/arrow_up.png"),
                ControlsLocation.LEFT_CONTROLLS_START, this::unfold);
        applyButtonVisuals(new Dimension(25, 14), unfoldSwitch);
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Registers a new panel that can be folded / unfolded by the {@link #unfoldSwitch} button. The panel is also added
     *
     * @param panel the panel to register
     */
    public void registerPanel(AbstractDataPanel<?> panel) {
        panels.add(panel);
        add(panel);

        // Adds the tree bullet icon to the sub panel.
        panel.registerActionButton("", "", GUIUtils.getIcon("/resources/tree.png"), ControlsLocation.LEFT_CONTROLLS_START, EMPTY_ACTION);
    }

    /**
     * Unregisters a specified panel.
     *
     * @param panel the panel to unregister
     */
    public void unregisterPanel(AbstractDataPanel<?> panel) {
        panels.add(panel);
        remove(panel);
    }

//==============================================================================
// Methods (UI Actions)
//==============================================================================
    /**
     * Invoked when user clicks on the {@link #unfoldSwitch}.
     * <p>
     * When invoked the registered panels will be folded/unfolded.
     */
    public void unfold() {
        for (AbstractDataPanel<?> panel : panels) {
            panel.setVisible(unfoldSwitch.getState());
        }
        revalidate();
        repaint();
    }

    /**
     * Invoked when a user clicks on an action
     */
//    private void runActionOnChilds(boolean visibility) {
//        for (AbstractControlPanel<?> panel : panels) {
//            if (!panel.showGraph(visibility)) {
//                return false;
//            }
//        }
//        return true;
//    }
}
