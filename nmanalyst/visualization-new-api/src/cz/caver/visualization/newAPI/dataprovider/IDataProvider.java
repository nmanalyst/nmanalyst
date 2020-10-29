package cz.caver.visualization.newAPI.dataprovider;

import cz.caver.core.events.INotificationBroadcaster;
import lombok.NonNull;

/**
 * The common super-interface for all data providers. A data provider is responsible for computing the data and storing
 * them in the most efficient way.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of arguments that are accepted by this data provider
 */
public interface IDataProvider<T extends IDataProviderArgs> extends INotificationBroadcaster {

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

//==============================================================================
// Events
//==============================================================================
    /**
     * Notifies all listeners that a data provider has new data available.
     * <p>
     * The notification happens only if the {@link #getNotify()} returns {@code true}).
     *
     * @param provider the provider that has the data
     */
    public default void fireOnDataComputed(@NonNull IDataProvider<? extends IDataProviderArgs> provider) {
        if (getNotify()) {
            getSpecificListeners(IDataProviderEventListener.class).forEach((listener) -> {
                listener.onDataComputed(provider);
            });
        }
    }
}
