package com.caversoft.color;

import java.util.Collection;
import org.openide.util.Lookup;

/**
 * Base class that makes easier for rendering strategies to keep and register
 * their coloring groups.
 * 
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class ColorableRenderingStrategy {

    private ColoringGroup coloringGroup;

    /**
     * Registers this rendering strategy as a colorable one.
     * 
     * @param group coloring group
     * @param globalType global coloring type, i.e., structure, selection, tunnel
     */
    protected final void registerColorable(ColoringGroup group, ColoringGlobalType globalType) {
        coloringGroup = group;
        // FIXME do not register to all controllers
        Collection<? extends ColorController> controllers = Lookup.getDefault().lookupAll(ColorController.class);
        for (ColorController cc : controllers) {
            cc.registerColoringGroup(globalType, group);
        }
    }

    /**
     * Gets strategy name.
     *
     * @return
     */
    public ColoringGroup getColoringGroup() {
        return coloringGroup;
    }

    @Override
    public String toString() {
        return coloringGroup.getName();
    }
    
}
