package cz.visitlab.visualization.data;

import java.util.Collection;
import cz.visitlab.core.events.IGenericEventListener;
import cz.visitlab.visualization.dataitem.IDataItem;
import lombok.NonNull;

/**
 * The interface representing a component which is able to listen and react to events relevant to the instances of
 * {@link IDataContainer}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IDataContainerEventListener extends IGenericEventListener {

//==============================================================================
// Interface Methods
//==============================================================================
    /**
     * Invoked when data stored in a data container changed (i.e., the number of data items changed).
     *
     * @param container the data container whose data changed
     * @param added     the collection of data items that were added
     * @param removed   the collection of data items that were removed
     */
    public void onDataContainerModified(IDataContainer<? extends IDataItem> container, Collection<? extends IDataItem> added, Collection<? extends IDataItem> removed);

//==============================================================================
// Static Methods
//==============================================================================
    /**
     * Notifies all listeners that data stored in a data container changed (i.e., the number of data items changed). The
     * specified {@code container} is considered to be the broadcaster of the event.
     * <p>
     * The notification happens only if the {@link #canBroadcast()} called on the {@code container} returns {@code true}
     * and the {@code added} or {@link removed} collections are not empty.
     *
     * @param container the data container that was modified
     * @param added     the collection of data items that were added
     * @param removed   the collection of data items that were removed
     */
    public static void fireDataContainerModified(@NonNull IDataContainer<? extends IDataItem> container, @NonNull Collection<? extends IDataItem> added, @NonNull Collection<? extends IDataItem> removed) {
        if (container.canBroadcast() && (!added.isEmpty() || !removed.isEmpty())) {
            container.getSpecificListeners(IDataContainerEventListener.class)
                    .forEach((listener) -> {
                        listener.onDataContainerModified(container, added, removed);
                    });
        }
    }
}
