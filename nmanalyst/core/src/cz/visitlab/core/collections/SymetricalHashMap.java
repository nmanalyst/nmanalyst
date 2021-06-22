package cz.visitlab.core.collections;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Set;
import lombok.NonNull;

/**
 * A special type of a map that associates keys and keys symmetrically (i.e., the keys and keys are interchangeable).
 * This class is implemented using two separate {@link HashMap}s where the {@code first} map associates keys with keys,
 * and {@code second} map associates keys with keys.
 *
 * @param <T1> the first type of keys/keys maintained by this map
 * @param <T2> the second type of keys/keys maintained by this map
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class SymetricalHashMap<T1, T2> {
//==============================================================================
// Variables
//==============================================================================

    /**
     * The first map.
     */
    private final HashMap<T1, T2> first = new HashMap<>();
    /**
     * The second map.
     */
    private final HashMap<T2, T1> second = new HashMap<>();

//==============================================================================
// Methods
//==============================================================================
    /**
     * Associates two values with each other.
     *
     * @param value1 the first value
     * @param value2 the second value
     */
    public void put(@NonNull T1 value1, @NonNull T2 value2) {
        first.put(value1, value2);
        second.put(value2, value1);
    }

    /**
     * Returns an unmodifiable set of values of the first type contained in this map.
     *
     * @return the set of values
     */
    public Set<T1> getAllFirst() {
        return Collections.unmodifiableSet(first.keySet());
    }

    /**
     * Returns an unmodifiable set of values of the second type contained in this map.
     *
     * @return the set of values
     */
    public Set<T2> getAllSecond() {
        return Collections.unmodifiableSet(second.keySet());
    }

    /**
     * Returns a value to which a specified key is mapped, or {@code null} if this map contains no mapping for the key.
     *
     * @param key the key for which the associated value is requested
     *
     * @return the value associated with the specified key
     */
    public T1 getFirst(@NonNull T2 key) {
        if (!containsSecond(key)) {
            return null;
        }
        return second.get(key);
    }

    /**
     * Returns a value to which a specified key is mapped, or {@code null} if this map contains no mapping for the key.
     *
     * @param key the key for which the associated value is requested
     *
     * @return the value associated with the specified key
     */
    public T2 getSecond(@NonNull T1 key) {
        if (!containsFirst(key)) {
            return null;
        }
        return first.get(key);
    }

    /**
     * Checks if this map contains a specified value.
     *
     * @param value the value whose presence in this map is to be tested
     *
     * @return {@code true} if this map contains the specified value
     */
    public boolean containsFirst(@NonNull T1 value) {
        return first.containsKey(value);
    }

    /**
     * Checks if this map contains a specified value.
     *
     * @param value the value whose presence in this map is to be tested
     *
     * @return {@code true} if this map contains the specified value
     */
    public boolean containsSecond(@NonNull T2 value) {
        return second.containsKey(value);
    }

    /**
     * Removes a specified value from this map if present.
     *
     * @param value the value to be removed
     */
    public void removeFirst(@NonNull T1 value) {
        if (containsFirst(value)) {
            second.remove(first.get(value));
            first.remove(value);
        }
    }

    /**
     * Removes a specified value from this map if present.
     *
     * @param value the value to be removed
     */
    public void removeSecond(@NonNull T2 value) {
        if (containsSecond(value)) {
            first.remove(second.get(value));
            second.remove(value);
        }
    }

    /**
     * Removes all of the mappings from this map.
     */
    public void clear() {
        first.clear();
        second.clear();
    }

}
