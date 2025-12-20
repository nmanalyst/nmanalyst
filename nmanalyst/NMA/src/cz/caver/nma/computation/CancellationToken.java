package cz.caver.nma.computation;

import com.caversoft.log.Log;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.LongSupplier;

/**
 * Immutable token that tracks cancellation state for a computation.
 * 
 * <p>A CancellationToken is created when a computation starts and captures
 * the current workspace generation. The token can be checked at any point
 * during computation to determine if the computation should be aborted.</p>
 * 
 * <p>Cancellation is detected in three ways:</p>
 * <ol>
 *   <li>Explicit cancellation via {@link #cancel()}</li>
 *   <li>Workspace generation advancement (new workspace loading)</li>
 *   <li>Thread interruption</li>
 * </ol>
 * 
 * <p>This class is thread-safe.</p>
 * 
 * <h3>Usage Example:</h3>
 * <pre>{@code
 * CancellationToken token = registry.createToken();
 * 
 * for (int i = 0; i < batches.size(); i++) {
 *     // Check at batch boundary
 *     token.throwIfCancelled();
 *     
 *     // Process batch...
 *     processBatch(batches.get(i));
 * }
 * }</pre>
 * 
 * @author Pierre (PhD Computational Biology)
 * @since 2.0
 */
public final class CancellationToken {
    
    private static final Log LOG = new Log(CancellationToken.class);
    
    /**
     * The workspace generation at which this token was created.
     * Immutable after construction.
     */
    private final long workspaceGeneration;
    
    /**
     * Supplier to get the current workspace generation.
     * Uses a supplier to avoid holding a reference to the registry.
     */
    private final LongSupplier currentGenerationSupplier;
    
    /**
     * Explicit cancellation flag.
     */
    private final AtomicBoolean cancelled = new AtomicBoolean(false);
    
    /**
     * Human-readable identifier for logging purposes.
     */
    private final String computationId;
    
    /**
     * Timestamp when this token was created.
     */
    private final long createdAtMillis;
    
    /**
     * Reason for cancellation (set when cancelled).
     */
    private volatile String cancellationReason;
    
    /**
     * Creates a new CancellationToken.
     * 
     * @param workspaceGeneration The workspace generation at creation time
     * @param currentGenerationSupplier Supplier to get current generation for staleness check
     * @param computationId Identifier for this computation (for logging)
     */
    CancellationToken(long workspaceGeneration, 
                      LongSupplier currentGenerationSupplier,
                      String computationId) {
        this.workspaceGeneration = workspaceGeneration;
        this.currentGenerationSupplier = currentGenerationSupplier;
        this.computationId = computationId;
        this.createdAtMillis = System.currentTimeMillis();
        
        LOG.debug("Created CancellationToken for " + computationId 
                + " at generation " + workspaceGeneration);
    }
    
    /**
     * Checks if this computation has been cancelled.
     * 
     * <p>Cancellation is detected if any of the following are true:</p>
     * <ul>
     *   <li>The {@link #cancel()} method was called</li>
     *   <li>The workspace generation has advanced beyond this token's generation</li>
     *   <li>The current thread has been interrupted</li>
     * </ul>
     * 
     * <p>This method is very fast (no synchronization) and safe to call frequently,
     * such as at the start of each batch iteration.</p>
     * 
     * @return {@code true} if the computation should be aborted
     */
    public boolean isCancelled() {
        // Fast path: explicit cancellation
        if (cancelled.get()) {
            return true;
        }
        
        // Check workspace generation (detects workspace reload)
        long currentGeneration = currentGenerationSupplier.getAsLong();
        if (currentGeneration > workspaceGeneration) {
            // Don't set cancelled flag here - let the explicit check remain separate
            // This allows distinguishing between explicit cancel and workspace transition
            return true;
        }
        
        // Check thread interruption
        if (Thread.currentThread().isInterrupted()) {
            return true;
        }
        
        return false;
    }
    
    /**
     * Throws a CancellationException if this computation has been cancelled.
     * 
     * <p>Use this method at computation checkpoints where you want to immediately
     * exit the computation if cancelled:</p>
     * 
     * <pre>{@code
     * for (NMA mode : modes) {
     *     token.throwIfCancelled();  // Exit loop immediately if cancelled
     *     processMode(mode);
     * }
     * }</pre>
     * 
     * @throws CancellationException if cancelled
     */
    public void throwIfCancelled() throws CancellationException {
        if (isCancelled()) {
            String reason = getCancellationReason();
            LOG.info("Computation " + computationId + " throwing CancellationException: " + reason);
            throw new CancellationException(reason);
        }
    }
    
    /**
     * Explicitly cancels this computation.
     * 
     * <p>This sets an internal flag that will cause {@link #isCancelled()} to
     * return {@code true}. The cancellation is permanent - once cancelled,
     * a token cannot be "un-cancelled".</p>
     * 
     * @param reason Human-readable reason for cancellation (for logging)
     */
    public void cancel(String reason) {
        if (cancelled.compareAndSet(false, true)) {
            this.cancellationReason = reason;
            LOG.info("Cancelled computation " + computationId + ": " + reason);
        }
    }
    
    /**
     * Explicitly cancels this computation with a default reason.
     */
    public void cancel() {
        cancel("Explicitly cancelled");
    }
    
    /**
     * Returns a human-readable reason for why this computation was cancelled.
     * 
     * @return The cancellation reason, or a generated reason if not explicitly set
     */
    public String getCancellationReason() {
        if (cancellationReason != null) {
            return cancellationReason;
        }
        
        if (cancelled.get()) {
            return "Explicitly cancelled";
        }
        
        long currentGeneration = currentGenerationSupplier.getAsLong();
        if (currentGeneration > workspaceGeneration) {
            return "Workspace generation mismatch: computation from gen " 
                    + workspaceGeneration + ", current is gen " + currentGeneration;
        }
        
        if (Thread.currentThread().isInterrupted()) {
            return "Thread interrupted";
        }
        
        return "Unknown cancellation reason";
    }
    
    /**
     * Returns the workspace generation at which this token was created.
     * 
     * @return The workspace generation number
     */
    public long getWorkspaceGeneration() {
        return workspaceGeneration;
    }
    
    /**
     * Returns the computation identifier.
     * 
     * @return The computation ID string
     */
    public String getComputationId() {
        return computationId;
    }
    
    /**
     * Returns how long this computation has been running.
     * 
     * @return Duration in milliseconds since token creation
     */
    public long getElapsedMillis() {
        return System.currentTimeMillis() - createdAtMillis;
    }
    
    /**
     * Checks if this token is stale due to workspace generation advancement.
     * 
     * <p>This is a more specific check than {@link #isCancelled()} - it only
     * checks the workspace generation, not explicit cancellation or thread
     * interruption.</p>
     * 
     * @return {@code true} if the workspace has been reloaded since this token was created
     */
    public boolean isStale() {
        return currentGenerationSupplier.getAsLong() > workspaceGeneration;
    }
    
    /**
     * Checks if this token was explicitly cancelled (not just stale).
     * 
     * @return {@code true} if {@link #cancel()} was called
     */
    public boolean isExplicitlyCancelled() {
        return cancelled.get();
    }
    
    @Override
    public String toString() {
        return "CancellationToken{" +
                "id='" + computationId + '\'' +
                ", gen=" + workspaceGeneration +
                ", cancelled=" + cancelled.get() +
                ", stale=" + isStale() +
                ", elapsed=" + getElapsedMillis() + "ms" +
                '}';
    }
}