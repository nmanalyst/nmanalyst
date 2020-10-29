package cz.caver.visualization.newAPI.data;

import java.util.Collection;
import cz.caver.core.events.IGenericEventListener;
import cz.caver.visualization.newAPI.dataitem.IDataItem;

/**
 * The interface designed for receiving events from data containers.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IDataContainerEventListener extends IGenericEventListener {

    /**
     * Invoked when data stored in a data container changed.
     *
     * @param container the data container whose data changed
     * @param items     the collection of data items that were added
     * @param removed   the collection of data items that were removed
     */
    public void onDataContainerModified(IDataContainer<? extends IDataItem> container, Collection<? extends IDataItem> added, Collection<? extends IDataItem> removed);
}
