package cz.caver.visualization.properties;

//package cz.caver.visualization.newAPI.properties;
//
//import com.caversoft.color.Color;
//import java.awt.Graphics2D;
//import java.awt.geom.Rectangle2D;
//import java.util.HashMap;
//import java.util.Map;
//import java.util.Set;
//import org.jfree.ui.RectangleEdge;
//import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
//import cz.caver.visualization.dataset.IDataset_OLD;
//
///**
// * The base class for all properties that can be represented as a set of
// * categorical values.
// *
// * @param <T> the type of data items on which the property can be defined
// * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
// */
//public abstract class CategoricalSetProperty<T extends IDataItem_OLD> extends GenericProperty {
//
//    /**
//     * All individual property values with corresponding colors.
//     */
//    private final Map<String, Color> values = new HashMap<>();
//
//    /**
//     * Constructs a new non-cacheable categorical property.
//     *
//     * @param identifier the identifier of the property
//     *
//     * @throws IllegalArgumentException if {@code identifier} is {@code null}
//     */
//    public CategoricalSetProperty(IPropertyID identifier) throws IllegalArgumentException {
//        super(identifier, false);
//    }
//
//    /**
//     * Computes a value of this property for a specified data item.
//     *
//     * @param item the data item for which the property value is requested
//     * @return the property value
//     */
//    public abstract Set<String> computeValue(T item);
//
//    /**
//     * Draws a legend for this property in a specified {@code Graphics2D}
//     * context and inside a specified area. The legend colors are obtained from
//     * a specified dataset and the position is identified using
//     * {@link RectangleEdge}.
//     *
//     * @param g2d the Graphics2D context into which the legend should be
//     * rendered
//     * @param direction the direction of drawing the legend
//     * @param area the area where to render the legend
//     * @param dataset used to obtain the label colors
//     */
//    @Override
//    public void drawLegend(Graphics2D g2d, RectangleEdge direction, Rectangle2D area, IDataset_OLD<? extends IDataItem_OLD> dataset) {
//
//    }
//}
