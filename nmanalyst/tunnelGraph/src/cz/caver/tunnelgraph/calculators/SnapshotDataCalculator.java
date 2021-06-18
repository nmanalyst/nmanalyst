package cz.caver.tunnelgraph.calculators;

import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import java.util.ArrayList;
import java.util.List;
import org.jfree.data.xy.XYSeries;

/**
 *
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class SnapshotDataCalculator extends AbstractAxisDataCalculator {

    @Override
    public List<Number> getAxisData(Tunnel tunnel, int snapshotId) {
        List<Number> axisData = new ArrayList<>();

        for (TunnelSnapshot ch : tunnel.getTunnelSnapshots()) {
            if (ch != null) {
                axisData.add(ch.getSnapshotId() + 1);
            }
        }

        return axisData;
    }
}
