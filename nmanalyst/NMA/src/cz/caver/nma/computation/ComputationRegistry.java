package cz.caver.nma.computation;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * Central registry for tracking and managing asynchronous computations.
 *
 * <p>
 * The ComputationRegistry serves as the single source of truth for all ongoing
 * computations in the NMA module. It provides:</p>
 * <ul>
 * <li>Workspace generation tracking</li>
 * <li>Computation registration and lifecycle management</li>
 * <li>Bulk cancellation for workspace transitions</li>
 * <li>Structure validity tracking</li>
 * </ul>
 *
 * <h3>Thread Safety:</h3>
 * <p>
 * All methods are thread-safe. The registry uses concurrent data structures and
 * atomic operations to ensure consistency under concurrent access.</p>
 *
 * <h3>Workspace Lifecycle Integration:</h3>
 * <pre>
 * // In load() method:
 * long newGen = registry.beginWorkspaceTransition();
 * int cancelled = registry.cancelAllBefore(newGen);
 *
 * // In processAfterLoad(), as structures load:
 * registry.registerStructure(structure);
 *
 * // When loading completes:
 * registry.completeWorkspaceTransition();
 * </pre>
 *
 * <h3>Computation Lifecycle Integration:</h3>
 * <pre>
 * // Starting a computation:
 * ComputationHandle handle = registry.startComputation("SNMV", structure);
 * handle.onCancel(() -> cleanup());
 *
 * // During computation:
 * handle.throwIfCancelled();
 *
 * // When done (automatic via Promise.whenComplete, or manual):
 * registry.unregister(handle);
 * </pre>
 *
 * @author Pierre (PhD Computational Biology)
 * @since 2.0
 */
public final class ComputationRegistry {

    private static final Log LOG = new Log(ComputationRegistry.class);

    // ==================== Workspace Generation Tracking ====================
    /**
     * Current workspace generation counter. Incremented on each workspace load.
     */
    private final AtomicLong workspaceGeneration = new AtomicLong(0);

    /**
     * The generation currently being loaded (-1 if not loading).
     */
    private final AtomicLong loadingGeneration = new AtomicLong(-1);

    /**
     * Structures registered in each workspace generation. Key: generation
     * number, Value: set of structures in that generation.
     */
    private final ConcurrentHashMap<Long, Set<Structure>> structuresByGeneration = new ConcurrentHashMap<>();

    // ==================== Computation Tracking ====================
    /**
     * All active computation handles, keyed by ID.
     */
    private final ConcurrentHashMap<String, ComputationHandle> computations = new ConcurrentHashMap<>();

    /**
     * Index of computations by type for efficient bulk operations.
     */
    private final ConcurrentHashMap<String, Set<String>> computationIdsByType = new ConcurrentHashMap<>();

    /**
     * Index of computations by structure for efficient lookup.
     */
    private final ConcurrentHashMap<Structure, Set<String>> computationIdsByStructure = new ConcurrentHashMap<>();

    // ==================== Configuration ====================
    /**
     * Feature flag to enable/disable eager cancellation. Can be set to false
     * for rollback purposes.
     */
    private volatile boolean eagerCancellationEnabled = true;

    /**
     * Maximum generations to keep structure data for (cleanup threshold).
     */
    private static final int MAX_GENERATIONS_TO_KEEP = 2;

    /**
     * Listeners to be notified when workspace loading completes. Thread-safe:
     * all access through ConcurrentLinkedQueue.
     */
    private final ConcurrentLinkedQueue<Runnable> workspaceCompletionListeners = new ConcurrentLinkedQueue<>();

    /**
     * Registers a one-shot listener that fires when the current workspace
     * loading completes. If no workspace is currently loading, the listener
     * fires immediately.
     *
     * @param listener The callback to execute on completion
     */
    public void onWorkspaceLoadingComplete(Runnable listener) {
        if (!isLoadingWorkspace()) {
            // Not loading — fire immediately
            LOG.debug("No workspace loading in progress — firing listener immediately");
            listener.run();
        } else {
            // Queue for later
            workspaceCompletionListeners.add(listener);
            LOG.debug("Queued workspace completion listener (queue size: " + workspaceCompletionListeners.size() + ")");
        }
    }

