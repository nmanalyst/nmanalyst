package cz.caver.renderer.effect;

import java.util.HashMap;
import java.util.Map;
import com.jogamp.opengl.GL2GL3;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public abstract class GLState {
    
    public interface Factory {
        
        public GLState newState();
        
    }
    
    private static final Map<Class<?>, Factory> factories = new HashMap<>();
    
    static {
        GLCapabilityState.init();
    }
    
    public static void register(Class<?> clazz, Factory factory) {
        factories.put(clazz, factory);
    }
    
    public static GLState newState(Object state) {
        Factory factory = factories.get(state.getClass());
        if (factory == null) {
            throw new IllegalStateException("factory does not exist");
        }
        return factory.newState();
    }
    
    public abstract void set(GL2GL3 gl);
    
}
