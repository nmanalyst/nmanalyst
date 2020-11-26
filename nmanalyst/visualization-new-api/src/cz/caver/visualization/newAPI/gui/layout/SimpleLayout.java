package cz.caver.visualization.newAPI.gui.layout;

import cz.caver.visualization.newAPI.gui.RenderArea;

/**
 * The layout that it suitable for all basic charts. The layout provides one hook (DATA_AREA) enabling to render the data.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class SimpleLayout extends DefaultLayout {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link SimpleDataLayout} with a single render hook (DATA_AREA).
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
