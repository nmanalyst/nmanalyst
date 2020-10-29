package cz.caver.visualization.newAPI.chart;

import com.caversoft.color.Color;
import cz.caver.visualization.newAPI.axis.Axis;
import cz.caver.visualization.newAPI.axis.SortingOrder;
import cz.caver.visualization.newAPI.axis.AxisType;
import cz.caver.visualization.newAPI.data.SortingRules;
import cz.caver.visualization.newAPI.dataitem.IDataItem;
import java.awt.Graphics2D;
import cz.caver.visualization.newAPI.gui.RenderArea;
import cz.caver.visualization.newAPI.gui.RenderState;
import cz.caver.visualization.newAPI.editable.variables.EditableProperty;
import cz.caver.visualization.newAPI.gui.Cursor;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.newAPI.properties.PropertyValueComparator;
import cz.caver.visualization.newAPI.properties.SpecialPropertyID;
import cz.caver.visualization.newAPI.properties.values.PropertyValue;
import cz.caver.visualization.newAPI.renderer.AbstractDataRenderer;
import cz.caver.visualization.newAPI.renderer.shape.AbstractVisualMark;
import cz.caver.visualization.newAPI.renderer.shape.ShapeProvider;
import cz.caver.visualization.newAPI.renderer.shape.basic.DataItemShapeID;
import java.util.ArrayList;
import java.util.Collection;
import lombok.NonNull;

/**
 * A renderer that considers data items to be (X,Y) tuples and draws them using small glyphs. The location of data items
 * is defined by one {@link #domainAxisSettings} property and one or multiple {@link #ranges} properties.
 * <p>
 * The renderer also allows to separate the data items into multiple series based on a specified {@link #series}
 * property.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class XYRenderer extends AbstractDataRenderer<XYDataView> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The settings defining the domainAxisSettings axis.
     */
    //protected final EditableAxisSettings domainAxisSettings = new EditableAxisSettings(SpecialPropertyID.ID, "Domain Axis", this::getView, false);
    /**
     * The settings defining the rangeAxisSettings axis.
     */
    //protected final EditableAxisSettings rangeAxisSettings = new EditableAxisSettings(SpecialPropertyID.ID, "Range Axis", this::getView, false);
    /**
     * The series property used to split the data into series.
     */
    protected EditableProperty series = new EditableProperty(SpecialPropertyID.NONE, "Series Property", this::getView, true);
    /**
     * The property used for coloring the data items.
     */
    protected final EditableProperty colorBy = new EditableProperty(SpecialPropertyID.ID, "Color By", this::getView);
    /**
     * The property used for labeling the data items.
     */
    protected final EditableProperty labelBy = new EditableProperty(SpecialPropertyID.NONE, "Label By", this::getView, true);
    /**
     * The shape that will be used to represent individual data items.
     */
    protected DataItemShapeID shape = DataItemShapeID.POINT;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link XYRenderer} for a specified data view. This constructor allows to set the domain and
     * range axes that will be used to define the location of the rendered data items. Additionally it enables to set a
     * property that will be used for coloring the data items.
     *
     * @param view   the data view that will be rendered
     * @param domain the property defining the domain axis
     * @param range  the property defining the range axis
     * @param color  the property that will be used to determine the color of data items
     */
    public XYRenderer(@NonNull XYDataView view, @NonNull IPropertyID domain, @NonNull IPropertyID range, @NonNull IPropertyID color) {
        this(view, "XYRenderer", domain, range, color);
    }

    /**
     * Constructs a new {@link XYRenderer} with a custom name for a specified data view. This constructor allows to set
     * the domain and range axes that will be used to define the location of the rendered data items. Additionally it
     * enables to set a property that will be used for coloring the data items.
     *
     * @param view   the data view that will be rendered
     * @param domain the property defining the domain axis
     * @param range  the property defining the range axis
     * @param color  the property that will be used to determine the color of data items
     */
    public XYRenderer(@NonNull XYDataView view, String name, @NonNull IPropertyID domain, @NonNull IPropertyID range, @NonNull IPropertyID color) {
        super(view, name);

        //setDomainProperty(domain);
        //setRangeProperty(range);
        this.colorBy.set(color);

        //exposeVariable(this.domainAxisSettings);
        //exposeVariable(this.rangeAxisSettings);
        exposeVariable(view.getEditableDomainProperty());
        exposeVariable(view.getEditableRangeProperty());
        exposeVariable(this.colorBy);
        exposeVariable(this.labelBy);
        exposeVariable(this.series);
    }

