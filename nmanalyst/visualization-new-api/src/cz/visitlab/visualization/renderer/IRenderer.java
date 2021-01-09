package cz.visitlab.visualization.renderer;

import cz.visitlab.visualization.gui.ICanvasPainter;
import cz.visitlab.visualization.gui.RenderArea;
import cz.visitlab.visualization.gui.RenderState;
import java.awt.Graphics2D;
import java.awt.Insets;

/**
 * The common interface for all renderers. A renderer is responsible for rendering a part of visualization (e.g., bars,
 * axes, legends, etc.) in a particular area of a canvas.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IRenderer extends ICanvasPainter {

//==============================================================================
// Interface Methods
//==============================================================================
    /**
     * Activates this renderer.
     */
    public void activate();

    /**
     * Deactivates this renderer.
     */
    public void deactivate();

    /**
     * Checks if the renderer is active.
     *
     * @return {@code true} if the renderer is active; {@code false} otherwise
     */
    public boolean isActive();

    /**
     * Checks if the renderer is ready to render the data.
     *
     * @return {@code true} if the renderer is ready; {@code false} otherwise
     */
    public boolean isReady();

    /**
     * This method is invoked when the renderer is being disposed / unregistered. The main purpose of this method is to
     * clear all possible memory links.
     */
    public void dispose();

    /**
     * Calculates required insets for the renderer.
     *
     * @return the required insets
     */
    public Insets getRequiredInsets();

    /**
     * Calculates the minimum required area for the renderer.
     *
     * @param g2d   the graphics device used to paint on the canvas
     * @param state the information about the current state of the canvas
     *
     * @return the minimum required area
     */
    public RenderArea getMinimumRequiredArea(Graphics2D g2d, RenderState state);
}
