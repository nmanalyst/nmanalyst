package cz.visitlab.gui.controls.actions;

import cz.caver.renderer.StructureRenderingType;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JLabel;
import javax.swing.JPopupMenu;

/**
 * The extension of a {@link ButtonAction} UI component that allows to display a pop-up menu when a user clicks on it.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class MenuAction extends ButtonAction {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The pop-up menu that will be shown when user clicks on this UI component.
     */
    private JPopupMenu menu = new JPopupMenu();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link MenuAction}.
     *
     * @param text    the text to be displayed by the button (can be {@code null})
     * @param tooltip the string to display as tool tip text (can be {@code null})
     * @param icon    the icon to be displayed by the button (can be {@code null})
     */
    public MenuAction(String text, String tooltip, Icon icon) {
        super(text, tooltip, icon);
        registerAction(() -> {
            menu.show(this, event.getX(), event.getY());
        });
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Appends a new menu item to the end of this menu.
     *
     * @param text the text of the new menu item
     * @param icon the icon of the new menu item
     *
     * @return the registered menu item
     */
    public JCheckBoxMenuItem addCheckBoxMenuItem(String text, Icon icon) {
        JCheckBoxMenuItem item = new JCheckBoxMenuItem(text, icon);
        menu.add(item);

        return item;
    }

    /**
     * Appends a new menu item to the end of this menu.
     *
     * @param action the action that will be invoked when a user clicks on the new menu item
     * @param text   the text of the new menu item
     * @param icon   the icon of the new menu item
     *
     * @return the registered menu item
     */
    public JCheckBoxMenuItem addCheckBoxMenuItem(Runnable action, String text, Icon icon) {
        JCheckBoxMenuItem item = new JCheckBoxMenuItem(text, icon);
        item.addActionListener((ActionEvent e) -> {
            action.run();
        });
        menu.add(item);

        return item;
    }

    /**
     * Registers a new action for the mouse pressed event using the left mouse button.
     *
     * @param action the action that will be invoked when a user clicks on the label using left mouse button
     */
    public void registerAction(Runnable action) {
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent evt) {
                event = evt;
                if (evt.getButton() == MouseEvent.BUTTON1) {
                    action.run();
                }
                event = null;
            }
        });
    }

}
