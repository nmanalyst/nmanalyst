package cz.caver.controller.selection.color;

import com.caversoft.color.strategy.SurfaceColoringStrategy;
import cz.caver.controller.selection.StructureSelection;

/**
 * Strategy for coloring a selection's molecular surface, e.g., by
 * electrostatics.
 * <p>
 * This interface is a marker interface as it used to determine whether a
 * strategy can be used to color a selection's molecular surface.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public interface SelectionSurfaceColoringStrategy extends SurfaceColoringStrategy<StructureSelection> {
    
}
