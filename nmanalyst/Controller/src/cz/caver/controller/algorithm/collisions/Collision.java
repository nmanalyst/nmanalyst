package cz.caver.controller.algorithm.collisions;

import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.vecmath.Point3f;

/**
 * Class representing collision of two atoms.
 *
 * @author Stepan Sovik <author09@nmanalyst.invalid>
 */
public class Collision {

    /**
     * Colliding atoms.
     */
    private Atom atom;
    private Atom collidingAtom;

    public Collision(Atom a, Atom b) {
        this.atom = a;
        this.collidingAtom = b;
    }

    public Atom getAtom() {
        return atom;
    }

    public Atom getCollidingAtom() {
        return collidingAtom;
    }

    /**
     * @return Array with two colliding atoms.
     */
    public Atom[] getArrayAtoms() {
        return new Atom[]{atom, collidingAtom};
    }

    /**
     * @return List of two colliding atoms.průnik
     */
    public List<Atom> getListAtoms() {
        List<Atom> atoms = new ArrayList<>();
        atoms.add(atom);
        atoms.add(collidingAtom);
        return atoms;
    }

    /**
     * @return True if one of atoms is hydrogen, false otherwise. 
     */
    public boolean isHydrogenCollision() {
        return atom.getElement() == 1 || collidingAtom.getElement() == 1;
    }

    /**
     * @return True if atom is CA or its hydrogen. 
     */
    public boolean isAlphaCollision() {
        return atom.getName().contains("A");
    }
    
    /**
     * @return True if atom is part of peptide bond.
     */
    public boolean isPeptideCollision() {
        if (atom.getName().equals("CA")) {
            return false;
        } 
        if (atom.getName().equals("C") || atom.getName().equals("N") || atom.getName().equals("O")) {
            return true;
        } 
        if (atom.hasBondTo(atom.getResidue().findAtom("C"))
                || atom.hasBondTo(atom.getResidue().findAtom("N"))) {
            return true;
        }
        return false;
    }
    
    /**
     * @return True if both atoms are in same residue, false otherwise.
     */
    public boolean isIntraResidual() {
        // TODO: toto neni zrejme zcela legal
        return atom.getResidue().getSequenceNumber() == collidingAtom.getResidue().getSequenceNumber();
    }

    public boolean isSideChainCollision() {
        return !isIntraResidual() && !isAlphaCollision()&& !isPeptideCollision();
    }
    
    /**
     * @return True if one of atoms is C, N, O or S, false otherwise.
     */
    public boolean isHeavyCollision() {
        // C, N, O, S for now
        Byte[] heavyElements = {6,7,8,16};
        if ((Arrays.asList(heavyElements).contains(new Byte(atom.getElement())))
                || Arrays.asList(heavyElements).contains(new Byte(collidingAtom.getElement()))) {
            return true;
        }
        return false;
    }
    
    /**
     * Computes penalty score as depth of colliding speheres intersection (Å).
     *
     * @return Penalty score of collision
     */
    public float getPenaltyScore() {
        float distance = new Point3f(atom.getPosition()).distance(new Point3f(collidingAtom.getPosition()));
        return Chemistry.getElementVDWRadius(atom) + Chemistry.getElementVDWRadius(collidingAtom) - distance;
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 89 * hash + (this.atom != null ? this.atom.hashCode() : 0);
        hash = 89 * hash + (this.collidingAtom != null ? this.collidingAtom.hashCode() : 0);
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
        final Collision other = (Collision) obj;
//        if (!((this.atom.equals(other.atom) && this.collidingAtom.equals(other.collidingAtom))
//                || (this.atom.equals(other.collidingAtom) && this.collidingAtom.equals(other.atom)))) {
//            return false;
//        }
        if (!(this.atom.getSerialNumber()==other.atom.getSerialNumber()
                && this.collidingAtom.getSerialNumber()==other.collidingAtom.getSerialNumber()
                || this.atom.getSerialNumber()==other.collidingAtom.getSerialNumber()
                && this.collidingAtom.getSerialNumber()==other.atom.getSerialNumber())) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        String aS = atom.getSerialNumber() + "[" + atom.getName()
                + "-" + atom.getResidue().getIdentifier() + "-" + atom.getResidue().getId() + "]";
        String bS = collidingAtom.getSerialNumber() + "[" + collidingAtom.getName()
                + "-" + collidingAtom.getResidue().getIdentifier() + "-" + collidingAtom.getResidue().getId() + "]";
        return aS + "^" + bS + "@" + String.format("%.3f", getPenaltyScore());
    }
}
