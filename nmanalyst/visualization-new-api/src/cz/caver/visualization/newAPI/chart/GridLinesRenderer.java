package cz.caver.visualization.newAPI.chart;

import com.caversoft.color.Color;
import cz.caver.visualization.newAPI.axis.AxisType;
import cz.caver.visualization.newAPI.gui.RenderArea;
import cz.caver.visualization.newAPI.gui.RenderState;
import cz.caver.visualization.newAPI.editable.variables.EditableColor;
import cz.caver.visualization.newAPI.editable.variables.EditableInteger;
import cz.caver.visualization.newAPI.gui.Cursor;
import cz.caver.visualization.newAPI.renderer.AbstractRenderer;
import java.awt.BasicStroke;
import java.awt.Graphics2D;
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
     * The color of the grid lines.
     */
    protected EditableColor color = new EditableColor(Color.GRAY);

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
        exposeVariable(color);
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

        state.ticks.get(AxisType.VERTICAL).forEach(tick -> {
            g2d.drawLine(
                    area.getMinXInt(),
                    tick.getLocationInt(),
                    area.getMaxXInt(),
                    tick.getLocationInt()
            );
        });

        state.ticks.get(AxisType.HORIZONTAL).forEach(tick -> {
            g2d.drawLine(
                    tick.getLocationInt(),
                    area.getMinYInt(),
                    tick.getLocationInt(),
                    area.getMaxYInt()
            );
        });
    }
}
