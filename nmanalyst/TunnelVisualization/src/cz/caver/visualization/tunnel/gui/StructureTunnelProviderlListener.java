package cz.caver.visualization.tunnel.gui;

import com.caversoft.tunnel.model.Tunnel;

/**
 * The listener interface for receiving "interesting" events from
 * {@link StructureTunnelProviderController}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface StructureTunnelProviderlListener extends StructureProviderListener {

    /**
     * Invokes when the active tunnel is changed.
     *
     * @param tunnel the new active tunnel
     */
    public void onActiveTunnelChanged(Tunnel tunnel);
}
