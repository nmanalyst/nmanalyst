package cz.caver.tunnelgraph.series;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.jfree.data.general.SeriesException;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public class XYZSeries {

    private List<XYZDataItem> series = new ArrayList<>();
    private Comparable<?> key;
    private boolean autosort;
    private boolean allowDuplicateXValues;
    private double minX;
    private double minY;
    private double minZ;
    private double maxX;
    private double maxY;
    private double maxZ;

    public XYZSeries(Comparable<?> key) {
        this(key, true, true);
    }

    public XYZSeries(Comparable<?> key, boolean autosort) {
        this(key, autosort, true);
    }

    public XYZSeries(Comparable<?> key, boolean autosort, boolean allowDuplicateXValues) {
        this.key = key;
        this.autosort = autosort;
        this.allowDuplicateXValues = allowDuplicateXValues;

        this.maxX = Double.NaN;
        this.maxY = Double.NaN;
        this.maxZ = Double.NaN;

        this.minX = Double.NaN;
        this.minY = Double.NaN;
        this.minZ = Double.NaN;
    }

    public Comparable<?> getKey() {
        return key;
    }

    public double getMaxX() {
        return maxX;
    }

    public double getMaxY() {
        return maxY;
    }

    public double getMaxZ() {
        return maxZ;
    }

    public double getMinX() {
        return minX;
    }

    public double getMinY() {
        return minY;
    }

    public double getMinZ() {
        return minZ;
    }

    public boolean getAutosort() {
        return autosort;
    }
    
    public boolean getAllowDuplicateXValues() {
        return allowDuplicateXValues;
    }

    public List<XYZDataItem> getItems() {
        return Collections.unmodifiableList(series);
    }

    public int getItemCount() {
        return series.size();
    }

    //position if sorted!!!
    //duplicate values
    public void add(XYZDataItem item) {
        if (item == null) {
            throw new IllegalArgumentException("Item cannot be null");
        }

        if (this.autosort) {
            int i = Collections.binarySearch(series, item);
            if (i < 0) {
                series.add(-i - 1, item);
            } else {
                if (allowDuplicateXValues) {
                    while (i < getItemCount()
                            && series.get(i).getX().equals(item.getX())) {
                        i++;
                    }
                    series.add(i, item);
                } else {
                    throw new SeriesException("Given x-value is already in the series.");
                }
            }
        } else {
            if (!allowDuplicateXValues) {
                if (indexOf(item.getX()) >= 0) {
                    throw new SeriesException("Given x-value is already in the series.");
                }
            }
            series.add(item);
        }

        updateBoundsForAddedItem(item);
    }

    private void updateBoundsForAddedItem(XYZDataItem item) {
        minX = minIgnoreNaN(minX, item.getXValue());
        minY = minIgnoreNaN(minY, item.getYValue());
        minZ = minIgnoreNaN(minZ, item.getZValue());

        maxX = maxIgnoreNaN(maxX, item.getXValue());
        maxY = maxIgnoreNaN(maxY, item.getYValue());
        maxZ = maxIgnoreNaN(maxZ, item.getZValue());
    }

    public void add(Number x, Number y, Number z) {
        add(new XYZDataItem(x, y, z));
    }

    public void add(double x, double y, double z) {
        add(new Double(x), new Double(y), new Double(z));
    }

    public XYZDataItem remove(int index) {
        XYZDataItem removed = series.remove(index);

        updateBoundsForRemovedItem(removed);

        return removed;
    }

    private void updateBoundsForRemovedItem(XYZDataItem item) {
        //TODO: if sorted, for x value we doesn't need to iteratw
        if (item.getXValue() >= maxX || item.getXValue() <= minX
                || item.getYValue() >= maxY || item.getYValue() <= minY
                || item.getZValue() >= maxX || item.getZValue() <= minX) {
            updateBounds();
        }
    }

    private void updateBounds() {
        this.maxX = Double.NaN;
        this.maxY = Double.NaN;
        this.maxZ = Double.NaN;

        this.minX = Double.NaN;
        this.minY = Double.NaN;
        this.minZ = Double.NaN;

        for (XYZDataItem item : getItems()) {
            updateBoundsForAddedItem(item);
        }
    }

    public void clear() {
        series = null;

        this.maxX = Double.NaN;
        this.maxY = Double.NaN;
        this.maxZ = Double.NaN;

        this.minX = Double.NaN;
        this.minY = Double.NaN;
        this.minZ = Double.NaN;
    }

    public XYZDataItem getDataItem(int index) {
        return series.get(index);
    }

    public Number getX(int index) {
        return series.get(index).getX();
    }

    public Number getY(int index) {
        return series.get(index).getY();
    }

    public Number getZ(int index) {
        return series.get(index).getZ();
    }

    public int indexOf(Number x) {
        if (autosort) {
            return Collections.binarySearch(series, new XYZDataItem(x, null, null));
        } else {
            for (int i = 0; i < series.size(); i++) {
                XYZDataItem item = getDataItem(i);
                if (item.getX().equals(x)) {
                    return i;
                }
            }
        }

        return -1;
    }

    /**
     * Get index of series with given x, y values.
     *
     * @param x the x-value
     * @param y the y value
     * @return Index of item if series contains item with given values, -1
     * otherwise.
     */
    public int indexOf(Number x, Number y) {
        if (autosort) {
            int index = indexOf(x);
            if (index < 0) {
                return -1;
            }

            if (getY(index).equals(y)) {
                return index;
            }

            if (getAllowDuplicateXValues()) {
                int i;
                if (index > 0) {
                    i = index - 1;
                    while (i >= 0 && getX(i).equals(x)) {
                        if (getY(i).equals(y)) {
                            return i;
                        }
                        i--;
                    }
                }

                if (index < getItemCount() - 1) {
                    i = index + 1;
                    while (i < getItemCount() && getX(i).equals(x)) {
                        if (getY(i).equals(y)) {
                            return i;
                        }
                        i++;
                    }
                }
            }
        } else {
            List<XYZDataItem> items = getItems();

            for (int i = 0; i < items.size(); i++) {
                XYZDataItem item = items.get(i);
                if (item.getX().equals(x) && item.getY().equals(y)) {
                    return i;
                }
            }
        }

        return -1;
    }

    private double minIgnoreNaN(double a, double b) {
        if (Double.isNaN(a)) {
            return b;
        }

        if (Double.isNaN(b)) {
            return Double.NaN;
        }

        return Math.min(a, b);
    }

    private double maxIgnoreNaN(double a, double b) {
        if (Double.isNaN(a)) {
            return b;
        }

        if (Double.isNaN(b)) {
            return Double.NaN;
        }

        return Math.max(a, b);
    }
    
}
