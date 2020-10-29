package cz.caver.visualization.newAPI.gui.layout;

import cz.caver.visualization.newAPI.gui.ICanvasPainter;
import cz.caver.visualization.newAPI.gui.IRendererManager;
import cz.caver.visualization.newAPI.renderer.IRenderer;
import java.util.List;

/**
 * The common interface for all layout managers. A layout manager is responsible for assigning a correct place on a
 * canvas to each renderer.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface ILayoutManager extends ICanvasPainter, IRendererManager {

    /**
     * Returns a set of all registered renderers.
     *
     * @return registered renderers
     */
    public List<IRenderer> getRenderers();

    /**
     * Returns a set of renderers registered at a specific hook.
     *
     * @hook the hook for which the renderers are requested
     * @return registered renderers
     */
    public List<IRenderer> getRenderers(IRenderHook hook);

    /**
     * Returns a set of renderers that are registered at a specific hook and extend a specific class.
     *
     * @param hook  the hook for which the renderers are requested
     * @param clazz the class that the renderer has to extend
     *
     * @return registered renderers
     */
    public <T> List<T> getRenderers(IRenderHook hook, Class<? extends T> clazz);

    /**
     * Returns a set of renderers that extend a specific class.
     *
     * @param clazz the class that the renderer has to extend
     *
     * @return registered renderers
     */
    public <T> List<T> getRenderers(Class<? extends T> clazz);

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
