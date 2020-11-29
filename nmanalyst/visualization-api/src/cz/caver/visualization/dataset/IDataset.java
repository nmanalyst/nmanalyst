package cz.caver.visualization.dataset;

import cz.caver.core.events.INotificationBroadcaster;
import cz.caver.visualization.dataitem.DataItemEventListener;
import cz.caver.visualization.properties.DatasetPropertyValues;
import cz.caver.visualization.properties.PropertyValue_OLD;
import java.io.File;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.concurrent.CopyOnWriteArrayList;
import org.jfree.data.Range;
import org.jfree.data.general.Dataset;
import cz.caver.visualization.properties.CategoricalProperty_OLD;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.properties.CategoricalProperty;
import cz.visitlab.visualization.properties.IPropertyID;
import java.util.HashSet;

/**
 * The common super-interface for all dataset storing a collection of data
 * items.
 * <p>
 * A dataset in the context of this framework is and extension of JFreeChart
 * dataset and needs to provide support for receiving events from data items.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of data items stored in this dataset
 */
public interface IDataset<T extends IDataItem_OLD> extends Dataset, Iterable<T>, DataItemEventListener, INotificationBroadcaster {

    ////////////////////////////////////////////////////////////////////////////
    ////////////////////////////// BASIC OPERATIONS ////////////////////////////
    ////////////////////////////////////////////////////////////////////////////
    /**
     * Returns a thread-safe list of individual data items stored in this
     * dataset.
     *
     * @return the list of individual data items
     */
    public CopyOnWriteArrayList<T> getDataItems();

    /**
     * Returns a data item at a specified position in the dataset.
     *
     * @param index the index of data item to return
     * @return the data item at the specified position or {@code null} if this
     * dataset does not contains any data item at the specified position
     */
    public T getDataItem(int index);

    /**
     * Returns a data item with the given unique ID.
     *
     * @param uniqueID the unique ID of the requested data item
     * @return the data item or {@code null} if there is no such item
     */
    public T getDataItem(String uniqueID);

    /**
     * Returns an unsorted set of selected data items stored in this dataset.
     *
     * @return the set of individual data items
     */
    public Set<T> getSelectedItems();

    /**
     * Returns an unsorted set of visible data items stored in this dataset.
     *
     * @return the set of individual data items
     */
    public Set<T> getVisibleItems();

    /**
     * Adds a data item into this dataset.
     * <p>
     * All registered listeners will be notified that the dataset has changed,
     * provided that the {@code notify} flag has not been set to {@code false}.
     *
     * @param item the new data item to be added
     * @param updateAndNotify if {@code true} the dataset properties will be
     * updated and the listeners notified; {@code false} should be used only
     * when called from {@link #addDataItems(Collection)}
     *
     * @return {@code true} if the item was successfully added; {@code false}
     * otherwise.
     */
    public boolean addDataItem(T item, boolean updateAndNotify);

    /**
     * Adds a collection of data items into this dataset.
     * <p>
     * All registered listeners will be notified that the dataset has changed,
     * provided that the {@code notify} flag has not been set to {@code false}.
     *
     * @param items the collection of new data items to be added
     */
    public void addDataItems(Collection<? extends T> items);

    /**
     * Removes a data item from this dataset.
     * <p>
     * All registered listeners will be notified that the dataset has changed,
     * provided that the {@code notify} flag has not been set to {@code false}.
     *
     * @param item the data item to remove
     */
    public void removeDataItem(T item);

    /**
     * Removes all data item from this dataset.
     * <p>
     * All registered listeners will be notified that the dataset has changed,
     * provided that the {@code notify} flag has not been set to {@code false}.
     */
    public void removeDataItems();

    /**
     * Returns {@code true} if this dataset contains no data items.
     *
     * @return {@code true} if this dataset contains no data items
     */
    public boolean isEmpty();

    /**
     * Returns {@code true} if this dataset contains a specified data item.
     *
     * @param item item whose presence in this dataset is to be tested
     * @return {@code true} if this dataset contains the specified data item;
     * {@code false} otherwise
     */
    public boolean contains(T item);

    /**
     * Returns a number of data items in this dataset.
     *
     * @return the number of data items in this dataset
     */
    public int size();

    /**
     * Returns the number of visible data items stores in this dataset.
     *
     * @return the number of visible data items
     */
    public int getVisibleSize();

    /**
     * Checks whether this dataset has some visible items.
     *
     * @return {@code true} if there is at least one visible data item;
     * {@code false} otherwise.
     */
    public boolean hasVisibleItems();

    /**
     * Checks whether this dataset has some selected items.
     *
     * @return {@code true} if there is at least one selected data item;
     * {@code false} otherwise.
     */
    public boolean hasSelectedItems();

