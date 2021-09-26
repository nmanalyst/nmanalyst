package cz.visitlab.visualization.data;

import cz.visitlab.visualization.data.aggregation.EAggregationMethod;
import cz.visitlab.core.collections.CollectionUtils;
import cz.visitlab.core.collections.NestedHashMap;
import cz.visitlab.core.events.NotificationBroadcasterAdapter;
import cz.visitlab.core.util.CodeUtils;
import cz.visitlab.visualization.axis.Axis;
import cz.visitlab.visualization.axis.SortingOrder;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.dataitem.IDataItemEventListener;
import cz.visitlab.visualization.filter.Filter;
import cz.visitlab.visualization.filter.FilterOperation;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.PropertyController;
import cz.visitlab.visualization.properties.DataItemComparator;
import cz.visitlab.visualization.properties.ScalarProperty;
import cz.visitlab.visualization.properties.values.ComposedValue;
import cz.visitlab.visualization.properties.values.PropertyValue;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.NonNull;
import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;

/**
 * The default implementation of {@link IDataContainer} that can be used as a base class for all data containers.
 * <p>
 * Each container extending this class can register listeners (typically {@link IDataContainerEventListener}) that will
 * be notified when the data container is modified.
 *
 * @param <T> the type of data items stored in this data container
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class DefaultDataContainer<T extends IDataItem> extends NotificationBroadcasterAdapter implements IDataContainer<T>, IDataItemEventListener<T> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The storage buffer for the data.
     */
    protected HashSet<T> data = new HashSet<>(); // CopyOnWriteArrayList<DataItem> data = new CopyOnWriteArrayList<>()
    /**
     * The lookup table allowing to quickly query items according to a property value.
     */
    private NestedHashMap<IPropertyID, PropertyValue, HashSet<T>> lookuptable = new NestedHashMap<>();
    /**
     * The map caching the previously computed axes.
     */
    private NestedHashMap<IPropertyID, Boolean, Axis> axes = new NestedHashMap<>();
    /**
     * The map caching the previously requested data items according to specific sorting rules and filters.
     */
    private NestedHashMap<SortingRules, Filter, Collection<T>> cache = new NestedHashMap<>();
    /**
     * The map caching various aggregated values for each property.
     */
    private NestedHashMap<IPropertyID, EAggregationMethod, Double> aggregates = new NestedHashMap<>();
    /**
     * The map caching the previously computed unique property values sorted according to specific sorting rules.
     */
    private NestedHashMap<IPropertyID, SortingRules, List<PropertyValue>> sortedUniqueValues = new NestedHashMap<>();
    /**
     * The map caching the previously computed unique property values sorted according to specific sorting rules.
     */
    private NestedHashMap<IPropertyID, SortingRules, HashMap<PropertyValue, Integer>> sortedUniqueValuesIndices = new NestedHashMap<>();

//==============================================================================
// Methods
//==============================================================================
    /**
     * Adds a specified data item to the lookup table.
     *
     * @param item the item that to be added
     */
    protected void addToLookupTable(@NonNull T item) {
        item.getProperties().forEach(property -> {
            PropertyValue value = item.getPropertyValue(property);
            if (!lookuptable.containsKey(property)) {
                lookuptable.put(property, new HashMap<>());
            }

            // unfold composed values
            if (value instanceof ComposedValue) {
                for (PropertyValue composed : ((ComposedValue) value).values()) {
                    CollectionUtils.addToMapOfCollections(lookuptable.get(property), composed, item, HashSet.class);
                }
            } else {
                CollectionUtils.addToMapOfCollections(lookuptable.get(property), value, item, HashSet.class);
            }
        });
    }

    /**
     * Removes a specified data item from the lookup table.
     *
     * @param item the item that to be removed
     */
    protected void removeFromLookupTable(@NonNull T item) {
        item.getProperties().forEach(property -> {
            PropertyValue value = item.getPropertyValue(property);

            // unfold composed values
            if (value instanceof ComposedValue) {
                for (PropertyValue composed : ((ComposedValue) value).values()) {
                    lookuptable.get(property).get(composed).remove(item);
                }
            } else {
                lookuptable.get(property).get(value).remove(item);
            }

            // clean up the lookup table from leftover values
            if (lookuptable.get(property).containsKey(value) && lookuptable.get(property).get(value).isEmpty()) {
                lookuptable.get(property).remove(value);
            }
            if (lookuptable.containsKey(property) && lookuptable.get(property).isEmpty()) {
                lookuptable.remove(property);
            }
        });
    }

