package cz.caver.renderer.buffer;

import com.jogamp.common.nio.Buffers;
import com.jogamp.opengl.GL;
import java.util.List;
import javax.vecmath.Tuple3f;

/**
 * TODO remove
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class PointBuffer extends DefaultGeomBuffer {
    
    public PointBuffer(int capacity) {
        super(1, Buffers.newDirectFloatBuffer(3 * capacity), null, null);
    }
    
    public void updatePositions(List<? extends Tuple3f> positions) {
        if (positions.size() > getVerticesCount()) {
            throw new IllegalArgumentException("Positions count exceeds buffer size");
        }
        
        this.positions.clear();
        for (Tuple3f p : positions) {
            this.positions.put(p.x);
            this.positions.put(p.y);
            this.positions.put(p.z);
        }
        this.positions.rewind();
        
        gl.glBindBuffer(GL.GL_ARRAY_BUFFER, positionsVbo);
        gl.glBufferData(GL.GL_ARRAY_BUFFER,
                    this.positions.capacity() * Buffers.SIZEOF_FLOAT,
                    this.positions, GL.GL_DYNAMIC_DRAW);
    }
    
}
