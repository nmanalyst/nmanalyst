/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.asymmetric.mesh;

import com.caversoft.core.math.geometry.Vertex;
import java.util.List;
import javax.vecmath.Point3f;

/**
 *
 * @author Adam Jurčík <author06@nmanalyst.invalid>
 */
public class ClippableVertex {
    
    public Point3f position;
    public float distance;
    public int occurs;
    public boolean visible;
    
    public int index;
    public List<ClippableVertex> edges;
    
    public ClippableVertex(float x, float y, float z) {
        position = new Point3f(x, y, z);
        distance = 0.0f;
        visible = true;
    }
    
    public ClippableVertex(Vertex vertex) {
        position = new Point3f(vertex.x, vertex.y, vertex.z);
        visible = true;
    }
    
    public void restore() {
        visible = true;
    }

    void addEdge(ClippableVertex other) {
        edges.add(other);
    }

    void removeEdge(ClippableVertex other) {
        edges.remove(other);
    }
    
}
