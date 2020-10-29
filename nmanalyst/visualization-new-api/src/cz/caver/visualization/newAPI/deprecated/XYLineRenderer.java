package cz.caver.visualization.newAPI.deprecated;

//package cz.caver.visualization.newAPI;
//
//import cz.caver.visualization.dataitem.interfaces.IDataItem;
//import cz.caver.visualization.newAPI.axis.AxisRange;
//import cz.caver.visualization.newAPI.axis.ValueAxis;
//import java.awt.Graphics2D;
//import java.awt.geom.GeneralPath;
//import java.awt.geom.Rectangle2D;
//import org.jfree.ui.RectangleEdge;
//
///**
// * A renderer that draws a small dot for each visible data item in the view.
// *
// * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
// */
//public class XYLineRenderer extends DefaultRenderer<IXYSeriesRepresentation> {
//
//    /**
//     * The line width.
//     */
//    private int lineWidth = 2;
//
//    /**
//     */
//    public XYLineRenderer(IXYSeriesRepresentation view) {
//        super(view);
//    }
//
//    /**
//     * {@inheritDoc}
//     *
//     * @param g2d {@inheritDoc}
//     * @param area {@inheritDoc}
//     */
//    @Override
//    public void draw(Graphics2D g2d, Rectangle2D area) {
//
//        ValueAxis axis = new ValueAxis(new AxisRange(0, 100));
//
//        GeneralPath path = null;
//        for (IDataItem item : representation.getVisibleDataItems()) {
//            int x = axis.valueToJava2D(representation.getX(item), area, RectangleEdge.TOP);
//            int y = axis.valueToJava2D(representation.getX(item), area, RectangleEdge.TOP);
//
//            if (path == null) {
//                path = new GeneralPath();
//                path.moveTo(x, y);
//            } else {
//                path.lineTo(x, y);
//            }
//            
//        }
//    }
//}
