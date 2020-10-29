package cz.caver.renderer.batch;

import com.caversoft.color.Color;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import cz.caver.renderer.util.AOBuilder;
import cz.caver.renderer.util.AOTexture;
import java.nio.FloatBuffer;
import javax.vecmath.Vector3f;

/**
 * Batch for rendering sticks with ambient occlusion - used for rendering AO
 * Balls and Sticks.
 */
public class StickAOBatch extends AbstractBatch {

    /**
     * Number of stick facets.
     */
    private int stickFacetsCount;
    /**
     * Buffer of AO texture coordinates.
     */
    private FloatBuffer aoCoords;
    /**
     * Current AOTexture.
     */
    private AOTexture aoTexture;
    /**
     * For scaling individual sticks.
     */
    private FloatBuffer stickRadiusScales;

    /**
     * One batch for sticks.
     *
     * @param batchCapacity size of one batch
     * @param stickFacetsCount number of facets of tube
     */
    public StickAOBatch(int batchCapacity, int stickFacetsCount) {
        super(batchCapacity);
        this.stickFacetsCount = stickFacetsCount;
        aoCoords = FloatBuffer.allocate(batchCapacity);
        stickRadiusScales = FloatBuffer.allocate(batchCapacity / 2);
    }

    public void setCurrentAOTexture(AOTexture aoTexture) {
        this.aoTexture = aoTexture;
    }

    /**
     * Adds two AtomBatchInfo objects (posititon, color index, radius index)
     * into the batch. These objects represent two ends of bond.
     *
     * @param pi first atom position
     * @param ci first atom color
     * @param pj second atom position
     * @param cj second atom color
     * @param index
     * 
     * @throws BatchOverflowException when trying to add into full batch
     */
    public void add(Vector3f pi, Color ci, Vector3f pj, Color cj, int index)
            throws BatchOverflowException {
        /**
         * In batch there is only one free position for AtomBatchInfo.
         */
        if (isAlmostFull()) {
            throw new BatchOverflowException();
        }
        // position of the first atom is added
        addPosition(pi);
        // position of the second atom is added
        addPosition(pj);

        // color components of the atoms are added to the batch
        addColor(ci);
        addColor(cj);

        // AO texture coords are added to the batch
        int icx = index % aoTexture.getCylinderRowPatchesCount();
        int icy = index / aoTexture.getCylinderRowPatchesCount();
        aoCoords.put(icx * aoTexture.getCylinderPatchSize());
        aoCoords.put(icy * aoTexture.getCylinderPatchSize());
        stickRadiusScales.put(1f);

        // current batch size is incremented for the two atoms
        incrementCurrentBatchSize();
        incrementCurrentBatchSize();
    }

    /**
     * Adds data (position, color) of two atoms into the batch. Added atoms
     * represent two ends of a double bond. Uses 6 sticks. Handles rendering and
     * cleaning.
     *
     * @param gl
     * @param pi first atom position
     * @param ci first atom color
     * @param pj second atom position
     * @param cj second atom color
     * @param index
     * @param orientationShift shift of the sticks
     * @param stickRadiusScale
     * 
     * @throws BatchOverflowException when trying to add into full batch
     */
    public void addDoubleBond(GL2GL3 gl, Vector3f pi, Color ci, Vector3f pj, Color cj,
            int index, Vector3f orientationShift, float stickRadiusScale) throws BatchOverflowException {
        // AO texture coords are added to the batch
        int icx = index % aoTexture.getCylinderRowPatchesCount();
        int icy = index / aoTexture.getCylinderRowPatchesCount();

        Vector3f currentShift = new Vector3f(orientationShift);
        for (int i = 0; i < 2; ++i) {
            if (isAlmostFull() || isFull()) {
                renderBatch(gl);
                clearBatch();
            }
            positions.put(pi.x + currentShift.x);
            positions.put(pi.y + currentShift.y);
            positions.put(pi.z + currentShift.z);
            positions.put(pj.x + currentShift.x);
            positions.put(pj.y + currentShift.y);
            positions.put(pj.z + currentShift.z);
            addColor(ci);
            addColor(cj);
            aoCoords.put(icx * aoTexture.getCylinderPatchSize());
            aoCoords.put(icy * aoTexture.getCylinderPatchSize());
            stickRadiusScales.put(stickRadiusScale);
            incrementCurrentBatchSize();
            incrementCurrentBatchSize();
            currentShift.negate();
        }
    }

    @Override
    public void renderBatch(GL2GL3 gl) {
        positions.rewind();
        colors.rewind();
        aoCoords.rewind();
        stickRadiusScales.rewind();

        // uniforms for atom positions
        int locationP = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "positions");
        gl.glUniform3fv(locationP, getCurrentBatchSize(), positions);
        // uniforms for atom colors
        int locationC = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "colors");
        gl.glUniform3fv(locationC, getCurrentBatchSize(), colors);

        // uniforms for AO coordinates
        int locationAOC = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "aoCoords");
        gl.glUniform2fv(locationAOC, getCurrentBatchSize() / 2, aoCoords);
        // uniforms for atom patch size
        int locationAOPatchSize = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "aoTexPatchSize");
        float aoTexPatchSize = aoTexture.getCylinderPatchSize() - 1f / AOBuilder.TEXTURE_SIZE;
        gl.glUniform1f(locationAOPatchSize, aoTexPatchSize);

        //uniforms for stick scales
        int locationSRS = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "stickRadiusScales");
        gl.glUniform1fv(locationSRS, getCurrentBatchSize() / 2, stickRadiusScales);

        //TODO: not as uniform?
        // uniforms for patch coordinates scale due to seams
        int locationAOPixelScale = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "aoTexShift");
        float aoTexShift = 0.5f / AOBuilder.TEXTURE_SIZE;
        gl.glUniform1f(locationAOPixelScale, aoTexShift);
        int locationAOTexture = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "aoTexture");
        gl.glUniform1i(locationAOTexture, 0);

        // render the batch
        gl.glDrawElements(GL.GL_TRIANGLES, getCurrentBatchSize() / 2 * stickFacetsCount * 3, GL.GL_UNSIGNED_INT, 0);
    }
    
}
