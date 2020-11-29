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
     * Returns a data view that is currently rendered by this renderer.return the data view
     *
     * @return the data view
     */
    public T getView();
}
