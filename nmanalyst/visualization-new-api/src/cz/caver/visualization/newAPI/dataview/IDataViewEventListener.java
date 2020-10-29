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
     * Invoked when visibility of one or more data items in the data view were modified.
     *
     * @param view  the data view that was modified
     * @param items the list of modified items
     */
    public void onDataItemsVisibilityModified(IDataView<? extends IDataItem> view, Collection<? extends IDataItem> items);

    /**
     * Invoked when selection of one or more data items in the data view were modified.
     *
     * @param view  the data view that was modified
     * @param items the list of modified items
     */
    public void onDataItemsSelectionModified(IDataView<? extends IDataItem> view, Collection<? extends IDataItem> items);
}
