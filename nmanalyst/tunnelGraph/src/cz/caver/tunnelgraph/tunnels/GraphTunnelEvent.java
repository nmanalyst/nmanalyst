package cz.caver.tunnelgraph.tunnels;

import com.caversoft.tunnel.model.Tunnel;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public class GraphTunnelEvent {

    private final TunnelGraphController source;
    private final Tunnel tunnel;

    public GraphTunnelEvent(TunnelGraphController source, Tunnel tunnel) {
        this.source = source;
        this.tunnel = tunnel;
    }

    public TunnelGraphController getSource() {
        return source;
    }

    public Tunnel getTunnel() {
        return tunnel;
    }
}
