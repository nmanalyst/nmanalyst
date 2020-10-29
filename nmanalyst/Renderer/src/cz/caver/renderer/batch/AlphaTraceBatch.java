package cz.caver.renderer.batch;

import com.caversoft.color.Color;
import com.jogamp.opengl.GL;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import com.jogamp.opengl.GL2GL3;
import javax.vecmath.Vector3f;

/**
 * Representation of one batch for rendering Alpha Trace (Ribbon).
 */
public class AlphaTraceBatch extends AbstractBatch {

    /**
     * Creates one batch for rendering Alpha Trace.
     *
     * @param batchCapacity
     */
    public AlphaTraceBatch(int batchCapacity) {
        super(batchCapacity);
    }

    /**
     * Adds data (posititon, color) of two atoms to the batch.
     *
     * @param interpolatedPosition1
     * @param interpolatedPosition2
     * @param color1
     * @param color2
     * @throws BatchOverflowException when trying to add into full batch
     */
    public void add(Vector3f interpolatedPosition1, Vector3f interpolatedPosition2, Color color1, Color color2) throws BatchOverflowException {
        // if there is only one free position left in batch
        if (isAlmostFull()) {
            throw new BatchOverflowException();
        }

        // position of the first atom is added
        positions.put(interpolatedPosition1.x);
        positions.put(interpolatedPosition1.y);
        positions.put(interpolatedPosition1.z);
        // position of the second atom is added
        positions.put(interpolatedPosition2.x);
        positions.put(interpolatedPosition2.y);
        positions.put(interpolatedPosition2.z);

//        colors.put(1.0f);
//        colors.put(0.5f);
//        colors.put(0.0f);
//        colors.put(1.0f);
//        colors.put(0.5f);
//        colors.put(0.0f);
        colors.put(color1.getR());
        colors.put(color1.getG());
        colors.put(color1.getB());
        colors.put(color2.getR());
        colors.put(color2.getG());
        colors.put(color2.getB());
        // current batch size is incremented for the two atoms
        incrementCurrentBatchSize();
        incrementCurrentBatchSize();
    }

    /**
     * Renders the given batch. Sends the uniform parameters (positions, colors,
     * radii) of the batch to shaders.
     *
     * @param gl OpenGL gl
     */
    @Override
    public void renderBatch(GL2GL3 gl) {
        positions.rewind();
        colors.rewind();

        // uniforms for atom positions
        int locationP = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "positions");
        gl.glUniform3fv(locationP, getCurrentBatchSize(), positions);
        // uniforms for atom colors
        int locationC = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "colors");
        gl.glUniform3fv(locationC, getCurrentBatchSize(), colors);

        // render the batch
        gl.glDrawElements(GL.GL_LINES, getCurrentBatchSize() * 2, GL.GL_UNSIGNED_INT, 0);
    }
    
}
