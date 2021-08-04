package cz.visitlab.visualization.axis;

import com.caversoft.color.Color;
import cz.visitlab.core.math.MathUtils;
import cz.visitlab.visualization.data.IDataContainer;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.dataitem.Interval;
import cz.visitlab.visualization.gui.RenderArea;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.PropertyController;
import cz.visitlab.visualization.properties.AxisScale;
import cz.visitlab.visualization.properties.ScalarProperty;
import cz.visitlab.visualization.properties.values.PropertyValue;
import cz.visitlab.visualization.properties.values.ScalarValue;
import cz.visitlab.visualization.renderer.axis.AngularAxisTick;
import cz.visitlab.visualization.renderer.axis.AxisTick;
import cz.visitlab.visualization.renderer.axis.ScalarAxisTick;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.NonNull;

/**
 * The implementation of {@link Axis} that has an infinite number of possible
 * property values that are considered to be scalars.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ContinuousAxis extends Axis {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The current axis range.
     */
    private AxisRange range;
    /**
     * The custom axis range used e.g., for zooming into chart.
     */
    private AxisRange customRange;
    /**
     * The panning axis range used when computing the panning.
     */
    private AxisRange panningRange;
    /**
     * The axis order.
     */
    private SortingOrder order;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ContinuousAxis} for a custom property and
     * particular data container. This constructors automatically sets the axis
     * order to AxisOrder.ASCENDING.
     *
     * @param property the property associated with the axis
     * @param container the data container storing the actual data items
     *
     * @throws IllegalArgumentException if the {@code property} is not instance
     * of {@link ScalarProperty}
     */
    public ContinuousAxis(@NonNull IPropertyID property, @NonNull IDataContainer<? extends IDataItem> container) {
        this(PropertyController.getDefault().requireSpecificProperty(property, ScalarProperty.class),
                container,
                SortingOrder.ASCENDING);
    }

    /**
     * Constructs a new {@link ContinuousAxis} for a custom property and
     * particular data container. This constructor also allows to specify a
     * custom axis order.
     *
     * @param property the property associated with the axis
     * @param container the data container storing the actual data items
     * @param order the axis order
     *
     * @throws IllegalArgumentException if the {@code property} is not instance
     * of {@link ScalarProperty}
     */
    public ContinuousAxis(@NonNull IPropertyID property, @NonNull IDataContainer<? extends IDataItem> container, @NonNull SortingOrder order) {
        super(PropertyController.getDefault().requireSpecificProperty(property, ScalarProperty.class), container);
        this.order = Objects.requireNonNull(order);
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Normalize a given scalar value to a range (0,1) using the {@link #range}
     * to define the minimum and maximum values.
     *
     * @param value the value to normalize
     *
     * @return normalized value
     */
    public double getNoramlizedValue(double value) {
        if (Interval.IntervalHelper.getLengthDouble(range) == 0) {
            return 0.0;
        }
        return (value - range.getStart()) / Interval.IntervalHelper.getLengthDouble(range);
    }

    /**
     * Normalize a scalar value obtained from a specified data item to a range
     * (0,1) using the {@link #range} to define the minimum and maximum values.
     *
     * @param item the data item whose value will be normalized
     *
     * @return normalized value
     */
    public double getNoramlizedValue(@NonNull IDataItem item) {
        return getNoramlizedValue(item.getPropertyValue(property).doubleValue());
    }
//==============================================================================
// Axis
//==============================================================================

    /**
     * {@inheritDoc }
     */
    @Override
    protected void update() {
        List<? extends IDataItem> items = container.getSorted(property, SortingOrder.ASCENDING);
        if (panningRange != null) {
            range = new AxisRange(panningRange.getStart(), panningRange.getEnd());
        } else if (customRange != null) {
            range = new AxisRange(customRange.getStart(), customRange.getEnd());
        } else if (items.isEmpty()) {
            range = new AxisRange(0, 0);
        } else {
            double min = items.get(0).getPropertyValue(property).doubleValue();
            double max = items.get(items.size() - 1).getPropertyValue(property).doubleValue();
            range = new AxisRange(min, max);
        }
    }

    /**
     * {@inheritDoc }
     */
    @Override
    public double valueToJava2D(@NonNull PropertyValue value, @NonNull RenderArea area, @NonNull AxisType type, @NonNull IPropertyID sortBy) {
        AxisRange range = getRange();

        double axisMin = range.getStart();
        double axisMax = range.getEnd();

        double min = 0.0;
        double max = 0.0;
        switch (type) {
            case HORIZONTAL:
                min = area.getMinX();
                max = area.getMaxX();
                break;
            case VERTICAL:
                max = area.getMinY();
                min = area.getMaxY();
                break;
            case CIRCULAR:
                double normalized = value.doubleValue();
                if (PropertyController.getDefault().getProperty(property).getAxisScale() != AxisScale.ANGULAR) {
                    normalized = getNoramlizedValue(normalized) * MathUtils.TWO_PI;
                }
                return normalized;
            default:
                break;
        }

        if (order == SortingOrder.ASCENDING) {
            return min + ((value.doubleValue() - axisMin) / (axisMax - axisMin)) * (max - min);
        } else {
            return max - ((value.doubleValue() - axisMin) / (axisMax - axisMin)) * (max - min);
        }
    }

    @Override
    public List<AxisTick> computeTicks(@NonNull Graphics2D g2d, @NonNull RenderArea area, @NonNull AxisType type, @NonNull IPropertyID sortBy) {
        List<AxisTick> ticks = new ArrayList<>();

        int tickCount = 10;

        boolean isPropertyAngular = PropertyController.getDefault().getProperty(property).getAxisScale() == AxisScale.ANGULAR;

        AxisRange range;
        if (isPropertyAngular) {
            range = new AxisRange(0, MathUtils.TWO_PI);
        } else {
            range = getRange();
        }

        double lenght = Interval.IntervalHelper.getLengthDouble(range);
        double step = lenght / tickCount;

        ScalarValue start = new ScalarValue(range.getStart());
        ticks.add(generateAxisTick(start, area, type, sortBy, isPropertyAngular));
        for (int i = 1; i < tickCount; ++i) {
            ScalarValue value = new ScalarValue(range.getStart() + step * i);
            ticks.add(generateAxisTick(value, area, type, sortBy, isPropertyAngular));
        }
        if (!isPropertyAngular) {
            ScalarValue end = new ScalarValue(range.getEnd());
            ticks.add(generateAxisTick(end, area, type, sortBy, isPropertyAngular));
        }

        return ticks;
    }

    /**
     * A helper method that generates and returns either {@link AngularAxisTick}
     * or {@link ScalarAxisTick} depending on the value of
     * {@code isPropertyAngular} parameter.
     *
     * @param value the tick value
     * @param area the area in which the plot should be drawn
     * @param type the axis type
     * @param sortBy the property used to sort the values along the axis
     * @param generateAngular the flag that will determine whether an
     * {@link AngularAxisTick} (if {@code true}) or {@link ScalarAxisTick} (if
     * {@code false}) will be returned
     *
     * @return the generated axis tick
     */
    private AxisTick generateAxisTick(ScalarValue value, @NonNull RenderArea area, @NonNull AxisType type, @NonNull IPropertyID sortBy, boolean generateAngular) {
        if (generateAngular) {
            return new AngularAxisTick(value, valueToJava2D(value, area, type, sortBy), 0);
        } else {
            return new ScalarAxisTick(value, valueToJava2D(value, area, type, sortBy), 2);
        }
    }

    /**
     * {@inheritDoc }
     */
    @Override
    public Color getColor(@NonNull PropertyValue value) {
        return PropertyController.getDefault().getProperty(property).getColorScale().getColor(getNoramlizedValue(value.doubleValue()));
    }

    /**
     * Resets the axis range to default range computed from data.
     */
    public void resetRangeToDefault() {
        panningRange = null;
        customRange = null;
        update();
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns the current axis range. It returns [0,0] if the axis was not yet
     * initialized.
     *
     * @return the axis range
     */
    public AxisRange getRange() {
        return this.range;
    }

    /**
     * Returns the current custom set axis range. It returns [0,0] if the axis was not yet
     * initialized and the defult range in no custom range was set.
     *
     * @return the custom set axis range
     */
    public AxisRange getCustomRange() {
        if (this.customRange != null) {
            return this.customRange;
        }
        List<? extends IDataItem> items = container.getSorted(property, SortingOrder.ASCENDING);
        double min = items.get(0).getPropertyValue(property).doubleValue();
        double max = items.get(items.size() - 1).getPropertyValue(property).doubleValue();
        return new AxisRange(min, max);
    }

    /**
     * Returns the temporary axis range during panning action.
     *
     * @return the panning axis range
     */
    public AxisRange getPanningRange() {
        return this.panningRange;

    }

    /**
     * Sets the axis range to given values and overrides panning and default range.
     *
     * @param min minimal range value
     * @param max maximal range value
     */
    public void setCustomAxisRange(double min, double max) {
        panningRange = null;
        customRange = new AxisRange(min, max);
        update();
    }

     /**
     * Sets the temporary axis range during panning action.
     *
     * @param min minimal range value
     * @param max maximal range value
     */
    public void setPanningAxisRange(double min, double max) {
        panningRange = new AxisRange(min, max);
        update();
    }

}
