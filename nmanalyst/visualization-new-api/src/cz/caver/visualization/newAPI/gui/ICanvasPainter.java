package cz.caver.visualization.newAPI.gui;

import java.awt.Graphics2D;
import cz.caver.visualization.newAPI.editable.IEditableClass;

/**
 * The common interface for all classes that can render data on a canvas. The canvas painter can have editable variables
 * that can be modified by the user.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface ICanvasPainter extends IEditableClass {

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
