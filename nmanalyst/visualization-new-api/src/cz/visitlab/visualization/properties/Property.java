package cz.visitlab.visualization.properties;

import cz.visitlab.visualization.axis.Axis;
import cz.visitlab.visualization.color.IColorScale;
import cz.visitlab.visualization.data.IDataContainer;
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
     * The color scale for this property.
     */
    protected IColorScale colorScale;
    /**
     * The human-readable name of the property (can be {@code null}).
     */
    protected String name = null;
    /**
     * The axis scale that will be used for property values.
     */
    protected AxisScale scale = AxisScale.LINEAR;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link Property} with a specified color scale, name, and axis scale.
     *
     * @param colorScale the color scale that will be used for this property
     * @param name       the human-readable name of the property
     * @param axisScale  the axis scale that will be used for property values
     */
    public Property(@NonNull IColorScale colorScale, String name, @NonNull AxisScale axisScale) {
        this.colorScale = colorScale;
        this.name = name;
        this.scale = axisScale;
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Returns a name of this property.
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
     * Returns a color scale associated with this property.
     *
     * @return the color scale
     */
    public IColorScale getColorScale() {
        return this.colorScale;
    }

    /**
     * Returns a current axis scale that should be used for property values.
     *
     * @return the current axis scale
     */
    public AxisScale getAxisScale() {
        return scale;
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
