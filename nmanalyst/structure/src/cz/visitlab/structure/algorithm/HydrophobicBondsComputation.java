package cz.visitlab.structure.algorithm;

import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Bond;
import com.caversoft.structure.primary.Residue;
import java.util.AbstractMap;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.vecmath.Vector3f;

/**
 * Algorithm for detection of hydrogen bonds.
 *
 * @author <a href="mailto:author03@nmanalyst.invalid">Katarína Furmanová</a>
 * @author <a href="author01@nmanalyst.invalid">Jan Byška</a>
 */
public class HydrophobicBondsComputation {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The distance threshold for hydrogen bonds to appear.
     */
    private static final float INTERACTION_DISTANCE = 4.0f;

//==============================================================================
// Methods
//==============================================================================
    /**
     * Computes hydrophobic bonds between the two collections of residues (in both directions)
     *
     * @param residues1      the first residue (from which we compute the hydrogen bonds)
     * @param atomPositions1 the atom positions to use for the first collection of residues
     * @param residues2      the second residue (towards which we compute the hydrogen bonds)
     * @param atomPositions2 the atom positions to use for the second collection of residues
     *
     * @return the computed bonds
     */
    public static Set<Bond> getHydrophobicBonds(Collection<Residue> residues1, List<Vector3f> atomPositions1, Collection<Residue> residues2, List<Vector3f> atomPositions2) {
        Set<Atom> feasibleCarbons1 = getFeasibleCarbons(residues1);
        Set<Atom> feasibleCarbons2 = getFeasibleCarbons(residues2);

        Map<AbstractMap.Entry<Residue, Residue>, Bond> shortestBonds = new HashMap<>();
        Map<AbstractMap.Entry<Residue, Residue>, Float> shortestDistances = new HashMap<>();

        for (Atom c1 : feasibleCarbons1) {
            for (Atom c2 : feasibleCarbons2) {
                float distance = VecmathUtils.distance(atomPositions1.get(c1.getId()), atomPositions2.get(c2.getId()));
                if (distance < INTERACTION_DISTANCE) {
                    AbstractMap.SimpleEntry<Residue, Residue> entry = new AbstractMap.SimpleEntry<>(c1.getResidue(), c2.getResidue());
                    if (!shortestDistances.containsKey(entry) || shortestDistances.get(entry) > distance) {
                        shortestDistances.put(entry, distance);
                        shortestBonds.put(entry, new Bond(c1, c2));
                    }
                }
            }
        }

        return new HashSet<>(shortestBonds.values());
    }

//==============================================================================
// Private Methods
//==============================================================================
    /**
     * Identifies carbons that can form hydrophobic bonds.
     *
     * @param residues the collection of residues from which the carbons will be extracted
     *
     * @return the set of identified feasible carbon atoms
     */
    private static Set<Atom> getFeasibleCarbons(Collection<Residue> residues) {
        Set<Atom> feasibleCarbons = new HashSet<>();
        for (Residue r : residues) {
            if (!r.isAminoAcid() || r.getType().getHydrophobicity() > 0) {
                for (Atom a : r.getAtoms()) {
                    if (a.getType().getAtomicNumber() == 6) {
                        boolean possibleBond = true;
                        for (Bond b : a.getBonds()) {
                            Atom other = b.getFirstAtom() == a ? b.getSecondAtom() : b.getFirstAtom();
                            if (other.getType().getAtomicNumber() != 6 && other.getType().getAtomicNumber() != 1) {
                                possibleBond = false;
                                break;
                            }
                        }
                        if (possibleBond) {
                            feasibleCarbons.add(a);
                        }

                    }
                }
            }
        }
        return feasibleCarbons;
    }

}
