package cz.caver.renderer.strategy.deprecated;

import com.caversoft.color.Color;
import com.jogamp.opengl.GL;
import cz.caver.controller.settings.SettingsController;
import cz.caver.renderer.batch.BatchOverflowException;
import cz.caver.renderer.batch.LineBatch;
import cz.caver.renderer.buffer.LineBuffer;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;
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
public class TestingLineStrategy extends StructureRenderingStrategy {

    /**
     * Size of one batch.
     */
    private int batchSize;
    private int defaultBatchSize;
    /**
     * Object of line batch for rendering.
     */
    private LineBatch lineBatch;
    /**
     * Frustum for lines culling.
     */
    //Frustum frustum;
    /**
     * Vector of line direction. Used for frustum culling.
     */
    //private Vector3f direction = new Vector3f();
    private int linesPerBatch;
    private DisplayManager displayManager;
    public static List<Vector3f> POINTS = new ArrayList<>();
    public static List<Color> COLORS = new ArrayList<>();

    /**
     * Strategy for rendering lines.
     *
     * @param length length of the line.
     * @param batchSize Size of one batch.
     */
    public TestingLineStrategy(int linesPerBatch) {
        if (linesPerBatch < 6) {
            throw new IllegalArgumentException("Double bonds require at least 6 lines per batch");
        }

        this.defaultBatchSize = linesPerBatch * 2;
        this.linesPerBatch = linesPerBatch;
        displayManager = Lookup.getDefault().lookup(DisplayManager.class);
    }

    /**
     * Generates buffers for rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = new LineBuffer(linesPerBatch);
        geomBuffer.generateGLBuffers(gl);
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

        // TODO: need to be properly tested on different systems!!!
        // ========================================================
        if (lineBatch == null) {
            IntBuffer buff = IntBuffer.allocate(1);
            gl.glGetIntegerv(GL2GL3.GL_MAX_VERTEX_UNIFORM_VECTORS, buff);
            batchSize = Math.max(this.defaultBatchSize, buff.get(0) / 2 - 20); // in shaders, there are 4 arrays + several vec3 variables
            lineBatch = new LineBatch(batchSize);
        }
        // ========================================================

        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/line.vert",
                "/resources/shaders/line.frag");
        pg.addParameter("batchSize", String.valueOf(batchSize));
        
        return pg.getProgram(gl);
    }

    /**
     * Rendering of batches of atoms.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        System.err.println("Not ported to modern GL yet");
//        gl.glDisable(GL.GL_CULL_FACE);
//        gl.glEnableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//        gl.glEnableClientState(GL2.GL_VERTEX_ARRAY);
//
//        super.prepareRendering(gl);
//
//        lineBatch.clearBatch();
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
//        for (int i = 0; i < POINTS.size(); i += 2) {
//            try {
//                lineBatch.add(POINTS.get(i), POINTS.get(i + 1), COLORS.get(i / 2));
//            } catch (BatchOverflowException ex) {
//                System.err.println("Batch overflowed:" + ex.getMessage());
//            }
//        }
//
//        if (structure.getTestingSpheres() != null && structure.getTestingSpheres().size() > 1) {
//            for (int i = 0; i < structure.getTestingSpheres().size() - structure.getTestingSpheres().size() % 2; i += 2) {
//                try {
//                    //if (!settingsController.isMultipleBondsVisualizationEnabled() || bond.getArity() <= 1) {
//                    if (lineBatch.isAlmostFull() || lineBatch.isFull()) {
//                        renderBatch(gl);
//                    }
//
//                    Vector4f s1 = structure.getTestingSpheres().get(i);
//                    Vector4f s2 = structure.getTestingSpheres().get(i + 1);
//                    Vector3f startPoint = new Vector3f(s1.x, s1.y, s1.z);
//                    Vector3f endPoint = new Vector3f(s2.x, s2.y, s2.z);
//
//                    //Color color = new Color(structure.getTestingSpheresColors().get(i));
//                    lineBatch.add(startPoint, endPoint, structure.getTestingSpheresColors().get(i));
////                    } else {
////                        Vector3f shift = new Vector3f(bond.getSecondAtom().getPosition());
////                        shift.sub(bond.getFirstAtom().getPosition());
////                        icr.transform(shift);
////                        shift.z = shift.x;
////                        shift.x = -shift.y;
////                        shift.y = shift.z;
////                        shift.z = 0f;
////                        if (shift.x == 0f && shift.y == 0f) {
////                            shift.x = 1f;
////                        }
////                        /*if (shift.x < shift.y) {
////                            shift.x = shift.y;
////                            shift.y = -shift.z;
////                            shift.z = shift.x;
////                            shift.x = 0f;
////                        } else {
////                            shift.y = shift.x;
////                            shift.x = -shift.z;
////                            shift.z = shift.y;
////                            shift.y = 0f;
////                        }*/
////                        shift.normalize();
////                        shift.scale(.06f);
////                        cr.transform(shift);
////                        lineBatch.addDoubleBondRenderIfNeeded(bond.getFirstAtom(), bond.getSecondAtom(), structure.getColorProfile(), .05f, shift, gl);
////                    }
//                } catch (BatchOverflowException ex) {
//                    System.err.println("Batch overflowed:" + ex.getMessage());
//                }
//            }
//        }
//        
//        // render last batch - if there is something to render
//        if (!lineBatch.isEmpty()) {
//            renderBatch(gl);
//        }
//
//        gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, 0);
//        gl.glBindBuffer(GL2.GL_ELEMENT_ARRAY_BUFFER, 0);
//
//        gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDisableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
    }

    /**
     * Renders one batch and clears it after rendering.
     *
     * @param gl
     */
    private void renderBatch(GL2GL3 gl) {
        lineBatch.renderBatch(gl);
        lineBatch.clearBatch();
    }
}
