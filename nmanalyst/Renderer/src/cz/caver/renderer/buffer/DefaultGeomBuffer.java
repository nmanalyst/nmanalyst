package cz.caver.renderer.buffer;

import com.caversoft.core.math.geometry.Face;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.log.Log;
import com.jogamp.common.nio.Buffers;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.vecmath.Tuple3f;
import javax.vecmath.Vector3f;

/**
 * Default implementation of {@link GeomBuffer}.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class DefaultGeomBuffer implements GeomBuffer {

    /**
     * Name of position attribute.
     */
    public final static String ATTRIBUTE_POSITION = "DefaultGeomBuffer.position";
    /**
     * Name of normal attribute.
     */
    public final static String ATTRIBUTE_NORMAL = "DefaultGeomBuffer.normal";

    /**
     * The OpenGL interface.
     */
    protected GL2GL3 gl = null;
    /**
     * GL vertex buffer objects.
     */
    protected int positionsVbo;
    protected int normalsVbo;
    protected int facesVbo;
    /**
     * GL vertex array objects.
     */
    protected Map<Map<String, Integer>, Integer> bindingVaos = new HashMap<>();

    /**
     * Buffer of vertex positions sent to graphics card via GL2 gl.
     */
    protected FloatBuffer positions = null;
    /**
     * Buffer of vertex normals sent to graphics card via GL2 gl.
     */
    protected FloatBuffer normals = null;
    /**
     * Buffer of facets sent to graphics card via GL2 gl.
     */
    protected IntBuffer facets = null;
    /**
     * Array of buffers identifiers.
     */
    protected int[] bufferIDs;
    /**
     * True if drawing lines, false if drawing triangles.
     */
    protected boolean containsLines = false;
    /**
     * TODO comment
     */
    private int vertexCount;
    private int faceCount;
    private Mesh mesh;
    /**
     * Used to update positions.
     */
    protected boolean invalidPositions = false;
    /**
     * Used to update normals.
     */
    protected boolean invalidNormals = false;

    /**
     * Log.
     */
    protected static Log log = new Log(DefaultGeomBuffer.class);

    public DefaultGeomBuffer(Mesh mesh) {
        this(3, mesh);
    }

    protected DefaultGeomBuffer(int bufferCount, Mesh mesh) {
        this(bufferCount);
        this.mesh = mesh;
        generateFromMesh(mesh);
    }

    /**
     * Creates a geometry buffer that contains positions and optionally normals.
     * The buffer will not contain an element buffer, i.e., it is not intended
     * to be used together with <code>glDrawElements</code> function.
     *
     * @param capacity
     * @param hasNormals
     */
    public DefaultGeomBuffer(int capacity, boolean hasNormals) {
        this(hasNormals ? 2 : 1,
                Buffers.newDirectFloatBuffer(3 * capacity),
                hasNormals ? Buffers.newDirectFloatBuffer(3 * capacity) : null,
                null);
    }

    public DefaultGeomBuffer(FloatBuffer vertexCoords, FloatBuffer vertexNormals, IntBuffer facets) {
        this(3, vertexCoords, vertexNormals, facets);
    }

    protected DefaultGeomBuffer(int bufferCount, FloatBuffer vertexCoords, FloatBuffer vertexNormals, IntBuffer facets) {
        this(bufferCount);

        this.positions = vertexCoords;
        this.normals = vertexNormals;
        this.facets = facets;

        vertexCount = vertexCoords.limit() / 3;
        if (facets != null) {
            faceCount = facets.limit() / 3;
        }
    }

    protected DefaultGeomBuffer(int bufferCount) {
        bufferIDs = new int[bufferCount];
    }

    @Override
    public Mesh getMesh() {
        return mesh;
    }

    @Override
    public Set<Attribute> getAttributes() {
        Set<Attribute> attribs = new HashSet<>();
        if (positions != null) {
            attribs.add(Attribute.POSITION);
        }
        if (normals != null) {
            attribs.add(Attribute.NORMAL);
        }
        return attribs;
    }

    @Override
    public boolean hasAttribute(Attribute attrib) {
        switch (attrib) {
            case POSITION:
                return positions != null;
            case NORMAL:
                return normals != null;
            default:
                return false;
        }
    }

    /**
     * Generates appropriate buffers for the given gl.
     *
     * @param gl OpenGL gl
     */
    @Override
    public void generateGLBuffers(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalArgumentException("Parameter [gl] is null");
        }

        this.gl = gl;
        this.gl.glGenBuffers(bufferIDs.length, bufferIDs, 0);

        int next = 0;
        if (positions != null) {
            positions.rewind();
            positionsVbo = bufferIDs[next++];
            createArrayBuffer(positionsVbo, positions);
        }

        if (normals != null) {
            normals.rewind();
            normalsVbo = bufferIDs[next++];
            createArrayBuffer(normalsVbo, normals);
        }

        if (facets != null) {
            facets.rewind();
            facesVbo = bufferIDs[next++];
            createElementArrayBuffer(facesVbo, facets);
        }
    }

    protected void createElementArrayBuffer(int vbo, IntBuffer data) {
        gl.glBindBuffer(GL.GL_ELEMENT_ARRAY_BUFFER, vbo);
        gl.glBufferData(GL.GL_ELEMENT_ARRAY_BUFFER,
                data.capacity() * Buffers.SIZEOF_INT, data, GL.GL_STATIC_DRAW);
    }
    
    protected void createArrayBuffer(int vbo, FloatBuffer data) {
        gl.glBindBuffer(GL.GL_ARRAY_BUFFER, vbo);
        gl.glBufferData(GL.GL_ARRAY_BUFFER,
                data.capacity() * Buffers.SIZEOF_FLOAT, data, GL.GL_STATIC_DRAW);
    }
    
    @Override
    public void bind(Map<String, Integer> attributes) {
        if (gl == null) {
            throw new IllegalArgumentException("GL2 gl is not created "
                    + "for buffers.");
        }

        // update positions if invalid
        if (invalidPositions) {
            positions.rewind();
            updateArrayBufferData(positionsVbo, positions);
            invalidPositions = false;
        }

        // update normals if invalid
        if (normals != null && invalidNormals) {
            normals.rewind();
            updateArrayBufferData(normalsVbo, normals);
            invalidNormals = false;
        }

        // TODO update faces
        Integer vao = bindingVaos.get(attributes);
        if (vao == null) {
            // create geometry VAO
            int[] arrays = new int[1];
            gl.glGenVertexArrays(1, arrays, 0);
            vao = arrays[0];
            // bind VAO and VBOs to it
            gl.glBindVertexArray(vao);
            bindBuffers(attributes);
            // store VAO
            bindingVaos.put(attributes, vao);
        } else {
            gl.glBindVertexArray(vao);
        }
    }

    protected void updateArrayBufferData(int vbo, FloatBuffer data) {
        gl.glBindBuffer(GL.GL_ARRAY_BUFFER, vbo);
        gl.glBufferSubData(GL.GL_ARRAY_BUFFER, 0,
                data.capacity() * Buffers.SIZEOF_FLOAT, data);
    }
    
    /**
     * Binds GL buffers to geometry VAO. The method might be overridden to bind
     * additional buffers to the VAO. The method has to be called by the
     * override. If the method needs to modify the attributes argument it should
     * make its own copy of it.
     *
     * @param attributes
     */
    protected void bindBuffers(Map<String, Integer> attributes) {
        // make a copy of attributes, it will be modified
        Map<String, Integer> notBound = new HashMap<>(attributes);

        Integer positionLoc = notBound.remove(ATTRIBUTE_POSITION);
        if (positionLoc != null) {
            bindPositions(positionLoc);
        }

        Integer normalLoc = notBound.remove(ATTRIBUTE_NORMAL);
        if (normalLoc != null) {
            bindNormals(normalLoc);
        }

        if (facets != null) {
            gl.glBindBuffer(GL.GL_ELEMENT_ARRAY_BUFFER, facesVbo);
        }

        // check other needed attributes that can be provided
        for (Map.Entry<String, Integer> attrib : notBound.entrySet()) {
            log.warn("Attribute " + attrib.getKey() + " not bound");
        }
    }

    public void bindPositions(int attribLoc) {
        if (positions == null) {
            throw new IllegalStateException(Attribute.POSITION.getGLSLName()
                    + " attribute specified, but the buffer has no positions");
        }
        bindArrayBuffer(positionsVbo, attribLoc, 3);
    }

    public void bindNormals(int attribLoc) {
        if (normals == null) {
            throw new IllegalArgumentException(Attribute.NORMAL.getGLSLName()
                    + " attribute specified, but the buffer has no normals");
        }
        bindArrayBuffer(normalsVbo, attribLoc, 3);
    }

    /**
     * Binds a GL Array Buffer. It is assumed that the buffer contains GL_FLOAT
     * data, e.g., vertices or colors.
     * 
     * @param vbo
     * @param attribLoc 
     * @param components
     */
    protected void bindArrayBuffer(int vbo, int attribLoc, int components) {
        gl.glBindBuffer(GL.GL_ARRAY_BUFFER, vbo);
        gl.glEnableVertexAttribArray(attribLoc);
        gl.glVertexAttribPointer(attribLoc, components, GL.GL_FLOAT, false, 0, 0);
    }
    
    @Override
    public void unbind() {
        gl.glBindVertexArray(0);
    }

    /**
     * Disables all used buffers.
     */
    @Override
    public void invalidateGLBuffers() {
        // invalidate vertex array objects
        bindingVaos.clear();
        //don't invalidate the gl object - it's probably invalid already - gljpanel issues
        //gl.glDeleteBuffers(bufferIDs.length, bufferIDs, 0);
        gl = null;
    }

    /**
     * Returns current OpenGL gl.
     *
     * @return current gl
     */
    @Override
    public GL2GL3 getGL() {
        return gl;
    }

    /**
     * Returns true if come gl is active (buffers are employed), false otherwise
     * (when gl = null).
     *
     * @return true if gl is attached, false otherwise
     */
    @Override
    public boolean hasGLBuffers() {
        return gl != null;
    }

    /**
     * Generates vertices, vertices coords, normals, IDs buffers for given mesh.
     * Buffers won't be reallocated, unless their current size is insufficient.
     * It is recomended to recycle one geomBuffer using this method rather than
     * creating new one and removing old one in for example each frame of
     * animaton.
     *
     * @param mesh object according which buffers are generated
     */
    public void generateFromMesh(Mesh mesh) {
        if (mesh == null) {
            throw new IllegalArgumentException("Null Mesh object retrieved.");
        }
        if (mesh.getVertices() == null) {
            throw new IllegalArgumentException("Mesh's vertices are null");
        }
        if (mesh.getFaces() == null) {
            throw new IllegalArgumentException("Mesh's faces are null");
        }

        vertexCount = mesh.getVertices().size();
        faceCount = mesh.getFaces().size();
        containsLines = mesh.containsLines();

        if (positions == null || positions.limit() < vertexCount * 3) {
            positions = FloatBuffer.allocate(vertexCount * 3);
            if (!containsLines) {
                normals = FloatBuffer.allocate(vertexCount * 3);
            }
        } else {
            positions.clear();
            if (!containsLines) {
                normals.clear();
            }
        }
        int vertsPerFace = containsLines ? 2 : 3;
        if (facets == null || facets.limit() < faceCount * vertsPerFace) {
            facets = IntBuffer.allocate(faceCount * vertsPerFace);
        } else {
            facets.clear();
        }

        for (Vertex vertex : mesh.getVertices()) {
            if (!containsLines) {
                normals.put(vertex.nx);
                normals.put(vertex.ny);
                normals.put(vertex.nz);
            }
            positions.put(vertex.x);
            positions.put(vertex.y);
            positions.put(vertex.z);
        }

        for (Face face : mesh.getFaces()) {
            facets.put(face.vertices[0]);
            facets.put(face.vertices[1]);
            if (!mesh.containsLines()) {
                facets.put(face.vertices[2]);
            }
        }

        if (!containsLines) {
            normals.rewind();
        }
        positions.rewind();
        facets.rewind();
    }

    /**
     * Updates vertex positions (and optionaly also normals) assuming their
     * count and order matches count and order of verticies in original geometry
     * (buffers are not reallocated, just updated).
     */
    public void updateVertices(List<Vertex> vertices, boolean updateNormals) {
        if (vertices.size() != getVerticesCount() && getVerticesCount() != 0) {
            throw new IllegalArgumentException("Vertices count does not match buffer size");
        }
        
        positions.clear();
        if (updateNormals) {
            normals.clear();
        }
        
        for (Vertex vertex : vertices) {
            if (updateNormals) {
                normals.put(vertex.nx);
                normals.put(vertex.ny);
                normals.put(vertex.nz);
            }
            positions.put(vertex.x);
            positions.put(vertex.y);
            positions.put(vertex.z);
        }
        
        positions.rewind();
        if (updateNormals) {
            normals.rewind();
        }
        
        vertexCount = vertices.size();

        invalidPositions = true;
        invalidNormals = updateNormals;
    }

    public void clear() {
        positions.clear();
        if (normals != null) {
            normals.clear();
        }
    }

    public void addVertex(Tuple3f position) {
        addVertex(position.x, position.y, position.z);
    }

    public void addVertex(float x, float y, float z) {
        positions.put(x);
        positions.put(y);
        positions.put(z);
        invalidPositions = true;
    }

    public void updatePositions(List<? extends Tuple3f> positions) {
        if (positions.size() > getVerticesCount()) {
            throw new IllegalArgumentException("Positions count exceeds buffer size");
        }

        for (int i = 0; i < positions.size(); i++) {
            Tuple3f p = positions.get(i);
            this.positions.put(3 * i, p.x);
            this.positions.put(3 * i + 1, p.y);
            this.positions.put(3 * i + 2, p.z);
        }

        invalidPositions = true;
    }

    public void updateNormals(List<Vector3f> normals) {
        if (normals.size() > getVerticesCount()) {
            throw new IllegalArgumentException("Positions count exceeds buffer size");
        }

        for (int i = 0; i < normals.size(); i++) {
            Vector3f n = normals.get(i);
            this.normals.put(3 * i, n.x);
            this.normals.put(3 * i + 1, n.y);
            this.normals.put(3 * i + 2, n.z);
        }

        invalidNormals = true;
    }

    /**
     * Returns the number of facets.
     *
     * @return number of facets
     */
    @Override
    public int getFacetsCount() {
        if (facets == null) {
            throw new IllegalStateException("Facets are not generated yet.");
        }
        return faceCount;
    }

    /**
     * Returns the number of vertices.
     *
     * @return number of vertices
     */
    @Override
    public int getVerticesCount() {
        if (positions == null) {
            throw new IllegalStateException("Vertices are not generated yet.");
        }
        return vertexCount;
    }

    @Override
    public void invalidateAndDeleteGLBuffers() {
        if (gl != null) {
            gl.glDeleteBuffers(bufferIDs.length, bufferIDs, 0);
        }
        invalidateGLBuffers();
    }

    /*
     * Experimental code
     */
    public int getVertexCapacity() {
        if (positions == null) {
            throw new IllegalStateException("Vertices are not generated yet.");
        }
        return positions.capacity() / 3;
    }

    /**
     * Resizes buffers for storing vertices. The contained data, if some, is
     * <b>not</b> kept. The size of the faces buffer remains unchanged. The
     * method must be called by subclasses if overridden. The method is
     * <b>experimental</b> and may <b>not</b> be implemented by all geometry
     * buffers. See documentation of the individual buffers.
     *
     * @param gl
     * @param capacity
     */
    public void resize(GL2GL3 gl, int capacity) {
        if (positions == null) {
            throw new IllegalStateException("Vertices are not generated yet.");
        }

        positions = Buffers.newDirectFloatBuffer(3 * capacity);
        // resize buffer for normals if needed
        if (normals != null) {
            normals = Buffers.newDirectFloatBuffer(3 * capacity);
        }

        // TODO optimization, only resize GL vertex buffer objects
        invalidateAndDeleteGLBuffers();
        generateGLBuffers(gl);
    }

}
