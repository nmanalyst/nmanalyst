package cz.caver.visualization.newAPI.renderer;

import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.dataview.DefaultDataView;
import cz.caver.visualization.newAPI.dataview.IDataView;
import cz.caver.visualization.newAPI.editable.variables.EditableProperty;
import cz.caver.visualization.newAPI.properties.SpecialPropertyID;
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
    /**
     * The property used for coloring the data items.
     */
    protected final EditableProperty colorBy = new EditableProperty(SpecialPropertyID.ID, "Color By", this::getView);
    /**
     * The property used for labeling the data items.
     */
    protected final EditableProperty labelBy = new EditableProperty(SpecialPropertyID.NONE, "Label By", this::getView, true);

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
        exposeVariable(this.colorBy);
        exposeVariable(this.labelBy);
    }

//==============================================================================
// IDataRenderer
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public T getView() {
        // TODO remove after debug
        //((DefaultDataView) view).updateFromSource();
        return this.view;
    }
}
