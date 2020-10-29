package cz.caver.renderer.filter;

import com.caversoft.structure.Structure;

/**
 * Classes implementing this interface can listen to structure filter changes.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public interface StructureFilterListener {
    
    /**
     * Fired when structure filters change.
     * 
     * @param structure
     * @param filters 
     */
    public void structureFiltersChanged(Structure structure);
    
}
