package cz.caver.visualization.gui;

import cz.caver.visualization.shapes.AbstractDataItemShape;
import cz.caver.visualization.shapes.selection.AbstractSelectionShape;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.jfree.chart.entity.EntityCollection;
import org.jfree.chart.plot.Plot;
import static org.jfree.chart.plot.Plot.MINIMUM_HEIGHT_TO_DRAW;
import static org.jfree.chart.plot.Plot.MINIMUM_WIDTH_TO_DRAW;
import org.jfree.chart.plot.PlotRenderingInfo;
import org.jfree.chart.plot.PlotState;
import org.jfree.ui.RectangleInsets;
import cz.caver.visualization.dataset.IDataset;
import cz.visitlab.visualization.DefaultColors;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.SpecialPropertyID;

/**
 * The base class that can be extended to create a visualization for some
 * dataset.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of corresponding dataset
 */
public abstract class AbstractVisPlot<T extends IDataset> extends Plot {

    /**
     * The default font used to render a custom visualization.
     */
    public static Font DEFAULT_FONT = new Font("SansSerif", Font.PLAIN, 12);
    /**
     * The default paint used to render a custom visualization.
     */
    public static Paint DEFATUL_PAINT = Color.BLACK;
    /**
     * The dataset currently rendered by this plot.
     */
    protected T dataset;
    /**
     * The flag that controls whether or not the plot will try to keep ratio
     * when rendering.
     */
    private boolean keepRatio;
    /**
     * The current selection shape.
     */
    protected AbstractSelectionShape selectionShape;
    /**
     * The current plot info.
     */
    protected PlotRenderingInfo info;
    /**
     * The coloring property that can be used to color the data items.
     */
    protected IPropertyID coloringPropertyID = SpecialPropertyID.ID;

    /**
     * The collection of rendered shapes.
     */
    //protected final Set<AbstractDataItemShape> shapes = new HashSet<>();
    /**
     * Constructs a new plot with specified values.
     *
     * @param dataset the dataset to be rendered; can be {@code null}
     * <p>
     * TODO: consider forcing dataset to be NOT NULL
     */
    public AbstractVisPlot(T dataset) {
        this(dataset, false);
    }

    /**
     * Constructs a new plot with specified values.
     * <p>
     * TODO remove the keepRatio as it is not used anymore
     *
     * @param dataset the dataset to be rendered; can be {@code null}
     * @param keepRatio the flag that controls whether or not the plot will try
     * to keep ratio
     */
    public AbstractVisPlot(T dataset, boolean keepRatio) {
        setNoDataMessage("There are no data items to display, please either compute some data first or select the correct structure context.");
        setDataset(dataset);
        this.keepRatio = keepRatio;
    }

    /**
     * Returns a currently rendered dataset.
     *
     * @return the dataset; can be {@code null}
     */
    public T getDataset() {
        return dataset;
    }

    /**
     * Sets a new dataset to be rendered. The change listeners are automatically
     * set/unset as well.
     *
     * @param dataset the dataset to be rendered; can be {@code null}
     */
    public void setDataset(T dataset) {
        if (this.dataset != null) {
            this.dataset.removeChangeListener(this);
        }
        if (dataset != null) {
            dataset.addChangeListener(this);
        }
        this.dataset = dataset;
        fireChangeEvent();
    }

    /**
     * Sets a new plot rendering info. This method should be used only in case
     * of manual calling of {@link #draw(Graphics2D, Rectangle2D)} method.
     *
     * @param info the new info to be set
     */
    public void setInfo(PlotRenderingInfo info) {
        this.info = info;
    }

    /**
     * {@inheritDoc} TODO: maybe fix this
     */
    @Override
    public String getPlotType() {
        return "UNKNOWN_PLOT_TYPE (TODO: FIX THIS)";
    }

    private int visibilityCheckCounter = 0;

    /**
     * Helps stabilize visibility state during dataset transitions Enhanced to
     * better handle empty states and transient conditions
     */
    protected boolean handleVisibilityInconsistency() {
        if (dataset == null) {
            return false;
        }

        // Handle possibly empty dataset
        if (dataset.isEmpty()) {
            // Allow short recovery attempt for brand new datasets
            if (visibilityCheckCounter < 1) {
                visibilityCheckCounter++;
                return true; // Try to proceed with drawing anyway
            }
            return false;
        }

        // Dataset has items but none are visible, this might be a temporary state
        if (!dataset.hasVisibleItems()) {
            // Only show the "no visible items" message if we've checked multiple times
            // This prevents flickering during dataset transitions
            if (visibilityCheckCounter > 3) {
                // We've checked multiple times - probably a real visibility issue
                visibilityCheckCounter = 0; // Reset for next time
                return false; // Don't proceed - show the no data message
            } else {
                // Increment counter and try to recover visibility
                visibilityCheckCounter++;

                // Try to make items visible
                dataset.showDataItems();

                // If we've recovered visibility, proceed with drawing
                if (dataset.hasVisibleItems()) {
                    visibilityCheckCounter = 0;
                    return true; // Proceed with drawing
                } else if (visibilityCheckCounter == 1) {
                    // On first check, just try to continue drawing anyway
                    return true;
                } else {
                    return false;
                }
            }
        } else {
            // Reset counter when visibility is good
            visibilityCheckCounter = 0;
            return true; // Normal case - have visible items
        }
    }

