package cz.caver.renderer;

import cz.caver.renderer.state.RenderState;
import com.jogamp.opengl.GL2GL3;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@ServiceProvider(service = RenderStateManager.class)
public class RenderStateManager {
    
    private RenderState state;
    private RenderState defaultState;
    
    private static RenderStateManager instance;
    
    public static RenderStateManager getInstance() {
        if (instance == null) {
            instance = Lookup.getDefault().lookup(RenderStateManager.class);
        }
        return instance;
    }
    
    public void init(RenderState defaultState) {
        this.defaultState = defaultState;
        state = new RenderState(defaultState);
    }
    
    public RenderState getRenderState() {
        return state;
    }
    
    public RenderState beginRender(GL2GL3 gl) {
        state.pushAllStates();
        state.set(gl, defaultState);
        return state;
    }
    
    public void endRender(GL2GL3 gl) {
        state.popAllStates(gl);
    }
    
}
