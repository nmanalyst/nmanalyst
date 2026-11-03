package cz.caver.nma.computation;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import cz.caver.nma.NMAController.ComputationContextSnapshot;
import net.tascalate.concurrent.Promise;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Handle for tracking and managing an asynchronous computation.
 *
 * <p>
 * A ComputationHandle wraps a {@link Promise} with additional metadata and
 * lifecycle management capabilities:</p>
 * <ul>
 * <li>Unique identification</li>
 * <li>Cancellation token for cooperative cancellation</li>
 * <li>Cleanup callbacks that run on cancellation or completion</li>
 * <li>Structure association (weak reference to avoid memory leaks)</li>
 * </ul>
 *
 * <h3>Lifecycle:</h3>
 * <pre>
 * CREATED → RUNNING → COMPLETED
 *              ↓
 *          CANCELLED
 * </pre>
 *
 * <h3>Usage Example:</h3>
 * <pre>{@code
 * ComputationHandle handle = ComputationHandle.builder()
 *     .id("SNMV-" + System.nanoTime())
 *     .type("SNMV")
 *     .structure(structure)
 *     .token(registry.createToken())
 *     .build();
 *
 * handle.onCancel(() -> {
 *     // Cleanup: release resources
 *     executor.shutdownNow();
 *     progressHandle.finish();
 * });
 *
 * // Later, when promise is available:
 * handle.setPromise(computationPromise);
 * }</pre>
 *
 * @author Pierre (PhD Computational Biology)
 * @since 2.0
 */
public final class ComputationHandle {

    private static final Log LOG = new Log(ComputationHandle.class);

    /**
     * Computation lifecycle states.
     */
    public enum State {
        /**
         * Handle created but computation not yet started
         */
        CREATED,
        /**
         * Computation is actively running
         */
        RUNNING,
        /**
         * Computation completed successfully
         */
        COMPLETED,
        /**
         * Computation was cancelled
         */
        CANCELLED,
        /**
         * Computation failed with an error
         */
        FAILED
    }

    // ==================== Identity ====================
    /**
     * Unique identifier for this computation
     */
    private final String id;

    /**
     * Type of computation (e.g., "SNMV", "Correlation", "Fluctuation")
     */
    private final String type;

    /**
     * Timestamp when this handle was created
     */
    private final long createdAtMillis;

    // ==================== References ====================
    /**
     * The cancellation token for this computation
     */
    private final CancellationToken token;

    /**
     * Weak reference to the structure being processed
     */
    private final WeakReference<Structure> structureRef;

    /**
     * The structure name (kept even if structure is GC'd)
     */
    private final String structureName;

    /**
     * The promise representing the computation (set after start)
     */
    private final AtomicReference<Promise<?>> promiseRef = new AtomicReference<>(null);

    // ==================== State ====================
    /**
     * Current lifecycle state
     */
    private final AtomicReference<State> state = new AtomicReference<>(State.CREATED);

    /**
     * Flag to ensure cleanup runs only once
     */
    private final AtomicBoolean cleanupExecuted = new AtomicBoolean(false);

    /**
     * Cleanup callbacks to run on cancellation or completion
     */
    private final List<Runnable> cleanupCallbacks = Collections.synchronizedList(new ArrayList<>());

    /**
     * Timestamp when computation ended (completed, cancelled, or failed)
     */
    private volatile long endedAtMillis = 0;

    /**
     * Whether the computation stops on its token from every trigger: its promise's cancel, its structure's removal
     * (ComputationRegistry.cancelForStructure) and the application closing (cancelAll). Off by default.
     */
    private volatile boolean stopsOnEveryTrigger = false;

