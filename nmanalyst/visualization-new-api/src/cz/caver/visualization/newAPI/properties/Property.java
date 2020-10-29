package cz.caver.visualization.newAPI.properties;

import cz.caver.visualization.newAPI.axis.Axis;
import cz.caver.visualization.newAPI.properties.values.PropertyValue;
import cz.caver.visualization.newAPI.color.IColorScale;
import cz.caver.visualization.newAPI.data.IDataContainer;
import cz.caver.visualization.newAPI.dataitem.IDataItem;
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
     * Constructs a new {@link Property} with a specified color scale.
     *
     * @param colorScale the color scale used for this property
     */
    public Property(@NonNull IColorScale colorScale) {
        this.colorScale = colorScale;
    }

    /**
     * Constructs a new {@link Property} with a specified name and color scale.
     *
     * @param colorScale the color scale used for this property
     * @param name       human-readable name of the property
     */
    public Property(@NonNull IColorScale colorScale, @NonNull String name) {
        this.colorScale = colorScale;
        this.name = name;
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Returns the name of the property.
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
     * Returns an identifier which was used to register this property with {@link PropertyController}.
     *
     * @return the used identifier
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

//==============================================================================
// Abstract Methods
//==============================================================================
    /**
     * Returns a default value for the property.
     *
     * @return the default value
     */
    public abstract PropertyValue getDefaultValue();

    /**
     * Returns an axis containing information about property values aggregated over data items stored in a specified
     * container.
     *
     * @param container the data container storing the data items
     * @param discrete  if {@code true} a categorical axis will be returned instead of a scalar axis
     *
     * @return the axis with the aggregated information
     */
    public abstract Axis getAxis(IDataContainer<? extends IDataItem> container, boolean discrete);
}
