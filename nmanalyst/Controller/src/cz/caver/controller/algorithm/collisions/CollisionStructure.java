package cz.caver.controller.algorithm.collisions;

import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Bond;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.vecmath.Point3f;
import org.openide.util.Exceptions;

/**
 * This class encapsulates several KD trees for searching clashes in structure. Each KD
 * tree represents spatial distribution of atoms in structure in frame corresponding with
 * index of tree in this structure. Frame number is represented as integer (in structure
 * as float - solution?). For static structure only one KDTree is created.
 *
 * @author Stepan Sovik <author09@nmanalyst.invalid>
 * @author Michal Vinkler
 */
public class CollisionStructure {

    /**
     * KDTrees of atoms spatial distribution in different frames.
     */
    private List<KDTree> frameForrest;
    private Structure structure = null;

    /**
     * Constructor. For every frame KDTree is built.
     *
     * @param structure Given structure
     */
    public CollisionStructure(Structure structure) {
        frameForrest = new ArrayList<>();

        for (int i = 0; i < structure.getSnapshotCount(); i++) {
            frameForrest.add(new KDTree(new ArrayList<>(structure.getAtoms()), i));
        }

        this.structure = structure;
    }

    /**
     * This method invokes rebuild method on -every- tree in this structure. All trees are
     * rebuilt if at least one of them needs to rebuild (see rebuild method in KDTree) -
     * if force parameter is set to false. If force is set to true, then all trees are
     * rebuilt regardless of need.
     *
     * @param force True invokes force rebuild. If false structure is rebuilt if needed.
     */
    public void rebuildStructure(boolean force) {
        if (force || needsToRebuild()) {
            for (KDTree tree : frameForrest) {
                tree.rebuild();
            }
        }
    }

    /**
     * This method decides if rebuild is needed.
     *
     * @return True if rebuild is needed, false otherwise
     */
    public boolean needsToRebuild() {
        for (KDTree tree : frameForrest) {
            if (tree.isNecessaryToRebuild()) {
                return true;
            }
        }
        return false;
    }
    
    /**
     * Deletes atom from this structure.
     * @param atom Given atom
     */
    public void deleteAtom(Atom atom) {
        for (KDTree tree : frameForrest) {
            tree.deleteNode(atom);
        }
    }
    
    /**
     * Deletes atoms from this structure.
     * @param atoms 
     */
    public void deleteAtoms(List<Atom> atoms) {
        for (Atom atom : atoms) {
            deleteAtom(atom);
        }
    }
    
    /**
     * Inserts atom to this structure.
     * @param atom Given atom
     */
    public void insertAtom(Atom atom) {
        for (KDTree tree : frameForrest) {
            tree.insertNode(tree.getRoot(), atom);
        }
    }
    
    /**
     * Inserts atoms to this structure.
     * @param atoms 
     */
    public void insertAtoms(List<Atom> atoms) {
        for (Atom atom : atoms) {
            insertAtom(atom);
        }
    }    

    /**
     * This method gets near atoms of given atom and tests it for clashes. If no clashes
     * are found or incorrect frame number is given, then empty set of collisions is
     * returned.
     *
     * @param atom Given atom
     * @param frame Given frame number of structure
     * @return Set of collisions of given atom
     */
    public Set<Collision> getCollisions(Atom atom, int frame) {
        Set<Collision> collisions = new HashSet<>();

        if (frame > frameForrest.size() - 1) {
            return collisions;
        }

        Set<Atom> nearAtoms = frameForrest.get(frame).getNearAtoms(atom);

        // -- Collision.isPeptideCollision
        // kolizi atomu ve vazbe ze sousednich rezidui, bych povazoval za kolizi obecne
        // jenom kolize atomu ve vazbe uvnitr rezidua bych zatim ignoroval, protoze
        // ty jsou napevno dany
        
        //TODO: nyni jsou ignorovany kolize s prvnim atomem z puvodni struktury + vsech atomu co jsou k nemu pripojeny vazbou
        Set<Atom> toBeRemovedAtoms = new HashSet<>();

        //ostraneni prvniho atomu z puvodni struktury + vsech atomu co jsou k nemu pripojeny vazbou
        for (Atom nearAtom : nearAtoms) {
            Set<Bond> bonds = nearAtom.getBonds();

            for (Bond bond : bonds) {

                if ((bond.getFirstAtom().getResidue() == atom.getResidue() && bond.getSecondAtom().getResidue() != atom.getResidue())
                        || (bond.getFirstAtom().getResidue() != atom.getResidue() && bond.getSecondAtom().getResidue() == atom.getResidue())) {

                    //ostraneni prvniho atomu z puvodni struktury 
                    toBeRemovedAtoms.add(nearAtom);

                    //projiti ostatnich pripojenych atomu 
                    for (Bond tmpBond : bonds) {
                        toBeRemovedAtoms.add(tmpBond.getFirstAtom());
                        toBeRemovedAtoms.add(tmpBond.getSecondAtom());
                    }


                    break;
                }
            }

        }
        if (!toBeRemovedAtoms.isEmpty()) {
            nearAtoms.removeAll(toBeRemovedAtoms);
        }

        //PO SEM

        try {
            for (Atom a : nearAtoms) {
                float distance = new Point3f(a.getPosition()).distance(new Point3f(atom.getPosition()));
                if ((Chemistry.getElementVDWRadius(a) + Chemistry.getElementVDWRadius(atom) - distance) >= 0.0f) {
                    Collision c = new Collision(atom, a);
                    collisions.add(c);
                }
            }
        } catch (Exception ex) {
            Exceptions.printStackTrace(ex);
        }

        return collisions;
    }

    /**
     * This method gets near atoms of each atom in given residue and tests it for clashes.
     *
     * @param residue Given residue
     * @param frame Given frame number of structure
     * @return Set of collisions of given residue
     */
    public Set<Collision> getCollisions(Residue residue, int frame) {
        Set<Collision> collisions = new HashSet<>();

        for (Atom atom : residue.getAtoms()) {
            collisions.addAll(getCollisions(atom, frame));
        }

        return collisions;
    }
}