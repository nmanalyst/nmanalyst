package cz.visitlab.visualization.data;

import cz.visitlab.core.util.CodeUtils;
import cz.visitlab.visualization.axis.SortingOrder;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.filter.Filter;
import cz.visitlab.visualization.filter.FilterOperation;
import cz.visitlab.visualization.filter.FilterType;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.SpecialPropertyID;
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
     * The default sorting rules for unsorted data.
     */
    public static SortingRules UNSORTED = new SortingRules(SpecialPropertyID.NONE, SortingOrder.NONE);

    /**
     * The map defining the sorting order for each property.
     */
    LinkedHashMap<IPropertyID, SortingOrder> orders = new LinkedHashMap<>();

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

//==============================================================================
// Object
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The two data items are considered to be the same if they have the same {@link #orders}.
     */
    @Override
    public boolean equals(Object obj) {
        return CodeUtils.equalsBuilder(this, obj, () -> {
            SortingRules rhs = (SortingRules) obj;
            return new EqualsBuilder()
                    .append(this.orders, rhs.orders);
        });
    }

    /**
     * {@inheritDoc}
     * <p>
     * The hashcode is computed using the {@link #orders}.
     */
    @Override
    public int hashCode() {
        return new HashCodeBuilder()
                .append(this.orders)
                .toHashCode();

    }

}
