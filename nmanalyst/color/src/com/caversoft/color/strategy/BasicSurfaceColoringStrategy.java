package com.caversoft.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringGroup;
import com.caversoft.color.ColoringType;
import com.caversoft.core.math.geometry.Vertex;
import java.util.List;
import java.util.Set;

/**
 * TODO comment
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public abstract class BasicSurfaceColoringStrategy<C extends Colorable> extends AbstractColoringStrategy
        implements SurfaceColoringStrategy<C> {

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
    public BasicSurfaceColoringStrategy(ColorController controller, ColoringGroup group,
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
    public BasicSurfaceColoringStrategy(ColorController controller, Set<? extends ColoringGroup> groups,
            ColoringType type, String name, boolean isDefault) {
        
        super(controller, groups, type, name, isDefault);
    }

    /**
     * {@inheritDoc}
     * <p>
     * <b>Note:</b> This default implementation <b>does not</b> perform caching
     * but delegates to {@link #getColors(List, Colorable, ColorProfile)}
     * instead.
     */
    @Override
    public List<Color> getColors(List<Vertex> vertices, Object cacheId, C colorable, ColorProfile profile) {
        return getColors(vertices, colorable, profile);
    }
    
}
