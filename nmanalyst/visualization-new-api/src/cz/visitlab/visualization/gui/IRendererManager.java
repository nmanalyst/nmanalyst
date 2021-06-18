package cz.visitlab.visualization.gui;

import cz.visitlab.visualization.gui.layout.IRenderHook;
import cz.visitlab.visualization.renderer.IRenderer;

/**
 * A render manager can register/remove renderers to/from a particular {@link IRenderHook}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IRendererManager {

//==============================================================================
// Interface Methods
//==============================================================================
    /**
     * Registers a new renderer that will be used to render a part of visualization on a canvas.
     *
     * @param renderer the new renderer to be added
     * @param hook     the location on canvas where the renderer will be assigned
     */
    public void registerRenderer(IRenderer renderer, IRenderHook hook);

    /**
     * Removes a renderer from a hook so it will no longer be used for rendering.
     *
     * @param renderer the renderer to be removed
     * @param hook     the location on canvas from where the renderer will be removed
     */
    public void removeRenderer(IRenderer renderer, IRenderHook hook);

    /**
     * Removes all renderers from a hook so they will no longer be used for rendering.
     *
     * @param hook the location on canvas from where the renderer will be removed
     */
    public void removeRenderers(IRenderHook hook);
}
