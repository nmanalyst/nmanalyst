package cz.caver.visualization.newAPI.renderer;

import cz.caver.visualization.newAPI.gui.ICanvasPainter;
import cz.caver.visualization.newAPI.gui.RenderArea;
import cz.caver.visualization.newAPI.gui.RenderState;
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