    /**
     * Makes all data items visible.
     *
     * @return {@code true} if the dataset was anyhow modified; {@code false}
     * otherwise
     */
    public boolean showDataItems();

    /**
     * Hides all data items (i.e., makes them invisible).
     *
     * @return {@code true} if the dataset was anyhow modified; {@code false}
     * otherwise
     */
    public boolean hideDataItems();

    /**
     * Selects all data items.
     *
     * @return {@code true} if the dataset was anyhow modified; {@code false}
     * otherwise
     */
    public boolean selectDataItems();

    /**
     * Deselects all data items.
     *
     * @return {@code true} if the dataset was anyhow modified; {@code false}
     * otherwise
     */
    public boolean deselectDataItems();

    /**
     * Selects all data items that have a specified property value.
     *
     * @param property the property
     * @param value the property value
     *
     * @return {@code true} if the dataset was anyhow modified; {@code false}
     * otherwise
     */
    public boolean selectDataItems(GenericProperty property, PropertyValue_OLD value);

    /**
     * Deselects all data items that have a specified property value.
     *
     * @param property the property
     * @param value the property value
     *
     * @return {@code true} if the dataset was anyhow modified; {@code false}
     * otherwise
     */
    public boolean deselectDataItems(GenericProperty property, PropertyValue_OLD value);

    /**
     * Updates visibility based on a current value of the selected flag.
     *
     * @return {@code true} if the dataset was anyhow modified; {@code false}
     * otherwise
     */
    public boolean showSelectedItems();

    /**
     * Sorts this dataset based on the specified property.
     * <P>
     * Calls internally the {@link #sort(java.util.SortedSet)}.
     *
     * @param property the property that will be used to sort this dataset
     */
    public void sort(GenericProperty property);

    /**
     * Sorts this dataset based on the specified sorted set of properties.
     *
     * @param properties the sorted set of properties that will be used to sort
     * this dataset
     */
    @Deprecated
    public void sort(SortedSet<GenericProperty> properties);

    ////////////////////////////////////////////////////////////////////////////
    //////////////////////////// PROPERTIES HANDLING ///////////////////////////
    ////////////////////////////////////////////////////////////////////////////
    /**
     * Returns a lookup table for all data items based on the specified property
     * values.
     *
     * @param property the property that will be used to create keys
     * @return the lookup table
     */
    public Map<PropertyValue_OLD, HashSet<T>> getLookupTable(GenericProperty property);

    /**
     * Returns a sorted set of all properties that are used to represent data
     * items stored in this dataset.
     *
     * @return the set of all properties
     */
    public SortedSet<GenericProperty> getDataItemsProperties();

    /**
     * Checks if the dataset contains data items with the specified property.
     *
     * @param property the property to be checked
     * @return {@code true} if the dataset contains given property; {!code false
     * otherwise}
     */
    public boolean containsDataItemsWithProperty(GenericProperty property);

    /**
     * Returns a summary information for a specified property (e.g., visible
     * range, filter settings, etc.).
     *
     * @param property the property for which the summary information is
     * requested
     * @return the summary information for the specified property
     */
    public DatasetPropertyValues getDatasetPropertyValues(GenericProperty property);

    /**
     * Returns a set of properties currently used for sorting the dataset.
     *
     * @return the set of sorting properties
     */
    public SortedSet<GenericProperty> getSortProperties();

    /**
     * Returns a normalized value of a specified quantitative property
     * describing the specified item.
     *
     * @param property the quantitative property which value should be returned
     * @param item the data item
     * @return the property value
     */
    public double getNormalizedPropertyValue(QuantitativeProperty_OLD<IDataItem_OLD> property, IDataItem_OLD item);

    /**
     * Returns a range of values {for the specified quantitative property) that the
     * data items stored in this dataset can acquire.
     *
     * @param property the quantitative property for witch the range of values
     * should be returned
     * @param visibleOnly if {@code true} the invisible items will be ignored;
     * otherwise all items are considered
     *
     * @return the range of values
     */
    public Range getPropertyValuesRange(QuantitativeProperty_OLD<? extends IDataItem_OLD> property, boolean visibleOnly);

    /**
     * Alias for {@link getPropertyValuesRange(QuantitativeProperty<IDataItem>,
     * boolean)} allowing to define the property by its ID.
     *
     * @param propertyID the ID of the quantitative property for witch the range
     * of values should be returned
     * @param visibleOnly if {@code true} the invisible items will be ignored;
     * otherwise all items are considered
     *
     * @return the range of values
     */
    public Range getPropertyValuesRange(IPropertyID propertyID, boolean visibleOnly);

