package com.caversoft.graph;

import com.caversoft.tunnel.model.Tunnel;
import java.util.List;

/**
 * Listener connected to graph events.
 *
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 */
public interface GraphListener {

    public void tunnelsAddedToGraph(List<Tunnel> tunnels);

    public void tunnelsRemovedFromGraph(List<Tunnel> tunnels);
}
