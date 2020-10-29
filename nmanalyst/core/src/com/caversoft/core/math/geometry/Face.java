package com.caversoft.core.math.geometry;

import java.io.Serializable;

/**
 * Represents a geometrical triangular face.
 */
public class Face implements Serializable {

    /**
     * Indices of vertices.
     */
    public int[] vertices;
    /**
     * Indices if neighbouring faces.
     */
    public int[] neighbours;

    public Face(int v1, int v2, int v3) {
        vertices = new int[3];
        vertices[0] = v1;
        vertices[1] = v2;
        vertices[2] = v3;
        neighbours = null;
    }

    public Face(int v1, int v2, int v3, int n1, int n2, int n3) {
        vertices = new int[3];
        vertices[0] = v1;
        vertices[1] = v2;
        vertices[2] = v3;
        neighbours = new int[3];
        neighbours[0] = n1;
        neighbours[1] = n2;
        neighbours[2] = n3;
    }

    public Face(Face other) {
        vertices = new int[3];
        if (other.neighbours != null) {
            neighbours = new int[3];
        }
        for (int i = 0; i < 3; i++) {
            vertices[i] = other.vertices[i];
            if (other.neighbours != null) {
                neighbours[i] = other.neighbours[i];
            }
        }
    }

    public Edge firstEdge() {
        return new Edge(vertices[0], vertices[1]);
    }

    public Edge secondEdge() {
        return new Edge(vertices[1], vertices[2]);
    }

    public Edge thirdEdge() {
        return new Edge(vertices[2], vertices[0]);
    }
}
