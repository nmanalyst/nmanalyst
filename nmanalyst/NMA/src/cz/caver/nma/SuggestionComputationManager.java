/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

public class SuggestionComputationManager {

    private static final Log LOG = new Log(SuggestionComputationManager.class);

    // Track active computations per structure
    private final Map<Structure, CompletableFuture<Void>> activeComputations = new ConcurrentHashMap<>();
    private final Map<Structure, Long> lastComputationTime = new ConcurrentHashMap<>();
    private final Set<ProgressListener> progressListeners = new CopyOnWriteArraySet<>();

    // Debounce time in milliseconds
    private static final long DEBOUNCE_TIME_MS = 500;

    public enum ComputationType {
        COMPOSITION_SUGGESTION,
        ENHANCEMENT_SUGGESTION
    }

    public interface ProgressListener {

        void onProgress(Structure structure, ComputationType type, int percentage, String message);
    }

    public boolean tryStartComputation(Structure structure, ComputationType type) {
        long currentTime = System.currentTimeMillis();
        Long lastTime = lastComputationTime.get(structure);

        // Check debounce
        if (lastTime != null && (currentTime - lastTime) < DEBOUNCE_TIME_MS) {
            LOG.debug("Computation for " + structure.getName() + " debounced");
            return false;
        }

        // Check if already computing
        if (isComputationActive(structure)) {
            LOG.debug("Computation already active for " + structure.getName());
            return false;
        }

        lastComputationTime.put(structure, currentTime);
        return true;
    }

    public boolean isComputationActive(Structure structure) {
        CompletableFuture<Void> future = activeComputations.get(structure);
        return future != null && !future.isDone();
    }

    public void registerComputation(Structure structure, CompletableFuture<Void> future) {
        activeComputations.put(structure, future);
        future.whenComplete((result, error) -> {
            activeComputations.remove(structure);
        });
    }

    public void cancelComputation(Structure structure) {
        CompletableFuture<Void> future = activeComputations.get(structure);
        if (future != null && !future.isDone()) {
            future.cancel(true);
            activeComputations.remove(structure);
        }
    }

    public void cancelAllComputations() {
        activeComputations.values().forEach(future -> {
            if (!future.isDone()) {
                future.cancel(true);
            }
        });
        activeComputations.clear();
    }

    public void addProgressListener(ProgressListener listener) {
        progressListeners.add(listener);
    }

    public void removeProgressListener(ProgressListener listener) {
        progressListeners.remove(listener);
    }

    protected void notifyProgress(Structure structure, ComputationType type, int percentage, String message) {
        progressListeners.forEach(listener
                -> listener.onProgress(structure, type, percentage, message)
        );
    }
}
