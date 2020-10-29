package cz.caver.visualization.dataitem.interfaces;

import cz.caver.visualization.newAPI.dataitem.Interval;
import java.util.Collection;

/**
 * The interface ensures the functionality needed in various visualizations dealing with data items containing multiple
 * intervals.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of the interval start and end points
 */
public interface IMultipleIntervalDataItem<T extends Number & Comparable<T>> /*extends DataItem*/ {

    /**
     * Returns a collection of individual intervals that should be visualized.
     *
     * @return the collection of intervals to visualize
     */
    public Collection<Interval<T>> getIntervals();

    /**
     * Specifies the minimum value in collection of intervals returned by {@link #getIntervals} that should be still
     * visualized.
     *
     * @return minimum value in this interval data
     */
    //public T getMin();
    /**
     * Specifies the maximum value in collection of intervals returned by {@link #getIntervals} that should be still
     * visualized.
     *
     * @return maximum value in this interval data
     */
    //public T getMax();
}
