package cz.caver.visualization.newAPI.gui;

/**
 * The enum that describes individual rectangle edges.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public enum RenderAreaEdge {

    LEFT, RIGHT, TOP, BOTTOM;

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
