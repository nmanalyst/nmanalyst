package cz.caver.visualization.dataset;

import cz.visitlab.core.events.NotificationBroadcasterAdapter;
import cz.caver.visualization.dataitem.DefaultDataItem_OLD;
import cz.caver.visualization.properties.DatasetPropertyValues;
import cz.caver.visualization.properties.PropertyValue_OLD;
import cz.caver.visualization.properties.PropertyValueComparator;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import org.apache.commons.io.FilenameUtils;
import org.jfree.data.Range;
import org.jfree.data.general.DatasetChangeEvent;
import org.jfree.data.general.DatasetChangeListener;
import org.jfree.data.general.DatasetGroup;
import org.jfree.data.xy.AbstractXYDataset;
import org.openide.util.Exceptions;
import cz.caver.visualization.properties.CategoricalProperty_OLD;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.visitlab.core.assertion.Assert;
import cz.visitlab.core.collections.CollectionUtils;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.values.PropertyValue;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The default implementation of {@link IDataset} interface.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of data items stored in the dataset
 */
public class DefaultDataset<T extends IDataItem_OLD> extends NotificationBroadcasterAdapter implements IDataset<T> {

    /**
     * The default delimeter used when exporting the dataset.
     */
    public static String EXPORT_DELIMETER = ";";
    /**
     * The alternative delimeter used when exporting the dataset.
     */
    public static String ALTERNATIVE_EXPORT_DELIMETER = ",";
    /**
     * Storage buffer for the data. Note that this has to be a list since the
     * ordering of the data items might be important.
     */
    protected final CopyOnWriteArrayList<T> data = new CopyOnWriteArrayList<>();
    /**
     * The lookup table for data items according to the unique ID.
     */
    private final Map<String, T> lookupTable = new HashMap<>();
    /**
     * The cached set of visible data items.
     * <p>
     * Concurrent, and must stay so: readers iterate this set on the EDT while a
     * background task can flip item visibility. See {@link #selectedItems}.
     */
    protected final Set<T> visibleItems = Collections.newSetFromMap(new ConcurrentHashMap<T, Boolean>());
    /**
     * The cached set of selected data items.
     * <p>
     * Concurrent for the same reason as {@link #visibleItems}: every
     * {@code setVisibility}/{@code setSelected} call reaches
     * {@link #onDataItemVisibilityChanged} / {@link #onDataItemSelectionChanged}
     * on the caller's thread, so a plain {@code HashSet} here lets a background
     * write throw {@link java.util.ConcurrentModificationException} out of a
     * paint on the EDT.
     */
    protected final Set<T> selectedItems = Collections.newSetFromMap(new ConcurrentHashMap<T, Boolean>());
    /**
     * The set of event listeners that can receive events from this dataset.
     */
    private final Set<DatasetChangeListener> jFreeChartListeners = new HashSet<>();
    /**
     * The group that the dataset belongs to.
     */
    private DatasetGroup group;
    /**
     * The set of properties which are currently used for sorting the dataset.
     */
    private SortedSet<GenericProperty> sortingProperties = new TreeSet<>();
    /**
     * The map of all properties that are used to represent data items stored in
     * this dataset.
     * <p>
     * Note that the key set has to be ordered due to the use in
     * {@link AbstractXYDataset} and also for exporting the set.
     */
    protected final TreeMap<GenericProperty, DatasetPropertyValues> datasetProperties = new TreeMap<>();
    /**
     * Flag that defines whether this dataset should or should not be auto
     * sorted every time a new data items is added.
     * <p>
     * TODO: This is not yet implemented.
     */
    private final boolean autosort = false;

    /**
     * Constructs an empty dataset.
     */
    public DefaultDataset() {
        this(new ArrayList<T>());
    }

    /**
     * Constructs a new dataset from a specified collection of data items.
     * <p>
     * Note that if the specified collection is not a list a new ArrayList will
     * be generated.
     *
     * @param data the collection of data items that will be stored in this
     * dataset
     *
     * @throws IllegalArgumentException if {@code data} is {@code null}
     */
    public DefaultDataset(Collection<T> data) throws IllegalArgumentException {
        Assert.nonNullArgument(data, "data");
        addDataItems(data);
        // Sorts the data if autosort is on.
        if (autosort) {
            // this.sort(controller.getSortProperty());
        }
    }

    public TreeMap<GenericProperty, DatasetPropertyValues> getDatasetProperties() {
        return datasetProperties;
    }

