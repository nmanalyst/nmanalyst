package cz.visitlab.core.collections;

import java.util.HashMap;
import java.util.Set;
import lombok.NonNull;

/**
 * A special type of a map that associates two values with one key. This class is implemented using two separate
 * {@link HashMap}s where the {@code first} map associates first type of values with the key, and {@code second} map
 * associates second type of values with the key.
 * <p>
 * Note that using two maps instead of a map of pairs is more efficient since we do not have to create a new object
 * every time we insert values into the map.
 *
 * @param <K>  the type of the key
 * @param <V1> the type of the first value stored in this map
 * @param <V2> the type of the second value stored in this map
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class TwoValueMap<K, V1, V2> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The first map.
     */
    private final HashMap<K, V1> first = new HashMap<>();
    /**
     * The second map.
     */
    private final HashMap<K, V2> second = new HashMap<>();

//==============================================================================
// Methods
//==============================================================================
    /**
     * Associates two values with a key. If the map previously contained a mapping for the key, the old values are
     * replaced by the specified values.
     *
     * @param key         the key with which the specified values will be associated
     * @param firstValue  the first value to be associated with the specified key
     * @param secondValue the second value to be associated with the specified key
     */
    public void put(@NonNull K key, @NonNull V1 firstValue, @NonNull V2 secondValue) {
        first.put(key, firstValue);
        second.put(key, secondValue);
    }

    /**
     * Copies all of the mappings from the specified map to this map. These mappings will replace any mappings that this
     * map had for any of the keys currently in the specified map.
     *
     * @param map mappings to be stored in this map
     */
    public void putAll(@NonNull TwoValueMap<? extends K, ? extends V1, ? extends V2> map) {
        first.putAll(map.first);
        second.putAll(map.second);
    }

    /**
     * Returns a {@code first} value to which the specified key is mapped, or {@code null} if no such mapping exists.
     *
     * @param key the key whose associated value will be returned
     *
     * @return the value to which the specified key is mapped, or {@code null} if no such mapping exists
     */
    public V1 getFirst(@NonNull K key) {
        return first.get(key);
    }

    /**
     * Returns a {@code second} value to which the specified key is mapped, or {@code null} if no such mapping exists.
     *
     * @param key the key whose associated value will be returned
     *
     * @return the value to which the specified key is mapped, or {@code null} if no such mapping exists
     */
    public V2 getSecond(@NonNull K key) {
        return second.get(key);
    }

    /**
     * Returns a number of key-value mappings in this map.
     *
     * @return the number of key-value mappings in this map
     */
    public int size() {
        return first.size();
    }

    /**
     * Returns a set of keys contained in this map.
     *
     * @return the set of the keys contained in this map
     */
    public Set<K> keySet() {
        return first.keySet();
    }

    /**
     * Removes the mapping for the specified key from this map if present.
     *
     * @param key key whose mapping is to be removed from the map
     */
    public void remove(K key) {
        first.remove(key);
        second.remove(key);
    }

}
