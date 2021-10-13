package cz.visitlab.visualization.gui;

import cz.visitlab.visualization.axis.AxisType;
import cz.visitlab.visualization.renderer.IRenderer;
import cz.visitlab.visualization.renderer.axis.AxisTick;
import cz.visitlab.visualization.renderer.shape.AbstractVisualMark;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The class that records information about the state of a canvas during the drawing process.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class RenderState {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The map of precomputed axis ticks.
     */
    public Map<AxisType, List<AxisTick>> ticks = new HashMap<>();
    /**
     * The collection of rendered data item marks.
     */
    public List<AbstractVisualMark> marks = new ArrayList<>();
    /**
     * The custom information stored by various renderers.
     */
    public Map<Class<? extends IRenderer>, Object> custom = new HashMap<>();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link RenderState} and fills the state variables with default values.
     */
    public RenderState() {
        ticks.put(AxisType.VERTICAL, new ArrayList<>());
        ticks.put(AxisType.HORIZONTAL, new ArrayList<>());
        ticks.put(AxisType.CIRCULAR, new ArrayList<>());
    }

}
