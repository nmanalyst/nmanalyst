package cz.caver.visualization.newAPI.gui;

import java.awt.Insets;
import java.awt.geom.Rectangle2D;
import org.jfree.ui.RectangleEdge;

/**
 * The shape defining the render area.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class RenderArea extends Rectangle2D.Double {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link RenderArea} at 0,0 with specified width and height.
     */
    public RenderArea(double width, double height) {
        this(0, 0, width, height);
    }

    /**
     * Constructs a new {@link RenderArea} based on another instance.
     *
     * @param other the other render area instance
     */
    public RenderArea(RenderArea other) {
        this(other.x, other.y, other.width, other.height);
    }

    /**
     * Constructs a new {@link RenderArea} from specified coordinates.
     */
    public RenderArea(double x, double y, double width, double height) {
        super(x, y, width, height);
    }

    /**
     * Constructs a new {@link RenderArea} on the edge of another area.
     *
     * @param other the other area
     * @param size  the size (width or height of the area)
     * @param edge  the edge where to create the area
     */
    public RenderArea(RenderArea other, double size, RenderAreaEdge edge) {
        switch (edge) {
            case TOP:
                setFrame(other.getMinX(), other.getMinY(), other.getWidth(), size);
                break;
            case BOTTOM:
                setFrame(other.getMinX(), other.getMaxY() - size, other.getWidth(), size);
                break;
            case LEFT:
                setFrame(other.getMinX(), other.getMinY(), size, other.getHeight());
                break;
            case RIGHT:
                setFrame(other.getMaxX() - size, other.getMinY(), size, other.getHeight());
                break;

        }
    }

    //==============================================================================
    // Methods
    //==============================================================================
    /**
     * Returns the X coordinate of the upper-left corner of the render area rounded to the nearest integer.
     */
    public int getXInt() {
        return (int) Math.round(x);
    }

    /*
     * Returns the Y coordinate of the upper-left corner of the render area rounded to the nearest integer.
     */
    public int getYInt() {
        return (int) Math.round(y);
    }

    /**
     * Returns the height of the render area rounded to the nearest integer.
     */
    public int getWidthInt() {
        return (int) Math.round(width);
    }

    /**
     * Returns the width of the render area rounded to the nearest integer.
     */
    public int getHeightInt() {
        return (int) Math.round(height);
    }

    /**
     * Returns the largest X coordinate of the render area rounded to the nearest integer.
     *
     * @return the largest X coordinate of the render area
     */
    public int getMinXInt() {
        return (int) Math.round(getMinX());
    }

    /**
     * Returns the largest X coordinate of the render area rounded to the nearest integer.
     *
     * @return the largest X coordinate of the render area
     */
    public int getMaxXInt() {
        return (int) Math.round(getMaxX());
    }

    /**
     * Returns the smallest Y coordinate of the render area rounded to the nearest integer.
     *
     * @return the smallest Y coordinate of the render area
     */
    public int getMinYInt() {
        return (int) Math.round(getMinY());
    }

    /**
     * Returns the largest Y coordinate of the render area rounded to the nearest integer.
     *
     * @return the largest Y coordinate of the render area
     */
    public int getMaxYInt() {
        return (int) Math.round(getMaxY());
    }

    /**
     * Returns the X coordinate of the center of the render area rounded to the nearest integer.
     *
     * @return the largest X coordinate of the center of the render area
     */
    public int getCenterXInt() {
        return (int) Math.round(getCenterX());
    }

    /**
     * Returns the Y coordinate of the center of the render area rounded to the nearest integer.
     *
     * @return the largest Y coordinate of the center of the render area
     */
    public int getCenterYInt() {
        return (int) Math.round(getCenterY());
    }

    /**
     * Shrinks the area on a specified edge.
     *
     * @param space the space by which the area will be shrinked
     * @param edge  the edge on which the area will be shrinked
     *
     * @return this area allowing method chaining
     */
    public RenderArea shrink(double space, RenderAreaEdge edge) {
        switch (edge) {
            case TOP:
                setFrame(getMinX() + space, getMinY(), getWidth(), getHeight() - space);
                break;
            case BOTTOM:
                setFrame(getMinX(), getMinY(), getWidth(), getHeight() - space);
                break;
            case LEFT:
                setFrame(getMinX() + space, getMinY(), getWidth() - space, getHeight());
                break;
            case RIGHT:
                setFrame(getMinX(), getMinY(), getWidth() - space, getHeight());
                break;
        }
        return this;
    }

    /**
     * Shrinks the area by specified insets.
     *
     * @param insets the insets to apply
     *
     * @return this area allowing method chaining
     */
    public RenderArea shrink(Insets insets) {
        this.setFrame(
                this.getMinX() + insets.left,
                this.getMinY() + insets.top,
                this.width - insets.left - insets.right,
                this.height - insets.top - insets.bottom);
        return this;
    }

    /**
     * Enlarges the area by specified insets.
     *
     * @param insets the insets to apply
     *
     * @return this area allowing method chaining
     */
    public RenderArea enlarge(Insets insets) {
        this.setFrame(
                this.getMinX() - insets.left,
                this.getMinY() - insets.top,
                this.width + insets.left + insets.right,
                this.height + insets.top + insets.bottom);
        return this;
    }

    /**
     * Ensures that the are has a minimum width and height.
     *
     * @param width  the minimum width
     * @param height the minimum height
     *
     * @return this area allowing method chaining
     */
    public RenderArea ensureAtLeast(double width, double height) {
        ensureWidthAtLeast(width);
        ensureHeightAtLeast(height);
        return this;
    }

    /**
     * Ensures that the are has a minimum width.
     *
     * @param width the minimum width
     *
     * @return this area allowing method chaining
     */
    public RenderArea ensureWidthAtLeast(double width) {
        if (this.width < width) {
            this.width = width;
        }
        return this;
    }

    /**
     * Ensures that the are has a minimum height.
     *
     * @param height the minimum height
     *
     * @return this area allowing method chaining
     */
    public RenderArea ensureHeightAtLeast(double height) {
        if (this.height < height) {
            this.height = height;
        }
        return this;
    }

}
