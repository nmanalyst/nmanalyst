package cz.visitlab.visualization.chart;

import cz.visitlab.visualization.gui.layout.RenderHook;
import cz.visitlab.visualization.gui.layout.DefaultCanvasLayout;
import cz.visitlab.visualization.gui.RenderArea;
import cz.visitlab.visualization.gui.RenderAreaEdge;
import cz.visitlab.visualization.gui.RenderState;
import cz.visitlab.visualization.gui.layout.IRenderHook;
import cz.visitlab.visualization.renderer.IRenderer;
import java.awt.Graphics2D;
import java.util.HashMap;
import lombok.NonNull;

/**
 * The layout that it suitable for all basic charts. It provides support for three render hooks (DOMAIN_AXIS_AREA,
 * RANGE_AXIS_AREA, DATA_AREA) enabling to render axes and data.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ChartLayout extends DefaultCanvasLayout {

    /**
     * The map of hooks areas corresponding to given hooks.
     */
    private HashMap<RenderHook, RenderArea> hookAreas = new HashMap<>();
    
//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ChartLayout}.
     */
    public ChartLayout() {
        this("Chart Layout");
    }

    /**
     * Constructs a new {@link ChartLayout} with a specific name.
     *
     * @param name the name of the layout
     */
    public ChartLayout(@NonNull String name) {
        super(name);

        // Defines the HORIZONTAL_TITLE_AREA hook.
        registerHook(RenderHook.HORIZONTAL_TITLE_AREA, (g2d, available, state) -> {
            RenderArea rangeRequired = getMinimumHookArea(RenderHook.RANGE_AXIS_AREA, g2d, state);
            RenderArea required = getMinimumHookArea(RenderHook.HORIZONTAL_TITLE_AREA, g2d, state);

            RenderArea hookArea = new RenderArea(available, required.height, RenderAreaEdge.TOP);
            hookArea.shrink(rangeRequired.width, RenderAreaEdge.LEFT);
            hookArea.ensureAtLeast(required.width, required.height);
            hookArea.shrink(10, RenderAreaEdge.RIGHT); // padding from right

            hookAreas.put(RenderHook.HORIZONTAL_TITLE_AREA, hookArea);
            return hookArea;
        });

        // Defines the DOMAIN_AXIS_AREA hook.
        registerHook(RenderHook.DOMAIN_AXIS_AREA, (g2d, available, state) -> {
            RenderArea rangeRequired = getMinimumHookArea(RenderHook.RANGE_AXIS_AREA, g2d, state);
            RenderArea domainRequired = getMinimumHookArea(RenderHook.DOMAIN_AXIS_AREA, g2d, state);
            RenderArea verticalTitle = getMinimumHookArea(RenderHook.VERTICAL_TITLE_AREA, g2d, state);

            RenderArea hookArea = new RenderArea(available, domainRequired.height, RenderAreaEdge.BOTTOM);
            hookArea.shrink(rangeRequired.width, RenderAreaEdge.LEFT);
            hookArea.shrink(verticalTitle.width, RenderAreaEdge.LEFT);
            hookArea.ensureAtLeast(domainRequired.width, domainRequired.height);
            hookArea.shrink(10, RenderAreaEdge.RIGHT); // padding from right

            hookAreas.put(RenderHook.DOMAIN_AXIS_AREA, hookArea);
            return hookArea;
        });

        // Defines the RANGE_AXIS_AREA hook.
        registerHook(RenderHook.RANGE_AXIS_AREA, (g2d, available, state) -> {
            RenderArea rangeRequired = getMinimumHookArea(RenderHook.RANGE_AXIS_AREA, g2d, state);
            RenderArea domainRequired = getMinimumHookArea(RenderHook.DOMAIN_AXIS_AREA, g2d, state);
            RenderArea horizontalTitle = getMinimumHookArea(RenderHook.HORIZONTAL_TITLE_AREA, g2d, state);

            RenderArea hookArea = new RenderArea(available, rangeRequired.width, RenderAreaEdge.LEFT);
            hookArea.shrink(domainRequired.height, RenderAreaEdge.BOTTOM);
            hookArea.shrink(horizontalTitle.height, RenderAreaEdge.TOP);
            hookArea.ensureAtLeast(rangeRequired.width, rangeRequired.height);
            
            hookAreas.put(RenderHook.RANGE_AXIS_AREA, hookArea);
            return hookArea;
        });

        // Defines the DATA_AREA hook.
        registerHook(RenderHook.DATA_AREA, (g2d, available, state) -> {
            if (getRenderers(RenderHook.DATA_AREA).isEmpty()) {
                return new RenderArea(0, 0, 0, 0); // returns empty area if there is no renderer registered
            }
            RenderArea rangeArea = getHookArea(RenderHook.RANGE_AXIS_AREA, g2d, available, state); // todo computed multiple times
            // rangeArea.shrink(getRequiredInsets(RenderHook.RANGE_AXIS_AREA));
            RenderArea domainArea = getHookArea(RenderHook.DOMAIN_AXIS_AREA, g2d, available, state); // todo computed multiple times
            //domainArea.shrink(getRequiredInsets(RenderHook.DOMAIN_AXIS_AREA));
            RenderArea hookArea = new RenderArea(
                    domainArea.getMinX(),
                    rangeArea.getMinY(),
                    domainArea.width,
                    rangeArea.height
            );
            hookAreas.put(RenderHook.DATA_AREA, hookArea);
            return hookArea;
        });

    }

