package cz.caver.gui.structure.sequence;

import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;

/**
 * Sequence pick listener. Enables listening to pick events from a sequence.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public interface SequencePickListener {
   
    /**
     * Fired when a chain is picked from a sequence.
     * 
     * @param chain 
     */
    void chainPicked(Chain chain);
    
    /**
     * Fired when a residue is picker from a sequence.
     * 
     * @param residue 
     */
    void residuePicked(Residue residue);
    
}
