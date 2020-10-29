package com.caversoft.core.collection;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

/**
 * Class encapsulating list utilities.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class ListUtils {
    
    /**
     * Returns last element of the list.
     * 
     * @param <T>
     * @param list
     * 
     * @return
     * 
     * @throws NoSuchElementException if the list is empty
     */
    public static <T> T getLast(List<T> list) {
        return findLast(list).get();
    }
    
    /**
     * Finds last element of the list.
     * 
     * @param <T>
     * @param list
     * 
     * @return 
     */
    public static <T> Optional<T> findLast(List<T> list) {
        if (list.isEmpty()) {
            return Optional.empty();
        }
        int lastIdx = list.size() - 1;
        return Optional.of(list.get(lastIdx));
    }
    
}
