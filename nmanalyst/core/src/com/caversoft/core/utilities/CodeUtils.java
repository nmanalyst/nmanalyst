package com.caversoft.core.utilities;

import cz.visitlab.core.assertion.Assert;
import cz.visitlab.core.collections.CollectionUtils;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * This class is now deprecated, please use {@link Assert} or
 * {@link CollectionUtils} classes instead. The methods are left here for the
 * backwards compatibility only and may be removed in the future.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class CodeUtils {

    /**
     * @deprecated use {@link Assert.nonNull(T, String))
     */
    public static <T> T checkNull(T object, String argumentName) {
        return Assert.nonNullArgument(object, argumentName);
    }

    /**
     * @deprecated use {@link Assert.nonEmpty(char[], String))
     */
    public static char[] checkEmpty(char[] array, String name) {
        return Assert.nonEmpty(array, name);
    }

    /**
     * @deprecated use {@link Assert.nonEmpty(int[], String))
     */
    public static int[] checkEmpty(int[] array, String name) {
        return Assert.nonEmpty(array, name);
    }

    /**
     * @deprecated use {@link Assert.nonEmpty(long[], String))
     */
    public static long[] checkEmpty(long[] array, String name) {
        return Assert.nonEmpty(array, name);
    }

    /**
     * @deprecated use {@link Assert.nonEmpty(float[], String))
     */
    public static float[] checkEmpty(float[] array, String name) {
        return Assert.nonEmpty(array, name);
    }

    /**
     * @deprecated use {@link Assert.nonEmpty(double[], String))
     */
    public static double[] checkEmpty(double[] array, String name) {
        return Assert.nonEmpty(array, name);
    }

    /**
     * @deprecated use {@link Assert.nonEmpty(T[], String))
     */
    public static <T> T[] checkEmpty(T[] array, String name) {
        return Assert.nonEmpty(array, name);
    }

    /**
     * @deprecated use {@link Assert.nonEmpty(char[], String))
     */
    public static <T extends Collection<?>> T checkEmpty(T collection, String name) {
        return Assert.nonEmpty(collection, name);
    }

    /**
     * @deprecated use {@link Assert.nonEmpty(Assert.nonNull(T, String), String))
     */
    public static <T extends Collection<?>> T checkNullOrEmpty(T collection, String name) {
        return Assert.nonEmpty(Assert.nonNullArg(collection));
    }

    /**
     * @deprecated use {@link Assert.nonEmpty(String, String))
     */
    public static String nonEmptyString(String string, String name) {
        return Assert.nonEmpty(string, name);
    }

    /**
     * @deprecated use {@link CollectionUtils.addToMapOfHashSets(Map, K, V))
     */
    public static <K, V> void addToMapOfHashSets(Map<K, HashSet<V>> map, K key, V value) {
        CollectionUtils.addToMapOfHashSets(map, key, value);
    }

    /**
     * @deprecated use
     * {@link CollectionUtils.addToMapOfArrayLists(Map, K, Collection<V>))
     */
    public static <K, V> void addToMapOfHashSets(Map<K, HashSet<V>> map, K key, Collection<V> collection) {
        CollectionUtils.addToMapOfHashSets(map, key, collection);
    }

    /**
     * @deprecated use {@link CollectionUtils.addToMapOfArrayLists(Map, K, V))
     */
    public static <K, V> void addToMapOfArrayLists(Map<K, ArrayList<V>> map, K key, V value) {
        CollectionUtils.addToMapOfArrayLists(map, key, value);
    }

    /**
     * @deprecated use
     * {@link CollectionUtils.addToMapOfArrayLists(Map, K, Collection<V>))
     */
    public static <K, V> void addToMapOfArrayLists(Map<K, ArrayList<V>> map, K key, Collection<V> collection) {
        CollectionUtils.addToMapOfArrayLists(map, key, collection);
    }

    /**
     * @deprecated use {@link CollectionUtils.putToMapOfHashMaps(Map, K, K2, V))
     */
    public static <K, K2, V> void putToMapOfHashMaps(Map<K, Map<K2, V>> map, K key, K2 subkey, V value) {
        if (!map.containsKey(key) || map.get(key) == null) {
            map.put(key, new HashMap<>());
        }
        map.get(key).put(subkey, value);
    }

    public static <K, K2, V> void putToMapOfConcurrentHashMaps(
            Map<K, Map<K2, V>> map,
            K key,
            K2 subkey,
            V value
    ) {
        // Ensure the outer map is a ConcurrentHashMap
        if (!(map instanceof ConcurrentHashMap)) {
            throw new IllegalArgumentException("Outer map must be a ConcurrentHashMap for thread safety.");
        }

        // Use computeIfAbsent to atomically get or create the inner map
        Map<K2, V> innerMap = map.computeIfAbsent(key, k -> new ConcurrentHashMap<>());

        // Put the value into the inner map
        innerMap.put(subkey, value);
    }

}
