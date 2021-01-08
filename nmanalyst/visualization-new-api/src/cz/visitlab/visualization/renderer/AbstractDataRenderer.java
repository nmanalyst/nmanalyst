package cz.visitlab.visualization.renderer;

import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.dataview.IDataView;
import cz.visitlab.visualization.editable.variables.EditableProperty;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.SpecialPropertyID;
import java.util.Collection;
import lombok.NonNull;

/**
 * The default implementation of {@link IDataRenderer} interface that can be used as a base class for all renderers that
 * works with data views.
 *
 * @param <T> the type of data view that can be rendered with this renderer
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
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
    protected final EditableProperty colorBy = new EditableProperty(SpecialPropertyID.ID, "Color By", this::getAvailableProperties);
    /**
     * The property used for labeling the data items.
     */
    protected final EditableProperty labelBy = new EditableProperty(SpecialPropertyID.NONE, "Label By", this::getAvailableProperties, true);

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

    /**
     * {@inheritDoc}
     */
    @Override
    public void setView(@NonNull T view) {
        this.view = view;
    }

//==============================================================================
// AbstractRenderer
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The data renderer is considered to be ready when it is active and the data view is not empty.
     */
    @Override
    public boolean isReady() {
        return super.isReady() && !getView().isEmpty();
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Validates if a data item contains all required properties.
     *
     * @param item       the item to validate
     * @param properties the properties the item has to possess
     *
     * @return {@code true} if the item possesses all the properties; {@code false} otherwise
     */
    protected boolean validate(IDataItem item, IPropertyID... properties) {
        for (IPropertyID property : properties) {
            if (!item.hasProperty(property)) {
                log.error(String.format("The dataitem (%s) does not possess required proeprty (%s).", item, property));
                return false;
            }
        }
        return true;
    }

    /**
     * Returns available properties for this renderer. These properties can be used, for example, when creating a new
     * {@link EditableProperty} instance. The default implementation extracts the properties from the data view
     * associated with this renderer.
     * <p>
     * We need to use this proxy method as the view can be {@code null} during the initialization or change change
     * later, thus we rather bind the editable property to this proxy method.
     *
     * @return the available properties for this renderer
     */
    protected Collection<IPropertyID> getAvailableProperties() {
        return this.getView().getDataItemsProperties();
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns a property currently used for coloring the data items.
     *
     * @return the "color by" property
     */
    public IPropertyID getColorByProperty() {
        return colorBy.get();
    }

    /**
     * Returns an instance of the editable property that is currently used for coloring the data items.
     *
     * @return the editable "color by" property
     */
    public EditableProperty getEditableColorByProperty() {
        return colorBy;
    }

    /**
     * Sets a new property that will be used for coloring the data items.
     *
     * @param property the property to set
     */
    public void setColorBytProperty(@NonNull IPropertyID property) {
        colorBy.set(property);
    }

    /**
     * Returns a property currently used for labeling the data items.
     *
     * @return the "label by" property
     */
    public IPropertyID getLabelByProperty() {
        return labelBy.get();
    }

    /**
     * Returns an instance of the editable property that is currently used for labeling the data items.
     *
     * @return the editable "label by" property
     */
    public EditableProperty getEditableLabelByProperty() {
        return labelBy;
    }

    /**
     * Sets a new property that will be used for labeling the data items.
     *
     * @param property the property to set
     */
    public void setLabelByProperty(@NonNull IPropertyID property) {
        labelBy.set(property);
    }

}
