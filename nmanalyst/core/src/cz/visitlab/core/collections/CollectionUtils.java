package cz.visitlab.core.collections;


import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

/**
 * This class consists of static utility methods for operating on collections.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class CollectionUtils {

//==============================================================================
// Static Methods
//==============================================================================
    /**
     * A safe way to add an item into one of the {@link HashSet}s stored in a map. If the {@code key} does not exists in
     * the map a new {@link HashSet} will be created.
     *
     * @param map   the map reference
     * @param key   the key used to identify the {@link HashSet} in the map
     * @param value the value which should be added to the {@link HashSet} identified by the {@code key}
     * @param <K>   the type of the key
     * @param <V>   the type of the value
     *
     * @throws UnsupportedOperationException when the method fails to instantiate a new collection
     */
    public static <K, V> void addToMapOfHashSets(Map<K, HashSet<V>> map, K key, V value) {
        addToMapOfCollections(map, key, value, HashSet.class);
    }

    /**
     * A safe way to add a collection of items into one of the {@link HashSet}s stored in a map. If the {@code key} does
     * not exists in the map a new {@link HashSet} will be created.
     *
     * @param map    the map reference
     * @param key    the key used to identify the {@link HashSet} in the map
     * @param values the values which should be added to the {@link HashSet} identified by the {@code key}
     * @param <K>    the type of the key
     * @param <V>    the type of the value
     *
     * @throws UnsupportedOperationException when the method fails to instantiate a new collection
     */
    public static <K, V> void addToMapOfHashSets(Map<K, HashSet<V>> map, K key, Collection<V> values) {
        addToMapOfCollections(map, key, values, HashSet.class);
    }

    /**
     * A safe way to add an item into one of the {@link ArrayList}s stored in a map. If the {@code key} does not exists
     * in the map a new {@link ArrayList} will be created.
     *
     * @param map   the map reference
     * @param key   the key used to identify the {@link ArrayList} in the map
     * @param value the value which should be added to the {@link ArrayList} identified by the {@code key}
     * @param <K>   the type of the key
     * @param <V>   the type of the value
     *
     * @throws UnsupportedOperationException when the method fails to instantiate a new collection
     */
    public static <K, V> void addToMapOfArrayLists(Map<K, ArrayList<V>> map, K key, V value) {
        addToMapOfCollections(map, key, value, ArrayList.class);
    }

    /**
     * A safe way to add a collection of items into one of the {@link ArrayList}s stored in a map. If the {@code key}
     * does not exists in the map a new {@link ArrayList} will be created.
     *
     * @param map    the map reference
     * @param key    the key used to identify the {@link ArrayList} in the map
     * @param values the values which should be added to the {@link ArrayList} identified by the {@code key}
     * @param <K>    the type of the key
     * @param <V>    the type of the value
     *
     * @throws UnsupportedOperationException when the method fails to instantiate a new collection
     */
    public static <K, V> void addToMapOfArrayLists(Map<K, ArrayList<V>> map, K key, Collection<V> values) {
        addToMapOfCollections(map, key, values, ArrayList.class);
    }

    /**
     * A safe way to add an item into one of the {@link Collection}s stored in a map. If the {@code key} does not exists
     * in the map a new {@link Collection} specified by a {@code clazz} parameter will be created.
     *
     * @param map   the map reference
     * @param key   the key used to identify the collection in the map
     * @param value the value which should be added to the collection identified by the {@code key}
     * @param clazz the class that will be used to create a new collection if the {@code key} does not exists in the map
     * @param <K>   the type of the key
     * @param <V>   the type of the value
     * @param <C>   the type of the collection
     *
     * @throws UnsupportedOperationException when the method fails to instantiate a new {@link Collection}
     */
    public static <K, V, C extends Collection<V>> void addToMapOfCollections(Map<K, C> map, K key, V value, Class<? super C> clazz) {
        if (!map.containsKey(key) || map.get(key) == null) {
            try {
                map.put(key, (C) clazz.newInstance());
            } catch (InstantiationException | IllegalAccessException ex) {
                throw new UnsupportedOperationException(ex);
            }
        }
        map.get(key).add(value);
    }

    /**
     * A safe way to add a collection of items into one of the {@link Collection}s stored in a map. If the {@code key}
     * does not exists in the map a new {@link Collection} specified by a {@code clazz} parameter will be created.
     *
     * @param map    the map reference
     * @param key    the key used to identify the collection in the map
     * @param values the values which should be added to the collection identified by the {@code key}
     * @param clazz  the class that will be used to create a new collection if the {@code key} does not exists in the
     *               map
     * @param <K>    the type of the key
     * @param <V>    the type of the value
     * @param <C>    the type of the collection
     *
     * @throws UnsupportedOperationException when the method fails to instantiate a new collection
     */
    public static <K, V, C extends Collection<V>> void addToMapOfCollections(Map<K, C> map, K key, Collection<V> values, Class<? super C> clazz) {
        if (!map.containsKey(key) || map.get(key) == null) {
            try {
                map.put(key, (C) clazz.newInstance());
            } catch (InstantiationException | IllegalAccessException ex) {
                throw new UnsupportedOperationException(ex);
            }
        }
        map.get(key).addAll(values);
    }

    /**
     * A safe way to put an item into a map of {@link HashMap}s. If the {@code key} does not exists in the map a new
     * {@link HashMap} will be created.
     *
     * @param map    the map reference
     * @param key    the key reference in the main map
     * @param subkey the key reference in the sub map
     * @param value  the value which should be added to the set identified by the {@code key}
     * @param <K>    the type of the key in the main map
     * @param <K2>   the type of the key in the submap
     * @param <V>    the type of the value
     */
    public static <K, K2, V> void putToMapOfHashMaps(Map<K, Map<K2, V>> map, K key, K2 subkey, V value) {
        if (!map.containsKey(key) || map.get(key) == null) {
            map.put(key, new HashMap<>());
        }
        map.get(key).put(subkey, value);
    }
}
