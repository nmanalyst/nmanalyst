package cz.visitlab.visualization.data;

import cz.visitlab.core.events.INotificationBroadcaster;
import cz.visitlab.visualization.axis.Axis;
import cz.visitlab.visualization.axis.SortingOrder;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.filter.Filter;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.values.PropertyValue;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * The common interface for data containers that can store data items.
 *
 * @param <T> the type of data items stored in this data container
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IDataContainer<T extends IDataItem> extends INotificationBroadcaster {

//==============================================================================
// Interface Methods
//==============================================================================
    /**
     * Adds a data item into this container.
     *
     * @param item the new data item to be added
     *
     * @return {@code true} if the item was successfully added; {@code false} otherwise
     */
    public boolean add(T item);

    /**
     * Adds a collection of data items into this container.
     *
     * @param items the collection of new data items to be added
     *
     * @return {@code true} if the items were successfully added; {@code false} otherwise
     */
    public boolean add(Collection<T> items);

    /**
     * Removes a data item from this container.
     *
     * @param item the data item to remove
     *
     * @return {@code true} if the item was removed; {@code false} otherwise
     */
    public boolean remove(T item);

    /**
     * Removes a collection of data items from this container.
     *
     * @param items the collection of new data items to remove
     *
     * @return {@code true} if the items were successfully added; {@code false} otherwise
     */
    public boolean remove(Collection<T> items);

    /**
     * Removes all data items from this container.
     */
    public void clear();

    /**
     * Returns unsorted data items.
     *
     * @return the data items
     */
    public Set<T> getUnsorted();

    /**
     * Returns unsorted data items that pass a specified filter.
     *
     * @param filter the filter
     *
     * @return the data items
     */
    public Set<T> getUnsorted(Filter filter);

    /**
     * Returns unsorted data items that have a specified property.
     *
     * @param property the property that the requested items has to posses
     *
     * @return the data items that have the specified property
     */
    public Set<T> getUnsorted(IPropertyID property);

    /**
     * Returns unsorted data items that have a specified property value.
     *
     * @param property the property
     * @param value    the required property value
     *
     * @return the data items that have the specified property value
     */
    public Set<T> getUnsorted(IPropertyID property, PropertyValue value);

    /**
     * Returns data items sorted according to a specified property.
     *
     * @param property the property that will be used to sort the data items
     * @param order    the sorting order
     *
     * @return the sorted collection of data items
     */
    public List<T> getSorted(IPropertyID property, SortingOrder order);

    /**
     * Returns data items sorted according to a specified property that have passed a specified filter.
     *
     * @param property the property that will be used to sort the data items
     * @param order    the sorting order
     * @param filter   the filter
     *
     * @return the sorted collection of data items
     */
    public List<T> getSorted(IPropertyID property, SortingOrder order, Filter filter);

    /**
     * Returns a sorted data items according to a specified properties and their sorting orders. The order of keys
     * (i.e., properties) in the provided map determines the order in witch the properties will be used for comparison.
     *
     * @param properties the map of properties that will be used to sort the data items together with the required
     *                   sorting order
     *
     * @return the sorted data items
     */
    // public List<T> getSorted(Map<IPropertyID, SortingOrder> properties);
    /**
     * Checks if the container is empty.
     *
     * @return {@code true} if this container contains no data items; {@code false} otherwise
     */
    public boolean isEmpty();

    /**
     * Checks if the container contains a specified data item.
     *
     * @param item the data item to check
     *
     * @return {@code true} if this container contains the specified data item; {@code false} otherwise
     */
    public boolean contains(T item);

    /**
     * Checks if the container contains any data item with a specified property.
     *
     * @param property the property to check
     *
     * @return {@code true} if this container contains an item with the specified property; {@code false} otherwise
     */
    public boolean contains(IPropertyID property);

    /**
     * Checks if the container contains any data item with a specified property and value.
     *
     * @param property the property to check
     * @param value    the property value to check
     *
     * @return {@code true} if this container contains an item with the specified property and value; {@code false}
     *         otherwise
     */
    public boolean contains(IPropertyID property, PropertyValue value);

    /**
     * Returns a size of the container.
     *
     * @return the number of data items in this container
     */
    public int size();

    /**
     * Returns an axis containing information about property values aggregated over data items stored in this container.
     *
     * @param property the property for which the axis is requested
     * @param discrete if {@code true} a categorical axis will be enforced instead of a scalar axis
     *
     * @return the axis with the aggregated information
     */
    public Axis getAxis(IPropertyID property, boolean discrete);

    /**
     * Returns an unsorted unique property values that the data items in this container take.
     *
     * @param property the property for which the unique values are requested
     *
     * @return the unsorted unique property values
     */
    public Set<PropertyValue> getUniqueValues(IPropertyID property);

    /**
     * Returns a sorted unique property values that the data items in this container take. The values are sorted
     * according to a specified sorting order.
     *
     * @param property the property for which the unique values are requested
     * @param order    the sorting order
     *
     * @return the sorted unique property values
     */
    public List<PropertyValue> getSortedUniqueValues(IPropertyID property, SortingOrder order);

    /**
     * Returns an index of a specified property value within the ordered list of unique values sorted according to a
     * specified sorting order.
     *
     * @param property the property
     * @param rules    the sorting order
     * @param value    the value for which the index is requested
     *
     * @return the index of the sorted value
     */
    public int getSortedValueIndex(IPropertyID property, SortingOrder rules, PropertyValue value);

    /**
     * Returns an index of a specified property value within the ordered list of unique values sorted according to a
     * specified sorting rules.
     *
     * @param property the property
     * @param rules    the sorting rules
     * @param value    the value for which the index is requested
     *
     * @return the index of the sorted value
     */
    public int getSortedValueIndex(IPropertyID property, SortingRules rules, PropertyValue value);

    /**
     * Returns all properties that are used to represent data items stored in this container.
     *
     * @return the properties representing the data items stored in this container
     */
    public Set<IPropertyID> getDataItemsProperties();

    /**
     * Returns the average value computed from all data items stored in this container.
     *
     * @param property the property for which the average is requested
     *
     * @return the average value
     */
    public double getMean(IPropertyID property);

    /**
     * Returns the maximum value computed from all data items stored in this container.
     *
     * @param property the property for which the average is requested
     *
     * @return the average value
     */
    public double getMax(IPropertyID property);

    /**
     * Returns the minimum value computed from all data items stored in this container.
     *
     * @param property the property for which the average is requested
     *
     * @return the average value
     */
    public double getMin(IPropertyID property);

}
