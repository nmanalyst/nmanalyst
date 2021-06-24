package cz.visitlab.renderer.events;

import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.renderer.RenderingType;
import cz.visitlab.core.events.IGenericEventListener;
import cz.visitlab.core.events.INotificationBroadcaster;
import java.util.Collection;
import lombok.NonNull;

/**
 * The interface representing a component which is able to listen and react to tunnel rendering changes.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:caver@caver.cz">Caver Team</a>
 */
public interface ITunnelRenderingListener extends IGenericEventListener {

//==============================================================================
// Interface Methods
//==============================================================================
    /**
     * Invoked when a tunnel rendering type is activated.
     *
     * @param tunnels the tunnels relevant to the event
     * @param type    the activated rendering type
     */
    public void tunnelRenderingTypeActivated(Collection<Tunnel> tunnels, RenderingType type);

    /**
     * Invoked when a tunnel rendering type is deactivated.
     *
     * @param tunnels the tunnels relevant to the event
     * @param type    the deactivated rendering type
     */
    public void tunnelRenderingTypeDeactivated(Collection<Tunnel> tunnels, RenderingType type);

    /**
     * Invoked when a single tunnel rendering type is set.
     *
     * @param tunnels the tunnels relevant to the event
     * @param type    the rendering type that was set
     */
    public void tunnelRenderingTypeSet(Collection<Tunnel> tunnels, RenderingType type);

    /**
     * Invoked when the rendering of a tunnel has started.
     */
    public void tunnelRenderingStarted();

    /**
     * Invoked when the rendering of all tunnels has finished.
     */
    public void tunnelRenderingFinished();

    /**
     * A convenience method that is invoked when the currently active tunnels have changed. The main intention for this
     * event is to enable reaction to tunnels activity changes without the need to register {@link TunnelListener}.
     */
    public void activeTunnelsChanged();

//==============================================================================
// Static Methods
//==============================================================================
    /**
     * Notifies all listeners registered with a specified broadcaster that a tunnel rendering type has been activated.
     * <p>
     * The notification happens only if the {@link #canBroadcast()} called on the broadcaster returns {@code true}).
     *
     * @param broadcaster   the relevant broadcaster whose listeners will be notified
     * @param tunnels       the tunnels relevant to the event
     * @param renderingType the activated rendering type
     */
    public static void fireTunnelRenderingTypeActivatedEvent(@NonNull INotificationBroadcaster broadcaster, @NonNull Collection<Tunnel> tunnels, @NonNull RenderingType renderingType) {
        if (broadcaster.canBroadcast()) {
            broadcaster.getSpecificListeners(ITunnelRenderingListener.class).forEach((listener) -> {
                listener.tunnelRenderingTypeActivated(tunnels, renderingType);
            });
        }
    }

    /**
     * Notifies all listeners registered with a specified broadcaster that a tunnel rendering type has been deactivated.
     * <p>
     * The notification happens only if the {@link #canBroadcast()} called on the broadcaster returns {@code true}).
     *
     * @param broadcaster   the relevant broadcaster whose listeners will be notified
     * @param tunnels       the tunnels relevant to the event
     * @param renderingType the deactivated rendering type
     */
    public static void fireTunnelRenderingTypeDeactivatedEvent(@NonNull INotificationBroadcaster broadcaster, @NonNull Collection<Tunnel> tunnels, @NonNull RenderingType renderingType) {
        if (broadcaster.canBroadcast()) {
            broadcaster.getSpecificListeners(ITunnelRenderingListener.class).forEach((listener) -> {
                listener.tunnelRenderingTypeDeactivated(tunnels, renderingType);
            });
        }
    }

    /**
     * Notifies all listeners registered with a specified broadcaster that a single tunnel rendering type has been set.
     * <p>
     * The notification happens only if the {@link #canBroadcast()} called on the broadcaster returns {@code true}).
     *
     * @param broadcaster   the relevant broadcaster whose listeners will be notified
     * @param tunnels       the tunnels relevant to the event
     * @param renderingType the rendering type that was set
     */
    public static void fireTunnelRenderingTypeSetEvent(@NonNull INotificationBroadcaster broadcaster, @NonNull Collection<Tunnel> tunnels, @NonNull RenderingType renderingType) {
        if (broadcaster.canBroadcast()) {
            broadcaster.getSpecificListeners(ITunnelRenderingListener.class).forEach((listener) -> {
                listener.tunnelRenderingTypeSet(tunnels, renderingType);
            });
        }
    }

    /**
     * Notifies all listeners registered with a specified broadcaster that the rendering of a tunnel has started.
     * <p>
     * The notification happens only if the {@link #canBroadcast()} called on the broadcaster returns {@code true}).
     *
     * @param broadcaster the relevant broadcaster whose listeners will be notified
     */
    public static void fireTunnelRenderingStartedEvent(INotificationBroadcaster broadcaster) {
        if (broadcaster.canBroadcast()) {
            broadcaster.getSpecificListeners(ITunnelRenderingListener.class).forEach((listener) -> {
                listener.tunnelRenderingStarted();
            });
        }
    }

    /**
     * Notifies all listeners registered with a specified broadcaster that the rendering of all tunnels has finished.
     * <p>
     * The notification happens only if the {@link #canBroadcast()} called on the broadcaster returns {@code true}).
     *
     * @param broadcaster the relevant broadcaster whose listeners will be notified
     */
    public static void fireTunnelRenderingFinishedEvent(INotificationBroadcaster broadcaster) {
        if (broadcaster.canBroadcast()) {
            broadcaster.getSpecificListeners(ITunnelRenderingListener.class).forEach((listener) -> {
                listener.tunnelRenderingFinished();
            });
        }
    }

    /**
     * Notifies all listeners registered with a specified broadcaster that the currently active tunnels have changed.
     * <p>
     * The notification happens only if the {@link #canBroadcast()} called on the broadcaster returns {@code true}).
     *
     * @param broadcaster the relevant broadcaster whose listeners will be notified
     */
    public static void fireActiveTunnelsChangedEvent(INotificationBroadcaster broadcaster) {
        if (broadcaster.canBroadcast()) {
            broadcaster.getSpecificListeners(ITunnelRenderingListener.class).forEach((listener) -> {
                listener.activeTunnelsChanged();
            });
        }
    }
}
