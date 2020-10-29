package com.caversoft.graph.axis.calculator;

import java.util.List;
import java.util.Map;
import java.util.SortedSet;

/**
 *
 * @author xsustr
 */
public interface ValueCalculator<E> extends AxisDataCalculator {

    /**
     * Calculates number data for given entity according to its implementation.
     *
     * @param entity entity for which the data will be computed
     * @return return values corresponding to the implementation
     */
    Map<E, List<Number>> getAxisData(SortedSet<E> entity, List<Integer> parameters);
}
