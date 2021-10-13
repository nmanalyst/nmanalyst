package cz.visitlab.visualization.renderer.shape;

import com.caversoft.color.Color;
import cz.visitlab.core.util.CodeUtils;
import cz.visitlab.visualization.DefaultColors;
import cz.visitlab.visualization.dataitem.DefaultDataItem;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.dataview.IDataView;
import cz.visitlab.visualization.gui.Cursor;
import cz.visitlab.visualization.gui.RenderArea;
import cz.visitlab.visualization.gui.RenderState;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.SpecialPropertyID;
import cz.visitlab.visualization.renderer.channel.ColorChannel;
import cz.visitlab.visualization.renderer.channel.LabelChannel;
import cz.visitlab.visualization.renderer.channel.SizeChannel;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.NoninvertibleTransformException;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector2f;
import lombok.NonNull;
import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;
import org.openide.util.Exceptions;

/**
 * The common base for all marks. A mark is a geometric primitive that represents a single data item in a visualization.
 * <p>
 * Each mark can determine whether a point lies within its boundaries or wether it is intersecting an
 * {@link AbstractSelectionShape}.
 * <p>
 * The default implementation enables translation, rotation, and scaling as well as setting some base channels (e.g.,
 * color, size, labels).
 * <p>
 * TODO: Consider implementing {@link Shape} interface.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class AbstractVisualMark {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The data item corresponding to this mark.
     */
    protected final IDataItem item;
    /**
     * The transformation of this mark.
     */
    protected final AffineTransform transformation = new AffineTransform();
    /**
     * The precomputed inverse transformation of this mark.
     */
    protected AffineTransform inverse = new AffineTransform();
    /**
     * The list of Java2D shapes forming this mark.
     */
    protected final List<RenderableShape> shapes = new ArrayList<>();
    /**
     * The label location.
     */
    protected final Point2D labelLocation = new Point2D.Double();
    /**
     * The color channel.
     */
    protected ColorChannel colorBy = new ColorChannel(Color.DEFAULT_COLOR);
    /**
     * The size channel.
     */
    protected SizeChannel sizeBy = new SizeChannel(new Vector2f(1, 1));
    /**
     * The label channel.
     */
    protected LabelChannel labelBy = new LabelChannel("");

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AbstractVisualMark} that will represent a specified data item.
     *
     * @param item the data item that will be represented by this mark
     */
    public AbstractVisualMark(@NonNull IDataItem item) {
        this.item = item;
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Renders this mark into a specified {@link Graphics2D} context.
     *
     * @param g2d    the graphics context in which the mark should be rendered
     * @param view   the data view containing all data items
     * @param area   the area available for the mark
     * @param state  the current render state
     * @param cursor the information relevant to the mouse cursor
     */
    public void paint(@NonNull Graphics2D g2d, @NonNull IDataView<? extends IDataItem> view, @NonNull RenderArea area, @NonNull RenderState state, @NonNull Cursor cursor) {
        // Stores the current transformation.
        AffineTransform originalTransform = g2d.getTransform();

        // Applies the color channel.
        if (cursor.mark != null && cursor.mark.equals(this)) {
            g2d.setColor(DefaultColors.SHAPE_REMOVED.toColor());
        } else if (view.isSelected(item)) {
            g2d.setColor(DefaultColors.SHAPE_SELECTED.toColor());
        } else {
            colorBy.apply(this, view, g2d);
        }

        // Applies the mark scaling.
        sizeBy.apply(this, view, g2d);

        // Renders the mark.
        renderShapes(g2d);

        // Reverts the mark scalling.
        sizeBy.revert(this, view, g2d);

        // Restores the previous transformation to remove the scaling.
        g2d.setTransform(originalTransform);

        // Applies the mark transformation.
        g2d.transform(transformation);
        labelBy.apply(this, view, g2d);

        // Restores the previous transformation.
        g2d.setTransform(originalTransform);

        // Registers the mark.
        state.marks.add(this);
    }

    /**
     * @param g2d the graphics context in which the mark should be rendered
     */
    protected void renderShapes(@NonNull Graphics2D g2d) {
        for (RenderableShape shape : shapes) {
            shape.paint(g2d, transformation);
        }
    }

    /**
     * Returns a transformation with all channels applied to it.
     *
     * @return the full transformation for this mark
     */
    protected AffineTransform getFullTransformation() {
        AffineTransform trans = new AffineTransform(transformation);
        Vector2f scaling = sizeBy.getScalingFactor(this);
        trans.scale(scaling.x, scaling.y);
        return trans;
    }

    /**
     * Registers a specific shape that will be forming the geometry of this mark. Each shape should be defined such that
     * it fits within the bounding box of size 1 centered around (0,0).
     *
     * @param shape the shape to be registered
     * @param style the rendering style that should be used for the shape being registered
     */
    protected void registerShape(@NonNull Shape shape, @NonNull RenderStyle style) {
        shapes.add(new RenderableShape(shape, style)); // stores the transformed shape
    }

    /**
     * Tests if another visual mark intersects the boundary of this mark. The default implementation check again the
     * collection of Java2D shapes stored in {@link #shapes} attributes of both visual marks.
     *
     * @param mark the other visual mark to test against
     *
     * @return {@code true} if this mark intersects the given selection shape; {@code false} otherwise}
     */
    public boolean intersects(@NonNull AbstractVisualMark mark) {
        for (RenderableShape thisShape : shapes) {
            Shape thisTransformed = getFullTransformation().createTransformedShape(thisShape.getShape());
            for (RenderableShape otherShape : mark.shapes) {
                Shape otherTransformed = mark.getFullTransformation().createTransformedShape(otherShape.getShape());
                if (thisTransformed.getBounds().intersects(otherTransformed.getBounds())) {
                    // We could move areaA above as we always only mutate the areaB shape. but  
                    // However, we will get more perfomance this way since there is not going to be to many sub shapes anyway.
                    Area areaA = new Area(thisTransformed);
                    Area areaB = new Area(otherTransformed);
                    areaB.intersect(areaA);
                    if (!areaB.isEmpty()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Tests if a given selector shape intersects the boundary of this mark. The default implementation check again the
     * collection of Java2D shapes stored in {@link #shapes} attribute.
     *
     * @param selector the selector shape to test against
     *
     * @return {@code true} if this mark intersects the given selection shape; {@code false} otherwise}
     */
    public boolean intersects(@NonNull AbstractSelectorShape selector) {
        for (RenderableShape shape : shapes) {
            // this does not work when called from canvas
            //Shape transformed = transformation.createTransformedShape(shape.getShape());
            //if (selector.getShape().intersects(transformed.getBounds())) {
            //    return true;
            //}
            // using the precomputed transformation should provide a better peformance but it cannot be used before the shape is rendered
            if (selector.getShape().intersects(shape.getTransformed().getBounds())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Tests if specified coordinates are inside the boundary of the mark.
     *
     * @param x the specified X coordinate to be tested
     * @param y the specified Y coordinate to be tested
     *
     * @return {@code true} if this mark contains the given coordinates; {@code false} otherwise
     */
    public boolean contains(double x, double y) {
        for (RenderableShape shape : shapes) {
            // this does not work when called from canvas
            //Shape tran = transformation.createTransformedShape(shape.getShape());
            //if (tran.contains(x, y)) {
            //    return true;
            //}
            // using the precomputed transformation should provide a better peformance but it cannot be used before the shape is rendered
            if (shape.getTransformed().contains(x, y)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Sets a new transformation for this visual mark.
     *
     * @param tranform the new transformation to be set
     */
    public void setTransform(AffineTransform tranform) {
        transformation.setTransform(tranform);
        computeInverse();
    }

    /**
     * Returns a copy of the current transformation for this visual mark.
     *
     * @return the current transformation
     */
    public AffineTransform getTransform() {
        return new AffineTransform(transformation);
    }

    /**
     * Concatenates the current mark transformation with a translation transformation.
     *
     * @param tx - the distance to translate along the x-axis
     * @param ty - the distance to translate along the y-axis
     */
    public void translate(double tx, double ty) {
        transformation.translate(tx, ty);
        computeInverse();
    }

    /**
     * Concatenates the current mark transformation with a rotation transformation.
     *
     * @param theta - the angle of rotation in radians
     */
    public void rotate(double theta) {
        transformation.rotate(theta);
        computeInverse();
    }

    /**
     * Concatenates the current mark transformation with a rotation transformation around a specified point.
     *
     * @param theta - the angle of rotation in radians
     * @param x     - the x coordinate of the origin of the rotation
     * @param y     - the y coordinate of the origin of the rotation
     */
    public void rotate(double theta, double x, double y) {
        transformation.rotate(theta, x, y);
        computeInverse();
    }

    /**
     * Concatenates the current mark transformation with a scaling transformation.
     *
     * @param sx - the amount by which X coordinates are scaled (cannot be 0)
     * @param sy - the amount by which Y coordinates are scaled (cannot be 0)
     *
     * @throws IllegalArgumentException if {@code sx} or {@code sy} is 0
     */
    public void scale(double sx, double sy) {
        if (sx == 0 || sy == 0) {
            throw new IllegalArgumentException("The scaling factor cannot be 0.");
        }
        transformation.scale(sx, sy);
        computeInverse();
    }

    /**
     * Resets the transform of this mark to identity.
     */
    public void resetTransform() {
        transformation.setToIdentity();
        inverse.setToIdentity();
    }

    /**
     * Computes an inverse transformation to the current transformation.
     */
    private void computeInverse() {
        try {
            inverse = transformation.createInverse();
        } catch (NoninvertibleTransformException ex) {
            Exceptions.printStackTrace(ex);
        }
    }

    /**
     * Maps the mark's color to a specific property.
     *
     * @param property the property used to determine mark's color
     */
    public void mapColorTo(@NonNull IPropertyID property) {
        if (property == SpecialPropertyID.NONE) {
            colorBy = new ColorChannel(Color.DEFAULT_COLOR);
        } else {
            colorBy = new ColorChannel(property);
        }
    }

    /**
     * Maps the mark's color to a specific value.
     *
     * @param value the color that will be used when rendering the mark
     */
    public void mapColorTo(@NonNull Color value) {
        colorBy = new ColorChannel(value);
    }

    /**
     * Maps the mark's size to a specific property.
     *
     * @param property the property used to determine mark's size
     */
    public void mapSizeTo(@NonNull IPropertyID property) {
        if (property == SpecialPropertyID.NONE) {
            sizeBy = new SizeChannel(new Vector2f(1, 1));
        } else {
            sizeBy = new SizeChannel(property);
        }
    }

    /**
     * Maps the mark's size to a specific value.
     *
     * @param value the dimension that will be used when rendering the mark
     */
    public void mapSizeTo(@NonNull Vector2f value) {
        sizeBy = new SizeChannel(value);
    }

    /**
     * Maps the mark's label to a specific property.
     *
     * @param property the property used to determine mark's label
     */
    public void mapLabelTo(@NonNull IPropertyID property) {
        if (property == SpecialPropertyID.NONE) {
            labelBy = new LabelChannel("");
        } else {
            labelBy = new LabelChannel(property);
        }
    }

    /**
     * Maps the mark's label to a specific value.
     *
     * @param value the label that will be used when rendering the mark
     */
    public void mapLabelTo(@NonNull String value) {
        labelBy = new LabelChannel(value);
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns a data item associated to this mark.
     *
     * @return the data item
     */
    public IDataItem getDataItem() {
        return item;
    }

    /**
     * Returns a label location for this mark.
     *
     * @return the label location
     */
    public Point2D getLabelLocation() {
        return labelLocation;
    }

//==============================================================================
// Object
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The two visual marks are considered to be the same if they are representing the same data {@link #item} and have
     * the same {@link #transformation}.
     */
    @Override
    public boolean equals(Object obj) {
        return CodeUtils.equalsBuilder(this, obj, () -> {
            AbstractVisualMark rhs = (AbstractVisualMark) obj;
            return new EqualsBuilder()
                    .append(this.item, rhs.item)
                    .append(this.transformation, rhs.transformation);
        });
    }

    /**
     * {@inheritDoc}
     * <p>
     * The hashcode is computed using the {@link #item} and {@link #transformation}.
     */
    @Override
    public int hashCode() {
        return new HashCodeBuilder()
                .append(this.item)
                .append(this.transformation)
                .toHashCode();

    }
}
