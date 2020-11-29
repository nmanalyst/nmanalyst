package cz.visitlab.visualization.gui;

import cz.visitlab.visualization.renderer.shape.AbstractVisualMark;

/**
 * The class containing information about the current mouse position and relevant information (e.g., under the cursor).
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class Cursor {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The vertical y position of mouse cursor relative to the source component.
     */
    public int x;
    /**
     * The vertical y position of mouse cursor relative to the source component.
     */
    public int y;
    /**
     * The abstract mark under the mouse cursor.
     */
    public AbstractVisualMark mark;
}
