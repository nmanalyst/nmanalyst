/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

import com.caversoft.structure.Structure;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import java.util.EventObject;

/**
 * Representation of an event related to nmas.
 */
public class NMAEvent extends EventObject {

    /**
     * Structure, to which the occured event relates.
     */
    private Structure structure;
    /**
     * NMAResult, to which the occured event relates.
     */
    private NMAResult result;
    /**
     * NMA to which the occured event relates.
     */
    private NMA nma;

    public NMAEvent(Object source, Structure structure, NMAResult result, NMA nma) {
        super(source);
        this.structure = structure;
        this.result = result;
        this.nma = nma;
    }

    public Structure getStructure() {
        return this.structure;
    }

    public NMAResult getNMAResult() {
        return result;
    }

    public NMA getNMA() {
        return nma;
    }

}
