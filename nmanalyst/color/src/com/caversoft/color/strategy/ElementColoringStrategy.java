package com.caversoft.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorProfile;

/**
 * This interface is supposed to be implemented by strategies that are able to
 * color elements of colorable, e.g., structure atoms or tunnel spheres.
 * 
 * @param <E> element type
 * @param <C> colorable type
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public interface ElementColoringStrategy<E, C> extends ColoringStrategy {
    
    /**
     * Returns color for the {@code element}.
     * 
     * @param element element
     * @param colorable colorable
     * @param profile color profile
     * 
     * @return color for {@code element}
     */
    Color getColor(E element, C colorable, ColorProfile profile);
    
}
