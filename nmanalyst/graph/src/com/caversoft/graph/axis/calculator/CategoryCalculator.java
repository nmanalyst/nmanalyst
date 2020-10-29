package com.caversoft.graph.axis.calculator;

import java.util.List;
import java.util.SortedSet;

/**
 *
 * @author Vilém Šustr
 */
public interface CategoryCalculator<E> extends AxisDataCalculator {

    /**
     * Calculates string data for given entity according to its implementation.
     *
     * @param entity entity for which the data will be computed
     * @return return string values corresponding to the implementation
     */
    List<String> getAxisData(SortedSet<E> entity);
}
