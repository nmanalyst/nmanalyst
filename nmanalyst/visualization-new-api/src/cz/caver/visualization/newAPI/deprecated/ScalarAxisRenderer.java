package cz.caver.visualization.newAPI.deprecated;

//package cz.caver.visualization.newAPI.renderer.axis;
//
//import cz.caver.visualization.newAPI.axis.Axis;
//import cz.caver.visualization.newAPI.axis.AxisOrientation;
//import cz.caver.visualization.newAPI.axis.AxisRange;
//import cz.caver.visualization.newAPI.axis.ScalarAxis;
//import cz.caver.visualization.newAPI.dataitem.IDataItem;
//import cz.caver.visualization.newAPI.dataitem.Interval.IntervalHelper;
//import cz.caver.visualization.newAPI.dataview.IDataView;
//import cz.caver.visualization.newAPI.gui.RenderArea;
//import cz.caver.visualization.newAPI.properties.IPropertyID;
//import cz.caver.visualization.newAPI.properties.PropertyController;
//import cz.caver.visualization.newAPI.properties.ScalarProperty;
//import cz.caver.visualization.newAPI.properties.values.ScalarValue;
//import java.awt.Graphics2D;
//import java.util.ArrayList;
//import java.util.List;
//
///**
// * The implementation of {@link AxisRenderer} that can render scalar axes.
// *
// * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
// */
//public class ScalarAxisRenderer extends AxisRenderer<IDataView<IDataItem>> {
//
////==============================================================================
//// Constructors
////==============================================================================
//    /**
//     * Constructs a new {@link ScalarAxisRenderer} that will render an axis based on a specified data view, scalar
//     * property, and orientation.
//     *
//     * @param view        the data view rendered by this render
//     * @param property    the linked scalar property
//     * @param orientation the axis orientation
//     *
//     * @throws IllegalArgumentException if the property {@code property} is not instance of {@link ScalarProperty}
//     */
//    public ScalarAxisRenderer(IDataView<IDataItem> view, IPropertyID property, AxisOrientation orientation) {
//        super(view, PropertyController.getDefault().requireSpecificProperty(property, ScalarProperty.class), orientation);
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
//
//        int tickCount = 10;
//
//        ScalarAxis scalarAxis = ((ScalarAxis) axis);
//        AxisRange range = scalarAxis.getRange();
//        double lenght = IntervalHelper.getLengthDouble(range);
//        double step = lenght / (tickCount);
//
//        ScalarValue start = new ScalarValue(range.getStart());
//        ticks.add(new ScalarAxisTick(start, scalarAxis.valueToJava2D(start, area, orientation), 2));
//        for (int i = 0; i < tickCount; ++i) {
//            ScalarValue value = new ScalarValue(step * i);
//            ticks.add(new ScalarAxisTick(value, scalarAxis.valueToJava2D(value, area, orientation), 2));
//        }
//        ScalarValue end = new ScalarValue(range.getEnd());
//        ticks.add(new ScalarAxisTick(end, scalarAxis.valueToJava2D(end, area, orientation), 2));
//
//        return ticks;
//    }
//}
