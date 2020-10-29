package cz.caver.renderer;

import com.caversoft.tunnel.model.Tunnel;
import java.util.Collection;

/**
 * Interface representing a component which is able to listen and react to
 * channel rendering changes.
 */
public interface TunnelRenderingListener {

    /**
     * Represents a reaction on a tunnel rendering type activation.
     *
     * @param tunnels related tunnels
     * @param type activated rendering type
     */
    public void tunnelRenderingTypeActivated(Collection<Tunnel> tunnels, RenderingType type);

    /**
     * Represents a reaction on setting a single tunnel rendering type.
     *
     * @param tunnels related tunnels
     * @param type set rendering type
     */
    public void tunnelRenderingTypeSet(Collection<Tunnel> tunnels, RenderingType type);

    /**
     * Represents a reaction on a tunnel rendering type deactivation.
     *
     * @param tunnels related tunnels
     * @param type deactivated rendering type
     */
    public void tunnelRenderingTypeDeactivated(Collection<Tunnel> tunnels, RenderingType type);

    /**
     * Implements reaction on change of the active channel rendering types set.
     */
    //@Deprecated - xjurc: why? similar event exists in StructureRenderingListener
    public void tunnelRenderingTypesChanged();

    /**
     * Implements reaction on channel rendering start.
     */
    public void tunnelRenderingStarted();

    /**
     * Implements reaction on channel rendering finish.
     */
    public void tunnelRenderingFinished();
    
}
