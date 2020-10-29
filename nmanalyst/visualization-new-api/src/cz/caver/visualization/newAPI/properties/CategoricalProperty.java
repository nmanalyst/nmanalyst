package cz.caver.visualization.newAPI.properties;

import cz.caver.visualization.newAPI.axis.Axis;
import cz.caver.visualization.newAPI.properties.values.PropertyValue;
import cz.caver.visualization.newAPI.axis.DiscreteAxis;
import cz.caver.visualization.newAPI.axis.ContinuousAxis;
import cz.caver.visualization.newAPI.color.DiscreteColorScale;
import cz.caver.visualization.newAPI.color.IColorScale;
import cz.caver.visualization.newAPI.data.IDataContainer;
import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.properties.values.CategoricalValue;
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
     * Constructs a new {@link Property} with a random color scale.
     */
    public CategoricalProperty() {
        super(new DiscreteColorScale());
    }

    /**
     * Constructs a new {@link CategoricalProperty} with a specified color scale.
     *
     * @param colorScale the color scale used for this property
     */
    public CategoricalProperty(@NonNull DiscreteColorScale colorScale) {
        super(colorScale);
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
