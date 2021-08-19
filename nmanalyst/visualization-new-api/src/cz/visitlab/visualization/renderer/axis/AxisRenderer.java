package cz.visitlab.visualization.renderer.axis;

import com.caversoft.color.Color;
import cz.visitlab.visualization.axis.Axis;
import cz.visitlab.visualization.axis.AxisType;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.dataview.DefaultDataView;
import cz.visitlab.visualization.dataview.IDataView;
import cz.visitlab.visualization.editable.variables.EditableBoolean;
import cz.visitlab.visualization.gui.RenderArea;
import cz.visitlab.visualization.gui.RenderState;
import cz.visitlab.visualization.editable.variables.EditableInteger;
import cz.visitlab.visualization.editable.variables.EditableProperty;
import cz.visitlab.visualization.gui.Cursor;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.Property;
import cz.visitlab.visualization.properties.PropertyController;
import cz.visitlab.visualization.properties.SpecialPropertyID;
import cz.visitlab.visualization.renderer.AbstractDataRenderer;
import cz.visitlab.visualization.renderer.IRenderer;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Insets;
import lombok.NonNull;
import org.jfree.text.TextUtilities;
import org.jfree.ui.TextAnchor;

/**
 * The axis renderer is a type of {@link IRenderer} that can render an axis for a particular property.
 *
 * @param <T> the type of data view that can be rendered with this renderer
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class AxisRenderer<T extends IDataView<? extends IDataItem>> extends AbstractDataRenderer<T> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The property defining an axis rendered by this renderer.
     */
    protected final EditableProperty property = new EditableProperty(SpecialPropertyID.ID, "Axis Property", this::getAvailableProperties);
    /**
     * The flag determining whether the axis should be always be considered as {@link CategoricalAxis}.
     */
    protected final EditableBoolean discrete = new EditableBoolean(false, "Discrete");
    /**
     * The flag determining whether the base line will be rendered or not.
     */
    protected final EditableBoolean showBaseLine = new EditableBoolean(true, "Draw Base Line");
    /**
     * The offset of the base line.
     */
    protected final EditableInteger baselineOffset = new EditableInteger(3, "Base Line Offset");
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
     * Constructs a new {@link AxisRenderer} for a specified data view. This constructor allows to set a property that
     * will be depicted on the axis as well as a type of the axis (i.e., its orientation).
     *
     * @param view     the data view that will be rendered
     * @param property the property that will be depicted on the axis
     * @param type     the axis type (i.e., its orientation)
     */
    public AxisRenderer(@NonNull T view, @NonNull IPropertyID property, @NonNull AxisType type) {
        super(view, "Axis " + type.getName());
        axisType = type;
        this.property.set(property);
        // We used default property color to be consistent across all visualizations
        Property prop = PropertyController.getDefault().getProperty(property);
        if (prop != null) {
            this.color.set(prop.getDefaultColor());
        }
        this.useCustomColor.set(true);

        switch (type) {
            case HORIZONTAL:
                setRequiredInsets(new Insets(0, 20, 0, 20)); // TODO automatically detect
                break;
            case VERTICAL:
                setRequiredInsets(new Insets(10, 0, 10, 0));
                break;
            case CIRCULAR:
                baselineOffset.set(50);
                break;
            default:
                break;
        }

        exposeVariable(baselineOffset);
        exposeVariable(this.property);
        exposeVariable(discrete);
        exposeVariable(tickLineLength);

        // we do not use labels with axis renderer
        removeVariable(labelBy);
        removeVariable(colorBy);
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
            Axis axis = view.getAxis(property.get(), discrete.get());
            // Draws the axis line.
            if (showBaseLine.get()) {
                drawBaseLine(g2d, area);
            }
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
        double size = baselineOffset.get() + tickLineLength.get() + estimateTickSize(g2d) + estimateLabelSize();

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
        g2d.setColor(color.get().toColor()); // TODO: gradient for colorBy property?

        switch (axisType) {
            case HORIZONTAL:
                g2d.drawLine((int) area.getMinX(),
                        (int) area.getMinY() + baselineOffset.get(),
                        (int) area.getMaxX(),
                        (int) area.getMinY() + baselineOffset.get());
                break;
            case VERTICAL:
                g2d.drawLine((int) area.getMaxX() - baselineOffset.get(),
                        (int) area.getMinY(),
                        (int) area.getMaxX() - baselineOffset.get(),
                        (int) area.getMaxY());
                break;
            case CIRCULAR:
                double size = /*Math.min(area.getWidth(), area.getHeight())*/ baselineOffset.get() * 2 - 1.0; // -1.0 to account for the size of the brush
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
        g2d.setFont(DEFAULT_TICK_LABEL_FONT);
        g2d.setColor(color.get().toColor());

        state.ticks.put(axisType, axis.computeTicks(g2d, area, axisType, /*settings.getSortByProperty()*/ property.get()));
        state.ticks.get(axisType).forEach(tick -> drawTick(tick, g2d, axis, area, state));
    }

    /**
     * Renders a specified axis tick.
     *
     * @param tick  the axis tick to render
     * @param g2d   the graphics device used to paint on the canvas
     * @param axis  the axis along witch the tick will be rendered
     * @param area  the available area for the painting
     * @param state the render state where the computed axis ticks will be stored
     */
    protected void drawTick(@NonNull AxisTick tick, @NonNull Graphics2D g2d, @NonNull Axis axis, @NonNull RenderArea area, @NonNull RenderState state) {
        if (!useCustomColor.get()) {
            g2d.setColor(axis.getColor(tick.getValue()).toColor());
        }

        // Draws the tick line.
        int baseX = 0, baseY = 0, endX = 0, endY = 0;
        switch (axisType) {
            case HORIZONTAL:
                baseX = endX = tick.getLocationInt();
                baseY = area.getMinYInt() + baselineOffset.get();
                endY = baseY + tickLineLength.get();
                break;
            case VERTICAL:
                baseY = endY = tick.getLocationInt();
                baseX = area.getMaxXInt() - baselineOffset.get();
                endX = baseX - tickLineLength.get();
                break;
            case CIRCULAR:
                double angle = tick.getLocation();
                double radius = baselineOffset.get();
                baseX = (int) (area.getCenterX() + radius * Math.cos(angle));
                baseY = (int) (area.getCenterY() + radius * Math.sin(angle));
                endX = (int) (area.getCenterX() + (radius + tickLineLength.get()) * Math.cos(angle));
                endY = (int) (area.getCenterY() + (radius + tickLineLength.get()) * Math.sin(angle));
                break;
            default:
                throw new UnsupportedOperationException("The provided axis type is not supported yet.");
        }
        g2d.drawLine(baseX, baseY, endX, endY);

        // Draws the tick label.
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
                double radius = baselineOffset.get() + tickLineLength.get() + 5;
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
    }

    /**
     * Renders the axis label.
     *
     * @param g2d  the graphics device used to paint on the canvas
     * @param area the available area for the painting
     */
    protected void drawLabel(@NonNull Graphics2D g2d, @NonNull RenderArea area) {
        g2d.setFont(DEFAULT_TICK_LABEL_FONT); // TODO: separate label font?
        g2d.setColor(color.get().toColor());

        TextAnchor anchor = TextAnchor.CENTER;
        int offset = baselineOffset.get() + tickLineLength.get() + estimateTickSize(g2d);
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
     * @param g2d the graphics device used to paint on the canvas
     *
     * @return the tick bounding box size
     */
    private int estimateTickSize(@NonNull Graphics2D g2d) {

        //double max = view.getMax(property.get());
        //double min = view.getMin(property.get());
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
     * Estimates bounding box size for the label.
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
     * Returns the property defining an axis rendered by this renderer.
     *
     * @return the axis property
     */
    public IPropertyID getAxisProperty() {
        return property.get();
    }

    /**
     * Returns the editable property defining axis rendered by this renderer.
     * <p>
     * The primary use case for this method is to enable changing the value programmatically outside the UI. It also
     * allows linking this variable with other variables from different renderers.
     *
     * @return the editable property that is defining axis rendered by this renderer
     */
    public EditableProperty getEditableAxisProperty() {
        return property;
    }
    
    /**
     * Returns the editable flag that defines the baseline offset.
     * <p>
     * The primary use case for this method is to enable changing the value programmatically outside the UI. It also
     * allows linking this variable with other variables from different renderers.
     *
     * @return the editable property that is defining axis rendered by this renderer
     */
    public EditableInteger getEditableBaselineOffset() {
        return baselineOffset;
    }

    /**
     * Sets a new property defining the axis rendered by this renderer.
     *
     * @param property the new property
     */
    public void setAxisProperty(@NonNull IPropertyID property) {
        this.property.set(property);
    }

    /**
     * Sets a new value for the flag determining whether the base line will be rendered.
     *
     * @param value the new value to set
     */
    public void setDrawBaseLine(boolean value) {
        this.showBaseLine.set(value);
    }

}
