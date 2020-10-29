package com.caversoft.graph.axis.calculator.tunnel;

import com.caversoft.graph.axis.calculator.CategoryCalculator;
import com.caversoft.tunnel.model.Tunnel;
import java.util.List;
import java.util.SortedSet;

/**
 *
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 * @date $Id$
 */
public interface TunnelCategoryCalculator extends CategoryCalculator<Tunnel> {

    @Override
    public List<String> getAxisData(SortedSet<Tunnel> tunnels);
}
