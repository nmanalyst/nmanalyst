package cz.visitlab.visualization.renderer;

import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.dataview.IDataView;

/**
 * The common interface for all data renderers that can render a content of a data view.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of data view that can be rendered with this renderer
 */
public interface IDataRenderer<T extends IDataView<? extends IDataItem>> extends IRenderer {

    /**
     * Returns a data view that should be rendered by this renderer at this particular moment.
     *
     * @return the data view to render
     */
    public T getView();

    /**
     * Sets a new data view that will be rendered by this renderer.
     *
     * @param view the data view to set
     */
    public void setView(T view);

//    /**
//     * Paints a content of a data view within the specified area on a canvas.
//     *
//     * @param g2d    the graphics device used to paint on the canvas
//     * @param view   the data view containing the data to paint
//     * @param area   the available area for the painting
//     * @param state  the information about the current state of the canvas
//     * @param cursor the information relevant to the mouse cursor
//     */
//    public void paint(Graphics2D g2d, IDataView<? extends IDataItem> view, RenderArea area, RenderState state, Cursor cursor);
//    /**
//     * {@inheritDoc}
//     * <p>
//     * This implementation forwards the call to the {@link #paint(Graphics2D, RenderArea, RenderState, Cursor)} using a
//     * data view obtained from {@link #getView()}. If the data view is not available the method does nothing.
//     */
//    @Override
//    public default void paint(Graphics2D g2d, RenderArea area, RenderState state, Cursor cursor) {
//        if (getView() != null) {
//            this.paint(g2d, getView(), area, state, cursor);
//        }
//    }
}
