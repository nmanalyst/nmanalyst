package cz.caver.tunnelgraph.calculators;

import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector4f;

/**
 *
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class LengthDataCalculator extends AbstractAxisDataCalculator {

    @Override
    public List<Number> getAxisData(Tunnel tunnel, int snapshotId) {
        List<Number> axisData = new ArrayList<>();

        TunnelSnapshot tunnelSnapshot = null;

        for (TunnelSnapshot snapshot : tunnel.getTunnelSnapshots()) {
            if (snapshot.getSnapshotId() == snapshotId) {
                tunnelSnapshot = snapshot;
            }
        }

        if (tunnelSnapshot != null) {
            double length = 0;
            Vector4f a;
            Vector4f b = tunnelSnapshot.getSphere(0);

            for (int j = 0; j < tunnelSnapshot.getSphereCount(); j++) {
                a = b;
                b = tunnelSnapshot.getSphere(j);
                length += TunnelCalculatorlUtilities.distance(a, b);
                axisData.add(length);
            }
        }
        return axisData;
    }
}
