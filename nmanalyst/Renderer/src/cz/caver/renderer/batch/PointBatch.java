package cz.caver.renderer.batch;

import com.caversoft.color.Color;
import com.jogamp.opengl.GL;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import com.jogamp.opengl.GL2GL3;
import javax.vecmath.Vector3f;

/**
 * Batch for rendering points.
 */
public class PointBatch extends AbstractBatch {

    /**
     * Number of sphere facets.
     */
    private int sphereFacetsCount;

    /**
     * One batch for spheres.
     *
     * @param batchCapacity size of one batch
     * @param sphereFacetsCount number of facets of sphere
     */
    public PointBatch(int batchCapacity, int sphereFacetsCount) {
        super(batchCapacity);
        this.sphereFacetsCount = sphereFacetsCount;
    }

    /**
     * Adds the atom (position, color, radius) to the batch.
     *
     * @param position
     * @param radius
     * @param color
     * 
     * @throws BatchOverflowException when trying to add into full batch
     */
    public void add(Vector3f position, float radius, Color color) throws BatchOverflowException {
        if (isFull()) {
            throw new BatchOverflowException();
        }
        // position of atom are added to the batch
        positions.put(position.x);
        positions.put(position.y);
        positions.put(position.z);
        // atom radius is added to the batch
        radii.put(radius);
        // color components of the atom is added to the batch
        addColor(color);
        // current batch size is incremented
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
        radii.rewind();
        colors.rewind();

        // uniforms for atom positions
        int locationP = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "positions"); // translations
        gl.glUniform3fv(locationP, getCurrentBatchSize(), positions);
        // uniforms for atom radii
        int locationR = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "radii"); // types
        gl.glUniform1fv(locationR, getCurrentBatchSize(), radii);
        // uniforms for atom colors
        int locationC = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "colors");
        gl.glUniform3fv(locationC, getCurrentBatchSize(), colors);
        // render the batch
        gl.glDrawArrays(GL.GL_POINTS, 0, sphereFacetsCount * 3 * 2);
    }
    
}
