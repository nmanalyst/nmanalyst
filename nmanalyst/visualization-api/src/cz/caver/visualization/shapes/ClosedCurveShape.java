package cz.caver.visualization.shapes;

import cz.caver.visualization.shapes.selection.LineSelectionShape;
import cz.caver.visualization.shapes.selection.AbstractSelectionShape;
import java.awt.Paint;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Point2d;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;

/**
 * The simple representation of a closed curve that can represent, for instance,
 * a cross-cut contour.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ClosedCurveShape extends SimpleDataItemShape<Path2D> {

    /**
     * The list of points defining this contour.
     */
    private final List<Point2d> storedPoints = new ArrayList<>();

    /**
     * Constructs a new contour specified by a list of points and scale factor.
     *
     * @param dataItem the corresponding dataItem
     * @param paint the paint that should be used to render the shape
     * @param points the list of points defining the shape of contour
     * @param scale the scale factor
     * @param displayToolTip if {@code true} the data item shape will display
     * tool tip text on mouse hover
     *
     * @throws IllegalArgumentException if {@code points} is {@code null}
     */
    public ClosedCurveShape(IDataItem_OLD dataItem, Paint paint, List<Point2d> points, double scale, boolean displayToolTip) throws IllegalArgumentException {
        super(dataItem, new Path2D.Float(), paint, displayToolTip);

        // Sets rendering parameters.
        this.outline = true;
        this.fill = false;

        shape.reset();
        Point2d start = new Point2d(points.get(0));
        start.scale(scale);
        storedPoints.add(start);
        shape.moveTo(start.x, -start.y);

        for (int i = 1; i < points.size(); i++) {
            Point2d p = new Point2d(points.get(i));
            p.scale(scale);
            storedPoints.add(p);
            shape.lineTo(p.x, -p.y);
        }
        shape.closePath();
    }

    /**
     * {@inheritDoc}
     * <p>
     * With the current implementation it is impossible to select a curve by
     * clicking as this method always returns {@code false}.
     */
    @Override
    public boolean contains(double x, double y) {
        return false;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean intersects(AbstractSelectionShape selectionShape) {
        if (super.intersects(selectionShape)) {
            return true;
        }

        if (selectionShape instanceof LineSelectionShape) {
            LineSelectionShape lineSelectionShape = (LineSelectionShape) selectionShape;
            Line2D selectionLine = lineSelectionShape.getTransformedShape(inverseTransformation);

            Line2D.Float segment = new Line2D.Float();
            for (int i = 0; i < storedPoints.size() - 1; i++) {
                segment.setLine(storedPoints.get(i).x, -storedPoints.get(i).y, storedPoints.get(i + 1).x, -storedPoints.get(i + 1).y);
                if (segment.intersectsLine(selectionLine)) {
                    return true;
                }
            }
        }
        return false;
    }

}
