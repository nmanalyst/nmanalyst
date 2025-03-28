package cz.caver.nma.util;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.StorableNMAResult;
import java.util.AbstractMap;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Utility class for batch processing workspace data across multiple structures.
 * This helps optimize loading performance by categorizing and prioritizing
 * work.
 */
public class WorkspaceBatchProcessor {

    private static final Log LOG = new Log(Functions.class);

    /**
     * Processes structures in optimized batches based on path resolution needs.
     *
     * @param structures Map of structures to their storable results
     * @param processor Function to process each structure
     * @param <T> Type of storable result
     * @return Mapping of structures to processing results
     */
    public static <T> Map<Structure, Object> processStructuresInBatches(
            Map<Structure, T> structures,
            Function<T, CompletableFuture<Object>> processor) {

        if (structures == null || structures.isEmpty()) {
            return new HashMap<>();
        }

        LOG.info("Processing " + structures.size() + " structures in optimized batches");

        // Categorize structures by likelihood of path resolution difficulty
        List<Map.Entry<Structure, T>> simpleResolutions = new ArrayList<>();
        List<Map.Entry<Structure, T>> complexResolutions = new ArrayList<>();

        // Categorize based on whether structures have absolute paths or relative paths
        for (Map.Entry<Structure, T> entry : structures.entrySet()) {
            if (entry.getValue() instanceof StorableNMAResult) {
                StorableNMAResult result = (StorableNMAResult) entry.getValue();

                // If it has a computation directory with no relative path, likely needs complex resolution
                if (result.computationDirectory != null
                        && (result.relativeComputationPath == null || result.relativeComputationPath.isEmpty())) {
                    complexResolutions.add(entry);
                } else {
                    simpleResolutions.add(entry);
                }
            } else {
                // Default to simple resolution for non-NMA results
                simpleResolutions.add(entry);
            }
        }

        LOG.info("Categorized structures: " + simpleResolutions.size() + " simple, "
                + complexResolutions.size() + " complex");

        // Process simple resolutions first with a limited thread pool
        ExecutorService simpleExecutor = Executors.newFixedThreadPool(
                Math.min(4, Runtime.getRuntime().availableProcessors()),
                r -> {
                    Thread t = new Thread(r, "SimpleResolution-Worker");
                    t.setDaemon(true);
                    return t;
                });

        // Start processing simple resolutions
        List<CompletableFuture<AbstractMap.SimpleEntry<Structure, Object>>> simpleFutures
                = simpleResolutions.stream()
                        .map(entry -> {
                            return CompletableFuture.supplyAsync(() -> {
                                try {
                                    Object result = processor.apply(entry.getValue()).get();
                                    return new AbstractMap.SimpleEntry<Structure, Object>(entry.getKey(), result);
                                } catch (InterruptedException | ExecutionException e) {
                                    LOG.warn("Error processing simple resolution for "
                                            + entry.getKey().getName() + ": " + e.getMessage());
                                    return new AbstractMap.SimpleEntry<Structure, Object>(entry.getKey(), null);
                                }
                            }, simpleExecutor);
                        })
                        .collect(Collectors.toList());

        // Create a combined future for all simple resolutions
        CompletableFuture<Void> allSimpleFutures = CompletableFuture.allOf(
                simpleFutures.toArray(new CompletableFuture[0]));

        // Process complex resolutions with a more limited thread pool
        ExecutorService complexExecutor = Executors.newFixedThreadPool(
                Math.min(2, Runtime.getRuntime().availableProcessors()),
                r -> {
                    Thread t = new Thread(r, "ComplexResolution-Worker");
                    t.setDaemon(true);
                    return t;
                });

        // Start processing complex resolutions
        List<CompletableFuture<AbstractMap.SimpleEntry<Structure, Object>>> complexFutures
                = complexResolutions.stream()
                        .map(entry -> {
                            return CompletableFuture.supplyAsync(() -> {
                                try {
                                    Object result = processor.apply(entry.getValue()).get();
                                    return new AbstractMap.SimpleEntry<Structure, Object>(entry.getKey(), result);
                                } catch (InterruptedException | ExecutionException e) {
                                    LOG.warn("Error processing complex resolution for "
                                            + entry.getKey().getName() + ": " + e.getMessage());
                                    return new AbstractMap.SimpleEntry<Structure, Object>(entry.getKey(), null);
                                }
                            }, complexExecutor);
                        })
                        .collect(Collectors.toList());

        // Create a combined future for all complex resolutions
        CompletableFuture<Void> allComplexFutures = CompletableFuture.allOf(
                complexFutures.toArray(new CompletableFuture[0]));

        // Combine all results
        Map<Structure, Object> results = new HashMap<>();

        try {
            // Wait for all futures to complete
            allSimpleFutures.get(5, TimeUnit.MINUTES);
            allComplexFutures.get(5, TimeUnit.MINUTES);

            // Collect results from simple resolutions
            for (CompletableFuture<AbstractMap.SimpleEntry<Structure, Object>> future : simpleFutures) {
                Map.Entry<Structure, Object> entry = future.get();
                if (entry != null && entry.getKey() != null) {
                    results.put(entry.getKey(), entry.getValue());
                }
            }

            // Collect results from complex resolutions
            for (CompletableFuture<AbstractMap.SimpleEntry<Structure, Object>> future : complexFutures) {
                AbstractMap.SimpleEntry<Structure, Object> entry = future.get();
                if (entry != null && entry.getKey() != null) {
                    results.put(entry.getKey(), entry.getValue());
                }
            }

        } catch (Exception e) {
            LOG.warn("Error waiting for batch processing: " + e.getMessage());
        } finally {
            // Shut down executors
            simpleExecutor.shutdown();
            complexExecutor.shutdown();
            try {
                if (!simpleExecutor.awaitTermination(2, TimeUnit.SECONDS)) {
                    simpleExecutor.shutdownNow();
                }
                if (!complexExecutor.awaitTermination(2, TimeUnit.SECONDS)) {
                    complexExecutor.shutdownNow();
                }
            } catch (InterruptedException e) {
                simpleExecutor.shutdownNow();
                complexExecutor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }

        LOG.info("Batch processing completed for " + results.size() + " structures");
        return results;
    }
}
