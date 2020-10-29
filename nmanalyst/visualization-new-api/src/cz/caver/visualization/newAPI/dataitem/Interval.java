package cz.caver.visualization.newAPI.dataitem;

import java.util.Objects;

/**
 * The {@code Interval} class is the standard implementation of an one-dimensional interval.
 * <p>
 * The interval is inclusive of both {@code start} and {@code end} points. This means that if the {@code start} point is
 * equal to the {@code end} point the interval represents a single instant e.g., a single time step. Moreover, the
 * {@code end} point is always greater than or equal to the {@code start} point.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of the interval start and end points
 * @see Comparable
 */
public class Interval<T extends Number & Comparable<T>> extends DefaultDataItem {

    /**
     * The default delimiter used when exporting the interval.
     */
    public static String EXPORT_DELIMETER = ":";
    /**
     * The start point of the interval (i.e., lower bound).
     */
    private T start;
    /**
     * The end point of the interval (i.e., upper bound).
     */
    private T end;

    /**
     * Constructs a new interval with specified {@code start} and {@code end} endpoints.
     * <p>
     * The the {@code start} point has to be smaller than or equal to the {@code end} point.
     *
     * @param start the start point of the new interval
     * @param end the end point of the new interval
     *
     * @throws NullPointerException if {@code start} or {@code end} is {@code null}
     * @throws IllegalArgumentException if {@code start} is greater then {@code end}
     *
     * @see #setInterval(Comparable, Comparable)
     */
    public Interval(T start, T end) {
        this.setInterval(Objects.requireNonNull(start), Objects.requireNonNull(end));
    }

    /**
     * Copy constructor that constructs an interval from another interval object.
     *
     * @param interval the other interval to be copied
     * @throws NullPointerException if {@code interval} is {@code null}
     */
    public Interval(Interval<T> interval) {
        this(Objects.requireNonNull(interval).getStart(), Objects.requireNonNull(interval).getEnd());
    }

    /**
     * Returns a start point (i.e., lower bound) of the interval.
     * <p>
     * The returned start point is inclusive to the interval.
     *
     * @return the start point of the interval
     */
    public T getStart() {
        return start;
    }

    /**
     * Returns an end point (i.e., upper bound) of the interval.
     * <p>
     * The returned end point is inclusive to the interval.
     *
     * @return the end point of the interval
     */
    public T getEnd() {
        return end;
    }

    /**
     * Sets a new start point (i.e., lower bound) of the interval. The new start point has to be equal to or smaller
     * then the current end point.
     *
     * @param start the new start point
     *
     * @throws NullPointerException if {@code start} is {@code null}
     * @throws IllegalArgumentException if {@code start} is greater then currently set {@code end} point
     *
     * @see #setInterval(Comparable, Comparable)
     */
    public void setStart(T start) {
        setInterval(Objects.requireNonNull(start), end);
    }

    /**
     * Sets a new end point (i.e., upper bound) of the interval. The new end point has to be equal to or smaller then
     * the current end point.
     *
     * @param end the new end point
     *
     * @throws NullPointerException if {@code end} is {@code null}
     * @throws IllegalArgumentException if {@code end} is greater then currently set {@code start} point
     *
     * @see #setInterval(Comparable, Comparable)
     */
    public void setEnd(T end) {
        setInterval(start, Objects.requireNonNull(end));
    }

    /**
     * Sets a new start point (i.e., lower bound) and a new end point (i.e., upper bound) of the interval.
     * <p>
     * The the {@code start} point has to be smaller than or equal to the {@code end} point.
     *
     * @param start the new start point
     * @param end the new end point
     *
     * @throws NullPointerException if {@code start} or {@code end} is {@code null}
     * @throws IllegalArgumentException if {@code start} is greater then {@code end}
     */
    public final void setInterval(T start, T end) {
        if (  start.compareTo(end) > 0) {
            throw new IllegalArgumentException("The start point has to be equal or greater to the end point.");
        }
        this.start = Objects.requireNonNull(start);
        this.end = Objects.requireNonNull(end);
    }

    /**
     * Checks if the interval contains a specified value.
     *
     * @param value the value to be checked
     * @return {@code true} if the interval contains the value; {@code false} otherwise
     */
    public boolean contains(T value) {
        return (start.compareTo(value) <= 0 && end.compareTo(value) >= 0);
    }

    /**
     * Checks if the interval intersects a specified interval.
     *
     * @param other the other interval
     * @return {@code true} if the interval intersects the other interval; {@code false} otherwise
     *
     * @throws NullPointerException if {@code other} is {@code null}
     */
    public boolean intersects(Interval<? extends Comparable<T>> other) {
        Objects.requireNonNull(other);
        return !((other.start.compareTo(this.end) > 0) || (other.end.compareTo(this.start) < 0));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int hashCode() {
        return start.hashCode() + end.hashCode();
    }

    /**
     * Indicates whether another object is "equal to" the interval.
     * <p>
     * The two intervals are considered to be equal if their {@code start} and {@code end} points are equal.
     *
     * @param object the reference object with which to compare
     * @return {@code true} if the object is the same as the given {@code object}; {@code false} otherwise
     */
    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (object == null) {
            return false;
        }
        if (getClass() != object.getClass()) {
            return false;
        }
        final Interval<?> other = (Interval<?>) object;
        if (!Objects.equals(this.start, other.start)) {
            return false;
        }
        return Objects.equals(this.end, other.end);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        return "[" + start + EXPORT_DELIMETER + end + "]";
    }

    /**
     * A helper class for working with intervals.
     */
    public static class IntervalHelper {

        /**
         * Returns a length of a specified integer interval.
         *
         * @param interval the integer interval its length should be computed
         * @return the length of the specified interval as integer
         */
        public static int getLengthInt(Interval<Integer> interval) {
            return interval.getEnd() - interval.getStart();
        }

        /**
         * Returns a length of a specified float interval.
         *
         * @param interval the float interval its length should be computed
         * @return the length of the specified interval as float
         */
        public static float getLengthFloat(Interval<Float> interval) {
            return interval.getEnd() - interval.getStart();
        }

        /**
         * Returns a length of a specified double interval.
         *
         * @param interval the double interval its length should be computed
         * @return the length of the specified interval as double
         */
        public static double getLengthDouble(Interval<Double> interval) {
            return interval.getEnd() - interval.getStart();
        }
    }

}
