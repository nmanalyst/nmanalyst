package cz.caver.renderer.buffer;

import com.caversoft.core.math.geometry.utilities.BasicShapesGenerator;

/**
 * Extension of <code>AbstractGeomBuffers</code> for sticks.
 */
public class StickBuffer extends BatchedGeomBuffer {

    /**
     * Constructor for initializing buffers for stick geometric object
     * @param divEps optimization factor (used for float comparing)
     * @param divSteps how many times perform subdivision
     * @param len length of sticks
     */
    public StickBuffer(int divSteps, float len, int batchSize) {
        super(batchSize);
        if (divSteps < 0) {
            throw new IllegalArgumentException("Parameter [divSteps] is negative or zero.");
        }
        if (len < 0f) {
            throw new IllegalArgumentException("Length of stick can't be negative.");
        }
        generateBatch(BasicShapesGenerator.createStick(divSteps, len));
    }
}
