package com.caversoft.structure.algorithm;

import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Bond;

/**
 * Algorithm for partial charge computation.
 *
 * @author Matej Ruzon <author26@nmanalyst.invalid>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public class PartialChargeComputation {

    /**
     * Computes partial charges for given structure. Bonds need to be detected
     * before partial charge computation.
     *
     * @param structure structure
     */
    public static void computePartialCharges(Structure structure) {
        for (Atom atom : structure.getAllAtoms()) {
            atom.setPartialCharge(computePartialCharge(atom));
        }
    }

    /**
     * Computes partial charge for given atom. Bonds need to be detected before
     * partial charge computation.
     *
     * @param atom atom
     * @return partial charge for given atom
     */
    public static Float computePartialCharge(Atom atom) {
        float s = 0;
        float ae = Chemistry.getAtomType(atom.getElement()).getElectronegativity();
        float v = Chemistry.getAtomType(atom.getElement()).getValenceElectrons();
        float l = v;
        try {
            for (Bond b : atom.getBonds()) {
                Atom otherAtom = b.getOtherAtom(atom);
                s = s + ((ae / (ae + Chemistry.getAtomType(otherAtom.getElement()).getElectronegativity())) * (b.getArity() * 2));
                l = (l - b.getArity());
            }
            return v - (l + s);
        } catch (NullPointerException e) {
            return (float) 0;
        }
    }
    
}