    /**
     * Enhanced draw method with better handling of dataset state transitions
     */
    @Override
    public void draw(Graphics2D g2d, Rectangle2D area, Point2D anchor, PlotState parentState, PlotRenderingInfo info) {
        // Standard size check
        if (area.getWidth() <= MINIMUM_WIDTH_TO_DRAW || area.getHeight() <= MINIMUM_HEIGHT_TO_DRAW) {
            return;
        }

        // Graphics setup
        g2d.setRenderingHint(
                RenderingHints.KEY_FRACTIONALMETRICS,
                RenderingHints.VALUE_FRACTIONALMETRICS_ON);

        // Area adjustment
        RectangleInsets insets = getInsets();
        insets.trim(area);
        Rectangle2D dataArea = integerise(area);

        // Info setup
        this.info = info;
        if (info != null) {
            info.setPlotArea(area);
            info.setDataArea(dataArea);
        }

        // Entity creation
        createAndAddEntity((Rectangle2D) dataArea.clone(), info, getToolTipText(), null);

        // Check for null dataset - show clean message
        if (dataset == null) {
            drawBackground(g2d, dataArea);
            drawOutline(g2d, dataArea);
            drawNoDataMessage(g2d, area);
            return;
        }

        // Draw background elements
        drawBackground(g2d, dataArea);
        drawOutline(g2d, dataArea);

        // Enhanced dataset visibility check
        boolean hasItems = !dataset.isEmpty();
        boolean hasVisibleItems = dataset.hasVisibleItems();
        boolean shouldProceed = hasItems && (hasVisibleItems || handleVisibilityInconsistency());

        if (!shouldProceed) {
            // Determine appropriate message based on dataset state
            String originalMessage = getNoDataMessage();
            String messageToShow;

            if (!hasItems) {
                messageToShow = "There are no data items to display, please compute some data first.";
            } else {
                messageToShow = "There are no data items satisfying the defined criteria.";
            }

            setNoDataMessage(messageToShow);
            drawNoDataMessage(g2d, area);
            setNoDataMessage(originalMessage);
            return;
        }

        // Proceed with normal drawing when we have data
        Shape savedClip = g2d.getClip();
        g2d.setClip(dataArea);
        g2d.setFont(DEFAULT_FONT);
        g2d.setPaint(DEFATUL_PAINT);
        AffineTransform savedTransrom = g2d.getTransform();

        // Core rendering logic
        draw(g2d, dataArea);

        // Restore graphics state
        g2d.setTransform(savedTransrom);
        g2d.setClip(dataArea);

        // Draw selection shape if present
        if (this.selectionShape != null) {
            g2d.setColor(DefaultColors.SELECTOR_SHAPE.toColor());
            Shape shape = selectionShape.getShape();
            g2d.fill(shape);
            g2d.draw(shape);
        }

        // Restore original clip
        g2d.setClip(savedClip);
    }

    /**
     * Registers a new data item shape.
     * <p>
     * The registered data item shapes can receive hovering and clicking events.
     *
     * @param shape the data item shape to be registered
     */
    public void registerDataItemShape(AbstractDataItemShape shape) {
        if (info != null && info.getOwner() != null) {
            EntityCollection entities = info.getOwner().getEntityCollection();
            if (entities != null) {
                entities.add(shape);
            }
        }
    }

    /**
     * Registers data item shapes.
     * <p>
     * The registered data item shapes can receive hovering and clicking events.
     *
     * @param shapes the data item shapes to be registered
     */
    public void registerDataItemShapes(List<AbstractDataItemShape> shapes) {
        shapes.forEach((shape) -> {
            registerDataItemShape(shape);
        });
    }

    /**
     * Sets a new coloring property by an ID.
     *
     * @param propertyID the ID of a property that will be used to color the
     * data items
     */
    public void setColoringPropertyID(IPropertyID propertyID) {
        this.coloringPropertyID = propertyID;
        fireChangeEvent();
    }

    /**
     * Returns the tool tip text that should be displayed when hovering over the
     * empty part of the plot.
     * <p>
     * By default it returns an information about selection shortcut.
     *
     * @return the tool tip text; can be {@code null}
     */
    protected String getToolTipText() {
        return "Selection: Ctrl + Left Mouse Button";
    }

    /**
     * Draws a custom visualization into a specified Graphics2D context and in a
     * specified area.
     *
     * @param g2d the Graphics2D context in which to paint
     * @param area the area allocated for drawing
     */
    protected abstract void draw(Graphics2D g2d, Rectangle2D area);

    /**
     * Returns a collection of currently rendered data item shapes.
     *
     * @return the collection of shapes
     */
    public Set<AbstractDataItemShape> getShapes() {
        Set<AbstractDataItemShape> shapes = new HashSet<>();
        if (info != null && info.getOwner() != null) {
            EntityCollection entities = info.getOwner().getEntityCollection();
            for (int i = 0; i < entities.getEntityCount(); i++) {
                if (entities.getEntity(i) instanceof AbstractDataItemShape) {
                    shapes.add((AbstractDataItemShape) entities.getEntity(i));
                }
            }
        }

        return shapes;
    }

    /**
     * Sets a new selection shape.
     *
     * @param selectionShape the new selection shape
     */
    public void setSelectionShape(AbstractSelectionShape selectionShape) {
        this.selectionShape = selectionShape;
        fireChangeEvent();
    }

    /**
     * Trims a rectangle to integer coordinates.
     *
     * @param rect the incoming rectangle.
     *
     * @return A rectangle with integer coordinates.
     */
    protected Rectangle integerise(Rectangle2D rect) {
        int x0 = (int) Math.ceil(rect.getMinX());
        int y0 = (int) Math.ceil(rect.getMinY());
        int x1 = (int) Math.floor(rect.getMaxX());
        int y1 = (int) Math.floor(rect.getMaxY());
        return new Rectangle(x0, y0, (x1 - x0), (y1 - y0));
    }

}
