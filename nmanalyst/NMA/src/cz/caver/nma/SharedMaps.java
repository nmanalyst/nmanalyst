package cz.caver.nma;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Walks of the maps the controllers and windows share between threads. Each such map is a synchronized map
 * (Collections.synchronizedMap): its get, put and remove take the map's own lock, but a walk over one of its views
 * does not. A walk here takes the map's lock only while it copies the keys, the values or the entries; it then goes
 * over the copy outside the lock, so that what it calls (a test, another map's get) never runs under this map's lock;
 * a walk that removes removes after it, one key at a time, each remove under the lock again.
 */
public final class SharedMaps {

    private SharedMaps() {
    }

    /** The map's keys, copied under its lock. */
    public static <K> List<K> keys(Map<K, ?> map) {
        synchronized (map) {
            return new ArrayList<>(map.keySet());
        }
    }

    /** The map's values, copied under its lock. */
    public static <V> List<V> values(Map<?, V> map) {
        synchronized (map) {
            return new ArrayList<>(map.values());
        }
    }

    /** The map's entries, each key with its value as they were, copied under its lock. */
    public static <K, V> List<Map.Entry<K, V>> entries(Map<K, V> map) {
        synchronized (map) {
            List<Map.Entry<K, V>> copy = new ArrayList<>(map.size());
            for (Map.Entry<K, V> e : map.entrySet()) {
                copy.add(new AbstractMap.SimpleImmutableEntry<>(e));
            }
            return copy;
        }
    }

    /** Removes the keys the test holds for, tested on a copy of the keys; true when one was. */
    public static <K> boolean removeKeysIf(Map<K, ?> map, Predicate<? super K> test) {
        boolean removed = false;
        for (K key : keys(map)) {
            if (test.test(key)) {
                map.remove(key);
                removed = true;
            }
        }
        return removed;
    }

    /**
     * Removes the entries the test holds for, tested on a copy of the entries; each is removed only if its key still
     * maps to the value tested. True when one was.
     */
    public static <K, V> boolean removeEntriesIf(Map<K, V> map, Predicate<? super Map.Entry<K, V>> test) {
        boolean removed = false;
        for (Map.Entry<K, V> e : entries(map)) {
            if (test.test(e) && map.remove(e.getKey(), e.getValue())) {
                removed = true;
            }
        }
        return removed;
    }

    /** Removes the entries whose value the test holds for, as removeEntriesIf. */
    public static <K, V> boolean removeValuesIf(Map<K, V> map, Predicate<? super V> test) {
        return removeEntriesIf(map, e -> test.test(e.getValue()));
    }
}
