package com.caversoft.structure.algorithm.dssp2;

import java.util.Objects;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
class MResidueID implements Comparable<MResidueID> {

    String chain;
    int seqNumber;
    String insertionCode;

    @Override
    public int compareTo(MResidueID o) {
        int result = chain.compareTo(o.chain);
        if (result == 0) {
            result = Integer.compare(seqNumber, o.seqNumber);
        }
        if (result == 0) {
            result = insertionCode.compareTo(o.insertionCode);
        }
        return result;			 
    }

    @Override
    public int hashCode() {
        int hash = 5;
        hash = 97 * hash + Objects.hashCode(this.chain);
        hash = 97 * hash + this.seqNumber;
        hash = 97 * hash + Objects.hashCode(this.insertionCode);
        return hash;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        final MResidueID other = (MResidueID) obj;
        if (!Objects.equals(this.chain, other.chain)) {
            return false;
        }
        if (this.seqNumber != other.seqNumber) {
            return false;
        }
        if (!Objects.equals(this.insertionCode, other.insertionCode)) {
            return false;
        }
        return true;
    }
    
}
