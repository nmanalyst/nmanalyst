package cz.caver.tunnelgraph.tunnels;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public interface GraphTunnelListener {

    public void tunnelAdded(GraphTunnelEvent event);

    public void tunnelRemoved(GraphTunnelEvent event);

    public void tunnelChanged(GraphTunnelEvent event);
}
