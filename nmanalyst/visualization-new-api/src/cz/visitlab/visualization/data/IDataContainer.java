package cz.visitlab.visualization.data;

import cz.visitlab.core.events.IGenericEventListener;
import cz.visitlab.core.events.INotificationBroadcaster;
import cz.visitlab.visualization.axis.Axis;
import cz.visitlab.visualization.axis.SortingOrder;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.values.PropertyValue;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.NonNull;

/**
 * The common interface for data containers that can store data items. Each data container can register listeners
 * (typically {@link IDataContainerEventListener}) that will be notified when the data container is modified.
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
     * Returns an unsorted set of all data items.
     *
     * @return the unsorted collection of data items
     */
    public Set<T> getUnsorted();

    /**
     * Returns an unsorted set of data items that have particular property.
     *
     * @param property the property used to specify data items
     *
     * @return the set of identified data items
     */
    public Set<T> getUnsorted(IPropertyID property);

    /**
     * Returns an unsorted set of data items that have particular property value.
     *
     * @param property the property used to specify data items
     * @param value    the required property value
     *
     * @return the set of identified data items
     */
    public Set<T> getUnsorted(IPropertyID property, PropertyValue value);

    /**
     * Returns a sorted collection of all data items according to a specified property.
     *
     * @param property the property that will be used to sort the data items
     * @param order    the sorting order
     *
     * @return the sorted collection of data items
     */
    public List<T> getSorted(IPropertyID property, SortingOrder order);

    /**
     * Returns a sorted collection of all data items according to a specified properties and their sorting orders. The
     * order of keys (i.e., properties) in this map determines the order in witch the properties will be used for
     * comparison.
     *
     * @param properties the map of properties that will be used to sort the data together with the required order
     *
     * @return the sorted collection of data items
     */
    public List<T> getSorted(Map<IPropertyID, SortingOrder> properties);

    /**
     * Returns a sorted collection of all data items according to a specified sorting rules.
     *
     * @param rules the sorting rules
     *
     * @return the sorted collection of data items
     */
    public List<T> getSorted(SortingRules rules);

    /**
     * Returns a first identified data item of a particular class that have a specified property value.
     *
     * @param property the property used to specify data items
     * @param value    the required property value
     * @param clazz    the required super class of the requested data item
     *
     * @return the first identified data item
     */
    //public <T> T getFirst(IPropertyID property, PropertyValue value, Class<T> clazz);
    /**
     * Checks if the container is empty.
     *
     * @return {@code true} if this container contains no data items; {@code false} otherwise
     */
    public boolean isEmpty();

    /**
     * Checks if the container contains a specified data item.
     *
     * @param item the item that should be tested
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
     * Returns a size of the container.
     *
     * @return the number of data items in this container
     */
    public int size();

    /**
     * Returns an axis containing information about property values aggregated over data items stored in this container.
     *
     * @param property the property for which the axis is requested
     * @param discrete if {@code true} a categorical axis will be returned instead of a scalar axis
     *
     * @return the axis with the aggregated information
     */
    public Axis getAxis(IPropertyID property, boolean discrete);

    /**
     * Returns an unsorted collection of unique property values that the data items in this container take.
     *
     * @param property the property for which the unique values are requested
     *
     * @return the unsorted set of unique property values
     */
    public Set<PropertyValue> getUniqueValues(IPropertyID property);

    /**
     * Returns a sorted collection of unique property values that the data items in this container take. The values are
     * be sorted according to a specified sorting rules.
     *
     * @param property the property for which the unique values are requested
     * @param rules    the sorting rules
     *
     * @return the sorted set of unique property values
     */
    public List<PropertyValue> getSortedUniqueValues(IPropertyID property, SortingRules rules);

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
     * Returns a set of all properties that are used to represent data items stored in this container.
     *
     * @return the set of all properties
     */
    public Set<IPropertyID> getDataItemsProperties();

//==============================================================================
// Events
//==============================================================================
    /**
     * Notifies all listeners that the data container has changed (i.e., the number of data items has changed).
     * <p>
     * The notification happens only if the {@link #getNotify()} returns {@code true} and the {@code added} or
     * {@link removed} collections are not empty.
     *
     * @param container the data container that was modified
     * @param added     the collection of data items that were added
     * @param removed   the collection of data items that were removed
     */
    public default void fireDataContainerModified(@NonNull IDataContainer<T> container, @NonNull Collection<? extends IDataItem> added, @NonNull Collection<? extends IDataItem> removed) {
        if (getNotify() && (!added.isEmpty() || !removed.isEmpty())) {
            getSpecificListeners(IDataContainerEventListener.class)
                    .forEach((listener) -> {
                        listener.onDataContainerModified(container, added, removed);
                    });
        }
    }
}
