package cz.caver.controller.algorithm.collisions;

import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.Structure;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.vecmath.Vector3f;

/**
 * KDTree is class supporting KD tree operations like build, insert, delete, find or
 * getting nearest neighbors. Tree is adapted to store atoms. Splitting dimension is
 * chosen like a node depth in tree modulo sum of dimensions, it means 3. Building tree is
 * based on splitting atoms by their position. Searching atom in tree is based on checking
 * intersection of searched atom with respect to its VDW radii, because two atoms can
 * collide although they're not in the same branch.
 *
 * @author Stepan Sovik <author09@nmanalyst.invalid>
 * @author Michal Vinkler
 */
public class KDTree {
    /**
     * Fixed default dimension number.
     */
    private static final int DIMENSION = 3;
    /**
     * XYZ axis represented by integer.
     */
    protected static final int X_AXIS = 0;
    protected static final int Y_AXIS = 1;
    protected static final int Z_AXIS = 2;
    /**
     * Root node of this KD-tree.
     */
    private KDTreeNode root = null;
    /**
     * Maximal VDW radius in structure forming this tree.
     */
    private float maxVDWRadius = 0.0f;
    /**
     * Frame which is represented by this tree.
     */
    private int frame;

    public KDTree(List<Atom> atoms, int frame) {
        this.frame = frame;
        updateMaxVDWRadius(atoms.get(0).getStructure());
        root = buildTree(atoms, 0);
    }

    /**
     * This method updates maximal VDW radius occurring in structure stored in this tree.
     * First, it sets maximum to zero and then checks present atom elements in structure
     * and chooses the maximum value.
     *
     * @param structure Current state of the structure
     */
    private void updateMaxVDWRadius(Structure structure) {
        maxVDWRadius = 0.0f;
        Atom atom = new Atom();
        for (Integer i : structure.getPresentAtomElements().keySet()) {
            atom.setElement(Byte.parseByte(i.toString()));
            maxVDWRadius = Math.max(maxVDWRadius, Chemistry.getElementVDWRadius(atom));
        }
    }

    /**
     * Root getter.
     *
     * @return Root node of this tree
     */
    public KDTreeNode getRoot() {
        return root;
    }

    /**
     * This method builds new tree from given list of atoms. Depth of root is set to given
     * value; so tree does not necessarily start with splitting atoms in X axis.
     *
     * @param atoms List of atoms to store in tree
     * @param depth Axis of splitting atoms at level 0 (depth%3 gives axis; 0 is X ...).
     * @return Root of built tree
     */
    private KDTreeNode buildTree(List<Atom> atoms, int depth) {
        if (atoms == null || atoms.isEmpty()) {
            return null;
        }

        int axis = depth % DIMENSION;

        if (axis == X_AXIS) {
            Collections.sort(atoms, new XComparator(frame));
        } else if (axis == Y_AXIS) {
            Collections.sort(atoms, new YComparator(frame));
        } else {
            Collections.sort(atoms, new ZComparator(frame));
        }

        int median = (atoms.size() / 2);

        KDTreeNode node = new KDTreeNode(DIMENSION, depth, atoms.get(median));
        node.setLiveliness(true);

        if (atoms.size() == 1) {
            return node;
        } else {
            if (median > 0) {
                List<Atom> left = atoms.subList(0, median);
                node.setLeftChild(buildTree(left, depth + 1));
                node.getLeftChild().setParentNode(node);
            }
            if (median < atoms.size() - 1) {
                List<Atom> right = atoms.subList(median + 1, atoms.size());
                node.setRightChild(buildTree(right, depth + 1));
                node.getRightChild().setParentNode(node);
            }
        }

        return node;
    }

    /**
     * This method counts nodes with given liveliness symptom in tree.
     *
     * @param node Root node of scanned tree.
     * @param liveliness Deleted symptom. True is live node, false is considered to be
     * deleted.
     * @return Number of satisfying atoms
     */
    private int getNodesCount(KDTreeNode node, boolean liveliness) {
        if (node.isLeaf() && (node.isAlive() == liveliness)) {
            return 1;
        } else {
            int l = 0, r = 0;
            if (node.getLeftChild() != null) {
                l = getNodesCount(node.getLeftChild(), liveliness);
            }
            if (node.getRightChild() != null) {
                r = getNodesCount(node.getRightChild(), liveliness);
            }
            if (node.isAlive() == liveliness) {
                return 1 + l + r;
            } else {
                return l + r;
            }
        }
    }

