package cz.visitlab.visualization.gui.layout;

import cz.visitlab.visualization.gui.ICanvasPainter;
import cz.visitlab.visualization.gui.IRendererManager;
import cz.visitlab.visualization.renderer.IRenderer;
import java.util.List;
import java.util.Set;

/**
 * The common interface for all canvas layouts. A canvas layout is responsible for assigning a correct place on a canvas
 * to each renderer.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface ICanvasLayout extends IRendererManager, ICanvasPainter {

//==============================================================================
// Interface Methods
//==============================================================================
    /**
     * This method should be invoked when the canvas panel changes its size. The method clears the cached hook areas.
     */
    public void resize();

    /**
     * Returns all available hooks.
     *
     * @return the available hooks
     */
    public Set<IRenderHook> getHooks();

    /**
     * Returns all registered renderers.
     *
     * @return the registered renderers
     */
    public List<IRenderer> getRenderers();

    /**
     * Returns all registered renderers that are currently ready to render.
     *
     * @return the registered renderers that are currently ready to render
     */
    public List<IRenderer> getReadyRenderers();

    /**
     * Returns renderers registered at a specific hook.
     *
     * @param hook the hook for which the renderers are requested
     *
     * @return the registered renderers
     */
    public List<IRenderer> getRenderers(IRenderHook hook);

    /**
     * Returns renderers registered at a specific hook that are currently ready to render.
     *
     * @param hook the hook for which the renderers are requested
     *
     * @return the registered renderers that are currently ready to render
     */
    public List<IRenderer> getReadyRenderers(IRenderHook hook);

    /**
     * Returns renderers that extend a specific class.
     *
     * @param <T>   the type of requested renderers
     * @param clazz the class that the renderer has to extend
     *
     * @return the registered renderers
     */
    public <T> List<T> getRenderers(Class<? extends T> clazz);

    /**
     * Returns renderers that are registered at a specific hook and extend a specific class.
     *
     * @param <T>   the type of requested renderers
     * @param hook  the hook for which the renderers are requested
     * @param clazz the class that the renderer has to extend
     *
     * @return the registered renderers
     */
    public <T> List<T> getRenderers(IRenderHook hook, Class<? extends T> clazz);

    /**
     * Determines the size of the area for rendering based on the size of the canvas and requested insets.
     *
     * @param size   the canvas size
     * @param insets the requested insets
     *
     * @return the area
     */
    //public Rectangle2D getAvailableArea(Dimension size, Insets insets);
}
