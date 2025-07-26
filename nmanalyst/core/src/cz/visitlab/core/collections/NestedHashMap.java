package cz.visitlab.core.collections;

import java.util.HashMap;
import java.util.Map;
import lombok.NonNull;

/**
 * A special type of a map that associates a value with a pair of keys. This
 * class is implemented using two nested {@link HashMap}s.
 *
 * @param <K1> the type of the first key
 * @param <K2> the type of the second key
 * @param <V> the type of values that can be stored in this map
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class NestedHashMap<K1, K2, V> extends HashMap<K1, HashMap<K2, V>> {

    /**
     * Constructs an empty NestedHashMap with the specified initial capacity for
     * the outer map. This is crucial for performance when adding a large number
     * of items.
     *
     * @param initialCapacity the initial capacity of the outer map.
     */
    public NestedHashMap(int initialCapacity) {
        // Calls the parent HashMap's constructor to pre-allocate memory.
        super(initialCapacity);
    }

    /**
     * Default constructor for standard use.
     */
    public NestedHashMap() {
        super();
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Associates a value with a pair of keys. If the map previously contained a
     * mapping for the specified pair of keys, the old value is replaced by the
     * specified value. If the {@code key} does not exists in the map a new
     * {@link HashMap} will be created.
     *
     * @param key the first key from the pair with which the specified value
     * will be associated
     * @param subkey the second key from the pair with which the specified value
     * will be associated
     * @param value the value to be associated with the specified pair of keys
     */
    public void put(@NonNull K1 key, @NonNull K2 subkey, @NonNull V value) {
        if (!containsKey(key) || get(key) == null) {
            put(key, new HashMap<>());
        }
        get(key).put(subkey, value);
    }

    /**
     * Returns {@code true} if this map contains a mapping for a specified pair
     * of keys.
     *
     * @param key the first key from the pair whose presence in this map will be
     * tested
     * @param subkey the second key from the pair whose presence in this map
     * will be tested
     *
     * @return {@code true} if this map contains a mapping for the specified
     * pair of keys
     */
    public boolean containsKeys(@NonNull K1 key, @NonNull K2 subkey) {
        return containsKey(key) && get(key).containsKey(subkey);
    }

    /**
     * Returns a value to which the specified pair of keys is mapped, or
     * {@code null} no such mapping exists.
     *
     * @param key the first key from the pair for which the associated value
     * will be returned
     * @param subkey the second key from the pair for which the associated value
     * will be returned
     *
     * @return the value to which the specified pair of keys is mapped, or
     * {@code null} no such mapping exists
     */
    public V get(@NonNull K1 key, @NonNull K2 subkey) {
        if (!containsKey(key)) {
            return null;
        }
        return get(key).get(subkey);
    }

    /**
     * Copies all of the mappings from a specified map to this map. These
     * mappings will replace any mappings that this map had for any of the keys
     * currently in the specified map.
     *
     * @param other mappings to be stored in this map
     */
    public void putAll(@NonNull NestedHashMap<K1, K2, V> other) {
        other.keySet().forEach(key1 -> {
            other.get(key1).keySet().forEach(key2 -> {
                put(key1, key2, other.get(key1, key2));
            });
        });
    }

    /**
     * Copies all of the mappings from a specified Map to this map. These
     * mappings will replace any mappings that this map had for any of the keys
     * currently in the specified map.
     *
     * @param key1 the first key
     * @param other mappings to be stored in this map
     */
    public void putAll(@NonNull K1 key1, @NonNull Map<K2, V> other) {
        other.keySet().forEach(key2 -> {
            put(key1, key2, other.get(key2));
        });
    }

    /**
     * Removes the mapping for the specified key from this map if present.
     *
     * @param key the first key from the pair for which the associated value
     * will be returned
     * @param subkey the second key from the pair for which the associated value
     * will be returned
     *
     * @return the previous value associated with key, or null if there was no
     * mapping for key
     */
    public V removeKeys(@NonNull K1 key, @NonNull K2 subkey) {
        if (containsKeys(key, subkey)) {
            V value = get(key, subkey);
            get(key).remove(subkey);
            if (get(key).isEmpty()) {
                remove(key);
            }
            return value;
        }
        return null;
    }

}
