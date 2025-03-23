package cz.caver.gui.selection;

import cz.caver.gui.selection.selector.CircleSelector;
import cz.caver.gui.selection.selector.LassoSelector;
import cz.caver.gui.selection.selector.RectangleSelector;
import cz.caver.gui.selection.selector.Selector;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.controller.AbstractInteractionController;
import cz.caver.renderer.controller.MouseController;
import cz.caver.renderer.controller.Shortcut;
import cz.caver.renderer.renderable.RenderableSelection;
import cz.caver.renderer.selection.RenderableSelectionCircle;
import cz.caver.renderer.selection.RenderableSelectionLasso;
import cz.caver.renderer.selection.RenderableSelectionRect;
import java.awt.Point;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import javax.swing.SwingUtilities;
import org.openide.util.Lookup;

/**
 * Enables selection of visible objects using selection tools.
 *
 * @author Michal Pavelka
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@MouseController({
    @Shortcut({KeyEvent.VK_CONTROL, KeyEvent.VK_SHIFT}) // mouse (de-)selection
})
public class MouseSelectionController extends AbstractInteractionController {

    /**
     * Keyboard shortcut which activates the controller.
     */
    public static final Shortcut SHORTCUT = new Shortcut(KeyEvent.VK_CONTROL, KeyEvent.VK_SHIFT);
    /**
     * Render manager.
     */
    private RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
    /**
     * Chosen selection type.
     */
    private SelectionType type = SelectionType.RECTANGLE;
    /**
     * True if the user is currently dragging the mouse.
     */
    private boolean dragging = false;
    /**
     * Last received mouse position.
     */
    private Point startMousePosition;
    /**
     * Selection rendering.
     */
    private RenderableSelection renderableSelection = null;
    /**
     * Selector.
     */
    private Selector selector = null;

    /**
     * Creates a new selection scene controller with a preset rectangular
     * selection tool.
     */
    public MouseSelectionController() {
        this(SelectionType.RECTANGLE);
    }

    /**
     * Creates a new selection scene controller with the specified {@code type}
     * of the selection tool.
     *
     * @param type
     */
    public MouseSelectionController(SelectionType type) {
        this.type = type;
    }

    @Override
    public void installed() {
        try {
            SelectionTypeAction.getInstance().activate();
        } catch (NullPointerException ex) {
        }
        SelectionTypeAction selectionTypeAction = SelectionTypeAction.getInstance();
        if (selectionTypeAction != null) {
            selectionTypeAction.activate();
        }
    }

    @Override
    public void unistalled() {
        try {
            SelectionTypeAction.getInstance().deactivate();
        } catch (NullPointerException ex) {
        }
        SelectionTypeAction selectionTypeAction = SelectionTypeAction.getInstance();
        if (selectionTypeAction != null) {
            selectionTypeAction.deactivate();
        }
    }

    @Override
    public boolean mousePressed(MouseEvent e) {
        // set type and start mouse position
        try {
            type = SelectionTypeAction.getInstance().getType();
        } catch (NullPointerException ex) {
        }
        startMousePosition = e.getPoint();

        return doContinue();
    }

    @Override
    public boolean mouseDragged(MouseEvent e) {
        dragging = true;

        switch (type) {
            case RECTANGLE:
                if (!(renderableSelection instanceof RenderableSelectionRect)) {
                    renderableSelection = new RenderableSelectionRect();
                    rm.addRenderable2D(renderableSelection);
                    selector = new RectangleSelector((RenderableSelectionRect) renderableSelection);
                }
                break;
            case CIRCLE:
                if (!(renderableSelection instanceof RenderableSelectionCircle)) {
                    renderableSelection = new RenderableSelectionCircle();
                    rm.addRenderable2D(renderableSelection);
                    selector = new CircleSelector((RenderableSelectionCircle) renderableSelection);
                }
                break;
            case LASSO:
                if (!(renderableSelection instanceof RenderableSelectionLasso)) {
                    renderableSelection = new RenderableSelectionLasso();
                    rm.addRenderable2D(renderableSelection);
                    selector = new LassoSelector((RenderableSelectionLasso) renderableSelection);
                }
                ((RenderableSelectionLasso) renderableSelection).addPoint(e.getX(), e.getY());
                break;
        }

        if (startMousePosition == null) {
            // should be set in mousePressed, defensive programming
            startMousePosition = e.getPoint();
        }

        // create graphical selection rect
        int x = startMousePosition.x < e.getX() ? startMousePosition.x : e.getX();
        int y = startMousePosition.y < e.getY() ? startMousePosition.y : e.getY();
        int width = Math.abs(startMousePosition.x - e.getX());
        int height = Math.abs(startMousePosition.y - e.getY());

        renderableSelection.updateBounds(x, y, width, height);

        return doContinue();
    }

    @Override
    public boolean mouseReleased(MouseEvent e) {
        rm.removeRenderable2D(renderableSelection);
        renderableSelection = null;

        boolean left = SwingUtilities.isLeftMouseButton(e);
        boolean right = SwingUtilities.isRightMouseButton(e);

        if (dragging) {
            if (left && !right) {
                selector.performAction(true);
            } else if (!left && right) {
                selector.performAction(false);
            }
        }

        dragging = false;

        // stop manipulation
        return finish();
    }

}
