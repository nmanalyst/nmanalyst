package cz.caver.renderer.batch;

import com.caversoft.color.Color;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.structure.primary.Atom;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import cz.caver.controller.selection.color.SelectionColorController;
import cz.caver.controller.selection.color.SelectionUniformColoringStrategy;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import java.nio.FloatBuffer;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * Batch for rendering sticks and tubes.
 */
public class StickBatch extends AbstractBatch {

    /**
     * Number of stick facets.
     */
    private int stickFacetsCount;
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
    public StickBatch(int batchCapacity, int stickFacetsCount) {
        super(batchCapacity);
        this.stickFacetsCount = stickFacetsCount;
        stickRadiusScales = FloatBuffer.allocate(batchCapacity / 2);
    }

    /**
     * Adds two atoms (position, color index, radius index) into the batch.
     * These objects represent two ends of bond.
     *
     * @param selectionId
     * @param pi
     * @param ci
     * @param pj
     * @param cj
     * @param colorProfile
     * 
     * @throws BatchOverflowException when trying to add into full batch
     */
    public void add(int selectionId, Vector3f pi, Color ci, Vector3f pj, Color cj, ColorProfile colorProfile)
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
        SelectionColorController scc = Lookup.getDefault().lookup(SelectionColorController.class);
        ColoringStrategy uniform = scc.getColoringStrategy(SelectionColorController.getDefault().UNIFORM_COLORING_TYPE,
                SelectionUniformColoringStrategy.NAME);
        if (colorProfile.getColoringStrategy() == uniform) {
            addColor(colorProfile.getColor(selectionId));
            addColor(colorProfile.getColor(selectionId));
        } else {
            addColor(ci);
            addColor(cj);
        }

        stickRadiusScales.put(1f);

        // current batch size is incremented for the two atoms
        incrementCurrentBatchSize();
        incrementCurrentBatchSize();
    }

    // TODO optimize atom positions retrieval
    public void add(Atom firstAtom, Atom secondAtom, Color firstAtomColor, Color secondAtomColor) throws BatchOverflowException {
        /**
         * In batch there is only one free position for AtomBatchInfo.
         */
        if (isAlmostFull()) {
            throw new BatchOverflowException();
        }
        // position of the first atom is added
        addPosition(firstAtom.getPosition());
        // position of the second atom is added
        addPosition(secondAtom.getPosition());

        // color components of the atoms are added to the batch
        addColor(firstAtomColor);
        addColor(secondAtomColor);

        stickRadiusScales.put(1f);

        // current batch size is incremented for the two atoms
        incrementCurrentBatchSize();
        incrementCurrentBatchSize();
    }

