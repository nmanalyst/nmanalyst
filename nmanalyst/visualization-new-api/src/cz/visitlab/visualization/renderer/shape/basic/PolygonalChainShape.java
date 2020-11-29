package cz.visitlab.visualization.renderer.shape.basic;

//package cz.caver.visualization.newAPI.renderer.shape.basic;
//
//import cz.caver.visualization.newAPI.dataitem.IDataItem;
//import java.awt.Graphics2D;
//import cz.caver.visualization.newAPI.dataview.IDataView;
//import cz.caver.visualization.newAPI.properties.IPropertyID;
//import cz.caver.visualization.newAPI.renderer.shape.AbstractRenderableShape;
//
///**
// * The polygonal chain shape consisting of set of line segments.
// *
// * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
// */
//public class PolygonalChainShape extends AbstractRenderableShape {
//
//    /**
//     * Constructs a new {@link PolygonalChainShape} that will represent a specified series data item.
//     *
//     * @param item the data item to represent
//     */
//    public PolygonalChainShape(SeriesDataItem item) {
//        super(item);
//    }
//
//    @Override
//    protected void paintImpl(Graphics2D g2d, IPropertyID colorBy, IDataView view) {
//        for (Line2D segment : segments.keySet()) {
//            if (color != null) {
//                g2d.setColor(color);
//            } else if (getDataItem().isSelected()) {
//                g2d.setColor(DefaultColors.SHAPE_SELECTED.toColor());
//            } else {
//                g2d.setColor(segments.get(segment));
//            }
//            g2d.draw(segment);
//        }
//    }
//
////    /**
////     * Buffer storing lines and corresponding colors defining this shape.
////     */
////    private final Map<Line2D, Color> segments;
////
////    /**
////     * Constructs a new polygonal chain shape.
////     *
////     * @param dataItem the corresponding data item
////     * @param segments the map of segment to be added
////     * @param displayToolTip if {@code true} the data item shape will display
////     * tool tip text on mouse hover
////     * @throws IllegalArgumentException if {@code dataItem} is {@code null}
////     * @throws IllegalArgumentException if {@code segments} is {@code null}
////     */
////    public PolygonalChainShape(IDataItem_OLD dataItem, LinkedHashMap<Line2D, Color> segments, boolean displayToolTip) throws IllegalArgumentException {
////        super(CodeUtils.requireNonNull(dataItem, "dataItem"), new Rectangle2D.Double(), displayToolTip);
////        this.segments = CodeUtils.requireNonNull(segments, "segments");
////
////        Rectangle2D rect = new Rectangle2D.Double();
////        for (Line2D segment : segments.keySet()) {
////            Rectangle2D segmentBounds = segment.getBounds2D();
////
////            if (rect.getWidth() == 0 || rect.getHeight() == 0) {
////                rect.setRect(segmentBounds);
////            } else {
////                rect.setFrameFromDiagonal(Math.min(segmentBounds.getMinX(), rect.getMinX()),
////                        Math.min(segmentBounds.getMinY(), rect.getMinY()),
////                        Math.max(segmentBounds.getMaxX(), rect.getMaxX()),
////                        Math.max(segmentBounds.getMaxY(), rect.getMaxY())
////                );
////            }
////        }
////        setArea(rect);
////    }
////
////    /**
////     * Renders the curve shape into the specified {@link Graphics2D} content.
////     * This method enforces the specific color which overrides the default color
////     * for each segment.
////     *
////     * @param color the color that will be used to draw the shape.
////     * @param g2d the context in which the shape should be rendered
////     * @throws IllegalArgumentException if {@code g2d} is {@code null}
////     */
////    public void drawImpl(Color color, Graphics2D g2d) {
////        for (Line2D segment : segments.keySet()) {
////            if (color != null) {
////                g2d.setColor(color);
////            } else if (getDataItem().isSelected()) {
////                g2d.setColor(DefaultColors.SHAPE_SELECTED.toColor());
////            } else {
////                g2d.setColor(segments.get(segment));
////            }
////            g2d.draw(segment);
////        }
////    }
////
////    /**
////     * {@inheritDoc}
////     */
////    @Override
////    public void drawImpl(Graphics2D g2d) throws IllegalArgumentException {
////        CodeUtils.requireNonNull(g2d, "g2d");
////        this.drawImpl(null, g2d);
////    }
////
////    /**
////     * {@inheritDoc}
////     * <p>
////     * With the current implementation it is impossible to select a polygonal
////     * chain by clicking as this method always returns {@code false}.
////     */
////    @Override
////    public boolean contains(double x, double y) {
////        return false;
////    }
////
////    /**
////     * {@inheritDoc}
////     */
////    @Override
////    public boolean intersects(AbstractSelectionShape selectionShape) {
////        CodeUtils.requireNonNull(selectionShape, "selectionShape");
////
////        if (selectionShape instanceof RectangularSelectionShape) {
////            Rectangle2D selectionRectangle = (Rectangle2D) selectionShape.getTransformedShape(inverseTransformation);
////
////            if (getArea().getBounds2D().intersects(selectionRectangle)) {
////                for (Line2D line : segments.keySet()) {
////                    if (line.intersects(selectionRectangle)) {
////                        return true;
////                    }
////                }
////            }
////        }
////
////        if (selectionShape instanceof LineSelectionShape) {
////            LineSelectionShape lineSelectionShape = (LineSelectionShape) selectionShape;
////            Line2D selectionLine = lineSelectionShape.getTransformedShape(inverseTransformation);
////
////            if (selectionLine.intersects(getArea().getBounds2D())) {
////                for (Line2D line : segments.keySet()) {
////                    if (line.intersectsLine(selectionLine)) {
////                        return true;
////                    }
////                }
////            }
////        }
////
////        return false;
////    }
//}
