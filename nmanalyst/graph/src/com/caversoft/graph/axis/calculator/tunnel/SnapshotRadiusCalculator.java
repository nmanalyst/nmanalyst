package com.caversoft.graph.axis.calculator.tunnel;

import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;

/**
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class SnapshotRadiusCalculator implements TunnelValueCalculator {

    @Override
    public Map<Tunnel, List<Number>> getAxisData(SortedSet<Tunnel> tunnels, List<Integer> snapshotIds) {
        Map<Tunnel, List<Number>> axisData = new HashMap<>();
        for (Tunnel tunnel : tunnels) {
            List<Number> values = new ArrayList<>();
            for (TunnelSnapshot snapshot : tunnel.getTunnelSnapshots()) {
                if (snapshotIds.contains(snapshot.getSnapshotId())) {
                    for (int i = 0; i < snapshot.getSphereCount(); i++) {
                        values.add(new Double(snapshot.getSphere(i).w));
                    }
                }
            }
            axisData.put(tunnel, values);
        }
        return axisData;
    }
}
