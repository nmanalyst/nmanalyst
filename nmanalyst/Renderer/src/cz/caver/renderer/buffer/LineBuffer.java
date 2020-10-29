package cz.caver.renderer.buffer;

import com.caversoft.core.math.geometry.utilities.BasicShapesGenerator;

/**
 * Extension of <code>AbstractGeomBuffers</code> for lines.
 */
public class LineBuffer extends BatchedGeomBuffer {

    /**
     * Constructor for initializing buffers for line geometric object
     * @param len length of lines
     */
    public LineBuffer(int batchSize) {
        super(batchSize);
        generateBatch(BasicShapesGenerator.createLine());
    }
    
}
