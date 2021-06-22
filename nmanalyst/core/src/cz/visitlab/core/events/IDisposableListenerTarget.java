package cz.visitlab.core.events;

/**
 * The interface that identifies an object which if bind to an {@link IDisposableListener}. If this object is deleted
 * the bounded listener should be also removed from all controllers where it is registered.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IDisposableListenerTarget {
}
