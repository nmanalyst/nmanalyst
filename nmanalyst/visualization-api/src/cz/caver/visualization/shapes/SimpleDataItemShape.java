package cz.caver.visualization.shapes;

import com.caversoft.core.utilities.CodeUtils;
import cz.caver.visualization.newAPI.DefaultColors;
import cz.caver.visualization.shapes.selection.RectangularSelectionShape;
import cz.caver.visualization.shapes.selection.AbstractSelectionShape;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;

/**
 * The default implementation of {@link AbstractDataItemShape} that allows to render a single specified shape with a given paint.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of corresponding shape
 */
public abstract class SimpleDataItemShape<T extends Shape> extends AbstractDataItemShape {

    /**
     * The actual shape representing the given data item.
     */
    protected final T shape;
    /**
     * The paint that should be used to render the shape.
     */
    protected final Paint paint;
    /**
     * The flag determining whether to fill the object or not.
     */
    protected boolean fill = true;
    /**
     * The flag determining whether to draw outline.
     */
    protected boolean outline = false;

    /**
     * Constructs a new simple shape with given values.
     *
     * @param dataItem the corresponding data item
     * @param shape the shape representing the data item
     * @param paint the paint that should be used to render the shape
     * @param displayToolTip if {@code true} the data item shape will display tool tip text on mouse hover
     *
     * @throws IllegalArgumentException if {@code dataItem} is {@code null}
     * @throws IllegalArgumentException if {@code shape} is {@code null}
     * @throws IllegalArgumentException if {@code paint} is {@code null}
     */
    public SimpleDataItemShape(IDataItem_OLD dataItem, T shape, Paint paint, boolean displayToolTip) throws IllegalArgumentException {
        super(CodeUtils.requireNonNull(dataItem, "dataItem"), shape.getBounds2D(), displayToolTip);
        this.shape = CodeUtils.requireNonNull(shape, "shape");
        this.paint = CodeUtils.requireNonNull(paint, "paint");
    }

    /**
     * Sets the rendering style.
     *
     * @param fill the flag determining whether to fill the object or not
     * @param outline the flag determining whether to draw outline
     */
    public void setRenderingStyle(boolean fill, boolean outline) {
        this.fill = fill;
        this.outline = outline;
    }

    /**
     * Returns The actual shape representing the given data item.
     *
     * @return the actual shape representing the given data items
     */
    public T getShape() {
        return shape;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void drawImpl(Graphics2D g2d) {
        // Fills the shape.
        g2d.setPaint(paint);
        if (fill) {
            g2d.fill(shape);
        }

        // Draws the otline of the shape.
        //Stroke storedStroke = g2d.getStroke();
        if (outline || getDataItem().isSelected()) {
            if (getDataItem().isSelected()) {
                g2d.setColor(DefaultColors.SHAPE_SELECTED.toColor());
                //g2d.setColor(Color.red);
                //g2d.setStroke(new BasicStroke(2));
            }
            g2d.draw(shape);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean contains(double x, double y) {
        // Point2D.Double point = new Point2D.Double(x, y);
        //inverseTransformation.transform(point, point);
        //return shape.contains(point);

        return getArea().contains(x, y);
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException if {@code selectionShape} is {@code null}
     */
    @Override
    public boolean intersects(AbstractSelectionShape selectionShape) throws IllegalArgumentException {
        CodeUtils.requireNonNull(selectionShape, "selectionShape");

        if (selectionShape instanceof RectangularSelectionShape) {
            RectangularSelectionShape rectangularSelectionShape = (RectangularSelectionShape) selectionShape;
            // Rectangle2D selectionRectangle = rectangularSelectionShape.getTransformedShape(getInverseTransform());
            //return shape.intersects(selectionRectangle);
            if (getArea().intersects(rectangularSelectionShape.getShape())) {
                return true;
            }
        }

        return false;
    }
}
