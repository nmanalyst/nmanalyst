package cz.caver.tunnelgraph.calculators;

import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector4f;

/**
 *
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class DistanceDataCalculator extends AbstractAxisDataCalculator {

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
            Vector4f firstSphere = tunnelSnapshot.getSphere(0);
            Vector4f currentSphere;

            for (int i = 0; i < tunnelSnapshot.getSphereCount(); i++) {
                currentSphere = tunnelSnapshot.getSphere(i);
                axisData.add(TunnelCalculatorlUtilities.distance(firstSphere, currentSphere));
            }
        }
        return axisData;
    }
}
