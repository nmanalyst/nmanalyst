package cz.visitlab.renderer.events;

import com.caversoft.tunnel.model.Tunnel;
import cz.caver.renderer.RenderingType;
import cz.visitlab.core.events.IGenericEventListener;
import cz.visitlab.core.events.INotificationBroadcaster;
import java.util.Collection;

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
     * Represents a reaction on a tunnel rendering type activation.
     *
     * @param tunnels the tunnels relevant to the event
     * @param type    the activated rendering type
     */
    public void tunnelRenderingTypeActivated(Collection<Tunnel> tunnels, RenderingType type);

    /**
     * Represents a reaction on a tunnel rendering type deactivation.
     *
     * @param tunnels the tunnels relevant to the event
     * @param type    the deactivated rendering type
     */
    public void tunnelRenderingTypeDeactivated(Collection<Tunnel> tunnels, RenderingType type);

    /**
     * Represents a reaction on setting a single tunnel rendering type.
     *
     * @param tunnels the tunnels relevant to the event
     * @param type    the rendering type that was set
     */
    public void tunnelRenderingTypeSet(Collection<Tunnel> tunnels, RenderingType type);

    /**
     * Represents a reaction on change of the active tunnel rendering types set.
     */
    //@Deprecated - xjurc: why? similar event exists in StructureRenderingListener
    public void tunnelRenderingTypesChanged();

    /**
     * Represents a reaction on tunnel rendering start.
     */
    public void tunnelRenderingStarted();

    /**
     * Represents a reaction on tunnel rendering finish.
     */
    public void tunnelRenderingFinished();

//==============================================================================
// Deault mehotds
//==============================================================================
    /**
     * Notifies all listeners registered with a specified broadcaster that a tunnel rendering type has been activated.
     *
     * @param broadcaster   the relevant broadcaster whose listeners will be notified
     * @param tunnels       the tunnels relevant to the event
     * @param renderingType the activated rendering type
     */
    public static void fireTunnelRenderingTypeActivated(INotificationBroadcaster broadcaster, Collection<Tunnel> tunnels, RenderingType renderingType) {
        broadcaster.getSpecificListeners(ITunnelRenderingListener.class).forEach((listener) -> {
            listener.tunnelRenderingTypeActivated(tunnels, renderingType);
        });
    }

    /**
     * Notifies all listeners registered with a specified broadcaster that a tunnel rendering type has been deactivated.
     *
     * @param broadcaster   the relevant broadcaster whose listeners will be notified
     * @param tunnels       the tunnels relevant to the event
     * @param renderingType the deactivated rendering type
     */
    public static void fireTunnelRenderingTypeDeactivated(INotificationBroadcaster broadcaster, Collection<Tunnel> tunnels, RenderingType renderingType) {
        broadcaster.getSpecificListeners(ITunnelRenderingListener.class).forEach((listener) -> {
            listener.tunnelRenderingTypeDeactivated(tunnels, renderingType);
        });
    }

    /**
     * Notifies all listeners registered with a specified broadcaster that a single tunnel rendering type has been set.
     *
     * @param broadcaster   the relevant broadcaster whose listeners will be notified
     * @param tunnels       the tunnels relevant to the event
     * @param renderingType the rendering type that was set
     */
    public static void fireTunnelRenderingTypeSet(INotificationBroadcaster broadcaster, Collection<Tunnel> tunnels, RenderingType renderingType) {
         broadcaster.getSpecificListeners(ITunnelRenderingListener.class).forEach((listener) -> {
            listener.tunnelRenderingTypeSet(tunnels, renderingType);
        });
    }

    /**
     * Notifies all listeners registered with a specified broadcaster that rendering types have changed.
     *
     * @param broadcaster the relevant broadcaster whose listeners will be notified
     */
    public static void fireTunnelRenderingTypesChangedEvent(INotificationBroadcaster broadcaster) {
        broadcaster.getSpecificListeners(ITunnelRenderingListener.class).forEach((listener) -> {
            listener.tunnelRenderingTypesChanged();
        });
    }

    /**
     * Notifies all listeners registered with a specified broadcaster that a tunnel is being rendered.
     *
     * @param broadcaster the relevant broadcaster whose listeners will be notified
     */
    public static void fireTunnelRenderingStarted(INotificationBroadcaster broadcaster) {
        broadcaster.getSpecificListeners(ITunnelRenderingListener.class).forEach((listener) -> {
            listener.tunnelRenderingStarted();
        });
    }

    /**
     * Notifies all listeners registered with a specified broadcaster that rendering types have changed.
     *
     * @param broadcaster the relevant broadcaster whose listeners will be notified
     */
    public static void fireTunnelRenderingFinished(INotificationBroadcaster broadcaster) {
        broadcaster.getSpecificListeners(ITunnelRenderingListener.class).forEach((listener) -> {
            listener.tunnelRenderingFinished();
        });
    }
}
