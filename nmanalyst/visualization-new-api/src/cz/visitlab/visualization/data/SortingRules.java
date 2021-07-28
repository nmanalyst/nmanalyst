package cz.visitlab.visualization.data;

import cz.visitlab.core.util.CodeUtils;
import cz.visitlab.visualization.axis.SortingOrder;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.values.PropertyValue;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import lombok.NonNull;
import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;

/**
 * A convenience class that defines sorting rules for data items.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class SortingRules {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The map defining the sorting order for each property.
     */
    LinkedHashMap<IPropertyID, SortingOrder> orders = new LinkedHashMap<>();
    /**
     * The filter property value that the data item has to take in order to be included in the sorted result.
     */
    PropertyValue value = null;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link SortingRules} using a specified property and sorting order.
     *
     * @param property the property that will be used to sort the data items
     * @param order    the sorting order
     */
    public SortingRules(@NonNull IPropertyID property, @NonNull SortingOrder order) {
        super();
        orders.put(property, order);
    }

    /**
     * Constructs a new {@link SortingRules} using a specified property and sorting order.
     *
     * @param property the property that will be used to sort the data items
     * @param value    the filter property value that the data item has to take in order to be included in the sorted
     *                 result
     * @param order    the sorting order
     */
    public SortingRules(@NonNull IPropertyID property, @NonNull PropertyValue value, @NonNull SortingOrder order) {
        super();
        orders.put(property, order);
        this.value = value;
    }

    /**
     * Constructs a new {@link SortingRules} from a map of properties and their sorting orders.
     *
     * @param properties the map of properties that will be used to sort the data together with the required order
     */
    public SortingRules(@NonNull Map<IPropertyID, SortingOrder> properties) {
        super();
        properties.keySet().forEach(key -> {
            orders.put(key, properties.get(key));
        });
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Adds a new property and corresponding sorting rules.
     *
     * @param property the property to add
     * @param order    the corresponding ordering
     */
    public void put(IPropertyID property, SortingOrder order) {
        orders.put(property, order);
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns the ordered set (LinkedKeySet) of properties defined in this sorting rules.
     *
     * @return the properties
     */
    public Set<IPropertyID> getProperties() {
        return orders.keySet();
    }

    /**
     * Returns the sorting order for the specified property.
     *
     * @param property the property for which the sorting order is required
     *
     * @return the sorting order
     */
    public SortingOrder getSortingOrder(IPropertyID property) {
        return orders.get(property);
    }

    /**
     * Returns the filter property whose value defines what data items will be included in the sorted result.
     *
     * @return the property
     */
    public IPropertyID getFilterProperty() {
        return orders.keySet().iterator().next(); // the filter can be set only for a single property for now
    }

    /**
     * Returns the filter property value that the data item has to take in order to be included in the sorted result.
     *
     * @return the property value, can be {@code null}
     */
    public PropertyValue getFilterValue() {
        return value;
    }

//==============================================================================
// Object
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The two data items are considered to be the same if they have the same {@link #orders} and {@link #value}.
     */
    @Override
    public boolean equals(Object obj) {
        return CodeUtils.equalsBuilder(this, obj, () -> {
            SortingRules rhs = (SortingRules) obj;
            return new EqualsBuilder()
                    .append(this.orders, rhs.orders)
                    .append(this.value, rhs.value);
        });
    }

    /**
     * {@inheritDoc}
     * <p>
     * The hashcode is computed using the {@link #orders} and {@link #value}.
     */
    @Override
    public int hashCode() {
        return new HashCodeBuilder()
                .append(this.orders)
                .append(value)
                .toHashCode();

    }

}
