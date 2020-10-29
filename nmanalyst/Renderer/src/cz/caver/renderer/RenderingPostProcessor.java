package cz.caver.renderer;

import com.jogamp.opengl.GL2GL3;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface RenderingPostProcessor {
    
    void postProcess(GL2GL3 gl);
    
}
