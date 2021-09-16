package cz.visitlab.structure.algorithm;

import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Bond;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;
import lombok.NonNull;

/**
 * The utility class providing means for geometrical computation of bonds between atoms using covalent radii.
 * <p>
 * TODO: employ amino acid topology information first
 *
 * @author <a href="mailto:author25@nmanalyst.invalid">Barbora Kozlíková</a>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class BondComputation {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The lower bound for the test of bond length (not a precise number).
     */
    private static final float TOLERANCE_MIN = 0.4f;
    /**
     * The upper bound for the test of bond length (not a precise number).
     */
    private static final float TOLERANCE_MAX = 0.56f;

//==============================================================================
// Static Methods
//==============================================================================
    /**
     * Computes bonds inside a specified structure using the distance between atoms.
     *
     * @param structure the structure for which the bonds will be computed
     */
    public static void computeBonds(@NonNull Structure structure) {
        for (Chain chain : structure.getChains()) {
            chain.clearBonds();
            // first bonds inside residues are computed, than between the residues
            for (Residue residue : chain.getResidues()) {
                computeBondsInsideResidue(residue);
            }
            computeBondsBetweenProteinResidues(chain);
            computeBondsBetweenNucleicAcidResidues(chain);
            determineBondsArity(chain);
        }
    }

    /**
     * Computes bonds inside a specified residue using the distance between atoms.
     *
     * @param residue the residue for which the bonds will be computed
     */
    public static void computeBondsInsideResidue(Residue residue) {
        Chain chain = residue.getChain();
        Atom firstAtom, secondAtom;
        Vector3f posFirst, posSecond;
        Bond bond;

        for (int i = 0; i < residue.getAtoms().size(); i++) {
            // gets first atom for bond
            firstAtom = residue.getAtoms().get(i);
            for (int j = i + 1; j < residue.getAtoms().size(); j++) {
                // gets second atom for bond
                secondAtom = residue.getAtoms().get(j);
                // if bond between the atoms doesn't already exists, it is added according to the computation result. The bond between two hydrogens is prohibited.
                if (!firstAtom.hasBondTo(secondAtom) && (!firstAtom.isHydrogen() || !secondAtom.isHydrogen())) {
                    // gets position of atoms
                    posFirst = firstAtom.getFirstSnapshotPosition();
                    posSecond = secondAtom.getFirstSnapshotPosition();
                    // computes the length of bond between first and second atom
                    float x = posFirst.x - posSecond.x;
                    float y = posFirst.y - posSecond.y;
                    float z = posFirst.z - posSecond.z;
                    float distSq = x * x + y * y + z * z;
                    float tolerance = Chemistry.getElementCovalentRadius(firstAtom) + Chemistry.getElementCovalentRadius(secondAtom) + TOLERANCE_MAX;
                    if (distSq > (TOLERANCE_MIN * TOLERANCE_MIN) && distSq < (tolerance * tolerance)) {
                        bond = new Bond(firstAtom, secondAtom);
                        chain.addBond(bond);
                    }
                }
            }
        }
    }

    /**
     * Computes bonds between residues in protein chain. We suppose that two non-consecutive residues cannot be
     * connected.
     *
     * @param chain the chain for which the bonds will be computed
     */
    public static void computeBondsBetweenProteinResidues(Chain chain) {
        // residues for computation are prepared (ligands and waters are excluded)
        List<Residue> residues = new ArrayList<>();
        for (Residue residue : chain.getResidues()) {
            if ((!residue.isLigand()) && (!residue.isSolvent())) {
                residues.add(residue);
            }
        }
        Residue resFirst, resSecond;
        Atom firstAtom, secondAtom;
        Bond bond;

        if (residues.size() > 1) {
            for (int i = 0; i < residues.size() - 1; i++) {
                resFirst = residues.get(i);
                resSecond = residues.get(i + 1);
                // finds the "C" atom in the first residue
                firstAtom = resFirst.findAtom("C");
                // finds the "N" atom in the second residue
                secondAtom = resSecond.findAtom("N");
                // if both atoms were found and bond doesn't already exist, it connects them with bond
                if (firstAtom != null && secondAtom != null) {
                    if (!firstAtom.hasBondTo(secondAtom)) {
                        float x = firstAtom.getFirstSnapshotPosition().x - secondAtom.getFirstSnapshotPosition().x;
                        float y = firstAtom.getFirstSnapshotPosition().y - secondAtom.getFirstSnapshotPosition().y;
                        float z = firstAtom.getFirstSnapshotPosition().z - secondAtom.getFirstSnapshotPosition().z;
                        float distSq = x * x + y * y + z * z;
                        float tolerance = Chemistry.getElementCovalentRadius(firstAtom) + Chemistry.getElementCovalentRadius(secondAtom) + TOLERANCE_MAX;
                        if (distSq > (TOLERANCE_MIN * TOLERANCE_MIN) && distSq < (tolerance * tolerance)) {
                            bond = new Bond(firstAtom, secondAtom);
                            chain.addBond(bond);
                        }
                    }
                }
            }
        }
    }

    /**
     * Computes bonds between residues in nucleic acid. We suppose that two non-consecutive residues cannot be
     * connected.
     *
     * @param chain the chain (nucleic acid) for which the bonds will be computed
     */
    private static void computeBondsBetweenNucleicAcidResidues(Chain chain) {
        List<Residue> residues = new ArrayList<>();
        for (Residue residue : chain.getResidues()) {
            if (!residue.isSolvent()) {
                residues.add(residue);
            }
        }
        Residue resFirst, resSecond;
        Atom firstAtom, secondAtom;
        Bond bond;

        if (residues.size() > 1) {
            for (int i = 0; i < residues.size() - 1; i++) {
                resFirst = residues.get(i);
                resSecond = residues.get(i + 1);
                if ((resSecond.getSequenceNumber() == (resFirst.getSequenceNumber() + 1)) || ((resSecond.getSequenceNumber() == (resFirst.getSequenceNumber()) && (resSecond.getInsertionCode() == (resFirst.getInsertionCode() + 1))))) {
                    // finds the "O3'" atom in the first residue
                    firstAtom = resFirst.findAtom("O3'");
                    // finds the "P" atom in the second residue
                    secondAtom = resSecond.findAtom("P");
                    // if both atoms were found and bond doesn't already exist, it connects them with bond
                    if (firstAtom != null && secondAtom != null) {
                        if (!firstAtom.hasBondTo(secondAtom)) {
                            float x = firstAtom.getFirstSnapshotPosition().x - secondAtom.getFirstSnapshotPosition().x;
                            float y = firstAtom.getFirstSnapshotPosition().y - secondAtom.getFirstSnapshotPosition().y;
                            float z = firstAtom.getFirstSnapshotPosition().z - secondAtom.getFirstSnapshotPosition().z;
                            float distSq = x * x + y * y + z * z;
                            float tolerance = Chemistry.getElementCovalentRadius(firstAtom) + Chemistry.getElementCovalentRadius(secondAtom) + TOLERANCE_MAX;
                            if (distSq > (TOLERANCE_MIN * TOLERANCE_MIN) && distSq < (tolerance * tolerance)) {
                                bond = new Bond(firstAtom, secondAtom);
                                chain.addBond(bond);
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Determines arity of bonds in a specified chain.
     *
     * @param chain the chain for which the bond arity will be determined
     */
    private static void determineBondsArity(Chain chain) {
        int residueId;
        //String identifier;
        for (Bond b : chain.getBonds()) {
            if ((b.getFirstAtom().getResidue().isAminoAcid())) {
                //identifier = b.getFirstAtom().getResidue().getIdentifier();
                //residueId = Chemistry.getResidueType(identifier).getId();
                residueId = b.getFirstAtom().getResidue().getTypeId();

                if (Chemistry.getMultipleBonds(residueId) != null) {
                    byte arity = 1;
                    for (String[] s : Chemistry.getMultipleBonds(residueId)) {
                        String a1 = b.getFirstAtom().getName();
                        String a2 = b.getSecondAtom().getName();
                        if ((s[0].equals(a1) && s[1].equals(a2))
                                || (s[0].equals(a2) && s[1].equals(a1))) {
                            arity = Byte.parseByte(s[2]);
                        }
                    }
                    b.setArity(arity);
                } else {
                    b.setArity((byte) 1);
                }
            }
        }
    }

}
