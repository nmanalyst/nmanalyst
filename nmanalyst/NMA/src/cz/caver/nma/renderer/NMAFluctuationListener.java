/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.renderer;

import com.caversoft.structure.Structure;
import cz.visitlab.core.events.IGenericEventListener;
import java.util.List;

/**
 *
 * @author Pierre
 */
public interface NMAFluctuationListener extends IGenericEventListener {

    /**
     * Invoked when correlation threshold is changed via controller.
     */
    
    public void onComparativeModeActivated();
    
    public void onComparativeModeDeactivated();
    
    public void onStructuralAlignmentModeActivated();
    
    public void onStructuresAlignmentComputed();
    
    public void onFluctuationsComputed(List<Structure> structureList);
    
    public void onFluctuationsChanged(Structure structure);
}
