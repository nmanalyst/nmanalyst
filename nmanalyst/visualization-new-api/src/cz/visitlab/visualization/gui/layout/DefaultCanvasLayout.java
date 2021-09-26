package cz.visitlab.visualization.gui.layout;

import cz.visitlab.visualization.gui.RenderArea;
import cz.visitlab.visualization.gui.RenderState;
import cz.visitlab.visualization.renderer.IRenderer;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import lombok.NonNull;
import com.caversoft.log.Log;
import cz.visitlab.core.collections.CollectionUtils;
import cz.visitlab.visualization.editable.EditableComponentAdapter;
import cz.visitlab.visualization.editable.IEditableEventListener;
import cz.visitlab.visualization.editable.variables.IEditableVariable;
import java.util.Collection;
import cz.visitlab.visualization.gui.CanvasPanel;
import cz.visitlab.visualization.gui.Cursor;
import java.awt.Rectangle;
import java.util.Set;
import cz.visitlab.visualization.editable.IEditableComponent;

/**
 * The default implementation of {@link ICanvasLayout} that can be used as a base class for all layout managers.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class DefaultCanvasLayout extends EditableComponentAdapter implements ICanvasLayout, IEditableEventListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The default logger.
     */
    protected final Log log = new Log(DefaultCanvasLayout.class);
    /**
     * The map of hooks and their corresponding area calculators. The order of the keys (i.e., hooks) will be preserved
     * during rendering.
     */
    protected final LinkedHashMap<IRenderHook, IHookAreaCalculator> calculators = new LinkedHashMap<>();
    /**
     * The map of hooks and corresponding renderers that will be used to render parts of visualization on these places.
     */
    protected final HashMap<IRenderHook, ArrayList<IRenderer>> renderers = new HashMap<>();
    /**
     * The map of hook areas corresponding to individual hooks.
     */
    protected final HashMap<IRenderHook, RenderArea> hookAreas = new HashMap<>();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AbstractLayout} with a specific name.
     *
     * @param name the name of the layout
     */
    public DefaultCanvasLayout(@NonNull String name) {
        super(name);
    }
