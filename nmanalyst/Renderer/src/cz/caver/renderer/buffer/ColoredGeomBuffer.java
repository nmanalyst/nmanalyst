package cz.caver.renderer.buffer;

import com.caversoft.color.Color;
import com.caversoft.core.math.geometry.Mesh;
import com.jogamp.common.nio.Buffers;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.vecmath.Tuple3f;
import javax.vecmath.Vector3f;

/**
 * The default geometry buffer that supports a use of OpenGL color buffer. Make
 * sure to use setColors method before rendering.
 * <p>
 * This buffer is recommended when you render single mesh (not a batch) with
 * different colors in all vertices.
 *
 * @author Matúš
 */
public class ColoredGeomBuffer extends DefaultGeomBuffer {

    /**
     * The default buffer capacity used by constructors and factory methods.
     */
    private static final int DEFAULT_BUFFER_CAPACITY = 4;
    /**
     * The name of the color attribute.
     */
    public final static String ATTRIBUTE_COLOR = "ColoredGeomBuffer.color";
    /**
     * The color buffer in RGB format.
     */
    protected FloatBuffer colors;
    /**
     * The OpenGL vertex buffer object for colors.
     */
    protected int colorsVbo;
    /**
     * The flag determining whether the colors stored in this buffer has to be
     * updated.
     */
    protected boolean invalidColors = false;

    public ColoredGeomBuffer(Mesh mesh) {
        super(DEFAULT_BUFFER_CAPACITY, mesh);
    }

    public ColoredGeomBuffer(int capacity, boolean hasNormals) {
        super(capacity, hasNormals);
        colors = Buffers.newDirectFloatBuffer(3 * capacity);
    }

    public ColoredGeomBuffer(FloatBuffer vertexCoords, FloatBuffer vertexNormals, IntBuffer facets) {
        super(DEFAULT_BUFFER_CAPACITY, vertexCoords, vertexNormals, facets);
    }

    public FloatBuffer getColors() {
        return colors;
    }
    
    /**
     * Indicates whether there are some color data associated with the buffer.
     * The color data can be random when a buffer was allocated but not filled.
     * 
     * @return 
     */
    public boolean hasColors() {
        return colors != null;
    }

    /**
     * Fills the color buffer with colors from the list. Length of the list have
     * to match number of vertices and order of the colors have to match order
     * of the vertices.
     *
     * @param colors
     */
    public void setColors(List<Color> colors) {
        if (this.colors == null || colors.size() * 3 > this.colors.capacity()) {
            this.colors = FloatBuffer.allocate(colors.size() * 3);
        } else {
            this.colors.clear();
        }
        for (Color color : colors) {
            this.colors.put(color.getR());
            this.colors.put(color.getG());
            this.colors.put(color.getB());
        }
        this.colors.rewind();

        if (gl != null) {
            invalidColors = true;
        }
    }

    @Override
    public void clear() {
        super.clear();
        colors.clear();
    }

    @Override
    public void addVertex(Tuple3f position) {
        throw new UnsupportedOperationException("Vertices in ColoredGeomBuffer must have also colors");
    }

    public void addColoredVertex(float x, float y, float z, float r, float g, float b) {
        super.addVertex(x, y, z);
        colors.put(r);
        colors.put(g);
        colors.put(b);
        invalidColors = true;
    }

    public void addColoredVertex(Tuple3f position, Vector3f color) {
        addColoredVertex(position.x, position.y, position.z, color.x, color.y, color.z);
    }

    public void addColoredVertex(Tuple3f position, Color color) {
        addColoredVertex(position.x, position.y, position.z, color.getR(), color.getG(), color.getB());
    }

    /**
     * Generates appropriate buffers for the given gl.
     *
     * @param gl OpenGL gl
     */
    @Override
    public void generateGLBuffers(GL2GL3 gl) {
        super.generateGLBuffers(gl);

        int[] buffers = new int[1];
        gl.glGenBuffers(1, buffers, 0);
        colorsVbo = buffers[0];

        gl.glBindBuffer(GL.GL_ARRAY_BUFFER, colorsVbo);
        gl.glBufferData(GL.GL_ARRAY_BUFFER, colors.capacity() * Buffers.SIZEOF_FLOAT, colors, GL.GL_STATIC_DRAW);
    }

    @Override
    public void bind(Map<String, Integer> attributes) {
        // update colors if invalidColors
        if (invalidColors) {
            colors.rewind();

            gl.glBindBuffer(GL.GL_ARRAY_BUFFER, colorsVbo);
            gl.glBufferSubData(GL.GL_ARRAY_BUFFER, 0,
                    colors.capacity() * Buffers.SIZEOF_FLOAT,
                    colors);

            invalidColors = false;
        }

        super.bind(attributes);
    }

    @Override
    protected void bindBuffers(Map<String, Integer> attributes) {
        // make a copy of attributes, it will be modified
        Map<String, Integer> notBound = new HashMap<>(attributes);

        Integer colorLoc = notBound.remove(ATTRIBUTE_COLOR);
        if (colorLoc != null) {
            gl.glBindBuffer(GL.GL_ARRAY_BUFFER, colorsVbo);
            gl.glEnableVertexAttribArray(colorLoc);
            gl.glVertexAttribPointer(colorLoc, 3, GL.GL_FLOAT, false, 0, 0);
        }

        // bind VBOs of parent
        super.bindBuffers(notBound);
    }
    
    @Override
    public void resize(GL2GL3 gl, int capacity) {
        if (colors == null) {
            throw new IllegalStateException("Vertices are not generated yet.");
        }
        
        colors = Buffers.newDirectFloatBuffer(3 * capacity);
        
        gl.glDeleteBuffers(1, new int[] { colorsVbo }, 0);
        
        super.resize(gl, capacity);
    }

}
