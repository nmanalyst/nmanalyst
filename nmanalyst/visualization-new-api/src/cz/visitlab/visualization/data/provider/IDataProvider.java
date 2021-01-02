package cz.visitlab.visualization.data.provider;

import cz.visitlab.core.events.INotificationBroadcaster;

/**
 * The common interface for all data providers. A data provider is responsible for computing the data and storing them
 * in the most efficient way.
 *
 * @param <T> the type of arguments that are accepted by this data provider
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IDataProvider<T extends IDataProviderArgs> extends INotificationBroadcaster/*, IProcessor*/ {

//==============================================================================
// Interface Methods
//==============================================================================
    /**
     * Computes the data on the main AWT thread.
     *
     * @param args the arguments used for the computation
     */
    public void computeSync(T args);

    /**
     * Computes the data on a separate thread.
     *
     * @param args the arguments used for the computation
     */
    public void computeAsync(T args);
}