//==============================================================================
// DefaultCanvasLayout
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * For {@link ChartLayout} the method assumes all axis renderers to be placed next to each other.
     */
    @Override
    protected RenderArea getMinimumHookArea(@NonNull IRenderHook hook, @NonNull Graphics2D g2d, @NonNull RenderState state) {
        // Custom implementation for DOMAIN_AXIS_AREA and RANGE_AXIS_AREA hooks.
        if ((hook == RenderHook.DOMAIN_AXIS_AREA || hook == RenderHook.RANGE_AXIS_AREA) && renderers.containsKey(hook)) {
            RenderArea area = new RenderArea(0, 0);
            for (IRenderer renderer : getReadyRenderers(hook)) {
                RenderArea required = renderer.getMinimumRequiredArea(g2d, state);
                if (hook == RenderHook.DOMAIN_AXIS_AREA) {
                    area.ensureAtLeast(required.width, required.height + area.height);
                } else {
                    area.ensureAtLeast(required.width + area.width, required.height);
                }
            }
            return area;
        } else {
            return super.getMinimumHookArea(hook, g2d, state);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * For {@link ChartLayout} the method assumes all axis renderers to be placed next to each other.
     */
    @Override
    protected RenderArea getRendererArea(IRenderer renderer, IRenderHook hook, Graphics2D g2d, RenderArea area, RenderState state) {
        // Custom implementation for DOMAIN_AXIS_AREA and RANGE_AXIS_AREA hooks.
        if ((hook == RenderHook.DOMAIN_AXIS_AREA || hook == RenderHook.RANGE_AXIS_AREA) && renderers.containsKey(hook)) {
            // TODO: this is O(n2) algorithm
            double shift = 0;
            for (IRenderer other : getReadyRenderers(hook)) {
                if (renderer != other) {
                    if (hook == RenderHook.DOMAIN_AXIS_AREA) {
                        shift += getRendererArea(other, hook, g2d, area, state).height;
                    } else {
                        shift += getRendererArea(other, hook, g2d, area, state).width;
                    }
                } else {
                    break;
                }
            }

            RenderArea hookArea = getHookArea(hook, g2d, area, state);
            RenderArea minimumArea = renderer.getMinimumRequiredArea(g2d, state);
            if (hook == RenderHook.DOMAIN_AXIS_AREA) {
                double height = hookArea.height / renderers.size(); // first assume equidistant splitting 
                return new RenderArea(hookArea.x, hookArea.y + shift, hookArea.width, height).ensureAtLeast(minimumArea);
            } else {
                double width = hookArea.width / renderers.size(); // first assume equidistant splitting 
                return new RenderArea(hookArea.x + shift, hookArea.y, width, hookArea.height).ensureAtLeast(minimumArea);
            }
        } else {
            return super.getRendererArea(renderer, hook, g2d, area, state);
        }
    }
    
    /**
     * Returns the area corresponding to given hook
     * 
     * @param hook hook of which area is to be returned
     * @return hook area of the given hook
     */
   public RenderArea getHookArea(RenderHook hook){
       return hookAreas.get(hook);
   }
}
