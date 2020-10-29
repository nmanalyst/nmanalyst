package cz.caver.core.events;

import java.util.EventListener;
import javax.management.NotificationBroadcaster;

/**
 * The super-interface that all event listeners in Analyst should implement. This listener interface is designed for
 * receiving events from any class implementing {@link INotificationBroadcaster}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @see NotificationBroadcaster
 */
public interface IGenericEventListener extends EventListener {
}
