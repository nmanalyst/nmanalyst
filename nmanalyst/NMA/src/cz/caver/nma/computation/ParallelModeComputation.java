package cz.caver.nma.computation;

import com.caversoft.log.Log;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Utility for parallel computation across normal modes with cancellation
 * support.
 *
 * <p>
 * This class manages a thread pool and provides methods for parallel batch
 * processing of mode computations. It integrates with {@link CancellationToken}
 * to ensure prompt termination when requested.</p>
 *
 * <h3>Usage:</h3>
 * <pre>{@code
 * ParallelModeComputation parallel = new ParallelModeComputation();
 *
 * double[] results = parallel.computeInParallel(
 *     modeCount,
 *     50,  // batch size
 *     token,
 *     (startIdx, endIdx) -> {
 *         for (int i = startIdx; i < endIdx; i++) {
 *             results[i] = computeOverlapForMode(i);
 *         }
 *     }
 * );
 * }</pre>
 *
 * <p>
 * Thread safety: This class is thread-safe. Multiple computations can run
 * concurrently (though they will share the thread pool).</p>
 */
public class ParallelModeComputation {

    private static final Log LOG = new Log(ParallelModeComputation.class);

    // ==================== Configuration ====================
    /**
     * Default batch size for parallel processing.
     */
    private static final int DEFAULT_BATCH_SIZE = 50;

    /**
     * Minimum items to justify parallel processing.
     */
    private static final int PARALLEL_THRESHOLD = 100;

    // ==================== Thread Pool ====================
    /**
     * The thread pool for parallel execution.
     */
    private final ForkJoinPool executor;

    /**
     * Whether we own the executor (and should shut it down).
     */
    private final boolean ownsExecutor;

    /**
     * Number of parallel threads.
     */
    private final int parallelism;

    // ==================== Constructors ====================
    /**
     * Creates a parallel computation manager using the common ForkJoinPool.
     */
    public ParallelModeComputation() {
        this(ForkJoinPool.commonPool(), false);
    }

    /**
     * Creates a parallel computation manager with a custom parallelism level.
     *
     * @param parallelism Number of parallel threads (0 = use available
     * processors)
     */
    public ParallelModeComputation(int parallelism) {
        int threads = parallelism <= 0 ? Runtime.getRuntime().availableProcessors() : parallelism;
        this.executor = new ForkJoinPool(threads);
        this.ownsExecutor = true;
        this.parallelism = threads;
        LOG.debug("Created ParallelModeComputation with " + threads + " threads");
    }

    /**
     * Creates a parallel computation manager with a provided executor.
     *
     * @param executor The ForkJoinPool to use
     * @param ownsExecutor If true, shutdown() will terminate the executor
     */
    public ParallelModeComputation(ForkJoinPool executor, boolean ownsExecutor) {
        this.executor = executor;
        this.ownsExecutor = ownsExecutor;
        this.parallelism = executor.getParallelism();
    }

    // ==================== Parallel Execution ====================
    /**
     * Functional interface for batch computation. Called with (startIndex,
     * endIndex) where endIndex is exclusive.
     */
    @FunctionalInterface
    public interface BatchComputation {

        /**
         * Compute results for modes in range [startIdx, endIdx).
         *
         * @param startIdx Start index (inclusive)
         * @param endIdx End index (exclusive)
         * @throws Exception if computation fails
         */
        void compute(int startIdx, int endIdx) throws Exception;
    }