//    public void add(Atom firstAtom, Atom secondAtom, Color color) throws BatchOverflowException {
//        /**
//         * In batch there is only one free position for AtomBatchInfo.
//         */
//        if (isAlmostFull()) {
//            throw new BatchOverflowException();
//        }
//        // position of the first atom is added
//        addPosition(firstAtom.getPosition());
//        // position of the second atom is added
//        addPosition(secondAtom.getPosition());
//
//        // color components of the atoms are added to the batch
//        addColor(color);
//        addColor(color);
//
//        stickRadiusScales.put(1f);
//
//        // current batch size is incremented for the two atoms
//        incrementCurrentBatchSize();
//        incrementCurrentBatchSize();
//    }
    /**
     * Adds data (posititon, color) of two atoms into the batch. Added atoms
     * represent two ends of a double bond. Uses 6 sticks. Handles rendering and
     * cleaning.
     * 
     * TODO optimize atom positions retrieval
     *
     * @param firstAtom
     * @param secondAtom
     * @param firstAtomColor
     * @param secondAtomColor
     * @param orientationShift shift of the sticks
     * @param stickRadiusScale
     * @param gl
     * @throws BatchOverflowException when trying to add into full batch
     */
    public void addDoubleBondRenderIfNeeded(Atom firstAtom, Atom secondAtom, Color firstAtomColor, Color secondAtomColor,
            Vector3f orientationShift, float stickRadiusScale, GL2GL3 gl) throws BatchOverflowException {
        Vector3f currentShift = new Vector3f(orientationShift);
        for (int i = 0; i < 2; ++i) {
            if (isAlmostFull() || isFull()) {
                renderBatch(gl);
                clearBatch();
            }
            positions.put(firstAtom.getPosition().x + currentShift.x);
            positions.put(firstAtom.getPosition().y + currentShift.y);
            positions.put(firstAtom.getPosition().z + currentShift.z);
            positions.put(secondAtom.getPosition().x + currentShift.x);
            positions.put(secondAtom.getPosition().y + currentShift.y);
            positions.put(secondAtom.getPosition().z + currentShift.z);

            addColor(firstAtomColor);
            addColor(secondAtomColor);

            incrementCurrentBatchSize();
            incrementCurrentBatchSize();
            stickRadiusScales.put(stickRadiusScale);
            currentShift.negate();
        }
    }

    public void addDoubleBond(GL2GL3 gl, int selectionId, Vector3f pi, Color ci, Vector3f pj, Color cj,
            ColorProfile colorProfile, Vector3f orientationShift, float stickRadiusScale) throws BatchOverflowException {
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

            // color components of the atoms are added to the batch
            SelectionColorController scc = Lookup.getDefault().lookup(SelectionColorController.class);
            ColoringStrategy uniform = scc.getColoringStrategy(SelectionColorController.getDefault().UNIFORM_COLORING_TYPE,
                SelectionUniformColoringStrategy.NAME);
            if (colorProfile.getColoringStrategy() == uniform) {
                addColor(colorProfile.getColor(selectionId));
                addColor(colorProfile.getColor(selectionId));
            } else {
                addColor(ci);
                addColor(cj);
            }

            incrementCurrentBatchSize();
            incrementCurrentBatchSize();
            stickRadiusScales.put(stickRadiusScale);
            currentShift.negate();
        }
    }

//    public void addDoubleBondRenderIfNeeded(Atom firstAtom, Atom secondAtom, Color color, Vector3f orientationShift, float stickRadiusScale, GL2 gl) throws BatchOverflowException {
//        Vector3f currentShift = new Vector3f(orientationShift);
//        for (int i = 0; i < 2; ++i) {
//            if (isAlmostFull() || isFull()) {
//                renderBatch(gl);
//                clearBatch();
//            }
//            positions.put(firstAtom.getPosition().x + currentShift.x);
//            positions.put(firstAtom.getPosition().y + currentShift.y);
//            positions.put(firstAtom.getPosition().z + currentShift.z);
//            positions.put(secondAtom.getPosition().x + currentShift.x);
//            positions.put(secondAtom.getPosition().y + currentShift.y);
//            positions.put(secondAtom.getPosition().z + currentShift.z);
//            addColor(color);
//            addColor(color);
//            incrementCurrentBatchSize();
//            incrementCurrentBatchSize();
//            stickRadiusScales.put(stickRadiusScale);
//            currentShift.negate();
//        }
//    }
    @Override
    public void renderBatch(GL2GL3 gl) {
        positions.rewind();
        colors.rewind();
        stickRadiusScales.rewind();

        // uniforms for atom positions
        int locationP = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "positions");
        gl.glUniform3fv(locationP, getCurrentBatchSize(), positions);
        // uniforms for atom colors
        int locationC = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "colors");
        gl.glUniform3fv(locationC, getCurrentBatchSize(), colors);
        //uniforms for stick scales
        int locationSRS = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "stickRadiusScales");
        gl.glUniform1fv(locationSRS, getCurrentBatchSize() / 2, stickRadiusScales);
        // render the batch
        gl.glDrawElements(GL.GL_TRIANGLES, getCurrentBatchSize() / 2 * stickFacetsCount * 3, GL.GL_UNSIGNED_INT, 0);
    }
    
}
