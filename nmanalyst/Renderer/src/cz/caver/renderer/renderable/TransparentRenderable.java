package cz.caver.renderer.renderable;

import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GL4;

/**
 * TODO
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface TransparentRenderable extends Renderable {
    
    /**
     * Render only opaque strategies.
     * 
     * @param gl GL
     */
    void renderOpaque(GL2GL3 gl);
    
    /**
     * Render only transparent strategies. The method will be called twice with
     * <c>fogPass<c> set to <c>true<c> and then to <c>false<c>. This enables
     * rendering of transparent objects that should not receive fog.
     * 
     * @param gl GL
     * @param backDepthTex depth texture of opaque background
     * @param fogPass whether fog will be applied to objects rendered in this
     * pass or not
     */
    void renderTransparent(GL4 gl, int backDepthTex, boolean fogPass);
    
    /**
     * Render only transparent strategies with depth peeling.
     * 
     * @param gl GL 
     * @param backDepthTex depth texture of opaque background
     * @param frontDepthTex depth texture of current transparent front layer
     */
    void renderTransparent(GL4 gl, int backDepthTex, int frontDepthTex);
    
}