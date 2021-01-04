package cz.visitlab.visualization.chart;

import cz.visitlab.visualization.gui.layout.RenderHook;
import cz.visitlab.visualization.gui.layout.DefaultCanvasLayout;
import cz.visitlab.visualization.gui.RenderArea;
import cz.visitlab.visualization.gui.RenderAreaEdge;
import lombok.NonNull;

/**
 * The layout that it suitable for all basic charts. It provides support for three render hooks (DOMAIN_AXIS_AREA,
 * RANGE_AXIS_AREA, DATA_AREA) enabling to render axes and data.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ChartLayout extends DefaultCanvasLayout {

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

        // Defines the RANGE_AXIS_AREA hook.
        registerHook(RenderHook.RANGE_AXIS_AREA, (g2d, available, state) -> {
            RenderArea rangeRequired = getMinimumHookArea(RenderHook.RANGE_AXIS_AREA, g2d, state);
            RenderArea domainRequired = getMinimumHookArea(RenderHook.DOMAIN_AXIS_AREA, g2d, state);

            RenderArea hookArea = new RenderArea(available, rangeRequired.width, RenderAreaEdge.LEFT);
            hookArea.shrink(domainRequired.height, RenderAreaEdge.BOTTOM);
            hookArea.ensureAtLeast(rangeRequired.width, rangeRequired.height);

            return hookArea;
        });

        // Defines the DOMAIN_AXIS_AREA hook.
        registerHook(RenderHook.DOMAIN_AXIS_AREA, (g2d, available, state) -> {
            RenderArea rangeRequired = getMinimumHookArea(RenderHook.RANGE_AXIS_AREA, g2d, state);
            RenderArea domainRequired = getMinimumHookArea(RenderHook.DOMAIN_AXIS_AREA, g2d, state);

            RenderArea hookArea = new RenderArea(available, domainRequired.height, RenderAreaEdge.BOTTOM);
            hookArea.shrink(rangeRequired.width, RenderAreaEdge.LEFT);
            hookArea.ensureAtLeast(domainRequired.width, domainRequired.height);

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
            return hookArea;
        });
    }

}
