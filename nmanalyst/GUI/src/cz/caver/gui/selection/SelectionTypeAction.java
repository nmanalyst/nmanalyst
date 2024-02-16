package cz.caver.gui.selection;

import java.awt.Component;
import java.awt.EventQueue;
import java.awt.Image;
import java.awt.event.ItemEvent;
import java.util.HashMap;
import java.util.Map;
import javax.swing.ButtonGroup;
import javax.swing.ImageIcon;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.JToggleButton;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.awt.Actions;
import org.openide.util.HelpCtx;
import org.openide.util.ImageUtilities;
import org.openide.util.NbBundle;
import org.openide.util.actions.CallableSystemAction;

/**
 * Enables the user to change the selection type and is highlighted when the
 * {@link SceneSelectionController} is installed (or remains active).
 * 
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
//@ActionID(category = SelectionTypeAction.CATEGORY, id = SelectionTypeAction.ID)
//@ActionRegistration(displayName = "#CTL_SelectionTypeAction", lazy = false)
//@ActionReferences({
//    @ActionReference(path = "Toolbars/Tools", position = 100), //@ActionReference(path = "Menu/Visualization", position = 10)
//})
@NbBundle.Messages("CTL_SelectionTypeAction=Selection Tool")
public class SelectionTypeAction extends CallableSystemAction {

    /**
     * Action ID category.
     */
    public static final String CATEGORY = "Visualization";
    /**
     * Action ID id.
     */
    public static final String ID = "cz.caver.gui.visualization.SelectionTypeAction";
    /**
     * Circle selection icons.
     */
    private static final String CIRCLE_ICON = "resources/selection_circle24.png";
    private static final String CIRCLE_ACTIVE_ICON = "resources/selection_circle24_active.png";
    /**
     * Lasso selection icons.
     */
    private static final String LASSO_ICON = "resources/selection_lasso24.png";
    private static final String LASSO_ACTIVE_ICON = "resources/selection_lasso24_active.png";
    /**
     * Renctange selection icons.
     */
    private static final String RECTANGLE_ICON = "resources/selection_rectangle24.png";
    private static final String RECTANGLE_ACTIVE_ICON = "resources/selection_rectangle24_active.png";
    
    /**
     * Action button displayed on toolbar.
     */
    private JToggleButton button;
    /**
     * Selection types mapped to menu buttons.
     */
    private Map<JMenuItem, SelectionType> buttonsToTypes = new HashMap<>();
    /**
     * Current selection type.
     */
    private SelectionType type = SelectionType.RECTANGLE;

    public static SelectionTypeAction getInstance() {
        return (SelectionTypeAction) Actions.forID(CATEGORY, ID);
    }
    
    @Override
    public void performAction() {
        EventQueue.invokeLater(() -> {
            button.setSelected(true);
        });
    }

    public void activate() {
        switch (type) {
            case CIRCLE:
                setIcon(CIRCLE_ACTIVE_ICON);
                break;
            case LASSO:
                setIcon(LASSO_ACTIVE_ICON);
                break;
            case RECTANGLE:
                setIcon(RECTANGLE_ACTIVE_ICON);
                break;
        }
    }

    public void deactivate() {
        setDefaultIcon(type);
    }

    @Override
    public String getName() {
        return "Pick Drawing Line";
    }

    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }

    public SelectionType getType() {
        return type;
    }
    
    @Override
    protected boolean asynchronous() {
        return false;
    }

    private void setDefaultIcon(SelectionType type) {
        switch (type) {
            case CIRCLE:
                setIcon(CIRCLE_ICON);
                break;
            case LASSO:
                setIcon(LASSO_ICON);
                break;
            case RECTANGLE:
                setIcon(RECTANGLE_ICON);
                break;
        }
    }
    
    private void setIcon(String pathToIcon) {
        if (button == null) {
            return;
        }

        Image iconImage = ImageUtilities.loadImage(pathToIcon);
        ImageIcon icon = new ImageIcon(iconImage);

        button.setIcon(icon);
    }

    @Override
    public Component getToolbarPresenter() {
        button = new JToggleButton();
        button.setToolTipText("<html>Selection Mode<br/>"
                + "select: Ctrl+Shift+Left Mouse Button<br/>"
                + "deselect: Ctrl+Shift+Right Mouse Button</html>");

        setDefaultIcon(SelectionType.RECTANGLE);

        JPopupMenu popup = new JPopupMenu();
        ButtonGroup buttonGroup = new ButtonGroup();

        for (SelectionType t : SelectionType.class.getEnumConstants()) {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(t.toString());
            
            item.addActionListener(e -> {
                JMenuItem mi = (JMenuItem) e.getSource();
                if (!buttonsToTypes.containsKey(mi)) {
                    return;
                }
                type = buttonsToTypes.get(mi);
                setDefaultIcon(type);
            });
            
            buttonGroup.add(item);
            popup.add(item);

            if (t == type) {
                item.setSelected(true);
            }

            buttonsToTypes.put(item, t);
        }

        button.addItemListener(e -> {
            if (e.getStateChange() == ItemEvent.SELECTED) {
                // show popup menu on toggleButton at position: [0, height]
                popup.show(button, 0, button.getHeight());
            }
        });

        popup.addPopupMenuListener(new PopupMenuListener() {
            @Override
            public void popupMenuCanceled(PopupMenuEvent e) {
                button.setSelected(false);
            }

            @Override
            public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {
                button.setSelected(false);
            }

            @Override
            public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
                // nothing
            }
        });

        return button;
    }
    
}
