package cz.caver.renderer.buffer;

import com.caversoft.color.Color;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.primary.Atom;
import com.caversoft.tunnel.model.TunnelColoringInfo;
import com.jogamp.common.nio.Buffers;
import com.jogamp.opengl.GL;
import java.nio.FloatBuffer;
import com.jogamp.opengl.GL2GL3;
import java.util.HashMap;
import java.util.Map;

/**
 * TODO comment
 * @deprecated Probably broken.
 */
@Deprecated
public class ChannelSubdivisionBuffer extends DefaultGeomBuffer {

    /**
     * Name of color attribute.
     */
    public final static String ATTRIBUTE_COLOR = "ChannelSubdivisionBuffer.color";
    /**
     * Buffer of vertex colors.
     */
    protected FloatBuffer colors = null;
    /**
     * Index of
     * <code>colors</code> buffer in
     * <code>bufferIDs</code>
     */
    protected final static int VERT_COLOR_INDEX = 3;
    TunnelColoringInfo coloringInfo;
    //for color updating
    private boolean invalidColors = false;

    public ChannelSubdivisionBuffer(Mesh mesh, TunnelColoringInfo coloringInfo) {
        super(4);
        generateFromMesh(mesh);
        this.coloringInfo = coloringInfo;
        colors = FloatBuffer.allocate(positions.capacity());
        colors.rewind();
    }

    public void setColoringInfo(TunnelColoringInfo coloringInfo) {
        this.coloringInfo = coloringInfo;
    }

    public void recolor(StructureColorProfile colorProfile) {
        Color color0 = new Color(0f, 0f, 0f);
        Color color1 = new Color(0f, 0f, 0f);
        Color color2 = new Color(0f, 0f, 0f);

        for (int i = 0; i < coloringInfo.vertexAtoms.length / 3; ++i) {
            Atom atom = coloringInfo.vertexAtoms[i * 3];
            if (atom != null) {
                color0 = colorProfile.getColor(atom);
            }
            atom = coloringInfo.vertexAtoms[i * 3 + 1];
            if (atom != null) {
                color1 = colorProfile.getColor(atom);
            }
            atom = coloringInfo.vertexAtoms[i * 3 + 2];
            if (atom != null) {
                color2 = colorProfile.getColor(atom);
            }

            float w0 = coloringInfo.vertexAtomsWeights[i * 3];
            float w1 = coloringInfo.vertexAtomsWeights[i * 3 + 1];
            float w2 = coloringInfo.vertexAtomsWeights[i * 3 + 2];

            //R
            colors.put(color0.getR() * w0 + color1.getR() * w1 + color2.getR() * w2);
            //G
            colors.put(color0.getG() * w0 + color1.getG() * w1 + color2.getG() * w2);
            //B
            colors.put(color0.getB() * w0 + color1.getB() * w1 + color2.getB() * w2);
        }
        colors.rewind();

        invalidColors = true;
    }

    /**
     * Generates appropriate buffers for the given gl.
     *
     * @param gl OpenGL gl
     */
    @Override
    public void generateGLBuffers(GL2GL3 gl) {
        super.generateGLBuffers(gl);

        //if (coloringInfo != null) {
        {
            this.gl.glBindBuffer(GL.GL_ARRAY_BUFFER,
                    bufferIDs[VERT_COLOR_INDEX]);
            this.gl.glBufferData(GL.GL_ARRAY_BUFFER,
                    colors.capacity() * Buffers.SIZEOF_FLOAT,
                    colors, GL.GL_STATIC_DRAW);
        }
    }

    @Override
    public void bind(Map<String, Integer> attributes) {
        // update colors if invalid
        if (invalidColors) {
            colors.rewind();
            
            gl.glBindBuffer(GL.GL_ARRAY_BUFFER, bufferIDs[VERT_COLOR_INDEX]);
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
            gl.glBindBuffer(GL.GL_ARRAY_BUFFER, bufferIDs[VERT_COLOR_INDEX]);
            gl.glEnableVertexAttribArray(colorLoc);
            gl.glVertexAttribPointer(colorLoc, 3, GL.GL_FLOAT, false, 0, 0);
        }
        
        // bind VBOs of parent
        super.bindBuffers(notBound);
    }
    
}
