package cz.visitlab.structure.algorithm;

import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Bond;
import com.caversoft.structure.primary.Residue;
import java.util.*;
import javax.vecmath.Vector3f;
import lombok.NonNull;

/**
 * Algorithm for detection of hydrogen bonds.
 *
 * @author <a href="author26@nmanalyst.invalid">Matej Ružôň</a>
 * @author <a href="author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="author01@nmanalyst.invalid">Jan Byška</a>
 */
public class HydrogenBondsComputation {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The distance threshold for hydrogen bonds to appear.
     */
    private static final float CONSTANT = 3.2f;

//==============================================================================
// Methods
//==============================================================================
    /**
     * Computes hydrogen bonds for a specified structure. Note that the bonds are computed based on the first snapshot
     * and that the structure is directly modified.
     *
     * @param structure the structure for which the bonds should be computed
     */
    public static void computeHydrogenBonds(@NonNull Structure structure) {
        Vector3f v;
        Vector3f v1;
        Vector3f v2;
        for (Atom atom : structure.getAtoms()) {
            if (atom.getElement() == 1) {
                v = atom.getFirstSnapshotPosition();
                for (Iterator<Bond> it1 = atom.getBonds().iterator(); it1.hasNext();) {
                    Bond b = it1.next();
                    Atom a1 = b.getOtherAtom(atom);
                    v1 = a1.getFirstSnapshotPosition();
                    for (Iterator<Atom> it2 = nearAtoms(structure, v1.x, v1.y, v1.z).iterator(); it2.hasNext();) {
                        Atom a2 = it2.next();
                        v2 = a2.getFirstSnapshotPosition();
                        if (checkFreeElectronPairs(a2) && checkBondAngle(v, v1, v2)) {
                            Bond hBond = new Bond(atom, a2);
                            structure.addHydrogenBond(hBond);
                        }
                    }
                }
            }
        }
    }

    /**
     * Computes hydrogen bonds between the two collections of residues (in both directions). Note that the structures
     * corresponding to the residues are NOT modified.
     *
     * @param residues1   the first collection of residues
     * @param keyframe1   the keyframe to use for the first collection of residues
     * @param residues2   the second collection of residues
     * @param keyframe2   the keyframe to use for the second collection of residues
     * @param checkAngles the flag determining if the angles between the atoms should be considered when computing the
     *                    bonds
     *
     * @return the computed bonds
     */
    public static Set<Bond> getHydrogenBondsBidirectional(Collection<Residue> residues1, int keyframe1, Collection<Residue> residues2, int keyframe2, boolean checkAngles) {
        Set<Bond> hydrogenBonds = new HashSet<>();
        hydrogenBonds.addAll(computeHydrogenBonds(residues1, keyframe1, residues2, keyframe2, checkAngles));
        hydrogenBonds.addAll(computeHydrogenBonds(residues2, keyframe2, residues1, keyframe1, checkAngles));
        return hydrogenBonds;
    }

