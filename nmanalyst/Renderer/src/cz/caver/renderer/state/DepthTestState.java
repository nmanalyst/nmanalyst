package cz.caver.renderer.state;

import com.jogamp.opengl.GL2GL3;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class DepthTestState extends CapabilityState {

    private int function;
    
    public DepthTestState(GL2GL3 gl) {
        super("Depth testing", gl, GL2GL3.GL_DEPTH_TEST);
    }

    public DepthTestState(DepthTestState state) {
        super(state);
    }

    public int getFunc() {
        return function;
    }
    
    public void setFunc(GL2GL3 gl, int function) {
        this.function = function;
        gl.glDepthFunc(function);
    }
    
    public void set(GL2GL3 gl, DepthTestState state) {
        super.set(gl, state);
        if (function != state.function) {
            setFunc(gl, state.function);
        }
    }
    
    @Override
    public DepthTestState clone() {
        return (DepthTestState) super.clone();
    }
    
}
