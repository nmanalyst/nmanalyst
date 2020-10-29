package cz.caver.tunnelgraph.tunneldata;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public class TunnelDataSetEvent {

    private final TunnelDataSet tunnelDataSet;
    private final Comparable<?> key;

    public TunnelDataSetEvent(TunnelDataSet tunnelDataSet, Comparable<?> key) {
        this.tunnelDataSet = tunnelDataSet;
        this.key = key;
    }

    public Comparable<?> getKey() {
        return key;
    }

    public TunnelDataSet getTunnelDataSet() {
        return tunnelDataSet;
    }
    
}
