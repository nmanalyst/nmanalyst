package cz.visitlab.visualization.chart;

import cz.visitlab.visualization.axis.AxisType;
import cz.visitlab.visualization.editable.variables.EditableBoolean;
import cz.visitlab.visualization.gui.RenderArea;
import cz.visitlab.visualization.gui.RenderState;
import cz.visitlab.visualization.editable.variables.EditableInteger;
import cz.visitlab.visualization.gui.Cursor;
import cz.visitlab.visualization.gui.RenderAreaEdge;
import cz.visitlab.visualization.renderer.AbstractRenderer;
import cz.visitlab.visualization.renderer.axis.AxisTick;
import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.util.List;
import lombok.NonNull;

/**
 * The renderer responsible for rendering grid lines in various charts. The renderer is utilizing the precomputed ticks
 * stored in the passed {@link RenderSate}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class GridLinesRenderer extends AbstractRenderer {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The size of the grid lines.
     */
    protected EditableInteger size = new EditableInteger(1, "Line Size");
    /**
     * The flag determining whether the horizontal ticks will be visible.
     */
    protected EditableBoolean showHorizontal = new EditableBoolean(true, "Show Horizontal Ticks");
    /**
     * The flag determining whether the vertical ticks will be visible.
     */
    protected EditableBoolean showVertical = new EditableBoolean(true, "Show Vertical Ticks");
    /**
     * The flag determining whether the gridlines will be at the tick positions (false) or in between them (true).
     */
    protected EditableBoolean showInBetween = new EditableBoolean(false, "Show Lines Between Ticks");

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link GridLinesRenderer} with a default name.
     */
    public GridLinesRenderer() {
        super("Grid Lines");

        // Exposes all editable variables.
        exposeVariable(size);
        exposeVariable(showHorizontal);
        exposeVariable(showVertical);
        exposeVariable(showInBetween);
    }

//==============================================================================
// AbstractRenderer
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public void paint(@NonNull Graphics2D g2d, @NonNull RenderArea area, @NonNull RenderState state, @NonNull Cursor cursor) {
        g2d.setColor(color.get().toColor());
        g2d.setStroke(new BasicStroke(size.get()));

        if (showInBetween.get()) {
            g2d.draw(new RenderArea(area).shrink(1, RenderAreaEdge.BOTTOM).shrink(1, RenderAreaEdge.RIGHT)); // renders the border
        }
        // Horizontal lines (i.e., on vertical axis)
        if (showHorizontal.get()) {
            List<AxisTick> ticks = state.ticks.get(AxisType.VERTICAL);
            for (int i = 0; i < ticks.size(); i++) {
                AxisTick tick = ticks.get(i);
                int location = tick.getLocationInt();
                boolean canDraw = true;
                if (showInBetween.get()) {
                    if (i > 0) {
                        AxisTick previous = ticks.get(i - 1);
                        location = (int) ((tick.getLocation() + previous.getLocation()) / 2.0f);
                    } else {
                        canDraw = false;
                    }
                }
                if (canDraw) {
                    g2d.drawLine(
                            area.getMinXInt(),
                            location,
                            area.getMaxXInt(),
                            location
                    );
                }

            }
        }

        // Vertical lines (i.e., on horizontal axis)
        if (showVertical.get()) {
            List<AxisTick> ticks = state.ticks.get(AxisType.HORIZONTAL);
            for (int i = 0; i < ticks.size(); i++) {
                AxisTick tick = ticks.get(i);
                int location = tick.getLocationInt();
                boolean canDraw = true;
                if (showInBetween.get()) {
                    if (i > 0) {
                        AxisTick previous = ticks.get(i - 1);
                        location = (int) ((tick.getLocation() + previous.getLocation()) / 2.0f);
                    } else {
                        canDraw = false;
                    }
                }
                if (canDraw) {
                    g2d.drawLine(
                            location,
                            area.getMinYInt(),
                            location,
                            area.getMaxYInt()
                    );
                }
            }
        }
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Sets a flag determining whether the horizontal lines will be visible.
     *
     * @param value the flag value to set
     */
    public void showHorizontalLines(boolean value) {
        showHorizontal.set(value);
    }

    /**
     * Sets a flag determining whether the vertical lines will be visible.
     *
     * @param value the flag value to set
     */
    public void showVerticalLines(boolean value) {
        showVertical.set(value);
    }

    /**
     * Sets a flag determining whether the grid lines will be at the tick positions (false) or in between them (true).
     *
     * @param value the flag value to set
     */
    public void showLinesInBetweenTicks(boolean value) {
        showInBetween.set(value);
    }
}
