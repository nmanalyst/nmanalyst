package cz.caver.controller.algorithm.mutagenesis;

import java.util.List;

/**
 * Class represents one rotamer library record.
 * 
 * @author Stepan Sovik <author09@nmanalyst.invalid>
 */
public class Rotamer {
    
    /**
     * Type of rotamer ('~' residue type).
     */
    private RotamerType rotamerType;
    /**
     * Torsion angles defining side chain.
     */
    private List<Float> chis;
    /**
     * Occurrence probability of this rotamer.
     */
    private float probability;

    
    public Rotamer(RotamerType rotamer) {
        this.rotamerType = rotamer;
    }

    public List<Float> getChis() {
        return chis;
    }

    public void setChis(List<Float> chis) {
        this.chis = chis;
    }

    public Float getProbability() {
        return probability;
    }

    public void setProbability(Float probability) {
        this.probability = probability;
    }

    public RotamerType getRotamerType() {
        return rotamerType;
    }
    
    public Float getChi(int index) {
        if (index >= 0 && index < chis.size()) {
            return chis.get(index);
        } else {
            return Float.MIN_VALUE;
        }                
    }

    @Override
    public int hashCode() {
        int hash = 5;
        hash = 73 * hash + (this.rotamerType != null ? this.rotamerType.hashCode() : 0);
        hash = 73 * hash + (this.chis != null ? this.chis.hashCode() : 0);
        hash = 73 * hash + Float.floatToIntBits(this.probability);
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
        final Rotamer other = (Rotamer) obj;
        if (this.rotamerType != other.rotamerType) {
            return false;
        }
        if (this.chis != other.chis && (this.chis == null || !this.chis.equals(other.chis))) {
            return false;
        }
        if (Float.floatToIntBits(this.probability) != Float.floatToIntBits(other.probability)) {
            return false;
        }
        return true;
    }
}
