package cz.caver.visualization.shapes.selection;

import com.caversoft.core.utilities.CodeUtils;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;

/**
 * The implementation of line selection shape.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 *
 */
public class LineSelectionShape extends AbstractSelectionShape<Line2D> {

    /**
     * Constructs a new line selection shape.
     *
     * @param startPoint the start point of a user-defined selection
     * @param endPoint the end point of a user-defined selection
     * @throws IllegalArgumentException if {@code startPoint} is {@code null}
     * @throws IllegalArgumentException if {@code endPoint} is {@code null}
     */
    public LineSelectionShape(Point2D startPoint, Point2D endPoint) throws IllegalArgumentException {
        super(CodeUtils.requireNonNull(startPoint, "startPoint"), CodeUtils.requireNonNull(endPoint, "endPoint"));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Line2D getShape() {
        return new Line2D.Double(startPoint.getX(), startPoint.getY(), endPoint.getX(), endPoint.getY());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Line2D getTransformedShape(AffineTransform transformation) {
        Line2D shape = getShape();

        Point2D p1 = shape.getP1();
        Point2D p2 = shape.getP2();
        transformation.transform(p1, p1);
        transformation.transform(p2, p2);

        shape.setLine(p1, p2);
        return shape;
    }

}
