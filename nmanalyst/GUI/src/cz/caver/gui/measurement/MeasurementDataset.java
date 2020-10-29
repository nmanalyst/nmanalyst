package cz.caver.gui.measurement;

import java.util.Arrays;
import org.jfree.data.xy.AbstractXYDataset;

/**
 *
 * @author Adam Jurčík
 */
public class MeasurementDataset extends AbstractXYDataset {

    private static final Comparable<?> SERIES_KEY = "series";
    
    private double[] values;

    public MeasurementDataset(double[] values) {
        this.values = values;
    }
    
    @Override
    public int getSeriesCount() {
        return 1;
    }

    @Override
    public Comparable<?> getSeriesKey(int series) {
        if (series != 0) {
            throw new IllegalArgumentException("index");
        }
        return SERIES_KEY;
    }

    @Override
    public int getItemCount(int series) {
        return values.length;
    }

    @Override
    public Number getX(int series, int item) {
        if (series != 0) {
            throw new IllegalArgumentException("index");
        }
        return item + 1;
    }

    @Override
    public Number getY(int series, int item) {
        if (series != 0) {
            throw new IllegalArgumentException("index");
        }
        return values[item];
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 29 * hash + Arrays.hashCode(this.values);
        return hash;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        final MeasurementDataset other = (MeasurementDataset) obj;
        if (!Arrays.equals(this.values, other.values)) {
            return false;
        }
        return true;
    }
    
}