    // ==================== Construction ====================
    /**
     * Private constructor - use {@link Builder} to create instances.
     */
    private ComputationHandle(Builder builder) {
        this.id = Objects.requireNonNull(builder.id, "id is required");
        this.type = Objects.requireNonNull(builder.type, "type is required");
        this.token = Objects.requireNonNull(builder.token, "token is required");
        this.structureRef = new WeakReference<>(builder.structure);
        this.structureName = builder.structure != null ? builder.structure.getName() : "null";
        this.createdAtMillis = System.currentTimeMillis();

        LOG.debug("Created ComputationHandle: " + this);
    }

    /**
     * Creates a new builder for constructing a ComputationHandle.
     *
     * @return A new builder instance
     */
    public static Builder builder() {
        return new Builder();
    }

    // ==================== Token Delegation ====================
    /**
     * Checks if this computation has been cancelled.
     *
     * <p>
     * Delegates to the underlying {@link CancellationToken#isCancelled()}.</p>
     *
     * @return {@code true} if cancelled
     */
    public boolean isCancelled() {
        return token.isCancelled();
    }

    /**
     * Throws CancellationException if this computation has been cancelled.
     *
     * <p>
     * Use at computation checkpoints for immediate exit.</p>
     *
     * @throws CancellationException if cancelled
     */
    public void throwIfCancelled() throws CancellationException {
        token.throwIfCancelled();
    }

    /**
     * Returns the cancellation token for this computation.
     *
     * <p>
     * Pass this to nested computations or worker threads so they can check for
     * cancellation.</p>
     *
     * @return The cancellation token
     */
    public CancellationToken getToken() {
        return token;
    }

    // ==================== Lifecycle Management ====================
    /**
     * Sets the promise for this computation and transitions to RUNNING state.
     *
     * <p>
     * This should be called once the computation has been submitted and a
     * Promise is available. The handle will automatically track the promise's
     * completion.</p>
     *
     * @param promise The computation promise
     * @throws IllegalStateException if a promise was already set
     */
    public void setPromise(Promise<?> promise) {
        Objects.requireNonNull(promise, "promise cannot be null");

        if (!promiseRef.compareAndSet(null, promise)) {
            throw new IllegalStateException("Promise already set for computation: " + id);
        }

        state.compareAndSet(State.CREATED, State.RUNNING);

        // Set up automatic state tracking
        promise.whenComplete((result, error) -> {
            if (error != null) {
                if (error instanceof CancellationException
                        || (error.getCause() instanceof CancellationException)) {
                    // a cancelled promise does not stop its worker: the token tells the work to stop
                    if (stopsOnEveryTrigger) {
                        token.cancel("Its promise was cancelled");
                    }
                    markCancelled();
                } else {
                    markFailed();
                }
            } else {
                markCompleted();
            }
        });

        LOG.debug("Promise set for computation: " + id);
    }

    /**
     * Returns the promise associated with this computation.
     *
     * @return The promise, or {@code null} if not yet set
     */
    public Promise<?> getPromise() {
        return promiseRef.get();
    }

    /**
     * Cancels this computation.
     *
     * <p>
     * This method:</p>
     * <ol>
     * <li>Sets the cancellation token to cancelled state</li>
     * <li>Interrupts the promise if available (via cancel(true))</li>
     * <li>Executes cleanup callbacks</li>
     * <li>Transitions state to CANCELLED</li>
     * </ol>
     *
     * @param reason Reason for cancellation (for logging)
     */
    public void cancel(String reason) {
        LOG.info("Cancelling computation " + id + ": " + reason);

        // 1. Cancel the token (cooperative cancellation)
        token.cancel(reason);

        // 2. Cancel the promise if available (interrupts blocking operations)
        Promise<?> promise = promiseRef.get();
        if (promise != null && !promise.isDone()) {
            try {
                promise.cancel(true);
                LOG.debug("Promise.cancel(true) called for: " + id);
            } catch (Exception ex) {
                LOG.warn("Error cancelling promise for " + id + ": " + ex.getMessage());
            }
        }

        // 3. Update state and run cleanup
        markCancelled();
    }

    /**
     * Cancels this computation with a default reason.
     */
    public void cancel() {
        cancel("Cancelled by registry");
    }

