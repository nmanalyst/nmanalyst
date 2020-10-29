package com.caversoft.core.utilities;

import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import net.tascalate.concurrent.Promise;
import net.tascalate.concurrent.Promises;

/**
 *
 * @author Adam
 */
public class PromiseUtils {
    
    public static boolean cancelledOrFailed(Promise<?> p) {
        if (!p.isDone()) {
            // not completed yet
            return false;
        }
        if (p.isCancelled()) {
            return true;
        }
        // check whether failed
        try {
            p.get();
        } catch (InterruptedException | ExecutionException ex) {
            return true;
        }
        return false;
    }
    
    /**
     * Workaround for {@link Promises#failure} whose result type is not
     * generic.
     * 
     * @param <T> result type
     * @param cause cause
     * 
     * @return failed promise which has an inferred generic type
     */
    @SuppressWarnings("unchecked")
    public static <T> Promise<T> failure(Throwable cause) {
        return (Promise<T>) Promises.failure(cause);
    }
    
    /**
     * Workaround for {@link Promises#all} argument type is a generic array
     * which is hard to create in Java.
     * 
     * @param <T> result type
     * @param promises promises
     * 
     * @return a promise which is completed when all {@code promises} are
     *   complete
     */
    @SuppressWarnings("unchecked")
    public static <T> Promise<List<T>> all(Collection<? extends CompletionStage<? extends T>> promises) {
        return Promises.all((CompletionStage<T>[]) promises.stream().toArray(CompletionStage<?>[]::new));
    }
    
}
