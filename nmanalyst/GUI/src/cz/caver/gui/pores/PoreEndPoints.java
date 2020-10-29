package cz.caver.gui.pores;

import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 * Computes end points in of pore
 *
 * @author Henrich Lauko
 */
public class PoreEndPoints {

    private Vector3f start = new Vector3f();
    private Vector3f end = new Vector3f();
    private Vector3f lineStart;
    private Vector3f vector;
    private Vector3f lineEnd;

    /**
     * lineStart and lineEnd used to compute vector through molecule
     *
     * @param lineStart point of line through molecule
     * @param lineEnd point of line through molecule
     */
    public PoreEndPoints(Vector3f lineStart, Vector3f lineEnd) {
        this.vector = new Vector3f(lineEnd.x - lineStart.x, lineEnd.y - lineStart.y, lineEnd.z - lineStart.z);
        this.lineEnd = lineEnd;
        this.lineStart = lineStart;
    }

    public Vector3f getStart() {
        return start;
    }

    public Vector3f getEnd() {
        return end;
    }

    /**
     * Compute edge points of pore and fullfil the stert and end vector
     *
     * @param vertices of molecule
     */
    public void computeEdgePoints(List<Vector3f> vertices) {
        List<Vector3f> neighbourhood = new ArrayList<>();
        //size of the neighbourhood
        float delta = 1.0f;
        //minimal size of neighbourhood
        int minimalNeighbourhood = 50;
        //compute neighbouhood around the vector
        while (neighbourhood.size() < minimalNeighbourhood && neighbourhood.size() != vertices.size()) {
            neighbourhood = computeNeighbourhood(vertices, delta);
            delta = delta + 1.0f;
        }
        //find start, end
        computeStartEnd(neighbourhood);
    }

    /**
     * Computes neighbourhood of pore vectore
     *
     * @param vertices vertices of atoms
     * @param delta maximal distance from vector
     * @return neighbourhood of vector
     */
    private List<Vector3f> computeNeighbourhood(List<Vector3f> vertices, float delta) {
        List<Vector3f> neighbourhood = new ArrayList<>();
        for (Vector3f vertex : vertices) {
            float dist = distanceOfPointToVector(vertex);
            if (dist < delta) {
                neighbourhood.add(vertex);
            }
        }
        return neighbourhood;
    }

    /**
     * Computes start point and end point of pore
     *
     * @param neighbourhood of pore vector
     */
    private void computeStartEnd(List<Vector3f> neighbourhood) {
        start = neighbourhood.get(0);
        end = neighbourhood.get(0);
        float startDist = distanceOfPointToPoint(neighbourhood.get(0), lineStart);
        float endDist = distanceOfPointToPoint(neighbourhood.get(0), lineEnd);

        //finds maximal and minimal distance from start and end of vector
        for (Vector3f vertex : neighbourhood) {
            float distS = distanceOfPointToPoint(vertex, lineStart);
            float distE = distanceOfPointToPoint(vertex, lineEnd);
            if (startDist > distS) {
                startDist = distS;
                start = vertex;
            }
            if (endDist > distE) {
                endDist = distE;
                end = vertex;
            }
        }

        //projects max and min on pore vector
        start = projectVertexOnLine(start);
        end = projectVertexOnLine(end);
    }

    //some math functions
    private float distanceOfPointToPoint(Vector3f v1, Vector3f v2) {
        return (float) Math.sqrt(Math.pow(v1.x - v2.x, 2) + Math.pow(v1.y - v2.y, 2) + Math.pow(v1.z - v2.z, 2));
    }

    private float distanceOfPointToVector(Vector3f vertex) {
        Vector3f cp = new Vector3f(lineStart.x - vertex.x, lineStart.y - vertex.y, lineStart.z - vertex.z);
        cp = crossProduct(cp, vector);
        return cp.length() / vector.length();
    }

    private Vector3f projectVertexOnLine(Vector3f vertex) {
        Vector3f a = new Vector3f(vector);
        Vector3f b = new Vector3f(vertex.x - lineStart.x, vertex.y - lineStart.y, vertex.z - lineStart.z);
        float dp = a.x * b.x + a.y * b.y + a.z * b.z;

        float r = ((dp / (a.length() * b.length())) * b.length()) / a.length();

        Vector3f s = new Vector3f(a.x * r, a.y * r, a.z * r);

        return new Vector3f(lineStart.x + s.x, lineStart.y + s.y, lineStart.z + s.z);
    }

    private Vector3f crossProduct(Vector3f a, Vector3f b) {
        return new Vector3f(a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z, a.x * b.y - a.y * b.x);
    }
}
