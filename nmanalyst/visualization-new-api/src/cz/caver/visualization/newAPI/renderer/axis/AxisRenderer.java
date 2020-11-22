package cz.caver.visualization.newAPI.renderer.axis;

import com.caversoft.color.Color;
import cz.caver.visualization.newAPI.axis.Axis;
import cz.caver.visualization.newAPI.axis.AxisType;
import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.dataview.DefaultDataView;
import cz.caver.visualization.newAPI.dataview.IDataView;
import cz.caver.visualization.newAPI.editable.variables.EditableBoolean;
import cz.caver.visualization.newAPI.gui.RenderArea;
import cz.caver.visualization.newAPI.gui.RenderState;
import cz.caver.visualization.newAPI.editable.variables.EditableInteger;
import cz.caver.visualization.newAPI.editable.variables.EditableProperty;
import cz.caver.visualization.newAPI.gui.Cursor;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.newAPI.properties.PropertyController;
import cz.caver.visualization.newAPI.properties.SpecialPropertyID;
import cz.caver.visualization.newAPI.renderer.AbstractDataRenderer;
import cz.caver.visualization.newAPI.renderer.IRenderer;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Insets;
import lombok.NonNull;
import org.jfree.text.TextUtilities;
import org.jfree.ui.TextAnchor;

/**
 * The axis renderer is a type of {@link IRenderer} that can render an axis for a particular property.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class AxisRenderer extends AbstractDataRenderer<IDataView<? extends IDataItem>> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The property that should be rendered by this renderer.
     */
    protected EditableProperty property = new EditableProperty(SpecialPropertyID.ID, "Axis Property", this::getView);
    /**
     * The flag determining if the axis should be always be considered as {@link CategoricalAxis}.
     */
    protected EditableBoolean discrete = new EditableBoolean(false, "Discrete");
    /**
     * The offset of the base line.
     */
    protected final EditableInteger baseline = new EditableInteger(0, "Base Line Offset");
    /**
     * The length of the tick line.
     */
    public final EditableInteger tickLineLength = new EditableInteger(3, "Tick Line Size");
    /**
     * The default font for the tick labels.
     */
    public static final Font DEFAULT_TICK_LABEL_FONT = new Font("SansSerif", Font.PLAIN, 10);
    /**
     * The axis type used by this renderer.
     */
    protected AxisType axisType;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AxisRenderer} for a specified data view. This constructor allows to set the property that
     * will be depicted on the axis as well as the type of the axis (i.e., its orientation).
     *
     * @param view     the data view that will be rendered
     * @param property the property that will be depicted on the axis (the property should be one of the properties used
     *                 in the data view)
     * @param type     the axis type (i.e., its orientation)
     */
    public AxisRenderer(@NonNull IDataView<? extends IDataItem> view, @NonNull EditableProperty property, @NonNull AxisType type) {
        super(view, "Axis " + type.getName());
        axisType = type;
        this.property = property;

        switch (type) {
            case HORIZONTAL:
                setRequiredInsets(new Insets(0, 20, 0, 20)); // TODO automatically detect
                break;
            case VERTICAL:
                setRequiredInsets(new Insets(10, 0, 10, 0));
                break;
            case CIRCULAR:
                baseline.set(50);
                break;
            default:
                break;
        }

        exposeVariable(baseline);
        exposeVariable(property);
        exposeVariable(discrete);
        exposeVariable(tickLineLength);

        // we do not use labels with axis renderer
        removeVariable(labelBy);
    }

