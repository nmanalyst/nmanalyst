package cz.caver.renderer.strategy.deprecated;

import com.caversoft.color.Color;
import cz.caver.renderer.batch.AbstractBatch;
import cz.caver.renderer.batch.AlphaTraceBatch;
import cz.caver.renderer.batch.BatchOverflowException;
import cz.caver.renderer.buffer.LineBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import com.jogamp.opengl.GL2GL3;
import javax.vecmath.Vector3f;

/**
 * Strategy for rendering the Alpha trace and measurement.
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class ValencesStrategy extends StructureRenderingStrategy {

    /**
     * Size of one batch.
     */
    private int batchSize;
    /**
     * Object of alpha trace batch for rendering.
     */
    private AlphaTraceBatch batch;
    /**
     * Number of lines rendered in one batch.
     */
    private int linesPerBatch;
    
    /**
     * Strategy for rendering alpha trace.
     *
     * @param length length of the line.
     * @param batchSize Size of one batch.
     */
    public ValencesStrategy(int linesPerBatch) {
        this.linesPerBatch = linesPerBatch;
        this.batchSize = linesPerBatch * 2;
    }

    /**
     * Generates buffers for rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = new LineBuffer(linesPerBatch);
        geomBuffer.generateGLBuffers(gl);
    }

    /**
     * Attaches the proper shaders for lines rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    public GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }
        
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/alphaTrace.vert",
                "/resources/shaders/alphaTrace.frag");
        pg.addParameter("batchSize", String.valueOf(batchSize));
        
        return pg.getProgram(gl);
    }

    /**
     * Rendering of alpha trace batches.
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
//        batch = new AlphaTraceBatch(batchSize);
//
//        for (Residue residue : structure.getResidues()) {
//            
//            renderSolidCircle(gl, batch, residue);
//        }
//
//        /**
//         * Render last batch - if there is something to render.
//         */
//        if (!batch.isEmpty()) {
//            renderBatch(gl, batch);
//        }
//
//        gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, 0);
//        gl.glBindBuffer(GL2.GL_ELEMENT_ARRAY_BUFFER, 0);
//
//        gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDisableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
    }

    private void putToBatch(GL2GL3 gl, AlphaTraceBatch batch, Vector3f interpolatedPosition1, Vector3f interpolatedPosition2, Color color1, Color color2) {
        if (batch.isAlmostFull() || batch.isFull()) {
            renderBatch(gl, batch);
        }
        try {
            batch.add(interpolatedPosition1, interpolatedPosition2, color1, color2);
        } catch (BatchOverflowException ex) {
            System.err.println("Batch overflowed:" + ex.getMessage());
        }
    }

    /**
     * Renders one batch and clears its content after rendering.
     *
     * @param gl
     */
    private void renderBatch(GL2GL3 gl, AbstractBatch batch) {
        batch.renderBatch(gl);
        batch.clearBatch();
    }
}
