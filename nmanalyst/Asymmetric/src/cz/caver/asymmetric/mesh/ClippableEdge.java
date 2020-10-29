/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.asymmetric.mesh;

/**
 *
 * @author Adam Jurčík <author06@nmanalyst.invalid>
 */
public class ClippableEdge {

    public ClippableVertex v0;
    public ClippableVertex v1;
    private boolean visible;
    // Original values
    private ClippableFace f0;
    private ClippableFace f1;
    private ClippableVertex ov0;
    private ClippableVertex ov1;

    public ClippableEdge(ClippableVertex v0, ClippableVertex v1) {
        this.v0 = this.ov0 = v0;
        this.v1 = this.ov1 = v1;
        visible = true;
    }

    public ClippableFace getF0() {
        return f0;
    }

    public ClippableFace getF1() {
        return f1;
    }

    public boolean isVisible() {
        return visible;
    }

    void setVisible(boolean visible) {
        this.visible = visible;
    }

    public void add(ClippableFace face) {
        if (f0 == null) {
            f0 = face;
        } else if (f1 == null) {
            f1 = face;
        }
    }

    public ClippableVertex getTerminalVertex() {
        if (v0.occurs == 1) {
            return v0;
        } else if (v1.occurs == 1) {
            return v1;
        } else {
            return null;
        }
    }

    public void restore() {
        v0 = ov0;
        v1 = ov1;
        visible = true;
    }

    public void resetOccuranceInVertices() {
        v0.occurs = 0;
        v1.occurs = 0;
    }

    public void incrementOccuranceInVertices() {
        v0.occurs++;
        v1.occurs++;
    }
}
