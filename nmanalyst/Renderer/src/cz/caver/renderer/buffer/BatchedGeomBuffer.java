package cz.caver.renderer.buffer;

import com.caversoft.core.math.geometry.Face;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.Vertex;
import com.jogamp.common.nio.Buffers;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.HashMap;
import java.util.Map;

/**
 * Geometry buffer that supports batched (false instanced) rendering.
 */
public abstract class BatchedGeomBuffer extends DefaultGeomBuffer {

    /**
     * Name of ID attribute.
     */
    public static final String ATTRIBUTE_ID = "BatchedGeomBuffer.ID";
    /**
     * Index of <code>vertexIDs</code> buffer in <code>bufferIDs</code>.
     */
    protected final static int ID_BUFFER_INDEX = 3;
    /**
     * Buffer of vertex identifiers sent to graphics card via GL2 gl.
     */
    protected FloatBuffer vertexIDs = null;

    // TODO retrieve automatically
    /**
     * Size of the batch
     */
    private int batchSize;

    public BatchedGeomBuffer(int batchSize) {
        super(4);
        this.batchSize = batchSize;
    }

    /**
     * Generates appropriate buffers for the given gl.
     * @param gl OpenGL gl
     */
    @Override
    public void generateGLBuffers(GL2GL3 gl) {
        super.generateGLBuffers(gl);

        if (vertexIDs != null) {
            gl.glBindBuffer(GL.GL_ARRAY_BUFFER, bufferIDs[ID_BUFFER_INDEX]);
            gl.glBufferData(GL.GL_ARRAY_BUFFER,
                    vertexIDs.capacity() * Buffers.SIZEOF_FLOAT,
                    vertexIDs, GL.GL_STATIC_DRAW);
        }
    }

    @Override
    protected void bindBuffers(Map<String, Integer> attributes) {
        // make a copy of attributes, it will be modified
        Map<String, Integer> notBound = new HashMap<>(attributes);
        
        Integer idLoc = notBound.remove(ATTRIBUTE_ID);
        if (idLoc != null) {
            gl.glEnableVertexAttribArray(idLoc);
            gl.glBindBuffer(GL2GL3.GL_ARRAY_BUFFER, bufferIDs[ID_BUFFER_INDEX]);
            gl.glVertexAttribPointer(idLoc, 1, GL.GL_FLOAT, false, 0, 0);
        }
        
        // bind VBOs of parent
        super.bindBuffers(notBound);
    }
    
    /**
     * Returns the current batch size.
     * @return current batch size
     */
    public int getBatchSize() {
        return batchSize;
    }

    /**
     * Generates vertices, vertices coords, normals, IDs buffers for given mesh.
     * <p>
     * This method is a utility method for subclasses of
     * {@link BatchedGeomBuffer}.
     *
     * @param mesh object according which buffers are generated
     */
    protected final void generateBatch(Mesh mesh) {
        if (mesh == null) {
            throw new IllegalArgumentException("Null Mesh object retrieved.");
        }
        if (mesh.getVertices() == null) {
            throw new IllegalArgumentException("Mesh's vertices are null");
        }
        if (mesh.getFaces() == null) {
            throw new IllegalArgumentException("Mesh's faces are null");
        }

        normals = FloatBuffer.allocate(getBatchSize() * mesh.getVertices().size() * 3);
        positions = FloatBuffer.allocate(getBatchSize() * mesh.getVertices().size() * 3);
        vertexIDs = FloatBuffer.allocate(getBatchSize() * mesh.getVertices().size());
        containsLines = mesh.containsLines();
        int vertsPerFace = containsLines ? 2 : 3;
        facets = IntBuffer.allocate(getBatchSize() * mesh.getFaces().size() * vertsPerFace);

        for (int i = 0; i < getBatchSize(); i++) {
            for (Vertex vertex : mesh.getVertices()) {
                normals.put(vertex.nx);
                normals.put(vertex.ny);
                normals.put(vertex.nz);
                positions.put(vertex.x);
                positions.put(vertex.y);
                positions.put(vertex.z);
            }
        }

        for (int i = 0; i < getBatchSize(); i++) {
            for (Face face : mesh.getFaces()) {
                facets.put(face.vertices[0] + (i * mesh.getVertices().size()));
                facets.put(face.vertices[1] + (i * mesh.getVertices().size()));
                if (!mesh.containsLines()) {
                    facets.put(face.vertices[2] + (i * mesh.getVertices().size()));
                }
            }
        }

        for (int i = 0; i < getBatchSize() * mesh.getVertices().size(); i++) {
            vertexIDs.put(i / mesh.getVertices().size());
        }

        normals.rewind();
        positions.rewind();
        vertexIDs.rewind();
        facets.rewind();
    }

    @Override
    public int getFacetsCount() {
        return facets.limit() / (containsLines ? 2 : 3);
    }

    @Override
    public int getVerticesCount() {
        return positions.limit() / 3;
    }
    
}
