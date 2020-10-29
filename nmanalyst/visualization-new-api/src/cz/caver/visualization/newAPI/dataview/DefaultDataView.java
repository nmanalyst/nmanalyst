package cz.caver.visualization.newAPI.dataview;

import cz.caver.visualization.newAPI.axis.ContinuousAxis;
import cz.caver.visualization.newAPI.data.DefaultDataContainer;
import cz.caver.visualization.newAPI.data.IDataContainer;
import cz.caver.visualization.newAPI.data.IDataContainerEventListener;
import cz.caver.visualization.newAPI.data.source.IDataSource;
import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.newAPI.properties.Property;
import cz.caver.visualization.newAPI.properties.PropertyController;
import cz.caver.visualization.newAPI.properties.ScalarProperty;
import cz.caver.visualization.newAPI.filter.Filter;
import cz.caver.visualization.newAPI.filter.FilterOperation;
import cz.caver.visualization.newAPI.filter.FilterType;
import cz.caver.visualization.newAPI.filter.PropertyFilter;
import cz.caver.visualization.newAPI.filter.PropertyRangeFilter;
import cz.caver.visualization.newAPI.filter.PropertyValuesFilter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import lombok.NonNull;

/**
 * The default implementation of {@link IDataView} that can be used as a base class for all data views.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of data items stored in this data view
 */
public class DefaultDataView<T extends IDataItem> extends DefaultDataContainer<T> implements IDataView<T>, IDataContainerEventListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The data source.
     */
    protected IDataSource<T> source;
    /**
     * The list of currently set filters.
     */
    private final ArrayList<Filter> filters = new ArrayList<>();
    /**
     * The set of selected data items.
     */
    protected final Set<T> selected = new HashSet<>();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link DefaultDataView} for a specified data source.
     *
     * @param source the data source from which this data view will be generated
     */
    public DefaultDataView(@NonNull IDataSource<T> source) {
        this(source, new ArrayList<>(), true);
    }

    /**
     * Constructs a new {@link DefaultDataView} for a specified data source and one particular filter.
     *
     * @param source  the data source from which this data view will be generated
     * @param filters the collection of filters
     */
    public DefaultDataView(@NonNull IDataSource<T> source, @NonNull Filter filter) {
        this(source, Arrays.asList(filter), true);
    }

    /**
     * Constructs a new {@link DefaultDataView} for a specified data source and predefined collection of filters.
     *
     * @param source  the data source from which this data view will be generated
     * @param filters the collection of filters
     */
    public DefaultDataView(@NonNull IDataSource<T> source, @NonNull Collection<Filter> filters) {
        this(source, filters, true);
    }

    /**
     * Constructs a new {@link DefaultDataView} for a specified data source and predefined collection of filters. This
     * constructor also allows to decide if the data view should be automatically updated from the source.
     *
     * @param source the data source from which this data view will be generated
     * @param filter the collection of filters
     * @param update if {@code true} the data view will be updated from the source
     */
    public DefaultDataView(@NonNull IDataSource<T> source, @NonNull Collection<Filter> filters, boolean update) {
        this.source = source;
        this.source.registerListener(this);
        this.filters.addAll(filters);
        if (!update) {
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
    public IDataSource<T> getDataSource() {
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
    public boolean isSelected(@NonNull T item) {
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
            fireOnDataItemsSelectionModified(this, Arrays.asList(item));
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
            fireOnDataItemsSelectionModified(this, Arrays.asList(item));
        }
        return deselected;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void addFilter(@NonNull Filter filter) {
        Set<Filter> remove = new HashSet<>();
        if (filter instanceof PropertyFilter) {
            for (Filter f : filters) {
                if (f instanceof PropertyFilter) {
                    if (((PropertyFilter) f).getProperty().equals(((PropertyFilter) filter).getProperty())) {
                        remove.add(f); // we require only one property filter
                    }
                }
            }
        }
        for (Filter f : remove) {
            filters.remove(f);
        }

        if (filter.getOperation() == FilterOperation.FIX) {
            filters.add(0, filter);
        } else {
            filters.add(filter);
        }
        updateFromSource(); // TODO consider to require a manual call
    }

    /**
     * Removes all system filters.
     */
    public void removeSystemFilters(boolean update) {
        for (Filter filter : new HashSet<>(filters)) {
            if (filter.getType() == FilterType.SYSTEM) {
                filters.remove(filter);
            }
        }
        if (update) {
            updateFromSource();
        }
    }

    /**
     * {@inheritDoc}
     */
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
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PropertyFilter getPropertyFilter(@NonNull IPropertyID property) {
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
     * Updates the data view using all data items from the data source that pass the filter rules.
     * TODO make protected
     */
    public void updateFromSource() {
        setNotify(false);
        Set<T> current = new HashSet<>(getUnsorted());
        Set<T> toAdd = new HashSet<>();
        Set<T> toRemove = new HashSet<>();
        
        // Gets data from source (or any other place if the method is overriden).
        Set<T> data = preprocess();

        for (T item : data) {
            boolean visible = testFilters(item);
            if (!current.contains(item) && visible) {
                toAdd.add(item);
            }
            if (current.contains(item) && !visible) {
                toRemove.add(item);
            }
            current.remove(item);
        }
        // Marks leftovers for removal.
        toRemove.addAll(current);
                
        add(toAdd);
        remove(toRemove);

        setNotify(true);
        fireDataContainerModified(this, toAdd, toRemove);
    }

    /**
     * The method allowing to preprocess the data items before they will be used in {@link #updateFromSource} method.
     * The default implementation returns the unsorted set of data items from source.
     */
    protected Set<T> preprocess() {
        return getDataSource().getUnsorted();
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
            if (!filter.ignore(item)) {
                // tests standart filters
                if (filter.affects(item) && filter.getOperation() == FilterOperation.REMOVE) {
                    return false;
                }
                // tests inverted filters
                if (!filter.affects(item) && filter.getOperation() == FilterOperation.REMOVE_COMPLEMENT) {
                    return false;
                }
            }
        }
        return true;
    }
}
