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
public class RadiusDataCalculator extends AbstractAxisDataCalculator {

    @Override
    public List<Number> getAxisData(Tunnel tunnel, int snapshotId) {
        List<Number> axisData = new ArrayList<>();

        TunnelSnapshot tunnelSnapshot = null;

        // TODO make snapshots mapped in tunnel
        for (TunnelSnapshot snapshot : tunnel.getTunnelSnapshots()) {
            if (snapshot.getSnapshotId() == snapshotId) {
                tunnelSnapshot = snapshot;
            }
        }

        if (tunnelSnapshot != null) {
            for (int i = 0; i < tunnelSnapshot.getSphereCount(); i++) {
                axisData.add(tunnelSnapshot.getSphere(i).w);
            }
        }
        return axisData;
    }
}
