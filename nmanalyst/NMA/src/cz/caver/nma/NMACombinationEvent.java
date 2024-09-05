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

    public NMACombinationEvent(Object source, Structure structure, NMACombination nma) {
        super(source);
        this.structure = structure;
        this.nmaCombination = nma;
    }

    public Structure getStructure() {
        return this.structure;
    }

    public NMACombination getNMACombination() {
        return nmaCombination;
    }
}
