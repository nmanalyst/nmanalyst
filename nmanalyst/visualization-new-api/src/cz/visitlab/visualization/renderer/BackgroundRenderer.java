package cz.visitlab.visualization.renderer;

import com.caversoft.color.Color;
import cz.visitlab.visualization.gui.Cursor;
import cz.visitlab.visualization.gui.RenderArea;
import cz.visitlab.visualization.gui.RenderState;
import java.awt.Graphics2D;
import lombok.NonNull;

/**
 * The renderer responsible for painting the visualization background.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class BackgroundRenderer extends AbstractRenderer {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link BackgroundRenderer} with a default name.
     */
    public BackgroundRenderer() {
        super("Background Renderer");
        
        color.set(Color.WHITE);
        color.setName("Background Color");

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
        //g2d.fill(area);
    }
}