    /**
     * This methods search potentially colliding atoms for given atom. Atom in tree is
     * suposed to be "near atom" if its has intersection with given atom in axis given by
     * depth of node which stores that atom and if the atom is not in the same residue as
     * the given atom.
     *
     * @param node Root of tree it searches in
     * @param atom Atom whose neighbours it searches
     * @return Set of near atoms (it means not all colliding)
     */
    public Set<Atom> getNearAtoms(KDTreeNode node, Atom atom) {
        Set<Atom> nearAtoms = new HashSet<>();

        if (node.isAlive()) {
            if (check1DIntersection(atom, node)) {

                //add only if the atom is not in the same residue
                if (atom.getResidue() != node.getId().getResidue()) {
                    nearAtoms.add(node.getId());
                }
            }
        }
        if (!node.isLeaf()) {
            if (node.getLeftChild() != null) {
                if (intersectsLeftChild(atom, node)) {
                    nearAtoms.addAll(getNearAtoms(node.getLeftChild(), atom));
                }
            }
            if (node.getRightChild() != null) {
                if (intersectsRightChild(atom, node)) {
                    nearAtoms.addAll(getNearAtoms(node.getRightChild(), atom));
                }
            }
        }

        return nearAtoms;
    }

    /**
     * This method provides same functionality like second getNearAtoms, but without need
     * to specify root node. It searches all tree.
     *
     * @param atom Atom whose neighbours it searches
     * @return Set of near atoms (it means not all colliding)
     */
    public Set<Atom> getNearAtoms(Atom atom) {
        return getNearAtoms(root, atom);
    }

    /**
     * This method controls whether the given atom intersects left child of given node. It
     * is used during searching the tree.
     *
     * @param atom Given atom
     * @param node Given node of tree
     * @return True when atoms intersects space of left child, false otherwise
     */
    private boolean intersectsLeftChild(Atom atom, KDTreeNode node) {
        int dimension = node.getDepth() % DIMENSION;
        if (dimension == X_AXIS) {
            return atom.getPosition(frame).x - Chemistry.getElementVDWRadius(atom) < node.getId().getPosition(frame).x + maxVDWRadius;
        } else if (dimension == Y_AXIS) {
            return atom.getPosition(frame).y - Chemistry.getElementVDWRadius(atom) < node.getId().getPosition(frame).y + maxVDWRadius;
        } else {
            return atom.getPosition(frame).z - Chemistry.getElementVDWRadius(atom) < node.getId().getPosition(frame).z + maxVDWRadius;
        }
    }

    /**
     * This method controls whether the given atom intersects right child of given node.
     * It is used during searching the tree.
     *
     * @param atom Given atom
     * @param node Given node of tree
     * @return True when atoms intersects space of right child, false otherwise
     */
    private boolean intersectsRightChild(Atom atom, KDTreeNode node) {
        int dimension = node.getDepth() % DIMENSION;
        if (dimension == X_AXIS) {
            return atom.getPosition(frame).x + Chemistry.getElementVDWRadius(atom) > node.getId().getPosition(frame).x - maxVDWRadius;
        } else if (dimension == Y_AXIS) {
            return atom.getPosition(frame).y + Chemistry.getElementVDWRadius(atom) > node.getId().getPosition(frame).y - maxVDWRadius;
        } else {
            return atom.getPosition(frame).z + Chemistry.getElementVDWRadius(atom) > node.getId().getPosition(frame).z - maxVDWRadius;
        }
    }

    /**
     * This method checks whether the given atom intersects atom stored in given node.
     * Intersection is controled in axis given by node's depth.
     *
     * @param atom Given atom
     * @param node Given node of tree
     * @return True when atoms intersects node, false otherwise
     */
    private boolean check1DIntersection(Atom atom, KDTreeNode node) {
        return check1DIntersection(atom, node, 0f);
//        int dimension = node.getDepth() % DIMENSION;
//        float aa, bb;
//
//        if (dimension == X_AXIS) {
//            aa = atom.getPosition(frame).x;
//            bb = node.getId().getPosition(frame).x;
//        } else if (dimension == Y_AXIS) {
//            aa = atom.getPosition(frame).y;
//            bb = node.getId().getPosition(frame).y;
//        } else {
//            aa = atom.getPosition(frame).z;
//            bb = node.getId().getPosition(frame).z;
//        }
//
//        return (Math.abs(aa - bb) - Chemistry.getElementVDWRadius(atom) - Chemistry.getElementVDWRadius(node.getId())) < 0;
    }
    
    private boolean check1DIntersection(Atom atom, KDTreeNode node, float distance) {
        int dimension = node.getDepth() % DIMENSION;
        float aa, bb;

        if (dimension == X_AXIS) {
            aa = atom.getPosition(frame).x;
            bb = node.getId().getPosition(frame).x;
        } else if (dimension == Y_AXIS) {
            aa = atom.getPosition(frame).y;
            bb = node.getId().getPosition(frame).y;
        } else {
            aa = atom.getPosition(frame).z;
            bb = node.getId().getPosition(frame).z;
        }

        return (Math.abs(aa - bb) - atom.getType().getVDWRadius() - node.getId().getType().getVDWRadius()) < distance;
    }

