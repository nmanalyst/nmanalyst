package cz.visitlab.core.events;

import java.util.Set;

/**
 * A common interface for all classes that support registering event listeners.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 *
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

//    /**
//     * Registers a new listener to receive events from this notification broadcaster.
//     *
//     * @param listener the new event lister to be added into the current pool
//     */
//    public void registerListener(IFunctionalEventListener listener);

    /**
     * An alias for {@link #registerListener(GenericEventListener)}.
     *
     * @param listener the new event lister to be added into the current pool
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
     * Returns the value of the notify flag, which controls whether or not the notification broadcaster notifies
     * listeners.
     * <p>
     * Note that whether individual child classes uses this flags depends fully on the programmer.
     *
     * @return the current flag value
     */
    public boolean getNotify();

    /**
     * Sets a new value for the notify flag, which controls whether or not the notification broadcaster notifies
     * listeners.
     * <p>
     * Note that whether individual child classes uses this flags depends fully on the programmer.
     *
     * @param notify the new flag value
     */
    public void setNotify(boolean notify);

    /**
     * GenericEventListeneroggles the value for the notify flag, which controls whether or not the notification
     * broadcaster notifies listeners.
     * <p>
     * Note that whether individual child classes uses this flags depends fully on the programmer.
     */
    public void toggleNotify();
}
