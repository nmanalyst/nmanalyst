package cz.caver.visualization.newAPI.gui.layout;

import com.caversoft.core.utilities.CodeUtils;
import cz.caver.visualization.newAPI.gui.RenderArea;
import cz.caver.visualization.newAPI.gui.RenderState;
import cz.caver.visualization.newAPI.renderer.IRenderer;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.NonNull;
import com.caversoft.log.Log;
import cz.caver.visualization.newAPI.editable.EditableClassAdapter;
import cz.caver.visualization.newAPI.editable.IEditableEventListener;
import cz.caver.visualization.newAPI.editable.variables.IEditableVariable;
import cz.caver.visualization.newAPI.gui.Cursor;
import java.util.Collection;
import cz.caver.visualization.newAPI.editable.IEditableClass;
import cz.caver.visualization.newAPI.renderer.IDataRenderer;

/**
 * The default implementation of {@link ILayoutManager} that can be used as a base class for all layout managers.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class DefaultLayout extends EditableClassAdapter implements ILayoutManager, IEditableEventListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The default logger.
     */
    Log log = new Log(DefaultLayout.class);
    /**
     * The map of hooks and their corresponding area calculators. The order of the keys (i.e., hooks) will be preserved
     * during rendering.
     */
    LinkedHashMap<IRenderHook, IAreaCalculator> hooks = new LinkedHashMap<>();

    /**
     * The map of hooks and corresponding renderers that will be used to render parts of visualization on these places.
     */
    Map<IRenderHook, ArrayList<IRenderer>> renderers = new HashMap<>();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link DefaultLayout} with a specific name.
     *
     * @param name the name of the layout
     */
    public DefaultLayout(String name) {
        super(name);
    }
//==============================================================================
// Methods
//==============================================================================s

    /**
     * Registers a new render hook with a specific calculator. Note that the existing calculators are replaced.
     *
     * @param hook       the hook to register
     * @param calculator the are calculator
     */
    protected void registerHook(@NonNull IRenderHook hook, @NonNull IAreaCalculator calculator) {
        this.hooks.put(hook, calculator);

    }

    /**
     * Returns an area for a specified render hook. The area is calculated using a calculator that was registered with
     * the hook.
     *
     * @param hook  the hook for which the area is requested
     * @param g2d   the graphics device used to paint on the canvas
     * @param area  the available area for the painting
     * @param state the information about the current state of the canvas
     *
     * @return the area allocated for the render hook
     */
    protected RenderArea getHookArea(@NonNull IRenderHook hook, @NonNull Graphics2D g2d, @NonNull RenderArea area, @NonNull RenderState state) {
        return hooks.get(hook).calculate(g2d, area, state);
    }

    /**
     * Returns a clip area for a specified render hook. Having a separate hook area and clip areas allows for
     * overdrawing which may be useful in.
     *
     * @param hook  the hook for which the area is requested
     * @param g2d   the graphics device used to paint on the canvas
     * @param area  the available area for the painting
     * @param state the information about the current state of the canvas
     *
     * @return the area allocated for the render hook
     */
    protected RenderArea getHookClipArea(@NonNull IRenderHook hook, @NonNull Graphics2D g2d, @NonNull RenderArea area, @NonNull RenderState state) {
        return getHookArea(hook, g2d, area, state).enlarge(getRequiredInsets(hook));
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
    protected RenderArea getMinimumHookArea(@NonNull IRenderHook hook, Graphics2D g2d, RenderState state) {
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
    public List<IRenderer> getRenderers() {
        List<IRenderer> list = new ArrayList<>();
        renderers.values().forEach(l -> {
            list.addAll(l);
        });
        return list;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<IRenderer> getRenderers(@NonNull IRenderHook hook) {
        if (renderers.containsKey(hook)) {
            return renderers.get(hook);
        }
        return new ArrayList<>();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T> List<T> getRenderers(@NonNull IRenderHook hook, @NonNull Class<? extends T> clazz) {
        List<T> list = new ArrayList<>();
        getRenderers(hook).stream()
                .filter(r -> (clazz.isInstance(r)))
                .forEach(r -> {
                    list.add(clazz.cast(r));
                });
        return list;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T> List<T> getRenderers(Class<? extends T> clazz) {
        List<T> list = new ArrayList<>();
        getRenderers().stream()
                .filter(r -> (clazz.isInstance(r)))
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
    public void onEditableVariablesModified(IEditableClass editable, Collection<IEditableVariable<?>> variables) {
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
        hooks.keySet().stream()
                .filter(hook -> {
                    return renderers.containsKey(hook);
                })
                .forEach(hook -> {
                    renderers.get(hook).stream()
                            .filter(renderer -> {
                                boolean render = renderer.isActive();
                                if (renderer instanceof IDataRenderer) {
                                    render &= !((IDataRenderer<?>) renderer).getView().isEmpty();
                                }
                                return render;
                            })
                            .forEach(renderer -> {
                                g2d.setClip(getHookClipArea(hook, g2d, area, state));
                                renderer.paint(g2d, getHookArea(hook, g2d, area, state), state, cursor);
                            });
                });
    }

//==============================================================================
// IRendererManager
//==============================================================================
    /**
     * {@inheritDoc }
     */
    @Override
    public void registerRenderer(@NonNull IRenderer renderer, @NonNull IRenderHook hook) {
        if (!hooks.containsKey(hook)) {
            throw new IllegalStateException("The specified hook (" + hook + ") is not registered with this layout.");
        }
        CodeUtils.addToMapOfArrayLists(renderers, hook, renderer);
        renderer.registerListener(this);
    }

    /**
     * {@inheritDoc }
     */
    @Override
    public void removeRenderer(@NonNull IRenderer renderer, @NonNull IRenderHook hook) {
        if (renderers.containsKey(hook)) {
            renderers.get(hook).remove(renderer);
            renderer.removeListener(this);
            unlinkExposedVariables(renderer); // clears the possible links to avoid memory leakes
        }
    }

    /**
     * {@inheritDoc }
     */
    @Override
    public void removeRenderers(IRenderHook hook) {
        if (renderers.containsKey(hook)) {
            for (IRenderer renderer : renderers.get(hook)) {
                renderer.removeListener(this);
                unlinkExposedVariables(renderer); // clears the possible links to avoid memory leakes
            }
            renderers.get(hook).clear();
        }
    }

    /**
     * A helper method that unlinks all variables exposed withing a renderer.
     *
     * @param renderer the renderer whole exposed variables will be unlinked
     */
    private void unlinkExposedVariables(IRenderer renderer) {
        for (IEditableVariable<?> variable : renderer.getExposedVariables()) {
            variable.unlinkAll();
        }
    }
}
