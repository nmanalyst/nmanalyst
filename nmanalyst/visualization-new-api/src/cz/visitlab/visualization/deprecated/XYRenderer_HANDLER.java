package cz.visitlab.visualization.deprecated;

//package cz.visitlab.visualization.chart;
//
//import com.caversoft.color.Color;
//import cz.visitlab.visualization.axis.Axis;
//import cz.visitlab.visualization.axis.AxisType;
//import cz.visitlab.visualization.axis.SortingOrder;
//import cz.visitlab.visualization.data.IDataContainer;
//import cz.visitlab.visualization.data.IDataContainerEventListener;
//import cz.visitlab.visualization.dataitem.IDataItem;
//import cz.visitlab.visualization.dataview.IDataView;
//import cz.visitlab.visualization.editable.variables.EditableBoolean;
//import cz.visitlab.visualization.editable.variables.EditableProperty;
//import java.awt.Graphics2D;
//import cz.visitlab.visualization.gui.RenderArea;
//import cz.visitlab.visualization.gui.RenderState;
//import cz.visitlab.visualization.gui.Cursor;
//import cz.visitlab.visualization.properties.IPropertyID;
//import cz.visitlab.visualization.properties.PropertyID;
//import cz.visitlab.visualization.properties.SpecialPropertyID;
//import cz.visitlab.visualization.renderer.AbstractDataRenderer;
//import cz.visitlab.visualization.renderer.shape.AbstractVisualMark;
//import cz.visitlab.visualization.renderer.shape.ShapeProvider;
//import cz.visitlab.visualization.renderer.shape.basic.DataItemShapeID;
//import java.util.Collection;
//import java.util.HashMap;
//import java.util.Map;
//import lombok.NonNull;
//
///**
// * A renderer that considers data items to be (X,Y) tuples and draws them using small glyphs.
// * <p>
// * The renderer also allows to separate the data items into multiple series based on a specified {@link #series}
// * property.
// *
// * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
// */
//public class XYRenderer_HANDLER extends AbstractDataRenderer<IDataView<? extends IDataItem>> {
//
////==============================================================================
//// Variables
////==============================================================================
//    /**
//     * The property determining the domain axis.
//     */
//    protected EditableProperty domain = new EditableProperty(SpecialPropertyID.ID, "Domain", this::getAvailableProperties);
//
//    /**
//     * The shape that will be used to represent individual data items.
//     */
//    protected DataItemShapeID shape = DataItemShapeID.POINT;
//
//    private XYDataHandler handler;
//
//    private Map<IPropertyID, EditableBoolean> activated = new HashMap<>();
//
////==============================================================================
//// Constructors
////==============================================================================
//    /**
//     * Constructs a new {@link XYRenderer} for a specified data view.
//     *
//     * @param view the data view that will be rendered
//     */
//    public XYRenderer_HANDLER(@NonNull XYDataHandler data/*@NonNull IDataView<? extends IDataItem> view*/) {
//        super(data.requestView(SpecialPropertyID.ID, SpecialPropertyID.ID), "XYRenderer_HANDLER");
//        handler = data;
//        exposeVariable(domain);
//
//        view.getDataSource().registerListener(new IDataContainerEventListener() {
//            @Override
//            public void onDataContainerModified(IDataContainer<? extends IDataItem> container, Collection<? extends IDataItem> added, Collection<? extends IDataItem> removed) {
//                updateActivated();
//            }
//        });
//        updateActivated();
//    }
//
//    /**
//     * Constructs a new {@link XYRenderer} with a custom name for a specified data view.
//     *
//     * @param view the data view that will be rendered
//     * @param name the renderer name
//     */
//    //public XYRenderer_HANDLER(@NonNull IDataView<? extends IDataItem> view, @NonNull String name) {
//    //    super(view, name);
////
//    //    exposeVariable(domain);
//    //}
////==============================================================================
//// AbstractRenderer
////==============================================================================
//    /**
//     * {@inheritDoc}
//     */
//    @Override
//    public void paint(@NonNull Graphics2D g2d, @NonNull RenderArea area, @NonNull RenderState state, @NonNull Cursor cursor) {
//        for (IPropertyID range : view.getDataSource().getDataItemsProperties()) {
//            if (activated.get(range).get()) {
//                XYDataView view = handler.requestView(domain.get(), range);
//
//                boolean domainDiscrete = false;
//                boolean rangeDiscrete = false;
//
//                Axis domainAxis = view.getAxis(domain.get(), domainDiscrete);
//                Axis rangeAxis = view.getAxis(range, rangeDiscrete);
//
//                IDataItem previous = null;
//                for (IDataItem item : view.getSorted(domain.get(), SortingOrder.ASCENDING)) {
//                    if (validate(item, domain.get(), range)) {
//                        double x = domainAxis.valueToJava2D(item.getPropertyValue(domainAxis.getProperty()), area, AxisType.HORIZONTAL, domain.get());
//                        double y = rangeAxis.valueToJava2D(item.getPropertyValue(rangeAxis.getProperty()), area, AxisType.VERTICAL, range);
//
//                        AbstractVisualMark mark = ShapeProvider.getShape(shape, item);
//                        mark.translate(x, y);
//                        // if (uniformColoring.get()) {
//                        mark.mapColorTo(colorBy.get());
//                        // } else {
//                        //     mark.mapColorTo(range);
//                        // }
//                        mark.mapLabelTo(labelBy.get());
//                        mark.paint(g2d, view, area, state, cursor);
//
//                        //if (series.get() != SpecialPropertyID.NONE) {
//                        if (previous != null) {
//                            double px = domainAxis.valueToJava2D(previous.getPropertyValue(domainAxis.getProperty()), area, AxisType.HORIZONTAL, domain.get());
//                            double py = rangeAxis.valueToJava2D(previous.getPropertyValue(rangeAxis.getProperty()), area, AxisType.VERTICAL, range);
//
//                            Color color = Color.DEFAULT_COLOR;
//                            if (item.hasProperty(colorBy.get())) {
//                                color = view.getAxis(colorBy.get(), false).getColor(item);
//                            }
//                            g2d.setColor(color.toColor());
//                            g2d.drawLine((int) px, (int) py, (int) x, (int) y); // TODO: make shape
//                        }
//                        previous = item;
//                        //}
//                    }
//                }
//            }
//        }
//    }
//
////==============================================================================
//// Methods
////==============================================================================
//    protected void updateActivated() {
//        for (EditableBoolean value : activated.values()) {
//            removeVariable(value);
//        }
//        activated.clear();
//        for (IPropertyID property : view.getDataSource().getDataItemsProperties()) {
//            EditableBoolean variable = new EditableBoolean(false, property.toString());
//            activated.put(property, variable);
//            exposeVariable(variable);
//        }
//    }
//
////==============================================================================
//// Getters & Setters
////==============================================================================
//    /**
//     * Returns a property defining the domain axis.
//     *
//     * @return the domain property
//     */
//    public IPropertyID getDomainProperty() {
//        return domain.get();
//    }
//
//    /**
//     * Returns an instance of the editable property defining the domain axis.
//     *
//     * @return the editable domain property
//     */
//    public EditableProperty getEditableDomainProperty() {
//        return domain;
//    }
//
//    /**
//     * Sets a new property defining the domain axis.
//     *
//     * @param property the property to be set
//     */
//    public void setDomainProperty(@NonNull IPropertyID property) {
//        domain.set(property);
//    }
//
//    /**
//     * Returns a property defining the range axis.
//     *
//     * @return the range property
//     */
//    public IPropertyID getRangeProperty() {
//        return domain.get();
//    }
//
////==============================================================================
//// DEPRECATED
////==============================================================================
//    /**
//     * Sets a new collection of ranges properties.
//     *
//     * @param properties the properties to set
//     *
//     * @throws IllegalArgumentException if the collection of {@code properties} is empty
//     */
//    /* public void setRangeProperties(@NonNull Collection<EditableProperty> properties) {
//        if (properties.size() == 0) {
//            throw new IllegalArgumentException("There has to be at least one rangeAxisSettings property specified.");
//        }
//
//        this.ranges.clear();
//        for (EditableProperty property : properties) {
//            this.ranges.add(property);
//        }
//    }*/
//    /**
//     * Sets a new collection of range properties. This is a convenience method that internally calls
//     * {@link #setRangeProperties(java.util.Collection)}
//     *
//     * @param properties the properties to be set set
//     */
//    /* public void setRangeProperties(@NonNull EditableProperty... properties) {
//        this.setRangeProperties(Arrays.asList(properties));
//    }*/
//}