    ////////////////////////////////////////////////////////////////////////////
    ////////////////////////////// BASIC OPERATIONS ////////////////////////////
    ////////////////////////////////////////////////////////////////////////////
    /**
     * {@inheritDoc}
     */
    @Override
    public CopyOnWriteArrayList<T> getDataItems() {
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public T getDataItem(int index) {
        if (index < 0 || index > data.size()) {
            return null;
        }
        return data.get(index);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public T getDataItem(String uniqueID) {
        return lookupTable.get(uniqueID);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Set<T> getSelectedItems() {
        return selectedItems;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Set<T> getVisibleItems() {
        return visibleItems;
    }

    /**
     * {@inheritDoc}
     * <p>
     * The data item is added if and only if it was not in the dataset already.
     * <p>
     * The data item is added into the set of visible/selected items if
     * appropriate flags are set (no flags on item are changed) and the lookup
     * table is updated. After that this dataset will be registered as a
     * listener for all events fired by the data item.
     * <p>
     * Note that every time when an item is added the dataset properties will be
     * recomputed. If you want to add multiple items please use
     * {@link #addDataItems(Collection)} as it will be faster.
     */
    @Override
    public boolean addDataItem(T item, boolean updateAndNotify) {
        if (!contains(item)) {
            data.add(item);
            if (item.isVisible()) {
                visibleItems.add(item);
            }
            if (item.isSelected()) {
                selectedItems.add(item);
            }
            item.registerListener(this);
            updateLookupTable(Arrays.asList(item), true);

            if (updateAndNotify) {
                updateDatasetProperties();
                fireDatasetModifiedEvent(Arrays.asList(item), false);
            }
            return true;
        }
        return false;
    }

    /**
     * {@inheritDoc}
     * <p>
     * The data items are added if and only if they were not in the dataset
     * already.
     * <p>
     * All the data items are added into the set of visible/selected items if
     * appropriate flags are set (no flags on items are changed) and the lookup
     * table is updated. After that this dataset will be registered as a
     * listener for all events fired by these data items. Once they are all
     * added the dataset properties will be also recomputed.
     */
    /**
     * Optimized implementation for addDataItems in DefaultDataset
     */
    /**
     * Modified version of addDataItems that defers property updates
     */
    @Override
    public void addDataItems(Collection<? extends T> items) {
        if (items == null || items.isEmpty()) {
            return;
        }

        AtomicBoolean changed = new AtomicBoolean(false);
        List<T> addedItems = new ArrayList<>(items.size());

        // Pre-process items - precache properties
        preProcessBatchItems(items);

        // Process each item, tracking which ones are added; they join the main collection after the loop, in one
        // addAll: data is a copy-on-write list, so each add would copy every item already held
        for (T item : items) {
            if (!contains(item)) {
                if (item.isVisible()) {
                    visibleItems.add(item);
                }
                if (item.isSelected()) {
                    selectedItems.add(item);
                }
                item.registerListener(this);
                addedItems.add(item);

                // Call hook for specialized subclass handling
                processItemInBatch(item);

                changed.set(true);
            }
        }

        if (changed.get()) {
            // Add to main collection, in the items' order
            data.addAll(addedItems);

            // Update lookup table
            updateLookupTable(addedItems, true);

            // Final batch processing hook
            postProcessBatch(addedItems);

            // CRITICAL CHANGE: DON'T update properties automatically
            // We'll do this once at the end of all batches
            // Fire event without property update
            fireDatasetModifiedEvent(addedItems, false);
        }
    }

    /**
     * Hook method for pre-processing all items before batch addition Subclasses
     * can override this to implement specialized behavior
     */
    protected void preProcessBatchItems(Collection<? extends T> items) {
        // Default implementation: precache properties if possible
        if (!items.isEmpty() && items.iterator().next() instanceof DefaultDataItem_OLD) {
            for (T item : items) {
                try {
                    if (item instanceof DefaultDataItem_OLD) {
                        ((DefaultDataItem_OLD) item).precacheAllProperties();
                    }
                } catch (Exception ex) {
                    // Ignore errors in pre-processing
                }
            }
        }
    }

    /**
     * Hook method for processing each item during batch addition Subclasses can
     * override this to implement specialized behavior
     */
    protected void processItemInBatch(T item) {
        // Default implementation does nothing
    }

    /**
     * Hook method for post-processing after all items are added in batch
     * Subclasses can override this to implement specialized behavior
     */
    protected void postProcessBatch(Collection<T> addedItems) {
        // Default implementation does nothing
    }

    /**
     * Updates dataset properties in batches for better performance. Add this to
     * DefaultDataset class.
     */
    public void updateDatasetPropertiesInBatches() {
        datasetProperties.clear();

        // First gather all unique properties in one pass
        Set<GenericProperty> uniqueProperties = new HashSet<>();
        int totalItems = data.size();
        int batchSize = Math.min(2000, totalItems / 10);

        for (int i = 0; i < totalItems; i += batchSize) {
            int end = Math.min(i + batchSize, totalItems);
            for (int j = i; j < end; j++) {
                IDataItem_OLD dataItem = data.get(j);
                uniqueProperties.addAll(dataItem.getProperties());
            }

            // Yield occasionally
            if (i > 0 && i % 10000 == 0) {
                try {
                    Thread.sleep(1);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }

        // Now process each property
        uniqueProperties.forEach((property) -> {
            DatasetPropertyValues datasetPropertyValues = new DatasetPropertyValues(property);
            datasetProperties.put(property, datasetPropertyValues);

            if (property instanceof QuantitativeProperty_OLD) {
                datasetPropertyValues.range = getPropertyValuesRangeInBatches(
                        PropertyController_OLD.getDefault().getIdentifier(property), false);
                datasetPropertyValues.rangeFilter = new Range(
                        datasetPropertyValues.range.getLowerBound(),
                        datasetPropertyValues.range.getUpperBound());
            } else if (property instanceof CategoricalProperty_OLD) {
                datasetPropertyValues.categoricalValues = getPropertyCategoricalValuesInBatches(
                        PropertyController_OLD.getDefault().getIdentifier(property), false);
                datasetPropertyValues.categoricalFilter = new HashSet<>(
                        datasetPropertyValues.categoricalValues);
            }
        });
    }

    /**
     * Optimized version of getPropertyValuesRange that processes in batches.
     * Add this to DefaultDataset class.
     */
    public Range getPropertyValuesRangeInBatches(IPropertyID propertyID, boolean visibleOnly) {
        QuantitativeProperty_OLD<? extends IDataItem_OLD> property
                = PropertyController_OLD.getDefault().getQuantitativeProperty(propertyID);

        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;

        int totalItems = data.size();
        if (totalItems == 0 || (visibleOnly && !hasVisibleItems())) {
            return new Range(0, 0);
        }

        int batchSize = Math.min(2000, totalItems / 10);

        for (int i = 0; i < totalItems; i += batchSize) {
            int end = Math.min(i + batchSize, totalItems);
            for (int j = i; j < end; j++) {
                T dataItem = data.get(j);
                if (!visibleOnly || dataItem.isVisible()) {
                    if (dataItem.getProperties().contains(property)) {
                        try {
                            double value = dataItem.getPropertyValue(property).doubleValue();
                            min = Math.min(min, value);
                            max = Math.max(max, value);
                        } catch (Exception e) {
                            // Skip on error
                        }
                    }
                }
            }
        }

        return min < max ? new Range(min, max) : new Range(0, 0);
    }

    /**
     * Optimized version of getPropertyCategoricalValues that processes in
     * batches. Add this to DefaultDataset class.
     */
    public Set<String> getPropertyCategoricalValuesInBatches(IPropertyID propertyID, boolean visibleOnly) {
        CategoricalProperty_OLD<? extends IDataItem_OLD> property
                = PropertyController_OLD.getDefault().getCategoricalProperty(propertyID);

        Set<String> categoricalValues = new HashSet<>();

        int totalItems = data.size();
        if (totalItems == 0 || (visibleOnly && !hasVisibleItems())) {
            return categoricalValues;
        }

        int batchSize = Math.min(2000, totalItems / 10);

        for (int i = 0; i < totalItems; i += batchSize) {
            int end = Math.min(i + batchSize, totalItems);
            for (int j = i; j < end; j++) {
                T dataItem = data.get(j);
                if (!visibleOnly || dataItem.isVisible()) {
                    if (dataItem.getProperties().contains(property)) {
                        try {
                            categoricalValues.add(dataItem.getPropertyValue(property).stringValue());
                        } catch (Exception e) {
                            // Skip on error
                        }
                    }
                }
            }
        }

        return categoricalValues;
    }

    /**
     * {@inheritDoc}
     * <p>
     * The item is also removed from visible and selected sets (but no flags on
     * item are changed) and the lookup table is updated. When the item is
     * removed the dataset stops receiving events from it. The dataset
     * properties are also updated accordingly.
     *
     * @param item the data item to remove
     */
    @Override
    public void removeDataItem(T item) {
        boolean changed = data.remove(item);
        if (changed) {
            visibleItems.remove(item);
            selectedItems.remove(item);
            item.removeListener(this);
            updateDatasetProperties();
            updateLookupTable(Arrays.asList(item), false);
            fireDatasetModifiedEvent(Arrays.asList(item), true);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * The visible and selected sets as well as the lookup table are cleared.
     * When the items are removed the dataset stops receiving events from them.
     * The dataset properties are also updated accordingly (i.e. cleared).
     */
    @Override
    public void removeDataItems() {
        if (!data.isEmpty()) {
            ArrayList<IDataItem_OLD> copy = new ArrayList<>(data);
            data.forEach((dataItem) -> {
                dataItem.removeListener(this);
            });
            data.clear();
            visibleItems.clear();
            selectedItems.clear();
            lookupTable.clear();
            updateDatasetProperties();
            fireDatasetModifiedEvent(copy, true);
        }
    }

    /**
     * Updates the lookup table based on the modified (added or removed) data
     * items.
     */
    private void updateLookupTable(Collection<? extends IDataItem_OLD> items, boolean added) {
        if (added) {
            // String message = "A data item with this ID ('%s') is already in the lookup table. All data items in this dataset has to be unique.";
            items.forEach(item -> {
                // if (lookupTable.containsKey(item.getDataItemID())) {
                //     throw new IllegalStateException(String.format(message, item.getDataItemID()));
                // }
                lookupTable.put(item.getDataItemID(), (T) item);
            });
        } else {
            items.forEach(item -> {
                lookupTable.remove(item.getDataItemID());
            });
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * More formally, it returns {@code true} if the {@link #data} is empty.
     */
    @Override
    public boolean isEmpty() {
        return data.isEmpty();
    }

    /**
     * {@inheritDoc}
     * <p>
     * This method is internally using the lookup table to find if the item is
     * present.
     */
    @Override
    public boolean contains(T item) {
        return getDataItem(item.getDataItemID()) != null;
        //return data.contains(item);
    }

    /**
     * {@inheritDoc}
     * <p>
     * More formally, it returns size of {@link #data} collection.
     */
    @Override
    public int size() {
        return data.size();
    }

    /**
     * {@inheritDoc}
     * <p>
     * More formally, it returns size of {@link #visibleItems} collection.
     */
    @Override
    public int getVisibleSize() {
        return visibleItems.size();
    }

    /**
     * {@inheritDoc}
     * <p>
     * More formally, it checks if {@link #visibleItems} is non-empty.
     */
    @Override
    public boolean hasVisibleItems() {
        return !visibleItems.isEmpty();
    }

    /**
     * {@inheritDoc}
     * <p>
     * More formally, it checks if {@link #selectedItems} is non-empty.
     */
    @Override
    public boolean hasSelectedItems() {
        return !selectedItems.isEmpty();
    }

    /**
     * {@inheritDoc}
     * <p>
     * {@link #modifyFlags(boolean, boolean, boolean, GenericProperty, PropertyValue)}.
     */
    @Override
    public boolean showDataItems() {
        return modifyFlags(true, true, false, null, null);
    }

    /**
     * {@inheritDoc}
     * <p>
     * {@link #modifyFlags(boolean, boolean, boolean, GenericProperty, PropertyValue)}.
     */
    @Override
    public boolean hideDataItems() {
        return modifyFlags(true, false, false, null, null);
    }

    /**
     * {@inheritDoc}
     * <p>
     * Internally implemented by calling
     * {@link #modifyFlags(boolean, boolean, boolean, GenericProperty, PropertyValue)}.
     */
    @Override
    public boolean selectDataItems() {
        return modifyFlags(false, true, false, null, null);
    }

    /**
     * {@inheritDoc}
     * <p>
     * Internally implemented by calling
     * {@link #modifyFlags(boolean, boolean, boolean, GenericProperty, PropertyValue)}.
     */
    @Override
    public boolean deselectDataItems() {
        return modifyFlags(false, false, false, null, null);
    }

    /**
     * {@inheritDoc}
     * <p>
     * Internally implemented by calling
     * {@link #modifyFlags(boolean, boolean, boolean, GenericProperty, PropertyValue)}.
     */
    @Override
    public boolean selectDataItems(GenericProperty property, PropertyValue_OLD value) {
        return modifyFlags(false, true, false, property, value);
    }

    /**
     * {@inheritDoc}
     * <p>
     * Internally implemented by calling
     * {@link #modifyFlags(boolean, boolean, boolean, GenericProperty, PropertyValue)}.
     */
    @Override
    public boolean deselectDataItems(GenericProperty property, PropertyValue_OLD value) {
        return modifyFlags(false, false, false, property, value);
    }

    /**
     * {@inheritDoc}
     * <p>
     * Internally implemented by calling
     * {@link #modifyFlags(boolean, boolean, boolean, GenericProperty, PropertyValue)}.
     */
    @Override
    public boolean showSelectedItems() {
        return modifyFlags(true, true, true, null, null);
    }

    /**
     * The actual implementation for {@link #showDataItems()},
     * {@link #hideDataItems()}, {@link #selectDataItems()},
     * {@link #deselectDataItems()}, {@link #selectDataItems(GenericProperty,PropertyValue)},
     * and {@link #deselectDataItems(GenericProperty,PropertyValue)} methods.
     * <p>
     * Note that the method suppresses cascading of notifications. The
     * individual data items notification will still be fired but will not
     * propagate outside this dataset. Instead a summary notification will be
     * fired at the end if anything was changed.
     *
     * @param visibility if {@code true} the visibility flag will be modified;
     * otherwise the selection flag will be modified
     * @param value the new value for the flag
     * @param sync if {@code true} the passed {@code value} will be ignored and
     * instead the selection and visibility flags will be synchronized
     * @param property the property that will be used to filter data items; if
     * {@code null} no filtering will be done
     * @param propertyValue the property value that will be used to filter data
     * items; if {@code null} no filtering will be done
     */
    private boolean modifyFlags(boolean visibility, boolean value, boolean sync, GenericProperty property, PropertyValue_OLD propertyValue) {
        // Suppresses the notifications on the dataset.
        disableBroadcast();

        ArrayList<IDataItem_OLD> modified = new ArrayList<>();
        for (IDataItem_OLD item : data) {
            if (property == null || propertyValue == null || item.getPropertyValue(property).equals(value)) {
                if (visibility) {
                    if (item.setVisibility(sync ? item.isSelected() : value)) {
                        modified.add(item);
                    }
                } else {
                    if (item.setSelection(sync ? item.isVisible() : value)) {
                        modified.add(item);
                    }
                }
            }
        }

        // Allows notifications on the dataset and fires dataset items modified event if needed.
        restoreBroadcast();
        if (!modified.isEmpty()) {
            fireDatasetItemsVisibilityModifiedEvent(modified);
        }

        return !modified.isEmpty();
    }

    /**
     * {@inheritDoc}
     * <p>
     * Internally calls {@link #sort(java.util.SortedSet)} method.
     *
     * @throws IllegalArgumentException if {@code property} is {@code null}
     */
    @Override
    public void sort(GenericProperty property) {
        Assert.nonNullArgument(property, "property");

        SortedSet<GenericProperty> set = new TreeSet();
        set.add(property);
        sort(set);
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException if {@code properties} is {@code null}
     */
    @Deprecated
    @Override
    public void sort(SortedSet<GenericProperty> properties) {
        sortingProperties = Assert.nonNullArgument(properties, "properties");

        data.sort(new PropertyValueComparator(sortingProperties));
        repaintJFreeChart();
        onSorted();
    }

    /**
     * This method is invoked when the dataset is sorted by a property. By
     * default there is no reaction to this event.
     */
    public void onSorted() {
    }

    ////////////////////////////////////////////////////////////////////////////
    //////////////////////////// PROPERTIES HANDLING ///////////////////////////
    ////////////////////////////////////////////////////////////////////////////
    /**
     * {@inheritDoc}
     */
    @Override
    public Map<PropertyValue_OLD, HashSet<T>> getLookupTable(GenericProperty property) {
        Map<PropertyValue_OLD, HashSet<T>> table = new LinkedHashMap<>();
        data.forEach((item) -> {
            CollectionUtils.addToMapOfHashSets(table, item.getPropertyValue(property), item);
        });
        return table;
    }

    /**
     * Updates the set of all properties that are used to represent data items
     * stored in this dataset.
     * <p>
     * When the set is updated all cached values will be discarded as well.
     */
    public void updateDatasetProperties() {
        datasetProperties.clear();

        Set<GenericProperty> uniqueProperties = new HashSet<>();
        data.forEach((dataItem) -> {
            uniqueProperties.addAll(dataItem.getProperties());
        });

        uniqueProperties.forEach((property) -> {
            DatasetPropertyValues datasetPropertyValues = new DatasetPropertyValues(property);
            datasetProperties.put(property, datasetPropertyValues);

            if (property instanceof QuantitativeProperty_OLD) {
                datasetPropertyValues.range = getPropertyValuesRange(PropertyController_OLD.getDefault().getDefault().getIdentifier(property), false);
                datasetPropertyValues.rangeFilter = new Range(datasetPropertyValues.range.getLowerBound(), datasetPropertyValues.range.getUpperBound());
            } else if (property instanceof CategoricalProperty_OLD) {
                datasetPropertyValues.categoricalValues = getPropertyCategoricalValues(PropertyController_OLD.getDefault().getDefault().getIdentifier(property), false);
                datasetPropertyValues.categoricalFilter = new HashSet<>(datasetPropertyValues.categoricalValues);
            }
        });
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public SortedSet<GenericProperty> getDataItemsProperties() {
        return (SortedSet) datasetProperties.keySet();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean containsDataItemsWithProperty(GenericProperty property) {
        return datasetProperties.keySet().contains(property);
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException if {@code property} is {@code null} or
     * there is not a single data item in the dataset which would posses such
     * property
     */
    @Override
    public DatasetPropertyValues getDatasetPropertyValues(GenericProperty property) throws IllegalArgumentException {
        Assert.nonNullArgument(property, "property");
        if (!datasetProperties.keySet().contains(property)) {
            throw new IllegalArgumentException("Not a single data item in the dataset posses the specified property (" + property.getName() + ").");
        }
        return datasetProperties.get(property);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public SortedSet<GenericProperty> getSortProperties() {
        return sortingProperties;
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException if {@code property} is {@code null}
     * @throws IllegalArgumentException if {@code item} is {@code null}
     */
    @Override
    public double getNormalizedPropertyValue(QuantitativeProperty_OLD<IDataItem_OLD> property, IDataItem_OLD item) throws IllegalArgumentException {
        Assert.nonNullArgument(property, "property");
        Assert.nonNullArgument(item, "item");

        double value = item.getPropertyValue(property);
        Range propertyRange = getPropertyValuesRange(property, false);
        if (propertyRange.getLength() != 0) {
            return (value - propertyRange.getLowerBound()) / (propertyRange.getUpperBound() - propertyRange.getLowerBound());
        } else {
            return 1f;
        }
    }

    /**
     * {@inheritDoc }
     *
     * @throws IllegalArgumentException if the {@code property} is {@code null}
     * or there is not a single data item in the dataset which would posses such
     * property
     */
    @Override
    public Range getPropertyValuesRange(QuantitativeProperty_OLD<? extends IDataItem_OLD> property, boolean visibleOnly) throws IllegalArgumentException {
        // Takes care of throwing exceptions.
        DatasetPropertyValues datasetPropertyValues = getDatasetPropertyValues(property);

        // Returns the values if precomputed.
        if (visibleOnly && datasetPropertyValues.visibleRange != null) {
            return datasetPropertyValues.visibleRange;
        } else if (!visibleOnly && datasetPropertyValues.range != null) {
            return datasetPropertyValues.range;
        }

        // If not cached (or forced to recalculate), compute the new range
        Range computedRange = null; // Default to null, meaning no valid range found yet
        if (data.isEmpty() || (visibleOnly && !hasVisibleItems())) {
            // No data or no visible items to compute range from
            LOG.log(Level.INFO, "getPropertyValuesRange for {0} (visibleOnly={1}): No data or no visible items. Returning (0,0).", new Object[]{property.getName(), visibleOnly});
            computedRange = new Range(0, 0); // Consistent with JFreeChart expectations for empty
        } else {
            double min = Double.POSITIVE_INFINITY;
            double max = Double.NEGATIVE_INFINITY;
            boolean foundAnyValidValue = false; // Track if we find any non-NaN value
            for (T dataItem : data) {
                if (!visibleOnly || dataItem.isVisible()) { // Filter by visibility if requested
                    if (dataItem.getProperties().contains(property)) {
                        // CRUCIAL: Use the item's getPropertyValue, which for NMADataItem is overridden
                        PropertyValue_OLD pValue = dataItem.getPropertyValue(property);
                        if (pValue != null && pValue.doubleValue() != null && !pValue.doubleValue().isNaN()) {
                            double value = pValue.doubleValue();
                            if (value < min) {
                                min = value;
                            }
                            if (value > max) {
                                max = value;
                            }
                            foundAnyValidValue = true;
                        }
                    }
                }
            }
            // Only create a new range if we found valid values
            if (foundAnyValidValue) {
                computedRange = new Range(min, max);
            } else {
                // All values were NaN, or no items had the property/were visible
                // Stick with default (0,0) or handle as appropriate (e.g., return null to indicate no valid range)
                LOG.log(Level.WARNING, "For property {0} (visibleOnly={1}), no valid (non-NaN) values found. Resulting range will be (0,0).", new Object[]{property.getName(), visibleOnly});
                computedRange = new Range(0, 0); // Default for no valid data
            }
        }

        if (visibleOnly) {
            datasetPropertyValues.visibleRange = computedRange;
        } else {
            // datasetPropertyValues.range is already set by NMADataset.updateDatasetProperties
            // However, if this method was called with visibleOnly=false and .range was null, we'd set it here.
            // For consistency, ensure it's set if it was calculated.
            if (datasetPropertyValues.range == null) {
                datasetPropertyValues.range = computedRange;
            }
        }

        return computedRange;
    }

    /**
     * {@inheritDoc }
     *
     * @throws IllegalArgumentException if the property registered with the
     * given ID is not instance of {@link QuantitativeProperty_OLD}
     */
    @Override
    public Range getPropertyValuesRange(IPropertyID propertyID, boolean visibleOnly) throws IllegalArgumentException {
        return getPropertyValuesRange(PropertyController_OLD.getDefault().getQuantitativeProperty(propertyID), visibleOnly);
    }

    /**
     * {@inheritDoc }
     *
     * @throws IllegalArgumentException if the {@code property} is {@code null}
     * or there is not a single data item in the dataset which would posses such
     * property
     */
    @Override
    public Set<String> getPropertyCategoricalValues(CategoricalProperty_OLD<IDataItem_OLD> property, boolean visibleOnly) throws IllegalArgumentException {
        // Takes care of throwing exceptions.
        DatasetPropertyValues datasetPropertyValues = getDatasetPropertyValues(property);

        // Returns the values if precomputed.
        if (visibleOnly && datasetPropertyValues.visibleCategoricalValues != null) {
            return datasetPropertyValues.visibleCategoricalValues;
        } else if (!visibleOnly && datasetPropertyValues.categoricalValues != null) {
            return datasetPropertyValues.categoricalValues;
        }

        // Computes the new range if needed.
        Set<String> categoricalValues = new HashSet<>();
        if (data.isEmpty() || (visibleOnly && !hasVisibleItems())) {
            // returns the default empty set 
        } else {
            for (T dataItem : data) {
                if (!visibleOnly || dataItem.isVisible()) {
                    if (dataItem.getProperties().contains(property)) { // Allows to have different data items in the dataset
                        categoricalValues.add(dataItem.getPropertyValue(property));
                    }
                }
            }
        }

        if (visibleOnly) {
            datasetPropertyValues.visibleCategoricalValues = categoricalValues;
        } else {
            datasetPropertyValues.categoricalValues = categoricalValues;
        }

        return categoricalValues;
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException if the property registered with the
     * given ID is not instance of {@link CategoricalProperty_OLD}
     */
    @Override
    public Set<String> getPropertyCategoricalValues(IPropertyID propertyID, boolean visibleOnly) throws IllegalArgumentException {
        return getPropertyCategoricalValues(PropertyController_OLD.getDefault().getCategoricalProperty(propertyID), visibleOnly);
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException if {@code property} is {@code null} or
     * there is not a single data item in the dataset which would posses such
     * property.
     */
    @Override
    public Range getRangeFilter(GenericProperty property) throws IllegalArgumentException {
        // Takes care of throwing the exceptions.
        DatasetPropertyValues datasetPropertyValues = getDatasetPropertyValues(property);

        return datasetPropertyValues.rangeFilter;
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException if {@code property} is {@code null} or
     * there is not a single data item in the dataset which would posses such
     * property
     * @throws IllegalArgumentException if {@code range} is {@code null}
     */
    @Override
    public void setRangeFilter(GenericProperty property, Range range) throws IllegalArgumentException {
        // Takes care of throwing exceptions.
        DatasetPropertyValues datasetPropertyValues = getDatasetPropertyValues(property);
        Assert.nonNullArgument(range, "range");

        // Makes sure we can used this property as a filter.
        datasetPropertyValues.isFilter = true;
        if (!datasetPropertyValues.rangeFilter.equals(range)) {
            datasetPropertyValues.rangeFilter = range;
            updateVisibilityBasedOnFilters();
        }
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException if {@code property} is {@code null} or
     * there is not a single data item in the dataset which would posses such
     * property
     */
    @Override
    public Set<String> getCategoricalFilter(CategoricalProperty_OLD<? extends IDataItem_OLD> property) {
        // Takes care of throwing exceptions.
        DatasetPropertyValues datasetPropertyValues = getDatasetPropertyValues(property);
        return datasetPropertyValues.categoricalFilter;
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException if {@code property} is {@code null} or
     * there is not a single data item in the dataset which would posses such
     * property
     * @throws IllegalArgumentException if {@code value} is {@code null} or an
     * empty string
     */
    @Override
    public void setCategoricalFilter(CategoricalProperty_OLD<? extends IDataItem_OLD> property, String value, boolean valid) {
        // Takes care of throwing exceptions.
        DatasetPropertyValues datasetPropertyValues = getDatasetPropertyValues(property);
        Assert.nonEmpty(value, "value");

        // Makes sure we can used this property as a filter.
        datasetPropertyValues.isFilter = true;

        if (valid) { // The property value should be visible.
            if (!datasetPropertyValues.categoricalFilter.contains(value)) {
                datasetPropertyValues.categoricalFilter.add(value);
                updateVisibilityBasedOnFilters();
            }
        } else { // The property value should NOT be visible.
            if (datasetPropertyValues.categoricalFilter.contains(value)) {
                datasetPropertyValues.categoricalFilter.remove(value);
                updateVisibilityBasedOnFilters();
            }
        }
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException if {@code property} is {@code null} or
     * there is not a single data item in the dataset which would posses such
     * property
     */
    @Override
    public void invertFilterRange(GenericProperty property) throws IllegalArgumentException {
        // Takes care of throwing exception.
        DatasetPropertyValues datasetPropertyValues = getDatasetPropertyValues(property);

        datasetPropertyValues.invertFilterThreshold();
        updateVisibilityBasedOnFilters();
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException if {@code property} is {@code null} or
     * there is not a single data item in the dataset which would posses such
     * property
     */
    @Override
    public boolean hasInvertedFilterRange(GenericProperty property) {
        // Takes care of throwing exception.
        DatasetPropertyValues datasetPropertyValues = getDatasetPropertyValues(property);

        return datasetPropertyValues.isRangeFilterInverted;
    }

    /**
     * Updates the visibility of data items based on the current settings of
     * filter thresholds for all properties. An item will be visible only if it
     * passes all test.
     */
    protected void updateVisibilityBasedOnFilters() {
        // Suppresses the notifications to avoid redrawing the chart multiple times.
        disableBroadcast();
        ArrayList<IDataItem_OLD> modified = new ArrayList<>();
        for (T item : data) {
            boolean visible = true;
            for (GenericProperty property : datasetProperties.keySet()) {
                if (datasetProperties.get(property).isFilter) {
                    // Applis filter only if suitable.
                    if (item.getProperties().contains(property)) {
                        if (property instanceof QuantitativeProperty_OLD) {
                            QuantitativeProperty_OLD quantitativeProperty = (QuantitativeProperty_OLD) property;

                            double value = item.getPropertyValue(quantitativeProperty);
                            Range filterRange = datasetProperties.get(property).rangeFilter;
                            boolean isInside = value >= filterRange.getLowerBound() && value <= filterRange.getUpperBound();
                            boolean valid = datasetProperties.get(property).isRangeFilterInverted ? !isInside : isInside;
                            if (!valid) {
                                visible = false;
                                break; // single fail is enough
                            }
                        } else if (property instanceof CategoricalProperty_OLD) {
                            CategoricalProperty_OLD categoricalProperty = (CategoricalProperty_OLD) property;
                            String value = item.getPropertyValue(categoricalProperty);
                            if (!datasetProperties.get(property).categoricalFilter.contains(value)) {
                                visible = false;
                                break; // single fail is enough
                            }
                        }
                    }
                }
            }
            if (item.setVisibility(visible)) {
                modified.add(item);
            }
        }

        // Allow notifications and manually fires the dataset items modified event.
        restoreBroadcast();

        fireDatasetItemsVisibilityModifiedEvent(modified);
    }

    ////////////////////////////////////////////////////////////////////////////
    ////////////////////////////// EVENTS ///////////////////////////////////
    ////////////////////////////////////////////////////////////////////////////
    /**
     * {@inheritDoc}
     * <p>
     * The notification happens only if the {@link #canBroadcast()} returns
     * {@code true}) and the {@code items} was not empty. The method also fires
     * the {@code JFreeChart} "dataset changed event" to ensure that registered
     * plots will be repainted.
     *
     * @throws IllegalArgumentException if {@code items} is {@code null}
     */
    @Override
    public void fireDatasetModifiedEvent(Collection<? extends IDataItem_OLD> items, boolean removed) throws IllegalArgumentException {
        Assert.nonNullArgument(items, "items");

        if (canBroadcast() && !items.isEmpty()) {
            getSpecificListeners(DatasetEventListener.class).forEach((listener) -> {
                listener.onDatasetModified(this, items, removed);
            });
            repaintJFreeChart();
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * The notification happens only if the {@link #canBroadcast()} returns
     * {@code true}) and the {@code items} was not empty. The method also fires
     * the {@code JFreeChart} "dataset changed event" to ensure that registered
     * plots will be repainted.
     *
     * @throws IllegalArgumentException if {@code items} is {@code null}
     */
    @Override
    public void fireDatasetItemsVisibilityModifiedEvent(Collection<? extends IDataItem_OLD> items) throws IllegalArgumentException {
        Assert.nonNullArgument(items, "items");

        if (canBroadcast() && !items.isEmpty()) {
            getSpecificListeners(DatasetEventListener.class)
                    .forEach((listener) -> {
                        listener.onDatasetItemsVisibilityModified(this, items);
                    });
            repaintJFreeChart();
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * The notification happens only if the {@link #canBroadcast()} returns
     * {@code true}) and the {@code items} was not empty. The method also fires
     * the {@code JFreeChart} "dataset changed event" to ensure that registered
     * plots will be repainted.
     *
     * @throws IllegalArgumentException if {@code items} is {@code null}
     */
    @Override
    public void fireDatasetItemsSelectionModifiedEvent(Collection<? extends IDataItem_OLD> items) throws IllegalArgumentException {
        Assert.nonNullArgument(items, "items");

        if (canBroadcast() && !items.isEmpty()) {
            getSpecificListeners(DatasetEventListener.class
            ).forEach((listener) -> {
                listener.onDatasetItemsSelectionModified(this, items);
            });
            repaintJFreeChart();
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * The notification happens only if the {@link #canBroadcast()} returns
     * {@code true}).
     */
    @Override
    public void repaintJFreeChart() {
        if (canBroadcast()) {
            jFreeChartListeners.forEach((listener) -> {
                listener.datasetChanged(new DatasetChangeEvent(this, this));
            });
        }
    }

    ////////////////////////////////////////////////////////////////////////////
    //////////////////////////// EXPORT / IMPORT ///////////////////////////////
    ////////////////////////////////////////////////////////////////////////////
    /**
     * {@inheritDoc}
     * <p>
     * Exports the dataset into a CSV file. The file format is enforced.
     */
    @Override
    public File exportCSV(File file) {
        // Enforces csv extendsion.
        if (!FilenameUtils.getExtension(file.getName()).equalsIgnoreCase("csv")) {
            // append .csv
            file = new File(file.toString() + ".csv");
            // ALTERNATIVELY: remove the extension (if any) and replace it with ".csv"
            //file = new File(file.getParentFile(), FilenameUtils.getBaseName(file.getName()) + ".csv"); 
        }

        // Note that we need an ordered list of properties to ensure consistency.
        try (PrintWriter pw = new PrintWriter(new BufferedWriter(new FileWriter(file)))) {
            // header
            pw.println(generateExportFileHeader(
                    (SortedSet<GenericProperty>) datasetProperties.keySet()));
            // data
            exportDataItems(pw,
                    (SortedSet<GenericProperty>) datasetProperties.keySet());
        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        }

        return file;
    }

    /**
     * Generates a string that will serve as a header in the final file after
     * this datasets is exported.
     *
     * @param properties the set of properties to be included in the header
     * @return the formated header line
     */
    protected String generateExportFileHeader(SortedSet<GenericProperty> properties) {
        String prefix = "";
        StringBuilder sb = new StringBuilder();
        for (GenericProperty property : properties) {
            sb.append(prefix).append(property.getName());
            prefix = EXPORT_DELIMETER;
        }
        return sb.toString();
    }

    /**
     * Exports the data items property values into a given stream.
     *
     * @param writer the text-output stream
     * @param properties the set of properties to be exported
     */
    protected void exportDataItems(PrintWriter writer, SortedSet<GenericProperty> properties) {
        getDataItems().stream().map((dataItem) -> {
            return dataItem.exportAsString(properties);
        }).forEachOrdered((sb) -> {
            writer.println(sb);
        });
    }

    /**
     * {@inheritDoc}
     * <p>
     * The importing was implemented only for purpose of freegidization project
     * and needs to be updated
     */
    @Override
    public void importCSV(File file) {
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            boolean header = true;
            String line;
            List<GenericProperty> properties = new ArrayList<>();
            List<T> items = new ArrayList<>();
            while ((line = br.readLine()) != null) {
                if (header) {
                    String[] propertyNames = line.split(EXPORT_DELIMETER);
                    for (String propertyName : propertyNames) {
                        GenericProperty property = PropertyController_OLD.getDefault().getDefault().findProperty(propertyName);
                        if (property != null) {
                            properties.add(property);
                        }
                    }
                    header = false;
                } else {
                    items.add(importDataItemCSV(line, properties));
                }
            }
            addDataItems(items);
        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        }
    }

    /**
     * TODO JavaDoc The importing was implemented only for purpose of
     * freegidization project and needs to be updated
     */
    protected T importDataItemCSV(String string, List<GenericProperty> properties) {
        throw new UnsupportedOperationException("If you want to use the import/export your dataset needs to override 'importDataItemCSV' method.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException if the {@code dataset} is {@code null}
     * @throws IllegalArgumentException if the {@code property} is {@code null}
     */
    @Override
    public void synchronize(DefaultDataset<? extends IDataItem_OLD> dataset, GenericProperty property) throws IllegalArgumentException, IllegalStateException {
        Assert.nonNullArgument(dataset, "dataset");
        Assert.nonNullArgument(property, "property");

        Map<PropertyValue_OLD, Boolean> visibilityLookupTable = new HashMap<>();
        Map<PropertyValue_OLD, Boolean> selectionLookupTable = new HashMap<>();

        String message = "The given property (" + property.getName() + ") has not unique visibility or selection flags across the dataset.";
        for (IDataItem_OLD dataItem : dataset.getDataItems()) {
            PropertyValue_OLD propertyValue = dataItem.getPropertyValue(property);

            // Checks consistency.
            if (visibilityLookupTable.containsKey(propertyValue) && visibilityLookupTable.get(propertyValue) != dataItem.isVisible()) {
                // throw new IllegalStateException(message);
                LOG.log(Level.SEVERE, message);
            }
            if (selectionLookupTable.containsKey(propertyValue) && selectionLookupTable.get(propertyValue) != dataItem.isSelected()) {
                // throw new IllegalStateException(message);
                LOG.log(Level.SEVERE, message);
            }

            // Stores the values.
            visibilityLookupTable.put(propertyValue, dataItem.isVisible());
            selectionLookupTable.put(propertyValue, dataItem.isSelected());
        }

        // Suppresses the notifications on the dataset.
        disableBroadcast();

        // Runs the synchronization
        ArrayList<IDataItem_OLD> itemsVisibilityModified = new ArrayList<>();
        ArrayList<IDataItem_OLD> itemsSelectionModified = new ArrayList<>();
        boolean modified = false;
        for (IDataItem_OLD item : getDataItems()) {
            PropertyValue_OLD propertyValue = item.getPropertyValue(property);

            if (!visibilityLookupTable.containsKey(propertyValue) || !selectionLookupTable.containsKey(propertyValue)) {
                // TODO enable programmer to choose what will happen in this case.
                //throw new IllegalStateException("The reference dataset does not contains data item with a property value " + propertyValue.stringValue() + ".");
                LOG.log(Level.SEVERE,
                        new StringBuilder()
                                .append("The reference dataset does not contains data item with a property value ")
                                .append(propertyValue.stringValue())
                                .append(".").toString());
                continue;
            }

            if (item.setVisibility(visibilityLookupTable.get(propertyValue))) {
                itemsVisibilityModified.add(item);
            }
            if (item.setSelection(selectionLookupTable.get(propertyValue))) {
                itemsSelectionModified.add(item);
            }
        }

        // Allows notifications on the dataset and fires dataset items modified event if needed.
        restoreBroadcast();
        if (!itemsVisibilityModified.isEmpty()) {
            fireDatasetItemsVisibilityModifiedEvent(itemsVisibilityModified);
        }
        if (!itemsSelectionModified.isEmpty()) {
            fireDatasetItemsSelectionModifiedEvent(itemsSelectionModified);
        }

    }

    ////////////////////////////////////////////////////////////////////////////
    ////////////// Dataset (JFreeChart) Interface Implementation ///////////////
    ////////////////////////////////////////////////////////////////////////////
    /**
     * {@inheritDoc}
     */
    @Override
    public void addChangeListener(DatasetChangeListener listener) {
        jFreeChartListeners.add(listener);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeChangeListener(DatasetChangeListener listener) {
        jFreeChartListeners.remove(listener);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DatasetGroup getGroup() {
        return group;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setGroup(DatasetGroup group) {
        this.group = group;
    }

    ////////////////////////////////////////////////////////////////////////////
    ////////////// DataItemEventListener Interface Implementation //////////////
    ////////////////////////////////////////////////////////////////////////////
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the set of selected items will be updated and all listener
     * will be notified that the selection of a data item in this dataset was
     * modified.
     */
    @Override
    public void onDataItemSelectionChanged(IDataItem_OLD item) {
        if (item.isSelected()) {
            selectedItems.add((T) item);
        } else {
            selectedItems.remove((T) item);
        }

        fireDatasetItemsSelectionModifiedEvent(Arrays.asList(item));
    }

    /**
     * {@inheritDoc}
     * <p>
     * When fired the item is removed from visible items and the cached value of
     * the visible range is discarded. All listener will be notified that the
     * visibility of a data item in this dataset was modified.
     */
    @Override
    public void onDataItemVisibilityChanged(IDataItem_OLD item) {
        if (item.isVisible()) {
            visibleItems.add((T) item);
        } else {
            visibleItems.remove((T) item);
        }
        // Invalidates cached visible ranges for involved properties.
        item.getProperties().forEach(property -> {
            if (datasetProperties.containsKey(property)) {
                datasetProperties.get(property).visibleRange = null;
                datasetProperties.get(property).visibleCategoricalValues = null;
            }
        });

        // Fires data items modified event which also requests repaiting via jFreeChart event.
        fireDatasetItemsVisibilityModifiedEvent(Arrays.asList(item));
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the properties of this dataset will be updated.
     */
    @Override
    public void onDataItemPropertyChanged(IDataItem_OLD item) {
        updateDatasetProperties();
    }

    ////////////////////////////////////////////////////////////////////////////
    //////////////////// Iterable Interface Implementation /////////////////////
    ////////////////////////////////////////////////////////////////////////////
    /**
     * {@inheritDoc}
     */
    @Override
    public Iterator<T> iterator() {
        return data.iterator();
    }

    /**
     * Returns a new instance of a default data item that will be used when
     * loading dataset from the workspace.
     *
     * @param propertyIDs the collection of properties describing this data item
     * @return the new instance of a default data item
     */
    public T getDefaultWorkspaceDataItem(IPropertyID... propertyIDs) {
        return (T) new DefaultDataItem_OLD(propertyIDs); // this may cause some problems TODO fix this - maybe force override
    }
}
