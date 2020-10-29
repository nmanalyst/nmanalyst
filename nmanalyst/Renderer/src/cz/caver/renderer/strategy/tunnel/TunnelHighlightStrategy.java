package cz.caver.renderer.strategy.tunnel;

import com.caversoft.color.Color;
import com.jogamp.opengl.GL;
import cz.caver.renderer.batch.BatchOverflowException;
import cz.caver.renderer.batch.SphereBatch;
import cz.caver.renderer.buffer.SphereBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import com.jogamp.opengl.GL2GL3;
import javax.vecmath.Vector4f;

/**
 * Strategy for rendering spheres.
 */
public class TunnelHighlightStrategy extends TunnelRenderingStrategy {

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
    private static final Color DEFAULT_COLOR = new Color(1f, 1f, 0f);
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
    public TunnelHighlightStrategy(int divSteps, int batchSize) {
        this.divSteps = divSteps;
        this.batchSize = batchSize;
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
        if (tunnel.getHighlightedSpheres() == null || tunnel.getHighlightedSpheres().isEmpty()) {
            return;
        }
        
        gl.glDisable(GL.GL_CULL_FACE);

        prepareRendering(gl);

        sphereBatch = new SphereBatch(batchSize, geomBuffer.getFacetsCount() / batchSize, isBallsAndSticks);

        //frustum = new Frustum();

        for (int i = 0; i < tunnel.getHighlightedSpheres().size(); i++) {
            Vector4f sphere = tunnel.getHighlightedSpheres().get(i);
            Color color;
            if (tunnel.getHighlightedSphereColors() == null
                    || tunnel.getHighlightedSphereColors().size() <= i) {
                color = DEFAULT_COLOR;
            } else {
                color = tunnel.getHighlightedSphereColors().get(i);
            }
            /**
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
