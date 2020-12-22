package cz.visitlab.core.events;

/**
 * The special type of an event listener that can be automatically disposed when the {@link IDisposableListenerTarget}
 * is deleted. Note that the purpose of this interface is to identify such listeners. It is up to the programmer to
 * correctly dispose the listeners when the target is removed.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @see NotificationBroadcaster
 */
public interface IDisposableListener extends IGenericEventListener {

//==============================================================================
// Interface Methods
//==============================================================================
    /**
     * Returns the disposable target. When this target is removed this listener should be also removed from all
     * controllers where it was registered.
     *
     * @return the disposable target
     */
    public IDisposableListenerTarget getDisposableTarget();
}
