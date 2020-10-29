package cz.caver.tunnelgraph.tunneldata;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public class TunnelDataSetCollectionEvent {

    private final TunnelDataSetCollection collection;
    private final TunnelDataSet tunnelDataSet;
    private final int tunnelDataSetId;

    public TunnelDataSetCollectionEvent(TunnelDataSetCollection collection, TunnelDataSet tunnelDataSet, int tunnelDataSetId) {
        this.collection = collection;
        this.tunnelDataSet = tunnelDataSet;
        this.tunnelDataSetId = tunnelDataSetId;
    }

    public TunnelDataSetCollection getCollection() {
        return collection;
    }

    public TunnelDataSet getTunnelDataSet() {
        return tunnelDataSet;
    }

    public int getTunnelDataSetId() {
        return tunnelDataSetId;
    }
}