    /**
     * Registers a cleanup callback to run when the computation ends.
     *
     * <p>
     * Cleanup callbacks run regardless of how the computation ends (completed,
     * cancelled, or failed). They are guaranteed to run exactly once.</p>
     *
     * <p>
     * If the computation has already ended, the callback runs immediately.</p>
     *
     * @param cleanup The cleanup action to run
     * @return This handle for method chaining
     */
    public ComputationHandle onCleanup(Runnable cleanup) {
        Objects.requireNonNull(cleanup, "cleanup cannot be null");

        // If already ended, run immediately
        if (isEnded()) {
            runCleanupSafely(cleanup);
        } else {
            cleanupCallbacks.add(cleanup);
        }

        return this;
    }

    /**
     * Alias for {@link #onCleanup(Runnable)} for semantic clarity.
     *
     * @param action The action to run on cancellation
     * @return This handle for method chaining
     */
    public ComputationHandle onComplete(Runnable action) {
        return onCleanup(action);
    }

    /**
     * Makes the computation stop on its token from every trigger: its promise's cancel then cancels its token, and
     * ComputationRegistry.cancelForStructure and cancelAll reach it.
     *
     * @return This handle for method chaining
     */
    public ComputationHandle stopOnEveryTrigger() {
        stopsOnEveryTrigger = true;
        return this;
    }

    /**
     * @return {@code true} when the computation stops on its token from every trigger
     */
    public boolean stopsOnEveryTrigger() {
        return stopsOnEveryTrigger;
    }

    // ==================== State Queries ====================
    /**
     * Returns the current lifecycle state.
     *
     * @return The current state
     */
    public State getState() {
        return state.get();
    }

    /**
     * Checks if the computation has ended (completed, cancelled, or failed).
     *
     * @return {@code true} if ended
     */
    public boolean isEnded() {
        State s = state.get();
        return s == State.COMPLETED || s == State.CANCELLED || s == State.FAILED;
    }

    /**
     * Checks if the computation is still running.
     *
     * @return {@code true} if running
     */
    public boolean isRunning() {
        return state.get() == State.RUNNING;
    }

    // ==================== Identity Queries ====================
    /**
     * Returns the unique identifier for this computation.
     *
     * @return The computation ID
     */
    public String getId() {
        return id;
    }

    /**
     * Returns the type of this computation.
     *
     * @return The computation type (e.g., "SNMV")
     */
    public String getType() {
        return type;
    }

    /**
     * Returns the structure associated with this computation.
     *
     * <p>
     * May return {@code null} if the structure has been garbage collected.</p>
     *
     * @return The structure, or {@code null}
     */
    public Structure getStructure() {
        return structureRef.get();
    }

    /**
     * Returns the name of the structure (preserved even after GC).
     *
     * @return The structure name
     */
    public String getStructureName() {
        return structureName;
    }

    /**
     * Returns the workspace generation at which this computation was started.
     *
     * @return The workspace generation
     */
    public long getWorkspaceGeneration() {
        return token.getWorkspaceGeneration();
    }

    /**
     * Returns how long this computation has been running.
     *
     * @return Duration in milliseconds
     */
    public long getElapsedMillis() {
        if (endedAtMillis > 0) {
            return endedAtMillis - createdAtMillis;
        }
        return System.currentTimeMillis() - createdAtMillis;
    }

    // ==================== Private Helpers ====================
    private void markCompleted() {
        if (state.compareAndSet(State.RUNNING, State.COMPLETED)
                || state.compareAndSet(State.CREATED, State.COMPLETED)) {
            endedAtMillis = System.currentTimeMillis();
            LOG.debug("Computation completed: " + id + " (elapsed: " + getElapsedMillis() + "ms)");
            executeCleanup();
        }
    }

