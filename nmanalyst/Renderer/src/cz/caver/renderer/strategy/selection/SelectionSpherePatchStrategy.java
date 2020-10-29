package cz.caver.renderer.strategy.selection;

import com.caversoft.clipplane.ClipPlane;
import com.caversoft.clipplane.ClipPlaneManager;
import com.caversoft.clipplane.NearPlane;
import com.caversoft.color.Color;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.core.math.utilities.MatrixConverter;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.jogamp.opengl.GL2GL3;
import cz.caver.controller.selection.color.SelectionColoringGroup;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.batch.BatchOverflowException;
import cz.caver.renderer.batch.SphereBatch;
import cz.caver.renderer.buffer.SphereBuffer;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import cz.caver.renderer.state.RenderState;
import java.util.List;
import javax.vecmath.Matrix4f;
import javax.vecmath.Point3f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 * Strategy for rendering spheres in the selection splatted onto the clip
 * planes.
 */
public class SelectionSpherePatchStrategy extends SelectionRenderingStrategy {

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
     * For getting the clip planes.
     */
    private ClipPlaneManager clipPlaneManager = Lookup.getDefault().lookup(ClipPlaneManager.class);
    private DisplayManager displayManager = Lookup.getDefault().lookup(DisplayManager.class);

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
    public SelectionSpherePatchStrategy(int divSteps, int batchSize, boolean isBallsAndSticks) {
        this.divSteps = divSteps;
        this.batchSize = batchSize;
        this.isBallsAndSticks = isBallsAndSticks;
        registerColorable(SelectionColoringGroup.ATOMS_AND_BONDS, ColoringGlobalType.SELECTION);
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
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/spherePatch.vert",
                "/resources/shaders/spherePatch.frag");
        pg.addParameter("batchSize", String.valueOf(batchSize));
        
        return pg.getProgram(gl);
    }

    private void renderAtoms(GL2GL3 gl, Matrix4f modelMatrix, List<Vector3f> atomPositions, Vector4f cpEq) {
        for (Atom atom : getFilteredAtoms()) {
            float radius = Chemistry.getElementVDWRadius(atom);
            Vector3f p = atomPositions.get(atom.getId());
            Color c = getAtomColor(atom);
            
            // TODO should be unnecessary
            if (p == null) {
                continue;
            }
            
            Point3f pos = new Point3f(p);

            modelMatrix.transform(pos);

            //colide atom sphere with clip plane
            if (!(Math.abs(cpEq.x * pos.x
                    + cpEq.y * pos.y
                    + cpEq.z * pos.z
                    + cpEq.w) < radius)) {
                continue;
            }

            if (sphereBatch.isFull()) {
                renderBatch(gl);
            }
            try {
                sphereBatch.add(structureSelection.getGlobalSelection().getId(), p, radius, c, colorProfile);
            } catch (BatchOverflowException ex) {
                System.err.println("Batch overflowed: " + ex.getMessage());
            }
        }
        //Render last batch - if there is something to render.
        if (!sphereBatch.isEmpty()) {
            renderBatch(gl);
        }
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
        
        Camera cam = displayManager.getCamera(DisplayType.DEFAULT);

        prepareRendering(gl);
        sphereBatch = new SphereBatch(batchSize, geomBuffer.getFacetsCount() / batchSize, isBallsAndSticks);

        int cpLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "clipPlane");
        int dLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "zeroDepth");
        int vLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "viewMatrix");
        int mLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "modelMatrix");

        gl.glUniformMatrix4fv(mLoc, 1, false, MatrixConverter.toFloatArray(renderableStructureSelection.getRenderableStructure().getTransformation()), 0);
        gl.glUniformMatrix4fv(vLoc, 1, false, MatrixConverter.toFloatArray(cam.getMatrix()), 0);

        Matrix4f modelMatrix = new Matrix4f(renderableStructureSelection.getRenderableStructure().getTransformation());
        modelMatrix.transpose();

        List<Vector3f> atomPositions = getCurrentAtomPositions();
        
        NearPlane nearPlane = clipPlaneManager.getNearPlane(structureSelection.getStructure());
        gl.glUniform1f(dLoc, .001f);
        gl.glUniform4fv(cpLoc, 1, nearPlane.getEquation4f(), 0);
        gl.glUniformMatrix4fv(vLoc, 1, false, MatrixConverter.toFloatArray(cam.getMatrix()), 0);
        renderAtoms(gl, modelMatrix, atomPositions, nearPlane.getEquation());

        List<ClipPlane> clipPlanes = clipPlaneManager.getEnabledClipPlanes(structureSelection.getStructure());
        gl.glUniform1f(dLoc, 1);
        for (ClipPlane plane : clipPlanes) {
            rs.setClipDistanceEnabled(gl, plane.getId(), false);
            
            gl.glUniform4fv(cpLoc, 1, plane.getEquation4f(), 0);
            gl.glUniformMatrix4fv(vLoc, 1, false, MatrixConverter.toFloatArray(cam.getMatrix()), 0);
            renderAtoms(gl, modelMatrix, atomPositions, plane.getEquation());
            
            rs.setClipDistanceEnabled(gl, plane.getId(), true);
        }
        
        geomBuffer.unbind();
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
