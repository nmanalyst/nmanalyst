package cz.caver.graph.series;

import java.util.ArrayList;
import java.util.List;
import org.jfree.data.DomainOrder;
import org.jfree.data.general.AbstractDataset;
import org.jfree.data.xy.XYZDataset;

/**
 *
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 */
public class XYZSeriesCollection extends AbstractDataset implements XYZDataset {

    /**
     * Array containing XYZSeries.
     */
    private List<XYZSeries> seriesList = new ArrayList<>();

    public XYZSeriesCollection() {
    }

    public XYZSeriesCollection(XYZSeries series) {
        if (series == null) {
            throw new IllegalArgumentException("series");
        }

        addSeries(series);
    }

    public void addSeries(XYZSeries series) {
        if (series == null) {
            throw new IllegalArgumentException("series");
        }

        seriesList.add(series);
        fireDatasetChanged();
    }

    @Override
    public Number getZ(int i, int i1) {
        return getSeries(i).getZ(i1);
    }

    @Override
    public double getZValue(int i, int i1) {
        return getSeries(i).getZ(i1).doubleValue();
    }

    @Override
    public DomainOrder getDomainOrder() {
        for (int i = 0; i < getSeriesCount(); i++) {
            if (!getSeries(i).getAutosort()) {
                return DomainOrder.NONE;
            }
        }

        return DomainOrder.ASCENDING;
    }

    @Override
    public int getItemCount(int i) {
        return getSeries(i).getItemCount();
    }

    @Override
    public Number getX(int i, int i1) {
        return getSeries(i).getX(i1);
    }

    @Override
    public double getXValue(int i, int i1) {
        return getSeries(i).getX(i1).doubleValue();
    }

    @Override
    public Number getY(int i, int i1) {
        return getSeries(i).getY(i1);
    }

    @Override
    public double getYValue(int i, int i1) {
        return getSeries(i).getY(i1).doubleValue();
    }

    @Override
    public int getSeriesCount() {
        return seriesList.size();
    }

    @SuppressWarnings("rawtypes")
    @Override
    public Comparable getSeriesKey(int i) {
        return getSeries(i).getKey();
    }

    @SuppressWarnings("rawtypes")
    @Override
    public int indexOf(Comparable cmprbl) {
        if (cmprbl == null) {
            throw new IllegalArgumentException("cmprbl");
        }

        for (int i = 0; i < getSeriesCount(); i++) {
            if (getSeries(i).getKey().equals(cmprbl)) {
                return i;
            }
        }

        return -1;
    }

    private XYZSeries getSeries(int i) {
        return seriesList.get(i);
    }
}
