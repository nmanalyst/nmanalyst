package cz.caver.renderer.buffer;

import com.caversoft.color.Color;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.primary.Atom;
import com.jogamp.common.nio.Buffers;
import com.jogamp.opengl.GL;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import com.jogamp.opengl.GL2GL3;

/**
 * Buffer for surface rendering - DefaultGeomBuffer with coloring information
 */
public class SurfaceBuffer extends DefaultGeomBuffer {

    /**
     * Buffer of relevant atom distances.
     */
    protected FloatBuffer coloringInfo = null;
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
    /**
     * .
     * Atoms assigned to the surface patches, length = 3*patchCount.
     */
    private Atom[] patchesAtoms;
    /**
     * Number of vertices in the surface patches.
     */
    private int[] patchesVertCounts;

    public SurfaceBuffer(FloatBuffer vertexCoords, FloatBuffer vertexNormals, FloatBuffer coloringInfo, IntBuffer facets,
            Atom[] patchesAtoms, int[] patchesVertCounts) {
        super(4);
        
        this.positions = vertexCoords;
        this.normals = vertexNormals;
        this.facets = facets;
        this.coloringInfo = coloringInfo;
        this.patchesAtoms = patchesAtoms;
        this.patchesVertCounts = patchesVertCounts;
        colors = FloatBuffer.allocate(vertexCoords.capacity());

        coloringInfo.rewind();
        colors.rewind();
    }

    public void recolor(StructureColorProfile colorProfile) {
        Color color0, color1 = new Color(0f, 0f, 0f), color2 = new Color(0f, 0f, 0f);

        for (int i = 0; i < patchesVertCounts.length; ++i) {
            Atom atom = patchesAtoms[i * 3];
            color0 = colorProfile.getColor(atom);
            atom = patchesAtoms[i * 3 + 1];
            if (atom != null) {
                color1 = colorProfile.getColor(atom);
            }
            atom = patchesAtoms[i * 3 + 2];
            if (atom != null) {
                color2 = colorProfile.getColor(atom);
            }

            int patchVerts = patchesVertCounts[i];
            for (int j = 0; j < patchVerts; ++j) {
                float t0 = coloringInfo.get();
                float t1 = coloringInfo.get();
                float t2 = coloringInfo.get();
                //R
                colors.put(color0.getR() * t0 + color1.getR() * t1 + color2.getR() * t2);
                //G
                colors.put(color0.getG() * t0 + color1.getG() * t1 + color2.getG() * t2);
                //B
                colors.put(color0.getB() * t0 + color1.getB() * t1 + color2.getB() * t2);
            }
        }
        coloringInfo.rewind();
        colors.rewind();

        gl.glBindBuffer(GL.GL_ELEMENT_ARRAY_BUFFER, bufferIDs[VERT_COLOR_INDEX]);
        gl.glBufferSubData(GL.GL_ELEMENT_ARRAY_BUFFER, 0,
                colors.capacity() * Buffers.SIZEOF_FLOAT, colors);
    }

    /**
     * Generates appropriate buffers for the given gl.
     *
     * @param gl OpenGL gl
     */
    @Override
    public void generateGLBuffers(GL2GL3 gl) {
        super.generateGLBuffers(gl);

        if (coloringInfo != null) {
            this.gl.glBindBuffer(GL.GL_ELEMENT_ARRAY_BUFFER, bufferIDs[VERT_COLOR_INDEX]);
            this.gl.glBufferData(GL.GL_ELEMENT_ARRAY_BUFFER,
                    colors.capacity() * Buffers.SIZEOF_FLOAT,
                    colors, GL.GL_STATIC_DRAW);
        }
    }
    
}
