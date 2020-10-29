package com.caversoft.core.utilities;

/**
 * Supplier that can throw exception. See {@link java.util.function.Supplier}.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@FunctionalInterface
public interface ThrowableSupplier<T> {
    
    public T supply() throws Exception;
    
}
