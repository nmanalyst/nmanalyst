package com.caversoft.graph;

import com.caversoft.tunnel.model.Tunnel;
import java.util.List;

/**
 * Listener connected to graph events.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public interface GraphListener {

    public void tunnelsAddedToGraph(List<Tunnel> tunnels);

    public void tunnelsRemovedFromGraph(List<Tunnel> tunnels);
}
