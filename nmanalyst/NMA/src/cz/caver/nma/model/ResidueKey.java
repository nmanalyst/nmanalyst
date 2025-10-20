/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.model;

import com.caversoft.structure.primary.Residue;
import java.util.Objects;

/**
 *
 * @author pierrebedoucha
 */
public class ResidueKey {

    private final int sequenceNumber;
    private final char insertionCode;
    private final String chainIdentifier;

    public ResidueKey(Residue residue) {
        this.sequenceNumber = residue.getSequenceNumber();
        this.insertionCode = residue.getInsertionCode();
        this.chainIdentifier = residue.getChain().getIdentifier();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        ResidueKey that = (ResidueKey) o;
        return sequenceNumber == that.sequenceNumber
                && insertionCode == that.insertionCode
                && Objects.equals(chainIdentifier, that.chainIdentifier);
    }

    @Override
    public int hashCode() {
        return Objects.hash(sequenceNumber, insertionCode, chainIdentifier);
    }

    public int getSequenceNumber() {
        return sequenceNumber;
    }

    public char getInsertionCode() {
        return insertionCode;
    }

    public String getChainIdentifier() {
        return chainIdentifier;
    }

}
