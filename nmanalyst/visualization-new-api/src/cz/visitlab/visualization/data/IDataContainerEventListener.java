package cz.visitlab.visualization.data;

import java.util.Collection;
import cz.visitlab.core.events.IGenericEventListener;
import cz.visitlab.visualization.dataitem.IDataItem;

/**
 * The interface representing a component which is able to listen and react to events fired by an instance of
 * {@link IDataContainer}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IDataContainerEventListener extends IGenericEventListener {

    /**
     * Invoked when data stored in a data container changed.
     *
     * @param container the data container whose data changed
     * @param added     the collection of data items that were added
     * @param removed   the collection of data items that were removed
     */
    public void onDataContainerModified(IDataContainer<? extends IDataItem> container, Collection<? extends IDataItem> added, Collection<? extends IDataItem> removed);
}
