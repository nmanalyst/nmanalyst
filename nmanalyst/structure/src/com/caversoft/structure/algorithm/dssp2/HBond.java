package com.caversoft.structure.algorithm.dssp2;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
class HBond {

    MResidue residue;
    double energy;

    HBond() {
        
    }
    
    HBond(HBond bond) {
        residue = bond.residue;
        energy = bond.energy;
    }
    
}
