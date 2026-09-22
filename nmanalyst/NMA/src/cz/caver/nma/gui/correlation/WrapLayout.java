package cz.caver.nma.gui.correlation;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;

/**
 * A {@link FlowLayout} that reports the size its wrapped rows actually need.
 * <p>
 * WHY. {@code FlowLayout} already wraps when it paints, but it reports a preferred size as though
 * every child sat on one line. A container laid out by it therefore reserves one row's height, and
 * the wrapped rows are clipped — which is why {@code FlowLayout} alone cannot make a toolbar row
 * responsive. Overriding the size calculation is the whole difference.
 * <p>
 * Used for the correlation panel's control row, which was a {@code GroupLayout} sequential group
 * whose minimum width was the sum of every control plus its fixed gaps, pinning the window to that
 * width. With this, the controls reflow as the window is dragged and the minimum width falls to
 * that of the widest single control.
 * <p>
 * NOTE for whoever changes the enclosing layout: the container this manages must be free to grow
 * vertically, or a wrapped second row is computed correctly and then clipped anyway.
 */
final class WrapLayout extends FlowLayout {

    WrapLayout(int align, int hgap, int vgap) {
        super(align, hgap, vgap);
    }

    @Override
    public Dimension preferredLayoutSize(Container target) {
        return layoutSize(target, true);
    }

    /**
     * The narrowest the row can be: one column as wide as the widest child.
     * <p>
     * Deliberately NOT derived from the container's current width the way the preferred size is.
     * Doing that would make the reported minimum grow as the window is widened, and the window
     * could then never be narrowed again — the very problem this class exists to remove.
     */
    @Override
    public Dimension minimumLayoutSize(Container target) {
        synchronized (target.getTreeLock()) {
            List<Dimension> children = visibleSizes(target, false);
            int widest = 0;
            for (Dimension child : children) {
                widest = Math.max(widest, child.width);
            }
            return withInsets(target, wrappedSize(children, Math.max(widest, 1), getHgap(), getVgap()));
        }
    }

    /**
     * The size the children need once wrapped into {@code maxWidth}, ignoring insets.
     * <p>
     * Children are packed left to right, separated by {@code hgap}, and a child starts a new row
     * when it no longer fits — except on an empty row, where it is placed regardless, so a child
     * wider than {@code maxWidth} keeps a row of its own instead of looping. The result is the
     * widest row by width, and the sum of row heights plus {@code vgap} between rows.
     */
    static Dimension wrappedSize(List<Dimension> children, int maxWidth, int hgap, int vgap) {
        int widest = 0;
        int totalHeight = 0;
        int rowWidth = 0;
        int rowHeight = 0;
        boolean rowEmpty = true;

        for (Dimension child : children) {
            int widthWithChild = rowEmpty ? child.width : rowWidth + hgap + child.width;

            if (!rowEmpty && widthWithChild > maxWidth) {
                widest = Math.max(widest, rowWidth);
                totalHeight += rowHeight + vgap;
                rowWidth = child.width;
                rowHeight = child.height;
            } else {
                rowWidth = widthWithChild;
                rowHeight = Math.max(rowHeight, child.height);
            }
            rowEmpty = false;
        }

        if (!rowEmpty) {
            widest = Math.max(widest, rowWidth);
            totalHeight += rowHeight;
        }
        return new Dimension(widest, totalHeight);
    }

    private Dimension layoutSize(Container target, boolean preferred) {
        synchronized (target.getTreeLock()) {
            Insets insets = target.getInsets();
            int usable = availableWidth(target) - (insets.left + insets.right + getHgap() * 2);
            List<Dimension> children = visibleSizes(target, preferred);
            return withInsets(target, wrappedSize(children, Math.max(usable, 1), getHgap(), getVgap()));
        }
    }

    private static List<Dimension> visibleSizes(Container target, boolean preferred) {
        List<Dimension> children = new ArrayList<>();
        for (int i = 0; i < target.getComponentCount(); i++) {
            Component child = target.getComponent(i);
            if (child.isVisible()) {
                children.add(preferred ? child.getPreferredSize() : child.getMinimumSize());
            }
        }
        return children;
    }

    private Dimension withInsets(Container target, Dimension packed) {
        Insets insets = target.getInsets();
        packed.width += insets.left + insets.right + getHgap() * 2;
        packed.height += insets.top + insets.bottom + getVgap() * 2;
        return packed;
    }

    /**
     * The width to wrap into. While the window is being laid out for the first time the target has
     * no width yet, so the nearest ancestor that has one is used; failing that the row is treated
     * as unbounded, which reproduces plain {@code FlowLayout} for that one pass.
     */
    private static int availableWidth(Container target) {
        Container c = target;
        while (c != null) {
            if (c.getWidth() > 0) {
                return c.getWidth();
            }
            c = c.getParent();
        }
        return Integer.MAX_VALUE;
    }
}
