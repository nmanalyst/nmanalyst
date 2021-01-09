package cz.visitlab.visualization.gui.layout;

import cz.visitlab.visualization.gui.RenderArea;
import cz.visitlab.visualization.gui.RenderState;
import java.awt.Graphics2D;

/**
 * Represents a function that can calculate a render area. The primary use case for this function is the definition of
 * render hooks.
 * <p>
 * This is a functional interface whose functional method is {@link #calculate}.
 */
@FunctionalInterface
public interface IHookAreaCalculator {

    /**
     * Calculates a render area from the given arguments.
     *
     * @param g2d   the graphics device used to paint on the canvas
     * @param area  the overall area available for the painting (i.e., area for all hooks)
     * @param state the information about the current state of the canvas
     *
     * @return the calculated area
     */
    RenderArea calculate(Graphics2D g2d, RenderArea area, RenderState state);
}
