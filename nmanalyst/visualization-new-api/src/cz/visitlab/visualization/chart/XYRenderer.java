package cz.visitlab.visualization.chart;

import cz.visitlab.visualization.axis.Axis;
import cz.visitlab.visualization.axis.AxisType;
import cz.visitlab.visualization.axis.SortingOrder;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.dataview.DefaultDataView;
import cz.visitlab.visualization.editable.variables.EditableProperty;
import cz.visitlab.visualization.editable.variables.IEditableVariable;
import cz.visitlab.visualization.filter.FilterOperation;
import cz.visitlab.visualization.filter.PropertyValuesFilter;
import java.awt.Graphics2D;
import cz.visitlab.visualization.gui.RenderArea;
import cz.visitlab.visualization.gui.RenderState;
import cz.visitlab.visualization.gui.Cursor;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.SpecialPropertyID;
import cz.visitlab.visualization.properties.values.PropertyValue;
import cz.visitlab.visualization.renderer.AbstractDataRenderer;
import cz.visitlab.visualization.renderer.shape.AbstractVisualMark;
import cz.visitlab.visualization.renderer.shape.ShapeProvider;
import cz.visitlab.visualization.renderer.shape.basic.DataItemShapeID;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.vecmath.Vector2f;
import lombok.NonNull;

/**
 * A renderer that considers data items to be (X,Y) tuples and draws them using small glyphs.
 * <p>
 * The renderer also allows to separate the data items into multiple series based on a specified {@link #series}
 * property.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class XYRenderer extends AbstractDataRenderer<DefaultDataView<? extends IDataItem>> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The property determining the domain axis.
     */
    protected EditableProperty domain = new EditableProperty(SpecialPropertyID.ID, "Domain", this::getAvailableProperties);
    /**
     * The property determining the domain axis.
     */
    protected EditableProperty range = new EditableProperty(SpecialPropertyID.ID, "Range", this::getAvailableProperties);
    /**
     * The series property used to split the data into series.
     */
    protected EditableProperty series = new EditableProperty(SpecialPropertyID.NONE, "Series Property", this::getAvailableProperties, true);
    /**
     * The shape that will be used to represent individual data items.
     */
    protected DataItemShapeID shape = DataItemShapeID.NONE;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link XYRenderer} for a specified data view.
     *
     * @param view the data view that will be rendered
     */
    public XYRenderer(@NonNull DefaultDataView<? extends IDataItem> view) {
        this(view, "XYRenderer");
    }

    /**
     * Constructs a new {@link XYRenderer} with a custom name for a specified data view.
     *
     * @param view the data view that will be rendered
     * @param name the renderer name
     */
    public XYRenderer(@NonNull DefaultDataView<? extends IDataItem> view, @NonNull String name) {
        super(view, name);

        //view.getEditableDomainProperty().link(domain);
        // view.getEditableRangeProperty().link(range);
        exposeVariable(domain);
        exposeVariable(range);
        exposeVariable(series);
    }

