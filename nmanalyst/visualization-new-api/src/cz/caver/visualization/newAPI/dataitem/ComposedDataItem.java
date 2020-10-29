package cz.caver.visualization.newAPI.dataitem;

import cz.caver.visualization.newAPI.data.DefaultDataContainer;
import cz.caver.visualization.newAPI.data.IDataContainer;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.newAPI.properties.values.ComposedValue;
import cz.caver.visualization.newAPI.properties.values.PropertyValue;
import java.util.HashSet;
import java.util.Set;
import lombok.NonNull;

/**
 * The data item that can be composed of other data items.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ComposedDataItem extends DefaultDataItem {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The collection of other data items that make up this data item.
     */
    protected IDataContainer<IDataItem> sources = new DefaultDataContainer<>();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ComposedDataItem}.
     */
    public ComposedDataItem() {
        super();
    }

//==============================================================================
// Methods
//==============================================================================  
    /**
     * Defines a new data item that will form part of this data item.
     *
     * @param item the data item
     */
    public void compose(@NonNull IDataItem item) {
        sources.add(item);
    }

    /**
     * Tests if a property is exposed from another data item. A property is considered to be exposed if there is some
     * defined source for this property but at the same time the property was not explicitly set in this item.
     *
     * @param property the property to test
     *
     * @return {@code true} if the property was exposed to this data item from a different item
     */
    public boolean isPropertyExposed(@NonNull IPropertyID property) {
        return sources.contains(property) && !propertyValues.containsKey(property);
    }

    /**
     * Tests if all source data items has the same value for the specified property. The method returns {@code false} if
     * the property is not exposed.
     *
     * @param property the property to test
     *
     * @return {@code true} if all source data items has the same property value; {@code false} otherwise
     */
    public boolean isPropertyExposedWithSameValue(@NonNull IPropertyID property) {
        return sources.getUniqueValues(property).size() == 1;
    }

//==============================================================================
// DefaultDataItem
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The method returns both the standard properties and the properties defined by the individual items forming this
     * composed item.
     */
    @Override
    public Set<IPropertyID> getProperties() {
        Set<IPropertyID> properties = new HashSet<>();
        properties.addAll(propertyValues.keySet());           // standard properties
        properties.addAll(sources.getDataItemsProperties());  // composed properties   
        return properties;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PropertyValue getPropertyValue(@NonNull IPropertyID property) {
        if (isPropertyExposed(property)) {
            // Checks if all source data items has the same value.
            if (isPropertyExposedWithSameValue(property)) {
                return sources.getUniqueValues(property).iterator().next();
            }
            // If not we have to aggregate.
            return new ComposedValue(sources.getUniqueValues(property));
        }
        return super.getPropertyValue(property);
    }

//==============================================================================
// Object
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The string is generated using the property values and the information about the exposed properties.
     */
    @Override
    public String toString() {
        return this.propertyValues.toString() + " with the following exposed properties: " + sources.getDataItemsProperties();
    }

    /**
     * {@inheritDoc}
     * <p>
     * The two data items are considered to be the same if they have the same property values (including the exposed
     * properties).
     */
    @Override
    public boolean equals(Object o) {
        // self check (for performance)
        if (this == o) {
            return true;
        }
        // null check
        if (o == null) {
            return false;
        }
        // type check
        if (getClass() != o.getClass()) {
            return false;
        }
        ComposedDataItem item = (ComposedDataItem) o;
        return propertyValues.equals(item.propertyValues) && sources.equals(item.sources);
    }

    /**
     * {@inheritDoc}
     * <p>
     * The hash code is computed from the set of properties and their values.
     */
    @Override
    public int hashCode() {
        return propertyValues.hashCode();
    }
}
