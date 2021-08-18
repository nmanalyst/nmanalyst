package cz.visitlab.visualization.properties;

import com.caversoft.color.Color;
import cz.visitlab.visualization.axis.Axis;
import cz.visitlab.visualization.color.IColorScale;
import cz.visitlab.visualization.data.IDataContainer;
import cz.visitlab.visualization.data.aggregation.EAggregationMethod;
import cz.visitlab.visualization.data.aggregation.IAggregator;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.properties.values.PropertyValue;
import lombok.NonNull;

/**
 * The abstract representation of a biochemical or any other measurable property.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class Property /*implements Comparable<Property>*/ {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The default property color.
     */
    protected Color defaultColor;
    /**
     * The color scale for this property.
     */
    protected IColorScale colorScale;
    /**
     * The human-readable name of the property (can be {@code null}).
     */
    protected String name = null;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link Property} with a specified color scale, name, and axis scale.
     *
     * @param colorScale the color scale that will be used for this property
     * @param name       the human-readable name of the property (can be {@code null})
     */
    public Property(@NonNull IColorScale colorScale, String name) {
        this.colorScale = colorScale;
        this.name = name;
        this.defaultColor = Color.randomPastel();
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns the name of this property.
     *
     * @return the property name
     */
    public String getName() {
        if (name == null) {
            return this.name = getIdentifier().toString().replace('_', ' ');
        }
        return name;
    }

    /**
     * Returns the identifier which was used to register this property with {@link PropertyController}.
     *
     * @return the property identifier
     */
    public IPropertyID getIdentifier() {
        return PropertyController.getDefault().getIdentifier(this);
    }

    /**
     * Returns the color scale associated with this property.
     *
     * @return the color scale
     */
    public IColorScale getColorScale() {
        return this.colorScale;
    }

    /**
     * Returns the default color for this property.
     *
     * @return the default color
     */
    public Color getDefaultColor() {
        return defaultColor;
    }

//==============================================================================
// Abstract Methods
//==============================================================================
    /**
     * Returns the default value for the property.
     *
     * @return the default value
     */
    public abstract PropertyValue getDefaultValue();

    /**
     * Returns the axis containing information about property values aggregated over data items stored in a specified
     * container.
     *
     * @param container the data container storing the data items
     * @param discrete  if {@code true} a categorical axis will be returned instead of a scalar axis
     *
     * @return the axis with the aggregated information
     */
    public abstract Axis getAxis(IDataContainer<? extends IDataItem> container, boolean discrete);

    /**
     * Returns the default aggregator for the specified aggregation method.
     *
     * @param method the aggregation method
     *
     * @return the aggregator
     */
    public abstract IAggregator getAggregator(EAggregationMethod method);
}