//==============================================================================
// IDataContainer
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The data item is added if and only if it was not in the container already.
     * <p>
     * When the data items are added, the lookup table is automatically updated. Additionally, all registered listeners
     * are notified that the data container has changed - provided that the data item was actually added and that the
     * {@code notify} flag has not been set to {@code false}.
     */
    @Override
    public boolean add(@NonNull T item) {
        boolean modified = data.add(item);
        if (modified) {
            addToLookupTable(item);
            clearCache();
            IDataContainerEventListener.fireDataContainerModified(this, Arrays.asList(item), Collections.emptySet());
        }
        return modified;
    }

    /**
     * {@inheritDoc}
     * <p>
     * The data items are added if and only if they were not in the container already.
     * <p>
     * When the data items are added, the lookup table is automatically updated. Additionally, all registered listeners
     * are notified that the data container has changed - provided that at least one data item was actually added and
     * that the {@code notify} flag has not been set to {@code false}.
     */
    @Override
    public boolean add(@NonNull Collection<T> items) {
        AtomicBoolean modified = new AtomicBoolean(false);
        items.stream().forEach(item -> {
            boolean inserted = data.add(item);
            modified.set(inserted || modified.get());
            if (inserted) {
                addToLookupTable(item);
            }
        });

        if (modified.get()) {
            clearCache();
            IDataContainerEventListener.fireDataContainerModified(this, items, Collections.emptySet());
        }

        return modified.get();
    }

    /**
     * {@inheritDoc}
     * <p>
     * When the data item is removed, the lookup table is automatically updated. Additionally, all registered listeners
     * are notified that the data container has changed - provided that the data item was actually removed and that the
     * {@code notify} flag has not been set to {@code false}.
     */
    @Override
    public boolean remove(@NonNull T item) {
        boolean modified = data.remove(item);
        if (modified) {
            //updateAggregatedProperties();
            removeFromLookupTable(item);
            clearCache();
            IDataContainerEventListener.fireDataContainerModified(this, Collections.emptySet(), Arrays.asList(item));
        }
        return modified;
    }

    /**
     * {@inheritDoc}
     * <p>
     * When the data items are removed, the lookup table is automatically updated. Additionally, all registered
     * listeners are notified that the data container has changed - provided that at least one data item was actually
     * removed and that the {@code notify} flag has not been set to {@code false}.
     */
    @Override
    public boolean remove(@NonNull Collection<T> items) {
        AtomicBoolean modified = new AtomicBoolean(false);
        items.stream().forEach(item -> {
            boolean removed = data.remove(item);
            modified.set(removed || modified.get());
            if (removed) {
                removeFromLookupTable(item);
            }
        });

        if (modified.get()) {
            clearCache();
            IDataContainerEventListener.fireDataContainerModified(this, Collections.emptySet(), items);
        }
        return modified.get();
    }

    /**
     * {@inheritDoc}
     * <p>
     * When the data items are removed, all cache structures are cleared as well. Additionally, all registered listeners
     * are notified that the data container has changed - provided that the container was not already empty and that the
     * {@code notify} flag has not been set to {@code false}.
     */
    @Override
    public void clear() {
        if (!data.isEmpty()) {
            HashSet<T> copy = new HashSet<>(data);
            data.clear();
            lookuptable.clear();
            clearCache();
            IDataContainerEventListener.fireDataContainerModified(this, Collections.emptySet(), copy);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * Note that the method returns an unmodifiable (i.e., immutable) set to prevent unwanted changes that would make
     * the container inconsistent.
     */
    @Override
    public Set<T> getUnsorted() {
        return Collections.unmodifiableSet(this.data);
    }

    /**
     * {@inheritDoc}
     * <p>
     * Note that the method returns an unmodifiable (i.e., immutable) set to prevent unwanted changes that would make
     * the container inconsistent.
     */
    @Override
    public Set<T> getUnsorted(Filter filter) {
        SortingRules rules = SortingRules.UNSORTED;
        if (!cache.containsKeys(rules, filter)) {
            HashSet<T> set = new HashSet<>();
            for (T item : getUnsorted()) {
                if (testFilter(item, filter)) {
                    set.add(item);
                }
            }
            cache.put(rules, filter, set);
        }
        return Collections.unmodifiableSet((Set<T>) cache.get(rules, filter));
    }

    /**
     * {@inheritDoc}
     * <p>
     * Note that the method returns an unmodifiable (i.e., immutable) set to prevent unwanted changes that would make
     * the container inconsistent.
     */
    @Override
    public Set<T> getUnsorted(@NonNull IPropertyID property) {
        if (!lookuptable.containsKey(property)) {
            return Collections.emptySet();
        }

        HashSet<T> set = new HashSet<>();
        for (Map.Entry<PropertyValue, HashSet<T>> entry : lookuptable.get(property).entrySet()) {
            set.addAll(entry.getValue());
        }

        return Collections.unmodifiableSet(set);
    }

    /**
     * {@inheritDoc}
     * <p>
     * Note that the method returns an unmodifiable (i.e., immutable) set to prevent unwanted changes that would make
     * the container inconsistent.
     */
    @Override
    public Set<T> getUnsorted(@NonNull IPropertyID property, @NonNull PropertyValue value) {
        if (!lookuptable.containsKey(property) || !lookuptable.get(property).containsKey(value)) {
            return Collections.emptySet();
        }
        return Collections.unmodifiableSet(lookuptable.get(property).get(value));
    }

    /**
     * {@inheritDoc}
     * <p>
     * The method internally calls {@link getSorted(SortingRules)}.
     */
    @Override
    public List<T> getSorted(@NonNull IPropertyID property, @NonNull SortingOrder order) {
        SortingRules rules = new SortingRules(property, order);
        return getSorted(rules, Filter.NO_FILTER);
    }

    /**
     * {@inheritDoc}
     * <p>
     * The method internally calls {@link getSorted(SortingRules)}.
     */
    @Override
    public List<T> getSorted(@NonNull IPropertyID property, @NonNull SortingOrder order, @NonNull Filter filter) {
        SortingRules rules = new SortingRules(property, order);
        return getSorted(rules, filter);
    }

    /**
     * Returns data items sorted according to a specified property that have passed a specified filter. The data items
     * that cannot be sorted using the specified sorting rules will be ignored.<p>
     * Note that the method returns an unmodifiable (i.e., immutable) list to prevent unwanted changes that would make
     * the container inconsistent.
     *
     * @param rules  the sorting rules
     * @param filter the filter applied to the data items
     *
     * @return the sorted and filtered data items
     */
    //@Override
    private List<T> getSorted(@NonNull SortingRules rules, @NonNull Filter filter) {
        if (!cache.containsKeys(rules, filter)) {
            List<T> sortable = new ArrayList<>();
            //List<T> unsortable = new ArrayList<>();

            Set<T> items;
            if (filter != Filter.NO_FILTER) {
                items = getUnsorted(filter);
            } else {
                items = getUnsorted();
            }

            for (T item : items) {
                if (item.hasProperties(rules.getProperties())) {
                    sortable.add(item);
                } else {
                    // silently ignore
                    //unsortable.add(item);
                }
            }
            //getUnsorted().stream().filter(item -> (item.hasProperties(rules.keySet()))).forEach(items::add);
            sortable.sort(new DataItemComparator(rules));
            //sortable.addAll(unsortable);
            cache.put(rules, filter, sortable);
        }
        return Collections.unmodifiableList((List<T>) cache.get(rules, filter));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isEmpty() {
        return data.isEmpty();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean contains(@NonNull T item) {
        return data.contains(item);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean contains(@NonNull IPropertyID property) {
        return lookuptable.containsKey(property);
    }

    /**
     * {@inheritDoc}
     */
    public boolean contains(IPropertyID property, PropertyValue value) {
        return lookuptable.containsKey(property) && lookuptable.get(property).containsKey(value);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int size() {
        return data.size();
    }

    /**
     * {@inheritDoc} TODO: this is a single place where the consistency can be breached by exposing the actual axis.
     *
     * @throws IllegalStateException if the container does not contain items that would posses the specified property
     */
    @Override
    public Axis getAxis(@NonNull IPropertyID property, boolean discrete) {
        if (!lookuptable.containsKey(property)) {
            throw new IllegalStateException("The data container (" + getClass().getSimpleName() + ") does not contain items that would posses the specified property (" + property + ").");
        }
        if (!axes.containsKey(property) || !axes.get(property).containsKey(discrete)) {
            Axis axis = PropertyController.getDefault().getProperty(property).getAxis(this, discrete);
            axes.put(property, discrete, axis);
        }
        return axes.get(property).get(discrete);
    }

    /**
     * Returns a continuous axis containing information about property values aggregated over data items stored in this
     * container.
     *
     * @param property the property for which the axis is requested
     *
     * @return the continuous axis with the aggregated information
     */
//    public ContinuousAxis getContinuousAxis(@NonNull IPropertyID property) {
//        Axis axis = getAxis(property, true);
//        if (axis instanceof ContinuousAxis) {
//            return (ContinuousAxis) axis;
//        }
//        throw new IllegalArgumentException("It is impossible to generate a continuous axis for the specified property (" + property + ").");
//    }
    /**
     * Returns a discrete axis containing information about property values aggregated over data items stored in this
     * container.
     *
     * @param property the property for which the axis is requested
     *
     * @return the continuous axis with the aggregated information
     */
//    public DiscreteAxis getDiscreteAxis(@NonNull IPropertyID property) {
//        Axis axis = getAxis(property, false);
//        if (axis instanceof DiscreteAxis) {
//            return (DiscreteAxis) axis;
//        }
//        throw new IllegalArgumentException("It is impossible to generate a discrete axis for the specified property (" + property + ").");
//    }
    /**
     * {@inheritDoc}
     * <p>
     * Note that the method returns an unmodifiable (i.e., immutable) set to prevent unwanted changes that would make
     * the container inconsistent.
     *
     * @throws IllegalStateException if the container does not contain items that would posses the specified property
     */
    @Override
    public Set<PropertyValue> getUniqueValues(@NonNull IPropertyID property) {
        if (!lookuptable.containsKey(property)) {
            throw new IllegalStateException("The data container (" + getClass().getSimpleName() + ") does not contain items that would posses the specified property (" + property + ").");
        }
        return Collections.unmodifiableSet(lookuptable.get(property).keySet());
    }

    /**
     * {@inheritDoc}
     * <p>
     * Note that the method returns an unmodifiable (i.e., immutable) set to prevent unwanted changes that would make
     * the container inconsistent.
     *
     * @throws IllegalStateException if the container does not contain items that would posses the specified property
     */
    @Override
    public int getSortedValueIndex(IPropertyID property, SortingOrder order, PropertyValue value) {
        return getSortedValueIndex(property, new SortingRules(property, order), value);
    }

    /**
     * {@inheritDoc}
     * <p>
     * Note that the method returns an unmodifiable (i.e., immutable) set to prevent unwanted changes that would make
     * the container inconsistent.
     *
     * @throws IllegalStateException if the container does not contain items that would posses the specified property
     */
    @Override
    public List<PropertyValue> getSortedUniqueValues(@NonNull IPropertyID property, @NonNull SortingOrder order) {
        if (!lookuptable.containsKey(property)) {
            throw new IllegalStateException("The data container (" + getClass().getSimpleName() + ") does not contain items that would posses the specified property (" + property + ").");
        }

        SortingRules rules = new SortingRules(property, order);
        if (!sortedUniqueValues.containsKey(property) || !sortedUniqueValues.get(property).containsKey(rules)) {
            computeOrdering(property, rules);
        }
        return Collections.unmodifiableList(sortedUniqueValues.get(property).get(rules));
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalStateException if the container does not contain items that posses the specified property
     * @throws IllegalStateException if the container does not contain any item that has the specified property value
     */
    @Override
    public int getSortedValueIndex(@NonNull IPropertyID property, @NonNull SortingRules rules, @NonNull PropertyValue value) {
        if (!lookuptable.containsKey(property)) {
            throw new IllegalStateException("The data container (" + getClass().getSimpleName() + ") does not contain items that posses the specified property (" + property + ").");
        }
        if (!lookuptable.get(property).containsKey(value)) {
            throw new IllegalStateException("The data container (" + getClass().getSimpleName() + ") does not contain any item that has the specified property value (" + value + ").");
        }

        // computes the ordering if not yet computed
        if (!sortedUniqueValuesIndices.containsKey(property) || !sortedUniqueValuesIndices.get(property).containsKey(rules)) {
            computeOrdering(property, rules);
        }

        // TODO 
        if (!sortedUniqueValuesIndices.get(property).get(rules).containsKey(value)) {
            return 0;
        }

        return sortedUniqueValuesIndices.get(property).get(rules).get(value);
    }

    /**
     * Computes the ordering of unique property values based on a specified sorting rules and stores it for the later
     * use. The data items that do not posses a specified property are ignored.
     *
     * @param property the additional property that the data items have to posses
     * @param rules    the sorting rules used to determine the ordering
     */
    private void computeOrdering(@NonNull IPropertyID property, @NonNull SortingRules rules) {
        HashMap<PropertyValue, Integer> indices = new HashMap<>();
        List<PropertyValue> values = new ArrayList<>();

        int index = 0;
        for (IDataItem item : getSorted(rules, Filter.NO_FILTER)) {
            if (item.hasProperty(property)) {
                PropertyValue value = item.getPropertyValue(property);
                if (!indices.containsKey(value)) {
                    indices.put(value, index);
                    values.add(value);
                    ++index;
                }
            }
        }
        sortedUniqueValues.put(property, rules, values);
        sortedUniqueValuesIndices.put(property, rules, indices);
    }

    /**
     * {@inheritDoc}
     * <p>
     * Note that the method returns an unmodifiable (i.e., immutable) set to prevent unwanted changes that would make
     * the container inconsistent.
     */
    @Override
    public Set<IPropertyID> getDataItemsProperties() {
        return Collections.unmodifiableSet(lookuptable.keySet());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getMean(IPropertyID property) {
        if (!aggregates.containsKeys(property, EAggregationMethod.MEAN)) {
            PropertyController.getDefault().requireSpecificProperty(property, ScalarProperty.class);
            double sum = 0;
            int count = 0;

            for (IDataItem item : getUnsorted()) {
                if (item.hasProperty(property)) {
                    sum += item.getPropertyValue(property).doubleValue();
                    count++;
                }
            }
            aggregates.put(property, EAggregationMethod.MEAN, count == 0 ? 0 : sum / count);
        }
        return aggregates.get(property, EAggregationMethod.MEAN);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getMax(IPropertyID property) {
        if (!aggregates.containsKeys(property, EAggregationMethod.MAX)) {
            PropertyController.getDefault().requireSpecificProperty(property, ScalarProperty.class);
            double max = Float.NEGATIVE_INFINITY;
            for (IDataItem item : getUnsorted()) {
                if (item.hasProperty(property)) {
                    max = Math.max(max, item.getPropertyValue(property).doubleValue());
                }
            }
            aggregates.put(property, EAggregationMethod.MAX, max);
        }
        return aggregates.get(property, EAggregationMethod.MAX);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getMin(IPropertyID property) {
        if (!aggregates.containsKeys(property, EAggregationMethod.MIN)) {
            PropertyController.getDefault().requireSpecificProperty(property, ScalarProperty.class);
            double min = Float.POSITIVE_INFINITY;
            for (IDataItem item : getUnsorted()) {
                if (item.hasProperty(property)) {
                    min = Math.min(min, item.getPropertyValue(property).doubleValue());
                }
            }
            aggregates.put(property, EAggregationMethod.MIN, min);
        }
        return aggregates.get(property, EAggregationMethod.MIN);
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Removes the cached data.
     */
    protected void clearCache() {
        cache.clear();
        aggregates.clear();
        sortedUniqueValues.clear();
        sortedUniqueValuesIndices.clear();
    }

    /**
     * Creates a copy of this data container.
     * <p>
     * TODO: remove this once we solve the multichart layout problem.
     *
     * @return the copy of this data container
     */
    public DefaultDataContainer<T> copy() {
        DefaultDataContainer<T> container = new DefaultDataContainer<>();

        container.data.addAll(data);
        for (IPropertyID property : lookuptable.keySet()) {
            for (PropertyValue value : lookuptable.get(property).keySet()) {
                HashSet set = new HashSet<>(lookuptable.get(property).get(value));
                container.lookuptable.put(property, value, set);
            }
        }
        // we should probably make deep copy for other variables as well but currenly we do not modify these variables after storing them
        container.axes.putAll(axes);
        container.cache.putAll(cache);
        container.sortedUniqueValues.putAll(sortedUniqueValues);
        container.sortedUniqueValuesIndices.putAll(sortedUniqueValuesIndices);
        return container;
    }

    /**
     * Sets a content of this container to match the provided container.
     * <p>
     * TODO: remove this once we solve the multichart layout problem.
     *
     * @param other the other container.
     * @param copy  if {@code true} the copy of the data will be made; if {@code false} the actual data will be set)
     */
    public void set(DefaultDataContainer<T> other, boolean copy) {
        if (copy) {
            data.clear();
            data.addAll(other.data);
            lookuptable.clear();
            lookuptable.putAll(other.lookuptable);

            for (IPropertyID property : other.lookuptable.keySet()) {
                for (PropertyValue value : other.lookuptable.get(property).keySet()) {
                    HashSet set = new HashSet<>(other.lookuptable.get(property).get(value));
                    lookuptable.put(property, value, set);
                }
            }
            axes.clear();
            axes.putAll(other.axes);
            cache.clear();
            cache.putAll(other.cache);
            sortedUniqueValues.clear();
            sortedUniqueValues.putAll(other.sortedUniqueValues);
            sortedUniqueValuesIndices.clear();
            sortedUniqueValuesIndices.putAll(other.sortedUniqueValuesIndices);
        } else {
            data = other.data;
            lookuptable = other.lookuptable;
            axes = other.axes;
            cache = other.cache;
            sortedUniqueValues = other.sortedUniqueValues;
            sortedUniqueValuesIndices = other.sortedUniqueValuesIndices;
        }
    }

    /**
     * Tests if a data item passes a specified filter.
     *
     * @param item   the item to test
     * @param filter the filter to test the data items against
     *
     * @return {@code true} if the data item passed the filter; {@code false} otherwise
     */
    protected boolean testFilter(IDataItem item, Filter filter) {
        if (!filter.ignore(item)) {
            // tests standart filter
            if (filter.affects(item) && filter.getOperation() == FilterOperation.REMOVE) {
                return false;
            }
            // tests inverted filter
            if (!filter.affects(item) && filter.getOperation() == FilterOperation.REMOVE_COMPLEMENT) {
                return false;
            }
        }
        return true;
    }

    /**
     * {@inheritDoc}
     * <p>
     * Use with care! The property will be added into the pool of all other properties and will be automatically updated
     * when a new data item containing the property is added. Any existing axis will be overridden.
     */
    // @Override
    // public void setCustomAxis(Axis axis) {
    //     properties.put(axis.getProperty(), axis);
    // }
//============================================================================== 
// IDataItemEventListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the aggregate data item properties, lookup table, and precomputed sorting will be updated.
     */
    @Override
    public void onDataItemPropertyChanged(@NonNull T item, @NonNull IPropertyID property) {
        //updateAggregatedProperties(); // TODO consider recomputing only the changed property
        removeFromLookupTable(item);  // TODO consider recomputing only the changed property
        addToLookupTable(item);       // TODO consider recomputing only the changed property
        clearCache();
    }

//==============================================================================
// Object
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * Returns a string with information about the number of stored items and their properties.
     */
    @Override
    public String toString() {
        return "Container with " + data.size() + " items having the following properties: " + lookuptable.keySet().toString();
    }

    /**
     * {@inheritDoc}
     * <p>
     * The two data containers are considered to be the same if they have the same {@link #data}.
     */
    @Override
    public boolean equals(Object obj) {
        return CodeUtils.equalsBuilder(this, obj, () -> {
            DefaultDataContainer<?> rhs = (DefaultDataContainer<?>) obj;
            return new EqualsBuilder()
                    .append(this.data, rhs.data);
        });
    }

    /**
     * {@inheritDoc}
     * <p>
     * The hashcode is computed using the {@link #data}.
     */
    @Override
    public int hashCode() {
        return new HashCodeBuilder()
                .append(this.data)
                .toHashCode();

    }
}
