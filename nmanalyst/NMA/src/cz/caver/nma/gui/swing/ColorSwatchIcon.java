/*
 * NMAnalyst - Normal Mode Analyst
 * GUI redesign v4 step 4.
 */
package cz.caver.nma.gui.swing;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.Objects;
import javax.swing.Icon;

/**
 * A small painted square icon used as a legend swatch.
 *
 * Replaces the practice of using a fixed-size JPanel filled with a background
 * color to act as a color legend marker. Compared to the JPanel approach this
 * implementation:
 *
 *   - has an exact, declared pixel size and is not auto-bumped by GroupLayout
 *     or Matisse minimum-size logic;
 *   - renders consistently across Metal, Windows, and Nimbus L and F;
 *   - is immutable and can be safely shared between components.
 *
 * Typical usage:
 *
 *   JLabel swatch = new JLabel(new ColorSwatchIcon(Color.RED, 14));
 *
 * The icon paints a filled rectangle in the supplied color, then strokes a
 * 1-pixel border in a dimmer outline color so the swatch remains visible
 * against a panel background of similar luminance.
 *
 * HiDPI note:
 *
 * Java 8 Swing does NOT auto-scale Icon instances on HiDPI displays. A
 * ColorSwatchIcon constructed at 14 physical pixels remains 14 physical
 * pixels at 100, 125, and 150 percent system scaling. If the surrounding
 * text scales up but the swatch does not, the swatch will appear
 * progressively smaller relative to its label as scaling increases.
 *
 * The recommended workaround is to derive the size from the JLabel's font
 * at construction time, since JLabel fonts do scale with the Look and Feel.
 * See applyCorrelationSwatchIcons() in NMATopComponent for the pattern.
 */
public final class ColorSwatchIcon implements Icon {

    /** Default outline color used when none is supplied. */
    public static final Color DEFAULT_OUTLINE = new Color(96, 96, 96);

    private final Color fillColor;
    private final Color outlineColor;
    private final int width;
    private final int height;

    /**
     * Creates a square swatch of the given color and side length, using the
     * default outline color.
     *
     * @param fillColor the fill color; must not be null
     * @param size the side length in pixels; must be at least 1
     */
    public ColorSwatchIcon(Color fillColor, int size) {
        this(fillColor, size, size, DEFAULT_OUTLINE);
    }

    /**
     * Creates a rectangular swatch with explicit width, height, and outline.
     *
     * @param fillColor the fill color; must not be null
     * @param width pixel width; must be at least 1
     * @param height pixel height; must be at least 1
     * @param outlineColor the 1-pixel border color; must not be null
     */
    public ColorSwatchIcon(Color fillColor, int width, int height, Color outlineColor) {
        if (width < 1 || height < 1) {
            throw new IllegalArgumentException(
                "swatch size must be positive (was " + width + " x " + height + ")");
        }
        this.fillColor = Objects.requireNonNull(fillColor, "fillColor");
        this.outlineColor = Objects.requireNonNull(outlineColor, "outlineColor");
        this.width = width;
        this.height = height;
    }

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            // Anti-aliasing off for the rectangle so the edges are sharp.
            g2.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_OFF);
            g2.setColor(fillColor);
            g2.fillRect(x, y, width, height);
            g2.setColor(outlineColor);
            g2.drawRect(x, y, width - 1, height - 1);
        } finally {
            g2.dispose();
        }
    }

    @Override
    public int getIconWidth() {
        return width;
    }

    @Override
    public int getIconHeight() {
        return height;
    }

    @Override
    public String toString() {
        return "ColorSwatchIcon["
            + "fill=" + fillColor
            + ", outline=" + outlineColor
            + ", " + width + "x" + height
            + "]";
    }
}