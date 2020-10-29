package cz.caver.visualization.shapes.selection;

import com.caversoft.core.utilities.CodeUtils;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;

/**
 * The default base class for all selection shapes.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of corresponding Shape
 */
public abstract class AbstractSelectionShape<T extends Shape> {

    /**
     * The start point of a user-defined a selection.
     */
    protected Point2D startPoint;
    /**
     * The end point of a user-defined a selection.
     */
    protected Point2D endPoint;

    /**
     * Constructs a new selection shape from starting and ending point.
     *
     * @param startPoint the start point of a user-defined selection
     * @param endPoint the end point of a user-defined selection
     *  * @throws IllegalArgumentException if {@code startPoint} is {@code null}
     * @throws IllegalArgumentException if {@code endPoint} is {@code null}
     */
    public AbstractSelectionShape(Point2D startPoint, Point2D endPoint) throws IllegalArgumentException {
        this.startPoint = CodeUtils.requireNonNull(startPoint, "startPoint");
        this.endPoint = CodeUtils.requireNonNull(endPoint, "endPoint");
    }

    /**
     * Returns the actual Java2D geometric shape of this selection shape.
     *
     * @return the geometric shape
     */
    public abstract T getShape();

    /**
     * Returns a new Shape object defined by the geometry of the specified Shape
     * after it has been transformed by given transform.
     *
     * @param transformation the transformation
     * @return the transformed shape
     */
    public abstract T getTransformedShape(AffineTransform transformation);

    /**
     * Returns the start point of a user-defined a selection.
     *
     * @return the start point of a user-defined a selection
     */
    public Point2D getStartPoint() {
        return startPoint;
    }

    /**
     * Returns the end point of a user-defined a selection.
     *
     * @return the end point of a user-defined a selection
     */
    public Point2D getEndPoint() {
        return endPoint;
    }

}
