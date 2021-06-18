package cz.caver.visualization.controllers;

import cz.caver.visualization.IDataType;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.visitlab.core.events.IGenericEventListener;

/**
 * The base interface designed for receiving "interesting" events from
 * controllers extending {@link AbstractVisController} object.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface VisualizationEventListener extends IGenericEventListener {

    /**
     * Returns an associated data type which can used to validate whether the
     * event is relevant to a given listener.
     *
     * @return the associated data type
     */
    public IDataType getDataType();

    /**
     * Invoked when a dataset is replaced.
     *
     * @param visType the corresponding visualization type
     * @param dataset the new dataset set in the controller
     */
    public void onDatasetReplaced(IDataType visType, IDataset<? extends IDataItem_OLD> dataset);
}
