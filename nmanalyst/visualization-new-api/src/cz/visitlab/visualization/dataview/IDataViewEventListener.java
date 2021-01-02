package cz.visitlab.visualization.dataview;

import cz.visitlab.visualization.data.IDataContainerEventListener;
import cz.visitlab.visualization.dataitem.IDataItem;
import java.util.Collection;
import lombok.NonNull;

/**
 * The interface representing a component which is able to listen and react to events relevant to the instances of
 * {@link IDataView}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IDataViewEventListener extends IDataContainerEventListener {

//==============================================================================
// Interface Methods
//==============================================================================
    /**
     * Invoked when the visibility of one or more data items in the data view were modified.
     *
     * @param view  the data view that was modified
     * @param items the list of modified items
     */
    public void onDataItemsVisibilityModified(IDataView<? extends IDataItem> view, Collection<? extends IDataItem> items);

    /**
     * Invoked when the selection of one or more data items in the data view were modified.
     *
     * @param view  the data view that was modified
     * @param items the list of modified items
     */
    public void onDataItemsSelectionModified(IDataView<? extends IDataItem> view, Collection<? extends IDataItem> items);

    /**
     * Invoked when the filters used by the data view were modified.
     *
     * @param view the data view whose filters were modified
     */
    public void onFiltersModified(IDataView<? extends IDataItem> view);

//==============================================================================
// Static Methods
//==============================================================================
    /**
     * Notifies all listeners that the visibility of one or more data items in the data view were modified. The
     * specified {@code view} is considered to be the broadcaster of the event.
     * <p>
     * The notification happens only if the {@link #canBroadcast()} called on the {@code view} returns {@code true} and the
     * {@code items} is not empty.
     *
     * @param view  the data view that was modified
     * @param items the collection of data items that were modified
     */
    public static void fireOnDataItemsVisibilityModified(@NonNull IDataView<? extends IDataItem> view, @NonNull Collection<? extends IDataItem> items) {
        if (view.canBroadcast() && !items.isEmpty()) {
            view.getSpecificListeners(IDataViewEventListener.class)
                    .forEach((listener) -> {
                        listener.onDataItemsVisibilityModified(view, items);
                    });
        }
    }

    /**
     * Notifies all listeners that the selection of one or more data items in the data view were modified.The specified
     * {@code view} is considered to be the broadcaster of the event.
     * <p>
     * The notification happens only if the {@link #canBroadcast()} called on the {@code view} returns {@code true} and the
     * {@code items} is not empty.
     *
     * @param view  the data view that was modified
     * @param items the collection of data items that were modified
     */
    public static void fireOnDataItemsSelectionModified(@NonNull IDataView<? extends IDataItem> view, @NonNull Collection<? extends IDataItem> items) {
        if (view.canBroadcast() && !items.isEmpty()) {
            view.getSpecificListeners(IDataViewEventListener.class)
                    .forEach((listener) -> {
                        listener.onDataItemsSelectionModified(view, items);
                    });
        }
    }

    /**
     * Notifies all listeners that the filters used by the data view were modified.The specified {@code view} is
     * considered to be the broadcaster of the event.
     * <p>
     * The notification happens only if the {@link #canBroadcast()} called on the {@code view} returns {@code true}.
     *
     * @param view the data view whose filters were modified
     */
    public static void fireOnFiltersModified(@NonNull IDataView<? extends IDataItem> view) {
        if (view.canBroadcast()) {
            view.getSpecificListeners(IDataViewEventListener.class)
                    .forEach((listener) -> {
                        listener.onFiltersModified(view);
                    });
        }
    }

}
