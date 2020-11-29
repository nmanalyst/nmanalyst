package cz.visitlab.visualization.renderer;

import cz.visitlab.visualization.editable.variables.EditableColor;
import com.caversoft.color.Color;
import cz.visitlab.visualization.gui.Cursor;
import cz.visitlab.visualization.gui.RenderArea;
import cz.visitlab.visualization.gui.RenderState;
import java.awt.Graphics2D;
import lombok.NonNull;

/**
 * The class responsible for rendering the visualization background.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class BackgroundRenderer extends AbstractRenderer {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The background color.
     */
    private final EditableColor color = new EditableColor(Color.WHITE, "Background Color");

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link BackgroundRenderer} with a default name.
     */
    public BackgroundRenderer() {
        super("Background Renderer");
        exposeVariable(color);
        
        // the background renderer should be always active
        removeVariable(active); 
        activate();
    }

//==============================================================================
// AbstractRenderer / IRenderer / ICanvasPainter
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public void paint(@NonNull Graphics2D g2d, @NonNull RenderArea area, @NonNull RenderState state, @NonNull Cursor cursor) {
        g2d.setPaint(color.get().toColor());
        g2d.fill(area);
    }
}
