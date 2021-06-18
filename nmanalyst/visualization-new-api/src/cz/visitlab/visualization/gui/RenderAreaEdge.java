package cz.visitlab.visualization.gui;

/**
 * The enum that describes individual rectangle edges.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public enum RenderAreaEdge {

//==============================================================================
// Variables
//==============================================================================
    /**
     * Indicates the left edge.
     */
    LEFT,
    /**
     * Indicates the right edge.
     */
    RIGHT,
    /**
     * Indicates the top edge.
     */
    TOP,
    /**
     * Indicates the bottom edge.
     */
    BOTTOM;

//==============================================================================
// Methods
//==============================================================================
    /**
     * Checks if the edge is vertical.
     *
     * @return {@code true} if the edge is vertical (i.e., it is LEFT or RIGHT); {@code false} otherwise
     */
    public boolean isVertical() {
        return this == LEFT || this == RIGHT;
    }

    /**
     * Checks if the edge is horizontal.
     *
     * @return {@code true} if the edge is horizontal (i.e., it is TOP or BOTTOM); {@code false} otherwise
     */
    public boolean isHorizontal() {
        return this == TOP || this == BOTTOM;
    }
}