    /**
     * Returns a set of values (for a particular categorical property) that the
     * data items stored in this dataset can acquire.
     *
     * @param property the categorical property for witch the set of values
     * should be returned
     * @param visibleOnly if {@code true} the invisible items will be ignored;
     * otherwise all items are considered
     *
     * @return the set of categorical values
     */
    public Set<String> getPropertyCategoricalValues(CategoricalProperty_OLD<IDataItem_OLD> property, boolean visibleOnly);

    /**
     * Alias for
     * {@link getPropertyCategoricalValues(CategoricalProperty<IDataItem>,
     * boolean)} allowing to define the property by its ID.
     *
     * @param propertyID the ID of the categorical property for which the set of
     * values should be returned
     * @param visibleOnly if {@code true} the invisible items will be ignored;
     * otherwise all items are considered
     *
     * @return the set of categorical values
     */
    public Set<String> getPropertyCategoricalValues(IPropertyID propertyID, boolean visibleOnly);

    /**
     * Returns a current range filter for the specified property.
     *
     * @param property the property for which the current range filter should be
     * returned
     * @return the current filter range for the given property
     */
    public Range getRangeFilter(GenericProperty property);

    /**
     * Sets a new range filter for the specified property.
     *
     * @param property the property for which the new range filter should be set
     * @param range the new range filter to be set
     */
    public void setRangeFilter(GenericProperty property, Range range);

    /**
     * Returns a current categorical filter for the specified property.
     *
     * @param property the property for which the current categorical filter
     * should be returned
     * @return the set of all valid values according to the current filter
     */
    public Set<String> getCategoricalFilter(CategoricalProperty_OLD<? extends IDataItem_OLD> property);

    /**
     * Sets a new categorical filter for the specified property.
     *
     * @param property the property for which the new categorical filter should
     * be set
     * @param value the property value to be either filter out or allowed based
     * on {@code valid} parameter
     * @param valid the flag determining whether the given property value will
     * valid according to the new filter settings.
     */
    public void setCategoricalFilter(CategoricalProperty_OLD<? extends IDataItem_OLD> property, String value, boolean valid);

    /**
     * Inverts the current range of filter values for the specified property (i.e.,
     * marks values inside the range as invalid and the values outside as
     * valid).
     *
     * @param property the property for which the threshold should be inverted
     */
    public void invertFilterRange(GenericProperty property);

    /**
     * Returns a flag determining whether a range of filter values for the specified
     * property should be considered to be inverted. The inverted range means
     * that the valid property values are the ones outside the stored range.
     *
     * @param property the property for which the flag value is requested
     * @return {@code true} if the filter range is inverted; {@code false}
     * otherwise
     */
    public boolean hasInvertedFilterRange(GenericProperty property);

    ////////////////////////////////////////////////////////////////////////////
    ////////////////////////////// EVENTS ///////////////////////////////////
    ////////////////////////////////////////////////////////////////////////////
    /**
     * Notifies all listeners that the dataset has changed (i.e., the number of
     * data items changed).
     *
     * @param items the collection of data items that were modified
     * @param removed flag indicating whether the items were added
     * ({@code false}) or removed ({@code true})
     */
    public void fireDatasetModifiedEvent(Collection<? extends IDataItem_OLD> items, boolean removed);

    /**
     * Notifies all listeners that the visibility of data item or items stored
     * in this dataset was/were modified.
     *
     * @param items the collection of data items that were modified
     */
    public void fireDatasetItemsVisibilityModifiedEvent(Collection<? extends IDataItem_OLD> items);

    /**
     * Notifies all listeners that the selection of data item or items stored in
     * this dataset was/were modified.
     *
     * @param items the collection of data items that were modified
     */
    public void fireDatasetItemsSelectionModifiedEvent(Collection<? extends IDataItem_OLD> items);

    /**
     * Fires the {@code JFreeChart} dataset changed event to ensure that plots
     * registered with this dataset will be repainted.
     */
    public void repaintJFreeChart();

    ////////////////////////////////////////////////////////////////////////////
    //////////////////////////// EXPORT / IMPORT ///////////////////////////////
    ////////////////////////////////////////////////////////////////////////////
    /**
     * Exports the dataset to a CSV file.
     *
     * @param file the file to which the dataset should be exported
     */
    public File exportCSV(File file);

    /**
     * Imports the dataset from a CSV file.
     *
     * @param file from which the data should be imported
     */
    public void importCSV(File file);

    /**
     * Synchronizes this dataset with the specified dataset according to a specified
     * property.
     *
     * TODO: Split into visibility and selection synchronization.
     *
     * @param dataset the dataset to synchronize with
     * @param property the property used to synchronize the datasets
     */
    public void synchronize(DefaultDataset<? extends IDataItem_OLD> dataset, GenericProperty property);
}
