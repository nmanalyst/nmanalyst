package cz.caver.renderer.renderable;

import com.jogamp.opengl.GL4;

/**
 * Abstract class implementing default fog behavior of transparent renderable.
 * By default, fog is applied to them.
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public abstract class DefaultTransparentRenderable implements TransparentRenderable {

    /**
     * Render only transparent strategies. All objects will be rendered with fog
     * applied to them by default. To change behavior, method can be overridden.
     */
    @Override
    public void renderTransparent(GL4 gl, int backDepthTex, boolean fogPass) {
        // fog will be applied to all objects by default
        if (fogPass) {
            renderTransparent(gl, backDepthTex);
        }
    }
    
    /**
     * Renders only transparent strategies. Fog will be applied to objects.
     * 
     * @param gl GL
     * @param backDepthTex depth texture of opaque background
     */
    public abstract void renderTransparent(GL4 gl, int backDepthTex);
    
}
