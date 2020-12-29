package cz.visitlab.core.events;

import cz.visitlab.core.collections.CollectionUtils;
import cz.visitlab.core.collections.IdentityHashSet;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.Stack;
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
     * Logging. TODO remove
     */
    protected final Logger LOG = Logger.getLogger(getClass().getName());
    /**
     * The event listeners that can receive events from this notification broadcaster. We are using
     * {@link IdentityHashMap} to get a set that compares items based on reference-equality. The reference-equality set
     * is required to avoid possible problems raising from the user defined equals since there can be two instances that
     * are considered equal, but the listener should be invoked on both of them.
     */
    private final IdentityHashSet<IGenericEventListener> listeners = new IdentityHashSet<>();
    /**
     * The map of disposable listeners linked to their targets.
     */
    private final Map<IDisposableListenerTarget, IdentityHashSet<IDisposableListener>> disposables = new IdentityHashMap<>();
    /**
     * The flag that can be used to temporarily suppress event notifications.
     */
    private boolean canBroadcast = true;
    /**
     * The states cached before calling {@link #enableBroadcast()} or {@link #disableBroadcast()}, the value is used
     * when restoring the state via {@link #restoreBroadcast()}.
     */
    private Stack<Boolean> previousState = new Stack<>();

//==============================================================================
// Methods
//==============================================================================
    /**
     * Removes the listeners associated with a specified target
     *
     * @param target the target identifying what listeners will be removed
     */
    public void removeDisposableListeners(@NonNull IDisposableListenerTarget target) {
        if (disposables.containsKey(target)) {
            disposables.get(target).forEach(listener -> {
                removeListener(listener);
            });
            disposables.remove(target); // the target was removed, so there is no reason to keep the listeners around
        }
    }

    /**
     * Removes the listeners associated with a specified target
     *
     * @param targets the targets identifying what listeners will be removed
     */
    public void removeDisposableListeners(@NonNull Collection<? extends IDisposableListenerTarget> targets) {
        for (IDisposableListenerTarget target : targets) {
            removeDisposableListeners(target);
        }
    }

//==============================================================================
// INotificationBroadcaster
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The listener is added if and only if it is not yet presented, in order to prevent accidental multiple calls.
     * <p>
     * Note that if the argument implements multiple listeners all of them will be registered.
     */
    @Override
    public void registerListener(@NonNull IGenericEventListener listener) throws IllegalArgumentException {
        listeners.add(listener);
        if (listener instanceof IDisposableListener) {
            IDisposableListener disposable = (IDisposableListener) listener;
            IDisposableListenerTarget target = disposable.getDisposableTarget();
            CollectionUtils.addToMapOfCollections(disposables, target, disposable, IdentityHashSet.class);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * The method internally calls {@link #registerListener(IGenericEventListener)}
     *
     * @deprecated use {@link INotificationBroadcaster#registerListener} instead
     */
    @Override
    public void addListener(@NonNull IGenericEventListener listener) throws IllegalArgumentException {
        registerListener(listener);
    }

    /**
     * {@inheritDoc}
     * <p>
     * Note that if the argument implements multiple listeners all of them will be removed.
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
        IdentityHashSet<T> result = new IdentityHashSet<>(); // we need reference-equality based set {@see #listeners} for explanation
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
    public boolean canBroadcast() {
        return this.canBroadcast;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void disableBroadcast() {
        previousState.push(canBroadcast);
        canBroadcast = false;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void restoreBroadcast() {
        if (!previousState.isEmpty()) {
            canBroadcast = previousState.pop();
        } else {
            canBroadcast = true;
        }
    }

}
