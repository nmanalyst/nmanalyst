package cz.caver.gui.mutagenesis;

import cz.caver.controller.algorithm.mutagenesis.IndependentRotamer;
import cz.caver.controller.algorithm.mutagenesis.Rotamer;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class RotamerItem implements Comparable<RotamerItem> {

    private Rotamer rotamer;
    private float probability;
    private float collisionPenalty;
    private float standardDeviation;
    private int index;

    public RotamerItem(Rotamer rotamer, int index, float probability, float collisionPenalty, float standardDeviation) {
        this.rotamer = rotamer;
        this.index = index;
        this.probability = probability;
        this.collisionPenalty = collisionPenalty;
        this.standardDeviation = standardDeviation;
    }

    public float getProbability() {
        return probability;
    }

    public float getCollisionPenalty() {
        return collisionPenalty;
    }
    
    public int getIndex() {
        return index;
    }

    public float getStandardDeviation() {
        if (rotamer instanceof IndependentRotamer) {
            return ((IndependentRotamer) rotamer).getStandardDeviation();
        } else {
            return standardDeviation;
        }
    }

    public Rotamer getRotamer() {
        return rotamer;
    }

    public float getScore() {
        return probability / (1f + collisionPenalty);
    }
    
    @Override
    public int compareTo(RotamerItem o) {
        return Float.compare(getScore(), o.getScore());
    }
    
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        
        sb.append(rotamer.getRotamerType().name()).append(" ");
        sb.append(String.format("%.2f%%", probability)).append(" ");
        sb.append(String.format("%.2f°", getStandardDeviation())).append(" ");
        sb.append(String.format("%.2fÅ", collisionPenalty));

        return sb.toString();
    }
    
}
