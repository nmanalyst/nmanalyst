package com.caversoft.tunnel.model;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import javax.vecmath.Vector4f;

/**
 *
 * @author petr
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@WorkspaceType(uuid = "55765d7e-7580-452a-beeb-d7c74841ed6e", fieldOrder = { "vertices", "gp" })
public class Gate {

    @XStreamAlias("vertices")
    private int[] vertices = null;
    
    @XStreamAlias("gp")
    private Vector4f gp = null;

    public Gate() {
        // For deserialization
    }
    
    public Gate(int[] vertices) {
        this.vertices = vertices;
    }
    
    public void setGatePoint(Vector4f gp) {
        this.gp = new Vector4f(gp);
    }

    public int[] getVertices() {
        return vertices;
    }

    public void setVertices(int[] vertices) {
        this.vertices = vertices;
    }

    public int getVertex(int id) {
        return this.vertices[id];
    }

    public void setVertex(int index, int value) {
        if (index < 0 || index >= vertices.length) {
            return;
        }

        vertices[index] = value;
    }

    public Vector4f getGatePoint() {
        return gp;
    }
    
    @Override
    public String toString() {
        return String.format("%d,%d,%d", vertices[0], vertices[1], vertices[2]);
    }
}
