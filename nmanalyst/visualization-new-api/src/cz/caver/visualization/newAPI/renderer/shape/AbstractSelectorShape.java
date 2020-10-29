package cz.caver.visualization.newAPI.renderer.shape;

import cz.caver.visualization.newAPI.DefaultColors;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Point2D;
import lombok.NonNull;

/**
 * A common base class for all selection shapes.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class AbstractSelectorShape {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The start point of a user-defined selection.
     */
    protected Point2D start;
    /**
     * The end point of a user-defined selection.
     */
    protected Point2D end;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AbstractSelectionShape} from starting and ending points.
     *
     * @param start the start point of a user-defined selection
     * @param end   the end point of a user-defined selection
     */
    public AbstractSelectorShape(@NonNull Point2D start, @NonNull Point2D end) {
        this.start = start;
        this.end = end;
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Renders this shape into a specified {@code Graphics2D} context.
     *
     * @param g2d the context in which the shape should be rendered
     */
    public void paint(@NonNull Graphics2D g2d) {
        g2d.setColor(DefaultColors.SELECTOR_SHAPE.toColor());
        g2d.fill(getShape());
    }

//==============================================================================
// Abstract Methods
//==============================================================================
    /**
     * Returns a Java2D shape representing this selection shape.
     *
     * @return the Java2D shape
     */
    public abstract Shape getShape();

//==============================================================================
// Getters & Setters
//==============================================================================    
    /**
     * Returns the start point of a user-defined selection.
     *
     * @return the start point of a user-defined selection
     */
    public Point2D getStart() {
        return start;
    }

    /**
     * Returns the end point of a user-defined selection.
     *
     * @return the end point of a user-defined selection
     */
    public Point2D getEnd() {
        return end;
    }
}
