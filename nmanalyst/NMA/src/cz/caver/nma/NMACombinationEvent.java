/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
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

    public NMACombination getNMA() {
        return nmaCombination;
    }
}