    /**
     * Fires and clears all registered workspace completion listeners. Called
     * internally from completeWorkspaceTransition().
     */
    private void fireWorkspaceCompletionListeners() {
        int count = 0;
        Runnable listener;
        while ((listener = workspaceCompletionListeners.poll()) != null) {
            try {
                listener.run();
                count++;
            } catch (Exception ex) {
                LOG.error("Error in workspace completion listener", ex);
            }
        }
        if (count > 0) {
            LOG.info("Fired " + count + " workspace completion listener(s)");
        }
    }

    // ==================== Workspace Lifecycle ====================
    /**
     * Begins a workspace transition.
     *
     * <p>
     * This method should be called at the start of workspace loading, BEFORE
     * clearing existing data. It:</p>
     * <ol>
     * <li>Increments the workspace generation</li>
     * <li>Records that a load is in progress</li>
     * <li>Prepares a new structure set for the incoming workspace</li>
     * </ol>
     *
     * @return The new workspace generation number
     */
    public long beginWorkspaceTransition() {
        long newGeneration = workspaceGeneration.incrementAndGet();
        loadingGeneration.set(newGeneration);

        // Initialize structure set for new generation
        structuresByGeneration.put(newGeneration, ConcurrentHashMap.newKeySet());

        // Cleanup old generations
        cleanupOldGenerations(newGeneration);

        LOG.info("Beginning workspace transition to generation " + newGeneration);

        return newGeneration;
    }

    /**
     * Cancels all computations from workspace generations before the specified
     * generation.
     *
     * <p>
     * This is the core method for eager cancellation. It should be called
     * immediately after {@link #beginWorkspaceTransition()} in the load()
     * method.</p>
     *
     * @param generation Cancel computations with generation < this value @ret
     * urn The number of computations that were cancelled
     */
    public int cancelAllBefore(long generation) {
        if (!eagerCancellationEnabled) {
            LOG.info("Eager cancellation disabled - skipping cancelAllBefore()");
            return 0;
        }

        List<ComputationHandle> toCancel = computations.values().stream()
                .filter(handle -> handle.getWorkspaceGeneration() < generation)
                .filter(handle -> !handle.isEnded())
                .collect(Collectors.toList());

        if (toCancel.isEmpty()) {
            LOG.debug("No computations to cancel for generation < " + generation);
            return 0;
        }

        LOG.info("Cancelling " + toCancel.size() + " computations from generation < " + generation);

        int cancelledCount = 0;
        for (ComputationHandle handle : toCancel) {
            try {
                handle.cancel("Workspace transition to generation " + generation);
                cancelledCount++;
                LOG.debug("Cancelled: " + handle);
            } catch (Exception ex) {
                LOG.warn("Error cancelling computation " + handle.getId() + ": " + ex.getMessage());
            }
        }

        return cancelledCount;
    }

    /**
     * Cancels every running computation of a structure that stops on every
     * trigger (ComputationHandle.stopOnEveryTrigger), as its removal needs: the
     * computations of other structures go on.
     *
     * @param structure The structure whose computations are no longer wanted
     * @param reason Reason for cancellation (for logging)
     * @return The number of computations that were cancelled
     */
    public int cancelForStructure(Structure structure, String reason) {
        if (structure == null) {
            return 0;
        }
        Set<String> ids = computationIdsByStructure.get(structure);
        if (ids == null || ids.isEmpty()) {
            return 0;
        }

        int cancelledCount = 0;
        for (String id : new ArrayList<>(ids)) {
            ComputationHandle handle = computations.get(id);
            if (handle != null && handle.stopsOnEveryTrigger() && !handle.isEnded()) {
                handle.cancel(reason);
                cancelledCount++;
            }
        }
        if (cancelledCount > 0) {
            LOG.info("Cancelled " + cancelledCount + " computations of " + structure.getName() + ": " + reason);
        }
        return cancelledCount;
    }

