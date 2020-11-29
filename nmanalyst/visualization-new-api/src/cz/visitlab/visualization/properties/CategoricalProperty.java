package cz.visitlab.visualization.properties;

import cz.visitlab.visualization.axis.Axis;
import cz.visitlab.visualization.axis.DiscreteAxis;
import cz.visitlab.visualization.color.DiscreteColorScale;
import cz.visitlab.visualization.color.IColorScale;
import cz.visitlab.visualization.data.IDataContainer;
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
        super(colorScale, null, AxisScale.LINEAR);
    }

    /**
     * Constructs a new {@link CategoricalProperty} with a specified color scale and name.
     *
     * @param colorScale the color scale used for this property
     * @param name       human-readable name of the property
     */
    public CategoricalProperty(IColorScale colorScale, String name) {
        this(colorScale, name, AxisScale.LINEAR);
    }

    /**
     * Constructs a new {@link CategoricalProperty} with a specified color scale and axis scale.
     *
     * @param colorScale the color scale used for this property
     * @param axisScale  the scale that will be used for property values
     */
    public CategoricalProperty(IColorScale colorScale, AxisScale axisScale) {
        this(colorScale, null, axisScale);
    }

    /**
     * Constructs a new {@link CategoricalProperty} with a specified color scale, name, and axis scale.
     *
     * @param colorScale the color scale that will be used for this property
     * @param name       the human-readable name of the property
     * @param axisScale  the scale that will be used for property values
     */
    public CategoricalProperty(IColorScale colorScale, String name, AxisScale axisScale) {
        super(colorScale, name, axisScale);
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
}
