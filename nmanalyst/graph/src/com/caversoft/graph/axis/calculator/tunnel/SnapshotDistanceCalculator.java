package com.caversoft.graph.axis.calculator.tunnel;

import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import com.caversoft.tunnel.util.TunnelUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import javax.vecmath.Vector4f;

/**
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class SnapshotDistanceCalculator implements TunnelValueCalculator {

    @Override
    public Map<Tunnel, List<Number>> getAxisData(SortedSet<Tunnel> tunnels, List<Integer> snapshotIds) {
        Map<Tunnel, List<Number>> axisData = new HashMap<>();
        for (Tunnel tunnel : tunnels) {
            List<Number> values = new ArrayList<>();
            for (TunnelSnapshot snapshot : tunnel.getTunnelSnapshots()) {
                if (snapshotIds.contains(snapshot.getSnapshotId())) {
                    Vector4f firstSphere = snapshot.getSphere(0);
                    Vector4f currentSphere;
                    for (int i = 0; i < snapshot.getSphereCount(); i++) {
                        currentSphere = snapshot.getSphere(i);
                        values.add(TunnelUtils.distance(firstSphere, currentSphere));
                    }
                }
            }
            axisData.put(tunnel, values);
        }
        return axisData;
    }
}
