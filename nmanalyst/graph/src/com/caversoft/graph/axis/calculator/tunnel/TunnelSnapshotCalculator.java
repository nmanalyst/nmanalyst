package com.caversoft.graph.axis.calculator.tunnel;

import com.caversoft.tunnel.model.Tunnel;
import java.util.ArrayList;
import java.util.List;
import java.util.SortedSet;

/**
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class TunnelSnapshotCalculator implements TunnelCategoryCalculator {

    @Override
    public List<String> getAxisData(SortedSet<Tunnel> tunnels) {
        List<String> snapshots = new ArrayList<>();
        int snapshotCount = 1;

        if (!tunnels.isEmpty()) {
            // is dynamic
            if (tunnels.first().getStructure().isDynamic()) {
                for (Tunnel tunnel : tunnels) {
                    if (tunnel.getStructure().getSnapshotCount() > snapshotCount) {
                        snapshotCount = tunnel.getStructure().getSnapshotCount();
                    }
                }
            } else {
                // might gave multiple tunnels in one snapshot
                for (Tunnel tunnel : tunnels) {
                    if (tunnel.getTunnelSnapshots().size() > snapshotCount) {
                        snapshotCount = tunnel.getTunnelSnapshots().size();
                    }
                }
            }
        }

        for (int i = 1; i <= snapshotCount; i++) {
            snapshots.add(Integer.toString(i));
        }
        return snapshots;
    }
}
