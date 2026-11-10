package cz.caver.nma;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import cz.caver.nma.computation.ComputationHandle;
import cz.caver.nma.computation.ComputationRegistry;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * Manages suggestion computations (composition and enhancement) with
 * workspace-aware cancellation support.
 *
 * <p>
 * Integrates with {@link ComputationRegistry} to ensure computations are
 * properly cancelled during workspace transitions.</p>
 */
public class SuggestionComputationManager {

    private static final Log LOG = new Log(SuggestionComputationManager.class);

    // ==================== Dependencies ====================
    /**
     * Reference to the computation registry for workspace-aware cancellation.
     * Set via {@link #setComputationRegistry(ComputationRegistry)}.
     */
    private ComputationRegistry computationRegistry;

    // ==================== Computation Tracking ====================
    /**
     * Track active computation handles per structure and type. Key format:
     * "structureName:computationType"
     */
    private final Map<String, ComputationHandle> activeHandles = new ConcurrentHashMap<>();

    /**
     * Legacy: Track active computations per structure (for backward
     * compatibility).
     *
     * @deprecated Use activeHandles instead
     */
    private final Map<Structure, CompletableFuture<Void>> activeComputations = new ConcurrentHashMap<>();

    /**
     * Debounce tracking: last computation start time per structure.
     */
    private final Map<Structure, Long> lastComputationTime = new ConcurrentHashMap<>();

    /**
     * Progress listeners for UI updates.
     */
    private final Set<ProgressListener> progressListeners = new CopyOnWriteArraySet<>();

    // ==================== Configuration ====================
    /**
     * Debounce time in milliseconds
     */
    private static final long DEBOUNCE_TIME_MS = 500;

    // ==================== Types ====================
    public enum ComputationType {
        COMPOSITION_SUGGESTION("Composition"),
        ENHANCEMENT_SUGGESTION("Enhancement");

        private final String displayName;

