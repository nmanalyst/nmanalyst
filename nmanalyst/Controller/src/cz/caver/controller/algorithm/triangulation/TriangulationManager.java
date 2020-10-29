package cz.caver.controller.algorithm.triangulation;

import cz.caver.caver2.computation.StaticChannelComputation;
import cz.caver.caver2.triangulations.Tetrahedron;
import cz.caver.caver2.triangulations.Triangulation;
import com.caversoft.core.math.geometry.Face;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import javax.vecmath.Vector3f;

/**
 *
 * @author Matúš
 */
public class TriangulationManager {

    public static Mesh generateTriangulation(Vector3f[] positions, float[] radii) {
        StaticChannelComputation scc = new StaticChannelComputation();
        scc.setPositions(positions);
        scc.setRadii(radii);
        Triangulation triangulation = scc.calculateTriangulation();

        // generate mesh from tetrahedra
        Mesh mesh = new Mesh();
        int k = 0;
        for (Tetrahedron t : triangulation.getTetrahedra()) {
            for (int i = 0; i < 4; i++) {
                Vector3f normal = new Vector3f();
                for (int l = 0; l < 4; l++) {
                    if (l != i) {
                        normal.add(positions[t.getVertex(l)]);
                    }
                }
                normal.scale(-1f / 3f);
                mesh.addVertex(new Vertex(positions[t.getVertex(i)], normal.x, normal.y, normal.z));
            }
            mesh.addFace(new Face(4 * k, 4 * k + 1, 4 * k + 2));
            mesh.addFace(new Face(4 * k, 4 * k + 1, 4 * k + 3));
            mesh.addFace(new Face(4 * k, 4 * k + 2, 4 * k + 3));
            mesh.addFace(new Face(4 * k + 1, 4 * k + 2, 4 * k + 3));
            k++;
        }
        return mesh;
    }

    public static Mesh generateTriangulation(Structure structure) {
        Vector3f[] positions = new Vector3f[structure.getAtomCount()];
        float[] radii = new float[structure.getAtomCount()];
        int j = 0;
        for (Atom a : structure.getAtoms()) {
            positions[j] = a.getPosition();
            radii[j++] = Chemistry.getElementVDWRadius(a);
        }

        return generateTriangulation(positions, radii);
    }
}
