package cz.caver.workspace.impl;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * A wrapper for two maps: {@code first} maps by first key, and {@code second}
 * maps by second key.
 * 
 * @param <K1> first key type
 * @param <K2> second key type
 * @param <V> value type
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class TwoKeyMap<K1, K2, V> {
    
    private Map<K1, V> first = new HashMap<>();
    private Map<K2, V> second = new HashMap<>();
    
    public void clear() {
        first.clear();
        second.clear();
    }
    
    public boolean containsFirstKey(K1 key) {
        return first.containsKey(key);
    }
    
    public boolean containsSecondKey(K2 key) {
        return second.containsKey(key);
    }
    
    public V getByFirst(K1 key) {
        return first.get(key);
    }
    
    public V getBySecond(K2 key) {
        return second.get(key);
    }
    
    public V put(K1 firstKey, K2 secondKey, V value) {
        first.put(firstKey, value);
        second.put(secondKey, value);
        return value;
    }

    public Collection<V> values() {
        return first.values();
    }
    
}
