package cz.visitlab.visualization.properties;

import cz.visitlab.visualization.axis.Axis;
import cz.visitlab.visualization.axis.DiscreteAxis;
import cz.visitlab.visualization.color.DiscreteColorScale;
import cz.visitlab.visualization.color.IColorScale;
import cz.visitlab.visualization.data.IDataContainer;
import cz.visitlab.visualization.data.aggregation.AngularMeanAggregator;
import cz.visitlab.visualization.data.aggregation.DefaultCategoricalAggregator;
import cz.visitlab.visualization.data.aggregation.EAggregationMethod;
import cz.visitlab.visualization.data.aggregation.IAggregator;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.properties.values.CategoricalValue;
import cz.visitlab.visualization.properties.values.PropertyValue;
import lombok.NonNull;

/**
 * The base class for all properties that can take one of a limited number of possible values.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class CategoricalProperty extends Property {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link CategoricalProperty} with a random color scale.
     */
    public CategoricalProperty() {
        this(new DiscreteColorScale());
    }

    /**
     * Constructs a new {@link CategoricalProperty} with a specified color scale.
     *
     * @param colorScale the color scale used for this property
     */
    public CategoricalProperty(@NonNull DiscreteColorScale colorScale) {
        super(colorScale, null);
    }

    /**
     * Constructs a new {@link CategoricalProperty} with a specified color scale and name.
     *
     * @param colorScale the color scale used for this property
     * @param name       human-readable name of the property
     */
    public CategoricalProperty(IColorScale colorScale, String name) {
        super(colorScale, name);
    }

//==============================================================================
// Property
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public PropertyValue getDefaultValue() {
        return new CategoricalValue("UNKNOWN");
    }

    /**
     * {@inheritDoc}
     * <p>
     * This method always returns an instance of {@link DiscreteAxis} as it cannot generate continuous axis.
     */
    @Override
    public Axis getAxis(IDataContainer<? extends IDataItem> container, boolean discrete) {
        return new DiscreteAxis(getIdentifier(), container);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public IAggregator getAggregator(EAggregationMethod method) {
        switch (method) {
            default:
                return new DefaultCategoricalAggregator();
        }
    }
}
