package cz.visitlab.visualization.dataprovider;

import cz.visitlab.core.events.IGenericEventListener;

/**
 * The interface designed for receiving events from classes inhering from {@link IDataProvider}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IDataProviderEventListener extends IGenericEventListener {

    /**
     * Invoked when data computation inside a provider has finished.
     *
     * @param provider the data provider that has new data available
     */
    public void onDataComputed(IDataProvider<? extends IDataProviderArgs> provider);
}
