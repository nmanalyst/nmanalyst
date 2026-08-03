package cz.caver.visualization.matrix;

import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.gui.AbstractVisPlot;
import cz.caver.visualization.properties.PropertyValue_OLD;
import cz.caver.visualization.shapes.RectangularCrossDataItemShape;
import cz.caver.visualization.shapes.RectangularDataItemShape;
import cz.caver.visualization.shapes.SimpleDataItemShape;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.util.List;
import org.jfree.ui.RectangleEdge;

/**
 * The general matrix visualization.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class MatrixPlot extends AbstractVisPlot<IMatrixDataset> {

    /**
     * The predefined block width.
     */
    protected double BLOCK_WIDTH;
    /**
     * The predefined block height.
     */
    protected double BLOCK_HEIGHT;
    /**
     * Width reserved for the row-axis labels.
     * <p>
     * WARNING, FIGURE REPRODUCIBILITY: this field ONLY EVER GROWS. It is
     * initialised to 0 and updated in draw() exclusively via
     * {@code Math.max(stringWidth(rowKey), LEFT_AXIS_SIZE)}, and is NEVER RESET
     * between draws or between datasets. Once a dataset with wider row labels has
     * been displayed, this value stays at that maximum for the lifetime of the
     * plot instance.
     * <p>
     * Consequence: the matrix width, the block pitch, and the position of the row
     * label strip all depend on WHAT WAS LOADED EARLIER IN THE SESSION, not only on
     * the data currently shown. Two sessions that display the same dataset can
     * produce different plot geometry, and a figure captured after browsing a
     * wider-labelled dataset will not match one captured from a fresh start.
     * <p>
     * For any published figure, capture from a freshly started session with only
     * the dataset of interest loaded.
     */
    public float LEFT_AXIS_SIZE = 0;
    /**
     * Height reserved for the column-axis labels.
     * <p>
     * WARNING, FIGURE REPRODUCIBILITY: same monotonic-growth behaviour as
     * {@link #LEFT_AXIS_SIZE}. Updated only via
     * {@code Math.max(stringWidth(columnKey), TOP_AXIS_SIZE)} and never reset.
     * <p>
     * This one additionally sets the y origin of the row band, since row j is drawn
     * at {@code area.getY() + TOP_AXIS_SIZE + 2*INNER_AXIS_OFFSET + j*BLOCK_HEIGHT},
     * so a stale larger value shifts every row downward for the rest of the session
     * and moves the sphere-header hit-test bands with it.
     */
    public float TOP_AXIS_SIZE = 0;

    private boolean isNormalModeView = false;

    private Font customFont;

    /**
     * Constructs a new matrix plot.
     *
     * @param dataset the contact zone to be depicted
     */
    public MatrixPlot(IMatrixDataset dataset) {
        super(dataset);
    }

    public void setFont(Font newFont) {
        // Store the new font
        this.customFont = newFont;
        // Redraw the plot
        fireChangeEvent();
    }

    public Font getFont() {
        return customFont;
    }

    /**
     * Safe legend rendering method that handles exceptions
     */
    protected void drawLegendSafely(Graphics2D g2d, RectangleEdge edge, Rectangle2D legendArea) {
        if (dataset == null || dataset.getZProperty() == null) {
            return;
        }

        try {
            dataset.getZProperty().drawLegend(g2d, edge, legendArea, dataset);
        } catch (IllegalArgumentException ex) {
            // Property not present in dataset, draw a placeholder
            g2d.setColor(new Color(240, 240, 240));
            g2d.fill(legendArea);
            g2d.setColor(Color.GRAY);
            g2d.draw(legendArea);

            g2d.setColor(Color.DARK_GRAY);
            g2d.setFont(g2d.getFont().deriveFont(10f));
            g2d.drawString("Data still loading...",
                    (float) (legendArea.getX() + 5),
                    (float) (legendArea.getY() + legendArea.getHeight() / 2));
        } catch (Exception ex) {
            //LOG.warn("Error drawing legend: " + ex.getMessage());
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void draw(Graphics2D g2d, Rectangle2D area) {
        // ============ FIX: Add null safety check ============
        if (dataset == null) {
            // Draw empty state
            g2d.setColor(new Color(250, 250, 250));
            g2d.fill(area);
            return;
        }

        List<PropertyValue_OLD> rowKeys = dataset.getRowKeys();
        List<PropertyValue_OLD> columnKeys = dataset.getColumnKeys();

        // ============ FIX: Also check for empty keys ============
        if (rowKeys == null || rowKeys.isEmpty() || columnKeys == null || columnKeys.isEmpty()) {
            g2d.setColor(new Color(250, 250, 250));
            g2d.fill(area);
            return;
        }

/////////////// VERSION WITH VERTICAL LEGEND ON TOP ///////////////
//        // Various legend settings.
//        int LEGEND_HEIGHT = 60;
//        int LEGEND_WIDHT = 200;
//        int LEGEND_TOP_PADDING = 10;
//
//        // Renders the legend.
//        Rectangle2D legend = new Rectangle2D.Double(area.getWidth() - LEGEND_WIDHT, LEGEND_TOP_PADDING, LEGEND_WIDHT, LEGEND_HEIGHT);
//        dataset.getZProperty().drawLegend(g2d, RectangleEdge.TOP, legend, dataset);
//
//        // updates the area explucing the legend
//        area.setFrame(area.getX(), area.getY() + LEGEND_HEIGHT + LEGEND_TOP_PADDING, area.getWidth(), area.getHeight() - LEGEND_HEIGHT - LEGEND_TOP_PADDING);
/////////////// END OF VERSION WITH VERTICAL LEGEND ON TOP  ///////////////         
/////////////// VERSION WITH VERTICAL LEGEND ON RIGHT SIDE ///////////////
        // Various legend settings.
        int LEGEND_HEIGHT = 200;
        int LEGEND_WIDHT = 100;
        int LEGEND_TOP_PADDING = (int) (area.getHeight() - LEGEND_HEIGHT) / 2;

        // Renders the legend.
        Rectangle2D legend = new Rectangle2D.Double(area.getWidth() - LEGEND_WIDHT, LEGEND_TOP_PADDING, LEGEND_WIDHT, LEGEND_HEIGHT);
        if (dataset == null || dataset.getZProperty() == null) {
            int a = 0;
        }
        drawLegendSafely(g2d, RectangleEdge.LEFT, legend);

        // updates the area explucing the legend
        area.setFrame(area.getX(), area.getY(), area.getWidth() - LEGEND_WIDHT, area.getHeight());
/////////////// END OF VERSION WITH VERTICAL LEGEND ON RIGHT SIDE  ///////////////     

        for (PropertyValue_OLD rowKey : rowKeys) {
            LEFT_AXIS_SIZE = Math.max(g2d.getFontMetrics().stringWidth(rowKey.stringValue()), LEFT_AXIS_SIZE);
        }

        for (PropertyValue_OLD columnKey : columnKeys) {
            TOP_AXIS_SIZE = Math.max(g2d.getFontMetrics().stringWidth(columnKey.stringValue()), TOP_AXIS_SIZE);
        }
        int INNER_AXIS_OFFSET = 5;

        float MATRIX_WIDTH = (float) (area.getWidth() - LEFT_AXIS_SIZE - 2 * INNER_AXIS_OFFSET);
        float MATRIX_HEIGHT = (float) (area.getHeight() - TOP_AXIS_SIZE - 2 * INNER_AXIS_OFFSET);
        BLOCK_WIDTH = MATRIX_WIDTH / (float) columnKeys.size();
        BLOCK_HEIGHT = MATRIX_HEIGHT / (float) rowKeys.size();

        int i = 0;
        for (PropertyValue_OLD columnKey : columnKeys) {
            Rectangle2D columnLabelRectangle = new Rectangle2D.Double(area.getX() + i * BLOCK_WIDTH, area.getY(), BLOCK_WIDTH - 1, TOP_AXIS_SIZE + 2 * INNER_AXIS_OFFSET);
            SimpleDataItemShape<? extends Shape> columnLabelShape = getColumnLabelItemShape(dataset.getColumnKeyDataItem(columnKey), columnLabelRectangle);
            registerDataItemShape(columnLabelShape);
            columnLabelShape.setRenderingStyle(true, false);
            columnLabelShape.draw(g2d);

            AffineTransform oldTransform = g2d.getTransform();
            g2d.setColor(Color.BLACK);

            if (BLOCK_WIDTH > 10) {
                float strX = (float) (area.getX() + i * BLOCK_WIDTH + BLOCK_WIDTH / 2.f) + 3;
                float strY = (float) (area.getY() + TOP_AXIS_SIZE + INNER_AXIS_OFFSET);
                g2d.rotate(Math.toRadians(-90), strX, strY);
                if (!isNormalModeView) {
                    g2d.drawString(columnKey.stringValue(), strX, strY);
                } else {
                    g2d.drawString(String.format("%.0f", columnKey.doubleValue() + 1f), strX, strY);
                }

                g2d.setTransform(oldTransform);
            }

            int j = 0;
            for (PropertyValue_OLD rowKey : rowKeys) {
                if (i == 0) {
                    g2d.setColor(Color.BLACK);
                    Rectangle2D rowLabelRectangle = new Rectangle2D.Double(
                            area.getX() + MATRIX_WIDTH,
                            TOP_AXIS_SIZE + area.getY() + j * BLOCK_HEIGHT + 2 * INNER_AXIS_OFFSET, LEFT_AXIS_SIZE + 2 * INNER_AXIS_OFFSET, BLOCK_HEIGHT - 1);
                    SimpleDataItemShape<? extends Shape> rowLabelShape = getRowLabelItemShape(dataset.getRowKeyDataItem(rowKey), rowLabelRectangle);
                    registerDataItemShape(rowLabelShape);
                    rowLabelShape.setRenderingStyle(true, false);

                    rowLabelShape.draw(g2d);

                    if (BLOCK_HEIGHT > 10) {
                        if (!isNormalModeView) {
                            g2d.drawString(rowKey.stringValue(),
                                    INNER_AXIS_OFFSET + MATRIX_WIDTH + INNER_AXIS_OFFSET,
                                    (float) (TOP_AXIS_SIZE + area.getY() + j * BLOCK_HEIGHT + 2 * INNER_AXIS_OFFSET + BLOCK_HEIGHT / 2 + g2d.getFont().getSize() / 2 - 1));
                        } else {
                            g2d.drawString(String.format("%.0f", rowKey.doubleValue()),
                                    INNER_AXIS_OFFSET + MATRIX_WIDTH + INNER_AXIS_OFFSET,
                                    (float) (TOP_AXIS_SIZE + area.getY() + j * BLOCK_HEIGHT + 2 * INNER_AXIS_OFFSET + BLOCK_HEIGHT / 2 + g2d.getFont().getSize() / 2 - 1));
                        }
                    }
                    //(float) (LEFT_AXIS_SIZE + 2 * INNER_AXIS_OFFSET + area.getY() + (j + 1) * BLOCK_HEIGHT - BLOCK_HEIGHT / 2 + g2d.getFont().getSize() / 2 - 1

                }
                //////////////////////////////////////////////////////////////////////////////////
                IDataItem_OLD pair = dataset.getPair(rowKey, columnKey);
                Rectangle2D itemArea = new Rectangle2D.Double(area.getX() + i * BLOCK_WIDTH, TOP_AXIS_SIZE + 2 * INNER_AXIS_OFFSET + area.getY() + j * BLOCK_HEIGHT, BLOCK_WIDTH - 1, BLOCK_HEIGHT - 1);
                if (pair != null && pair.isVisible()) {
                    SimpleDataItemShape<? extends Shape> itemShape = getDataItemShape(pair, itemArea);
                    registerDataItemShape(itemShape);
                    itemShape.setRenderingStyle(true, true);
                    itemShape.draw(g2d);
                } else {
                    g2d.setColor(new Color(230, 230, 230));
                    g2d.fill(itemArea);
                }
                j++;
            }
            i++;
        }
    }

    public boolean isIsNormalModeView() {
        return isNormalModeView;
    }

    public void setIsNormalModeView(boolean isNormalModeView) {
        this.isNormalModeView = isNormalModeView;
    }

    /**
     * Returns the shape that will be used to render the row axis labels.
     *
     * @param item the data item for which the shape is requested
     * @param area the allocated area for the shape in the plot
     * @return
     */
    protected SimpleDataItemShape<? extends Shape> getRowLabelItemShape(IDataItem_OLD item, Rectangle2D area) {
        return new RectangularDataItemShape(item, area, new Color(240, 240, 240), true);
    }

    /**
     * Returns the shape that will be used to render the column axis labels.
     *
     * @param item the data item for which the shape is requested
     * @param area the allocated area for the shape in the plot
     * @return
     */
    protected SimpleDataItemShape<? extends Shape> getColumnLabelItemShape(IDataItem_OLD item, Rectangle2D area) {
        return new RectangularDataItemShape(item, area, new Color(224, 236, 244), true);
    }

    /**
     * Returns the shape that will be used to render the actual data items.
     *
     * @param item the data item for which the shape is requested
     * @param area the allocated area for the shape in the plot
     * @return
     */
    public SimpleDataItemShape<? extends Shape> getDataItemShape(IDataItem_OLD item, Rectangle2D area) {
        return new RectangularCrossDataItemShape(item, area, item.getColor(dataset.getZProperty(), dataset).toColor(), true);
    }
}
