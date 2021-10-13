package cz.caver.nma.gui.fluctuation;

import cz.visitlab.core.events.IGenericEventListener;
import cz.visitlab.core.events.INotificationBroadcaster;

/**
 * The interface representing a component which is able to listen and react to events relevant to the fluctuation
 * computation.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IFluctuationEventListener extends IGenericEventListener {

    //==============================================================================
// Interface Methods
//==============================================================================
    /**
     * Invoked when the fluctuation is computed.
     */
    public void onFluctuationComputed();

//==============================================================================
// Static Methods
//==============================================================================
    /**
     * Notifies all listeners that fluctuation was computed.
     * <p>
     * The notification happens only if the {@link #canBroadcast()} called on the {@code broadcaster} returns
     * {@code true}.
     *
     * @param broadcaster the event broadcaster
     */
    public static void fireDFluctuationComputed(INotificationBroadcaster broadcaster) {
        if (broadcaster.canBroadcast()) {
            broadcaster.getSpecificListeners(IFluctuationEventListener.class)
                    .forEach((listener) -> {
                        listener.onFluctuationComputed();
                    });
        }
    }
}