    /**
     * Executes a computation in parallel across a range of indices.
     *
     * <p>
     * The range [0, totalCount) is divided into batches. Each batch is
     * processed by a separate task. The computation waits for all tasks to
     * complete (or for cancellation).</p>
     *
     * @param totalCount Total number of items to process
     * @param batchSize Number of items per batch (0 = use default)
     * @param token Cancellation token (may be null)
     * @param computation The computation to run for each batch
     * @return true if completed successfully, false if cancelled or failed
     */
    public boolean computeInParallel(
            int totalCount,
            int batchSize,
            CancellationToken token,
            BatchComputation computation) {

        if (totalCount <= 0) {
            return true;
        }

        // For small counts, run sequentially
        if (totalCount < PARALLEL_THRESHOLD) {
            try {
                computation.compute(0, totalCount);
                return !isCancelled(token);
            } catch (Exception e) {
                LOG.error("Sequential computation failed", e);
                return false;
            }
        }

        int effectiveBatchSize = batchSize <= 0 ? DEFAULT_BATCH_SIZE : batchSize;
        int batchCount = (totalCount + effectiveBatchSize - 1) / effectiveBatchSize;

        // Track completion and errors
        AtomicBoolean errorOccurred = new AtomicBoolean(false);
        CountDownLatch latch = new CountDownLatch(batchCount);

        // Submit batch tasks
        List<Future<?>> futures = new ArrayList<>(batchCount);

        for (int batch = 0; batch < batchCount; batch++) {
            final int startIdx = batch * effectiveBatchSize;
            final int endIdx = Math.min(startIdx + effectiveBatchSize, totalCount);

            Future<?> future = executor.submit(() -> {
                try {
                    // Check cancellation before starting
                    if (isCancelled(token) || errorOccurred.get()) {
                        return;
                    }

                    computation.compute(startIdx, endIdx);

                    // Check cancellation after completing
                    if (isCancelled(token)) {
                        LOG.debug("Batch " + startIdx + "-" + endIdx + " completed but cancelled");
                    }
                } catch (Exception e) {
                    LOG.error("Batch computation failed [" + startIdx + "-" + endIdx + "]", e);
                    errorOccurred.set(true);
                } finally {
                    latch.countDown();
                }
            });

            futures.add(future);

            // Check if we should stop submitting more batches
            if (isCancelled(token)) {
                LOG.info("Stopped submitting batches due to cancellation at batch " + batch);
                // Count down remaining batches
                for (int remaining = batch + 1; remaining < batchCount; remaining++) {
                    latch.countDown();
                }
                break;
            }
        }

        // Wait for completion with periodic cancellation checks
        try {
            while (!latch.await(100, TimeUnit.MILLISECONDS)) {
                if (isCancelled(token)) {
                    LOG.info("Cancellation detected during parallel computation - cancelling futures");
                    cancelFutures(futures);
                    break;
                }
            }
        } catch (InterruptedException e) {
            LOG.info("Parallel computation interrupted");
            Thread.currentThread().interrupt();
            cancelFutures(futures);
            return false;
        }

        boolean success = !errorOccurred.get() && !isCancelled(token);

        LOG.debug("Parallel computation " + (success ? "completed" : "terminated")
                + ": " + totalCount + " items in " + batchCount + " batches");

        return success;
    }

    /**
     * Convenience method with default batch size.
     */
    public boolean computeInParallel(
            int totalCount,
            CancellationToken token,
            BatchComputation computation) {
        return computeInParallel(totalCount, DEFAULT_BATCH_SIZE, token, computation);
    }

    // ==================== Utilities ====================
    /**
     * Checks if the token indicates cancellation.
     */
    private boolean isCancelled(CancellationToken token) {
        return token != null && token.isCancelled();
    }

    /**
     * Cancels all futures in the list.
     */
    private void cancelFutures(List<Future<?>> futures) {
        for (Future<?> future : futures) {
            if (!future.isDone()) {
                future.cancel(true);
            }
        }
    }

    /**
     * Gets the parallelism level.
     */
    public int getParallelism() {
        return parallelism;
    }

    /**
     * Shuts down the executor if we own it. Call this when the computation
     * manager is no longer needed.
     */
    public void shutdown() {
        if (ownsExecutor && executor != null && !executor.isShutdown()) {
            executor.shutdown();
            try {
                if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException e) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }
            LOG.debug("ParallelModeComputation executor shut down");
        }
    }
}
