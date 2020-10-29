package cz.caver.renderer.pipeline;

import cz.caver.renderer.renderable.Renderable;
import java.util.Collection;
import com.jogamp.opengl.GL2GL3;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface Pipeline {
    
    public enum Type {
        BASIC, DEPTH_PEELING
    }
    
    void init(GL2GL3 gl, int width, int height);
    
    void render(GL2GL3 gl, Framebuffer framebuffer, Collection<? extends Renderable> renderables);
    
    void reshape(GL2GL3 gl, int width, int height);
    
    void invalidate();
    
}
