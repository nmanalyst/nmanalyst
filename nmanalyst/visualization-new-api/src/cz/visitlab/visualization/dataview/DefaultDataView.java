package cz.visitlab.visualization.dataview;

import cz.visitlab.core.collections.CollectionUtils;
import cz.visitlab.visualization.axis.ContinuousAxis;
import cz.visitlab.visualization.data.DefaultDataContainer;
import cz.visitlab.visualization.data.IDataContainer;
import cz.visitlab.visualization.data.IDataContainerEventListener;
import cz.visitlab.visualization.dataitem.ComposedDataItem;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.Property;
import cz.visitlab.visualization.properties.PropertyController;
import cz.visitlab.visualization.properties.ScalarProperty;
import cz.visitlab.visualization.filter.Filter;
import cz.visitlab.visualization.filter.FilterOperation;
import cz.visitlab.visualization.filter.PropertyFilter;
import cz.visitlab.visualization.filter.PropertyRangeFilter;
import cz.visitlab.visualization.filter.PropertyValuesFilter;
import cz.visitlab.visualization.filter.system.ClassFilter;
import cz.visitlab.visualization.properties.values.ComposedValue;
import cz.visitlab.visualization.properties.values.PropertyValue;
import cz.visitlab.visualization.properties.values.ValueCombination;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.NonNull;
import cz.visitlab.visualization.data.source.IDataSource;
import java.util.Collections;

/**
 * The default implementation of {@link IDataView} that can be used as a base class for all data views.
 *
 * @param <T> the type of data items stored in this data view
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class DefaultDataView<T extends IDataItem> extends DefaultDataContainer<T> implements IDataView<T>, IDataContainerEventListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The data source.
     */
    protected IDataSource<IDataItem> source;
    /**
     * The list of currently set filters.
     */
    private final ArrayList<Filter> filters = new ArrayList<>();
    /**
     * The set of selected data items.
     */
    protected final Set<T> selected = new HashSet<>();
    /**
     * The collection of properties used to unfold the data.
     */
    protected Collection<IPropertyID> properties = Collections.EMPTY_SET;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link DefaultDataView} for a specified data source.
     *
     * @param source the data source from which this data view will be generated
     */
    public DefaultDataView(@NonNull IDataSource<IDataItem> source) {
        this(source, new ArrayList<>(), true);
    }

    /**
     * Constructs a new {@link DefaultDataView} for a specified data source and one particular filter.
     *
     * @param source the data source from which this data view will be generated
     * @param filter the filter to use
     */
    public DefaultDataView(@NonNull IDataSource<IDataItem> source, @NonNull Filter filter) {
        this(source, Arrays.asList(filter), false);
    }

    /**
     * Constructs a new {@link DefaultDataView} for a specified data source and predefined collection of filters.
     *
     * @param source  the data source from which this data view will be generated
     * @param filters the collection of filters
     */
    public DefaultDataView(@NonNull IDataSource<IDataItem> source, @NonNull Collection<Filter> filters) {
        this(source, filters, false);
    }

    /**
     * Constructs a new {@link DefaultDataView} for a specified data source and predefined collection of filters. This
     * constructor also allows to decide if the data view should be automatically updated from the source.
     *
     * @param source  the data source from which this data view will be generated
     * @param filters the collection of filters
     * @param update  if {@code true} the data view will be updated from the source
     */
    public DefaultDataView(@NonNull IDataSource<IDataItem> source, @NonNull Collection<Filter> filters, boolean update) {
        this.source = source;
        this.source.registerListener(this);
        this.filters.addAll(filters);
        if (update) {
            updateFromSource();
        }
    }

