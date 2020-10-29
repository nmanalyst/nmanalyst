package com.caversoft.core.utilities.switchmap;

/**
 * Experimental typed map interface which enables to bypass a needed cast of
 * {@code key} argument of {@link java.util.Map#get(Object key)} method.
 * Note, currently not used.
 * 
 * @author Adam Jurčík
 */
public interface TypedMap<K, V> {
    
    public V getTyped(K key);
    
}
