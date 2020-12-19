package cz.visitlab.core.events;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.logging.Logger;
import lombok.NonNull;

/**
 * The default implementation of {@link INotificationBroadcaster} providing support for registering event listeners.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class NotificationBroadcasterAdapter implements INotificationBroadcaster {

//==============================================================================
// Variables
//==============================================================================    
    /**
     * Logging.
     */
    protected final Logger LOG = Logger.getLogger(getClass().getName());
    /**
     * The event listeners that can receive events from this notification broadcaster. We are using
     * {@link Collections.newSetFromMap} to get a set that compares items based on reference-equality.
     */
    private final Set<IGenericEventListener> listeners = Collections.newSetFromMap(new IdentityHashMap<>());
    /**
     * The flag that can be used to temporarily suppress event notifications.
     */
    private boolean notify = true;

//==============================================================================
// INotificationBroadcaster
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The listener is added if and only if it is not yet presented, in order to prevent accidental multiple calls.
     */
    @Override
    public void registerListener(@NonNull IGenericEventListener listener) throws IllegalArgumentException {
        listeners.add(listener);
    }

    /**
     * {@inheritDoc}
     * <p>
     * The listener is added if and only if it is not yet presented, in order to prevent accidental multiple calls.
     */
    //public <T> void registerListener(@NonNull IFunctionalEventListener<T> listener, @NonNull Class<T> clazz) {
    //    listeners.add(listener);
    //}

    /**
     * {@inheritDoc}
     *
     * @deprecated use {@link INotificationBroadcaster#registerListener} instead
     */
    @Override
    @Deprecated
    public void addListener(@NonNull IGenericEventListener listener) throws IllegalArgumentException {
        registerListener(listener);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeListener(@NonNull IGenericEventListener listener) {
        listeners.remove(listener);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Set<IGenericEventListener> getListeners() {
        return listeners;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T extends IGenericEventListener> Set<T> getSpecificListeners(@NonNull Class<T> clazz) throws IllegalArgumentException {
        Set<T> result = Collections.newSetFromMap(new IdentityHashMap<>()); // we need reference-equality based set
        listeners.stream().forEach((listener) -> {
            if (clazz.isAssignableFrom(listener.getClass())) {
                result.add(clazz.cast(listener));
            }
        });
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean getNotify() {
        return this.notify;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setNotify(boolean notify) {
        this.notify = notify;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void toggleNotify() {
        notify = !notify;
    }

}
