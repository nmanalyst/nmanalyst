package cz.visitlab.visualization.chart;

import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.dataview.IDataView;
import cz.visitlab.visualization.editable.variables.EditableProperty;
import cz.visitlab.visualization.editable.variables.IEditableVariable;
import cz.visitlab.visualization.properties.SpecialPropertyID;
import cz.visitlab.visualization.renderer.AbstractDataRenderer;
import lombok.NonNull;

/**
 * A base class for all renderers that place data items within the visualization using a specified {@link #domain}
 * property.
 *
 * @param <T> the type of data view that can be rendered with this renderer
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class XRendererBase<T extends IDataView<? extends IDataItem>> extends AbstractDataRenderer<T> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The property determining the domain axis.
     */
    protected EditableProperty domain = new EditableProperty(SpecialPropertyID.ID, "Domain", this::getAvailableProperties);
    /**
     * The base name for the renderer.
     */
    protected String baseName;
    /**
     * The property that will be used when generating the name of this renderer.
     */
    protected EditableProperty propertyDefiningName = domain;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link XRendererBase} with a custom name for a specified data view.
     *
     * @param view the data view that will be rendered
     * @param name the renderer name
     */
    public XRendererBase(@NonNull T view, @NonNull String name) {
        super(view, name);
        baseName = name;
        exposeVariable(domain);
    }

//==============================================================================
// IEditableVariableEventListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the name of the renderer will be to changed to reflect the domain and range property changes.
     */
    @Override
    public void onVariableValueChanged(IEditableVariable<?> variable) {
        super.onVariableValueChanged(variable);
        if (variable == propertyDefiningName) {
            setName(String.format(baseName + "(%s)", propertyDefiningName.get()));
        }
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns the editable property defining the domain axis.
     * <p>
     * The primary use case for this method is to enable changing the value programmatically outside the UI. It also
     * allows linking this variable with other variables from different renderers.
     *
     * @return the editable domain property
     */
    public EditableProperty getEditableDomainProperty() {
        return domain;
    }
}
