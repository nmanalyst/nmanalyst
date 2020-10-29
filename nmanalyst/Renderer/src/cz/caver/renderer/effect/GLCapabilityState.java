package cz.caver.renderer.effect;

import com.jogamp.opengl.GL2GL3;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class GLCapabilityState extends GLState {

    public static enum Type {
        
        BLEND(GL2GL3.GL_BLEND),
        CULL_FACE(GL2GL3.GL_CULL_FACE),
        DEPTH_TEST(GL2GL3.GL_DEPTH_TEST);

        private int glType;

        private Type(int glType) {
            this.glType = glType;
        }

        public int getGLType() {
            return glType;
        }

    }
    
    private Type type;
    private boolean enabled;
    
    public GLCapabilityState(Type type, boolean enabled) {
        this.type = type;
        this.enabled = enabled;
    }
    
    public static void init() {
        Factory factory = new Factory() {
            @Override
            public GLState newState() {
                throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
            }
        };
        // TODO:
        register(null, factory);
    }
    
    @Override
    public void set(GL2GL3 gl) {
        if (enabled) {
            gl.glEnable(type.getGLType());
        } else {
            gl.glDisable(type.getGLType());
        }
    }
    
}
