package com.caversoft.sites;

/**
 * Holds information about structure's site residue.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class ResidueRecord {

    private final String chainIdentifier;
    private final int sequenceNumber;

    public ResidueRecord(String chainIdentifier, int sequenceNumber) {
        this.chainIdentifier = chainIdentifier;
        this.sequenceNumber = sequenceNumber;
    }

    public String getChainIdentifier() {
        return chainIdentifier;
    }

    public int getSequenceNumber() {
        return sequenceNumber;
    }

    @Override
    public String toString() {
        return chainIdentifier + " " + sequenceNumber;
    }

    @Override
    public int hashCode() {
        int hash = 5;
        hash = 83 * hash + (this.chainIdentifier != null ? this.chainIdentifier.hashCode() : 0);
        hash = 83 * hash + this.sequenceNumber;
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
        final ResidueRecord other = (ResidueRecord) obj;
        if ((this.chainIdentifier == null) ? (other.chainIdentifier != null) : !this.chainIdentifier.equals(other.chainIdentifier)) {
            return false;
        }
        return this.sequenceNumber == other.sequenceNumber;
    }
}
