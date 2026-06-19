package cz.caver.nma.gui;

import cz.caver.visualization.dataitem.DefaultStringDataItem;
import java.awt.geom.Rectangle2D;
import java.util.LinkedHashMap;
import java.util.Map;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import org.junit.Test;

/**
 * Unit tests for the CNMV y-axis sphere-header hit-test geometry
 * ({@link CombineNMAPanel#hitTestSphereBounds}). The helper is a pure linear
 * scan over a bounds map, so it can be exercised without a chart, controller,
 * or NetBeans runtime.
 */
public class CombineNMAPanelHitTestTest {

    private static Map<DefaultStringDataItem, Rectangle2D> boundsMap(
            DefaultStringDataItem... items) {
        Map<DefaultStringDataItem, Rectangle2D> map = new LinkedHashMap<>();
        // Stack the rectangles vertically, 10px tall each, full width 50px,
        // mirroring how row headers are laid out down the y-axis.
        double y = 0;
        for (DefaultStringDataItem item : items) {
            map.put(item, new Rectangle2D.Double(0, y, 50, 10));
            y += 10;
        }
        return map;
    }

    @Test
    public void pointInsideRectReturnsThatItem() {
        DefaultStringDataItem s0 = new DefaultStringDataItem("0.0");
        DefaultStringDataItem s1 = new DefaultStringDataItem("1.0");
        DefaultStringDataItem s2 = new DefaultStringDataItem("2.0");
        Map<DefaultStringDataItem, Rectangle2D> bounds = boundsMap(s0, s1, s2);

        // y in [10,20) belongs to s1's rectangle.
        assertSame(s1, CombineNMAPanel.hitTestSphereBounds(bounds, 25, 15));
    }

    @Test
    public void pointOutsideAllRectsReturnsNull() {
        DefaultStringDataItem s0 = new DefaultStringDataItem("0.0");
        DefaultStringDataItem s1 = new DefaultStringDataItem("1.0");
        Map<DefaultStringDataItem, Rectangle2D> bounds = boundsMap(s0, s1);

        // Below the last rectangle (y >= 20) and right of all (x >= 50).
        assertNull(CombineNMAPanel.hitTestSphereBounds(bounds, 25, 99));
        assertNull(CombineNMAPanel.hitTestSphereBounds(bounds, 99, 5));
    }

    @Test
    public void overlappingRectsReturnFirstMatchInIterationOrder() {
        DefaultStringDataItem first = new DefaultStringDataItem("7.0");
        DefaultStringDataItem second = new DefaultStringDataItem("8.0");
        Map<DefaultStringDataItem, Rectangle2D> bounds = new LinkedHashMap<>();
        // Two fully-overlapping rectangles; linear scan must return the first
        // inserted (insertion-ordered LinkedHashMap), documenting the contract.
        bounds.put(first, new Rectangle2D.Double(0, 0, 50, 10));
        bounds.put(second, new Rectangle2D.Double(0, 0, 50, 10));

        assertSame(first, CombineNMAPanel.hitTestSphereBounds(bounds, 25, 5));
    }

    @Test
    public void nullOrEmptyBoundsReturnsNull() {
        assertNull(CombineNMAPanel.hitTestSphereBounds(null, 1, 1));
        assertNull(CombineNMAPanel.hitTestSphereBounds(
                new LinkedHashMap<DefaultStringDataItem, Rectangle2D>(), 1, 1));
    }
}
