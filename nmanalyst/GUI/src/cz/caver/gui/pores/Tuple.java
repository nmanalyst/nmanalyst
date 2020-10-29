package cz.caver.gui.pores;

/**
 * Class represents tuple of objects of generic type {@code T}
 * 
 * @author kurocenko
 */
public class Tuple<T> {

    private T first;
    private T second;

    public Tuple(final T first, final T second) {
        this.first = first;
        this.second = second;
    }

    public T getFirst() {
        return first;
    }

    public void setFirst(final T first) {
        this.first = first;
    }

    public T getSecond() {
        return second;
    }

    public void setSecond(final T second) {
        this.second = second;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Tuple<?>)) {
            return false;
        }

        final Tuple<?> tuple = (Tuple<?>) o;

        if (first != null ? !first.equals(tuple.first) : tuple.first != null) {
            return false;
        }
        if (second != null ? !second.equals(tuple.second) : tuple.second != null) {
            return false;
        }

        return true;
    }

    @Override
    public int hashCode() {
        int result = first != null ? first.hashCode() : 0;
        result = 31 * result + (second != null ? second.hashCode() : 0);
        return result;
    }
}
