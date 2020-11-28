package cz.visitlab.core.utils.collections;

import java.util.HashMap;
import lombok.NonNull;

/**
 * A special type of a map that associates a value with a pair of keys. This class is implemented using two nested
 * {@link HashMap}s.
 *
 * @param <K1> the type of the first key
 * @param <K2> the type of the second key
 * @param <V>  the type of values that can be stored in this map
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class NestedHashMap<K1, K2, V> extends HashMap<K1, HashMap<K2, V>> {

//==============================================================================
// Methods
//==============================================================================
    /**
     * Associates a value with a pair of keys. If the map previously contained a mapping for the specified pair of keys,
     * the old value is replaced by the specified value.
     *
     * @param key    the first key from the pair with which the specified value will be associated
     * @param subkey the second key from the pair with which the specified value will be associated
     * @param value  the value to be associated with the specified pair of keys
     */
    public void put(@NonNull K1 key, @NonNull K2 subkey, @NonNull V value) {
        if (!containsKey(key) || get(key) == null) {
            put(key, new HashMap<>());
        }
        get(key).put(subkey, value);
    }

    /**
     * Returns {@code true} if this map contains a mapping for a specified pair of keys.
     *
     * @param key    the first key from the pair whose presence in this map will be tested
     * @param subkey the second key from the pair whose presence in this map will be tested
     *
     * @return {@code true} if this map contains a mapping for the specified pair of keys
     */
    public boolean containsKeys(@NonNull K1 key, @NonNull K2 subkey) {
        return containsKey(key) && get(key).containsKey(subkey);
    }

    /**
     * Returns a value to which the specified pair of keys is mapped, or {@code null} no such mapping exists.
     *
     * @param key    the first key from the pair for which the associated value will be returned
     * @param subkey the second key from the pair for which the associated value will be returned
     *
     * @return the value to which the specified pair of keys is mapped, or {@code null} no such mapping exists
     */
    public V get(@NonNull K1 key, @NonNull K2 subkey) {
        if (!containsKey(key)) {
            return null;
        }
        return get(key).get(subkey);
    }

}