        ComputationType(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    public interface ProgressListener {

        void onProgress(Structure structure, ComputationType type, int percentage, String message);
    }

    // ==================== Registry Integration ====================
    /**
     * Sets the computation registry for workspace-aware cancellation. Must be
     * called before any computations are started.
     *
     * @param registry The computation registry
     */
    public void setComputationRegistry(ComputationRegistry registry) {
        this.computationRegistry = registry;
        LOG.info("ComputationRegistry set for SuggestionComputationManager");
    }

    /**
     * Gets the computation registry.
     *
     * @return The registry, or null if not set
     */
    public ComputationRegistry getComputationRegistry() {
        return computationRegistry;
    }

    // ==================== Computation Lifecycle ====================
    /**
     * Attempts to start a computation, checking debounce and existing
     * computations.
     *
     * @param structure The structure to compute for
     * @param type The type of computation
     * @return true if computation can proceed, false if debounced or already
     * running
     */
    public boolean tryStartComputation(Structure structure, ComputationType type) {
        long currentTime = System.currentTimeMillis();
        Long lastTime = lastComputationTime.get(structure);

        // Check debounce
        if (lastTime != null && (currentTime - lastTime) < DEBOUNCE_TIME_MS) {
            LOG.debug("Computation for " + structure.getName() + " debounced");
            return false;
        }

        // Check if already computing this type for this structure
        String key = getComputationKey(structure, type);
        ComputationHandle existingHandle = activeHandles.get(key);
        if (existingHandle != null && !existingHandle.isEnded()) {
            LOG.debug("Computation " + type + " already active for " + structure.getName());
            return false;
        }

        lastComputationTime.put(structure, currentTime);
        return true;
    }

    /**
     * Checks if any computation is active for a structure.
     *
     * @param structure The structure to check
     * @return true if any computation is running
     */
    public boolean isComputationActive(Structure structure) {
        // Check new handle-based tracking
        for (ComputationType type : ComputationType.values()) {
            String key = getComputationKey(structure, type);
            ComputationHandle handle = activeHandles.get(key);
            if (handle != null && !handle.isEnded()) {
                return true;
            }
        }

        // Fallback to legacy tracking
        CompletableFuture<Void> future = activeComputations.get(structure);
        return future != null && !future.isDone();
    }

    /**
     * Checks if a specific computation type is active for a structure.
     *
     * @param structure The structure to check
     * @param type The computation type
     * @return true if that specific computation is running
     */
    public boolean isComputationActive(Structure structure, ComputationType type) {
        String key = getComputationKey(structure, type);
        ComputationHandle handle = activeHandles.get(key);
        return handle != null && !handle.isEnded();
    }

    /**
     * Creates and registers a ComputationHandle for a suggestion computation.
     *
     * <p>
     * This method integrates with the ComputationRegistry to ensure workspace
     * transitions properly cancel the computation.</p>
     *
     * @param structure The structure being processed
     * @param type The type of suggestion computation
     * @return A new ComputationHandle, or null if registry is not available
     */
    public ComputationHandle startComputation(Structure structure, ComputationType type) {
        if (computationRegistry == null) {
            LOG.warn("ComputationRegistry not set - computation will not be workspace-aware");
            return null;
        }

        // Check if workspace is loading
        if (computationRegistry.isLoadingWorkspace()) {
            LOG.info("Rejecting " + type + " computation - workspace is loading");
            return null;
        }

        String computationType = "Suggestion-" + type.name();
        // stopped by every trigger: its structure's removal, a workspace load, quitting and its promise's cancel (B2d)
        ComputationHandle handle = computationRegistry.startComputation(computationType, structure).stopOnEveryTrigger();

        // Register cleanup callback
        handle.onComplete(() -> {
            LOG.info(type + " computation cleanup triggered for: " + structure.getName());
            String key = getComputationKey(structure, type);
            activeHandles.remove(key);
        });

        // Track in our local map
        String key = getComputationKey(structure, type);
        activeHandles.put(key, handle);

        LOG.info("Started " + type + " computation for " + structure.getName()
                + " (handle: " + handle.getId() + ")");

        return handle;
    }

    /**
     * Legacy method for backward compatibility.
     *
     * @deprecated Use {@link #startComputation(Structure, ComputationType)}
     * instead
     */
    @Deprecated
    public void registerComputation(Structure structure, CompletableFuture<Void> future) {
        activeComputations.put(structure, future);
        future.whenComplete((result, error) -> {
            activeComputations.remove(structure);
        });
    }

    /**
     * Marks a computation as complete and unregisters it.
     *
     * @param handle The computation handle
     */
    public void completeComputation(ComputationHandle handle) {
        if (handle == null) {
            return;
        }

        // Remove from local tracking
        activeHandles.entrySet().removeIf(entry -> entry.getValue() == handle);

        // Unregister from registry
        if (computationRegistry != null) {
            computationRegistry.unregister(handle);
        }

        LOG.debug("Completed computation: " + handle.getId());
    }

    /**
     * Cancels a specific computation type for a structure.
     *
     * @param structure The structure
     * @param type The computation type to cancel
     */
    public void cancelComputation(Structure structure, ComputationType type) {
        String key = getComputationKey(structure, type);
        ComputationHandle handle = activeHandles.get(key);

        if (handle != null && !handle.isEnded()) {
            handle.cancel("User cancelled " + type.getDisplayName() + " computation");
            activeHandles.remove(key);
            LOG.info("Cancelled " + type + " computation for " + structure.getName());
        }

        // Also cancel legacy future if present
        CompletableFuture<Void> future = activeComputations.get(structure);
        if (future != null && !future.isDone()) {
            future.cancel(true);
            activeComputations.remove(structure);
        }
    }

    /**
     * Cancels all computations for a structure.
     *
     * @param structure The structure
     */
    public void cancelComputation(Structure structure) {
        for (ComputationType type : ComputationType.values()) {
            cancelComputation(structure, type);
        }
    }

    /**
     * Cancels all active computations.
     */
    public void cancelAllComputations() {
        // Cancel all handles
        for (ComputationHandle handle : activeHandles.values()) {
            if (!handle.isEnded()) {
                handle.cancel("Cancelling all suggestion computations");
            }
        }
        activeHandles.clear();

        // Cancel legacy futures
        activeComputations.values().forEach(future -> {
            if (!future.isDone()) {
                future.cancel(true);
            }
        });
        activeComputations.clear();

        LOG.info("Cancelled all suggestion computations");
    }

    /**
     * Cancels all computations from workspace generations before the specified
     * generation. Called by NMAController during workspace transitions.
     *
     * @param generation The new workspace generation
     * @return Number of computations cancelled
     */
    public int cancelAllBefore(long generation) {
        int cancelled = 0;

        for (Map.Entry<String, ComputationHandle> entry : activeHandles.entrySet()) {
            ComputationHandle handle = entry.getValue();
            if (!handle.isEnded() && handle.getWorkspaceGeneration() < generation) {
                handle.cancel("Workspace transition to generation " + generation);
                cancelled++;
            }
        }

        // Clean up ended handles
        activeHandles.entrySet().removeIf(entry -> entry.getValue().isEnded());

        if (cancelled > 0) {
            LOG.info("Cancelled " + cancelled + " suggestion computations for workspace transition");
        }

        return cancelled;
    }

    // ==================== Progress Notification ====================
    public void addProgressListener(ProgressListener listener) {
        progressListeners.add(listener);
    }

    public void removeProgressListener(ProgressListener listener) {
        progressListeners.remove(listener);
    }

    /**
     * Notifies progress listeners of computation progress.
     *
     * @param structure The structure being processed
     * @param type The computation type
     * @param percentage Progress percentage (0-100)
     * @param message Status message
     */
    public void notifyProgress(Structure structure, ComputationType type, int percentage, String message) {
        progressListeners.forEach(listener
                -> listener.onProgress(structure, type, percentage, message)
        );
    }

    // ==================== Utility ====================
    /**
     * Generates a unique key for tracking computations.
     */
    private String getComputationKey(Structure structure, ComputationType type) {
        return structure.getName() + ":" + type.name();
    }

    /**
     * Gets the number of active computations.
     *
     * @return Count of active computations
     */
    public int getActiveComputationCount() {
        return (int) activeHandles.values().stream()
                .filter(h -> !h.isEnded())
                .count();
    }
}
