package cz.caver.visualization.newAPI.dataview;

import cz.caver.visualization.newAPI.data.IDataContainerEventListener;
import cz.caver.visualization.newAPI.dataitem.IDataItem;
import java.util.Collection;

/**
 * The common interface designed for receiving events from data views.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IDataViewEventListener extends IDataContainerEventListener {

    /**
     * Invoked when the visibility of one or more data items in the data view is modified.
     *
     * @param view  the data view that was modified
     * @param items the list of modified items
     */
    public void onDataItemsVisibilityModified(IDataView<? extends IDataItem> view, Collection<? extends IDataItem> items);

    /**
     * Invoked when the selection of one or more data items in the data view is modified.
     *
     * @param view  the data view that was modified
     * @param items the list of modified items
     */
    public void onDataItemsSelectionModified(IDataView<? extends IDataItem> view, Collection<? extends IDataItem> items);

    /**
     * Invoked when the filters used by the data view are modified.
     *
     * @param view the data view whose filters were modified
     */
    public void onFiltersModified(IDataView<? extends IDataItem> view);
}