    /**
     * Cancels every running computation that stops on every trigger
     * (ComputationHandle.stopOnEveryTrigger), of every structure (the
     * application quitting).
     *
     * @param reason Reason for cancellation (for logging)
     * @return The number of computations that were cancelled
     */
    public int cancelAll(String reason) {
        List<ComputationHandle> toCancel = computations.values().stream()
                .filter(handle -> handle.stopsOnEveryTrigger() && !handle.isEnded())
                .collect(Collectors.toList());

        for (ComputationHandle handle : toCancel) {
            handle.cancel(reason);
        }
        if (!toCancel.isEmpty()) {
            LOG.info("Cancelled " + toCancel.size() + " computations: " + reason);
        }
        return toCancel.size();
    }

    /**
     * Registers a structure as part of the current workspace.
     *
     * <p>
     * Call this method as each structure is loaded during workspace
     * restoration. This allows computations to validate that their target
     * structure still exists.</p>
     *
     * @param structure The structure to register
     */
    public void registerStructure(Structure structure) {
        if (structure == null) {
            return;
        }

        long currentGen = workspaceGeneration.get();
        Set<Structure> structures = structuresByGeneration.computeIfAbsent(
                currentGen, k -> ConcurrentHashMap.newKeySet());
        structures.add(structure);

        LOG.debug("Registered structure " + structure.getName() + " in generation " + currentGen);
    }

    /**
     * Ensures a structure is registered in the current workspace generation,
     * registering it if it is not already present.
     *
     * <p>
     * Use when a structure is known to exist in the application but may not
     * have been registered yet — e.g. a structure opened interactively rather
     * than restored from a workspace, which never passes through the
     * workspace-load registration paths. Idempotent (backed by a Set).</p>
     *
     * @param structure the structure to register; {@code null} is ignored
     * @return {@code true} if {@code structure} is non-null and is now
     * registered in the current generation
     */
    public boolean ensureStructureRegistered(Structure structure) {
        if (structure == null) {
            return false;
        }
        registerStructure(structure);
        return isStructureValid(structure);
    }

    /**
     * Completes the workspace transition.
     *
     * <p>
     * Call this method when workspace loading is fully complete. It clears the
     * "loading" flag and performs final cleanup.</p>
     */
    public void completeWorkspaceTransition() {
        long completedGen = loadingGeneration.getAndSet(-1);

        if (completedGen > 0) {
            LOG.info("Completed workspace transition to generation " + completedGen
                    + " with " + getStructureCount() + " structures");
            // Clean up any computations that were marked for cancellation but haven't
            // been unregistered yet
            cleanupEndedComputations();
            fireWorkspaceCompletionListeners();
        } else {
            LOG.debug("completeWorkspaceTransition called but no active transition (already completed)");
        }
    }

    // ==================== Computation Lifecycle ====================
    /**
     * Starts a new computation and returns a handle for managing it.
     *
     * <p>
     * This method:</p>
     * <ol>
     * <li>Creates a unique computation ID</li>
     * <li>Creates a cancellation token bound to the current generation</li>
     * <li>Builds and registers a ComputationHandle</li>
     * </ol>
     *
     * @param type The type of computation (e.g., "SNMV", "Correlation")
     * @param structure The structure being processed
     * @return A new ComputationHandle for managing the computation
     */
    public ComputationHandle startComputation(String type, Structure structure) {
        String id = generateComputationId(type, structure);

        CancellationToken token = createToken(id);

        ComputationHandle handle = ComputationHandle.builder()
                .id(id)
                .type(type)
                .structure(structure)
                .token(token)
                .build();

        register(handle);

        LOG.info("Started computation: " + handle);

        return handle;
    }

