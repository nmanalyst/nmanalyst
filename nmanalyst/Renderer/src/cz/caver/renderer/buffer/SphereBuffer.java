package cz.caver.renderer.buffer;

import com.caversoft.core.math.geometry.utilities.BasicShapesGenerator;

/**
 * Extension of {@link BatchedGeomBuffer} for spheres rendering.
 */
public class SphereBuffer extends BatchedGeomBuffer {

    /**
     * Constructor for initializing buffers for sphere geometric object.
     * 
     * @param divSteps how many times perform subdivision
     * @param batchSize batch size
     */
    public SphereBuffer(int divSteps, int batchSize) {
        super(batchSize);
        
        if (divSteps < 0) {
            throw new IllegalArgumentException("Parameter [divSteps] is negative or zero.");
        }

        generateBatch(BasicShapesGenerator.createUnitSphere(divSteps));
    }
    
}
