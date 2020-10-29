package com.caversoft.structure.algorithm.dssp2;

import java.util.ArrayList;
import java.util.List;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
class MChain {

    String mChainID;
    List<MResidue> mResidues = new ArrayList<>();

    MChain(MChain chain) {
        mChainID = chain.mChainID;
        MResidue previous = null;

        for (MResidue residue : chain.mResidues) {
            MResidue newResidue = new MResidue(residue);
            newResidue.SetPrev(previous);
            mResidues.add(newResidue);
            previous = newResidue;
        }
    }
    
    MChain(String chainID) {
        mChainID = chainID;
    }
    
    String GetChainID() {
        return mChainID;
    }
    
    List<MResidue> GetResidues() {
        return mResidues;
    }

    boolean Empty() {
        return mResidues.isEmpty();
    }
    
    void SetChainID(String inChainID) {
        mChainID = inChainID;
        for (MResidue residue : mResidues) {
            residue.SetChainID(inChainID);
        }
    }
    
    MResidue GetResidueBySeqNumber(/*uint16*/int inSeqNumber, String inInsertionCode) {
        for (MResidue r : mResidues) {
            if (r.GetSeqNumber() == inSeqNumber && r.GetInsertionCode().equals(inInsertionCode)) {
                return r;
            }
        }
        throw new IllegalArgumentException("Residue " + inSeqNumber + "" + inInsertionCode + "not found");
    }
    
}
