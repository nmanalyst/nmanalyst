package cz.caver.controller.algorithm.mutagenesis;

/**
 * Class represents one backbone independent rotamer library record.
 * 
 * @author Stepan Sovik <author09@nmanalyst.invalid>
 */
public class IndependentRotamer extends Rotamer {

    /**
     * Standard deviation of chi angle.
     */
    private float standardDeviation;
    /**
     * Effect (value from DDIND RPBS 2003 library).
     */
    private float effect;
    
    public IndependentRotamer(RotamerType rotamer) {
        super(rotamer);
    }

    public float getStandardDeviation() {
        return standardDeviation;
    }

    public void setStandardDeviation(float standardDeviation) {
        this.standardDeviation = standardDeviation;
    }

    public float getEffect() {
        return effect;
    }

    public void setEffect(float effect) {
        this.effect = effect;
    }

    /**
     * @return Std. deviation value as String 
     */
    public String getStandardDeviationFormatted() {
        return String.format("%.2f", this.getStandardDeviation());
    }
    
    @Override
    public int hashCode() {
        int hash = 3;
        hash = 31 * hash + super.hashCode();
        hash = 31 * hash + Float.floatToIntBits(this.standardDeviation);
        hash = 31 * hash + Float.floatToIntBits(this.effect);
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
        final IndependentRotamer other = (IndependentRotamer) obj;
        if (Float.floatToIntBits(this.standardDeviation) != Float.floatToIntBits(other.standardDeviation)) {
            return false;
        }
        if (Float.floatToIntBits(this.effect) != Float.floatToIntBits(other.effect)) {
            return false;
        }
        return true;
    }
    
}
