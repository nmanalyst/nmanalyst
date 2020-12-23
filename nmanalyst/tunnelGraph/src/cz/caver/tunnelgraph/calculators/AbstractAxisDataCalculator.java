package cz.caver.tunnelgraph.calculators;

import com.caversoft.tunnel.model.Tunnel;
import java.util.ArrayList;
import java.util.List;

/**
 *
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public abstract class AbstractAxisDataCalculator implements AxisDataCalculator {

    @Override
    public List<List<Number>> getAxisData(List<Tunnel> tunnels, int snapshotId) {
        List<List<Number>> axisData = new ArrayList<>();
        for (Tunnel tunnel : tunnels) {
            axisData.add(getAxisData(tunnel, snapshotId));
        }
        return axisData;
    }

    protected abstract List<Number> getAxisData(Tunnel tunnel, int snapshotId);
}