    /**
     * Creates a cancellation token for a computation.
     *
     * <p>
     * The token is bound to the current workspace generation and can be used to
     * check for cancellation at any point during computation.</p>
     *
     * @param computationId Identifier for the computation (for logging)
     * @return A new cancellation token
     */
    public CancellationToken createToken(String computationId) {
        return new CancellationToken(
                workspaceGeneration.get(),
                workspaceGeneration::get,
                computationId
        );
    }

    /**
     * Registers a computation handle in the registry.
     *
     * <p>
     * Normally called internally by {@link #startComputation}, but can be
     * called directly if you need to create the handle yourself.</p>
     *
     * @param handle The computation handle to register
     */
    public void register(ComputationHandle handle) {
        computations.put(handle.getId(), handle);

        // Update type index
        computationIdsByType
                .computeIfAbsent(handle.getType(), k -> ConcurrentHashMap.newKeySet())
                .add(handle.getId());

        // Update structure index
        Structure structure = handle.getStructure();
        if (structure != null) {
            computationIdsByStructure
                    .computeIfAbsent(structure, k -> ConcurrentHashMap.newKeySet())
                    .add(handle.getId());
        }

        LOG.debug("Registered computation: " + handle.getId());
    }

    /**
     * Unregisters a computation handle from the registry.
     *
     * <p>
     * Call this when a computation completes (successfully or otherwise). This
     * is typically done automatically via the Promise completion handler.</p>
     *
     * @param handle The computation handle to unregister
     */
    public void unregister(ComputationHandle handle) {
        if (handle == null) {
            return;
        }

        unregister(handle.getId());
    }

    /**
     * Unregisters a computation by ID.
     *
     * @param computationId The ID of the computation to unregister
     */
    public void unregister(String computationId) {
        ComputationHandle handle = computations.remove(computationId);

        if (handle != null) {
            // Remove from type index
            Set<String> typeSet = computationIdsByType.get(handle.getType());
            if (typeSet != null) {
                typeSet.remove(computationId);
            }

            // Remove from structure index
            Structure structure = handle.getStructure();
            if (structure != null) {
                Set<String> structSet = computationIdsByStructure.get(structure);
                if (structSet != null) {
                    structSet.remove(computationId);
                }
            }

            LOG.debug("Unregistered computation: " + computationId);
        }
    }

    // ==================== Query Methods ====================
    /**
     * Returns the current workspace generation.
     *
     * @return The current generation number
     */
    public long getCurrentGeneration() {
        return workspaceGeneration.get();
    }

    /**
     * Checks if a workspace is currently being loaded.
     *
     * @return {@code true} if a workspace load is in progress
     */
    public boolean isLoadingWorkspace() {
        return loadingGeneration.get() > 0;
    }

    /**
     * Checks if a structure is valid in the current workspace.
     *
     * @param structure The structure to check
     * @return {@code true} if the structure is registered in the current
     * generation
     */
    public boolean isStructureValid(Structure structure) {
        if (structure == null) {
            return false;
        }

        long currentGen = workspaceGeneration.get();
        Set<Structure> structures = structuresByGeneration.get(currentGen);

        return structures != null && structures.contains(structure);
    }

    /**
     * Returns the number of structures in the current workspace.
     *
     * @return The structure count
     */
    public int getStructureCount() {
        long currentGen = workspaceGeneration.get();
        Set<Structure> structures = structuresByGeneration.get(currentGen);
        return structures != null ? structures.size() : 0;
    }

    /**
     * Returns the number of active (non-ended) computations.
     *
     * @return The count of active computations
     */
    public int getActiveComputationCount() {
        return (int) computations.values().stream()
                .filter(h -> !h.isEnded())
                .count();
    }

    /**
     * Returns the total number of registered computations (including ended).
     *
     * @return The total computation count
     */
    public int getTotalComputationCount() {
        return computations.size();
    }

