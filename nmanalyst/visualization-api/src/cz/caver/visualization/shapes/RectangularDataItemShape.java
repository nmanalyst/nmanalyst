package cz.caver.visualization.shapes;

import com.caversoft.core.utilities.CodeUtils;
import cz.caver.visualization.shapes.selection.LineSelectionShape;
import cz.caver.visualization.shapes.selection.AbstractSelectionShape;
import java.awt.Paint;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;

/**
 * Rectangular shape is the base class for a number of data item objects whose
 * geometry is defined by a rectangular frame.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class RectangularDataItemShape extends SimpleDataItemShape<Rectangle2D> {

    /**
     * Constructs a new rectangular shape with given values.
     *
     * @param item the corresponding data item
     * @param shape the shape representing the data item
     * @param paint the paint that should be used to render the shape
     * @param displayToolTip if {@code true} the data item shape will display
     * tool tip text on mouse hover
     *
     * @throws IllegalArgumentException if {@code dataItem} is {@code null}
     * @throws IllegalArgumentException if {@code shape} is {@code null}
     * @throws IllegalArgumentException if {@code paint} is {@code null}
     */
    public RectangularDataItemShape(IDataItem_OLD item, Rectangle2D shape, Paint paint, boolean displayToolTip) {
        super(
                CodeUtils.requireNonNull(item, "item"),
                CodeUtils.requireNonNull(shape, "shape"),
                CodeUtils.requireNonNull(paint, "paint"),
                displayToolTip
        );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean intersects(AbstractSelectionShape selectionShape) throws IllegalArgumentException, IllegalStateException {
        if (super.intersects(selectionShape)) {
            return true;
        }

        if (selectionShape instanceof LineSelectionShape) {
            LineSelectionShape lineSelectionShape = (LineSelectionShape) selectionShape;
            Line2D selectionLine = lineSelectionShape.getShape();
            return selectionLine.intersects(shape);
        }

        return false;
    }

    /**
     * Tests if a given rectangular shape intersects the boundary of this
     * object.
     *
     * @param otherShape the other shape to test against
     * @return {@code true} if this shape intersects the given selection shape;
     * {@code false} otherwise}
     */
    public boolean intersects(RectangularDataItemShape otherShape) throws IllegalArgumentException, IllegalStateException {
        return false;
    }

}
