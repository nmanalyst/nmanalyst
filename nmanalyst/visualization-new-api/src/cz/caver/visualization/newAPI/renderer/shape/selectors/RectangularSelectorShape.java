package cz.caver.visualization.newAPI.renderer.shape.selectors;

import cz.caver.visualization.newAPI.renderer.shape.AbstractSelectorShape;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

/**
 * The rectangular selector shape.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class RectangularSelectorShape extends AbstractSelectorShape {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link RectangularSelectorShape} from start and end points.
     *
     * @param start the start point of a user-defined selection
     * @param end   the end point of a user-defined selection
     */
    public RectangularSelectorShape(Point2D start, Point2D end) {
        super(start, end);
    }

//==============================================================================
// AbstractSelectorShape
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The returned shape is a simple {@link Rectangle2D} with {@code start} point being its upper-left corer and
     * {@code end} point being its lower-right corner.
     * <p>
     * TODO the last part of this javadoc is not correct.
     */
    @Override
    public Rectangle2D getShape() {
        double sX1 = Math.min(start.getX(), end.getX());
        double sY1 = Math.min(start.getY(), end.getY());
        double sX2 = Math.max(start.getX(), end.getX());
        double sY2 = Math.max(start.getY(), end.getY());
        return new Rectangle2D.Double(sX1, sY1, sX2 - sX1, sY2 - sY1);
    }
}
