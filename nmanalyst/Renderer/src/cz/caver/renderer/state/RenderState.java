package cz.caver.renderer.state;

import java.util.ArrayDeque;
import java.util.Deque;
import com.jogamp.opengl.GL2GL3;

/**
 * {@code RenderState} encapsulates OpenGL states that can be changed by
 * rendering strategies.
 * 
 * The class implements a state stack in order to ensure that after a strategy
 * finishes its rendering the state of OpenGL will be reverted to previous its
 * state.
 * Currently these OpenGL states are tracked:
 * <ul>
 *   <li>blending</li>
 *   <li>face culling</li>
 *   <li>depth testing</li>
 * </ul>
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class RenderState implements Cloneable {
    
    private BlendState blend;
    private CullFaceState cullFace;
    private DepthTestState depthTest;
    private ClipDistanceState clipDistance;
    
    private Deque<GLState> states = new ArrayDeque<>();
    
    public RenderState(GL2GL3 gl) {
        blend = new BlendState(gl);
        cullFace = new CullFaceState(gl);
        depthTest = new DepthTestState(gl);
        clipDistance = new ClipDistanceState(gl);
    }
    
    public RenderState(RenderState state) {
        blend = state.blend.clone();
        cullFace = state.cullFace.clone();
        depthTest = state.depthTest.clone();
        clipDistance = state.clipDistance.clone();
    }

    public BlendState getBlend() {
        return blend;
    }

    public CullFaceState getCullFace() {
        return cullFace;
    }

    public DepthTestState getDepthTest() {
        return depthTest;
    }

    public ClipDistanceState getClipDistance() {
        return clipDistance;
    }
    
    public boolean isBlendEnabled() {
        return blend.isEnabled();
    }
    
    public BlendState setBlendEnabled(GL2GL3 gl, boolean enabled) {
        blend.setEnabled(gl, enabled);
        return blend;
    }

    public boolean isCullFaceEnabled() {
        return cullFace.isEnabled();
    }
    
    public CullFaceState setCullFaceEnabled(GL2GL3 gl, boolean enabled) {
        cullFace.setEnabled(gl, enabled);
        return cullFace;
    }

    public boolean isDepthTestEnabled() {
        return depthTest.isEnabled();
    }
    
    public DepthTestState setDepthTestEnabled(GL2GL3 gl, boolean enabled) {
        depthTest.setEnabled(gl, enabled);
        return depthTest;
    }
    
    public boolean isClipDistanceEnabled(int index) {
        return clipDistance.isEnabled(index);
    }
    
    public ClipDistanceState setClipDistanceEnabled(GL2GL3 gl, int index, boolean enabled) {
        clipDistance.setEnabled(gl, index, enabled);
        return clipDistance;
    }
    
    public void pushBlendState() {
        states.push(blend.clone());
    }
    
    public void popBlendState(GL2GL3 gl) {
        blend.set(gl, (BlendState) states.pop());
    }
    
    public void pushCullFaceState() {
        states.push(cullFace.clone());
    }
    
    public void popCullFaceState(GL2GL3 gl) {
        cullFace.set(gl, (CullFaceState) states.pop());
    }
    
    public void pushDepthTestState() {
        states.push(depthTest.clone());
    }
    
    public void popDepthTestState(GL2GL3 gl) {
        depthTest.set(gl, (DepthTestState) states.pop());
    }
    
    public void pushClipDistanceState() {
        states.push(clipDistance.clone());
    }
    
    public void popClipDistanceState(GL2GL3 gl) {
        clipDistance.set(gl, (ClipDistanceState) states.pop());
    }
    
    public void pushAllStates() {
        pushBlendState();
        pushCullFaceState();
        pushDepthTestState();
        pushClipDistanceState();
    }
    
    public void popAllStates(GL2GL3 gl) {
        popClipDistanceState(gl);
        popDepthTestState(gl);
        popCullFaceState(gl);
        popBlendState(gl);
    }
    
    public void set(GL2GL3 gl, RenderState state) {
        blend.set(gl, state.blend);
        cullFace.set(gl, state.cullFace);
        depthTest.set(gl, state.depthTest);
        clipDistance.set(gl, state.clipDistance);
    }
    
}
