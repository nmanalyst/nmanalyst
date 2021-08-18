package cz.visitlab.visualization.properties;

import com.caversoft.color.Color;
import cz.visitlab.visualization.axis.Axis;
import cz.visitlab.visualization.axis.ContinuousAxis;
import cz.visitlab.visualization.axis.DiscreteAxis;
import cz.visitlab.visualization.color.ContinuousColorScale;
import cz.visitlab.visualization.color.IColorScale;
import cz.visitlab.visualization.data.IDataContainer;
import cz.visitlab.visualization.data.aggregation.EAggregationMethod;
import cz.visitlab.visualization.data.aggregation.IAggregator;
import cz.visitlab.visualization.data.aggregation.MeanAggregator;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.properties.values.PropertyValue;
import cz.visitlab.visualization.properties.values.ScalarValue;
import lombok.NonNull;

/**
 * The base class for all properties that can be measured using scalar values.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ScalarProperty extends Property {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ScalarProperty} with a random color scale.
     */
    public ScalarProperty() {
        this(new ContinuousColorScale(Color.randomBright(), Color.randomBright()));
    }

    /**
     * Constructs a new {@link ScalarProperty} with a specified color scale.
     *
     * @param colorScale the color scale used for this property
     */
    public ScalarProperty(@NonNull IColorScale colorScale) {
        this(colorScale, null);
    }

    /**
     * Constructs a new {@link ScalarProperty} with a specified color scale and name.
     *
     * @param colorScale the color scale used for this property
     * @param name       human-readable name of the property
     */
    public ScalarProperty(@NonNull IColorScale colorScale, String name) {
        super(colorScale, name);
    }

//==============================================================================
// Property
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The default value for scalar properties is 0.0;
     */
    @Override
    public PropertyValue getDefaultValue() {
        return new ScalarValue(0.0);
    }

    /**
     * {@inheritDoc}
     * <p>
     * This method returns an instance of {@link DiscreteAxis} if {@code discrete} is {@code true}; otherwise it returns
     * an instance of {@link ContinuousAxis}.
     */
    @Override
    public Axis getAxis(IDataContainer<? extends IDataItem> container, boolean discrete) {
        if (discrete) {
            return new DiscreteAxis(getIdentifier(), container);
        } else {
            return new ContinuousAxis(getIdentifier(), container);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public IAggregator getAggregator(EAggregationMethod method) {
        switch (method) {
            case MEAN:
                return new MeanAggregator();
            default:
                throw new UnsupportedOperationException("The aggregation method ('" + method + "') is not yet supported.");
        }
    }
}
