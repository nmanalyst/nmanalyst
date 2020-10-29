package cz.caver.renderer.batch;

import com.caversoft.color.Color;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import javax.vecmath.Vector4f;

/**
 * One batch of spheres representing the channel.
 */
public class ChannelSphereBatch extends AbstractBatch {

    /**
     * Number of sphere facets.
     */
    private final int sphereFacetsCount;

    /**
     * Allocates the buffers according to the demanded batch capacity.
     *
     * @param batchCapacity capacity of the batch
     * @param sphereFacetsCount
     */
    public ChannelSphereBatch(int batchCapacity, int sphereFacetsCount) {
        super(batchCapacity);
        this.sphereFacetsCount = sphereFacetsCount;
    }

    /**
     * Adds the channel's sphere position and radius into the batch.
     *
     * @param sphere
     * @param color
     * @throws BatchOverflowException when trying to add into full batch
     */
    public void add(Vector4f sphere, Color color) throws BatchOverflowException {
        if (isFull()) {
            throw new BatchOverflowException();
        }
        // position of added sphere
        positions.put(sphere.x);
        positions.put(sphere.y);
        positions.put(sphere.z);
        // sphere radius
        radii.put(sphere.w);
        // sphere color
        colors.put(color.getR());
        colors.put(color.getG());
        colors.put(color.getB());
        // current batch size is incremented
        incrementCurrentBatchSize();
    }

    /**
     * Renders the given batch. Sends the parameters (positions, radii etc.) to
     * shaders.
     * <p>
     * It is supposed that a GLSL program has been already set.
     *
     * @param gl OpenGL gl
     */
    @Override
    public void renderBatch(GL2GL3 gl) {
        positions.rewind();
        radii.rewind();
        colors.rewind();
        
        GLSLProgram program = GLSLUsableProgram.getCurrent();
        
        // set positions
        program.setUniformArray3("positions", getCurrentBatchSize(), positions);
        // set radii
        program.setUniformArray("radii", getCurrentBatchSize(), radii);
        // set colors
        program.setUniformArray3("colors", getCurrentBatchSize(), colors);
        // set scale factor
        program.setUniform("scaleF", 1f);

        // render batch
        gl.glDrawElements(GL.GL_TRIANGLES, getCurrentBatchSize() * sphereFacetsCount * 3, GL.GL_UNSIGNED_INT, 0);
    }
    
}
