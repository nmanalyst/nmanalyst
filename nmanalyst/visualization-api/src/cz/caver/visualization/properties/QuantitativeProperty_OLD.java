package cz.caver.visualization.properties;

import com.caversoft.color.Color;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.geom.Rectangle2D;
import java.text.DecimalFormat;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.axis.NumberTickUnit;
import org.jfree.chart.title.PaintScaleLegend;
import org.jfree.data.Range;
import org.jfree.ui.RectangleEdge;
import cz.caver.visualization.ColorScale;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.visitlab.core.assertion.Assert;
import java.awt.Font;

/**
 * The base class for all properties that can be measured using the double
 * primitive.
 *
 * @param <T> the type of data items on which the property can be defined
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class QuantitativeProperty_OLD<T extends IDataItem_OLD> extends GenericProperty {

    /**
     * The base color scale used to generate actual color scales for rendering.
     */
    private final ColorScale baseColorScale;

    /**
     * Constructs a 2-colored, non-cacheable quantitative property with random
     * colors.
     *
     * @throws IllegalArgumentException if any of the parameters is {@code null}
     */
    public QuantitativeProperty_OLD() {
        this(
                Color.randomBright(),
                null,
                Color.randomBright(),
                false
        );
    }

    /**
     * Constructs a 2-colored, non-cacheable quantitative property.
     *
     * @param lowerBoundColor the color for minimum value that this property can
     * acquire
     * @param upperBoundColor the color for maximum value that this property can
     * acquire
     * @throws IllegalArgumentException if any of the parameters is {@code null}
     */
    public QuantitativeProperty_OLD(Color lowerBoundColor, Color upperBoundColor) {
        this(
                 Assert.nonNullArgument(lowerBoundColor, "lowerBoundColor"),
                null,
                 Assert.nonNullArgument(upperBoundColor, "upperBoundColor"),
                false
        );
    }

    /**
     * Constructs a 2-colored quantitative property.
     *
     * @param lowerBoundColor the color for minimum value that this property can
     * acquire
     * @param upperBoundColor the color for maximum value that this property can
     * acquire
     * @param cacheable the flag determining whether the property value should
     * be cached in data item after the first access
     * @throws IllegalArgumentException if any of the parameters except
     * {@code neutral} is {@code null}
     */
    public QuantitativeProperty_OLD(Color lowerBoundColor, Color upperBoundColor, boolean cacheable) {
        this(
                 Assert.nonNullArgument(lowerBoundColor, "lowerBoundColor"),
                null,
                 Assert.nonNullArgument(upperBoundColor, "upperBoundColor"),
                cacheable
        );
    }

    /**
     * Constructs a 3-colored, non-cacheable quantitative property.
     *
     * @param lowerBoundColor the color for minimum value that this property can
     * acquire
     * @param upperBoundColor the color for maximum value that this property can
     * acquire
     * @param neutralColor the color for the neutral value of this property
     * @throws IllegalArgumentException if any of the parameters except
     * {@code neutral} is {@code null}
     */
    public QuantitativeProperty_OLD(Color lowerBoundColor, Color neutralColor, Color upperBoundColor) {
        this(
                 Assert.nonNullArgument(lowerBoundColor, "lowerBoundColor"),
                 Assert.nonNullArgument(neutralColor, "neutralColor"),
                 Assert.nonNullArgument(upperBoundColor, "upperBoundColor"),
                false);
    }

    /**
     * Constructs a 3-colored quantitative property.
     *
     * @param lowerBoundColor the color for minimum value that this property can
     * acquire
     * @param upperBoundColor the color for maximum value that this property can
     * acquire
     * @param neutralColor the color for the neutral value of this property
     * @param cacheable the flag determining whether the property value should
     * be cached in data item after the first access
     * @throws IllegalArgumentException if any of the parameters except
     * {@code neutral} is {@code null}
     */
    public QuantitativeProperty_OLD(Color lowerBoundColor, Color neutralColor, Color upperBoundColor, boolean cacheable) {
        super(cacheable);
        this.baseColorScale = new ColorScale(0f, 1f,  Assert.nonNullArgument(lowerBoundColor, "lowerBoundColor"), neutralColor,  Assert.nonNullArgument(upperBoundColor, "upperBoundColor"));
    }

    /**
     * {@inheritDoc}
     * <p>
     * Internally calls
     * {@link #drawLegend(Graphics2D, RectangleEdge, Rectangle2D, Range)} that
     * uses the range obtained from a given dataset
     *
     * @throws IllegalArgumentException if any of the parameters is {@code null}
     */
    @Override
    @Deprecated
    public void drawLegend(Graphics2D g2d, RectangleEdge direction, Rectangle2D area, IDataset<? extends IDataItem_OLD> dataset) {

         Assert.nonNullArgument(g2d, "g2d");
         Assert.nonNullArgument(direction, "direction");
         Assert.nonNullArgument(area, "area");
         Assert.nonNullArgument(dataset, "dataset");

        Range range = dataset.getPropertyValuesRange(this, true);
        drawLegend(g2d, direction, area, range);
    }

    /**
     * Draws a legend for this property in a specified {@code Graphics2D}
     * context and inside a specified area. The legend color scale is compute
     * w.r.t. a specified range (if possible) and the position is identified
     * using {@link RectangleEdge}.
     *
     * @param g2d the Graphics2D context into which the legend should be
     * rendered
     * @param direction the direction of drawing the legend
     * @param area the area where to render the legend
     * @param range the axis range
     *
     * @throws IllegalArgumentException if any of the parameters is {@code null}
     */
    @Deprecated
    public void drawLegend(Graphics2D g2d, RectangleEdge direction, Rectangle2D area, Range range) {
         Assert.nonNullArgument(g2d, "g2d");
         Assert.nonNullArgument(direction, "direction");
         Assert.nonNullArgument(area, "area");
         Assert.nonNullArgument(range, "range");

        DecimalFormat formater = new DecimalFormat();
        formater.setMaximumFractionDigits(1);
        formater.setMinimumFractionDigits(1);

        NumberAxis axis = this.getAxis(range);
        axis.setLabelFont(axis.getLabelFont().deriveFont(20f));
        axis.setTickLabelFont(axis.getTickLabelFont().deriveFont(20f));
        axis.setNumberFormatOverride(formater);
        if (range.getLength() == 0) {
            axis.setTickUnit(new NumberTickUnit(range.getLength()));
        }
        //axis.setTickUnit(new NumberTickUnit(0.1));

        PaintScaleLegend legend = new PaintScaleLegend(this.getColorScale(range), axis);
        legend.setPosition(direction);
        legend.draw(g2d, area);
    }

    /**
     * Returns a color scale representing this property. The color scale is
     * normalized to a given value range.
     *
     * @param range the range of values for the color scale
     * @return the new color scale
     */
    private ColorScale getColorScale(Range range) {
        return new ColorScale(range.getLowerBound(), range.getUpperBound(), baseColorScale.getLowerBoundColor(), baseColorScale.getNeutralColor(), baseColorScale.getUpperBoundColor());
    }

    /**
     * Returns a color representing a given property value. The color scale is
     * normalized to a given range.
     *
     * @param value the property value
     * @param range the range of values for the color scale
     * @return the color representing the property value
     */
    public Paint getColor(double value, Range range) {
        baseColorScale.setLowerBound(range.getLowerBound());
        baseColorScale.setUpperBound(range.getUpperBound());
        return baseColorScale.getPaint(value);
    }

    /**
     * Computes a value of this property for a specified data item.
     *
     * @param item the data item for which the property value is requested
     * @return the property value
     */
    /**
     * Sets the new neutral value for this property.
     *
     * @param value the new neutral value
     */
    public void setNeutralValue(double value) {
        baseColorScale.setNeutralValue(value);
    }

    /**
     * Computes the value of this property for the specified item.
     *
     * @param item the item for which the property value should be computed
     * @return the computed value
     */
    public abstract double computeValue(T item);

}
