package cz.caver.visualization.newAPI.dataitem;

import cz.caver.core.events.IGenericEventListener;
import cz.caver.visualization.newAPI.properties.IPropertyID;

/**
 * The interface designed for receiving events from data items.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type data item that can fire the events
 */
public interface IDataItemEventListener<T extends IDataItem> extends IGenericEventListener {

    /**
     * Invoked when a data item property has changed.
     *
     * @param item     the data items that was modified
     * @param property the property that was modified
     */
    public void onDataItemPropertyChanged(T item, IPropertyID property);
}