    /**
     * Returns all active computation handles.
     *
     * @return Unmodifiable collection of active handles
     */
    public Collection<ComputationHandle> getActiveComputations() {
        return computations.values().stream()
                .filter(h -> !h.isEnded())
                .collect(Collectors.collectingAndThen(
                        Collectors.toList(),
                        Collections::unmodifiableList
                ));
    }

    /**
     * Returns all computation handles for a specific type.
     *
     * @param type The computation type
     * @return Collection of handles of that type
     */
    public Collection<ComputationHandle> getComputationsByType(String type) {
        Set<String> ids = computationIdsByType.get(type);
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }

        return ids.stream()
                .map(computations::get)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    /**
     * Returns all computation handles for a specific structure.
     *
     * @param structure The structure
     * @return Collection of handles for that structure
     */
    public Collection<ComputationHandle> getComputationsForStructure(Structure structure) {
        Set<String> ids = computationIdsByStructure.get(structure);
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }

        return ids.stream()
                .map(computations::get)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    /**
     * Gets a computation handle by ID.
     *
     * @param computationId The computation ID
     * @return The handle, or {@code null} if not found
     */
    public ComputationHandle getComputation(String computationId) {
        return computations.get(computationId);
    }

    // ==================== Configuration ====================
    /**
     * Enables or disables eager cancellation.
     *
     * <p>
     * When disabled, {@link #cancelAllBefore(long)} becomes a no-op. Useful for
     * rollback/debugging purposes.</p>
     *
     * @param enabled {@code true} to enable eager cancellation
     */
    public void setEagerCancellationEnabled(boolean enabled) {
        this.eagerCancellationEnabled = enabled;
        LOG.info("Eager cancellation " + (enabled ? "enabled" : "disabled"));
    }

    /**
     * Checks if eager cancellation is enabled.
     *
     * @return {@code true} if enabled
     */
    public boolean isEagerCancellationEnabled() {
        return eagerCancellationEnabled;
    }

    // ==================== Private Helpers ====================
    /**
     * Generates a unique computation ID.
     */
    private String generateComputationId(String type, Structure structure) {
        String structureName = structure != null ? structure.getName() : "null";
        return type + "-" + System.nanoTime() + "-" + structureName;
    }

    /**
     * Cleans up old generation data to prevent memory leaks.
     */
    private void cleanupOldGenerations(long currentGeneration) {
        long threshold = currentGeneration - MAX_GENERATIONS_TO_KEEP;

        structuresByGeneration.entrySet().removeIf(entry -> {
            if (entry.getKey() < threshold) {
                LOG.debug("Cleaning up structure data for generation " + entry.getKey());
                return true;
            }
            return false;
        });
    }

    /**
     * Removes ended computations from the registry.
     */
    private void cleanupEndedComputations() {
        List<String> toRemove = computations.entrySet().stream()
                .filter(e -> e.getValue().isEnded())
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());

        for (String id : toRemove) {
            unregister(id);
        }

        if (!toRemove.isEmpty()) {
            LOG.debug("Cleaned up " + toRemove.size() + " ended computations");
        }
    }

    /**
     * Returns a diagnostic summary of the registry state.
     *
     * @return A multi-line string describing the current state
     */
    public String getDiagnosticSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("ComputationRegistry Status:\n");
        sb.append("  Workspace generation: ").append(workspaceGeneration.get()).append("\n");
        sb.append("  Loading: ").append(isLoadingWorkspace()).append("\n");
        sb.append("  Structures: ").append(getStructureCount()).append("\n");
        sb.append("  Active computations: ").append(getActiveComputationCount()).append("\n");
        sb.append("  Total computations: ").append(getTotalComputationCount()).append("\n");
        sb.append("  Eager cancellation: ").append(eagerCancellationEnabled).append("\n");

        if (!computations.isEmpty()) {
            sb.append("  Computations:\n");
            for (ComputationHandle handle : computations.values()) {
                sb.append("    - ").append(handle).append("\n");
            }
        }

        return sb.toString();
    }
}
