package cz.caver.visualization.newAPI.renderer;

import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.dataview.IDataView;
import lombok.NonNull;

/**
 * The default implementation of {@link IDataRenderer} interface that can be used as a base class for all renderers that
 * works with data views.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of data view that can be rendered with this renderer
 */
public abstract class AbstractDataRenderer<T extends IDataView<? extends IDataItem>> extends AbstractRenderer implements IDataRenderer<T> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The data view that is currently rendered by this renderer.
     */
    protected T view;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AbstractDataRenderer} for a specified data view. This constructor also allows to set the
     * render name and exposes all default variables.
     *
     * @param view the data view that will be rendered
     * @param name the renderer name
     */
    public AbstractDataRenderer(@NonNull T view, @NonNull String name) {
        super(name);
        this.view = view;
        exposeVariable(active);
    }

//==============================================================================
// IDataRenderer
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public T getView() {
        return this.view;
    }
}
