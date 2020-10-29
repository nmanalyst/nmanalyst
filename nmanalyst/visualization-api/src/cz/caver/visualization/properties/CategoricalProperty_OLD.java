package cz.caver.visualization.properties;

import com.caversoft.color.Color;
import com.caversoft.core.utilities.CodeUtils;
import cz.caver.visualization.Utilities;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.geom.Rectangle2D;
import java.util.AbstractMap.SimpleEntry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jfree.chart.axis.Axis;
import org.jfree.ui.RectangleEdge;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;

/**
 * The base class for all properties that cannot be measured using scalar values
 * but can take one of a limited number of possible values.
 *
 * @param <T> the type of data items on which the property can be defined
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class CategoricalProperty_OLD<T extends IDataItem_OLD> extends GenericProperty {

    /**
     * The possible property values with corresponding colors.
     */
    private final Map<String, Color> values;
    /**
     * The default color scheme.
     */
    protected final List<Color> colorScheme = new ArrayList<>();

    /**
     * Constructs an empty, non-cacheable categorical property.
     *
     * @throws IllegalArgumentException if {@code identifier} is {@code null}
     */
    public CategoricalProperty_OLD() {
        this(new HashMap<String, Color>(), false);
    }

    /**
     * Constructs an empty categorical property.
     *
     * @param cacheable the flag determining whether the property value should
     * be cached in data item after the first access
     *
     * @throws IllegalArgumentException if {@code identifier} is {@code null}
     */
    public CategoricalProperty_OLD(boolean cacheable) {
        this(new HashMap<String, Color>(), cacheable);
    }

    /**
     * Constructs a non-cacheable categorical property with specified possible
     * values and corresponding colors.
     *
     * @param values possible values with corresponding colors
     * @param cacheable the flag determining whether the property value should
     * be cached in data item after the first access
     *
     * @throws IllegalArgumentException if any of the parameters is {@code null}
     */
    public CategoricalProperty_OLD(Map<String, Color> values, boolean cacheable) {
        super(cacheable);
        this.values = CodeUtils.requireNonNull(values, "values");
    }

    /**
     * Adds a new possible value and corresponding color that the property can
     * acquire.
     *
     * @param value the new value to be added
     * @param color the corresponding color
     * @throws IllegalStateException if the value was already added.
     */
    public void addValue(String value, Color color) {
        if (values.containsKey(value)) {
            throw new IllegalStateException("The property value (" + value + ") is already registered with the following color (" + values.get(value).toString() + ").");
        }
        values.put(value, color);
    }

    /**
     * Returns a color representing a given property value. In case the value is
     * not presented a random bright color is generated and the property is
     * stored in the lookup table for the future reference.
     *
     * @param value the property value
     * @return the color representing the property value
     */
    public Paint getColor(String value) {
        if (!values.containsKey(value)) {
            if (values.size() >= colorScheme.size()) {
                values.put(value, Color.randomBright());
            } else {
                values.put(value, colorScheme.get(values.size()));
            }
        }
        return values.get(value).toColor();
    }

    /**
     * Returns the set of all possible values this property may acquire.
     *
     * @return the set of all possible values
     */
    public Set<String> getPossibleValues() {
        return values.keySet();
    }

    /**
     * Computes a value of this property for a specified data item.
     *
     * @param item the data item for which the property value is requested
     * @return the property value
     */
    public abstract String computeValue(T item);

    /**
     * Draws a legend for this property in a specified {@code Graphics2D}
     * context and inside a specified area. The legend colors are obtained from
     * a specified dataset and the position is identified using
     * {@link RectangleEdge}.
     *
     * @param g2d the Graphics2D context into which the legend should be
     * rendered
     * @param direction the direction of drawing the legend
     * @param area the area where to render the legend
     * @param dataset used to obtain the label colors
     */
    @Override
    @Deprecated
    public void drawLegend(Graphics2D g2d, RectangleEdge direction, Rectangle2D area, IDataset<? extends IDataItem_OLD> dataset) {
        int MARK_MARGIN = 5;
        int MARK_SIZE = 8;
        int TITLE_PADDING = 8;

        // Renders the title.
        g2d.setFont(Axis.DEFAULT_AXIS_LABEL_FONT);
        g2d.setPaint(Axis.DEFAULT_AXIS_LABEL_PAINT);
        int titleFontheight = g2d.getFontMetrics().getHeight();
        g2d.drawString(getName(), (int) (area.getCenterX() - g2d.getFontMetrics().stringWidth(getName()) / 2.f), (int) area.getY() + titleFontheight);

        // Updates the avaiable area
        area = Utilities.addSpace(area, -titleFontheight - TITLE_PADDING, RectangleEdge.TOP);

        // Finds the longest label.
        Set<String> labels = dataset.getPropertyCategoricalValues((CategoricalProperty_OLD<IDataItem_OLD>) this, true);
        String longestLabel = "";
        for (String label : labels) {
            if (label.length() > longestLabel.length()) {
                longestLabel = label;
            }
        }

        // Determines the font size.
//        Rectangle2D maximumTextArea = null;
//        if (direction == RectangleEdge.TOP || direction == RectangleEdge.BOTTOM) {
//            maximumTextArea = new Rectangle2D.Double(area.getX(), area.getY(), area.getWidth(), area.getHeight());
//        } else if (direction == RectangleEdge.LEFT || direction == RectangleEdge.RIGHT) {
//            maximumTextArea = new Rectangle2D.Double(area.getX(), area.getY(), area.getWidth(), area.getHeight() / labels.size());
//        }
//        Utilities.addSpace(maximumTextArea, -MARK_SIZE - MARK_MARGIN * 2, RectangleEdge.LEFT);
//        g2d.setFont(font);
//        g2d.setFont(Utilities.scaleFont(g2d, g2d.getFont(), longestLabel, maximumTextArea, 3, 16));
        List<SimpleEntry<Rectangle2D, String>> labelBlocks = new ArrayList<>();
        for (String label : labels) {
            Rectangle2D labelBlock = g2d.getFontMetrics().getStringBounds(label, g2d);
            labelBlock = Utilities.addSpace(labelBlock, MARK_SIZE + (2 * MARK_MARGIN), RectangleEdge.LEFT);
            labelBlocks.add(new SimpleEntry(labelBlock, label));
        }

        // Renders the label blocks.
        float offsetX = 0, offsetY = 0;
        for (SimpleEntry<Rectangle2D, String> labelBlock : labelBlocks) {
            // drop to the new line if needed
            if (offsetX + labelBlock.getKey().getWidth() > area.getWidth()) {
                offsetY += labelBlock.getKey().getHeight();
                offsetX = 0;
            }

            float x = (int) area.getMinX() + offsetX;
            float y = (int) area.getMinY() + offsetY;

            offsetX += labelBlock.getKey().getWidth();

            g2d.setPaint(getColor(labelBlock.getValue()));
            Rectangle2D block = new Rectangle2D.Double(x, y + (labelBlock.getKey().getHeight() / 2 - MARK_SIZE / 2), MARK_SIZE, MARK_SIZE);
            g2d.fill(block);
            g2d.drawString(labelBlock.getValue(),
                    x + MARK_SIZE + MARK_MARGIN,
                    y + g2d.getFontMetrics().getAscent() - 1); // -1 because it looks better
        }
    }
}
