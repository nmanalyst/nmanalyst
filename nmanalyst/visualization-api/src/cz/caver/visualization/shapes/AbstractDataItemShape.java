package cz.caver.visualization.shapes;

import com.caversoft.core.utilities.CodeUtils;
import cz.caver.visualization.shapes.selection.AbstractSelectionShape;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.Shape;
import java.awt.event.InputEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.NoninvertibleTransformException;
import org.jfree.chart.entity.ChartEntity;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;

/**
 * The abstract shape class that provides the basic functionality needed to
 * represent a renderable shape in a visualization.
 * <p>
 * Each shape corresponds to a single data item. It can determine whether a
 * point lies within the interior of the shape or the shape is intersecting an
 * {@code AbstractSelectionShape}.
 * <p>
 * The default implementation enables, translation, rotation and scaling of
 * shapes.
 * <p>
 * TODO: consider extending {@link Shape} interface
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class AbstractDataItemShape extends ChartEntity {

    /**
     * The corresponding data item.
     */
    private final IDataItem_OLD dataItem;
    /**
     * The shape transformation.
     */
    protected final AffineTransform transformation = new AffineTransform();
    /**
     * The shape inverse transformation.
     */
    protected AffineTransform inverseTransformation = new AffineTransform();
    /**
     * The flag determining whether to display a tooltip text.
     */
    protected final boolean displayToolTip;
    /**
     * The original area occupied by the shape.
     */
    private final Shape notTransformedArea;
    /**
     * The mask for mouse events to trigger selection.
     */
    protected int selectionMask;

    /**
     * Constructs a new abstract shape.
     *
     * @param dataItem the corresponding data item
     * @param area the bounding shape for the item
     * @param displayToolTip if {@code true} the data item shape will display
     * tool tip text on mouse hover
     * @throws IllegalArgumentException if {@code dataItem} is {@code null}
     */
    public AbstractDataItemShape(IDataItem_OLD dataItem, Shape area, boolean displayToolTip) {
        super(area);
        this.notTransformedArea = area;
        this.dataItem = CodeUtils.requireNonNull(dataItem, "dataItem");
        transformation.setToIdentity();
        this.displayToolTip = displayToolTip;

        // for MacOSX we can't use the CTRL key for mouse drags, see:
        // http://developer.apple.com/qa/qa2004/qa1362.html 
        String osName = System.getProperty("os.name").toLowerCase();
        if (osName.startsWith("mac os x")) {
            this.selectionMask = InputEvent.ALT_MASK;
        } else {
            this.selectionMask = InputEvent.CTRL_MASK;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getToolTipText() {
        return displayToolTip ? dataItem.getToolTipText() : null;
    }

    /**
     * Returns the corresponding data item.
     *
     * @return the data item
     */
    public IDataItem_OLD getDataItem() {
        return dataItem;
    }

    /**
     * Concatenates the current shape transformation with a translation
     * transformation.
     *
     * @param tx - the distance to translate along the x-axis
     * @param ty - the distance to translate along the y-axis
     */
    public void translate(double tx, double ty) {
        transformation.translate(tx, ty);
        computeInversetTransformation();
        updateBoundingShape();
    }

    /**
     * Concatenates the current shape transformation with a rotation
     * transformation.
     *
     * @param theta - the angle of rotation in radians
     */
    public void rotate(double theta) {
        transformation.rotate(theta);
        computeInversetTransformation();
        updateBoundingShape();
    }

    /**
     * Concatenates the current shape transformation with a translated rotation
     * transform.
     *
     * @param theta - the angle of rotation in radians
     * @param x - the x coordinate of the origin of the rotation
     * @param y - the y coordinate of the origin of the rotation
     */
    public void rotate(double theta, double x, double y) {
        transformation.rotate(theta, x, y);
        computeInversetTransformation();
        updateBoundingShape();
    }

    /**
     * Concatenates the current shape transformation with a scaling
     * transformation.
     *
     * @param sx - the amount by which X coordinates are scaled
     * @param sy - the amount by which Y coordinates are scaled
     */
    public void scale(double sx, double sy) {
        transformation.scale(sx, sy);
        computeInversetTransformation();
        updateBoundingShape();
    }

    /**
     * Returns a copy of the current transformation of this shape.
     *
     * @return the current transformation of this shape
     */
    public AffineTransform getTransform() {
        return new AffineTransform(transformation);
    }

    /**
     * Sets a new transformation for this shape.
     *
     * @param transform the new transformation to be set
     */
    public void setTransform(AffineTransform transform) {
        transformation.setTransform(transform);
        updateBoundingShape();
    }

    /**
     * Returns an inverse transformation.
     *
     * @return the inverse transformation
     */
    public AffineTransform getInverseTransform() {
        return inverseTransformation;
    }

    /**
     * Computes an inverse transformation to the current transformation.
     *
     * @throws IllegalStateException if the current transformation is
     * non-invertible.
     */
    private void computeInversetTransformation() throws IllegalStateException {
        try {
            inverseTransformation = transformation.createInverse();
        } catch (NoninvertibleTransformException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /**
     * Updates the bounding box based on the current transformation.
     */
    private void updateBoundingShape() {
        setArea(transformation.createTransformedShape(notTransformedArea));
    }

    /**
     * Tests if specified coordinates are inside the boundary of the shape.
     *
     * @param x the specified X coordinate to be tested
     * @param y the specified Y coordinate to be tested
     *
     * @return {@code true} if this shapes contains the given coordinates;
     * {@code false} otherwise
     */
    public abstract boolean contains(double x, double y);

    /**
     * Tests if a given selection shape intersects the boundary of this object.
     * <p>
     * The implementation should throw {@code IllegalArgumentException} if
     * {@code selectionShape} is {@code null} and {@code IllegalStateException}
     * if this data item shape does not support selection using the given
     * selection shape
     *
     * @param selectionShape the selection shape to test against
     * @return {@code true} if this shape intersects the given selection shape;
     * {@code false} otherwise}
     */
    public abstract boolean intersects(AbstractSelectionShape selectionShape);

    /**
     * Renders this shape representation into a specified {@code Graphics2D}
     * context.
     *
     * @param g2d the context in which the shape should be rendered
     */
    public void draw(Graphics2D g2d) {
        // Stores the current paint and transformation.
        Paint storedPaint = g2d.getPaint();
        AffineTransform storedTransformation = g2d.getTransform();

        // Applies the shape transformation.
        g2d.setTransform(transformation);
        drawImpl(g2d);

        // Restores the previous paint and transformation.
        g2d.setPaint(storedPaint);
        g2d.setTransform(storedTransformation);
    }

    /**
     * The actual implementation of the draw method that is required to be
     * implemented by the child shapes.
     *
     * @param g2d the context in which the shape should be rendered
     */
    public abstract void drawImpl(Graphics2D g2d);

    /**
     * Returns the selection mask.
     *
     * @return the selection mask
     */
    public int getSelectionMask() {
        return selectionMask;
    }
}
