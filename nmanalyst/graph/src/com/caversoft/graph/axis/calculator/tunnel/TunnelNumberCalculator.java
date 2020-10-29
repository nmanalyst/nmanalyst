package com.caversoft.graph.axis.calculator.tunnel;

import com.caversoft.tunnel.model.Tunnel;
import java.util.ArrayList;
import java.util.List;
import java.util.SortedSet;

/**
 *
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 * @date $Id$
 */
public class TunnelNumberCalculator implements TunnelCategoryCalculator {

    @Override
    public List<String> getAxisData(SortedSet<Tunnel> tunnels) {
        List<String> tunnelNumbers = new ArrayList<>();
        for (Tunnel tunnel : tunnels) {
            tunnelNumbers.add(Integer.toString(tunnel.getPriority()));
        }
        return tunnelNumbers;
    }
}
