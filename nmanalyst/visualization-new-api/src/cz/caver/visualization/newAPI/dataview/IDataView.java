package cz.caver.visualization.newAPI.dataview;

import cz.caver.visualization.newAPI.data.IDataContainer;
import cz.caver.visualization.newAPI.data.source.IDataSource;
import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.newAPI.filter.Filter;
import cz.caver.visualization.newAPI.filter.PropertyFilter;
import cz.caver.visualization.newAPI.renderer.IRenderer;
import java.util.Collection;
import java.util.Set;
import lombok.NonNull;

/**
 * The common interface for all data views. A data view is a type of {@link IDataContainer} that provides a dynamic view
 * on the data that can be rendered by an instance of {@link IRenderer}. Every data view is generated from some
 * {@link IDataSource}.
 *
 * Additionally each data view can register listeners that will be notified when the visibility and selection status of
 * data items withing the data view are modified.
 *
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of data items stored in this data view
 */
public interface IDataView<T extends IDataItem> extends IDataContainer<T> {

    /**
     * Returns a current data source.
     *
     * @return the data source
     */
    public IDataSource<? extends IDataItem> getDataSource();

    /**
     * Returns a set of selected data items stored in this data view.
     *
     * @return the set of individual data items
     */
    public Set<T> getSelectedItems();

    /**
     * Checks if a data item is selected.
     *
     * @param item the data item to check
     *
     * @return {@code true} if the data item is selected
     */
    public boolean isSelected(T item);

    /**
     * Selects a data item.
     *
     * @param item the data item to select
     *
     * @return {@code true} if the state of the view was changed; {@code false} if the item was already selected before
     */
    public boolean select(T item);

    /**
     * Deselects a data item.
     *
     * @param item the data item to deselect
     *
     * @return {@code true} if the state of the view was changed; {@code false} if the item was not selected before
     */
    public boolean deselect(T item);

    /**
     * Adds a new filter.
     *
     * @param filter the filter to be added.
     */
    public void addFilter(Filter filter);

    /**
     * Returns a filter associated with a specific property.
     *
     * @param property the property for which a filter is requested
     *
     * @return the property filter associated with this property
     */
    public PropertyFilter getPropertyFilter(IPropertyID property);

    /**
     * Removes all property filters.
     */
    public void removePropertyFilters();

//==============================================================================
// Events
//==============================================================================
    /**
     * Notifies all listeners that the visibility of data items stored in this data view were modified.
     * <p>
     * The notification happens only if the {@link #getNotify()} returns {@code true}) and the {@code items} was not not
     * an empty collection.
     *
     * @param view  the data view that was modified
     * @param items the collection of data items that were modified
     */
//    public default void fireOnDataItemsVisibilityModified(@NonNull IDataView<T> view, @NonNull Collection<T> items) {
//        if (getNotify() && !items.isEmpty()) {
//            getSpecificListeners(IDataViewEventListener.class)
//                    .forEach((listener) -> {
//                        listener.onDataItemsVisibilityModified(view, items);
//                    });
//        }
//    }
    /**
     * Notifies all listeners that the selection of data items stored in this data view were modified.
     * <p>
     * The notification happens only if the {@link #getNotify()} returns {@code true}) and the {@code items} was not an
     * empty collection.
     *
     * @param view  the data view that was modified
     * @param items the collection of data items that were modified
     */
    public default void fireOnDataItemsSelectionModified(@NonNull IDataView<T> view, @NonNull Collection<T> items) {
        if (getNotify() && !items.isEmpty()) {
            getSpecificListeners(IDataViewEventListener.class)
                    .forEach((listener) -> {
                        listener.onDataItemsSelectionModified(view, items);
                    });
        }
    }

    /**
     * Notifies all listeners that the filters used by in this data view were modified.
     * <p>
     * The notification happens only if the {@link #getNotify()} returns {@code true}).
     *
     * @param view the data view whose filters were modified
     */
    public default void fireOnFiltersModified(@NonNull IDataView<T> view) {
        if (getNotify()) {
            getSpecificListeners(IDataViewEventListener.class)
                    .forEach((listener) -> {
                        listener.onFiltersModified(view);
                    });
        }
    }

}
