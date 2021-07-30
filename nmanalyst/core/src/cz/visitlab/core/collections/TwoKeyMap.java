package cz.visitlab.core.collections;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import lombok.NonNull;

/**
 * A special type of a map that associates a value with two independent keys. This class is implemented using two
 * separate {@link HashMap}s where the {@code first} map associates values with a first key, and {@code second} map
 * associates values with a second key.
 *
 * @param <K1> the type of the first key
 * @param <K2> the type of the second key
 * @param <V>  the type of values that can be stored in this map
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class TwoKeyMap<K1, K2, V> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The first map.
     */
    private final HashMap<K1, V> first = new HashMap<>();
    /**
     * The second map.
     */
    private final HashMap<K2, V> second = new HashMap<>();
    
//==============================================================================
// Methods
//==============================================================================
    /**
     * Associates a value with two independent keys. If the map previously contained a mapping for one (or both) of the
     * keys, the old values are replaced by the specified value.
     *
     * @param firstKey  the first key with which the specified value will be associated
     * @param secondKey the second key with which the specified value will be associated
     * @param value     the value to be associated with the specified keys
     */
    public void put(@NonNull K1 firstKey, @NonNull K2 secondKey, @NonNull V value) {
        first.put(firstKey, value);
        second.put(secondKey, value);
    }

    /**
     * Returns an unmodifiable collection of values contained in this map.
     *
     * @return the values contained in this map
     */
    public Collection<V> values() {
        return Collections.unmodifiableCollection(first.values());
    }

    /**
     * Returns {@code true} if this map contains a mapping for a {@code first} key.
     *
     * @param key the key whose presence in this map will be tested
     *
     * @return true if this map contains a mapping for the specified key
     */
    public boolean containsFirstKey(@NonNull K1 key) {
        return first.containsKey(key);
    }

    /**
     * Returns {@code true} if this map contains a mapping for a {@code second} key.
     *
     * @param key the key whose presence in this map will be tested
     *
     * @return true if this map contains a mapping for the specified key
     */
    public boolean containsSecondKey(@NonNull K2 key) {
        return second.containsKey(key);
    }

    /**
     * Removes all of the mappings from this map.
     */
    public void clear() {
        first.clear();
        second.clear();
    }

    /**
     * Returns a value to which the specified {@code first} key is mapped, or {@code null} if no such mapping exists.
     *
     * @param key the {@code first} key whose associated value will be returned
     *
     * @return the value to which the specified key is mapped, or {@code null} if no such mapping exists
     */
    public V getByFirst(@NonNull K1 key) {
        return first.get(key);
    }

    /**
     * Returns a value to which the specified {@code second} key is mapped, or {@code null} if no such mapping exists.
     *
     * @param key the {@code second} key whose associated value will be returned
     *
     * @return the value to which the specified key is mapped, or {@code null} if no such mapping exists
     */
    public V getBySecond(@NonNull K2 key) {
        return second.get(key);
    }

}
