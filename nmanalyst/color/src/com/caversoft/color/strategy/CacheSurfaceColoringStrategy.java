package com.caversoft.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringGroup;
import com.caversoft.color.ColoringType;
import com.caversoft.core.math.geometry.Vertex;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import java.util.List;
import java.util.Set;

/**
 * TODO comment
 * 
 * @param <C> colorable type
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public abstract class CacheSurfaceColoringStrategy<C extends Colorable> extends AbstractColoringStrategy
        implements SurfaceColoringStrategy<C> {
    
    /**
     * Vertex values cache.
     */
    protected Cache<Object, float[]> cache = CacheBuilder.newBuilder()
            .weakKeys()
            .build();
    
    /**
     * Initializes common properties needed by specific coloring strategies.
     * <p>
     * Shortcut to {@link AbstractSurfaceColoringStrategy(ColorController, Set, ColoringType, String, boolean)}.
     * 
     * @param controller color controller
     * @param group group which is colored by this strategy
     * @param type type
     * @param name name
     * @param isDefault default 
     */
    public CacheSurfaceColoringStrategy(ColorController controller, ColoringGroup group,
            ColoringType type, String name, boolean isDefault) {
        
        super(controller, group, type, name, isDefault);
    }

    /**
     * Initializes common properties needed by specific coloring strategies.
     * 
     * @param controller color controller
     * @param groups groups which are colored by this strategy
     * @param type type
     * @param name name
     * @param isDefault default 
     */
    public CacheSurfaceColoringStrategy(ColorController controller, Set<? extends ColoringGroup> groups,
            ColoringType type, String name, boolean isDefault) {
        
        super(controller, groups, type, name, isDefault);
    }

    /**
     * {@inheritDoc}
     * <p>
     * <b>Note:</b> This method does not use caching.
     */
    @Override
    public List<Color> getColors(List<Vertex> vertices, C colorable, ColorProfile profile) {
        float[] values = getValues(vertices, colorable, profile);
        return getColors(vertices, values, colorable, profile);
    }

    /**
     * {@inheritDoc}
     * <p>
     * This method employs caching of intermediate values for vertices.
     */
    @Override
    public List<Color> getColors(List<Vertex> vertices, Object cacheId, C colorable, ColorProfile profile) {
        float[] values = cache.getIfPresent(cacheId);
        
        if (values == null) {
            values = getValues(vertices, colorable, profile);
            cache.put(cacheId, values);
        }
        
        return getColors(vertices, values, colorable, profile);
    }
    
    protected abstract float[] getValues(List<Vertex> vertices, C colorable, ColorProfile profile);
    
    protected abstract List<Color> getColors(List<Vertex> vertices, float[] values, C colorable, ColorProfile profile);
    
}
