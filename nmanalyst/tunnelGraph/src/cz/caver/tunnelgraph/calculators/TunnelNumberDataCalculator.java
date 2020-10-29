package cz.caver.tunnelgraph.calculators;

import com.caversoft.tunnel.model.Tunnel;
import java.util.ArrayList;
import java.util.List;

/**
 *
 *
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 * @date $Id$
 */
public class TunnelNumberDataCalculator implements AxisDataCalculator {

    @Override
    public List<List<Number>> getAxisData(List<Tunnel> tunnels, int snapshotId) {
        List<List<Number>> axisData = new ArrayList<>();
        for (int i = 0; i < tunnels.size(); i++) {
            List<Number> tunnelData = new ArrayList<>();
            tunnelData.add(i + 1);
            axisData.add(tunnelData);
        }
        return axisData;
    }
}
