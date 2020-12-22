package cz.visitlab.visualization.dataview;

import cz.visitlab.visualization.data.IDataContainerEventListener;
import cz.visitlab.visualization.dataitem.IDataItem;
import java.util.Collection;

/**
 * The interface representing a component which is able to listen and react to events fired by an instance of
 * {@link IDataView}.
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
