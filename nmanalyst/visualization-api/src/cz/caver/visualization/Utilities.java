package cz.caver.visualization;

import com.caversoft.core.utilities.CodeUtils;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import org.jfree.ui.RectangleEdge;

/**
 * A collection of methods to deal with various visualization related actions.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class Utilities {

    /**
     * The utility function that returns a font that allows to a given text to
     * fit into a given rectangle.
     * <p>
     * TODO consider also rectangle getHeight()
     *
     * @param g2d the Graphics2D context in which to paint
     * @param baseFont the base font used to derive the new one
     * @param text the text to fit
     * @param rect the boundary rectangle
     * @param minimumFontSize the minimum allowed font
     * @param maximumFontSize the maximum allowed font
     *
     * @return the font that allows to fit the text into the given rectangle
     */
    public static Font scaleFont(Graphics2D g2d, Font baseFont, String text, Rectangle2D rect, float minimumFontSize, float maximumFontSize) {
        float fontSize = minimumFontSize;
        float step = 0.1f;

        while (fontSize <= maximumFontSize) {
            Font f1 = baseFont.deriveFont(fontSize);
            Font f2 = baseFont.deriveFont(fontSize + step);

            Rectangle2D r1 = g2d.getFontMetrics(f1).getStringBounds(text, g2d);
            Rectangle2D r2 = g2d.getFontMetrics(f2).getStringBounds(text, g2d);

            // did not fit there in the firts place
            if (r1.getWidth() > rect.getWidth() || r1.getHeight() > rect.getHeight()) {
                return f1;
            }

            // the next one will not fit
            if ((r1.getWidth() < rect.getWidth() && r1.getHeight() < rect.getHeight())
                    && (r2.getWidth() > rect.getWidth() || r2.getHeight() > rect.getHeight())) {
                return f1;
            }
            fontSize += step;
        }

        return baseFont.deriveFont(maximumFontSize);

        //        double width = g2d.getFontMetrics(baseFont).getStringBounds(text, g2d).getWidth();
        //        float fontSize = (float) Math.min(rect.getHeight(), (baseFont.getSize2D() * rect.getWidth() / width));
        //        return baseFont.deriveFont(Math.max(minimumFontSize, Math.min(maximumFontSize, fontSize)));
    }

    /**
     * The utility method that adds (or removes if the {@code space} argument is
     * negative) space from the top, bottom, left or right edge of a given
     * rectangle. The past {@code rect} object is modified directly, but it is
     * also is returned for convenience.
     *
     * @param rect rectangle to modify
     * @param space the space
     * @param edge the edge
     *
     * @throws IllegalArgumentException if {@code rect} is {@code null}
     * @throws IllegalArgumentException if {@code edge} is {@code edge}
     * @throws IllegalArgumentException if {@code rect} is not one of the TOP,
     * BOTTOM, LEFT, or RIGHT
     */
    public static Rectangle2D addSpace(Rectangle2D rect, double space, RectangleEdge edge) throws IllegalArgumentException {
        CodeUtils.requireNonNull(rect, "rect");
        CodeUtils.requireNonNull(edge, "edge");

        if (edge == RectangleEdge.TOP) {
            rect.setRect(rect.getX(), rect.getY() - space, rect.getWidth(), rect.getHeight() + space);
        } else if (edge == RectangleEdge.BOTTOM) {
            rect.setRect(rect.getX(), rect.getY(), rect.getWidth(), rect.getHeight() + space);
        } else if (edge == RectangleEdge.LEFT) {
            rect.setRect(rect.getX() - space, rect.getY(), rect.getWidth() + space, rect.getHeight());
        } else if (edge == RectangleEdge.RIGHT) {
            rect.setRect(rect.getX(), rect.getY(), rect.getWidth() + space, rect.getHeight());
        } else {
            throw new IllegalStateException("Unrecognised 'edge' argument.");
        }

        return rect;
    }
}
