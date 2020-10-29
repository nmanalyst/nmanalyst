package cz.caver.visualization.newAPI.axis;

import com.caversoft.color.Color;
import cz.caver.visualization.newAPI.data.IDataContainer;
import cz.caver.visualization.newAPI.data.SortingRules;
import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.gui.RenderArea;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.newAPI.properties.PropertyController;
import cz.caver.visualization.newAPI.properties.values.PropertyValue;
import cz.caver.visualization.newAPI.renderer.axis.AxisTick;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;
import lombok.NonNull;

/**
 * The implementation of {@link Axis} that has a finite number of evenly spaced values. This axis supports any type of
 * property values but it works with them internally using string representation.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class DiscreteAxis extends Axis {

//==============================================================================
// Variables
//==============================================================================
//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link DiscreteAxis} associated with a custom property and particular data container.
     *
     * @param property  the property associated with the axis
     * @param container the data container storing the actual data items
     */
    public DiscreteAxis(@NonNull IPropertyID property, @NonNull IDataContainer<? extends IDataItem> container) {
        super(property, container);
    }

    /**
     * Constructs a new {@link DiscreteAxis} from a different axis. Note that this can be also an instance of
     * {@link ScalarAxis} which is useful if we need to express a scalar axis in discrete manner.
     *
     * @param property the other axis
     */
    public DiscreteAxis(@NonNull Axis axis) {
        super(axis.property, axis.container);
    }

//==============================================================================
// Axis
//==============================================================================
    /**
     * {@inheritDoc }
     */
    @Override
    protected void update() {
        // no need to do anything
    }

    /**
     * {@inheritDoc }
     */
    @Override
    public double valueToJava2D(@NonNull PropertyValue value, @NonNull RenderArea area, @NonNull AxisType type, @NonNull IPropertyID sortBy) {
        SortingRules rules = new SortingRules(sortBy, SortingOrder.ASCENDING);
        if (sortBy != property) {
            rules.put(property, SortingOrder.ASCENDING);
        }

        int index = container.getSortedValueIndex(property, rules, value);

        if (type == AxisType.HORIZONTAL) {
            double step = area.getWidth() / (getValues().size());
            return area.getMinX() + step * index + step / 2.f;
        } else if (type == AxisType.VERTICAL) {
            double step = area.getHeight() / (getValues().size());
            return area.getMinY() + step * index + step / 2.f;
        } else if (type == AxisType.CIRCULAR) {
            double step = Math.PI * 2 / (getValues().size());
            return step * index + step / 2.f;
        }
        return 0;
    }

    /**
     * {@inheritDoc }
     */
    @Override
    public List<AxisTick> computeTicks(@NonNull Graphics2D g2d,
            @NonNull RenderArea area,
            @NonNull AxisType type,
            @NonNull IPropertyID sortBy) {
        List<AxisTick> ticks = new ArrayList<>();

        for (PropertyValue value : getValues()) {
            ticks.add(new AxisTick(value, valueToJava2D(value, area, type, sortBy)));
        }
        return ticks;
    }

    /**
     * {@inheritDoc }
     */
    @Override
    public Color getColor(@NonNull PropertyValue value) {
        return PropertyController.getDefault().getProperty(property).getColorScale().getColor(value);
    }
}
