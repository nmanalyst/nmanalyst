package cz.caver.tunnelgraph.calculators2d;

import com.caversoft.tunnel.model.Tunnel;
import cz.caver.tunnelgraph.calculators.Param;
import cz.caver.tunnelgraph.tunneldata.TunnelDataSet;
import java.util.SortedSet;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public interface Calculator2D {

    Param getFirstParam();

    Param getSecondParam();

    TunnelDataSet getDataSet(SortedSet<Tunnel> tunnels);
}
