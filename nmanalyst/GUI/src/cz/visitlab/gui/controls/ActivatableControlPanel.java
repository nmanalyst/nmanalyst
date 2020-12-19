package cz.visitlab.gui.controls;

import com.caversoft.color.Color;
import com.caversoft.structure.Structure;
import cz.visitlab.core.controller.AbstractDataActivityController;
import java.awt.event.MouseEvent;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import lombok.NonNull;

/**
 * An extension of {@link AbstractDataPanel} panel providing the common functionality allowing to activate and
 * deactivate the control panel.
 *
 * @param <T> the type of the data item that can be controlled by this panel
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class ActivatableControlPanel<T> extends AbstractControlPanel<T> {

//==============================================================================
// Enums
//==============================================================================
    /**
     * The enum defining the possible activation rules.
     */
    public enum ActivationRules {
        ACTIVATE_THIS_AND_KEEP_REST,
        ACTIVATE_THIS_AND_DEACTIVATE_REST,
        ACTIVATE_ALL_FROM_LAST_TO_THIS,
        UI_UPDATE_ONLY
    }

    /**
     * The enum defining the possible deactivation rules.
     */
    public enum DeactivationRules {
        DEACTIVATE_THIS_AND_KEEP_REST,
        KEEP_THIS_DEACTIVATE_REST,
        UI_UPDATE_ONLY
    }

//==============================================================================
// Variables
//==============================================================================
    /**
     * The associated data activity controller.
     */
    protected final AbstractDataActivityController<T> controller;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ActivatableControlPanel} with specified settings.
     *
     * @param item                the data item controlled by this panel
     * @param controller          the controller that will be used to control the data activity
     * @param icon                the resource for the icon in front of the name label (can be {@code null})
     * @param height              the requested height of the panel
     * @param showHierarchyBullet the flag determining if an optional label at the beginning of the panel depicting the
     *                            hierarchy bullet will be added
     */
    public ActivatableControlPanel(@NonNull T item, @NonNull AbstractDataActivityController<T> controller, String icon, int height, boolean showHierarchyBullet) {
        super(item, icon, height, showHierarchyBullet);
        this.controller = controller;
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * A helper method that applies a specified action either to the date item corresponding to this panel or to all
     * active data items if the data item corresponding to this panel was also active.
     *
     * @param action the action to be applied
     */
    protected void runOnThisOrAllActive(Consumer<T> action) {
        HashSet<T> activeItems = controller.getActiveDataItems();
        if (activeItems.contains(item)) {
            for (T activeItem : activeItems) {
                action.accept(activeItem);
            }
        } else {
            action.accept(item);
        }
    }

    /**
     * A helper method that returns the data item corresponding to this panel or all active data items if the data item
     * corresponding to this panel was also active.
     *
     * @return the collection of data items
     */
    protected Collection<T> getThisOrAllActive() {
        HashSet<T> activeItems = controller.getActiveDataItems();
        if (activeItems.contains(item)) {
            return activeItems;
        } else {
            return Collections.singleton(item);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the panel is activated or deactivated, assuming the right mouse button was pressed.
     */
    @Override
    protected void wrapperPanelMousePressedMy(@NonNull MouseEvent evt) {
        // right mouse button invokes popup menu (as defined in super class)
        super.wrapperPanelMousePressedMy(evt);

        // left mouse button activates or deactivates the panel
        if (evt.getButton() == MouseEvent.BUTTON1) {
            if (!controller.isActive(item)) {
                if (evt.isControlDown()) {
                    activate(ActivationRules.ACTIVATE_THIS_AND_KEEP_REST);
                } else if (evt.isShiftDown()) {
                    activate(ActivationRules.ACTIVATE_ALL_FROM_LAST_TO_THIS);
                } else {
                    activate(ActivationRules.ACTIVATE_THIS_AND_DEACTIVATE_REST);
                }
            } else {
                if (isMultiplePanelsActive() && !evt.isControlDown()) {
                    deactivate(DeactivationRules.KEEP_THIS_DEACTIVATE_REST);
                } else {
                    deactivate(DeactivationRules.DEACTIVATE_THIS_AND_KEEP_REST);
                }
            }
        }
    }

    /**
     * Checks if there are multiple panels of the same type currently active. The information is used to determine the
     * deactivation rules.
     *
     * @return {@code true} if there are multiple panels of the same type active; {@code false} otherwise
     */
    protected abstract boolean isMultiplePanelsActive();

    /**
     * Selects the panel and the corresponding data according to the specified rules.
     *
     * @param rules the rules that will be applied when activating the actual data
     */
    public void activate(@NonNull ActivationRules rules) {
        innerPanel.setBackground(Color.LIGHT_ORANGE_BACKGROUND);
        wrapperPanel.setBorder(BorderFactory.createLineBorder(Color.CAVER_ORANGE));
        activateImpl(rules);
    }

    /**
     * This method is invoked when this panel is activated. The implementation is left to the child classes so the
     * actual data can be activated according to the specified rules.
     *
     * @param rules the rules that will be applied when activating the actual data
     */
    protected abstract void activateImpl(@NonNull ActivationRules rules);

    /**
     * Deactivates the panel and the corresponding data according to the specified rules.
     *
     * @param rules the rules that will be applied when deactivating the actual data
     */
    public void deactivate(@NonNull DeactivationRules rules) {
        innerPanel.setBackground(Color.LIGHT_BLUE_BACKGROUND);
        wrapperPanel.setBorder(BorderFactory.createLineBorder(Color.CAVER_LIGHT_BLUE));
        deactivateImpl(rules);

    }

    /**
     * This method is invoked when this panel is deactivated. The implementation is left to the child classes so the
     * actual data can be deactivated according to the specified rules.
     *
     * @param rules the rules that will be applied when deactivating the actual data
     */
    protected abstract void deactivateImpl(@NonNull DeactivationRules rules);

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Determines whether a data item controlled by this panel is active.
     *
     * @return {@code true} if data item is active, {@code false} otherwise
     */
    public boolean isActive() {
        return controller.isActive(item);
    }
}
