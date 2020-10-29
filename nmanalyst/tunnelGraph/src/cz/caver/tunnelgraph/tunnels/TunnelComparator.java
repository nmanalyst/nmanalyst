package cz.caver.tunnelgraph.tunnels;

import com.caversoft.tunnel.model.Tunnel;
import java.util.Comparator;

/**
 *
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 *
 */
public class TunnelComparator implements Comparator<Tunnel> {

    @Override
    public int compare(Tunnel t1, Tunnel t2) {
        return t1.getInternalId() - t2.getInternalId();
    }
}
