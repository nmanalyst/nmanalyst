package cz.caver.visualization.newAPI.properties;

import com.caversoft.color.Color;
import cz.caver.visualization.newAPI.axis.Axis;
import cz.caver.visualization.newAPI.axis.ContinuousAxis;
import cz.caver.visualization.newAPI.axis.DiscreteAxis;
import cz.caver.visualization.newAPI.color.ContinuousColorScale;
import cz.caver.visualization.newAPI.color.IColorScale;
import cz.caver.visualization.newAPI.data.IDataContainer;
import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.properties.values.PropertyValue;
import cz.caver.visualization.newAPI.properties.values.ScalarValue;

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
    public ScalarProperty(IColorScale colorScale) {
        super(colorScale);
    }

    /**
     * Constructs a new {@link ScalarProperty} with a specified name and color scale.
     *
     * @param colorScale the color scale used for this property
     * @param name       human-readable name of the property
     */
    public ScalarProperty(IColorScale colorScale, String name) {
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
}
