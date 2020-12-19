package cz.visitlab.gui.controls.actions;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import javax.swing.Icon;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import lombok.NonNull;

/**
 * An implementation of a popup menu that provides some additional features such as automatic disabling and enabling of
 * the menu items.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class AdvancedPopupMenu extends JPopupMenu {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The map with individual popup menu item and their respective suppliers determining if they should be active or
     * not.
     */
    protected Map<JMenuItem, Supplier<Boolean>> activators = new HashMap<>();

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
                    item.setEnabled(activators.get(item).get());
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
     * Registers a new menu item.
     *
     * @param item      the item to register
     * @param action    the action that will be invoked when a user clicks on the item (can be {@code null})
     * @param menu      the menu where the items should be placed (can be {@code null})
     * @param activator the activator that determines if the item should be enabled or not (can be {@code null})
     *
     * @return the same item that was passed as the first parameter
     */
    public JMenuItem registerMenuItem(@NonNull JMenuItem item, Runnable action, JMenu menu, Supplier<Boolean> activator) {
        if (menu == null) {
            add(item);
        } else {
            menu.add(item);
        }

        if (action != null) {
            item.addActionListener(event -> {
                action.run();
            });
        }

        if (activator != null) {
            activators.put(item, activator);
        }

        return item;
    }

    /**
     * Creates and registers a new menu item.
     *
     * @param text      the text for the menu item (can be {@code null})
     * @param icon      the icon for the menu item (can be {@code null})
     * @param menu      the menu where the items should be placed (can be {@code null})
     * @param action    the action that will be invoked when a user clicks on the item (can be {@code null})
     * @param activator the activator that determines if the item should be enabled or not (can be {@code null})
     *
     * @return the created menu
     */
    public JMenuItem registerMenuItem(String text, Icon icon, JMenu menu, Runnable action, Supplier<Boolean> activator) {
        JMenuItem item = new JMenuItem(text, icon);
        registerMenuItem(item, action, menu, activator);
        return item;
    }

    /**
     * Creates and registers a new menu item.
     *
     * @param text      the text for the menu item (can be {@code null})
     * @param icon      the icon for the menu item (can be {@code null})
     * @param action    the action that will be invoked when a user clicks on the item (can be {@code null})
     * @param activator the activator that determines if the item should be enabled or not (can be {@code null})
     *
     * @return the created menu item
     */
    public JMenuItem registerMenuItem(String text, Icon icon, Runnable action, Supplier<Boolean> activator) {
        return registerMenuItem(text, icon, null, action, activator);
    }

    /**
     * Creates and registers a new menu item.
     *
     * @param text   the text for the menu item (can be {@code null})
     * @param menu   the menu where the items should be placed (can be {@code null})
     * @param action the action that will be invoked when a user clicks on the item (can be {@code null})
     *
     * @return the created menu item
     */
    public JMenuItem registerMenuItem(String text, JMenu menu, Runnable action) {
        return registerMenuItem(text, null, menu, action, null);
    }

    /**
     * Creates and registers a new menu item.
     *
     * @param text   the text for the menu item (can be {@code null})
     * @param icon   the icon for the menu item (can be {@code null})
     * @param action the action that will be invoked when a user clicks on the item (can be {@code null})
     *
     * @return the created menu item
     */
    public JMenuItem registerMenuItem(String text, Icon icon, Runnable action) {
        return registerMenuItem(text, icon, null, action, null);
    }

    /**
     * Creates and registers a new menu item.
     *
     * @param text      the text for the menu item (can be {@code null})
     * @param action    the action that will be invoked when a user clicks on the item (can be {@code null})
     * @param activator the activator that determines if the item should be enabled or not (can be {@code null})
     *
     * @return the created menu item
     */
    public JMenuItem registerMenuItem(String text, Runnable action, Supplier<Boolean> activator) {
        return registerMenuItem(text, null, null, action, activator);
    }

    /**
     * Creates and registers a new menu item.
     *
     *
     * @param text      the text for the menu item (can be {@code null})
     * @param menu      the menu where the items should be placed (can be {@code null})
     * @param action    the action that will be invoked when a user clicks on the item (can be {@code null})
     * @param activator the activator that determines if the item should be enabled or not (can be {@code null})
     *
     * @return the created menu item
     */
    public JMenuItem registerMenuItem(String text, JMenu menu, Runnable action, Supplier<Boolean> activator) {
        return registerMenuItem(text, null, menu, action, activator);
    }

    /**
     * Creates and registers a new menu item.
     *
     * @param text   the text for the menu item (can be {@code null})
     * @param icon   the icon for the menu item (can be {@code null})
     * @param menu   the menu where the items should be placed (can be {@code null})
     * @param action the action that will be invoked when a user clicks on the item (can be {@code null})
     *
     * @return the created menu item
     */
    public JMenuItem registerMenuItem(String text, Icon icon, JMenu menu, Runnable action) {
        return registerMenuItem(text, icon, menu, action, null);
    }

    /**
     * Creates and registers a new checkbox menu item.
     *
     * @param text      the text for the menu item (can be {@code null})
     * @param icon      the icon for the menu item (can be {@code null})
     * @param selected  the selected state of the checkbox menu item
     * @param menu      the menu where the items should be placed (can be {@code null})
     * @param action    the action that will be invoked when a user clicks on the item (can be {@code null})
     * @param activator the activator that determines if the item should be enabled or not (can be {@code null})
     *
     * @return the created checkbox menu item
     */
    public JCheckBoxMenuItem registerCheckBoxMenuItem(String text, Icon icon, boolean selected, JMenu menu, Runnable action, Supplier<Boolean> activator) {
        JCheckBoxMenuItem item = new JCheckBoxMenuItem(text, icon, selected);
        registerMenuItem(item, action, menu, activator);
        return item;
    }

    /**
     * Creates and registers a new checkbox menu item.
     *
     * @param text      the text for the menu item (can be {@code null})
     * @param icon      the icon for the menu item (can be {@code null})
     * @param activator the activator that determines if the item should be enabled or not (can be {@code null})
     *
     * @return the created checkbox menu item
     */
    public JCheckBoxMenuItem registerCheckBoxMenuItem(String text, Icon icon, Supplier<Boolean> activator) {
        return registerCheckBoxMenuItem(text, icon, false, null, null, activator);
    }

    /**
     * Creates and registers a new checkbox menu item.
     *
     * @param text     the text for the menu item (can be {@code null})
     * @param icon     the icon for the menu item (can be {@code null})
     * @param selected the selected state of the checkbox menu item
     * @param menu     the menu where the items should be placed (can be {@code null})
     *
     * @return the created checkbox menu item
     */
    public JCheckBoxMenuItem registerCheckBoxMenuItem(String text, Icon icon, boolean selected, JMenu menu) {
        return registerCheckBoxMenuItem(text, icon, selected, menu, null, null);
    }
    
     /**
     * Creates and registers a new checkbox menu item.
     *
     * @param text     the text for the menu item (can be {@code null})
     * @param selected the selected state of the checkbox menu item
     * @param menu     the menu where the items should be placed (can be {@code null})
     *
     * @return the created checkbox menu item
     */
    public JCheckBoxMenuItem registerCheckBoxMenuItem(String text, boolean selected, JMenu menu) {
        return registerCheckBoxMenuItem(text, null, selected, menu, null, null);
    }

    /**
     * Creates and registers a new checkbox menu item.
     *
     * @param text the text for the menu item (can be {@code null})
     * @param icon the icon for the menu item (can be {@code null})
     *
     * @return the created checkbox menu item
     */
    public JCheckBoxMenuItem registerCheckBoxMenuItem(String text, Icon icon) {
        return registerCheckBoxMenuItem(text, icon, false, null, null, null);
    }

    /**
     * Creates and registers a new menu.
     *
     * @param text      the text for the menu (can be {@code null})
     * @param activator the activator that determines if the item should be enabled or not (can be {@code null})
     *
     * @return the created menu
     */
    public JMenu registerMenu(String text, Supplier<Boolean> activator) {
        JMenu menu = new JMenu(text);
        registerMenuItem(menu, null, null, activator);
        return menu;
    }

    /**
     * Creates and registers a new menu.
     *
     * @param text the text for the menu (can be {@code null})
     *
     * @return the created menu
     */
    public JMenu registerMenu(String text) {
        return registerMenu(text, null);
    }

}
