package com.caversoft.structure.primary;

import lombok.NonNull;

/**
 * The representation of a bond between two atoms.
 * <p>
 * TODO: make immutable
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author25@nmanalyst.invalid">Barbora Kozlíková</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class Bond {

//==============================================================================
// Variables
//==============================================================================    
    /**
     * The first atom in the bond.
     */
    private Atom firstAtom;
    /**
     * The second atom in the bond.
     */
    private Atom secondAtom;
    /**
     * The arity of the bond.
     * <p>
     * TODO change type to int
     */
    private byte arity;
    /**
     * The flag determining whether the bond was predefined (e.g. was found in the PDB file on the "CONECT" lines) -
     * {@code true}, or additionally computed - {@code false}.
     */
    private boolean predefined;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new empty {@link Bond}.
     */
    public Bond() {
        predefined = false;
        arity = 1;
    }

    /**
     * Constructs a new {@link Bond} between two atoms.
     *
     * @param firstAtom  the first atom in the bond
     * @param secondAtom the second atom in the bond
     */
    public Bond(@NonNull Atom firstAtom, @NonNull Atom secondAtom) {
        this.firstAtom = firstAtom;
        this.secondAtom = secondAtom;
        this.predefined = false;
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns the opposite atom to the given atom.
     *
     * @param atom the atom which counterpart is requested
     *
     * @return the opposite atom
     */
    public Atom getOtherAtom(@NonNull Atom atom) {
        if (atom.equals(firstAtom)) {
            return secondAtom;
        }
        return firstAtom;
    }

    /**
     * Checks if the bond contains a specified atom.
     *
     * @param atom the atom to check
     *
     * @return {@code true} if the bond contains the atom; {@code false} otherwise
     */
    public boolean contains(@NonNull Atom atom) {
        return atom.equals(firstAtom) || atom.equals(secondAtom);
    }

//==============================================================================
// NOT CLEARED
//==============================================================================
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
     * Verifies, if a bond between given two atoms exists.
     *
     * @param fst first atom
     * @param snd second atom
     *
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
     * Indicates whether some other object is Bond and equals to this one. Bond is equal to another if - first atom of
     * first bond equals first atom of second bond and second atom of first bond equals second atom of second bond -
     * first atom of first bond equals second atom of second bond and second atom of first bond equals first atom of
     * second bond
     *
     * @param obj the reference object with which to compare
     *
     * @return true if this bond atoms equals to bond given as parameter, false otherwise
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
