package cz.caver.visualization.dataitem;

import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.visitlab.core.events.IGenericEventListener;

/**
 * The base interface designed for receiving "interesting" events from data
 * items.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface DataItemEventListener extends IGenericEventListener {

    /**
     * Invoked when a data item visibility flag is changed.
     *
     * @param item the item responsible for invoking this event
     */
    public void onDataItemVisibilityChanged(IDataItem_OLD item);

    /**
     * Invoked when a data item selection flag is changed.
     *
     * @param item the item responsible for invoking this event
     */
    public void onDataItemSelectionChanged(IDataItem_OLD item);
    
    /**
     * Invoked when a data item property is changed.
     *
     * @param item the item responsible for invoking this event
     */
    public void onDataItemPropertyChanged(IDataItem_OLD item);
}
