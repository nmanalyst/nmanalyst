package cz.visitlab.gui.molecule;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingType;
import cz.visitlab.core.assertion.Assert;
import cz.visitlab.core.events.IDisposableListenerTarget;
import cz.visitlab.gui.controls.ActivatableControlPanel;
import cz.visitlab.gui.controls.actions.ActionMenu;
import cz.visitlab.gui.controls.actions.Activator;
import static cz.visitlab.gui.controls.actions.AdvancedPopupMenu.MenuItemType.CHECKBOX_MENU_ITEM;
import java.awt.event.ActionEvent;
import java.util.HashMap;
import java.util.Map;
import javax.swing.Icon;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import lombok.NonNull;
import org.openide.util.Lookup;

/**
 * An extension of a {@link ActionMenu} that provides additional functionality for activating and deactivating rendering
 * types.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class AbstractRenderActionMenu extends ActionMenu {

    /**
     * The map of available rendering types and related menu items.
     */
    protected final Map<RenderingType, JCheckBoxMenuItem> renderingMenuItems = new HashMap<>();
    /**
     * The instance of the render manager. Note that the listener registration is left to the child classes.
     */
    protected RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AbstractRenderAcitonMenu}.
     *
     * @param panel the parent control panel
     */
    public AbstractRenderActionMenu(Icon icon, ActivatableControlPanel<? extends IDisposableListenerTarget> panel) {
        super("", "Visualization", icon, panel);

        // Prepares the popup menu listeners that will automatically activate and deactivate the menu items.
        getPopupMenu().addPopupMenuListener(new PopupMenuListener() {
            /**
             * {@inheritDoc}
             * <p>
             * When invoked the individual menu items are activated based on their corresponding rendering types.
             */
            @Override
            public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
                for (RenderingType renderingType : renderingMenuItems.keySet()) {
                    renderingMenuItems.get(renderingType).setSelected(isActive(renderingType));
                }
            }

            /**
             * {@inheritDoc}
             * <p>
             * There is no action mapped to this event yet.
             */
            @Override
            public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {
            }

            /**
             * {@inheritDoc}
             * <p>
             * There is no action mapped to this event yet.
             */
            @Override
            public void popupMenuCanceled(PopupMenuEvent e) {
            }
        });
    }

//==============================================================================
// Methods
//==============================================================================s
    /**
     * Adds a new render menu item.
     *
     * @param text  the optional text for the menu item (can be {@code null})
     * @param icon  the optional icon for the menu item (can be {@code null})
     * @param types the array of rendering types to bind with the specified item
     *
     * @throws IllegalArgumentException if the {@code types} is empty
     */
    public void setUpRenderMenuItem(String text, Icon icon, @NonNull RenderingType... types) {
        setUpRenderMenuItem(text, icon, Activator.ALWAYS_ACTIVE, types);
    }

    /**
     * Adds a new render menu item.
     *
     * @param text      the optional text for the menu item (can be {@code null})
     * @param icon      the optional icon for the menu item (can be {@code null})
     * @param activator the activator that determines if the item should be enabled or not
     * @param types     the array of rendering types to bind with the specified item
     *
     * @throws IllegalArgumentException if the {@code types} is empty
     */
    public void setUpRenderMenuItem(String text, Icon icon, @NonNull Activator activator, @NonNull RenderingType... types) {
        Assert.nonEmpty(types, "types");

        // Registers a new menu item.
        JCheckBoxMenuItem menuItem = (JCheckBoxMenuItem) getPopupMenu().add(CHECKBOX_MENU_ITEM, text, icon, activator);

        // Registers an action that activates or deactivates the rendering types.
        for (RenderingType type : types) {
            menuItem.addActionListener((ActionEvent evt) -> {
                if (menuItem.isSelected()) {
                    ((ActivatableControlPanel) panel).runOnThisOrAllActive(item -> {
                        activateRenderingType(item, type);
                    });
                } else {
                    ((ActivatableControlPanel) panel).runOnThisOrAllActive(item -> {
                        deactivateRenderingType(item, type);
                    });
                }
            });
            renderingMenuItems.put(type, menuItem);
        }
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Deactivates all registered rendering menu items.
     */
    protected void deactivateAll() {
        for (RenderingType renderingType : renderingMenuItems.keySet()) {
            renderingMenuItems.get(renderingType).setSelected(false);
        }
    }

//==============================================================================
// Abstract Methods
//==============================================================================
    /**
     * Checks if a specified rendering type should be active or not.
     */
    protected abstract boolean isActive(@NonNull RenderingType type);

    /**
     * Activates a specified rendering type on a data item.
     *
     * @TODO: Make the render manger more generic.
     * @TODO: Change the object to a common ancestor of {@link Structure} and {@link Tunnel}
     *
     * @param item the data item for which the rendering type should be activated
     * @param type the rendering type to activate
     */
    protected abstract void activateRenderingType(@NonNull Object item, @NonNull RenderingType type);

    /**
     * Deactivates a specified rendering type on a data item.
     *
     * @TODO: Make the render manger more generic.
     * @TODO: Change the object to a common ancestor of {@link Structure} and {@link Tunnel}
     *
     * @param item the data item for which the rendering type should be deactivated
     * @param type the rendering type to deactivate
     */
    protected abstract void deactivateRenderingType(@NonNull Object item, @NonNull RenderingType type);

}
