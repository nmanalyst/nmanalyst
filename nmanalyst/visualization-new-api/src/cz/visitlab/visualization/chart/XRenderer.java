package cz.visitlab.visualization.chart;

import cz.visitlab.visualization.axis.SortingOrder;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.dataview.IDataView;
import cz.visitlab.visualization.editable.variables.EditableProperty;
import cz.visitlab.visualization.editable.variables.IEditableVariable;
import java.awt.Graphics2D;
import cz.visitlab.visualization.gui.RenderArea;
import cz.visitlab.visualization.gui.RenderState;
import cz.visitlab.visualization.gui.Cursor;
import cz.visitlab.visualization.properties.SpecialPropertyID;
import cz.visitlab.visualization.renderer.AbstractDataRenderer;
import java.util.List;
import lombok.NonNull;

/**
 * A base class for all renderers that place data items within the visualization using one specified {@link #domain}
 * property.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class XRenderer extends AbstractDataRenderer<IDataView<? extends IDataItem>> {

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
     * Constructs a new {@link XRenderer} for a specified data view.
     *
     * @param view the data view that will be rendered
     */
    public XRenderer(@NonNull IDataView<? extends IDataItem> view) {
        this(view, "XRenderer");
        baseName = "XRenderer";
    }

    /**
     * Constructs a new {@link XRenderer} with a custom name for a specified data view.
     *
     * @param view the data view that will be rendered
     * @param name the renderer name
     */
    public XRenderer(@NonNull IDataView<? extends IDataItem> view, @NonNull String name) {
        super(view, name);
        baseName = name;
        exposeVariable(domain);
    }

//==============================================================================
// AbstractRenderer
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public void paint(@NonNull Graphics2D g2d, @NonNull RenderArea area, @NonNull RenderState state, @NonNull Cursor cursor) {
        List<? extends IDataItem> items = view.getSorted(domain.get(), SortingOrder.ASCENDING);

        for (int i = 0; i < items.size(); i++) {
            IDataItem item = items.get(i);

            if (item.hasProperty(domain.get())) {
                paintItem(item, g2d, area, state, cursor, i > 0 ? items.get(i - 1) : null, i < items.size() - 1 ? items.get(i + 1) : null);
            }
        }
    }

    /**
     * Paints a collection of items within the specified area on a canvas.
     *
     * @param item     the data item to draw
     * @param g2d      the graphics device used to paint on the canvas
     * @param area     the available area for the painting
     * @param state    the render state where the rendered items will be stored
     * @param cursor   the information relevant to the mouse cursor
     * @param previous the previous data item if any (can be {@code null})
     * @param next     the next data item if any (can be {@code null})
     */
    protected abstract void paintItem(@NonNull IDataItem item, @NonNull Graphics2D g2d, @NonNull RenderArea area, @NonNull RenderState state, @NonNull Cursor cursor, IDataItem previous, IDataItem next);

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
