package cz.caver.renderer.batch;

import com.caversoft.color.Color;
import com.caversoft.structure.primary.Atom;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import javax.vecmath.Vector3f;

/**
 * One batch of lines for rendering.
 */
public class LineBatch extends AbstractBatch {

    /**
     * One batch for lines.
     *
     * @param batchCapacity size of one batch
     */
    public LineBatch(int batchCapacity) {
        super(batchCapacity);
    }

    /**
     * Adds data (posititon, color) of two atoms into the batch. Added atoms
     * represent two ends of a bond.
     *
     * @param firstAtom
     * @param secondAtom
     * @param firstAtomColor
     * @param secondAtomColor
     * @param bondPredefined
     * 
     * @throws BatchOverflowException when trying to add into full batch
     */
    public void add(Atom firstAtom, Atom secondAtom, Color firstAtomColor, Color secondAtomColor,
            boolean bondPredefined) throws BatchOverflowException {
        // if there is only one free position left in batch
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

        // current batch size is incremented for the two atoms
        incrementCurrentBatchSize();
        incrementCurrentBatchSize();
    }

    /**
     * Adds data (posititon, color) of two custom positions into the batch.
     *
     * @param firstPos
     * @param secondPos
     * @param color
     * 
     * @throws BatchOverflowException when trying to add into full batch
     */
    public void add(Vector3f firstPos, Vector3f secondPos, Color color) throws BatchOverflowException {
        // if there is only one free position left in batch
        if (isAlmostFull()) {
            throw new BatchOverflowException();
        }

        // position of the first atom is added
        addPosition(firstPos);
        // position of the second atom is added
        addPosition(secondPos);

        // color components of the atoms are added to the batch
        addColor(color);
        addColor(color);

        // current batch size is incremented for the two atoms
        incrementCurrentBatchSize();
        incrementCurrentBatchSize();
    }

    /**
     * Adds data (posititon, color) of two atoms into the batch. Added atoms
     * represent two ends of a double bond. Uses 6 lines. Handles rendering and
     * cleaning.
     *
     * @param firstAtom
     * @param secondAtom
     * @param firstAtomColor
     * @param secondAtomColor
     * @param forkScale fork location on the bond
     * @param orientationShift shift of the lines
     * @param gl
     * @throws BatchOverflowException when trying to add into full batch
     */
    public void addDoubleBondRenderIfNeeded(Atom firstAtom, Atom secondAtom, Color firstAtomColor, Color secondAtomColor,
            float forkScale, Vector3f orientationShift, GL2GL3 gl) throws BatchOverflowException {
        Vector3f fork1 = new Vector3f();
        fork1.interpolate(firstAtom.getPosition(), secondAtom.getPosition(), forkScale);
        Vector3f fork2 = new Vector3f();
        fork2.interpolate(secondAtom.getPosition(), firstAtom.getPosition(), forkScale);

        Vector3f currentShift = new Vector3f(orientationShift);
        for (int i = 0; i < 2; ++i) {
            if (isAlmostFull() || isFull()) {
                renderBatch(gl);
                clearBatch();
            }
            addPosition(firstAtom.getPosition());
            positions.put(fork1.x + currentShift.x);
            positions.put(fork1.y + currentShift.y);
            positions.put(fork1.z + currentShift.z);
            addColor(firstAtomColor);
            addColor(firstAtomColor);
            incrementCurrentBatchSize();
            incrementCurrentBatchSize();

            if (isAlmostFull() || isFull()) {
                renderBatch(gl);
                clearBatch();
            }
            positions.put(fork1.x + currentShift.x);
            positions.put(fork1.y + currentShift.y);
            positions.put(fork1.z + currentShift.z);
            positions.put(fork2.x + currentShift.x);
            positions.put(fork2.y + currentShift.y);
            positions.put(fork2.z + currentShift.z);
            addColor(firstAtomColor);
            addColor(secondAtomColor);
            incrementCurrentBatchSize();
            incrementCurrentBatchSize();

            if (isAlmostFull() || isFull()) {
                renderBatch(gl);
                clearBatch();
            }
            positions.put(fork2.x + currentShift.x);
            positions.put(fork2.y + currentShift.y);
            positions.put(fork2.z + currentShift.z);
            addPosition(secondAtom.getPosition());
            addColor(secondAtomColor);
            addColor(secondAtomColor);
            incrementCurrentBatchSize();
            incrementCurrentBatchSize();
            currentShift.negate();
        }
    }

    /**
     * Constructs cross from 3 lines
     *
     * @param position atom position
     * @param color atom color
     * @param size size of the cross
     * 
     * @throws BatchOverflowException
     */
    public void addCross(Vector3f position, Color color, float size) throws BatchOverflowException {
        // if there is only one free position left in batch
        if (isAlmostFull()) {
            throw new BatchOverflowException();
        }

        // position of the first atom is added
        positions.put(position.x + size);
        positions.put(position.y);
        positions.put(position.z);
        // position of the second atom is added
        positions.put(position.x - size);
        positions.put(position.y);
        positions.put(position.z);

        // color components of the atoms are added to the batch
        addColor(color);
        addColor(color);

        // current batch size is incremented for the two atoms
        incrementCurrentBatchSize();
        incrementCurrentBatchSize();

        // if there is only one free position left in batch
        if (isAlmostFull()) {
            throw new BatchOverflowException();
        }

        // position of the first atom is added
        positions.put(position.x);
        positions.put(position.y + size);
        positions.put(position.z);
        // position of the second atom is added
        positions.put(position.x);
        positions.put(position.y - size);
        positions.put(position.z);

        // color components of the atoms are added to the batch
        addColor(color);
        addColor(color);

        // current batch size is incremented for the two atoms
        incrementCurrentBatchSize();
        incrementCurrentBatchSize();

        // if there is only one free position left in batch
        if (isAlmostFull()) {
            throw new BatchOverflowException();
        }

        // position of the first atom is added
        positions.put(position.x);
        positions.put(position.y);
        positions.put(position.z + size);
        // position of the second atom is added
        positions.put(position.x);
        positions.put(position.y);
        positions.put(position.z - size);

        // color components of the atoms are added to the batch
        addColor(color);
        addColor(color);

        // current batch size is incremented for the two atoms
        incrementCurrentBatchSize();
        incrementCurrentBatchSize();
    }

    /**
     * Renders the given batch. Sends the uniform parameters (positions, colors,
     * radii) of the batch to shaders.
     *
     * @param gl OpenGL gl
     * @param material color of atoms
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
        gl.glDrawElements(GL.GL_LINES, getCurrentBatchSize(), GL.GL_UNSIGNED_INT, 0);
    }
    
}
