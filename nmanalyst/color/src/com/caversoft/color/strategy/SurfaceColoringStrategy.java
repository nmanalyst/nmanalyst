package com.caversoft.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.core.math.geometry.Vertex;
import java.util.List;

/**
 * This interface is supposed to be implemented by strategies that are able to
 * color surfaces, e.g., structure surface or tunnel surface.
 * 
 * @param <C> type of colorable
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public interface SurfaceColoringStrategy<C extends Colorable> extends ColoringStrategy {
    
    /**
     * Returns colors for the surface {@code vertices}.
     * <p>
     * This batch API enables efficient implementation of surface coloring.
     * 
     * @param vertices vertices
     * @param colorable colorable
     * @param profile color profile
     * 
     * @return vertex colors
     */
    List<Color> getColors(List<Vertex> vertices, C colorable, ColorProfile profile);
    
    /**
     * Returns colors for the surface {@code vertices}. When implemented by a
     * strategy this method enables caching intermediate values needed by the
     * coloring algotithm, i.e., Coloumbic potential for vertices.
     * <p>
     * This batch API enables efficient implementation of surface coloring.
     * 
     * @param vertices vertices
     * @param cacheId cache ID
     * @param colorable colorable
     * @param profile color profile
     * 
     * @return vertex colors
     */
    List<Color> getColors(List<Vertex> vertices, Object cacheId, C colorable, ColorProfile profile);
    
}
