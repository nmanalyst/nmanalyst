package cz.caver.nma.util;

import com.caversoft.log.Log;
import cz.caver.gui.functions.Functions;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * Utility class for checking multiple potential file paths in parallel. This
 * can significantly speed up file resolution when searching in multiple
 * locations.
 */
public class ParallelPathChecker {

    private static final Log LOG = new Log(Functions.class);
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(
            Math.min(Runtime.getRuntime().availableProcessors(), 4),
            r -> {
                Thread t = new Thread(r, "PathChecker-Worker");
                t.setDaemon(true);
                return t;
            }
    );

    /**
     * Checks multiple paths in parallel and returns the first one that exists.
     *
     * @param paths The list of paths to check
     * @return The first path that exists, or empty if none exists
     */
    public static Optional<File> findFirstExisting(List<File> paths) {
        if (paths == null || paths.isEmpty()) {
            return Optional.empty();
        }

        // For small lists, just check sequentially
        if (paths.size() <= 2) {
            return paths.stream()
                    .filter(file -> file != null && file.exists())
                    .findFirst();
        }

        try {
            // Create a future for each path check
            List<CompletableFuture<Optional<File>>> futures = new ArrayList<>();
            for (File path : paths) {
                if (path == null) {
                    continue;
                }

                CompletableFuture<Optional<File>> future = CompletableFuture.supplyAsync(() -> {
                    if (path.exists()) {
                        return Optional.of(path);
                    } else {
                        return Optional.empty();
                    }
                }, EXECUTOR);

                futures.add(future);
            }

            // Wait for any future to complete with a result
            CompletableFuture<Optional<File>> anyFuture = CompletableFuture.anyOf(
                    futures.toArray(new CompletableFuture[0]))
                    .thenApply(result -> (Optional<File>) result);

            // If any path exists, return it immediately
            Optional<File> result = anyFuture.get(5, TimeUnit.SECONDS);
            if (result.isPresent()) {
                return result;
            }

            // Otherwise, wait for all futures to complete and return empty
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                    .get(5, TimeUnit.SECONDS);

            return Optional.empty();
        } catch (Exception e) {
            LOG.warn("Error during parallel path checking: " + e.getMessage());
            // Fall back to sequential checking on error
            return paths.stream()
                    .filter(file -> file != null && file.exists())
                    .findFirst();
        }
    }

    /**
     * Checks multiple path transformations in parallel and returns the first
     * valid result.
     *
     * @param path The original path to transform
     * @param transformations The list of transformations to apply
     * @return The first valid transformed path, or empty if none is valid
     */
    public static <T> Optional<T> findFirstValidTransformation(
            File path,
            List<Function<File, Optional<T>>> transformations) {

        if (path == null || transformations == null || transformations.isEmpty()) {
            return Optional.empty();
        }

        // For small lists of transformations, just check sequentially
        if (transformations.size() <= 2) {
            return transformations.stream()
                    .map(t -> t.apply(path))
                    .filter(Optional::isPresent)
                    .map(Optional::get)
                    .findFirst();
        }

        try {
            // Create a future for each transformation
            List<CompletableFuture<Optional<T>>> futures = new ArrayList<>();
            for (Function<File, Optional<T>> transformation : transformations) {
                CompletableFuture<Optional<T>> future = CompletableFuture.supplyAsync(() -> {
                    return transformation.apply(path);
                }, EXECUTOR);

                futures.add(future);
            }

            // Wait for any future to complete with a result
            CompletableFuture<Optional<T>> anyFuture = CompletableFuture.anyOf(
                    futures.toArray(new CompletableFuture[0]))
                    .thenApply(result -> (Optional<T>) result);

            // Get the first result that is present
            Optional<T> result = anyFuture.get(5, TimeUnit.SECONDS);
            if (result.isPresent()) {
                return result;
            }

            // Otherwise, wait for all futures to complete and return empty
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                    .get(5, TimeUnit.SECONDS);

            // Find any successful transformation
            for (CompletableFuture<Optional<T>> future : futures) {
                Optional<T> optResult = future.get();
                if (optResult.isPresent()) {
                    return optResult;
                }
            }

            return Optional.empty();
        } catch (Exception e) {
            LOG.warn("Error during parallel transformations: " + e.getMessage());
            // Fall back to sequential checking on error
            return transformations.stream()
                    .map(t -> t.apply(path))
                    .filter(Optional::isPresent)
                    .map(Optional::get)
                    .findFirst();
        }
    }

    /**
     * Shuts down the executor service.
     */
    public static void shutdown() {
        EXECUTOR.shutdown();
        try {
            if (!EXECUTOR.awaitTermination(2, TimeUnit.SECONDS)) {
                EXECUTOR.shutdownNow();
            }
        } catch (InterruptedException e) {
            EXECUTOR.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
