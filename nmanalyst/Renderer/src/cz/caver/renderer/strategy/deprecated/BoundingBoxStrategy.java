package cz.caver.renderer.strategy.deprecated;

import com.caversoft.core.math.utilities.MatrixConverter;
import com.caversoft.structure.boundingbox.StructureOOBoundingBox;
import com.caversoft.structure.boundingbox.StructureOOBoundingBoxController;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import com.jogamp.opengl.GL2;
import com.jogamp.opengl.GL2GL3;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 * Strategy for rendering lines.
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class BoundingBoxStrategy extends StructureRenderingStrategy {

    /**
     * Frustum for lines culling.
     */
    //Frustum frustum;
    /**
     * Vector of line direction. Used for frustum culling.
     */
    private DisplayManager displayManager;

    /**
     * Strategy for rendering lines.
     *
     * @param length length of the line.
     * @param batchSize Size of one batch.
     */
    public BoundingBoxStrategy() {
        displayManager = Lookup.getDefault().lookup(DisplayManager.class);
    }

    /**
     * Generates buffers for rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
    }

    /**
     * Attaches the proper shaders for lines rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }

        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/zeroDepth.vert",
                "/resources/shaders/zeroDepthTransparent.frag");
        
        return pg.getProgram(gl);
    }

    private void renderBoundingBox(GL2 gl) {
        StructureOOBoundingBoxController bbController = Lookup.getDefault().lookup(StructureOOBoundingBoxController.class);
        StructureOOBoundingBox bb = bbController.getOoBoundingBox(structure);
        Vector3f center = bb.getCenter();

        if (bb != null) {
            float[] modelviewArray = new float[16];
            gl.glGetFloatv(GL2.GL_MODELVIEW_MATRIX, modelviewArray, 0);
            Matrix4f matrix = MatrixConverter.fromFloatArray(modelviewArray);
            matrix.transpose();
            Vector4f pos = new Vector4f(center.x, center.y, center.z, 1f);
            matrix.transform(pos);

            gl.glLineWidth(3f);

            float width = bb.getHeight() / 2;
            float height = bb.getDepth() / 2;
            float depth = bb.getWidth() / 2;
            center = new Vector3f();
            Vector3f p0 = new Vector3f(center.x - width, center.y - height, center.z - depth);
            Vector3f p1 = new Vector3f(center.x + width, center.y - height, center.z - depth);
            Vector3f p2 = new Vector3f(center.x - width, center.y + height, center.z - depth);
            Vector3f p3 = new Vector3f(center.x + width, center.y + height, center.z - depth);
            Vector3f p4 = new Vector3f(center.x - width, center.y - height, center.z + depth);
            Vector3f p5 = new Vector3f(center.x + width, center.y - height, center.z + depth);
            Vector3f p6 = new Vector3f(center.x - width, center.y + height, center.z + depth);
            Vector3f p7 = new Vector3f(center.x + width, center.y + height, center.z + depth);

//            bb.getMatrix().transform(p0);
//            bb.getMatrix().transform(p1);
//            bb.getMatrix().transform(p2);
//            bb.getMatrix().transform(p3);
//            bb.getMatrix().transform(p4);
//            bb.getMatrix().transform(p5);
//            bb.getMatrix().transform(p6);
//            bb.getMatrix().transform(p7);            

            gl.glDisable(GL2.GL_LIGHTING);
            gl.glDisable(GL2.GL_CLIP_PLANE0);
            gl.glBegin(GL2.GL_LINES);
            gl.glColor3f(0f, 0f, 1f);

            gl.glVertex3f(p0.x, p0.y, p0.z);
            gl.glVertex3f(p2.x, p2.y, p2.z);
            gl.glVertex3f(p2.x, p2.y, p2.z);
            gl.glVertex3f(p3.x, p3.y, p3.z);
            gl.glVertex3f(p3.x, p3.y, p3.z);
            gl.glVertex3f(p1.x, p1.y, p1.z);
            gl.glVertex3f(p1.x, p1.y, p1.z);
            gl.glVertex3f(p0.x, p0.y, p0.z);

            gl.glVertex3f(p4.x, p4.y, p4.z);
            gl.glVertex3f(p6.x, p6.y, p6.z);
            gl.glVertex3f(p6.x, p6.y, p6.z);
            gl.glVertex3f(p7.x, p7.y, p7.z);
            gl.glVertex3f(p7.x, p7.y, p7.z);
            gl.glVertex3f(p5.x, p5.y, p5.z);
            gl.glVertex3f(p5.x, p5.y, p5.z);
            gl.glVertex3f(p4.x, p4.y, p4.z);

            gl.glVertex3f(p0.x, p0.y, p0.z);
            gl.glVertex3f(p4.x, p4.y, p4.z);
            gl.glVertex3f(p1.x, p1.y, p1.z);
            gl.glVertex3f(p5.x, p5.y, p5.z);
            gl.glVertex3f(p2.x, p2.y, p2.z);
            gl.glVertex3f(p6.x, p6.y, p6.z);
            gl.glVertex3f(p3.x, p3.y, p3.z);
            gl.glVertex3f(p7.x, p7.y, p7.z);

            gl.glEnd();
        }
    }

    /**
     * Rendering of batches of atoms.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        System.err.println("Not ported to modern GL yet");
//        gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDisableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//
//        GLSLProgramGenerator.getEmptyProgram(gl).use();
//        renderBoundingBox(gl);
//
//        gl.glEnable(GL2.GL_BLEND);
//
//        prepareRendering(gl);
//        renderBoundingBox(gl);
//
//        gl.glDisable(GL2.GL_BLEND);
//
//        gl.glLineWidth(1f);
//
//        gl.glEnable(GL2.GL_LIGHTING);

    }
}