    /**
     * This method searchs node storing given atom. If such node is found,
     * then node is returned, else null.
     *
     * @param node Root of tree to search
     * @param atom Given atom
     * @return Node with given atom if tree contains it, null otherwise
     */
    public KDTreeNode searchNode(KDTreeNode node, Atom atom) {
        if (node.getId().equals(atom)) {
            return node;
        }
        KDTreeNode n = null;
//        if (!node.isLeaf()) {
//            if (node.getLeftChild() != null) {
//                n = searchAtom(node.getLeftChild(), atom);
//            }
//            if (node.getRightChild() != null) {
//                n = searchAtom(node.getRightChild(), atom);
//            }
//        }
        int dimension = node.getDepth() % DIMENSION;  
        float nodePosition, atomPosition;
        
        if (dimension == X_AXIS) {
            nodePosition = atom.getPosition(frame).x;
            atomPosition = node.getId().getPosition(frame).x;
        } else if (dimension == Y_AXIS) {
            nodePosition = atom.getPosition(frame).y;
            atomPosition = node.getId().getPosition(frame).y;
        } else {
            nodePosition = atom.getPosition(frame).z;
            atomPosition = node.getId().getPosition(frame).z;
        }
        
        if (!node.isLeaf()) {
            if (atomPosition < nodePosition && node.getLeftChild() != null) {
                n = searchNode(node.getLeftChild(), atom);
            }
            if (atomPosition > nodePosition && node.getRightChild() != null) {
                n = searchNode(node.getRightChild(), atom);
            }
        }
        
        return n;
    }

//    public KDTreeNode searchNode(KDTreeNode node, Vector3f position) {
//        
//    }
    
//    public void deleteNode(Vector3f position) {
//        
//    }

    /**
     * This method deletes node storing given atom. In fact it sets node's
     * liveliness symptom to false. Node and atom is from this moment ignored 
     * for searching. Tree should be balanced after this (hard task) or rebuild.
     *
     * @param atom Given atom to delete
     */
    public void deleteNode(Atom atom) {
        KDTreeNode finded = searchNode(root, atom);
        if (finded != null) {
            finded.setLiveliness(false);
        }
    }

    /**
     * This method inserts new given atom to this tree defined by it's root node.
     * Inserting atoms causes unbalanced tree. After adding new maxVDWradius is computed.
     * After this operation, tree should be inspect to possibly strong unbalance and
     * rebuild for more efficiency.
     *
     * @param node Given root of tree
     * @param atom Given atom to insert to tree
     */
    public void insertNode(KDTreeNode node, Atom atom) {
        if (searchNode(node, atom) != null) {
            return;
        }

        int dimension = node.getDepth() % DIMENSION;
        float atomValue, splitValue;

        if (dimension == X_AXIS) {
            atomValue = atom.getPosition(frame).x;
            splitValue = node.getId().getPosition(frame).x;
        } else if (dimension == Y_AXIS) {
            atomValue = atom.getPosition(frame).y;
            splitValue = node.getId().getPosition(frame).y;
        } else {
            atomValue = atom.getPosition(frame).z;
            splitValue = node.getId().getPosition(frame).z;
        }

        if (atomValue < splitValue) {
            if (node.getLeftChild() == null) {
                KDTreeNode n = new KDTreeNode(DIMENSION, node.getDepth() + 1, atom);
                n.setLiveliness(true);
                n.setParentNode(node);
                node.setLeftChild(n);
            } else {
                insertNode(node.getLeftChild(), atom);
            }
        } else {
            if (node.getRightChild() == null) {
                KDTreeNode n = new KDTreeNode(DIMENSION, node.getDepth() + 1, atom);
                n.setLiveliness(true);
                n.setParentNode(node);
                node.setRightChild(n);
            } else {
                insertNode(node.getRightChild(), atom);
            }
        }

        updateMaxVDWRadius(atom.getStructure());
    }

    /**
     * This method provides some pseudo decision system for deciding wether the tree
     * should be rebuild by now. Its based on ratio of dead and live atoms in tree. If
     * dead atoms represent more than 10% of all atoms in tree, then tree is considered to
     * be strongly unbalanced and should be rebuild.
     *
     * @return True when dead atoms in this tree form +10% of all atoms, false otherwise
     */
    public boolean isNecessaryToRebuild() {
        float deadNodes = getNodesCount(root, false);
        float liveNodes = getNodesCount(root, true);
        return (deadNodes / liveNodes) > 0.1f;
    }

    /**
     * This method gathers all live atoms from this tree and rebuild this tree. After
     * invoking this method no dead atoms are in tree.
     */
    public void rebuild() {
        if (isNecessaryToRebuild()) {
            root = buildTree(getLiveAtoms(root), 0);
        }
    }

    /**
     * This methods finds and gathers all live atoms in this tree.
     *
     * @param node Root node of given tree
     * @return List of all live atoms in this tree
     */
    public List<Atom> getLiveAtoms(KDTreeNode node) {
        List<Atom> atoms = new ArrayList<>();

        if (node.isAlive()) {
            atoms.add(node.getId());
        }
        if (node.getLeftChild() != null) {
            atoms.addAll(getLiveAtoms(node.getLeftChild()));
        }
        if (node.getRightChild() != null) {
            atoms.addAll(getLiveAtoms(node.getRightChild()));
        }

        return atoms;
    }    
}