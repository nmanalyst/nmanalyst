package cz.caver.visualization.newAPI.filter;

import cz.caver.visualization.newAPI.axis.AxisRange;
import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.newAPI.properties.values.ComposedValue;
import cz.caver.visualization.newAPI.properties.values.PropertyValue;
import lombok.NonNull;

/**
 * The property filter that can filter data items based on a range of property values.
 *
 * @author <a href="mailto:author03@nmanalyst.invalid">Katarína Furmanová</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class PropertyRangeFilter extends PropertyFilter {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The range of values recognized by this filter.
     */
    private final AxisRange range;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link PropertyRangeFilter} associated to a specific property and a range of values.
     *
     * @param property  the associated property
     * @param range     the filter range
     * @param operation the filter operation type
     */
    public PropertyRangeFilter(@NonNull IPropertyID property, @NonNull AxisRange range, @NonNull FilterOperation operation) {
        super(property, FilterType.RANGE, operation);
        this.range = range;
    }

//==============================================================================
// Filter
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * In case that the property value stored in the data item is instance of {@link ComposedValue} the filter checks if
     * at least one of the "composed" values is inside the filtered range - if so, the item is considered to be affected
     * by the filter.
     */
    @Override
    public boolean affects(@NonNull IDataItem item) {
        PropertyValue value = item.getPropertyValue(property);
        if (value instanceof ComposedValue) {
            for (PropertyValue unfolded : ((ComposedValue) value).values()) {
                if (range.contains(unfolded.doubleValue())) {
                    return true;
                }
            }
            return false;
        } else {
            return range.contains(value.doubleValue());
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean ignore(IDataItem item) {
        return !item.hasProperty(property);
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns the current range of values recognized by this filter.
     *
     * @return the property values range
     */
    public AxisRange getRange() {
        return this.range;
    }
}
