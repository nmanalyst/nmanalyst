package cz.visitlab.gui.controls;

import com.caversoft.color.Color;
import cz.visitlab.data.AbstractActivityController;
import cz.visitlab.data.IData;
import cz.visitlab.gui.controls.actions.Activator;
import java.awt.event.MouseEvent;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import lombok.NonNull;
import org.openide.util.Utilities;

/**
 * An extension of {@link AbstractDataPanel} panel providing the common functionality allowing to activate and
 * deactivate the control panel.
 *
 * @param <T> the type of the data item that can be controlled by this panel
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class ActivatableDataPanel<T extends IData> extends AbstractDataPanel<T> {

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
     * The associated controlledDataItem activity controller.
     */
    protected final AbstractActivityController<T> controller;
    /**
     * The default background color.
     */
    protected java.awt.Color activeBackgroundColor = Color.LIGHT_BLUE_BACKGROUND;
    /**
     * The default border color.
     */
    protected java.awt.Color activeBorderColor = Color.CAVER_LIGHT_BLUE;
    /**
     * An activator that returns {@code true} only if there is one active panel.
     */
    public Activator singleActivePanelActivator = () -> {
        return !isMultipleDataItemsActive();
    };

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ActivatableControlPanel} with specified settings.
     *
     * @param item                the data item controlled by this panel
     * @param controller          the controller that will be used to control the controlledDataItem activity
     * @param icon                the resource for the icon in front of the name label (can be {@code null})
     * @param height              the requested height of the panel
     * @param showHierarchyBullet the flag determining if an optional label at the beginning of the panel depicting the
     *                            hierarchy bullet will be added
     */
    public ActivatableDataPanel(@NonNull T item, @NonNull AbstractActivityController<T> controller, String icon, int height, boolean showHierarchyBullet) {
        super(item, icon, height, showHierarchyBullet);
        this.controller = controller;
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * A helper method that applies a specified action either to the date controlledDataItem corresponding to this panel
     * or to all active data items if the data item corresponding to this panel is also active.
     *
     * @param action the action to be applied
     */
    public void runOnThisOrAllActive(Consumer<T> action) {
        HashSet<T> activeItems = controller.getActiveDataItems();
        if (activeItems.contains(controlledDataItem)) {
            for (T activeItem : activeItems) {
                action.accept(activeItem);
            }
        } else {
            action.accept(controlledDataItem);
        }
    }

    /**
     * A helper method that returns the data item corresponding to this panel or all active data items if the data item
     * corresponding to this panel was also active.
     *
     * @return the data items
     */
    protected Collection<T> getThisOrAllActive() {
        HashSet<T> activeItems = controller.getActiveDataItems();
        if (activeItems.contains(controlledDataItem)) {
            return activeItems;
        } else {
            return Collections.singleton(controlledDataItem);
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
            boolean keepsTheRest = keepsOtherItemsActive(evt);
            if (!controller.isActive(controlledDataItem)) {
                if (keepsTheRest) {
                    activate(ActivationRules.ACTIVATE_THIS_AND_KEEP_REST);
                } else if (evt.isShiftDown()) {
                    activate(ActivationRules.ACTIVATE_ALL_FROM_LAST_TO_THIS);
                } else {
                    activate(ActivationRules.ACTIVATE_THIS_AND_DEACTIVATE_REST);
                }
            } else {
                if (isMultipleDataItemsActive() && !keepsTheRest) {
                    deactivate(DeactivationRules.KEEP_THIS_DEACTIVATE_REST);
                } else {
                    deactivate(DeactivationRules.DEACTIVATE_THIS_AND_KEEP_REST);
                }
            }
        }
    }

    /**
     * Whether a left-button press keeps the other active data items as they are: it then adds this panel's item to
     * them, or takes it out of them. {@link RowPressGesture} reads the press for every list: Control, and on macOS,
     * where a press with Control never arrives as a left-button press, also Command or Option.
     *
     * @param evt the press
     *
     * @return {@code true} if the press leaves the other active data items active; {@code false} otherwise
     */
    protected boolean keepsOtherItemsActive(@NonNull MouseEvent evt) {
        return RowPressGesture.keepsTheRest(evt.getModifiersEx(), Utilities.isMac());
    }

    /**
     * Checks if there are multiple panels of the same type currently active. The information is used to determine the
     * deactivation rules.
     *
     * @return {@code true} if there are multiple panels of the same type active; {@code false} otherwise
     */
    protected boolean isMultipleDataItemsActive() {
        return controller.getActiveDataItemsCount() > 1;
    }

    /**
     * Selects the panel and the corresponding controlledDataItem according to the specified rules.
     *
     * @param rules the rules that will be applied when activating the actual controlledDataItem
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
     * @param rules the rules that will be applied when activating the actual controlledDataItem
     */
    protected abstract void activateImpl(@NonNull ActivationRules rules);

    /**
     * Deactivates the panel and the corresponding controlledDataItem according to the specified rules.
     *
     * @param rules the rules that will be applied when deactivating the actual controlledDataItem
     */
    public void deactivate(@NonNull DeactivationRules rules) {
        innerPanel.setBackground(defaultBackgroundColor);
        wrapperPanel.setBorder(BorderFactory.createLineBorder(defaultBorderColor));
        deactivateImpl(rules);
    }

    /**
     * This method is invoked when this panel is deactivated. The implementation is left to the child classes so the
     * actual data can be deactivated according to the specified rules.
     *
     * @param rules the rules that will be applied when deactivating the actual controlledDataItem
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
        return controller.isActive(controlledDataItem);
    }

    /**
     * Sets a new active background color.
     *
     * @param color the color to be set
     */
    public void setActiveBackgroundColor(java.awt.Color color) {
        activeBackgroundColor = color;
        if (isActive()) {
            innerPanel.setBackground(color);
        }
        revalidate();
        repaint();
    }

    /**
     * Sets a new active border color.
     *
     * @param color the color to be set
     */
    public void setActiveBorderColor(java.awt.Color color) {
        activeBorderColor = color;
        if (isActive()) {
            wrapperPanel.setBorder(BorderFactory.createLineBorder(color));
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * This method considers the current 'active' state and updates the UI accordingly.
     */
    @Override
    public void setDefaultBackgroundColor(java.awt.Color color) {
        defaultBackgroundColor = color;
        if (!isActive()) {
            innerPanel.setBackground(color);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * This method considers the current 'active' state and updates the UI accordingly.
     */
    @Override
    public void setDefaultBorderColor(java.awt.Color color) {
        defaultBorderColor = color;
        if (!isActive()) {
            wrapperPanel.setBorder(BorderFactory.createLineBorder(color));
        }
    }
}
