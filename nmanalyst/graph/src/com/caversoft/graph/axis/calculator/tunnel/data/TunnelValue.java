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
public class TunnelValue {

    private Map<Integer, List<Number>> data;

    public TunnelValue() {
        data = new HashMap<>();
    }

    public void addSnapshotValue(int snapshotId, Number value) {
        if (data.get(snapshotId) == null) {
            data.put(snapshotId, new ArrayList<Number>());
        }
        data.get(snapshotId).add(value);
    }

    public List<Number> getSnapshotValues(int snaphsotId) {
        return data.get(snaphsotId);
    }
}
