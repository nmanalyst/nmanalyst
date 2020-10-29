package cz.caver.controller.algorithm.mutagenesis;

import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.algorithm.collisions.Collision;
import cz.caver.controller.algorithm.collisions.CollisionController;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * Singleton class for controlling mutations and rotamer libraries.
 * <<singleton>>
 *
 * @author Stepan Sovik <author09@nmanalyst.invalid>
 */
@ServiceProvider(service = MutationController.class)
public class MutationController {

    /**
     * Loaded rotamer libraries.
     */
    private Map<RotamerLibraryType, RotamerLibrary> rotamerLibraries;
    /**
     * Currently used rotamer library type.
     */
    private RotamerLibraryType currentLibraryType;
    /**
     * Collision controller.
     */
    private CollisionController collisionController;
    /**
     * Loader of rotamer libraries.
     */
    private RotamerLibraryLoader rotamerLibraryLoader;
    /**
     * Mutated structures and their mutations.
     */
    private Map<Structure, List<Mutation>> mutations;

    public MutationController() {
        rotamerLibraries = new EnumMap<>(RotamerLibraryType.class);
        collisionController = Lookup.getDefault().lookup(CollisionController.class);
        rotamerLibraryLoader = new RotamerLibraryLoader();
        mutations = new HashMap<>();
    }

    public List<Mutation> getStructureMutations(Structure structure) {
        return mutations.get(structure);
    }

    public boolean containsStructureMutation(Structure structure) {
        return mutations.containsKey(structure);
    }

    public void insertMutation(Structure structure, Mutation mutation) {
        if (mutations.get(structure) == null) {
            mutations.put(structure, new ArrayList<Mutation>());
        }
        mutations.get(structure).add(mutation);
    }

    public void removeMutation(Structure structure, Mutation mutation) {
        mutations.get(structure).remove(mutation);
    }

    public Mutation getMutation(Structure structure, Residue residue) {

        Mutation m = null;

        try {
            m = new Mutation(structure, residue, rotamerLibraries.get(currentLibraryType));
        } catch (IllegalArgumentException ex) {
            Dialogs.showErrorMessageDialog(String.format("Residue %s cannot be mutated!", residue.toString()));
        }

        return m;
    }

    public RotamerLibrary getCurrentlyUsedLibrary() {
        return rotamerLibraries.get(currentLibraryType);
    }

    public RotamerLibraryType getCurrentlyUsedLibraryType() {
        return currentLibraryType;
    }

    public void setCurrentlyUsedLibraryType(RotamerLibraryType currentLibraryType) {
        this.currentLibraryType = currentLibraryType;
    }

    public boolean isRotamerLibraryTypeLoaded(RotamerLibraryType type) {
        return rotamerLibraries.containsKey(type);
    }

    public boolean isRotamerLibraryLoaded() {
        return rotamerLibraries.size() > 0;
    }

    public void loadRPBSBackboneIndependentLibrary() {
        rotamerLibraries.put(RotamerLibraryType.BACKBONE_INDEPENDENT,
                rotamerLibraryLoader.loadRPBSBackboneIndependentRotamerLibrary());
        
        currentLibraryType = RotamerLibraryType.BACKBONE_INDEPENDENT;
    }

    public void loadDunbrackBackboneDependentLibrary() {
        rotamerLibraries.put(RotamerLibraryType.BACKBONE_DEPENDENT,
                rotamerLibraryLoader.loadDunbrackBackboneDependentRotamerLibrary());
        
        currentLibraryType = RotamerLibraryType.BACKBONE_DEPENDENT;
    }

    /**
     * Gets collision penalty score of sidechain of mutated residue in given
     * mutation.
     *
     * @param mutation Given mutation
     * @return Penalty score of given mutation
     */
    public float getCollisionPenaltyScore(Mutation mutation) {
        return collisionController.getSideChainPenaltyScore(mutation.getMutatedResidue());
    }

    /**
     * Gets sidechain collisions of given mutation. Collisions of peptide bond
     * atoms and alpha carbon are invariant, so its omitted.
     *
     * @param mutation Given mutation
     * @return List of lists of serial numbers of colliding atoms, atoms at same
     * indices are colliding
     */
    public List<List<Integer>> getMutationCollisions(Mutation mutation) {
        List<Integer> list1 = new ArrayList<>();
        List<Integer> list2 = new ArrayList<>();
        List<List<Integer>> res = new ArrayList<>();

        for (Collision c : collisionController.getCollisions(mutation.getMutatedResidue())) {
            if (c.isSideChainCollision()) {
                list1.add(c.getArrayAtoms()[0].getSerialNumber());
                list2.add(c.getArrayAtoms()[1].getSerialNumber());
            }
        }

        res.add(list1);
        res.add(list2);
        return res;
    }

    /**
     * Chooses rotamer position of given mutation with lowest collision penalty
     * score. If more than one has similar penalty, the more probable is chosen.
     *
     * @param mutation Given mutation
     * @return Index of best fitting rotamer of given mutation
     */
    public int getSpatiallyBestRotamer(Mutation mutation) {
        int bestFitIndex = -1;
        float minimum = Float.MAX_VALUE;
        float probability = Float.MAX_VALUE;

        for (int i = 0; i < mutation.getRotamersCount(); i++) {
            mutation.setRotamerIndex(i);
            mutation.mutateResidue();
            float penalty = getCollisionPenaltyScore(mutation);

            if (penalty < minimum) {
                minimum = penalty;
                probability = mutation.getProbability();
                bestFitIndex = i;
            } else if (penalty == minimum) {
                if (mutation.getProbability() > probability) {
                    minimum = penalty;
                    probability = mutation.getProbability();
                    bestFitIndex = i;
                }
            }
        }

        return bestFitIndex;
    }
}