//==============================================================================
// AbstractRenderer
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public void paint(@NonNull Graphics2D g2d, @NonNull RenderArea area, @NonNull RenderState state, @NonNull Cursor cursor) {
        if (series.get() == SpecialPropertyID.NONE || series.get().equals(domain.get())) {
            paintItems(g2d, area, view.getSorted(domain.get(), SortingOrder.ASCENDING), state, cursor);
        } else {
            List<PropertyValue> seriesKeys = view.getSortedUniqueValues(series.get(), SortingOrder.ASCENDING);
            int seriesID = 0;
            for (PropertyValue seriesKey : seriesKeys) {
                PropertyValuesFilter filter = new PropertyValuesFilter(series.get(), seriesKey, FilterOperation.REMOVE_COMPLEMENT);
                List<? extends IDataItem> items = view.getSorted(domain.get(), SortingOrder.ASCENDING, filter);
                paintItems(g2d, area, items, state, cursor);
                seriesID++;
            }
        }
    }

    /**
     * Paints a collection of items within the specified area on a canvas.
     *
     * @param g2d    the graphics device used to paint on the canvas
     * @param area   the available area for the painting
     * @param items  the collection of items to be painted
     * @param state  the render state where the rendered items will be stored
     * @param cursor the information relevant to the mouse cursor
     */
    protected void paintItems(@NonNull Graphics2D g2d, @NonNull RenderArea area, @NonNull Collection<? extends IDataItem> items, RenderState state, @NonNull Cursor cursor) {
        boolean domainDiscrete = false;
        boolean rangeDiscrete = false;

        Axis domainAxis = view.getAxis(domain.get(), domainDiscrete);
        Axis rangeAxis = view.getAxis(range.get(), rangeDiscrete);

        IDataItem previous = null;
        for (IDataItem item : items/*view.getSorted(domainAxisSettings, SortingOrder.NONE)*/) {
            if (item.hasProperty(domain.get()) && item.hasProperty(rangeAxis.getProperty())) {
                double x = domainAxis.valueToJava2D(item.getPropertyValue(domainAxis.getProperty()), area, AxisType.HORIZONTAL, domain.get());
                double y = rangeAxis.valueToJava2D(item.getPropertyValue(rangeAxis.getProperty()), area, AxisType.VERTICAL, range.get());

                if (!shape.equals(DataItemShapeID.NONE)) {
                    AbstractVisualMark mark = ShapeProvider.getShape(DataItemShapeID.BLOCK, item);
                    mark.translate(x, y);
                    mark.mapSizeTo(new Vector2f(5, 5));
                    if (!useCustomColor.get() && item.hasProperty(colorBy.get())) {
                        mark.mapColorTo(colorBy.get());
                    } else {
                        mark.mapColorTo(color.get());
                    }
                    mark.mapLabelTo(labelBy.get());
                    mark.paint(g2d, view, area, state, cursor);
                }

                if (series.get() != SpecialPropertyID.NONE) {
                    if (previous != null) {
                        double px = domainAxis.valueToJava2D(previous.getPropertyValue(domainAxis.getProperty()), area, AxisType.HORIZONTAL, domain.get());
                        double py = rangeAxis.valueToJava2D(previous.getPropertyValue(rangeAxis.getProperty()), area, AxisType.VERTICAL, range.get());

                        if (!useCustomColor.get() && item.hasProperty(colorBy.get())) {
                            g2d.setColor(view.getAxis(colorBy.get(), false).getColor(item).toColor());
                        } else {
                            g2d.setColor(color.get().toColor());
                        }
                        g2d.drawLine((int) px, (int) py, (int) x, (int) y); // todo convert to AbstractVisualMark
                    }
                    previous = item;
                }
            }
        }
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
        if (variable == domain || variable == range) {
            setName(String.format("XYRenderer (%s, %s)", domain.get(), range.get()));
        }

        // when a variable is updated we need to ensure the view is also updated
        if (variable == domain || variable == range || variable == series) {
            Set<IPropertyID> properties = new HashSet<>();
            properties.add(domain.get());
            properties.add(range.get());
            if (series.get() != SpecialPropertyID.NONE) {
                properties.add(series.get());
            }
            view.setUnfoldProperties(properties);
            view.updateFromSource();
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

    /**
     * Returns the editable property defining the range axis.
     * <p>
     * The primary use case for this method is to enable changing the value programmatically outside the UI. It also
     * allows linking this variable with other variables from different renderers.
     *
     * @return the editable range property
     */
    public EditableProperty getEditableRangeProperty() {
        return range;
    }

    /**
     * Returns the editable property defining the series axis.
     * <p>
     * The primary use case for this method is to enable changing the value programmatically outside the UI. It also
     * allows linking this variable with other variables from different renderers.
     *
     * @return the editable series property
     */
    public EditableProperty getEditableSeriesProperty() {
        return series;
    }

    /**
     * Sets a new shape that will be used to render the data items.
     *
     * @param shape the new shape to set
     */
    public void setShape(DataItemShapeID shape) {
        this.shape = shape;
    }

//==============================================================================
// DEPRECATED
//==============================================================================
    /**
     * Sets a new collection of ranges properties.
     *
     * @param properties the properties to set
     *
     * @throws IllegalArgumentException if the collection of {@code properties} is empty
     */
    /* public void setRangeProperties(@NonNull Collection<EditableProperty> properties) {
        if (properties.size() == 0) {
            throw new IllegalArgumentException("There has to be at least one rangeAxisSettings property specified.");
        }

        this.ranges.clear();
        for (EditableProperty property : properties) {
            this.ranges.add(property);
        }
    }*/
    /**
     * Sets a new collection of range properties. This is a convenience method that internally calls
     * {@link #setRangeProperties(java.util.Collection)}
     *
     * @param properties the properties to be set set
     */
    /* public void setRangeProperties(@NonNull EditableProperty... properties) {
        this.setRangeProperties(Arrays.asList(properties));
    }*/
}
