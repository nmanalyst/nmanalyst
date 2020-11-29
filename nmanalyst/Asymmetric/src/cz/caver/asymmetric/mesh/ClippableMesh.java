package cz.caver.asymmetric.mesh;

import com.caversoft.core.math.geometry.Face;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.Vertex;
import cz.visitlab.core.math.geometry.Plane3f;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import javax.vecmath.Point3f;

/**
 *
 * @author Adam Jurčík <author06@nmanalyst.invalid>
 */
public class ClippableMesh {

    public static final float EPS = 0.0001f;
    private List<ClippableVertex> vertices = new ArrayList<>();
    private Map<Integer, ClippableEdge> edges = new HashMap<>();
    private Set<ClippableEdge> addedEdges = new HashSet<>();
    private Set<ClippableFace> faces = new HashSet<>();
    private Mesh mesh;

    public ClippableMesh(Mesh mesh) {
        for (Vertex vertex : mesh.getVertices()) {
            // Prepare vertices
            vertices.add(new ClippableVertex(vertex));
        }

        for (Face face : mesh.getFaces()) {
            int iv0 = face.vertices[0];
            int iv1 = face.vertices[1];
            int iv2 = face.vertices[2];
            ClippableVertex v0 = vertices.get(iv0);
            ClippableVertex v1 = vertices.get(iv1);
            ClippableVertex v2 = vertices.get(iv2);
            // Prepare edges
            ClippableEdge e0 = getOrAddEdge(iv0, v0, iv1, v1);
            ClippableEdge e1 = getOrAddEdge(iv1, v1, iv2, v2);
            ClippableEdge e2 = getOrAddEdge(iv2, v2, iv0, v0);
            // Prepare face
            ClippableFace f = new ClippableFace(e0, e1, e2);
            e0.add(f);
            e1.add(f);
            e2.add(f);
            faces.add(f);
        }

        this.mesh = mesh;
    }

    private ClippableEdge getOrAddEdge(int iv0, ClippableVertex v0, int iv1, ClippableVertex v1) {
        int ie0 = iv0 * vertices.size() + iv1;
        int ie1 = iv1 * vertices.size() + iv0;
        ClippableEdge edge = edges.get(ie0);
        edge = (edge != null) ? edge : edges.get(ie1);
        if (edge == null) {
            edge = new ClippableEdge(v0, v1);
            edges.put(ie0, edge);
        }
        return edge;
    }

    public List<List<Point3f>> generateCappings(Plane3f plane) {
        addedEdges.clear();
        clip(plane);
        // Number the vertices
        Queue<ClippableVertex> graphVertices = new LinkedList<>();
        for (ClippableEdge edge : addedEdges) {
            edge.v0.index = -1;
            edge.v1.index = -1;
        }
        int nextIndex = 0;
        for (ClippableEdge edge : addedEdges) {
            if (edge.v0.index == -1) {
                edge.v0.index = nextIndex;
                graphVertices.add(edge.v0);
                nextIndex++;
            }
            if (edge.v1.index == -1) {
                edge.v1.index = nextIndex;
                graphVertices.add(edge.v1);
                nextIndex++;
            }
        }
        // Build graph
        for (ClippableVertex vertex : graphVertices) {
            vertex.edges = new ArrayList<>();
        }
        for (ClippableEdge edge : addedEdges) {
            edge.v0.addEdge(edge.v1);
            edge.v1.addEdge(edge.v0);
        }

        // Detect cycles
        List<List<Point3f>> cappings = new ArrayList<>();
        while (graphVertices.isEmpty() == false) {
            ClippableVertex start = graphVertices.peek();
            List<ClippableVertex> cycle = detectCycle(start, nextIndex);
            // Remove the cycle from the graph
            ClippableVertex first = cycle.get(0);
            if (first.edges.size() > 2) {
                // Is a multi-cycle vertex, remove edges and then subgraph
                int indexOfLast = cycle.size() - 1;
                first.removeEdge(cycle.get(1));
                first.removeEdge(cycle.get(indexOfLast));
                graphVertices.removeAll(cycle.subList(1, indexOfLast));
            } else {
                // Is one connected component, remove subgraph
                graphVertices.removeAll(cycle);
            }
            // Return the capping
            List<Point3f> capping = new ArrayList<>();
            for (ClippableVertex vertex : cycle) {
                capping.add(vertex.position);
            }
            cappings.add(capping);
        }

        return cappings;
    }

