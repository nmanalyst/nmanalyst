package cz.caver.renderer.state;

import java.nio.IntBuffer;
import com.jogamp.opengl.GL2GL3;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class CullFaceState extends CapabilityState {
    
    private int mode;
    private int frontFace;

    public CullFaceState(GL2GL3 gl) {
        super("Face culling", gl, GL2GL3.GL_CULL_FACE);
        
        IntBuffer ibuf = IntBuffer.allocate(1);
        
        gl.glGetIntegerv(GL2GL3.GL_CULL_FACE_MODE, ibuf);
        mode = ibuf.get(0);
        gl.glGetIntegerv(GL2GL3.GL_FRONT_FACE, ibuf);
        frontFace = ibuf.get(0);
    }
    
    public CullFaceState(CullFaceState state) {
        super(state);
        mode = state.mode;
        frontFace = state.frontFace;
    }

    public int getMode() {
        return mode;
    }

    public int getFrontFace() {
        return frontFace;
    }
    
    public void set(GL2GL3 gl, CullFaceState state) {
        super.set(gl, state);
        if (mode != state.mode) {
            setMode(gl, state.mode);
        }
        if (frontFace != state.frontFace) {
            setFrontFace(gl, state.frontFace);
        }
    }
    
    public void setMode(GL2GL3 gl, int mode) {
        this.mode = mode;
        gl.glCullFace(mode);
    }

    public void setFrontFace(GL2GL3 gl, int frontFace) {
        this.frontFace = frontFace;
        gl.glFrontFace(frontFace);
    }

    @Override
    public int hashCode() {
        int hash = super.hashCode();
        hash = 71 * hash + this.mode;
        hash = 71 * hash + this.frontFace;
        return hash;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        if (!super.equals(obj)) {
            return false;
        }
        final CullFaceState other = (CullFaceState) obj;
        if (this.mode != other.mode) {
            return false;
        }
        if (this.frontFace != other.frontFace) {
            return false;
        }
        return true;
    }
    
    @Override
    public CullFaceState clone() {
        return (CullFaceState) super.clone();
    }
    
}
