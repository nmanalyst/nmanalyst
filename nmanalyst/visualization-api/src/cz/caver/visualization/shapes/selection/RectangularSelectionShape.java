package cz.caver.visualization.shapes.selection;

import com.caversoft.core.utilities.CodeUtils;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

/**
 * The implementation of rectangular selection shape.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class RectangularSelectionShape extends AbstractSelectionShape<Rectangle2D> {

    /**
     * Constructs a new rectangular selection shape.
     *
     * @param startPoint the start point of a user-defined selection
     * @param endPoint the end point of a user-defined selection
     * @throws IllegalArgumentException if {@code startPoint} is {@code null}
     * @throws IllegalArgumentException if {@code endPoint} is {@code null}
     */
    public RectangularSelectionShape(Point2D startPoint, Point2D endPoint) throws IllegalArgumentException {
        super(CodeUtils.requireNonNull(startPoint, "startPoint"), CodeUtils.requireNonNull(endPoint, "endPoint"));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Rectangle2D getShape() {
        double sX1 = Math.min(startPoint.getX(), endPoint.getX());
        double sY1 = Math.min(startPoint.getY(), endPoint.getY());
        double sX2 = Math.max(startPoint.getX(), endPoint.getX());
        double sY2 = Math.max(startPoint.getY(), endPoint.getY());
        return new Rectangle2D.Double(sX1, sY1, sX2 - sX1, sY2 - sY1);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Rectangle2D getTransformedShape(AffineTransform transformation) {
        Rectangle2D shape = getShape();

        Point2D min = new Point2D.Double(shape.getMinX(), shape.getMinY());
        Point2D max = new Point2D.Double(shape.getMaxX(), shape.getMaxY());
        transformation.transform(min, min);
        transformation.transform(max, max);

        shape.setFrameFromDiagonal(min, max);
        return shape;
    }
}
