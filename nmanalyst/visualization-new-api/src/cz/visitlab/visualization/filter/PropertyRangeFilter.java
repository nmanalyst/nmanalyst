package cz.visitlab.visualization.filter;

import cz.visitlab.core.util.CodeUtils;
import cz.visitlab.visualization.axis.AxisRange;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.values.ComposedValue;
import cz.visitlab.visualization.properties.values.PropertyValue;
import lombok.NonNull;
import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;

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
        super(property, operation);
        this.range = range;
    }

//==============================================================================
// PropertyFilter / Filter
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

//==============================================================================
// Object
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The two property range filters are considered to be the same if {@link PropertyFilter#equals(Object)} returns
     * {@code true} and they represent the same {@link #range}.
     */
    @Override
    public boolean equals(Object obj) {
        return CodeUtils.equalsBuilder(this, obj, () -> {
            PropertyRangeFilter rhs = (PropertyRangeFilter) obj;
            return new EqualsBuilder()
                    .appendSuper(super.equals(obj))
                    .append(this.range, rhs.range);
        });
    }

    /**
     * {@inheritDoc}
     * <p>
     * The hashcode is computed using the {@link PropertyFilter#hashCode()} and {@link #range}.
     */
    @Override
    public int hashCode() {
        return new HashCodeBuilder()
                .appendSuper(super.hashCode())
                .append(this.range)
                .toHashCode();

    }
}
