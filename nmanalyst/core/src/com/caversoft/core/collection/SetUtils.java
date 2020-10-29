package com.caversoft.core.collection;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Class encapsulating set utilities.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class SetUtils {
    
    @SafeVarargs
    @SuppressWarnings("varargs")
    public static <T> Set<T> newHashSet(T ... elements) {
        return new HashSet<>(Arrays.asList(elements));
    }
    
    @SafeVarargs
    @SuppressWarnings("varargs")
    public static <T> Set<T> newUnmodifiableHashSet(T ... elements) {
        return Collections.unmodifiableSet(newHashSet(elements));
    }
    
}
