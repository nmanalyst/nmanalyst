package com.caversoft.color.strategy;

import java.util.Comparator;

/**
 * Compares coloring strategies by name for sorting.
 *
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 */
public class ColoringStrategyComparator implements Comparator<ColoringStrategy> {

    @Override
    public int compare(ColoringStrategy o1, ColoringStrategy o2) {
        return o1.getName().compareTo(o2.getName());
    }
    
}
