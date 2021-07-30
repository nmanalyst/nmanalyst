package cz.visitlab.visualization.filter;

import cz.visitlab.core.util.CodeUtils;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.values.ComposedValue;
import cz.visitlab.visualization.properties.values.PropertyValue;
import java.util.Collections;
import java.util.Set;
import lombok.NonNull;
import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;

/**
 * The property filter that can filter data items based on a particular set of property values.
 *
 * @author <a href="mailto:author03@nmanalyst.invalid">Katarína Furmanová</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class PropertyValuesFilter extends PropertyFilter {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The set of property values associated with this filter.
     */
    private final Set<PropertyValue> values;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link PropertyValuesFilter} associated to a specific property and a single value.
     *
     * @param property  the associated property
     * @param value     the filter value
     * @param operation the filter operation type
     */
    public PropertyValuesFilter(@NonNull IPropertyID property, @NonNull PropertyValue value, @NonNull FilterOperation operation) {
        this(property, Collections.singleton(value), operation);
    }

    /**
     * Constructs a new {@link PropertyValuesFilter} associated to a specific property and a set of values.
     *
     * @param property  the associated property
     * @param values    the filter values
     * @param operation the filter operation type
     */
    public PropertyValuesFilter(@NonNull IPropertyID property, @NonNull Set<PropertyValue> values, @NonNull FilterOperation operation) {
        super(property, operation);
        this.values = values;
    }

//==============================================================================
// PropertyFilter / Filter
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * In case that the property value stored in the data item is instance of {@link ComposedValue} the filter checks if
     * at least one of the values is in the defined set - if so, the item is considered to be affected by the filter.
     */
    @Override
    public boolean affects(@NonNull IDataItem item) {
        PropertyValue value = item.getPropertyValue(property);
        if (value instanceof ComposedValue) {
            for (PropertyValue unfolded : ((ComposedValue) value).values()) {
                if (values.contains(unfolded)) {
                    return true;
                }
            }
            return false;
        } else {
            return values.contains(value);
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
     * Returns all property values recognized by this filter.
     *
     * @return the property values
     */
    public Set<PropertyValue> getValues() {
        return this.values;
    }

//==============================================================================
// Object
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The two property values filters are considered to be the same if {@link PropertyFilter#equals(Object)} returns
     * {@code true} and they represent the same {@link #values}.
     */
    @Override
    public boolean equals(Object obj) {
        return CodeUtils.equalsBuilder(this, obj, () -> {
            PropertyValuesFilter rhs = (PropertyValuesFilter) obj;
            return new EqualsBuilder()
                    .appendSuper(super.equals(obj))
                    .append(this.values, rhs.values);
        });
    }

    /**
     * {@inheritDoc}
     * <p>
     * The hashcode is computed using the {@link PropertyFilter#hashCode()} and {@link #values}.
     */
    @Override
    public int hashCode() {
        return new HashCodeBuilder()
                .appendSuper(super.hashCode())
                .append(this.values)
                .toHashCode();

    }

}
