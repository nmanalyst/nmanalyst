package cz.caver.visualization;

import com.caversoft.color.Color;
import cz.visitlab.core.assertion.Assert;
import java.awt.Paint;
import org.jfree.chart.renderer.PaintScale;

/**
 * A basic implementation of a color scale defined by up to three colors.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ColorScale implements PaintScale {

    /**
     * The lower bound value.
     */
    private double lowerBoundValue;
    /**
     * The upper bound value.
     */
    private double upperBoundValue;
    /**
     * The color corresponding to the lower bound value
     */
    private Color lowerBoundColor;
    /**
     * The color corresponding to the upper bound value
     */
    private Color upperBoundColor;
    /**
     * The color corresponding to the the neutral value
     */
    private Color neutralColor;
    /**
     * The neutral value.
     */
    private double neutralValue;
    /**
     * The color of an active contour - this is used for MoleCollar
     *
     * @TODO Move this to the MoleCollarController.
     */
    private Color activeContourColor;

    /**
     * Constructs a color scale with two colors.
     *
     * @param lowerBound the lower bound of this scale
     * @param upperBound the upper bound of this scale
     * @param lowerBoundColor the color corresponding to the lower bound
     * @param upperBoundColor the color corresponding to the upper bound
     * @exception IllegalArgumentException if {@code lowerBoundColor} or
     * {@code upperBoundColor} is {@code null}
     */
    public ColorScale(double lowerBound, double upperBound, Color lowerBoundColor, Color upperBoundColor) {
        this(lowerBound, upperBound,  Assert.nonNullArgument(lowerBoundColor, "lowerBoundColor"), null,  Assert.nonNullArgument(upperBoundColor, "upperBoundColor"));
    }

    /**
     * Constructs a color scale with three colors. In case that lower and upper
     * bounds are the same, the color scale will be shifted by a small epsilon
     * in order to prevent issues with legends.
     *
     * @param lowerBound the lower bound of this scale
     * @param upperBound the upper bound of this scale
     * @param neutralColor the color corresponding to the neutral value
     * @param lowerBoundColor the color corresponding to the lower bound
     * @param upperBoundColor the color corresponding to the upper bound
     * @ if {@code neutralColor} or {@code upperBoundColor} is {@code null}
     * @ if {@code lowerBound} is greater then {@code upperBound}
     */
    public ColorScale(double lowerBound, double upperBound, Color lowerBoundColor, Color neutralColor, Color upperBoundColor) {
        if (lowerBound > upperBound) {
            throw new IllegalArgumentException("Requires lowerBound <= upperBound.");
        }
        if (lowerBound == upperBound) {
            lowerBound -= 0.00001;
            upperBound += 0.00001;
        }
        this.lowerBoundValue = lowerBound;
        this.upperBoundValue = upperBound;
        this.lowerBoundColor =  Assert.nonNullArgument(lowerBoundColor, "lowerBoundColor");
        this.neutralColor = neutralColor;
        this.upperBoundColor =  Assert.nonNullArgument(upperBoundColor, "upperBoundColor");
    }

    /**
     * Returns an opaque color for the specified value on the scale.
     *
     * @param value the value on the scale
     * @return the color corresponding to the given {@code value}
     * @exception IllegalArgumentException if {@code value} is out of valid
     * range
     */
    @Override
    public Paint getPaint(double value) {
        if (value < lowerBoundValue || value > upperBoundValue) {
            //throw new IllegalArgumentException("The value " + value + " is out of range [" + lowerBoundValue + " - " + upperBoundValue + "].");
            return Color.DEFAULT_COLOR.toColor();
        }

        if (neutralColor != null) {
            // three colors
            if (value > neutralValue) {
                value = (value - neutralValue) / Math.abs(upperBoundValue - neutralValue);
                return Color.interpolate(neutralColor, upperBoundColor, (float) value).toColor();
            } else if (value < neutralValue) {
                value = (value - lowerBoundValue) / Math.abs(neutralValue - lowerBoundValue);
                return Color.interpolate(lowerBoundColor, neutralColor, (float) value).toColor();
            } else {
                return neutralColor.toColor();
            }
        } else {
            // two colors
            if (lowerBoundValue == upperBoundValue) {
                value = 0f;
            } else {
                value = (value - lowerBoundValue) / (upperBoundValue - lowerBoundValue);
            }
            return Color.interpolate(lowerBoundColor, upperBoundColor, (float) value)/*.add(0, 0, 0, -1 + alpha)*/.toColor();
        }
    }

    /**
     * Returns the current active contour color.
     *
     * @return the active contour color
     */
    public Color getActiveContourColor() {
        return activeContourColor;
    }

    /**
     * Sets a new active contour color.
     *
     * @param color the new active contour color.
     */
    public void setActiveContourColor(Color color) {
        activeContourColor =  Assert.nonNullArgument(color, "color");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getLowerBound() {
        return this.lowerBoundValue;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getUpperBound() {
        return this.upperBoundValue;
    }

    /**
     * Sets a lower bound for the scale.
     *
     * @param lowerBound the new value to be set
     */
    public void setLowerBound(double lowerBound) {
        this.lowerBoundValue = lowerBound;
    }

    /**
     * Sets a upper bound for the scale.
     *
     * @param upperBound the new value to be set
     */
    public void setUpperBound(double upperBound) {
        this.upperBoundValue = upperBound;
    }

    /**
     *
     * @param neutralValue
     */
    public void setNeutralValue(double neutralValue) {
        this.neutralValue = neutralValue;
    }

    public double getNeutralValue() {
        return neutralValue;
    }
    
    /**
     * Returns a color corresponding to the lower bound value.
     *
     * @return the color corresponding to the lower bound value
     */
    public Color getLowerBoundColor() {
        return lowerBoundColor;
    }

    /**
     * Returns a color corresponding to the neutral value.
     *
     * @return the color corresponding to the neutral (neutral) value
     */
    public Color getNeutralColor() {
        return neutralColor;
    }

    /**
     * Returns a color corresponding to the upper bound value.
     *
     * @return the color corresponding to the upper bound value
     */
    public Color getUpperBoundColor() {
        return upperBoundColor;
    }
}
