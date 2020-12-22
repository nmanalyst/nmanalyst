package cz.visitlab.visualization.dataitem;

import cz.visitlab.core.events.IGenericEventListener;
import cz.visitlab.visualization.properties.IPropertyID;

/**
 * The interface representing a component which is able to listen and react to events fired by an instance of
 * {@link IDataItem}.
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
