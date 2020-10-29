package cz.caver.tunnelgraph.calculators;

import com.caversoft.tunnel.model.Tunnel;
import java.util.List;

/**
 *
 * @author xsustr
 */
public interface AxisDataCalculator {

    /**
     * Returns data for a tunnel according to the implementation.
     *
     * @param tunnels given tunnels
     * @param snapshotId given tunnel snapshotId
     * @return list of values corresponding to the implementation's parameter
     * type
     */
    List<List<Number>> getAxisData(List<Tunnel> tunnels, int snapshotId);
}
