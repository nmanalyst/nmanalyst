package com.caversoft.core.utilities;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * This class consists of static utility methods for operating on objects. It was inspired by
 * {@link java.util.Objects Objects} while it adds some other functionality.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @see java.util.Objects
 */
public abstract class CodeUtils {

    
    /**
     * Checks that the specified {@code string} reference is a not null or empty and throws IllegalArgumentException if
     * the {@code string} is invalid. This method is designed primarily for doing parameter validation in methods and
     * constructors.
     * <p>
     * The thrown exception contains the message specifying which argument was invalid.
     * <p>
     * Example of use:
     * <blockquote><pre>
     * public SetStr(String str) {
     *    this.str = CodeUtils.nonEmptyString(str, "str");
     * }
     * </pre></blockquote>
     *
     * @param string       the string reference to check
     * @param argumentName name of the argument that should be used in the detailed message
     *
     * @return {@code string} if not {@code null} or empty
     *
     * @throws IllegalArgumentException if {@code object} is {@code null}
     */
    public static String nonEmptyString(String string, String argumentName) {
        if (string == null || string.isEmpty()) {
            throw new IllegalArgumentException("The argument '" + argumentName + "' has to be valid non-empty string.");
        }
        return string;
    }

    /**
     * Checks that the specified {@code object} reference is instance of the given class and throws
     * IllegalArgumentException if not. This method is designed primarily for doing parameter validation in methods and
     * constructors.
     * <p>
     * The thrown exception contains the message specifying which argument was invalid.
     * <p>
     * Example of use:
     * <blockquote><pre>
     * public SetFoo(Bar bar) {
     *    Foo foo = CodeUtils.checkInstance(bar, Foo, "bar");
     * }
     * </pre></blockquote>
     *
     *
     * @param object       the object which class will be checked
     * @param objectClass  the required class for the specified {@code object}
     * @param argumentName name of the argument that should be used in the detailed message
     * @param <T>          the type of the reference
     * @param <E>          the type of the required class
     *
     * @return the casted {@code object} to the given class if valid
     *
     * @throws IllegalArgumentException if {@code object} is {@code null}
     */
    public static <T, E> E checkInstance(T object, Class<E> objectClass, String argumentName) {
        if (!objectClass.isInstance(object)) {
            throw new IllegalArgumentException("The argument " + argumentName + "' is not an instance of " + objectClass.getName() + " class.");
        }
        return objectClass.cast(object);
    }

    /**
     * A safe way to add an item into one of the HashSets stored in a map. If the {@code key} does not exists in the map
     * a new HashSet will be created.
     *
     * @param map   the map reference
     * @param key   the key used to identify the HashSet in the map
     * @param value the value which should be added to the HashSet identified by the {@code key}
     * @param <K>   the type of the key
     * @param <V>   the type of the value
     *
     * @throws UnsupportedOperationException when the method fails to instantiate a new collection
     */
    public static <K, V> void addToMapOfHashSets(Map<K, HashSet<V>> map, K key, V value) {
        addToMapOfCollections(map, key, value, HashSet.class);
    }

    /**
     * A safe way to add a collection of items into one of the HashSets stored in a map. If the {@code key} does not
     * exists in the map a new HashSet will be created.
     *
     * @param map    the map reference
     * @param key    the key used to identify the HashSet in the map
     * @param values the values which should be added to the HashSet identified by the {@code key}
     * @param <K>    the type of the key
     * @param <V>    the type of the value
     *
     * @throws UnsupportedOperationException when the method fails to instantiate a new collection
     */
    public static <K, V> void addToMapOfHashSets(Map<K, HashSet<V>> map, K key, Collection<V> values) {
        addToMapOfCollections(map, key, values, HashSet.class);
    }

    /**
     * A safe way to add an item into one of the ArrayLists stored in a map. If the {@code key} does not exists in the
     * map a new HashSet will be created.
     *
     * @param map   the map reference
     * @param key   the key used to identify the ArrayList in the map
     * @param value the value which should be added to the ArrayList identified by the {@code key}
     * @param <K>   the type of the key
     * @param <V>   the type of the value
     *
     * @throws UnsupportedOperationException when the method fails to instantiate a new collection
     */
    public static <K, V> void addToMapOfArrayLists(Map<K, ArrayList<V>> map, K key, V value) {
        addToMapOfCollections(map, key, value, ArrayList.class);
    }

    /**
     * A safe way to add a collection of items into one of the ArrayLists stored in a map. If the {@code key} does not
     * exists in the map a new HashSet will be created.
     *
     * @param map    the map reference
     * @param key    the key used to identify the ArrayList in the map
     * @param values the values which should be added to the ArrayList identified by the {@code key}
     * @param <K>    the type of the key
     * @param <V>    the type of the value
     *
     * @throws UnsupportedOperationException when the method fails to instantiate a new collection
     */
    public static <K, V> void addToMapOfArrayLists(Map<K, ArrayList<V>> map, K key, Collection<V> values) {
        addToMapOfCollections(map, key, values, ArrayList.class);
    }

    /**
     * A safe way to add an item into one of the collections stored in a map. If the {@code key} does not exists in the
     * map a new collection specified by a {@code clazz} parameter will be created.
     *
     * @param map   the map reference
     * @param key   the key used to identify the collection in the map
     * @param value the value which should be added to the collection identified by the {@code key}
     * @param <K>   the type of the key
     * @param <V>   the type of the value
     * @param <C>   the type of the collection
     *
     * @throws UnsupportedOperationException when the method fails to instantiate a new collection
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
     * A safe way to add a collection of items into one of the collections stored in a map. If the {@code key} does not
     * exists in the map a new collection specified by a {@code clazz} parameter will be created.
     *
     * @param map    the map reference
     * @param key    the key used to identify the collection in the map
     * @param values the values which should be added to the collection identified by the {@code key}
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
     * HashMap will be created.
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