    private void markCancelled() {
        State current = state.get();
        if (current != State.COMPLETED && current != State.FAILED) {
            if (state.compareAndSet(current, State.CANCELLED)) {
                endedAtMillis = System.currentTimeMillis();
                LOG.debug("Computation cancelled: " + id + " (elapsed: " + getElapsedMillis() + "ms)");
                executeCleanup();
            }
        }
    }

    private void markFailed() {
        if (state.compareAndSet(State.RUNNING, State.FAILED)
                || state.compareAndSet(State.CREATED, State.FAILED)) {
            endedAtMillis = System.currentTimeMillis();
            LOG.debug("Computation failed: " + id + " (elapsed: " + getElapsedMillis() + "ms)");
            executeCleanup();
        }
    }

    private void executeCleanup() {
        if (cleanupExecuted.compareAndSet(false, true)) {
            LOG.debug("Executing " + cleanupCallbacks.size() + " cleanup callbacks for: " + id);

            // Execute all callbacks, catching exceptions to ensure all run
            synchronized (cleanupCallbacks) {
                for (Runnable callback : cleanupCallbacks) {
                    runCleanupSafely(callback);
                }
                cleanupCallbacks.clear();
            }
        }
    }

    private void runCleanupSafely(Runnable cleanup) {
        try {
            cleanup.run();
        } catch (Exception ex) {
            LOG.warn("Error in cleanup callback for " + id + ": " + ex.getMessage(), ex);
        }
    }

    /**
     * Creates a ComputationContextSnapshot compatible with the existing
     * validation infrastructure.
     *
     * <p>
     * This bridges the new ComputationHandle system with the existing
     * late-validation safety net. Use this when calling methods that require a
     * ComputationContextSnapshot.</p>
     *
     * @param chainIds The chain IDs for this computation (can be null)
     * @return A ComputationContextSnapshot that mirrors this handle's context
     */
    public ComputationContextSnapshot toContextSnapshot(List<String> chainIds) {
        return new ComputationContextSnapshot(
                token.getWorkspaceGeneration(),
                getStructure(),
                chainIds,
                id,
                createdAtMillis
        );
    }

    /**
     * Creates a ComputationContextSnapshot with empty chain IDs.
     *
     * @return A ComputationContextSnapshot that mirrors this handle's context
     */
    public ComputationContextSnapshot toContextSnapshot() {
        return toContextSnapshot(Collections.emptyList());
    }

    @Override
    public String toString() {
        return "ComputationHandle{"
                + "id='" + id + '\''
                + ", type='" + type + '\''
                + ", structure='" + structureName + '\''
                + ", state=" + state.get()
                + ", gen=" + token.getWorkspaceGeneration()
                + ", elapsed=" + getElapsedMillis() + "ms"
                + '}';
    }

    // ==================== Builder ====================
    /**
     * Builder for creating ComputationHandle instances.
     */
    public static final class Builder {

        private String id;
        private String type;
        private Structure structure;
        private CancellationToken token;

        private Builder() {
        }

        /**
         * Sets the unique identifier for the computation.
         *
         * @param id The computation ID
         * @return This builder
         */
        public Builder id(String id) {
            this.id = id;
            return this;
        }

        /**
         * Sets the type of computation.
         *
         * @param type The computation type (e.g., "SNMV", "Correlation")
         * @return This builder
         */
        public Builder type(String type) {
            this.type = type;
            return this;
        }

        /**
         * Sets the structure being processed.
         *
         * @param structure The structure
         * @return This builder
         */
        public Builder structure(Structure structure) {
            this.structure = structure;
            return this;
        }

        /**
         * Sets the cancellation token.
         *
         * @param token The cancellation token
         * @return This builder
         */
        public Builder token(CancellationToken token) {
            this.token = token;
            return this;
        }

        /**
         * Builds the ComputationHandle.
         *
         * @return A new ComputationHandle instance
         * @throws NullPointerException if required fields are missing
         */
        public ComputationHandle build() {
            return new ComputationHandle(this);
        }
    }
}
