package cz.caver.nma.util;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

public final class PromiseConfig {

    // ------------------------------------------------------------------ //
    //  private helpers                                                    //
    // ------------------------------------------------------------------ //
    private static ExecutorService createPool(String prefix, int size) {
        AtomicInteger n = new AtomicInteger();
        return Executors.newFixedThreadPool(
            size,
            r -> {
                Thread t = new Thread(r, prefix + n.getAndIncrement());
                t.setDaemon(true);
                return t;
            });
    }

    // ------------------------------------------------------------------ //
    //  executors                                                          //
    // ------------------------------------------------------------------ //
    private static volatile ExecutorService computationExecutor;
    private static volatile ExecutorService ioExecutor;

    public static synchronized void setComputationExecutor(ExecutorService ex) {
        computationExecutor = ex;
    }

    public static synchronized void setIoExecutor(ExecutorService ex) {
        ioExecutor = ex;
    }

    public static ExecutorService getComputationExecutor() {
        if (computationExecutor == null || computationExecutor.isShutdown()) {
            computationExecutor = createPool("compute-", Runtime.getRuntime().availableProcessors());
        }
        return computationExecutor;
    }

    public static ExecutorService getIoExecutor() {
        if (ioExecutor == null || ioExecutor.isShutdown()) {
            ioExecutor = createPool("io-", Runtime.getRuntime().availableProcessors() * 2);
        }
        return ioExecutor;
    }

    // ------------------------------------------------------------------ //
    //  convenience wrappers                                               //
    // ------------------------------------------------------------------ //
    public static <T> CompletableFuture<T> runComputation(Supplier<T> task) {
        return CompletableFuture.supplyAsync(task, getComputationExecutor());
    }

    public static <T> CompletableFuture<T> runIo(Supplier<T> task) {
        return CompletableFuture.supplyAsync(task, getIoExecutor());
    }

    private PromiseConfig() {}
}
