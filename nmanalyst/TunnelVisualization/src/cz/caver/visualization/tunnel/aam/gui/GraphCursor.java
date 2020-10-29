package cz.caver.visualization.tunnel.aam.gui;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import org.jfree.chart.axis.ValueAxis;
import org.jfree.chart.plot.ValueMarker;
import org.jfree.ui.RectangleEdge;

/**
 * The basic representation of a vertical movable cursor that can be used to
 * highlight a part of the AnimoAminoMiner visualization or select a place of
 * interest where the MoleCollar representation should be computed.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class GraphCursor extends ValueMarker {

    /**
     * The default color of an inactive cursor.
     */
    public final static Color CURSOR_COLOR = Color.gray;
    /**
     * The default color of an active cursor.
     */
    public final static Color CURSOR_ACTIVE_COLOR = Color.red;
    /**
     * The default invalid value.
     */
    public final static double INVALID_VALUE = Double.MIN_VALUE;

    /**
     * Flag which determines whether the cursor is active, i.e., whether it is
     * being moved.
     */
    private boolean active;

    /**
     * Constructs a new cursor at invalid distance from the beginning of a
     * visualization.
     */
    public GraphCursor() {
        super(INVALID_VALUE);
    }

    /**
     * Constructs a new cursor at a given distance from the beginning of a
     * visualization.
     *
     * @param value the requested distance of the new cursor
     */
    public GraphCursor(double value) {
        super(value);
    }

    /**
     * Returns a current value of a flag that determines whether the cursor is
     * active, i.e., whether it is being moved.
     *
     * @return {@code true} if the cursor is active; {@code false} otherwise
     */
    public boolean isActive() {
        return active;
    }

    /**
     * Sets a flag that determines whether the cursor is active, i.e., whether
     * it is being moved.
     *
     * @param active the new value of the flag
     */
    public void setActive(boolean active) {
        this.active = active;
    }

    /**
     * Renders the cursor into a given Graphics2D context. The cursor is drawn
     * only if its value is not invalid.
     *
     * @param g2d the Graphics2D context into which the cursor should be drawn
     * @param axis the axis used to determine the exact position in pixels
     * @param area the area within which the cursor should be drawn
     */
    public void draw(Graphics2D g2d, ValueAxis axis, Rectangle2D area) {
        if (getValue() != INVALID_VALUE) {
            double pixels = getPosition(axis, area);
            //g2d.drawString(String.format("%.3f", getValue()), (int) pixels + 5, (int) dataArea.getY() - 1);
            if (!active) {
                g2d.setColor(CURSOR_COLOR);
            } else {
                g2d.setColor(CURSOR_ACTIVE_COLOR);
            }
            g2d.draw(new Line2D.Double(pixels, area.getY(), pixels, area.getY() + area.getHeight()));
        }
    }

    /**
     * Returns the position of the cursor in pixels.
     *
     * @param axis the axis used to determine the exact position in pixels
     * @param area the area within which the cursor can be drawn
     * @return the position of the cursor in pixels
     */
    public double getPosition(ValueAxis axis, Rectangle2D area) {
        return axis.valueToJava2D(getValue(), area, RectangleEdge.TOP);
    }
}
