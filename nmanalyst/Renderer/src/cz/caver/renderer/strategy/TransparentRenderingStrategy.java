package cz.caver.renderer.strategy;

import com.jogamp.opengl.GL4;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface TransparentRenderingStrategy extends RenderingStrategy {
    
    void renderTransparent(GL4 gl, int backDepthTex);
    
    void renderTransparent(GL4 gl, int backDepthTex, int frontDepthTex);
    
}