//==============================================================================
// AbstractRenderer
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public void paint(@NonNull Graphics2D g2d, @NonNull RenderArea area, @NonNull RenderState state, @NonNull Cursor cursor) {
        IPropertyID domain = view.getEditableDomainProperty().get();
        IPropertyID range = view.getEditableRangeProperty().get();

        if (series.get() == SpecialPropertyID.NONE) {
            //for (AxisRenderer rangeAxisSettings : ranges) {
            paintItems(g2d, area, range, view.getSorted(domain, SortingOrder.ASCENDING), state, cursor);
            //}
        } else {
            Collection<PropertyValue> seriesKeys = view.getUniqueValues(series.get());
            //for (AxisRenderer rangeAxisSettings : ranges) {
            for (PropertyValue seriesKey : seriesKeys) {
                ArrayList<IDataItem> items = new ArrayList<>();
                items.addAll(view.getUnsorted(series.get(), seriesKey));
                items.sort(new PropertyValueComparator(new SortingRules(domain, SortingOrder.ASCENDING)));

                paintItems(g2d, area, range, items, state, cursor);
            }
            //}
        }

//            for (IDataItem item : view.getSorted(domainAxisSettings, SortingOrder.NONE)) {
//                if (item.hasProperties(domainAxisSettings) && item.hasProperties(ranges)) {
//                    int x = domainAxis.valueToJava2D(item.getPropertyValue(domainAxisSettings), area, AxisType.HORIZONTAL);
//                    int y = rangeAxis.valueToJava2D(item.getPropertyValue(ranges), area, AxisType.VERTICAL);
//
//                    System.out.print(String.format("%d-%d", x, y));
//
//                    AbstractDataItemShape renderableShape = ShapeProvider.getShape(shape, item);
//                    renderableShape.translate(x, y);
//                    renderableShape.paint(g2d, colorBy, view);
//
//                    state.marks.add(renderableShape);
//                }
//            }
    }

    /**
     * Paints a collection of items within the specified area on a canvas.
     *
     * @param g2d   the graphics device used to paint on the canvas
     * @param area  the available area for the painting
     * @param range the rangeAxisSettings axis renderer
     * @param items the collection of items to be painted
     * @param state the render state where the rendered items will be stored
     */
    private void paintItems(@NonNull Graphics2D g2d, @NonNull RenderArea area, @NonNull IPropertyID range, @NonNull Collection<IDataItem> items, RenderState state, @NonNull Cursor cursor) {
        IPropertyID domainProperty = view.getEditableDomainProperty().get();
        IPropertyID domainSortByProperty = view.getEditableDomainProperty().get();
        IPropertyID rangeSortByProperty = view.getEditableRangeProperty().get();
        IPropertyID rangeProperty = view.getEditableRangeProperty().get();
        boolean domainDiscrete = false;
        boolean rangeDiscrete = false;

        Axis domainAxis = view.getAxis(domainProperty, domainDiscrete);
        Axis rangeAxis = view.getAxis(range, rangeDiscrete);

        IDataItem previous = null;
        for (IDataItem item : items/*view.getSorted(domainAxisSettings, SortingOrder.NONE)*/) {
            if (item.hasProperty(domainProperty) && item.hasProperty(rangeAxis.getProperty())) {
                double x = domainAxis.valueToJava2D(item.getPropertyValue(domainAxis.getProperty()), area, AxisType.HORIZONTAL, domainSortByProperty);
                double y = rangeAxis.valueToJava2D(item.getPropertyValue(rangeAxis.getProperty()), area, AxisType.VERTICAL, rangeSortByProperty);

                AbstractVisualMark mark = ShapeProvider.getShape(shape, item);
                mark.translate(x, y);
                mark.mapColorTo(colorBy.get());
                mark.mapSizeTo(domainProperty);
                mark.mapLabelTo(labelBy.get());
                mark.paint(g2d, view, area, state, cursor);

                //if (series.get() != SpecialPropertyID.NONE) {
                if (previous != null) {
                    double px = domainAxis.valueToJava2D(previous.getPropertyValue(domainAxis.getProperty()), area, AxisType.HORIZONTAL, domainSortByProperty);
                    double py = rangeAxis.valueToJava2D(previous.getPropertyValue(rangeAxis.getProperty()), area, AxisType.VERTICAL, rangeSortByProperty);

                    Color color = Color.DEFAULT_COLOR;
                    if (item.hasProperty(colorBy.get())) {
                        color = view.getAxis(colorBy.get(), false).getColor(item);
                    }
                    g2d.setColor(color.toColor());
                    g2d.drawLine((int) px, (int) py, (int) x, (int) y); // todo make shape
                }
                previous = item;
                //}
            }
        }
    }

//==============================================================================
// Getters & Setters
//==============================================================================
//    /**
//     * Returns the editable settings defining the domainAxisSettings axis.
//     *
//     * @return the domainAxisSettings axis settings
//     */
//    public EditableAxisSettings getDomainAxisSettings() {
//        return domainAxisSettings;
//    }
//
//    /**
//     * Returns the editable settings defining the rangeAxisSettings axis.
//     *
//     * @return the rangeAxisSettings axis settings
//     */
//    public EditableAxisSettings getRangeAxisSettings() {
//        return rangeAxisSettings;
//    }
//    /**
//     * Returns an instance of the editable boolean that defines whether if the domainAxisSettings axis should be always considered
//     * as {@link DiscreteAxis}.
//     */
//    public EditableBoolean getEnforceDiscreteDomain() {
//        return enforceDiscreteDomain;
//    }
//
//    /**
//     * Returns an instance of the editable boolean that defines whether if the rangeAxisSettings axis should be always considered as
//     * {@link DiscreteAxis}.
//     */
//    public EditableBoolean getEnforceDiscreteRange() {
//        return enforceDiscreteRange;
//    }
    /**
     * Sets a new property defining the domain axis.
     *
     * @param property the property to be set
     */
    public void setDomainProperty(@NonNull IPropertyID property) {
        getView().setDomainProperty(property);
        //  domainAxisSettings.setProperty(property);
    }

    /**
     * Sets a new property defining the range axis.
     *
     * @param property the property to be set
     */
    public void setRangeProperty(@NonNull IPropertyID property) {
        getView().setRangeProperty(property);
        // rangeAxisSettings.setProperty(property);
    }

    /**
     * Sets a new property defining the series axis.
     *
     * @param property the property to be set
     */
    public void setSeriesProperty(@NonNull IPropertyID property) {
        this.series.set(property);
    }

    /**
     * Sets a new property that will be used to determine the color of individual data items.
     *
     * @param property the property to be set
     */
    public void setColorProperty(IPropertyID property) {
        colorBy.set(property);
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
