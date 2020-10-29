package cz.caver.controller.algorithm.collisions;

import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * Class CollisionController provides functionality to create, store and use
 * collision structures for searching collisions.
 *
 * @author Stepan Sovik <author09@nmanalyst.invalid>
 */
@ServiceProvider(service = CollisionController.class)
public class CollisionController implements StructureListener, StructureModificationListener {

    /**
     * Collision structures mapped by their structures.
     */
    private Map<Structure, CollisionStructure> collisionStructures = new HashMap<>();
    /**
     * Hydrogen symptoms of collision structures mapped by their structures.
     */
    private Map<Structure, Boolean> hydrogenSyndroms = new HashMap<>();

    public CollisionController() {
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        sc.addStructureListener(this);
        sc.addStructureModificationListener(this);
    }

    /**
     * This method checks if collision structure for given structure is already
     * created.
     *
     * @param structure Given structure
     * @return True in case of present collision structure, false otherwise
     */
    public boolean containsCollisionStructure(Structure structure) {
        if (collisionStructures.containsKey(structure)) {
            return hydrogenSyndroms.get(structure) == structure.isHydrogenPresent();
        }
        return false;
    }

    /**
     * This method creates collision structure for given structure and sets
     * hydrogen symptom.
     *
     * @param structure Given structure
     * 
     * @return collision structure
     */
    public CollisionStructure insertCollisionStructure(Structure structure) {
        if (collisionStructures.containsKey(structure)) {
            collisionStructures.remove(structure);
            hydrogenSyndroms.remove(structure);
        }
        
        CollisionStructure cs = new CollisionStructure(structure);
        collisionStructures.put(structure, cs);
        hydrogenSyndroms.put(structure, structure.isHydrogenPresent());
        
        return cs;
    }

    /**
     * This method computes collision penalty score for given residue. Its
     * counts it as a sum of size of intersection of all unique intra-residual
     * collisions for given residue. It counts this score in given frame of
     * structure.
     *
     * @param residue Given residue
     * @param frame GIven frame number
     * @return Penalty score of this residue
     */
    public float getSideChainPenaltyScore(Residue residue, int frame) {
        CollisionStructure cs = getCollisionStructure(residue.getStructure());

        float penalty = 0f;
        for (Collision c : cs.getCollisions(residue, frame)) {
            if (c.isSideChainCollision()) {
                penalty += c.getPenaltyScore();
            }
        }

        return penalty;
    }

    /**
     * This method computes collision penalty score for given residue. Its
     * counts it as a sum of size of intersection of all unique intra-residual
     * collisions for given residue. It counts this score in current frame of
     * structure.
     *
     * @param residue Given residue
     * @return Penalty score of this residue
     */
    public float getSideChainPenaltyScore(Residue residue) {
        return getSideChainPenaltyScore(residue, (int) residue.getStructure().getCurrentFrame());
    }

    /**
     * This method gathers collisions of all atoms in given residue. It gathers
     * it for given frame number.
     *
     * @param residue Given residue
     * @param frame Given frame number
     * @return Set of all collisions of atoms from given residue
     */
    public Set<Collision> getCollisions(Residue residue, int frame) {
        CollisionStructure cs = getCollisionStructure(residue.getStructure());
        return cs.getCollisions(residue, frame);
    }

    /**
     * This method gathers collisions of all atoms in given residue. It gathers
     * it for current frame of structure.
     *
     * @param residue Given residue
     * @return Set of all collisions of atoms from given residue
     */
    public Set<Collision> getCollisions(Residue residue) {
        return getCollisions(residue, (int) residue.getStructure().getCurrentFrame());
    }

    /**
     * This method gets collisions of given atom. It gets it for atom in given
     * frame.
     *
     * @param atom Given atom
     * @param frame Given frame number
     * @return Set of atom collisions
     */
    public Set<Collision> getCollisions(Atom atom, int frame) {
        if (!containsCollisionStructure(atom.getStructure())) {
            insertCollisionStructure(atom.getStructure());
        }
        return collisionStructures.get(atom.getStructure()).getCollisions(atom, frame);
    }

    /**
     * This method gets collisions of given atom. It gets it for atom in current
     * frame of atom's structure.
     *
     * @param atom Given atom
     * @return Set of atom collisions
     */
    public Set<Collision> getCollisions(Atom atom) {
        return getCollisions(atom, (int) atom.getStructure().getCurrentFrame());
    }

    /**
     * This method releases reference to structures and hydrogen symptoms. It
     * replaces them with empty collections.
     */
    public void disposeAllStructures() {
        collisionStructures = new HashMap<>();
        hydrogenSyndroms = new HashMap<>();
    }

    /**
     * Returns CollisionStructure for current Structure if exists or builds and
     * inserts it.
     *
     * @param structure
     * 
     * @return collision structure
     */
    public CollisionStructure getCollisionStructure(Structure structure) {
        CollisionStructure cs = collisionStructures.get(structure);
        if (!containsCollisionStructure(structure)) {
            cs = insertCollisionStructure(structure);
        }
        return cs;
    }
    
    private void removeCollisionStructure(Structure structure) {
        collisionStructures.remove(structure);
        hydrogenSyndroms.remove(structure);
    }

    @Override
    public void structureAdded(StructureEvent e) {
        // nothing
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        removeCollisionStructure(e.getStructure());
    }

    @Override
    public void structureChanged(StructureEvent e) {
        removeCollisionStructure(e.getStructure());
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {
        removeCollisionStructure(structure);
    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {
        removeCollisionStructure(structure);
    }
    
}
