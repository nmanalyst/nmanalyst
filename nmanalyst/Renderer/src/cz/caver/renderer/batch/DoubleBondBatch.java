package cz.caver.renderer.batch;

import com.caversoft.color.Color;
import com.caversoft.structure.primary.Bond;
import com.jogamp.opengl.GL;
import cz.caver.renderer.buffer.DoubleBondBuffer;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import com.jogamp.opengl.GL2GL3;

/**
 *
 * @author Matúš
 */
public class DoubleBondBatch extends AbstractBatch {

    public DoubleBondBatch(int batchSize) {
        super(batchSize);
    }

    public void addBond(Bond bond, Color firstAtomColor, Color secondAtomColor) {
        addPosition(bond.getFirstAtom().getPosition());
        addPosition(bond.getSecondAtom().getPosition());
        addColor(firstAtomColor);
        addColor(secondAtomColor);
        incrementCurrentBatchSize();
        incrementCurrentBatchSize();
    }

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
        gl.glDrawElements(GL.GL_LINES, getCurrentBatchSize() * DoubleBondBuffer.LINES_COUNT, GL.GL_UNSIGNED_INT, 0);
        clearBatch();
    }
    
}
