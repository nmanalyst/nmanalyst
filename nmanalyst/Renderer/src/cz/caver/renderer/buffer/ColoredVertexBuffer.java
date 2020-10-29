package cz.caver.renderer.buffer;

import com.caversoft.color.Color;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.Vertex;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Buffer supporting per vertex coloring implemented by ColoredVertex class.
 */
public class ColoredVertexBuffer extends ColoredGeomBuffer {

    protected List<Vertex> vertices;

    /**
     * @param mesh Mesh containing ColoredVertices as it's vertices.
     */
    public ColoredVertexBuffer(Mesh mesh) {
        super(mesh);
        vertices = new ArrayList<>(mesh.getVertices());
    }

    @Override
    public void generateFromMesh(Mesh mesh) {
        super.generateFromMesh(mesh);
        vertices = new ArrayList<>(mesh.getVertices());
    }

    @Override
    public void updateVertices(List<Vertex> vertices, boolean updateNormals) {
        super.updateVertices(vertices, updateNormals);
        this.vertices = new ArrayList<>(vertices);
    }

    public Vertex getVertex(int index) {
        return vertices.get(index);
    }
    
    public List<Vertex> getVertices() {
        return Collections.unmodifiableList(vertices);
    }
    
    public void update(Mesh mesh) {
        generateFromMesh(mesh);
        invalidateGLBuffers();
    }

    public void setColors(Color color) {
        List<Color> colors = Collections.nCopies(vertices.size(), color);
        super.setColors(colors);
    }
    
}
