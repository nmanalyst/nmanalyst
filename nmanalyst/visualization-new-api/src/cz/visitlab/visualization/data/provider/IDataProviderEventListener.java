package cz.visitlab.visualization.data.provider;

import cz.visitlab.core.events.IGenericEventListener;
import lombok.NonNull;

/**
 * The interface representing a component which is able to listen and react to events relevant to the instances of
 * {@link IDataProvider}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IDataProviderEventListener extends IGenericEventListener {

//==============================================================================
// Interface Methods
//==============================================================================
    /**
     * Invoked when data computation inside a provider has finished.
     *
     * @param provider the data provider that has new data available
     */
    public void onDataComputed(IDataProvider<? extends IDataProviderArgs> provider);

//==============================================================================
// Static Methods
//==============================================================================    
    /**
     * Notifies all listeners that data computation inside a provider has finished. The specified {@code provider} is
     * considered to be the broadcaster of the event.
     * <p>
     * The notification happens only if the {@link #canBroadcast()} called on the {@code provider} returns {@code true}).
     *
     * @param provider the provider that has the data
     */
    public static void fireOnDataComputed(@NonNull IDataProvider<? extends IDataProviderArgs> provider) {
        if (provider.canBroadcast()) {
            provider.getSpecificListeners(IDataProviderEventListener.class).forEach((listener) -> {
                listener.onDataComputed(provider);
            });
        }
    }
}