    /**
     * Computes hydrogen bonds from the residues in the first collection towards the residues in the second collection.
     * Note that the structures corresponding to the residues are NOT modified.
     *
     * @param residues1   the first collection of residues (from which we compute the hydrogen bonds)
     * @param keyframe1   the keyframe to use for the first collection of residues
     * @param residues2   the second collection of residues (towards which we compute the hydrogen bonds)
     * @param keyframe2   the keyframe to use for the second collection of residues
     * @param checkAngles the flag determining if the angles between the atoms should be considered when computing the
     *                    bonds
     *
     * @return the computed bonds
     */
    public static Set<Bond> computeHydrogenBonds(Collection<Residue> residues1, int keyframe1, Collection<Residue> residues2, int keyframe2, boolean checkAngles) {
        Vector3f v;
        Vector3f v1;
        Vector3f v2;

        Set<Bond> hydrogenBonds = new HashSet<>();
        for (Residue r1 : residues1) {
            for (Atom hydrogen : r1.getAtoms()) {
                if (hydrogen.getElement() == 1) {
                    v = hydrogen.getPosition(keyframe1);
                    for (Bond b : hydrogen.getBonds()) {
                        Atom donor = b.getOtherAtom(hydrogen);
                        if (isDonor(donor)) {
                            v1 = donor.getPosition(keyframe1);
                            for (Residue r2 : residues2) {
                                for (Atom acceptor : nearAtoms(r2, keyframe2, v1.x, v1.y, v1.z)) {
                                    if (isAcceptor(acceptor)) {
                                        v2 = acceptor.getPosition(keyframe2);
                                        if ((!checkAngles || checkBondAngle(v, v1, v2))) {
                                            Bond hBond = new Bond(hydrogen, acceptor);
                                            hydrogenBonds.add(hBond);
                                            //r1.getStructure().addHydrogenBond(hBond);
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        return hydrogenBonds;
    }

//==============================================================================
// Private Methods
//==============================================================================
    /**
     * Checks if a specified atom is hydrogen donor.
     *
     * @param atom the atom to check
     *
     * @return {@code true} if the atom is hydrogen donor, {@code false} otherwise
     */
    private static boolean isDonor(@NonNull Atom atom) {
        if (atom.getResidue().getType() != null) {
            for (String donor : atom.getResidue().getType().getDonors()) {
                if (atom.getName().toLowerCase().equals(donor.toLowerCase())) {
                    return true;
                }
            }
        } else {
            return true;
        }
        return false;
    }

    /**
     * Checks if a specified atom is hydrogen acceptor.
     *
     * @param atom the atom to check
     *
     * @return {@code true} if the atom is hydrogen acceptor, {@code false} otherwise
     */
    private static boolean isAcceptor(@NonNull Atom atom) {
        if (atom.getResidue().getType() != null) {
            for (String acceptor : atom.getResidue().getType().getAcceptors()) {
                if (atom.getName().toLowerCase().equals(acceptor.toLowerCase())) {
                    return true;
                }
            }
        } else {
            return checkFreeElectronPairs(atom);
        }
        return false;
    }

    /**
     * Checks if the angles between a hydrogen and the two additional atoms is withing a threshold that allows the
     * hydrogen bonds to form.
     *
     * @param hydrogen the position of the hydrogen
     * @param a1       the position of the
     * @param a2
     *
     * @return
     */
    private static boolean checkBondAngle(@NonNull Vector3f hydrogen, @NonNull Vector3f a1, @NonNull Vector3f a2) {
        Vector3f a1H = new Vector3f(a1);
        a1H.sub(hydrogen);
        a1H.normalize();

        Vector3f a2H = new Vector3f(a2);
        a2H.sub(hydrogen);
        a2H.normalize();

        double ang = Math.toDegrees(a1H.angle(a2H));
        if (ang >= 0) {
            if ((180 >= ang) && (110 <= ang)) {
                return true;
            } else {
                return false;
            }
        } else {
            if ((-110 >= ang) && (-180 <= ang)) {
                return true;
            } else {
                return false;
            }
        }
    }

    /**
     * Checks if an atom has free elector pair and can thus form hydrogen bond.
     *
     * @param atom the atom to check
     *
     * @return {@code true} if the atom has free electron pair; {@code false} otherwise
     */
    private static boolean checkFreeElectronPairs(@NonNull Atom atom) {
        int valenceElectrons = Chemistry.getAtomType(atom.getElement()).getValenceElectrons();
        int i = 0;
        for (Bond bond : atom.getBonds()) {
            i += 1 * (bond.getArity());
        }
        return (valenceElectrons - i) >= 2;
    }

    /**
     * Extracts all atoms of a structure that are withing the threshold distance from specified location where a
     * hydrogen bond can form. The method considers only the Nitrogen, Oxygen and Fluorine atoms.
     *
     * @param structure the structure to analyze
     * @param x1        the X-coordinate of the reference position
     * @param y1        the Y-coordinate of the reference position
     * @param z1        the Z-coordinate of the reference position
     *
     * @return the list of atoms that are withing the threshold distance
     */
    private static List<Atom> nearAtoms(@NonNull Structure structure, float x1, float y1, float z1) {
        List<Atom> nearAtoms = new LinkedList<>();
        float x2;
        float y2;
        float z2;
        for (Atom atom : structure.getAtoms()) {
            int an = atom.getElement();
            if ((an == 7) || (an == 8) || (an == 9)) {
                x2 = atom.getFirstSnapshotPosition().x;
                y2 = atom.getFirstSnapshotPosition().y;
                z2 = atom.getFirstSnapshotPosition().z;
                if ((Math.sqrt(((x2 - x1) * (x2 - x1)) + ((y2 - y1) * (y2 - y1)) + ((z2 - z1) * (z2 - z1)))) <= CONSTANT) {
                    nearAtoms.add(atom);
                }
            }
        }
        return nearAtoms;
    }

    /**
     * Extracts all atoms of a residue that are withing the threshold distance from specified location where a hydrogen
     * bond can form. The method considers only the Nitrogen, Oxygen and Fluorine atoms.
     *
     * @param residue  the residue to analyze
     * @param keyframe the keyframe in which the distance will be evaluated
     * @param x1       the X-coordinate of the reference position
     * @param y1       the Y-coordinate of the reference position
     * @param z1       the Z-coordinate of the reference position
     *
     * @return the list of atoms that are withing the threshold distance
     */
    private static List<Atom> nearAtoms(@NonNull Residue residue, int keyframe, float x1, float y1, float z1) {
        List<Atom> nearAtoms = new LinkedList<>();
        float x2;
        float y2;
        float z2;
        for (Atom atom : residue.getAtoms()) {
            int an = atom.getElement();
            if ((an == 7) || (an == 8) || (an == 9)) {
                x2 = atom.getPosition(keyframe).x;
                y2 = atom.getPosition(keyframe).y;
                z2 = atom.getPosition(keyframe).z;
                if ((Math.sqrt(((x2 - x1) * (x2 - x1)) + ((y2 - y1) * (y2 - y1)) + ((z2 - z1) * (z2 - z1)))) <= CONSTANT) {
                    nearAtoms.add(atom);
                }
            }
        }
        return nearAtoms;
    }
}
