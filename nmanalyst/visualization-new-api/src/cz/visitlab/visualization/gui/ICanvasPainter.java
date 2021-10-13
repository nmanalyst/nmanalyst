package cz.visitlab.visualization.gui;

import java.awt.Graphics2D;
import cz.visitlab.visualization.editable.IEditableComponent;

/**
 * The common interface for all classes that can render something on a canvas. The canvas painter can have editable
 * variables that can be modified by the user.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface ICanvasPainter extends IEditableComponent {

//==============================================================================
// Interface Methods
//==============================================================================
    /**
     * Paints a part of visualization within the specified area on a canvas.
     *
     * @param g2d    the graphics device used to paint on the canvas
     * @param area   the available area for the painting
     * @param state  the information about the current state of the canvas
     * @param cursor the information relevant to the mouse cursor
     */
    public void paint(Graphics2D g2d, RenderArea area, RenderState state, Cursor cursor);

}