//==============================================================================
// Methods
//==============================================================================s

    /**
     * {@inheritDoc}
     */
    @Override
    public void resize() {
        hookAreas.clear();
    }

    /**
     * Registers a new render hook with a specific calculator. Note that the existing calculators are replaced.
     *
     * @param hook       the hook to register
     * @param calculator the are calculator
     */
    protected void registerHook(@NonNull IRenderHook hook, @NonNull IHookAreaCalculator calculator) {
        this.calculators.put(hook, calculator);
    }

    /**
     * Returns an area for a specified render hook. The area is calculated using {@link IHookAreaCalculator} that was
     * registered with the hook.
     *
     * @param hook  the hook for which the area is requested
     * @param g2d   the graphics device used to paint on the canvas
     * @param area  the overall area available for the painting (i.e., area for all hooks)
     * @param state the information about the current state of the canvas
     *
     * @return the area allocated for the render hook
     */
    protected RenderArea getHookArea(@NonNull IRenderHook hook, @NonNull Graphics2D g2d, @NonNull RenderArea area, @NonNull RenderState state) {
        if (!hookAreas.containsKey(hook)) {
            // computes area if not available
            RenderArea hookArea = calculators.get(hook).calculate(g2d, area, state);
            hookAreas.put(hook, hookArea);
        }
        return hookAreas.get(hook);
    }

    /**
     * Returns the area corresponding to given hook
     *
     * @param hook hook of which area is to be returned
     *
     * @return hook area of the given hook
     */
    public RenderArea getHookArea(RenderHook hook) {
        return hookAreas.get(hook);
    }

    /**
     * Returns an area available for a specified renderer.The default implementation returns the area available to the
     * hook as in most of the cases we want to fill the whole hook.
     *
     * @param renderer the renderer for which the are si requested
     * @param hook     the hook for which the area is requested
     * @param g2d      the graphics device used to paint on the canvas
     * @param area     the overall area available for the painting (i.e., area for all hooks)
     * @param state    the information about the current state of the canvas
     *
     * @return the area allocated for the render hook
     */
    protected RenderArea getRendererArea(@NonNull IRenderer renderer, @NonNull IRenderHook hook, @NonNull Graphics2D g2d, @NonNull RenderArea area, @NonNull RenderState state) {
        return getHookArea(hook, g2d, area, state);
    }

    /**
     * Returns a clip area for a specified render hook. Having a separate hook area and clip areas allows for
     * overdrawing.
     * <p>
     * TODO: remove if we do not utilize it
     *
     * @param hook  the hook for which the area is requested
     * @param g2d   the graphics device used to paint on the canvas
     * @param area  the available area for the painting
     * @param state the information about the current state of the canvas
     *
     * @return the area allocated for the render hook
     */
    protected RenderArea getHookClipArea(@NonNull IRenderHook hook, @NonNull Graphics2D g2d, @NonNull RenderArea area, @NonNull RenderState state) {
        RenderArea result = new RenderArea(getHookArea(hook, g2d, area, state));
        return result.enlarge(getRequiredInsets(hook));
    }

    /**
     * Returns a minimum area that is required by all renderers registered at a specific render hook.
     *
     * @param hook  the hook for which the minimum required area is requested
     * @param g2d   the graphics device used to paint on the canvas
     * @param state the information about the current state of the canvas
     *
     * @return the minimum required area
     */
    protected RenderArea getMinimumHookArea(@NonNull IRenderHook hook, @NonNull Graphics2D g2d, @NonNull RenderState state) {
        RenderArea area = new RenderArea(0, 0);
        if (renderers.containsKey(hook)) {
            for (IRenderer renderer : renderers.get(hook)) {
                if (renderer.isActive()) {
                    RenderArea required = renderer.getMinimumRequiredArea(g2d, state);
                    area.ensureAtLeast(required.width, required.height);
                }
            }
        }
        return area;
    }

    /**
     * Computes the aggregated required insets from all renders registered at a specified hook.
     *
     * @param hook the hook for which the insets will be computed
     *
     * @return the required insets
     */
    protected Insets getRequiredInsets(@NonNull IRenderHook hook) {
        Insets maximum = new Insets(0, 0, 0, 0);
        if (renderers.containsKey(hook)) {
            for (IRenderer renderer : renderers.get(hook)) {
                if (renderer.isActive()) {
                    Insets insets = renderer.getRequiredInsets();
                    maximum.top = Math.max(maximum.top, insets.top);
                    maximum.left = Math.max(maximum.left, insets.left);
                    maximum.bottom = Math.max(maximum.bottom, insets.bottom);
                    maximum.right = Math.max(maximum.right, insets.right);
                }
            }
        }

        return maximum;
    }

