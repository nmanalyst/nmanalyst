package cz.caver.renderer.util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.vecmath.Point2f;
import javax.vecmath.Point3f;

/**
 * Representation of a convex polygon. It is supposed that vertices are ordered
 * (and therefore also added) in an ordered (CCW) manner.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class Polygon {
    
    private List<Vertex> vertices = new ArrayList<>();
    
    public void add(Point3f position, Point2f texCoord) {
        vertices.add(new Vertex(position, texCoord));
    }
    
    public void add(Vertex vertex) {
        vertices.add(vertex);
    }

    public void remove(Vertex vertex) {
        vertices.remove(vertex);
    }
    
    public void remove(int index) {
        vertices.remove(index);
    }
    
    /**
     * Returns polygon's vertices in an ordered (CCW) manner.
     * 
     * @return vertices
     */
    public List<Vertex> getVertices() {
        return Collections.unmodifiableList(vertices);
    }
    
    public Vertex getVertex(int index) {
        return vertices.get(index);
    }
    
    public void setVertex(int index, Vertex vertex) {
        vertices.set(index, vertex);
    }
    
    public int getVertexCount() {
        return vertices.size();
    }
    
    public Point3f getPosition(int index) {
        return getVertex(index).getPosition();
    }
    
    /*public Point3f getTexCoord(int index) {
        return getVertex(index).getPosition();
    }*/
    
    public static class Vertex {
        
        private Point3f position;
        private Point2f texCoord;
        
        public Vertex(Point3f position, Point2f texCoord) {
            this.position = position;
            this.texCoord = texCoord;
        }

        public Point3f getPosition() {
            return position;
        }
        
        public void setPosition(Point3f position) {
            this.position.set(position);
        }

        public Point2f getTexCoord() {
            return texCoord;
        }
        
        public void setTexCoord(Point2f texCoord) {
            this.texCoord.set(texCoord);
        }
        
    }
    
}
