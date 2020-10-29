package com.caversoft.structure.symmetry;

import com.caversoft.structure.Structure;
import java.util.EventListener;

/**
 * This interface enables to listen to the symmetries addition and removal
 * events.
 * 
 * @see SymmetryController#addSymmetryListener
 * @see SymmetryController#removeSymmetryListener
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public interface SymmetryListener extends EventListener {
    
    void symmetriesAdded(Structure structure);
    
    void symmetriesRemoved(Structure structure);
    
}
