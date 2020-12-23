package cz.caver.tunnelgraph.calculators;

import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import java.util.ArrayList;
import java.util.List;

/**
 *
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class AverageWidthDataCalculator extends AbstractAxisDataCalculator {

    @Override
    public List<Number> getAxisData(Tunnel tunnel, int snapshotId) {
        List<Number> axisData = new ArrayList<>();

        for (TunnelSnapshot ch : tunnel.getTunnelSnapshots()) {
            if (ch != null) {
                axisData.add(TunnelCalculatorlUtilities.avgWidth(ch));
            }
        }

        return axisData;
    }
}
