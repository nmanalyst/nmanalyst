package cz.caver.renderer.batch;

import com.caversoft.color.Color;
import com.jogamp.opengl.GL;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import com.jogamp.opengl.GL2GL3;
import javax.vecmath.Vector3f;

/**
 * Representation of one batch for rendering channels as lines.
 */
public class ChannelLineBatch extends AbstractBatch {
    
    /**
     * Creates one batch for rendering Alpha Trace.
     *
     * @param batchCapacity
     */
    public ChannelLineBatch(int batchCapacity) {
        super(batchCapacity);
    }

    /**
     * Adds two atoms data (posititon, radius, color) into the batch.
     *
     * @param position1
     * @param position2
     * @param color
     * 
     * @throws BatchOverflowException when trying to add into full batch
     */
    public void add(Vector3f position1, Vector3f position2, Color color) throws BatchOverflowException {
        // there is only one free position left in the batch
        if (isAlmostFull()) {
            throw new BatchOverflowException();
        }
        // position of the first atom is added
        positions.put(position1.x);
        positions.put(position1.y);
        positions.put(position1.z);
        // color components are added to the batch
        colors.put(color.getR());
        colors.put(color.getG());
        colors.put(color.getB());
        // current batch size is incremented for the first atom
        incrementCurrentBatchSize();
        // position of the second atom is added
        positions.put(position2.x);
        positions.put(position2.y);
        positions.put(position2.z);
        // color components are added to the batch
        colors.put(color.getR());
        colors.put(color.getG());
        colors.put(color.getB());
        // current batch size is incremented for the second atom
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

        // uniforms for positions
        int locationP = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "positions");
        gl.glUniform3fv(locationP, getCurrentBatchSize(), positions);
        // uniforms for atom colors
        int locationC = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "colors");
        gl.glUniform3fv(locationC, getCurrentBatchSize(), colors);

        // render batch
        gl.glLineWidth(2.0f);
        gl.glDrawElements(GL.GL_LINES, getCurrentBatchSize(), GL.GL_UNSIGNED_INT, 0);
        gl.glLineWidth(1.0f);
    }
    
}
