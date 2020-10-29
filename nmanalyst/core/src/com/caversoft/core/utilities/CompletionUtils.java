package com.caversoft.core.utilities;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executor;
import java.util.function.Function;
import java.util.function.Supplier;
import net.tascalate.concurrent.Promise;

/**
 * Utility methods that make usage of {@link CompletableFuture} easier. Some of
 * them, e.g., {@link #failed} are planned to be part of JDK9.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class CompletionUtils {
    
    /**
     * Creates a new {@link CompletableFuture} which is completed exceptionally.
     * 
     * @param <U>
     * @param cause cause of the exceptional completion
     * 
     * @return 
     */
    public static <U> CompletableFuture<U> failed(Throwable cause) {
        CompletableFuture<U> cf = new CompletableFuture<>();
        cf.completeExceptionally(cause);
        return cf;
    }
    
    /**
     * Executes a supplier which might fail by throwing an exception.
     * 
     * @param <U>
     * @param supplier
     * @return 
     */
    public static <U> CompletableFuture<U> supplyThrowableAsync(Callable<U> supplier) {
        CompletableFuture<Result> cf = CompletableFuture.supplyAsync(() -> {
            return callUnchecked(supplier);
        });
        return handleFailure(cf);
    }
    
    /**
     * Executes a supplier which might fail by throwing an exception.
     * 
     * @param <U>
     * @param supplier
     * @param executor
     * @return 
     */
    public static <U> CompletableFuture<U> supplyThrowableAsync(Callable<U> supplier, Executor executor) {
        CompletableFuture<Result> cf = CompletableFuture.supplyAsync(() -> {
            return callUnchecked(supplier);
        }, executor);
        return handleFailure(cf);
    }
    
    public static <T, U> Promise<U> thenApplyThrowableAsync(Promise<T> cs, ThrowableFunction<T, U> fn, Executor executor) {
        Promise<Result> p = cs.thenApplyAsync(t -> {
            return applyUnchecked(fn, t);
        }, executor);
        return p.thenCompose(r -> {
            if (r.ex != null) {
                return failed(r.ex);
            } else {
                @SuppressWarnings("unchecked")
                U value = (U) r.value;
                return CompletableFuture.completedFuture(value);
            }
        });
    }
    
    public static <T, U> Function<T, U> wrapThrowableFunction(ThrowableFunction<T, U> fn) {
        return (value) -> {
            try {
                return fn.apply(value);
            } catch (Exception ex) {
                throw new CompletionException(ex);
            }
        };
    }
    
    public static <T> Supplier<T> wrapThrowableSupplier(ThrowableSupplier<T> s) {
        return () -> {
            try {
                return s.supply();
            } catch (Exception ex) {
                throw new CompletionException(ex);
            }
        };
    }
    
    private static Result callUnchecked(Callable<?> c) {
        try {
            return Result.succeeded(c.call());
        } catch (Exception ex) {
            return Result.failed(ex);
        }
    }
    
    private static <T> Result applyUnchecked(ThrowableFunction<T, ?> fn, T value) {
        try {
            return Result.succeeded(fn.apply(value));
        } catch (Exception ex) {
            return Result.failed(ex);
        }
    }
    
    private static <U, T extends CompletionStage<Result>> CompletableFuture<U> handleFailure(T cf) {
        return cf.thenCompose(r -> {
            if (r.ex != null) {
                return failed(r.ex);
            } else {
                @SuppressWarnings("unchecked")
                U value = (U) r.value;
                return CompletableFuture.completedFuture(value);
            }
        }).toCompletableFuture();
    }
    
    private static class Result {
        
        Object value;
        Throwable ex;

        public Result(Object value, Throwable ex) {
            this.value = value;
            this.ex = ex;
        }
        
        static Result succeeded(Object value) {
            return new Result(value, null);
        }
        
        static Result failed(Throwable ex) {
            return new Result(null, ex);
        }
        
    }
    
}
