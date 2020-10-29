package cz.caver.controller.algorithm.collisions;

import com.caversoft.structure.primary.Atom;

/**
 * This class represents KD-tree node. It stores depth of node in tree, atom as
 * data also as splitting value for node's children.
 * 
 * @author Stepan Sovik <author09@nmanalyst.invalid>
 */
public class KDTreeNode {

    /**
     * KD-tree dimension.
     */
    private int dimension = 3;
    /**
     * Depth in tree structure of this node.
     */
    private int depth = 0;
    /** 
     * Object splitting values to left and right child - atom position.
     */
    private Atom id = null;
    /** 
     * Symptom of node's liveliness (deletion); falsed node is considered as deleted.
     */
    private boolean liveliness = false;
    /** 
     * Parent node.
     */
    private KDTreeNode parentNode = null;
    /** 
     * Child node with smaller values.
     */
    private KDTreeNode leftChild = null;
    /** 
     * Child node with bigger values.
     */
    private KDTreeNode rightChild = null;

    
    public KDTreeNode(int dimension, int depth, Atom id) {
        this.id = id;
        this.dimension = dimension;
        this.depth = depth;
    }

    public int getDimension() {
        return dimension;
    }

    public void setDimension(int dimension) {
        this.dimension = dimension;
    }

    public boolean isAlive() {
        return liveliness;
    }
    
    public void setLiveliness(boolean liveliness) {
        this.liveliness = liveliness;
    }
    
    public int getDepth() {
        return depth;
    }

    public void setDepth(int depth) {
        this.depth = depth;
    }

    public Atom getId() {
        return id;
    }

    public void setId(Atom id) {
        this.id = id;
    }

    public KDTreeNode getParentNode() {
        return parentNode;
    }

    public void setParentNode(KDTreeNode parentNode) {
        this.parentNode = parentNode;
    }

    public KDTreeNode getLeftChild() {
        return leftChild;
    }

    public void setLeftChild(KDTreeNode leftChild) {
        this.leftChild = leftChild;
    }

    public KDTreeNode getRightChild() {
        return rightChild;
    }

    public void setRightChild(KDTreeNode rightChild) {
        this.rightChild = rightChild;
    }
    
    public boolean isLeaf() {
        return leftChild == null && rightChild == null;
    }

    @Override
    public int hashCode() {
        int hash = 5;
        hash = 79 * hash + this.dimension;
        hash = 79 * hash + this.depth;
        hash = 79 * hash + (this.id != null ? this.id.hashCode() : 0);
        hash = 79 * hash + (this.parentNode != null ? this.parentNode.hashCode() : 0);
        hash = 79 * hash + (this.leftChild != null ? this.leftChild.hashCode() : 0);
        hash = 79 * hash + (this.rightChild != null ? this.rightChild.hashCode() : 0);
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
        final KDTreeNode other = (KDTreeNode) obj;
        if (!other.id.equals(this.id)) {
            return false;
        }
        return true;
    }

    
}
