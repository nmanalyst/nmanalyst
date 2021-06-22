package com.caversoft.graph.axis.calculator.tunnel.data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 *
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class TunnelValueSet {

    private Map<Integer, List<List<Number>>> data;

    public TunnelValueSet() {
        data = new HashMap<>();
    }

    public void addSnapshotData(int snapshotId, List<Number> snapshotData) {
        if (data.get(snapshotId) == null) {
            data.put(snapshotId, new ArrayList<List<Number>>());
        }
        data.get(snapshotId).add(snapshotData);
    }

    public List<List<Number>> getSnapshotData(int snaphsotId) {
        return data.get(snaphsotId);
    }
}