//==============================================================================
// IDataView
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public IDataSource<IDataItem> getDataSource() {
        return source;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Set<T> getSelectedItems() {
        return selected;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isSelected(@NonNull IDataItem item) {
        return selected.contains(item);
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalStateException if the data item is not stored in this view
     */
    @Override
    public boolean select(@NonNull T item) {
        if (!contains(item)) {
            throw new IllegalArgumentException("The data item ('" + item.toString() + "') cannot be selected as it is not in the view.");
        }
        boolean selected = this.selected.add(item);
        if (selected) {
            IDataViewEventListener.fireOnDataItemsSelectionModified(this, Arrays.asList(item));
        }
        return selected;
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalStateException if the data item is not stored in this view
     */
    @Override
    public boolean deselect(@NonNull T item) {
        if (!contains(item)) {
            throw new IllegalArgumentException("The data item ('" + item.toString() + "') cannot be selected as it is not in the view.");
        }
        boolean deselected = selected.remove(item);
        if (deselected) {
            IDataViewEventListener.fireOnDataItemsSelectionModified(this, Arrays.asList(item));
        }
        return deselected;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void addFilter(@NonNull Filter filter) {
        // We require only one property filter for each property - thus we mark the existing filters for removal.      
        Set<Filter> remove = new HashSet<>();
        if (filter instanceof PropertyFilter) {
            for (Filter f : filters) {
                if (f instanceof PropertyFilter) {
                    if (((PropertyFilter) f).getProperty().equals(((PropertyFilter) filter).getProperty())) {
                        if (f.equals(filter)) {
                            // if the same filter already exists do nothing
                            // TODO: consider extending this check to all filters
                            return;
                        }
                        remove.add(f);
                    }
                }
            }
        }
        // Removes the obsolete filters.
        for (Filter f : remove) {
            filters.remove(f);
        }

        // Checks if there is a class filter already defined, as only one class fitler at a time is allowed.
        if (filter instanceof ClassFilter) {
            for (Filter f : filters) {
                if (f instanceof ClassFilter) {
                    throw new IllegalStateException("There can be only one class filter.");
                }
            }
        }

        // Inserts the filter at the correct position in the list of filters.
        if (filter.getOperation() == FilterOperation.FIX) {
            filters.add(0, filter);
        } else {
            filters.add(filter);
        }

        // Updates the data items and notifies the listenres.
        updateFromSource(); // TODO consider to require a manual call
        IDataViewEventListener.fireOnFiltersModified(this);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeFilter(@NonNull Filter filter) {
        boolean removed = filters.remove(filter);
        if (removed) {
            updateFromSource();
            IDataViewEventListener.fireOnFiltersModified(this);
        }
    }

//    /**
//     * Removes all system filters.
//     *
//     * @param update the flag determining if the data items in this view should be updated
//     */
//    public void removeSystemFilters(boolean update) {
//        for (Filter filter : new HashSet<>(filters)) {
//            if (filter.getType() == FilterType.SYSTEM) {
//                filters.remove(filter);
//            }
//        }
//        if (update) {
//            updateFromSource();
//        }
//        IDataViewEventListener.fireOnFiltersModified(this);
//    }
    /**
     * {@inheritDoc}
     */
    @Override
    public void removePropertyFilters() {
        boolean removed = false;
        for (Filter filter : new HashSet<>(filters)) {
            if (filter instanceof PropertyFilter) {
                removed = filters.remove(filter) || removed; // WARNING: lazy evaluation!
            }
        }
        if (removed) {
            updateFromSource();
        }
        IDataViewEventListener.fireOnFiltersModified(this);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PropertyFilter getFilter(@NonNull IPropertyID property) {
        for (Filter filter : filters) // TODO consider using different sets
        {
            if (filter instanceof PropertyFilter) {
                if (((PropertyFilter) filter).getProperty().equals(property)) {
                    return (PropertyFilter) filter;
                }
            }
        }

        // in case the property filter does not exist create a new one
        Property instance = PropertyController.getDefault().getProperty(property);
        if (instance instanceof ScalarProperty) {
            return new PropertyRangeFilter(property, ((ContinuousAxis) getDataSource().getAxis(property, false)).getRange(), FilterOperation.REMOVE_COMPLEMENT);
        } else {
            return new PropertyValuesFilter(property, new HashSet<>(), FilterOperation.REMOVE);
        }
    }

//==============================================================================
// IDataContainerEventListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the data view will be synchronized with the source.
     */
    @Override
    public void onDataContainerModified(IDataContainer<? extends IDataItem> container, Collection<? extends IDataItem> added, Collection<? extends IDataItem> removed) {
        updateFromSource();
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Updates the data view using all data items from the data source that pass the filter rules. TODO make protected
     */
    public void updateFromSource() {
        disableBroadcast();
        Set<T> current = new HashSet<>(getUnsorted());
        Set<T> toAdd = new HashSet<>();
        Set<T> toRemove = new HashSet<>();

        // Gets data from source.
        Set<IDataItem> items = getDataSource().getUnsorted();
        // Preprocess the data.
        items = preprocess(items);

        // We extract only the required data items.
        //if (clazz != IDataItem.class) {
        //    data = extract(data, new HashSet<>());
        //}
        // In case there is a {@link ClassFilter} defined we extract data items of this class.
//        for (Filter filter : filters) {
//            if (filter instanceof ClassFilter) {
//                data = extract(data, ((ClassFilter) filter).getClazz());
//            }
//        }
        for (IDataItem item : items) {
            boolean visible = testFilters(item);
            if (!current.contains(item) && visible) {
                toAdd.add((T) item);
            }
            if (current.contains(item) && !visible) {
                toRemove.add((T) item);
            }
            current.remove(item);
        }
        // Marks leftovers for removal.
        toRemove.addAll(current);

        add(toAdd);
        remove(toRemove);

        restoreBroadcast();
        IDataContainerEventListener.fireDataContainerModified(this, toAdd, toRemove);
    }

    /**
     * The method allowing to preprocess the data items before they will be used in {@link #updateFromSource} method.
     * The default implementation returns the data unchanged.
     *
     * @param data the data to preprocess
     *
     * @return the preprocessed data
     */
    protected Set<IDataItem> preprocess(Set<IDataItem> data) {
        if (!properties.isEmpty()) {
            return unfold(data, properties);
        }
        return data;
    }

    /**
     * Unfolds a specified data items along the specified properties.
     *
     * @param data       the input set of data items to unfold
     * @param properties the set of properties
     *
     * @return the set of unfolded data items
     */
    protected Set<IDataItem> unfold(Set<IDataItem> data, Collection<IPropertyID> properties) {
        // safe-check
        if (properties.isEmpty()) {
            return data;
        }

        Set<IDataItem> unfolded = new HashSet<>();
        for (IDataItem item : data) {
            // We process only the data items that pass the filters in the first place. 
            // The item also has to posses all the required properties.
            if (testFilters(item) && item.hasProperties(properties)) {
                if (item instanceof ComposedDataItem) {
                    // Only composed data items may require unfolding.
                    ComposedDataItem original = ((ComposedDataItem) item);
                    boolean itemWasUnfolded = false;
                    for (IPropertyID property : properties) {
                        // Checks if we really need to unfold the composed data item.
                        if (original.isPropertyExposed(property) && !original.isPropertyExposedWithSameValue(property)) {
                            itemWasUnfolded = true;
                            ComposedValue composedValue = (ComposedValue) original.getPropertyValue(property);
                            for (PropertyValue unfoldedValue : composedValue.values()) {
                                for (IDataItem source : original.getSources(property, unfoldedValue)) {
                                    ComposedDataItem composed = new ComposedDataItem();
                                    composed.copy(source); // copy as we want the source to take the priority
                                    composed.compose(item); // compose to fill in the remaining properties
                                    unfolded.add(composed);
                                }
                            }
                        }
                    }
                    if (!itemWasUnfolded) {
                        // The composed data item does not have a requried properties exposed with multiple values.
                        unfolded.add(item);
                    }
                } else {
                    // We can use the non composed items directly.
                    unfolded.add(item);
                }
            }
        }
        return unfolded;
    }

    /**
     * Unfolds a specified data items along the specified properties.
     *
     * @param data       the input set of data items to unfold
     * @param properties the set of properties
     *
     * @return the set of unfolded data items
     */
    protected Set<IDataItem> unfold_manual_deprecated(Set<IDataItem> data, Collection<IPropertyID> properties) {
        // safe-check
        if (properties.isEmpty()) {
            return data;
        }

        List<IPropertyID> ordered = new ArrayList<>(properties);
        Set<IDataItem> unfolded = new HashSet<>();

        Map<IPropertyID, ArrayList<PropertyValue>> values = new HashMap<>();
        Map<IPropertyID, Integer> pointers = new HashMap<>();

        Map<ValueCombination, ComposedDataItem> items = new HashMap<>();

        for (IDataItem item : data) {
            // We process only the data items that pass the filters in the first place.
            // The item also has to posses all the required properties.
            if (testFilters(item) && item.hasProperties(properties)) {
                // Extracts the property values from the data item.
                values.clear();
                pointers.clear();
                for (IPropertyID property : properties) {
                    PropertyValue value = item.getPropertyValue(property);
                    if (value instanceof ComposedValue) {
                        CollectionUtils.addToMapOfArrayLists(values, property, ((ComposedValue) value).values());
                    } else {
                        CollectionUtils.addToMapOfArrayLists(values, property, value);
                    }
                    pointers.put(property, 0);
                }

                boolean done = false;
                while (!done) {
                    // Builds a key.
                    ValueCombination combination = new ValueCombination();
                    properties.forEach(property -> {
                        combination.put(property, values.get(property).get(pointers.get(property)));
                    });

                    // Checks if the combination is valid.
                    boolean validCombination = true;
                    if (item instanceof ComposedDataItem) {
                        validCombination = ((ComposedDataItem) item).isValueCombinationValid(combination);
                    }

                    // Builds the actual composed item if needed.
                    if (validCombination) {
                        if (!items.containsKey(combination)) {
                            ComposedDataItem composed = new ComposedDataItem();
                            for (IPropertyID property : properties) {
                                // set the property values to take priority
                                composed.setPropertyValue(property, values.get(property).get(pointers.get(property)));
                            }
                            unfolded.add(composed);
                            items.put(combination, composed);
                        }
                        items.get(combination).compose(item); // compose to fill in the remaining properties
                    }

                    // Updates variables for the next loop.
                    int prop = 0;
                    boolean increased = false;
                    while (!increased) {
                        IPropertyID property = ordered.get(prop);
                        if (pointers.get(property) + 1 == values.get(property).size()) {
                            pointers.put(property, 0);
                            prop++;
                        } else {
                            pointers.put(property, pointers.get(property) + 1);
                            break;
                        }
                        if (prop == properties.size()) {
                            done = true;
                            break;
                        }
                    }
                }
            }
        }
        return unfolded;
    }

    /**
     * Extracts a data items of a particular class from a given set.If any of the data items is instance of
     * {@link ComposedDataItem} also the source data items are considered during the extraction.
     *
     * @param data  the input set of data items from which the specified data items will be extracted
     * @param clazz the required clazz of data items to extract
     *
     * @return the set of extracted data items
     */
    @SuppressWarnings("unchecked")
    public Set<IDataItem> extract(Set<? extends IDataItem> data, Class<? extends IDataItem> clazz) {
        Set<IDataItem> processed = new HashSet<>();
        return extractImpl(data, clazz, processed);
    }

    /**
     * The recursive implementation for {@link #extract} method.
     *
     * @param data      the input set of data items from which the specified data items will be extracted
     * @param clazz     the required clazz of data items to extract
     * @param processed the set of already processed data items to break up the possible cycles
     *
     * @return the set of extracted data items
     */
    @SuppressWarnings("unchecked")
    private Set<IDataItem> extractImpl(Set<? extends IDataItem> data, Class<? extends IDataItem> clazz, Set<IDataItem> processed) {
        Set<IDataItem> extracted = new HashSet<>();

        for (IDataItem item : data) {
            if (!processed.contains(item)) {
                processed.add(item);

                if (testFilters(item)) { // We extract items only from data items that passes the filters.
                    if (clazz.isInstance(item)) {
                        extracted.add((T) item);
                    }
                    if (item instanceof ComposedDataItem) {
                        extracted.addAll(extractImpl(((ComposedDataItem) item).getSources(), clazz, processed));
                    }
                }
            }
        }

        return extracted;
    }

    /**
     * Test if a data item from the data source should be included in this data view during the update.
     *
     * @param item the item to test
     *
     * @return {@code true} if the data item should be included in this view; {@code false} otherwise
     */
    protected boolean testFilters(IDataItem item) {
        for (Filter filter : filters) {
            if (!testFilter(item, filter)) {
                return false;
            }
        }
        return true;
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Sets a new collection of properties that will be used to unfold the data.
     *
     * @param properties the properties to set
     */
    public void setUnfoldProperties(Collection<IPropertyID> properties) {
        this.properties = properties;
    }

}
