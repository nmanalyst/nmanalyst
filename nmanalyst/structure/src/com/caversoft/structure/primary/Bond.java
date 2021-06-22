package com.caversoft.structure.primary;

/**
 * Representation of a bond between two atoms.
 * <p>
 * TODO make immutable
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author25@nmanalyst.invalid">Barbora Kozlíková</a>
 */
public class Bond {

    /**
     * First atom in the bond.
     */
    private Atom firstAtom;
    /**
     * Second atom in the bond.
     */
    private Atom secondAtom;
    /**
     * Arity of the bond.
     * <p>
     * TODO change type to int
     */
    private byte arity;
    /**
     * Determines wheter the bond was predefined (e.g. was found in the PDB file
     * on the "CONECT" lines) - true, or additionally detected - false.
     */
    private boolean predefined;

    /**
     * Creates an empty bond.
     */
    public Bond() {
        predefined = false;
        arity = 1;
    }
    
    /**
     * Creates a bond between given two atoms.
     *
     * @param firstAtom first atom in the bond
     * @param secondAtom second atom in the bond
     */
    public Bond(Atom firstAtom, Atom secondAtom) {
        this.firstAtom = firstAtom;
        this.secondAtom = secondAtom;
        this.predefined = false;
    }

    public Atom getFirstAtom() {
        return firstAtom;
    }

    public void setFirstAtom(Atom firstAtom) {
        this.firstAtom = firstAtom;
    }

    public Atom getSecondAtom() {
        return secondAtom;
    }

    public void setSecondAtom(Atom secondAtom) {
        this.secondAtom = secondAtom;
    }

    public byte getArity() {
        return arity;
    }

    public void setArity(byte arity) {
        this.arity = arity;
    }

    public boolean isPredefined() {
        return predefined;
    }

    public void setPredefined(boolean predefined) {
        this.predefined = predefined;
    }

    /**
     * Returns oposite atom to the given atom.
     *
     * @param atom
     * @return
     */
    public Atom getOtherAtom(Atom atom) {
        if (atom.equals(firstAtom)) {
            return secondAtom;
        }
        return firstAtom;
    }

    /**
     * Verifies, if a bond between given two atoms exists.
     *
     * @param fst first atom
     * @param snd second atom
     * @return true if a bond exists, false otherwise
     */
    public boolean bondExists(Atom fst, Atom snd) {
        return (this.getFirstAtom().equals(fst) && this.getSecondAtom().equals(snd))
                || (this.getFirstAtom().equals(snd) && this.getSecondAtom().equals(snd));
    }

    @Override
    public String toString() {
        return this.firstAtom.toString() + " -- " + this.secondAtom.toString();
    }

    /**
     * Indicates whether some other object is Bond and equals to this one. Bond
     * is equal to another if - first atom of first bond equals first atom of
     * second bond and second atom of first bond equals second atom of second
     * bond - first atom of first bond equals second atom of second bond and
     * second atom of first bond equals first atom of second bond
     *
     * @param obj the reference object with which to compare
     * @return true if this bond atoms equals to bond given as parameter, false
     * otherwise
     */
    @Override
    public boolean equals(Object obj) {
        if (obj == this) {
            return true;
        }
        if (!(obj instanceof Bond)) {
            return false;
        }
        Bond bond = (Bond) obj;
        return (this.getFirstAtom().equals(bond.getFirstAtom())
                && this.getSecondAtom().equals(bond.getSecondAtom()))
                || (this.getFirstAtom().equals(bond.getSecondAtom())
                && this.getSecondAtom().equals(bond.getFirstAtom()));
    }

    @Override
    public int hashCode() {
        int hash = 5;
        hash = 59 * hash + (this.getFirstAtom() != null ? this.getFirstAtom().hashCode() : 0);
        hash = 59 * hash + (this.getSecondAtom() != null ? this.getSecondAtom().hashCode() : 0);
        return hash;
    }
    
    
//    /**
//     * Returns the length of the bond.
//     * @return bond length
//     */
//    public double getBondLength() {
//        Vector3f firstPos = firstAtom.getPosition(0);
//        Vector3f secondPos = secondAtom.getPosition(0);
//        double squareDistance = (secondPos.x - firstPos.x) * (secondPos.x - firstPos.x)
//                + (secondPos.y - firstPos.y) * (secondPos.y - firstPos.y)
//                + (secondPos.z - firstPos.z) * (secondPos.z - firstPos.z);
//        return Math.sqrt(squareDistance);
//    }
}
