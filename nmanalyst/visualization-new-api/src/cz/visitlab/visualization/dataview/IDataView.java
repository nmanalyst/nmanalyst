package cz.visitlab.visualization.dataview;

import cz.visitlab.visualization.data.IDataContainer;
import cz.visitlab.visualization.data.processor.IDataProcessor;
import cz.visitlab.visualization.data.source.IDataSource;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.filter.Filter;
import cz.visitlab.visualization.filter.PropertyFilter;
import cz.visitlab.visualization.renderer.IDataRenderer;
import java.util.Set;

/**
 * The common interface for all data views. A data view is a type of {@link IDataContainer} that provides a dynamic view
 * on the data that can be rendered by an instance of {@link IDataRenderer}. Every data view is generated from some
 * {@link IDataSource} by one or multiple chained {@link IDataProcessor}s.
 * <p>
 * Additionally each data view can register listeners that will be notified when the visibility and selection status of
 * data items withing the data view are modified.
 *
 * @param <T> the type of data items stored in this data view
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IDataView<T extends IDataItem> extends IDataContainer<T> {

//==============================================================================
// Interface Methods
//==============================================================================
    /**
     * Registers a new data processor that will be used to extract the data from the source.
     *
     * @param processor the data processor to register
     */
    //public void registerProcessor(IDataProcessor<? extends IDataItem, ? extends IDataItem> processor);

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
    public boolean isSelected(IDataItem item);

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
}
