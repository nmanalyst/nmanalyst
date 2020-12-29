package cz.visitlab.core.events;

import java.util.Set;

/**
 * A common interface for all classes that support registering event listeners.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface INotificationBroadcaster {

//==============================================================================
// Interface Methods
//==============================================================================
    /**
     * Registers a new listener to receive events from this notification broadcaster.
     *
     * @param listener the new event lister to be added into the current pool
     */
    public void registerListener(IGenericEventListener listener);

    /**
     * An alias for {@link #registerListener(GenericEventListener)}.
     *
     * @param listener the new event lister to be added into the current pool
     *
     * @deprecated use {@link INotificationBroadcaster#registerListener} instead
     */
    public void addListener(IGenericEventListener listener);

    /**
     * Removes a specified listener from the set of listeners receiving events from this notification broadcaster.
     *
     * @param listener the listener to remove
     */
    public void removeListener(IGenericEventListener listener);

    /**
     * Returns all currently registered event listeners.
     *
     * @return the set of event listeners
     */
    public Set<IGenericEventListener> getListeners();

    /**
     * Returns only the listeners corresponding to a specified class.
     *
     * @param <T>   the type of the requested listeners
     * @param clazz the real-time class of requested listeners
     *
     * @return the set of listeners with the requested class
     */
    public <T extends IGenericEventListener> Set<T> getSpecificListeners(Class<T> clazz);

    /**
     * Checks if the broadcaster can notify listeners about events.
     * <p>
     * Note that whether individual child classes uses this flags depends fully on the programmer.
     *
     * @return {@code true} if the broadcaster is allowed to broadcast events
     */
    public boolean canBroadcast();

    /**
     * Prevents the broadcaster from notifying listeners about the events.
     */
    public void disableBroadcast();

    /**
     * Restores the previous state of the broadcaster. By the previous state we understand the state before calling
     * {@link #enableBroadcast()}.
     */
    public void restoreBroadcast();
}
