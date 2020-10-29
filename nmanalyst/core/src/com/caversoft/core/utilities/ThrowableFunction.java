package com.caversoft.core.utilities;

/**
 * Function that can throw exception. See {@link java.util.function.Function}.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@FunctionalInterface
public interface ThrowableFunction<T, R> {
    
    public R apply(T value) throws Exception;
    
}
