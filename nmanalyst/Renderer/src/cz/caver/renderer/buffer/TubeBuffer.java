package cz.caver.renderer.buffer;

import com.caversoft.core.math.geometry.utilities.BasicShapesGenerator;

/**
 * Extension of <code>AbstractGeomBuffers</code> for tubes.
 */
public class TubeBuffer extends BatchedGeomBuffer {

    /**
     * Constructor for initializing buffers for tube geometric object
     * @param divEps optimization factor (used for float comparing)
     * @param divSteps how many times perform subdivision
     */
    public TubeBuffer(int divSteps, int BatchSize) {
        super(BatchSize);
        if (divSteps < 0) {
            throw new IllegalArgumentException("Parameter [divSteps] is negative or zero.");
        }
        generateBatch(BasicShapesGenerator.createCylinder(divSteps));
    }
}
