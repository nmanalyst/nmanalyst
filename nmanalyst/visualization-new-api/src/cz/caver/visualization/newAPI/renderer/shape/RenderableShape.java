package cz.caver.visualization.newAPI.renderer.shape;

import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import lombok.NonNull;

/**
 * A {@link RenderableShape} is a basic building block for visual marks consisting of Java2D shape.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class RenderableShape {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The actual Java2D shape.
     */
    protected Shape shape;
    /**
     * The actual Java2D shape after transformation into the screen space.
     */
    protected Shape transformed;
    /**
     * The style that will be used when painting this shape.
     */
    protected RenderStyle style;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link Renderable2DShape} for specific shape. The constructor also allows to define the style
     *
     *
     * that will be used when painting this shape.
     *
     * @param shape     the Java2D shape
     * @param transform the transformation that should be applied to the shape
     * @param style     the render style
     */
    public RenderableShape(@NonNull Shape shape, @NonNull RenderStyle style) {
        this.shape = shape;
        this.transformed = shape;
        this.style = style;
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Paints this shape into a graphics context. The method requires an expected transformation of the shape to
     * generate the correct collision.
     *
     * @param g2d       the graphics context used for painting
     * @param transform the transformation of the painted shape
     *
     * @throws UnsupportedOperationException if the current render style is not supported
     */
    public void paint(@NonNull Graphics2D g2d, AffineTransform transform) {
        transformed = transform.createTransformedShape(shape);
        switch (style) {
            case FILL:
                g2d.fill(shape);
                break;
            case DRAW:
                g2d.draw(shape);
                break;
            case FILL_WITH_OUTLINE:
                g2d.fill(shape);
                g2d.draw(shape);
                break;
            default:
                throw new UnsupportedOperationException("Unrecognized render style (" + style + ").");
        }
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns the actual Java2D shape that is represented by this object.
     *
     * @return Java2D shape
     */
    public Shape getShape() {
        return shape;
    }

    /**
     * Returns the transformed Java2D shape that is represented by this object.
     *
     * @return Java2D shape
     */
    public Shape getTransformed() {
        return transformed;
    }

}
