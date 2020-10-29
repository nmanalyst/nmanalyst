/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.asymmetric.mesh;

/**
 *
 * @author Adam Jurčík <author06@nmanalyst.invalid>
 */
public class ClippableFace {
    
    public ClippableEdge e0;
    public ClippableEdge e1;
    public ClippableEdge e2;
    public ClippableEdge e3;
    private int edges;
    private boolean visible;
    // Original values
    private ClippableEdge oe0;
    private ClippableEdge oe1;
    private ClippableEdge oe2;

    public ClippableFace(ClippableEdge e0, ClippableEdge e1, ClippableEdge e2) {
        this.e0 = this.oe0 = e0;
        this.e1 = this.oe1 = e1;
        this.e2 = this.oe2 = e2;
        edges = 3;
        visible = true;
    }
    
    public int getEdgeCount() {
        return edges;
    }
    
    public void restore() {
        e0 = oe0;
        e1 = oe1;
        e2 = oe2;
        e3 = null;
        edges = 3;
        visible = true;
    }
    
    public boolean isVisible() {
        return visible && edges > 0;
    }
    
    public void countOccuranceInVertices() {
        if (e0 != null) {
            e0.resetOccuranceInVertices();
        }
        if (e1 != null) {
            e1.resetOccuranceInVertices();
        }
        if (e2 != null) {
            e2.resetOccuranceInVertices();
        }
        if (e0 != null) {
            e0.incrementOccuranceInVertices();
        }
        if (e1 != null) {
            e1.incrementOccuranceInVertices();
        }
        if (e2 != null) {
            e2.incrementOccuranceInVertices();
        }
    }
    
    public void remove(ClippableEdge edge) {
        if (edge == e0) {
            e0 = null;
            edges--;
        } else if (edge == e1) {
            e1 = null;
            edges--;
        } else if (edge == e2) {
            e2 = null;
            edges--;
        }
    }

    public ClippableEdge addEdge(ClippableVertex tv0, ClippableVertex tv1) {
        ClippableEdge edge = new ClippableEdge(tv0, tv1);
        if (e0 == null) {
            e0 = edge;
        } else if (e1 == null) {
            e1 = edge;
        } else if (e2 == null) {
            e2 = edge;
        } else {
            e3 = edge;
        }
        edges++;
        return edge;
    }
    
}