//==============================================================================
// ILayoutManager
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public Set<IRenderHook> getHooks() {
        return calculators.keySet();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<IRenderer> getRenderers() {
        return getRenderers_impl(null, IRenderer.class, false);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<IRenderer> getReadyRenderers() {
        return getRenderers_impl(null, IRenderer.class, true);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<IRenderer> getRenderers(@NonNull IRenderHook hook) {
        return getRenderers_impl(hook, IRenderer.class, false);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<IRenderer> getReadyRenderers(@NonNull IRenderHook hook) {
        return getRenderers_impl(hook, IRenderer.class, true);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T> List<T> getRenderers(@NonNull Class< ? extends T> clazz) {
        return getRenderers_impl(null, clazz, false);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T> List<T> getRenderers(@NonNull IRenderHook hook, @NonNull Class<? extends T> clazz) {
        return getRenderers_impl(hook, clazz, false);
    }

    /**
     * The actual implementation for all getRenderers* methods.
     *
     * @param <T>       the type of requested renderers
     * @param hook      the hook for which the renderers are requested
     * @param clazz     the class that the renderer has to extend
     * @param readyOnly if {@code true} only currently ready renderers will be returned
     *
     * @return the requested renderers
     */
    private <T> List<T> getRenderers_impl(IRenderHook hook, @NonNull Class<? extends T> clazz, boolean readyOnly) {
        List<IRenderer> all = new ArrayList<>();
        List<T> list = new ArrayList<>();
        if (hook != null) {
            all = renderers.get(hook);
        } else {
            renderers.values().forEach(all::addAll);
        }
        all.stream()
                .filter(r -> (clazz.isInstance(r)) && (!readyOnly || r.isReady()))
                .forEach(r -> {
                    list.add(clazz.cast(r));
                });

        return list;
    }

//==============================================================================
// IRendererEventListener
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public void onEditableVariablesModified(@NonNull IEditableComponent editable,
            @NonNull Collection<IEditableVariable<?>> variables
    ) {
        // TODO
    }

//==============================================================================
// IEditableClass 
//==============================================================================   
    /**
     * {@inheritDoc}
     */
    @Override
    public String getName() {
        throw new UnsupportedOperationException("Not supported yet.");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Collection<IEditableVariable<?>> getExposedVariables() {
        throw new UnsupportedOperationException("Not supported yet.");
    }

//==============================================================================
// ICanvasPainter
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The method iterates over the registered render hooks and uses their respective renderers to paint the
     * visualization.
     */
    @Override
    public void paint(@NonNull Graphics2D g2d, @NonNull RenderArea area, @NonNull RenderState state, @NonNull Cursor cursor) {
        calculators.keySet().stream()
                .filter(hook -> {
                    return renderers.containsKey(hook);
                })
                .forEach(hook -> {
                    getReadyRenderers(hook).stream()
                            .forEach(renderer -> {
                                Rectangle originalClip = g2d.getClipBounds();
                                RenderArea clip = new RenderArea(originalClip);
                                RenderArea rendererArea = getRendererArea(renderer, hook, g2d, area, state);
                                clip.intersect(clip);
                                clip.enlarge(new Insets(0 /*top*/, 1 /*left*/, 1 /*bottom*/, 0 /*right*/));
                                g2d.setClip(clip); // TODO replace by RendererClipArea?
                                renderer.paint(g2d, rendererArea, state, cursor);
                                g2d.setClip(originalClip);
                            });
                });
    }

//==============================================================================
// IRendererManager
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * Note that in most cases this method should not be called directly, but you should use
     * {@link CanvasPanel#registerRenderer(IRenderer, IRenderHook)} instead.
     */
    @Override
    public void registerRenderer(@NonNull IRenderer renderer, @NonNull IRenderHook hook) {
        if (!calculators.containsKey(hook)) {
            throw new IllegalStateException("The specified hook (" + hook + ") is not supported by this layout.");
        }
        CollectionUtils.addToMapOfArrayLists(renderers, hook, renderer);
        renderer.registerListener(this);
    }

    /**
     * {@inheritDoc}
     * <p>
     * Note that in most cases this method should not be called directly, but you should use
     * {@link CanvasPanel#removeRenderer(IRenderer, IRenderHook)} instead.
     */
    @Override
    public void removeRenderer(@NonNull IRenderer renderer, @NonNull IRenderHook hook) {
        if (renderers.containsKey(hook)) {
            renderers.get(hook).remove(renderer);
            renderer.removeListener(this);
            renderer.dispose(); // clears the possible links to avoid memory leakes
        }
    }

    /**
     * {@inheritDoc} Note that in most cases this method should not be called directly, but you should use
     * {@link CanvasPanel#removeRenderers()} instead.
     */
    @Override
    public void removeRenderers(IRenderHook hook) {
        if (renderers.containsKey(hook)) {
            for (IRenderer renderer : renderers.get(hook)) {
                renderer.removeListener(this);
                renderer.dispose(); // clears the possible links to avoid memory leakes
            }
            renderers.get(hook).clear();
        }
    }
}
