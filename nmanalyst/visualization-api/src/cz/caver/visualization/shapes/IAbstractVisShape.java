package cz.caver.visualization.shapes;

import java.awt.Graphics2D;

/**
 * The abstract shape interface defines the basic functionality needed for each
 * renderable shape.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IAbstractVisShape {

    /**
     * Renders the shape representation into the specified {@code Graphics2D}
     * context.
     *
     * @param g2d the context in which the shape should be rendered
     */
    public abstract void draw(Graphics2D g2d);

}
