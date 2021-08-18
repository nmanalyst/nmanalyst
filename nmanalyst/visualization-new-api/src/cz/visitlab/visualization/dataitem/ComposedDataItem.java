package cz.visitlab.visualization.dataitem;

import cz.visitlab.core.util.CodeUtils;
import cz.visitlab.visualization.data.DefaultDataContainer;
import cz.visitlab.visualization.data.EAggregationType;
import cz.visitlab.visualization.data.IDataContainer;
import cz.visitlab.visualization.properties.AxisScale;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.PropertyController;
import cz.visitlab.visualization.properties.SpecialPropertyID;
import cz.visitlab.visualization.properties.values.ComposedValue;
import cz.visitlab.visualization.properties.values.PropertyValue;
import cz.visitlab.visualization.properties.values.ValueCombination;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import lombok.NonNull;
import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;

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
        sources.add(item);  // TODO add listener for the sources?
        hashCode = null;
    }

    /**
     * Copies the properties from a specified data item. Note that the special properties are ignored. Moreover the
     * properties must be undefined (unless they are coming from the composite since these will be replaced).
     *
     * @param item the data item whose properties will be copied
     *
     * @throws IllegalStateException if some of the copied properties was already defined
     */
    public void copy(@NonNull IDataItem item) {
        for (IPropertyID property : item.getProperties()) {
            if (!(property instanceof SpecialPropertyID)) {
                if (hasProperty(property) && !isPropertyExposed(property)) {
                    throw new IllegalStateException("It was not possible to copy a \"" + property + "\" property because it was alrady defined in the data item.");
                }
                setPropertyValue(property, item.getPropertyValue(property));
            }
        }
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

    /**
     * Returns the source data items.
     *
     * @return the source data items
     */
    public Set<IDataItem> getSources() {
        return sources.getUnsorted();
    }

    /**
     * Returns the source data items for a specified property value.
     *
     * @param property the property
     * @param value    the property value
     *
     * @return the source data items
     */
    public Set<IDataItem> getSources(IPropertyID property, PropertyValue value) {
        if (!isPropertyExposed(property)) {
            return Collections.EMPTY_SET;
        }

        Set<IDataItem> result = new HashSet<>();
        for (IDataItem source : sources.getUnsorted(property)) {
            if (source instanceof ComposedDataItem) {
                if (!((ComposedDataItem) source).isPropertyExposed(property)) {
                    // if the item is composed but the property is defined inside it we add it to the list of primary sources
                    if (value == null || source.getPropertyValue(property).equals(value)) {
                        result.add(source);
                    }
                } else {
                    // if the item is composed and the property is comming from different source inside it we proceed in recursion
                    result.addAll(((ComposedDataItem) source).getSources(property, value));
                }
            } else {
                // if an item is not composed it is the primary source of the property
                if (value == null || source.getPropertyValue(property).equals(value)) {
                    result.add(source);
                }
            }
        }

        return result;
    }

    /**
     * Checks if a specified value combination is valid given all the source data items.
     *
     * @param combination the combination to check
     *
     * @return {@code true} if the combination is valid; {@code false} otherwise
     */
    public boolean isValueCombinationValid(ValueCombination combination) {
        // Checks if any of the properties is actually exposed.
        //HashSet<IDataItem> sources = new HashSet<>();
        HashSet<IPropertyID> exposed = new HashSet<>();
        for (IPropertyID property : combination.keySet()) {
            if (isPropertyExposed(property)) {
                exposed.add(property);
                //sources.addAll(getSources(property, combination.get(property)));
            }
        }
        // The combination with just one property is always valid.
        if (exposed.size() < 2) {
            return true;
        }

        for (IPropertyID p1 : combination.keySet()) {
            for (IDataItem source : getSources(p1, combination.get(p1))) {
                sources.add(source);
                int alright = 0;
                for (IPropertyID p2 : combination.keySet()) {
                    if (p1 != p2 && source.hasProperty(p2)) {
                        if (source.getPropertyValue(p2).equals(combination.get(p2))) {
                            // source has the property and it is the correct value
                            alright++;
                        } else {
                            // source has the property but the values differs
                        }
                    } else {
                        // source does not have the property or we are testing the same property
                        alright++;
                    }
                }
                if (alright == combination.keySet().size()) {
                    return true;
                }
            }
        }

        // if none of the propertis are exposed such a combination is always valid
        //if (sources.isEmpty()) {
        //    return true;
        //}
        return false;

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
        properties.addAll(propertyValues.keySet());              // standard properties
        if (sources != null) {
            properties.addAll(sources.getDataItemsProperties()); // composed properties     
        }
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
            EAggregationType aggregation = EAggregationType.MEAN;
            if(PropertyController.getDefault().getProperty(property).getAxisScale() == AxisScale.ANGULAR){
                aggregation = EAggregationType.ANGULAR_MEAN;
            }
            return new ComposedValue(sources.getUniqueValues(property), aggregation);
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
        StringBuilder sb = new StringBuilder(this.propertyValues.toString());
        sb.append(" with the following exposed properties: ");
        boolean first = true;
        for (IPropertyID propertyID : sources.getDataItemsProperties()) {
            if (!first) {
                sb.append(", ");
                first = false;
            }
            sb.append(propertyID);
            sb.append("=");
            sb.append(getPropertyValue(propertyID).toString());
        }
        return sb.toString();
    }

    /**
     * {@inheritDoc}
     * <p>
     * The two composed data items are considered to be the same if they have the same {@link #propertyValues} and
     * {@link #sources}.
     */
    @Override
    public boolean equals(Object obj) {
        return CodeUtils.equalsBuilder(this, obj, () -> {
            ComposedDataItem rhs = (ComposedDataItem) obj;
            return new EqualsBuilder()
                    .append(this.propertyValues, rhs.propertyValues)
                    .append(this.sources, rhs.sources);
        });
    }

    /**
     * {@inheritDoc}
     * <p>
     * The hashcode is computed using the {@link #propertyValues} and {@link #sources}.
     */
    @Override
    public int hashCode() {
        if (hashCode == null) {
            hashCode = new HashCodeBuilder()
                    .append(this.propertyValues)
                    .append(this.sources) //TODO causing a cycle
                    .toHashCode();
        }
        return hashCode;
    }
}
