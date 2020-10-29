package cz.caver.renderer.state;

import com.jogamp.opengl.GL2GL3;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class ClipDistanceState extends IndexedCapabilityState {

    public ClipDistanceState(GL2GL3 gl) {
        super("Clip distance", gl, GL2GL3.GL_CLIP_DISTANCE0, getMaxClipDistances(gl));
    }

    public ClipDistanceState(IndexedCapabilityState state) {
        super(state);
    }
    
    public static int getMaxClipDistances(GL2GL3 gl) {
        int[] data = new int[1];
        gl.glGetIntegerv(GL2GL3.GL_MAX_CLIP_DISTANCES, data, 0);
        
        return data[0];
    }
    
    @Override
    public ClipDistanceState clone() {
        return (ClipDistanceState) super.clone();
    }
    
}
