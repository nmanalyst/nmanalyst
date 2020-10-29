package cz.caver.visualization.newAPI.deprecated;

//package cz.caver.visualization.newAPI.renderer.axis;
//
//import cz.caver.visualization.newAPI.axis.Axis;
//import cz.caver.visualization.newAPI.axis.AxisOrientation;
//import cz.caver.visualization.newAPI.axis.CategoricalAxis;
//import cz.caver.visualization.newAPI.dataitem.IDataItem;
//import cz.caver.visualization.newAPI.dataview.IDataView;
//import cz.caver.visualization.newAPI.gui.RenderArea;
//import cz.caver.visualization.newAPI.properties.CategoricalProperty;
//import cz.caver.visualization.newAPI.properties.IPropertyID;
//import cz.caver.visualization.newAPI.properties.PropertyController;
//import cz.caver.visualization.newAPI.properties.values.PropertyValue;
//import java.awt.Graphics2D;
//import java.util.ArrayList;
//import java.util.List;
//
///**
// * The axis renderer is a type of {@link AxisRenderer} that can render categorical axes.
// *
// * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
// * @param <T> the type of data view that can be rendered with this renderer
// */
//public class CategoricalAxisRenderer<T extends IDataView> extends AxisRenderer<T> {
//
////==============================================================================
//// Constructors
////==============================================================================
//    /**
//     * Constructs a new {@link CategoricalAxisRenderer} that will render an axis with a custom orientation that is
//     * linked to a particular property.
//     *
//     * @param view        the data view rendered by this render
//     * @param propertyID  the linked property
//     * @param orientation the axis orientation
//     *
//     * @throws IllegalArgumentException if the property associated with the {@code propertyID} is not instance of
//     *                                  {@link CategoricalProperty}
//     */
//    public CategoricalAxisRenderer(IDataView<IDataItem> view, IPropertyID propertyID, AxisOrientation orientation) {
//        super(view, PropertyController.getDefault().requireSpecificProperty(propertyID, CategoricalProperty.class), orientation);
//    }
//
////==============================================================================
//// AxisRenderer
////==============================================================================
//    /**
//     * {@inheritDoc}
//     */
//    @Override
//    public List<AxisTick> computeTicks(Graphics2D g2, Axis axis, RenderArea area) {
//        List<AxisTick> ticks = new ArrayList<>();
//        CategoricalAxis categoricalAxis = ((CategoricalAxis) axis);
//
//        for (PropertyValue value : categoricalAxis.getValues()) {
//            ticks.add(new AxisTick(value, categoricalAxis.valueToJava2D(value, area, orientation)));
//        }
//        return ticks;
//    }
//}
