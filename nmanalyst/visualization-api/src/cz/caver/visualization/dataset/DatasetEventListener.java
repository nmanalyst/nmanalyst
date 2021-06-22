package cz.caver.visualization.dataset;

import java.util.Collection;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.visitlab.core.events.IGenericEventListener;

/**
 * The base interface designed for receiving "interesting" events from datasets.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface DatasetEventListener extends IGenericEventListener {

    /**
     * Invoked when one or more data items were added or removed to a dataset.
     *
     * @param dataset the dataset that was modified
     * @param items the list of modified items
     * @param removed flag indicating whether the items we added ({@code false})
     * or removed ({@code true})
     */
    public void onDatasetModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items, boolean removed);

    /**
     * Invoked when visibility of one or more data items in the dataset were
     * modified using bulk operations.
     *
     * @param dataset the dataset that was modified
     * @param items the list of modified items
     */
    public void onDatasetItemsVisibilityModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items);

    /**
     * Invoked when selection of one or more data items in the dataset were
     * modified using bulk operations.
     *
     * @param dataset the dataset that was modified
     * @param items the list of modified items
     */
    public void onDatasetItemsSelectionModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items);
}
