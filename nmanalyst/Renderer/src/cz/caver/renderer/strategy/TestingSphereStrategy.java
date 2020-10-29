package cz.caver.renderer.strategy;

import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import com.caversoft.color.Color;
import com.jogamp.opengl.GL;
import cz.caver.renderer.batch.BatchOverflowException;
import cz.caver.renderer.batch.SphereBatch;
import cz.caver.renderer.buffer.SphereBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import com.jogamp.opengl.GL2GL3;
import cz.caver.controller.devel.DebugSphereManager;
import java.util.List;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 * Strategy for rendering spheres.
 */
public class TestingSphereStrategy extends StructureRenderingStrategy {

    private DebugSphereManager debugSphereManager = Lookup.getDefault().lookup(DebugSphereManager.class);
    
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
     * Treshold for merging near vertices.
     */
    private int divSteps;
    private static final Color DEFAULT_COLOR = new Color(0f, 1f, 0f);
    private static final float SCALE = 1.1f;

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
    public TestingSphereStrategy(int divSteps, int batchSize, boolean isBallsAndSticks) {
        this.divSteps = divSteps;
        this.batchSize = batchSize;
        this.isBallsAndSticks = isBallsAndSticks;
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
     * @return GLSL program
     */
    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }
        
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/sphere.vert",
                "/resources/shaders/sphere.frag");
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
        if (!debugSphereManager.hasSpheres(structure)) {
            return;
        }
        
        gl.glDisable(GL.GL_CULL_FACE);

        prepareRendering(gl);
        sphereBatch = new SphereBatch(batchSize, geomBuffer.getFacetsCount() / batchSize, isBallsAndSticks);

        //frustum = new Frustum();

        List<Vector4f> spheres = debugSphereManager.getSpheres(structure);
        for (int i = 0; i < spheres.size(); i++) {
            Vector4f sphere = spheres.get(i);
            Color color;
            if (debugSphereManager.hasSphereColors(structure)) {
                color = debugSphereManager.getSphereColors(structure).get(i);
            } else {
                color = DEFAULT_COLOR;
            }
            /*
             * Frustum culling according to the atom radius.
             */
            /*
             * float radius =
             * elTypes.getElementType(atom.getElement()).getVDWRadius(); if
             * (!frustum.IsIntersect(atomPos.x, atomPos.y, atomPos.z,
             * radius)) { continue;
             }
             */
            if (sphereBatch.isFull()) {
                renderBatch(gl);
            }
            try {
                sphereBatch.add(sphere, color, SCALE);
            } catch (BatchOverflowException ex) {
                System.err.println("Batch overflowed: " + ex.getMessage());
            }
        }

        /**
         * Render last batch - if there is something to render.
         */
        if (!sphereBatch.isEmpty()) {
            renderBatch(gl);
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
