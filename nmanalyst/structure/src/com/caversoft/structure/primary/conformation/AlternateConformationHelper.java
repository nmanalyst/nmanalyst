package com.caversoft.structure.primary.conformation;

/**
 * Helper object used during selecting the best conformation. Should by
 * synchronized with Caver3.chemistry.pdb.AverageOccupancy file.
 *
 * @author Antonin Pavelka <author27@nmanalyst.invalid>
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class AlternateConformationHelper implements Comparable<AlternateConformationHelper> {

    private double value_;
    private char location_;

    public AlternateConformationHelper(char location, double d) {
        value_ = d;
        location_ = location;
    }

    @Override
    public int compareTo(AlternateConformationHelper ao) {
        if (this.value_ < ao.value_) {
            return -1;
        }
        if (ao.value_ < this.value_) {
            return 1;
        } else {
            return new Character(this.location_).compareTo(ao.location_);
        }
    }

    public double getValue() {
        return value_;
    }

    public char getLocation() {
        return location_;
    }
}
