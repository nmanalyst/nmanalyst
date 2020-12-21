package cz.visitlab.gui.controls.actions;

import cz.visitlab.core.function.Action;
import java.util.HashMap;
import java.util.Map;
import javax.swing.Icon;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import lombok.NonNull;
import org.openide.util.Exceptions;

/**
 * An implementation of a popup menu that provides some additional features such as automatic disabling and enabling of
 * the menu items.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class AdvancedPopupMenu extends JPopupMenu {

//==============================================================================
// Enum
//==============================================================================
    /**
     * Defines a type of menu item that can be registered.
     */
    public enum MenuItemType {
        MENU_ITEM, SUB_MENU, CHECKBOX_MENU_ITEM,
    }

//==============================================================================
// Variables
//==============================================================================
    /**
     * The map with individual popup menu items and their respective activators determining if they should be active or
     * not.
     */
    protected Map<JMenuItem, Activator> activators = new HashMap<>();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AdvancedPopupMenu}.
     */
    public AdvancedPopupMenu() {
        // Prepares the popup menu listeners that will automatically activate and deactivate the menu items.
        addPopupMenuListener(new PopupMenuListener() {
            /**
             * {@inheritDoc}
             * <p>
             * When invoked the method uses all stored activators to determine whether the the respective popup menu
             * items should be visible.
             */
            @Override
            public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
                for (JMenuItem item : activators.keySet()) {
                    item.setEnabled(activators.get(item).getAsBoolean());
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
//==============================================================================
    /**
     * Adds a specified menu item.
     *
     * @param item      the menu item to register
     * @param menu      the optional sub menu where the item should be placed (can be {@code null})
     * @param location  the location withing the menu where the new component will be added
     * @param action    the action that will be invoked when a user clicks on the item
     * @param activator the activator that determines if the item should be enabled or not
     *
     * @return the same item that was passed as the first parameter
     */
    protected JMenuItem add(@NonNull JMenuItem item, JMenu menu, int location, @NonNull Action action, @NonNull Activator activator) {
        if (menu != null) {
            menu.add(item, location);
        } else {
            add(item, location);
        }

        if (action != Action.EMPTY_ACTION) {
            item.addActionListener(event -> {
                try {
                    action.run();
                } catch (Exception ex) {
                    Exceptions.printStackTrace(ex);
                }
            });
        }

        if (activator != Activator.ALWAYS_ACTIVE) {
            activators.put(item, activator);
        }

        return item;
    }

    /**
     * Creates and adds a new menu item.
     *
     * @param type      the type of menu item that will be created
     * @param text      the optional text for the menu item (can be {@code null})
     * @param icon      the optional icon for the menu item (can be {@code null})
     * @param menu      the optional sub menu where the item should be placed (can be {@code null})
     * @param location  the location withing the menu where the new component will be added
     * @param action    the action that will be invoked when a user clicks on the menu item
     * @param activator the activator that determines if the item should be enabled or not
     *
     * @return the created menu item
     */
    public JMenuItem add(@NonNull MenuItemType type, String text, Icon icon, JMenu menu, int location, @NonNull Action action, @NonNull Activator activator) {
        JMenuItem component = null;
        switch (type) {
            case MENU_ITEM:
                component = new JMenuItem(text, icon);
                break;
            case SUB_MENU:
                component = new JMenu(text);
                break;
            case CHECKBOX_MENU_ITEM:
                component = new JCheckBoxMenuItem(text, icon);
                break;
            default:
                throw new UnsupportedOperationException("The menu item type " + type + " is not yet supported.");
        }
        if (component != null) {
            add(component, menu, location, action, activator);
        }
        return component;
    }

    /**
     * Appends a new separator at the end of the menu.
     *
     * @param location the location withing the menu where the new separator will be added
     */
    public void addSeparator(int location) {
        add(new JPopupMenu.Separator(), location);
    }

//==============================================================================
// Methods (Aliases)
//==============================================================================
    /**
     * Creates and adds a new menu item.
     *
     * @param type the type of menu item that will be created
     * @param text the optional text for the menu item (can be {@code null})
     *
     * @return the created menu item
     */
    public JMenuItem add(@NonNull MenuItemType type, String text) {
        return add(type, text, null, null, -1, Action.EMPTY_ACTION, Activator.ALWAYS_ACTIVE);
    }

    /**
     * Creates and adds a new menu item.
     *
     * @param type the type of menu item that will be created
     * @param text the optional text for the menu item (can be {@code null})
     * @param menu the optional sub menu where the item should be placed (can be {@code null})
     *
     * @return the created menu item
     */
    public JMenuItem add(@NonNull MenuItemType type, String text, JMenu menu) {
        return add(type, text, null, menu, -1, Action.EMPTY_ACTION, Activator.ALWAYS_ACTIVE);
    }

    /**
     * Creates and adds a new menu item.
     *
     * @param type the type of menu item that will be created
     * @param text the optional text for the menu item (can be {@code null})
     * @param icon the optional icon for the menu item (can be {@code null})
     *
     * @return the created menu item
     */
    public JMenuItem add(@NonNull MenuItemType type, String text, Icon icon) {
        return add(type, text, icon, null, -1, Action.EMPTY_ACTION, Activator.ALWAYS_ACTIVE);
    }

    /**
     * Creates and adds a new menu item.
     *
     * @param type   the type of menu item that will be created
     * @param text   the optional text for the menu item (can be {@code null})
     * @param icon   the optional icon for the menu item (can be {@code null})
     * @param action the action that will be invoked when a user clicks on the menu item
     *
     * @return the created menu item
     */
    public JMenuItem add(@NonNull MenuItemType type, String text, Icon icon, @NonNull Action action) {
        return add(type, text, icon, null, -1, action, Activator.ALWAYS_ACTIVE);
    }

    /**
     * Creates and adds a new menu item.
     *
     * @param type     the type of menu item that will be created
     * @param text     the optional text for the menu item (can be {@code null})
     * @param icon     the optional icon for the menu item (can be {@code null})
     * @param location the location withing the menu where the new component will be added
     * @param action   the action that will be invoked when a user clicks on the menu item
     *
     * @return the created menu item
     */
    public JMenuItem add(@NonNull MenuItemType type, String text, Icon icon, int location, @NonNull Action action) {
        return add(type, text, icon, null, location, action, Activator.ALWAYS_ACTIVE);
    }

    /**
     * Creates and adds a new menu item.
     *
     * @param type   the type of menu item that will be created
     * @param text   the optional text for the menu item (can be {@code null})
     * @param action the action that will be invoked when a user clicks on the menu item
     *
     * @return the created menu item
     */
    public JMenuItem add(@NonNull MenuItemType type, String text, @NonNull Action action) {
        return add(type, text, null, null, -1, action, Activator.ALWAYS_ACTIVE);
    }

    /**
     * Creates and adds a new menu item.
     *
     * @param type     the type of menu item that will be created
     * @param text     the optional text for the menu item (can be {@code null}
     * @param location the location withing the menu where the new component will be added)
     * @param action   the action that will be invoked when a user clicks on the menu item
     *
     * @return the created menu item
     */
    public JMenuItem add(@NonNull MenuItemType type, String text, int location, @NonNull Action action) {
        return add(type, text, null, null, location, action, Activator.ALWAYS_ACTIVE);
    }

    /**
     * Creates and adds a new menu item.
     *
     * @param type   the type of menu item that will be created
     * @param text   the optional text for the menu item (can be {@code null})
     * @param menu   the optional sub menu where the item should be placed (can be {@code null})
     * @param action the action that will be invoked when a user clicks on the menu item
     *
     * @return the created menu item
     */
    public JMenuItem add(@NonNull MenuItemType type, String text, JMenu menu, @NonNull Action action) {
        return add(type, text, null, menu, -1, action, Activator.ALWAYS_ACTIVE);
    }

    /**
     * Creates and adds a new menu item.
     *
     * @param type      the type of menu item that will be created
     * @param text      the optional text for the menu item (can be {@code null})
     * @param activator the activator that determines if the item should be enabled or not
     *
     * @return the created menu item
     */
    public JMenuItem add(@NonNull MenuItemType type, String text, @NonNull Activator activator) {
        return add(type, text, null, null, -1, Action.EMPTY_ACTION, activator);
    }

    /**
     * Creates and adds a new menu item.
     *
     * @param type      the type of menu item that will be created
     * @param text      the optional text for the menu item (can be {@code null})
     * @param action    the action that will be invoked when a user clicks on the menu item
     * @param activator the activator that determines if the item should be enabled or not
     *
     * @return the created menu item
     */
    public JMenuItem add(@NonNull MenuItemType type, String text, @NonNull Action action, @NonNull Activator activator) {
        return add(type, text, null, null, -1, action, activator);
    }

    /**
     * Creates and adds a new menu item.
     *
     * @param type      the type of menu item that will be created
     * @param text      the optional text for the menu item (can be {@code null})
     * @param menu      the optional sub menu where the item should be placed (can be {@code null})
     * @param action    the action that will be invoked when a user clicks on the menu item
     * @param activator the activator that determines if the item should be enabled or not
     *
     * @return the created menu item
     */
    public JMenuItem add(@NonNull MenuItemType type, String text, JMenu menu, @NonNull Action action, @NonNull Activator activator) {
        return add(type, text, null, menu, -1, action, activator);
    }

    /**
     * Creates and adds a new menu item.
     *
     * @param type      the type of menu item that will be created
     * @param text      the optional text for the menu item (can be {@code null})
     * @param icon      the optional icon for the menu item (can be {@code null})
     * @param activator the activator that determines if the item should be enabled or not
     *
     * @return the created menu item
     */
    public JMenuItem add(@NonNull MenuItemType type, String text, Icon icon, @NonNull Activator activator) {
        return add(type, text, icon, null, -1, Action.EMPTY_ACTION, activator);
    }

    /**
     * Creates and adds a new menu item.
     *
     * @param type      the type of menu item that will be created
     * @param text      the optional text for the menu item (can be {@code null})
     * @param icon      the optional icon for the menu item (can be {@code null})
     * @param action    the action that will be invoked when a user clicks on the menu item
     * @param activator the activator that determines if the item should be enabled or not
     *
     * @return the created menu item
     */
    public JMenuItem add(@NonNull MenuItemType type, String text, Icon icon, @NonNull Action action, @NonNull Activator activator) {
        return add(type, text, icon, null, -1, action, activator);
    }

    /**
     * Creates and adds a new menu item.
     *
     * @param type      the type of menu item that will be created
     * @param text      the optional text for the menu item (can be {@code null})
     * @param icon      the optional icon for the menu item (can be {@code null})
     * @param menu      the optional sub menu where the item should be placed (can be {@code null})
     * @param action    the action that will be invoked when a user clicks on the menu item
     * @param activator the activator that determines if the item should be enabled or not
     *
     * @return the created menu item
     */
    public JMenuItem add(@NonNull MenuItemType type, String text, Icon icon, JMenu menu, @NonNull Action action, @NonNull Activator activator) {
        return add(type, text, icon, null, -1, action, activator);
    }
}
