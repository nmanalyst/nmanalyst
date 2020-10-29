package cz.caver.renderer.buffer;

import com.jogamp.common.nio.Buffers;
import com.jogamp.opengl.GL2GL3;
import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;
import javax.vecmath.Tuple2f;
import javax.vecmath.Tuple3f;

/**
 * This implementation of {@link GeomBuffer} extends {@link DefaultGeomBuffer}
 * with support for texture coordinates so that it can be used to render
 * textured geometry.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class TexturedGeomBuffer extends DefaultGeomBuffer {
    
    /**
     * The name of the color attribute.
     */
    public final static String ATTRIBUTE_TEX_COORD = "TexturedGeomBuffer.texCoord";
    /**
     * The color buffer in RGB format.
     */
    protected FloatBuffer texCoords;
    /**
     * The OpenGL vertex buffer object for colors.
     */
    protected int texCoordsVbo;
    /**
     * The flag determining whether the colors stored in this buffer has to be
     * updated.
     */
    protected boolean invalidTexCoords = false;

    public TexturedGeomBuffer(int capacity, boolean hasNormals) {
        super(capacity, hasNormals);
        texCoords = Buffers.newDirectFloatBuffer(3 * capacity);
    }

    public FloatBuffer getTexCoords() {
        return texCoords;
    }

    @Override
    public void clear() {
        super.clear();
        texCoords.clear();
    }

    @Override
    public void addVertex(Tuple3f position) {
        throw new UnsupportedOperationException("Vertices in ColoredGeomBuffer must have also texture coordinates");
    }

    public void addTexturedVertex(float x, float y, float z, float u, float v) {
        super.addVertex(x, y, z);
        texCoords.put(u);
        texCoords.put(v);
        invalidTexCoords = true;
    }

    public void addTexturedVertex(Tuple3f position, Tuple2f texCoord) {
        addTexturedVertex(position.x, position.y, position.z, texCoord.x, texCoord.y);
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
        texCoordsVbo = buffers[0];

        createArrayBuffer(texCoordsVbo, texCoords);
    }

    @Override
    public void bind(Map<String, Integer> attributes) {
        // update colors if invalidColors
        if (invalidTexCoords) {
            texCoords.rewind();
            updateArrayBufferData(texCoordsVbo, texCoords);
            invalidTexCoords = false;
        }

        super.bind(attributes);
    }

    @Override
    protected void bindBuffers(Map<String, Integer> attributes) {
        // make a copy of attributes, it will be modified
        Map<String, Integer> notBound = new HashMap<>(attributes);

        Integer texCoordLoc = notBound.remove(ATTRIBUTE_TEX_COORD);
        if (texCoordLoc != null) {
            bindArrayBuffer(texCoordsVbo, texCoordLoc, 2);
        }

        // bind VBOs of parent
        super.bindBuffers(notBound);
    }
    
    /**
     * {@inheritDoc}
     * <p>
     * <b>{@code TexturedGeomBuffer} does not support resizing.</b> Throws
     * {@link UnsupportedOperationException}.
     */
    @Override
    public void resize(GL2GL3 gl, int capacity) {
        throw new UnsupportedOperationException("not supported yet");
    }
    
}
