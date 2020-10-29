package cz.caver.renderer.strategy.structure;

import com.caversoft.clipplane.ClipPlane;
import com.caversoft.clipplane.ClipPlaneManager;
import com.caversoft.clipplane.NearPlane;
import com.caversoft.color.Color;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.core.math.utilities.MatrixConverter;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.primary.Atom;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.batch.SphereBatch;
import cz.caver.renderer.buffer.SphereBuffer;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import cz.caver.renderer.settings.RenderingOptionsPanelController;
import cz.caver.renderer.state.RenderState;
import java.util.List;
import javax.vecmath.Matrix4f;
import javax.vecmath.Point3f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 * Strategy for rendering spheres splatted onto the clip planes.
 */
public class SpherePatchStrategy extends StructureRenderingStrategy {

    /**
     * For getting the clip planes.
     */
    private ClipPlaneManager clipPlaneManager = Lookup.getDefault().lookup(ClipPlaneManager.class);
    /**
     * Batch of spheres for rendering.
     */
    private SphereBatch sphereBatch;
    /**
     * Size of one batch.
     */
    private int batchSize;
    /**
     * Defines if SphereBatch is used for Sphere Strategy or Ball And Stick
     * Strategy. This is done because of different radii of spheres for each of
     * these strategies.
     */
    private boolean isBallsAndSticks;
    /**
     * Number of division steps.
     */
    private int divSteps;

    /**
     * Camera frustum for culling.
     */
    //private Frustum frustum;
    /**
     * Strategy for rendering spheres of given division steps.
     *
     * @param divSteps Number of divisions of sphere.
     * @param batchSize Size of one batch.
     */
    public SpherePatchStrategy(int divSteps, int batchSize, boolean isBallsAndSticks) {
        this.divSteps = divSteps;
        this.batchSize = batchSize;
        this.isBallsAndSticks = isBallsAndSticks;
        registerColorable(StructureColoringGroup.ATOMS_AND_BONDS, ColoringGlobalType.STRUCTURE);
    }

    /**
     * Generates buffers for rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = new SphereBuffer(divSteps, batchSize);
        geomBuffer.generateGLBuffers(gl);
    }

    /**
     * Attaches the proper shaders for sphere rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/spherePatch.vert",
                "/resources/shaders/spherePatch.frag");
        pg.addParameter("batchSize", String.valueOf(batchSize));
        
        return pg.getDebugProgram(gl, "spherePatch");
    }

    /**
     * Rendering of batches of atoms.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        RenderStateManager rsm = RenderStateManager.getInstance();
        RenderState rs = rsm.getRenderState();
        
        Camera camera = DisplayManager.getDefault().getCamera(DisplayType.DEFAULT);

        rs.setCullFaceEnabled(gl, false);

        prepareRendering(gl);
        sphereBatch = new SphereBatch(batchSize, geomBuffer.getFacetsCount() / batchSize, isBallsAndSticks);

        GLSLUsableProgram program = GLSLUsableProgram.getCurrent();
        
        int cpLoc = program.getUniformLocation("clipPlane");
        int dLoc = program.getUniformLocation("zeroDepth");
        int mLoc = program.getUniformLocation("modelMatrix");
        int vLoc = program.getUniformLocation("viewMatrix");

        gl.glUniformMatrix4fv(mLoc, 1, false, MatrixConverter.toFloatArray(renderableStructure.getTransformation()), 0);
        gl.glUniformMatrix4fv(vLoc, 1, false, MatrixConverter.toFloatArray(camera.getMatrix()), 0);

        List<Vector3f> atomPositions = getCurrentAtomPositions();
        
        Matrix4f modelMatrix = new Matrix4f(renderableStructure.getTransformation());
        modelMatrix.transpose();

        NearPlane nearPlane = clipPlaneManager.getNearPlane(structure);
        gl.glUniform1f(dLoc, .001f);
        gl.glUniform4fv(cpLoc, 1, nearPlane.getEquation4f(), 0);
        gl.glUniformMatrix4fv(vLoc, 1, false, MatrixConverter.toFloatArray(camera.getMatrix()), 0);
        renderAtoms(gl, atomPositions, modelMatrix, nearPlane.getEquation());

        List<ClipPlane> clipPlanes = clipPlaneManager.getEnabledClipPlanes(structure);
        gl.glUniform1f(dLoc, 1);
        for (ClipPlane cp : clipPlanes) {
            rs.setClipDistanceEnabled(gl, cp.getId(), false);
            
            gl.glUniform4fv(cpLoc, 1, cp.getEquation4f(), 0);
            gl.glUniformMatrix4fv(vLoc, 1, false, MatrixConverter.toFloatArray(camera.getMatrix()), 0);
            renderAtoms(gl, atomPositions, modelMatrix, cp.getEquation());
            
            rs.setClipDistanceEnabled(gl, cp.getId(), true);
        }
        
        geomBuffer.unbind();
    }

    private void renderAtoms(GL2GL3 gl, List<Vector3f> positions, Matrix4f modelMatrix, Vector4f cpEq) {
        // get vdW scale
        float vdwScaleFactor = RenderingOptionsPanelController.getVdwScaleFactor();
        
        // render atom patches batched
        Point3f pos = new Point3f();
        for (Atom atom : getFilteredAtoms()) {
            float radius = vdwScaleFactor * Chemistry.getElementVDWRadius(atom);

            int id = atom.getId();
            Vector3f position = id < positions.size() ? positions.get(id) : null;
            Color color = getAtomColor(atom);

            if (position == null) {
                continue;
            }

            pos.set(position);
            modelMatrix.transform(pos);

            // colide atom sphere with clip plane
            if (!(Math.abs(cpEq.x * pos.x
                    + cpEq.y * pos.y
                    + cpEq.z * pos.z
                    + cpEq.w) < radius)) {
                continue;
            }

            if (sphereBatch.isFull()) {
                renderBatch(gl);
            }
            sphereBatch.add(position, radius, color);
        }
        
        // render last batch - if there is something to render
        if (!sphereBatch.isEmpty()) {
            renderBatch(gl);
        }
    }
    
    /**
     * Renders one batch and clears it after rendering.
     *
     * @param gl
     */
    private void renderBatch(GL2GL3 gl) {
        sphereBatch.renderBatch(gl);
        sphereBatch.clearBatch();
    }
    
}
