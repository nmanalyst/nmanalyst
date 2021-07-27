package cz.visitlab.visualization.gui.layout;

import cz.visitlab.visualization.renderer.IRenderer;

/**
 * The enum that identifies the basic regions that can be used by a {@link IRenderer}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public enum RenderHook implements IRenderHook {
    DATA_AREA,
    DOMAIN_AXIS_AREA,
    RANGE_AXIS_AREA,
    HORIZONTAL_TITLE_AREA,
    VERTICAL_TITLE_AREA,
}
