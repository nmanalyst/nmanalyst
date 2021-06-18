package cz.visitlab.visualization.gui.layout;

import cz.visitlab.visualization.gui.CanvasPanel;
import cz.visitlab.visualization.gui.RenderArea;

/**
 * The layout that it suitable for all basic charts. The layout provides a single hook (DATA_AREA) enabling to render
 * the data.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class SimpleLayout extends DefaultCanvasLayout {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link SimpleDataLayout}.
     */
    public SimpleLayout() {
        super("Simple Layout");

        // Defines a DATA_AREA hook spanning the whole avaiable area.
        registerHook(RenderHook.DATA_AREA, (g2d, available, state) -> {
            if (getRenderers(RenderHook.DATA_AREA).isEmpty()) {
                return new RenderArea(0, 0, 0, 0); // returns empty area if there is no renderer registered
            }
            RenderArea hookArea = new RenderArea(
                    available.getMinX(),
                    available.getMinY(),
                    available.getWidth(),
                    available.getHeight()
            );
            return hookArea;
        });
    }

}
