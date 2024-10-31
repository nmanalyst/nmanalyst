package cz.caver.nma;

import com.caversoft.structure.Structure;
import cz.caver.nma.model.NMACombination;
import java.util.EventObject;

/**
 *
 * @author pierreb
 */
public class NMACombinationEvent extends EventObject {

    private Structure structure;
    /**
     * NMA to which the occured event relates.
     */
    private NMACombination nmaCombination;
    
    private boolean isFromWorkspace = false;

    public NMACombinationEvent(Object source, Structure structure, NMACombination nma, boolean isFromWorkspace) {
        super(source);
        this.structure = structure;
        this.nmaCombination = nma;
        this.isFromWorkspace = isFromWorkspace;
    }

    public Structure getStructure() {
        return this.structure;
    }

    public NMACombination getNMACombination() {
        return nmaCombination;
    }

    public boolean isIsFromWorkspace() {
        return isFromWorkspace;
    }
    
}