//==============================================================================
// AbstractRenderer / IRenderer / ICanvasPainter
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public void paint(@NonNull Graphics2D g2d, @NonNull RenderArea area, @NonNull RenderState state, @NonNull Cursor cursor) {
        g2d.setColor(Color.white);
        g2d.fill(area);
        
        if (!view.isEmpty()) {
            Axis axis = view.getAxis(property.get(), false);
            // Draws the axis line.
            drawBaseLine(g2d, area);
            // Draws the axis ticks.
            drawTicks(g2d, axis, area, state);
            // Draws the axis label.
            drawLabel(g2d, area);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RenderArea getMinimumRequiredArea(@NonNull Graphics2D g2d, @NonNull RenderState state) {
        RenderArea area = super.getMinimumRequiredArea(g2d, state);
        double size = baseline.get() + tickLineLength.get() + estimateTickSize() + estimateLabelSize();

        if (axisType == AxisType.HORIZONTAL) {
            area.ensureHeightAtLeast(size);
        } else if (axisType == AxisType.VERTICAL) {
            area.ensureWidthAtLeast(size);
        }
        return area;
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Renders the axis base line.
     *
     * @param g2d  the graphics device used to paint on the canvas
     * @param area the available area for the painting
     */
    protected void drawBaseLine(@NonNull Graphics2D g2d, @NonNull RenderArea area) {
        g2d.setColor(Color.black);
        switch (axisType) {
            case HORIZONTAL:
                g2d.drawLine(
                        (int) area.getMinX(),
                        (int) area.getMinY() + baseline.get(),
                        (int) area.getMaxX(),
                        (int) area.getMinY() + baseline.get());
                break;
            case VERTICAL:
                g2d.drawLine(
                        (int) area.getMaxX() - baseline.get(),
                        (int) area.getMinY(),
                        (int) area.getMaxX() - baseline.get(),
                        (int) area.getMaxY());
                break;
            case CIRCULAR:
                double size = /*Math.min(area.getWidth(), area.getHeight())*/ baseline.get() * 2 - 1.0; // -1.0 to account for the size of the brush
                double halfSize = Math.floor(size / 2);

                g2d.drawOval(
                        (int) ((area.getCenterX() - halfSize) - 0.5f), // -0.5 to account for the size of the brush
                        (int) ((area.getCenterY() - halfSize) - 0.5f), // -0.5 to account for the size of the brush
                        (int) size,
                        (int) size);
                break;
            default:
                throw new UnsupportedOperationException("The provided axis type is not supported yet.");
        }

    }

    /**
     * Renders the axis ticks.
     *
     * @param g2d   the graphics device used to paint on the canvas
     * @param axis  the axis along witch the tick will be rendered
     * @param area  the available area for the painting
     * @param state the render state where the computed axis ticks will be stored
     */
    protected void drawTicks(@NonNull Graphics2D g2d, @NonNull Axis axis, @NonNull RenderArea area, @NonNull RenderState state) {
        state.ticks.put(axisType, axis.computeTicks(g2d, area, axisType, /*settings.getSortByProperty()*/ property.get()));

        g2d.setFont(DEFAULT_TICK_LABEL_FONT);
        g2d.setColor(Color.black);

        state.ticks.get(axisType).forEach(tick -> {
            // Draws the tick lines.
            int baseX = 0, baseY = 0, endX = 0, endY = 0;
            switch (axisType) {
                case HORIZONTAL:
                    baseX = endX = tick.getLocationInt();
                    baseY = area.getMinYInt() + baseline.get();
                    endY = baseY + tickLineLength.get();
                    break;
                case VERTICAL:
                    baseY = endY = tick.getLocationInt();
                    baseX = area.getMaxXInt() - baseline.get();
                    endX = baseX - tickLineLength.get();
                    break;
                case CIRCULAR:
                    double angle = tick.getLocation();
                    double radius = baseline.get();
                    baseX = (int) (area.getCenterX() + radius * Math.cos(angle));
                    baseY = (int) (area.getCenterY() + radius * Math.sin(angle));
                    endX = (int) (area.getCenterX() + (radius + tickLineLength.get()) * Math.cos(angle));
                    endY = (int) (area.getCenterY() + (radius + tickLineLength.get()) * Math.sin(angle));
                    break;
                default:
                    throw new UnsupportedOperationException("The provided axis type is not supported yet.");
            }
            g2d.drawLine(baseX, baseY, endX, endY);

            // Draws the tick labels.
            int labelX = 0, labelY = 0;
            TextAnchor anchor = TextAnchor.CENTER;
            switch (axisType) {
                case HORIZONTAL:
                    labelX = tick.getLocationInt();
                    labelY = endY;
                    anchor = TextAnchor.TOP_CENTER;
                    break;
                case VERTICAL:
                    labelX = endX;
                    labelY = tick.getLocationInt();
                    anchor = TextAnchor.CENTER_RIGHT;
                    break;
                case CIRCULAR:
                    double angle = tick.getLocation();
                    double radius = baseline.get() + tickLineLength.get() + 5;
                    labelX = (int) (area.getCenterX() + radius * Math.cos(angle));
                    labelY = (int) (area.getCenterY() + radius * Math.sin(angle));

                    if (angle < Math.PI / 2) {
                        anchor = TextAnchor.CENTER_LEFT;
                    } else if (angle < Math.PI) {
                        anchor = TextAnchor.CENTER_RIGHT;
                    } else if (angle < Math.PI * 3 / 2) {
                        anchor = TextAnchor.CENTER_RIGHT;
                    } else {
                        anchor = TextAnchor.CENTER_LEFT;
                    }
                    break;
                default:
                    throw new UnsupportedOperationException("The provided axis type is not supported yet.");
            }
            TextUtilities.drawAlignedString(tick.getLabel(), g2d, labelX, labelY, anchor);
        });
    }

    /**
     * Renders the axis label.
     *
     * @param g2d  the graphics device used to paint on the canvas
     * @param area the available area for the painting
     */
    protected void drawLabel(@NonNull Graphics2D g2d, @NonNull RenderArea area) {
        TextAnchor anchor = TextAnchor.CENTER;
        int offset = baseline.get() + tickLineLength.get() + estimateTickSize();
        int labelX = 0, labelY = 0;
        double angle = 0;
        switch (axisType) {
            case HORIZONTAL:
                labelX = area.getCenterXInt();
                labelY = area.getMinYInt() + offset;
                anchor = TextAnchor.TOP_CENTER;
                break;
            case VERTICAL:
                labelX = area.getMaxXInt() - offset;
                labelY = area.getCenterYInt();
                anchor = TextAnchor.BOTTOM_CENTER;
                angle = -Math.PI / 2.f;
                break;
            case CIRCULAR:
                labelX = area.getCenterXInt();
                labelY = area.getCenterYInt();
                anchor = TextAnchor.CENTER;
                break;
            default:
                throw new UnsupportedOperationException("Not supported yet.");
        }

        String label = PropertyController.getDefault().getProperty(property.get()).getName();
        TextUtilities.drawRotatedString(label, g2d, labelX, labelY, anchor, angle, anchor);
    }

    /**
     * Estimates the tick bounding box size.
     *
     * @return the tick bounding box size
     */
    private int estimateTickSize() {

        switch (axisType) {
            case HORIZONTAL:
                break;
            case VERTICAL:
                break;
            case CIRCULAR:
                break;
            default:
                throw new UnsupportedOperationException("Not supported yet.");
        }

//        Rectangle2D bounds = g2d.getFontMetrics().getStringBounds(tick.getLabel(), g2d);
        // largesTickBounds.setFrame(
        //        0, 0,
        //        Math.max(largesTickBounds.getWidth(), bounds.getWidth()),
        //         Math.max(largesTickBounds.getHeight(), bounds.getHeight()));
        return 30;
    }

    /**
     * Estimates the label bounding box size.
     *
     * @return the tick bounding box size
     */
    private int estimateLabelSize() {
        return 20;
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Sets a new property whose axis will be rendered using this renderer. The listeners will be notified that the
     * repaint is necessary.
     *
     * @param property the new property
     */
    public void setProperty(@NonNull IPropertyID property) {
        this.property.set(property);
    }

//    /**
//     * Returns an instance of the editable settings that is used by this axis renderer.
//     *
//     * @return the editable settings
//     */
//    public EditableAxisSettings getSettings() {
//        return settings;
//    }
}
