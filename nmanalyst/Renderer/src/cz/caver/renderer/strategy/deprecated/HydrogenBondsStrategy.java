package cz.caver.renderer.strategy.deprecated;

import cz.caver.renderer.buffer.LineBuffer;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import com.jogamp.opengl.GL2GL3;
import org.openide.util.Lookup;

/**
 * Strategy for rendering lines.
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class HydrogenBondsStrategy extends StructureRenderingStrategy {

    /**
     * Frustum for lines culling.
     */
    //Frustum frustum;
    /**
     * Vector of line direction. Used for frustum culling.
     */
    //private Vector3f direction = new Vector3f();
    private DisplayManager displayManager;

    /**
     * Strategy for rendering lines.
     *
     * @param length length of the line.
     * @param batchSize Size of one batch.
     */
    public HydrogenBondsStrategy() {
        displayManager = Lookup.getDefault().lookup(DisplayManager.class);
    }

    /**
     * Generates buffers for rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = new LineBuffer(50);
        geomBuffer.generateGLBuffers(gl);
    }

    @Override
    public void prepareRendering(GL2GL3 gl) {
        int a = 0;
    }
    
    /**
     * Rendering of batches of atoms.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        System.err.println("Not ported to modern GL yet");
//        gl.glDisable(GL2.GL_CULL_FACE);
//        gl.glEnableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//        gl.glEnableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDisable(GL2.GL_LIGHTING);
//
//        super.prepareRendering(gl);
//
//        int unifLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "interpolationEnabled");
//        boolean interpEnabled = Lookup.getDefault().lookup(SettingsController.class).isInterpolatedBondsVisualizationEnabled();
//        gl.glUniform1i(unifLoc, interpEnabled ? 1 : 0);
//
//        //frustum = new Frustum();
//        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
//        Matrix4f cr = new Matrix4f(renderableStructure.getRotation());
//        cr.mul(camera.getRotationMatrix());
//        Matrix4f icr = new Matrix4f(cr);
//        icr.transpose();
//
//        gl.glBegin(GL2.GL_LINES);
//        gl.glLineWidth(2);
//        gl.glColor3f(1.0f, 1.0f, 0.0f);
//
//        for (Bond bond : structure.getHydrogenBonds()) {
//
//            Vector3f v1 = bond.getFirstAtom().getPosition();
//            Vector3f v2 = bond.getSecondAtom().getPosition();
//
//            gl.glVertex3f(v1.x, v1.y, v1.z);
//            gl.glVertex3f(v2.x, v2.y, v2.z);
//            
////            float length = VectorUtilities.distance(v1, v2);
////            List<Vector3f> lines = LinesHelper.getDashLine(v1, v2, (int) length - 1);
////
////            for (Vector3f v : lines) {
////                gl.glVertex3f(v.x, v.y, v.z);
////            }
//        }
//        gl.glEnd();
//
//        //gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, 0);
//        //gl.glBindBuffer(GL2.GL_ELEMENT_ARRAY_BUFFER, 0);
//
//        gl.glEnable(GL2.GL_LIGHTING);
//        gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDisableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
    }
}
