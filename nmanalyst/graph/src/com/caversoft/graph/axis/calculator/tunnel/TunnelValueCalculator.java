package com.caversoft.graph.axis.calculator.tunnel;

import com.caversoft.graph.axis.calculator.ValueCalculator;
import com.caversoft.tunnel.model.Tunnel;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;

/**
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public interface TunnelValueCalculator extends ValueCalculator<Tunnel> {

    @Override
    Map<Tunnel, List<Number>> getAxisData(SortedSet<Tunnel> tunnels, List<Integer> snapshotIds);
}
