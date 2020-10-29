package cz.caver.renderer.buffer;

import com.caversoft.color.Color;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.primary.Atom;
import cz.caver.controller.algorithm.loopsubdivision.AtomColoredVertex;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 * Buffer supporting per vertex coloring implemented by AtomColoredVertex class.
 */
public class AtomColoredVertexBuffer extends ColoredGeomBuffer {

    private List<Vertex> vertices;

    /**
     * @param mesh Mesh containing AtomColoredVertices as it's vertices.
     */
    public AtomColoredVertexBuffer(Mesh mesh) {
        super(mesh);
        vertices = mesh.getVertices();
    }

    @Override
    public void generateFromMesh(Mesh mesh) {
        super.generateFromMesh(mesh);
        vertices = mesh.getVertices();
    }

    @Override
    public void updateVertices(List<Vertex> vertices, boolean updateNormals) {
        super.updateVertices(vertices, updateNormals);
        this.vertices = vertices;
    }

    public void recolor(StructureColorProfile colorProfile) {
        List<Color> colors = new ArrayList<>();
        for (Vertex v : vertices) {
            AtomColoredVertex acv = (AtomColoredVertex) v;
            Vector3f color = new Vector3f();
            float weightSum = 0;
            for (Atom atom : acv.atomWeights.keySet()) {
                Vector3f atomColor = colorProfile.getColor(atom).toVector();
                float weight = acv.atomWeights.get(atom);
                atomColor.scale(weight);
                color.add(atomColor);
                weightSum += weight;
            }
            color.scale(1f / weightSum);
            colors.add(new Color(color));
        }
        super.setColors(colors);
    }
    
    public void recolor(Color color) {
        List<Color> colors = new ArrayList<>();
        for (Vertex v : vertices) {
            AtomColoredVertex acv = (AtomColoredVertex) v;
            Vector3f col = new Vector3f();
            float weightSum = 0;
            for (Atom atom : acv.atomWeights.keySet()) {
                Vector3f atomColor = color.toVector();
                float weight = acv.atomWeights.get(atom);
                atomColor.scale(weight);
                col.add(atomColor);
                weightSum += weight;
            }
            col.scale(1f / weightSum);
            colors.add(new Color(col));
        }
        super.setColors(colors);
    }
}
