package cz.caver.tunnelgraph.tunneldata;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public interface TunnelDataSetCollectionListener {

    void tunnelDataSetAdded(TunnelDataSetCollectionEvent evt);

    void tunnelDataSetRemoved(TunnelDataSetCollectionEvent evt);

    void tunnelDataSetChanged(TunnelDataSetCollectionEvent evt);
}