    private List<ClippableVertex> detectCycle(ClippableVertex current, int vertexCount) {
        List<ClippableVertex> cycle = new ArrayList<>();

        ClippableVertex previous = null;
        boolean visited[] = new boolean[vertexCount];

        while (visited[current.index] == false) {
            // Process the vertex
            cycle.add(current);
            visited[current.index] = true;
            // Take the first edge
            ClippableVertex next = current.edges.get(0);
            if (next == previous) {
                // Take the second edge
                next = current.edges.get(1);
            }
            previous = current;
            current = next;
        }

        int cycleStartIndex = cycle.indexOf(current);
        return cycle.subList(cycleStartIndex, cycle.size());
    }

    private void clip(Plane3f plane) {
        // Process vertices
        if (clipVertices(plane) == false) {
            return;
        }
        // Restore faces
        restoreFaces();
        // Process edges
        processEdges();
        // Process faces
        processFaces();
    }

    private boolean clipVertices(Plane3f plane) {
        int positive = 0;
        int negative = 0;

        for (ClippableVertex vertex : vertices) {
            vertex.restore();
            vertex.distance = plane.distance(vertex.position);
            if (vertex.distance >= ClippableMesh.EPS) {
                positive++;
            } else if (vertex.distance <= -ClippableMesh.EPS) {
                vertex.visible = false;
                negative++;
            } else {
                vertex.distance = 0.0f;
            }
        }

        if (positive == 0 || negative == 0) {
            return false;
        } else {
            return true;
        }
    }

    private void processEdges() {
        for (ClippableEdge edge : edges.values()) {
            edge.restore();
            if (edge.isVisible()) {
                float d0 = edge.v0.distance;
                float d1 = edge.v1.distance;
                if (d0 <= 0.0f && d1 <= 0.0f) {
                    // Edge is culled, remove edge from faces sharing it
                    edge.getF0().remove(edge);
                    // TODO investigate why this can be null
                    if (edge.getF1() != null) {
                        edge.getF1().remove(edge);
                    }
                    edge.setVisible(false);
                    continue;
                }

                if (d0 >= 0.0f && d1 >= 0.0f) {
                    // Edge is on nonnegative side, faces retain the edge
                    continue;
                }

                // The edge is split by the plane. Compute the point of intersection.
                // If the old edge is <V0,V1> and I is the intersection point, the new
                // edge is <V0,I> when d0 > 0 or <I,V1> when d1 > 0.
                float t = d0 / (d0 - d1);
                float x = (1 - t) * edge.v0.position.x + t * edge.v1.position.x;
                float y = (1 - t) * edge.v0.position.y + t * edge.v1.position.y;
                float z = (1 - t) * edge.v0.position.z + t * edge.v1.position.z;
                ClippableVertex intersection = new ClippableVertex(x, y, z);
                if (d0 > 0) {
                    edge.v1 = intersection;
                } else {
                    edge.v0 = intersection;
                }
            }
        }
    }

    private void processFaces() {
        for (ClippableFace face : faces) {
            if (face.isVisible()) {
                // The edge is culled. If the edge is exactly on the clip
                // plane, it is possible that a visible triangle shares it.
                // The edge will be re-added during the face loop.
                ClippableEdge edge = closeFaceIfOpen(face);
                if (edge != null) {
                    // Polyline was open
                    edge.add(face);
                    addedEdges.add(edge);
                }
            }
        }
    }

    private void restoreFaces() {
        for (ClippableFace face : faces) {
            face.restore();
        }
    }

    public ClippableEdge closeFaceIfOpen(ClippableFace face) {
        // Reset occurance counters in vertices
        face.countOccuranceInVertices();
        // Get terminal vertices
        ClippableVertex tv0;
        ClippableVertex tv1;
        if (face.getEdgeCount() == 2) {
            // The face is a triangle
            if (face.e0 == null) {
                tv0 = face.e1.getTerminalVertex();
                tv1 = face.e2.getTerminalVertex();
            } else if (face.e1 == null) {
                tv0 = face.e0.getTerminalVertex();
                tv1 = face.e2.getTerminalVertex();
            } else {
                tv0 = face.e0.getTerminalVertex();
                tv1 = face.e1.getTerminalVertex();
            }
        } else {
            // The face is a quadrilateral or closed
            tv0 = face.e0.getTerminalVertex();
            tv1 = face.e1.getTerminalVertex();
            tv0 = (tv0 != null) ? tv0 : face.e2.getTerminalVertex();
            tv1 = (tv1 != null) ? tv1 : face.e2.getTerminalVertex();
            if (tv0 == null && tv1 == null) {
                // The face is closed
                return null;
            }
        }

        return face.addEdge(tv0, tv1);
    }
}
