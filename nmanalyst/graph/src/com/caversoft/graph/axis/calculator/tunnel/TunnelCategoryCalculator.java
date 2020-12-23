package com.caversoft.graph.axis.calculator.tunnel;

import com.caversoft.graph.axis.calculator.CategoryCalculator;
import com.caversoft.tunnel.model.Tunnel;
import java.util.List;
import java.util.SortedSet;

/**
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public interface TunnelCategoryCalculator extends CategoryCalculator<Tunnel> {

    @Override
    public List<String> getAxisData(SortedSet<Tunnel> tunnels);
}
