package cz.caver.renderer.batch;

import com.caversoft.color.Color;
import com.caversoft.structure.primary.Atom;
import com.jogamp.opengl.GL;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import cz.caver.renderer.util.AOBuilder;
import cz.caver.renderer.util.AOTexture;
import java.nio.FloatBuffer;
import com.jogamp.opengl.GL2GL3;
import javax.vecmath.Vector3f;

/**
 * One batch of spheres for rendering with ambient occlusion.
 */
public class SphereAOBatch extends AbstractBatch {

    /**
     * Defines if SphereBatch is used for Sphere Strategy or Ball And Stick
     * Strategy. This is done because of different radii of spheres for each of
     * these strategies.
     */
    private boolean isBallsAndSticks;
    /**
     * Number of sphere facets.
     */
    private int sphereFacetsCount;
    /**
     * Buffer of AO texture coordinates.
     */
    private FloatBuffer aoCoords;
    /**
     * Current AOTexture.
     */
    private AOTexture aoTexture;

    /**
     * Creates one batch for spheres.
     *
     * @param batchCapacity size of one batch
     * @param sphereFacetsCount number of facets of sphere
     * @param isBallsAndSticks
     */
    public SphereAOBatch(int batchCapacity, int sphereFacetsCount, boolean isBallsAndSticks) {
        super(batchCapacity);
        this.sphereFacetsCount = sphereFacetsCount;
        this.isBallsAndSticks = isBallsAndSticks;
        aoCoords = FloatBuffer.allocate(batchCapacity * 2);
    }

    /**
     * Adds one atom's rendering data (position, radius, color) to the batch.
     *
     * @param atom
     * @param index Index of atom in the AOTexture
     * @param radius
     * @param color
     * 
     * @throws BatchOverflowException when trying to add data into full batch
     */
    public void add(Atom atom, int index, float radius, Color color) throws BatchOverflowException {
        if (isFull()) {
            throw new BatchOverflowException();
        }

        add(atom.getPosition(), index, radius, color);
    }

    /**
     * Adds one atom's rendering data (position, radius, color) to the batch.
     *
     * @param position
     * @param index Index of atom in the AOTexture
     * @param radius
     * @param color
     * 
     * @throws BatchOverflowException when trying to add data into full batch
     */
    public void add(Vector3f position, int index, float radius, Color color) throws BatchOverflowException {
        if (isFull()) {
            throw new BatchOverflowException();
        }

        // position of atom are added to the batch
        addPosition(position);

        // atom radius is added to the batch
        radii.put(radius);

        // color components of the atom are added to the batch
        addColor(color);

        // AO texture coords are added to the batch
        int icx = index % aoTexture.getSphereRowPatchesCount();
        int icy = index / aoTexture.getSphereRowPatchesCount();
        //float pixel = 1.0f / AOBuilder.TEXTURE_SIZE;
        aoCoords.put(icx * aoTexture.getSpherePatchSize());
        aoCoords.put(icy * aoTexture.getSpherePatchSize());

        // current batch size is incremented
        incrementCurrentBatchSize();
    }

    public void setCurrentAOTexture(AOTexture aoTexture) {
        this.aoTexture = aoTexture;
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
        aoCoords.rewind();

        // uniforms for atom positions
        int locationP = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "positions");
        gl.glUniform3fv(locationP, getCurrentBatchSize(), positions);
        // uniforms for atom radii
        int locationR = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "radii");
        gl.glUniform1fv(locationR, getCurrentBatchSize(), radii);
        // uniforms for atom colors
        int locationC = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "colors");
        gl.glUniform3fv(locationC, getCurrentBatchSize(), colors);
        // uniforms for sphere scale
        int locationScale = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "scaleF");
        float scale = isBallsAndSticks ? 1.0f / 3 : 1.0f;
        gl.glUniform1f(locationScale, scale);
        // uniforms for AO coordinates
        int locationAOC = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "aoCoords");
        gl.glUniform2fv(locationAOC, getCurrentBatchSize(), aoCoords);
        // uniforms for atom patch size
        int locationAOPatchSize = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "aoPatchSize");
        gl.glUniform1f(locationAOPatchSize, aoTexture.getSpherePatchSize());

        //TODO: not as uniform?
        // uniforms for patch coordinates scale due to seams
        int locationAOPixelScale = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "aoPixelScale");
        float pixelScale = (aoTexture.getSpherePatchPixelSize() - 1f) / aoTexture.getSpherePatchPixelSize();
        gl.glUniform1f(locationAOPixelScale, pixelScale);
        int locationHalfPixel = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "halfPixel");
        gl.glUniform1f(locationHalfPixel, .5f / (float) AOBuilder.TEXTURE_SIZE);
        int locationAOTexture = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "aoTexture");
        gl.glUniform1i(locationAOTexture, 0);

        //render batch
        gl.glDrawElements(GL.GL_TRIANGLES, getCurrentBatchSize() * sphereFacetsCount * 3, GL.GL_UNSIGNED_INT, 0);
    }
    
}
