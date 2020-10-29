package cz.caver.controller.algorithm.mutagenesis;

import java.util.List;

/**
 * Class represents one backbone dependent rotamer library record.
 * 
 * @author Stepan Sovik <author09@nmanalyst.invalid>
 */
public class DependentRotamer extends Rotamer {

    /**
     * Torsion backbone angle psi.
     */
    private int psi;
    /**
     * Torsion backbone angle phi. 
     */
    private int phi;
    /**
     * Count (value from BBDEP Dunbrack 2010 library). 
     */
    private int count;
    /**
     * Numerical designation (value from BBDEP Dunbrack 2010 library).
     */
    private List<Integer> numericalDesignation;
    /**
     * Standard deviations of chi angles.
     */
    private List<Float> standardDeviation;    
    
    public DependentRotamer(RotamerType rotamer) {
        super(rotamer);
    }

    public float getPsi() {
        return psi;
    }

    public void setPsi(int psi) {
        this.psi = psi;
    }

    public float getPhi() {
        return phi;
    }

    public void setPhi(int phi) {
        this.phi = phi;
    }

    public int getCount() {
        return count;
    }

    public void setCount(int count) {
        this.count = count;
    }

    public List<Integer> getNumericalDesignation() {
        return numericalDesignation;
    }

    public void setNumericalDesignation(List<Integer> numericalDesignation) {
        this.numericalDesignation = numericalDesignation;
    }

    public List<Float> getStandardDeviation() {
        return standardDeviation;
    }
    
    public float getStandardDeviation(int index) {
        return standardDeviation.get(index);
    }

    public void setStandardDeviation(List<Float> standardDeviation) {
        this.standardDeviation = standardDeviation;
    }
    
    /**
     * @return Std. deviation values as String. Format: value | value ... 
     */
    public String getStandardDeviationFormatted() {
        String output = String.format("%.2f", standardDeviation.get(0));
        for(int i = 1; i < standardDeviation.size(); i++) {
            output += " | " + String.format("%.2f", standardDeviation.get(i));
        }            
        return output;
    }
    
    /**
     * @return Average std. deviation over all chis 
     */
    public float getAvgStandardDeviation() {
        float avg = 0.0f;
        for (Float f : standardDeviation) {
            avg = avg + f;
        }
        return avg / standardDeviation.size();
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 97 * hash + super.hashCode();
        hash = 97 * hash + this.psi;
        hash = 97 * hash + this.phi;
        hash = 97 * hash + this.count;
        hash = 97 * hash + (this.numericalDesignation != null ? this.numericalDesignation.hashCode() : 0);
        hash = 97 * hash + (this.standardDeviation != null ? this.standardDeviation.hashCode() : 0);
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
        final DependentRotamer other = (DependentRotamer) obj;
        if (this.psi != other.psi) {
            return false;
        }
        if (this.phi != other.phi) {
            return false;
        }
        if (this.count != other.count) {
            return false;
        }
        if (this.numericalDesignation != other.numericalDesignation && (this.numericalDesignation == null || !this.numericalDesignation.equals(other.numericalDesignation))) {
            return false;
        }
        if (this.standardDeviation != other.standardDeviation && (this.standardDeviation == null || !this.standardDeviation.equals(other.standardDeviation))) {
            return false;
        }
        return true;
    }

}
