package com.caversoft.structure.color.strategy;

import com.caversoft.color.strategy.SurfaceColoringStrategy;
import com.caversoft.structure.Structure;

/**
 * Strategy for coloring a molecular surface, e.g., by electrostatics.
 * <p>
 * This interface is a marker interface as it used to determine whether a
 * strategy can be used to color a molecular surface.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public interface StructureSurfaceColoringStrategy extends SurfaceColoringStrategy<Structure> {
    
}
