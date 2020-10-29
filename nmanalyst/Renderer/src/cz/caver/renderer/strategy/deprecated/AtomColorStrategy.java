package cz.caver.renderer.strategy.deprecated;

import cz.caver.renderer.batch.SphereBatch;
import cz.caver.renderer.buffer.SphereBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import com.jogamp.opengl.GL2GL3;

/**
 * Strategy for rendering spheres.
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class AtomColorStrategy extends StructureRenderingStrategy {

    /**
     * Batch of spheres for rendering.
     */
    protected SphereBatch sphereBatch;
    /**
     * Size of one batch.
     */
    protected int batchSize;
    /**
     * Defines if SphereBatch is used for Sphere Strategy or Ball And Stick
     * Strategy. This is done because of different radii of spheres for each of
     * these strategies.
     */
    protected boolean isBallsAndSticks;
    /**
     * Number of division steps.
     */
    protected int divSteps;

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
    public AtomColorStrategy(int divSteps, int batchSize, boolean isBallsAndSticks) {
        this.divSteps = divSteps;
        this.batchSize = batchSize;
        this.isBallsAndSticks = isBallsAndSticks;
        atomRadiusScale = isBallsAndSticks ? 1f / 3f : 1f;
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
        System.err.println("Not ported to modern GL yet");
//        gl.glDisable(GL2.GL_CULL_FACE);
//        gl.glEnableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//        gl.glEnableClientState(GL2.GL_VERTEX_ARRAY);
//
//        super.prepareRendering(gl);
//        sphereBatch = new SphereBatch(batchSize, geomBuffer.getFacetsCount() / batchSize, isBallsAndSticks);
//
//        //frustum = new Frustum();
//        if (structure.getAtomsColors() != null) {
//            for (Map.Entry<Atom, Color> entry : structure.getAtomsColors().entrySet()) {
//                /**
//                 * Frustum culling according to the atom radius.
//                 */
//                if (sphereBatch.isFull()) {
//                    renderBatch(gl);
//                }
//                try {
//                    sphereBatch.add(entry.getKey(), Chemistry.getElementVDWRadius(entry.getKey()), entry.getValue());
//                } catch (BatchOverflowException ex) {
//                    System.err.println("Batch overflowed: " + ex.getMessage());
//                }
//            }
//        }
//
//        /**
//         * Render last batch - if there is something to render.
//         */
//        if (!sphereBatch.isEmpty()) {
//            renderBatch(gl);
//        }
//
//        //TODO comment (cleanup?)
//        gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, 0);
//        gl.glBindBuffer(GL2.GL_ELEMENT_ARRAY_BUFFER, 0);
//        //TODO comment
//        gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDisableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
    }

    /**
     * Renders one batch and clears it after rendering.
     *
     * @param gl
     */
    protected void renderBatch(GL2GL3 gl) {
        sphereBatch.renderBatch(gl);
        sphereBatch.clearBatch();
    }
}
