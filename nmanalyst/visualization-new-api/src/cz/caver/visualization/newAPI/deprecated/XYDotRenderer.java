package cz.caver.visualization.newAPI.deprecated;

//package cz.caver.visualization.newAPI.scatterplot;
//
//import java.awt.Graphics2D;
//import cz.caver.visualization.newAPI.dataitem.IDataItem;
//import cz.caver.visualization.newAPI.chart.XYRenderer;
//import cz.caver.visualization.newAPI.dataview.IDataView;
//import cz.caver.visualization.newAPI.properties.IPropertyID;
//import java.awt.Color;
//
///**
// * A renderer that draws a small circle or ellipse for each visible data item.
// *
// * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
// */
//public class XYDotRenderer extends XYRenderer {
//
//    /**
//     * The dot width.
//     */
//    private int dotWidth = 5;
//
//    /**
//     * The dot height.
//     */
//    private int dotHeight = 5;
//
//    /**
//     * Constructs a new {@link XYRenderer@param view the data view
//     *
//     * @throws NullPointerException if any of the parameters is {@code null}
//     */
//    public XYDotRenderer(IDataView view, IPropertyID domain, IPropertyID range) {
//        super(view, domain, range);
//    }
//
//    @Override
//    protected void renderDataItem(Graphics2D g2d, IDataItem item, int x, int y) {
//        g2d.setColor(Color.black); // TODO
//        g2d.fillOval(x, y, dotWidth, dotHeight);
//    }
//}
