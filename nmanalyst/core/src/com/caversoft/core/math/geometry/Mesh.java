package com.caversoft.core.math.geometry;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Matrix4f;
import javax.vecmath.Point3f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 * Representation of an object's mesh consisting of vertices and faces.
 */
public class Mesh implements Serializable {

    private List<Vertex> vertices;
    private List<Face> faces;
    /**
     * Defines whether the faces represent triangles or lines.
     */
    private boolean containsLines;

    public Mesh() {
        this(false);
    }

    public Mesh(boolean containsLines) {
        vertices = new ArrayList<>();
        faces = new ArrayList<>();
        this.containsLines = containsLines;
    }

    public Mesh(Mesh other) {
        vertices = new ArrayList<>(other.getVertices().size());
        faces = new ArrayList<>(other.getFaces().size());
        for (Vertex v : other.getVertices()) {
            vertices.add(v.clone());
        }
        for (Face f : other.getFaces()) {
            faces.add(new Face(f));
        }
        containsLines = other.containsLines;
    }

    public boolean containsLines() {
        return containsLines;
    }

    public List<Face> getFaces() {
        return faces;
    }

    public void setFaces(List<Face> faces) {
        this.faces = faces;
    }

    public List<Vertex> getVertices() {
        return vertices;
    }

    public void setVertices(List<Vertex> vertices) {
        this.vertices = vertices;
    }

    public boolean addVertex(Vertex vertex) {
        return vertices.add(vertex);
    }

    public boolean addFace(Face face) {
        return faces.add(face);
    }

    /**
     * Joins two meshes.
     *
     * @param mesh given mesh to join this mesh
     * @return new mesh containing this one and the given mesh
     */
    public Mesh join(Mesh mesh) {
        Mesh joined = new Mesh(this);
        int vsize = joined.getVertices().size();
        for (Vertex v : mesh.getVertices()) {
            joined.addVertex(v);
        }
        for (Face f : mesh.getFaces()) {
            joined.addFace(new Face(f.vertices[0] + vsize, f.vertices[1] + vsize, f.vertices[2] + vsize));
        }
        return joined;
    }
    
    /**
     * Joins the meshes.
     * 
     * @param meshes
     * 
     * @return new mesh containing all the meshes
     * 
     * @throws IllegalArgumentException meshes is null or empty
     */
    public static Mesh join(List<Mesh> meshes) {
        if (meshes == null || meshes.isEmpty()) {
            throw new IllegalArgumentException("meshes is empty");
        }
        Mesh joined = new Mesh(meshes.get(0));
        int offset = joined.getVertices().size();
        for (int i = 1; i < meshes.size(); i++) {
            Mesh mesh = meshes.get(i);
            for (Vertex v : mesh.getVertices()) {
                joined.addVertex(v);
            }
            for (Face f : mesh.getFaces()) {
                joined.addFace(new Face(
                        offset + f.vertices[0],
                        offset + f.vertices[1],
                        offset + f.vertices[2]));
            }
            offset += mesh.getVertices().size();
        }
        return joined;
    }

    public Mesh transform(Matrix4f transformation, boolean normals) {
        Mesh transformed = new Mesh(this);
        
        // transform positions
        Point3f p = new Point3f();
        for (Vertex v : transformed.getVertices()) {
            p.set(v.x, v.y, v.z);
            transformation.transform(p);
            v.setPosition(p);
        }
        
        if (normals) {
            // compute normal matrix
            Matrix4f normal = new Matrix4f(transformation);
            normal.invert();
            normal.transpose();

            // transform normals
            Vector3f n = new Vector3f();
            for (Vertex v : transformed.getVertices()) {
                n.set(v.nx, v.ny, v.nz);
                normal.transform(n);
                v.setNormal(n);
            }
        }
        
        return transformed;
    }
    
    public boolean intersects(Vector4f sphere) {
        Vertex sv = new Vertex(sphere.x, sphere.y, sphere.z, 0, 0, 0);

        for (Vertex v : this.vertices) {
            float dist = sv.dist(v);

            if (dist < sphere.w) {
                return true;
            }
        }

        return false;
    }

    public List<Vector3f> getVectors() {
        List<Vector3f> points = new ArrayList<>();

        for (Vertex v : this.vertices) {
            points.add(new Vector3f(v.x, v.y, v.z));
        }

        return points;
    }
    
}
