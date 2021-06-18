package cz.visitlab.visualization.dataitem;

import cz.visitlab.core.events.IGenericEventListener;
import cz.visitlab.visualization.properties.IPropertyID;
import lombok.NonNull;

/**
 * The interface representing a component which is able to listen and react to events relevant to the instances of
 * {@link IDataItem}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type data item that can fire the events
 */
public interface IDataItemEventListener<T extends IDataItem> extends IGenericEventListener {

//==============================================================================
// Interface Methods
//==============================================================================    
    /**
     * Invoked when a property value of a data item has changed.
     *
     * @param item     the data items that was modified
     * @param property the property that was modified
     */
    public void onDataItemPropertyChanged(T item, IPropertyID property);

//==============================================================================
// Static Methods
//==============================================================================
    /**
     * Notifies all listeners that a property value of a data item has changed. The specified {@code item} is considered
     * to be the broadcaster of the event.
     * <p>
     * The notification happens only if the {@link #canBroadcast()} called on the {@code item} returns {@code true}.
     *
     * @param item     the data items that was modified
     * @param property the property that was modified
     */
    @SuppressWarnings("unchecked")
    public static void fireDataItemPropertyChanged(@NonNull IDataItem item, @NonNull IPropertyID property) {
        if (item.canBroadcast()) {
            item.getSpecificListeners(IDataItemEventListener.class)
                    .forEach((listener) -> {
                        listener.onDataItemPropertyChanged(item, property);
                    });
        }
    }
}
