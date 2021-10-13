package cz.visitlab.visualization.axis;

import com.caversoft.color.Color;
import cz.visitlab.visualization.data.IDataContainer;
import cz.visitlab.visualization.data.SortingRules;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.gui.RenderArea;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.PropertyController;
import cz.visitlab.visualization.properties.values.PropertyValue;
import cz.visitlab.visualization.renderer.axis.AxisTick;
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
     * Constructs a new {@link DiscreteAxis} from a different axis. Note that this can be also an instance of
     * {@link ScalarAxis} which is useful if we need to express a scalar axis in discrete manner.
     *
     * @param axis the other axis
     */
    public DiscreteAxis(@NonNull Axis axis) {
        this(axis.property, axis.container);
    }

    /**
     * Constructs a new {@link DiscreteAxis} associated with a custom property and particular data container.
     *
     * @param property  the property associated with the axis
     * @param container the data container storing the actual data items
     */
    public DiscreteAxis(@NonNull IPropertyID property, @NonNull IDataContainer<? extends IDataItem> container) {
        super(property, container);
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

        // TODO this is just a HOTFIX
        //if (value instanceof ComposedValue) {
        //    value = ((ComposedValue) value).values().iterator().next();
        //}
        int index = container.getSortedValueIndex(property, rules, value);

        switch (type) {
            case HORIZONTAL: {
                double step = area.getWidth() / (getUnsortedValues().size());
                return area.getMinX() + step * index + step / 2.f;
            }
            case VERTICAL: {
                double step = area.getHeight() / (getUnsortedValues().size());
                return area.getMinY() + step * index + step / 2.f;
            }
            case CIRCULAR: {
                double step = Math.PI * 2 / (getUnsortedValues().size());
                return step * index + step / 2.f;
            }
            default:
                break;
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

        for (PropertyValue value : getSortedValues()) {
            //if (value instanceof ComposedValue) {
            //    for(PropertyValue unfolded : ((ComposedValue) value).values()){
            //        ticks.add(new AxisTick(unfolded, valueToJava2D(unfolded, area, type, sortBy)));
            //   }
            //}else{
            ticks.add(new AxisTick(value, valueToJava2D(value, area, type, sortBy)));
            //}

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
