package cz.caver.nma;

import com.caversoft.structure.Structure;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.Cancellable;

/**
 * Manages correlation computations on a per-structure basis to prevent
 * concurrent calculations for the same structure while allowing calculations
 * for different structures to run in parallel.
 */
public class CorrelationComputationManager {

    private static final Logger LOG = Logger.getLogger(CorrelationComputationManager.class.getName());
    private static final long DEBOUNCE_DELAY_MS = 300; // Prevent rapid clicking

    // Thread safety structures
    private final ConcurrentMap<Structure, Object> locks = new ConcurrentHashMap<>();
    private final ConcurrentMap<Structure, Future<?>> activeTasks = new ConcurrentHashMap<>();
    private final ConcurrentMap<Structure, Long> lastComputationTime = new ConcurrentHashMap<>();
    private final ConcurrentMap<Structure, ProgressHandle> progressHandles = new ConcurrentHashMap<>();
    private final Map<Structure, ReentrantLock> structureLocks = new ConcurrentHashMap<>();

    /**
     * Interface for receiving progress updates
     */
    public interface ProgressListener {

        void onProgressUpdate(Structure structure, int percentage, String message);
    }

    private final List<ProgressListener> progressListeners = new ArrayList<>();

    /**
     * Adds a progress listener to receive updates
     */
    public void addProgressListener(ProgressListener listener) {
        synchronized (progressListeners) {
            progressListeners.add(listener);
        }
    }

    /**
     * Removes a progress listener
     */
    public void removeProgressListener(ProgressListener listener) {
        synchronized (progressListeners) {
            progressListeners.remove(listener);
        }
    }

    /**
     * Creates and registers a progress handle for a structure with proper
     * initialization of work units
     */
    public ProgressHandle createProgressHandle(Structure structure) {
        if (structure == null) {
            return null;
        }

        String displayName = "Computing correlations for " + structure.getName();
        ProgressHandle handle = ProgressHandleFactory.createHandle(
                displayName,
                new Cancellable() {
            @Override
            public boolean cancel() {
                return cancelExistingTask(structure);
            }
        }
        );

        // Initialize with fixed 100 work units - this fixes the progress error
        handle.start(100);
        handle.progress(displayName, 0);

        progressHandles.put(structure, handle);
        return handle;
    }

    /**
     * Updates progress for a specific structure computation with clamped
     * percentage values to prevent errors
     */
    public void updateProgress(Structure structure, int percentage, String message) {
        if (structure == null) {
            return;
        }

        // Update progress handle if available
        ProgressHandle handle = progressHandles.get(structure);
        if (handle != null) {
            try {
                if (percentage < 0) {
                    handle.switchToIndeterminate();
                } else {
                    // Ensure percentage is within valid range (0-100)
                    int clampedPercentage = Math.max(0, Math.min(100, percentage));
                    handle.progress(message, clampedPercentage);
                }
            } catch (Exception e) {
                LOG.warning("Error updating progress handle: " + e.getMessage());
            }
        }

        // Notify listeners using a copy to avoid concurrent modification
        List<ProgressListener> listeners;
        synchronized (progressListeners) {
            listeners = new ArrayList<>(progressListeners);
        }

        for (ProgressListener listener : listeners) {
            try {
                listener.onProgressUpdate(structure, percentage, message);
            } catch (Exception e) {
                LOG.warning("Error notifying progress listener: " + e.getMessage());
            }
        }

        // Log progress
        LOG.info(String.format("Structure %s: %d%% complete - %s",
                structure.getName(), percentage, message));
    }

    /**
     * Finishes progress tracking for a structure with proper cleanup
     */
    /** True while the handle is the structure's bar: a replaced request's is not (S4). */
    public boolean isCurrentProgressHandle(Structure structure, ProgressHandle handle) {
        return structure != null && handle != null && progressHandles.get(structure) == handle;
    }

    public void finishProgress(Structure structure) {
        if (structure == null) {
            return;
        }

        // Finish progress handle
        ProgressHandle handle = progressHandles.remove(structure);
        if (handle != null) {
            try {
                handle.finish();
            } catch (Exception e) {
                LOG.warning("Error finishing progress handle: " + e.getMessage());
            }
        }

        // Final progress notification
        List<ProgressListener> listeners;
        synchronized (progressListeners) {
            listeners = new ArrayList<>(progressListeners);
        }

        for (ProgressListener listener : listeners) {
            try {
                listener.onProgressUpdate(structure, 100, "Complete");
            } catch (Exception e) {
                LOG.warning("Error notifying progress listener: " + e.getMessage());
            }
        }
    }

    /**
     * Resets debounce state for a structure. Used when automatic recomputation
     * is triggered by legitimate chain changes.
     */
    public void resetDebounceForStructure(Structure structure) {
        if (structure == null) {
            return;
        }

        synchronized (lastComputationTime) {
            lastComputationTime.remove(structure);
            LOG.log(Level.INFO, "Reset debounce state for: {0}", structure.getName());
        }
    }

    /**
     * Attempts to acquire a computation lock for the specified structure with
     * debounce protection.
     *
     * @param structure The structure to lock for computation
     * @return true if the lock was acquired, false if already computing or
     * debounced
     */
    public boolean tryStartComputation(Structure structure) {
        if (structure == null) {
            return false;
        }

        // Get or create lock object for this structure
        Object lock = locks.computeIfAbsent(structure, k -> new Object());

        // Check debounce time first (outside the lock for efficiency)
        long now = System.currentTimeMillis();
        Long lastTime = lastComputationTime.get(structure);
        if (lastTime != null && now - lastTime < DEBOUNCE_DELAY_MS) {
            LOG.info("Debouncing correlation computation for structure: " + structure.getName());
            return false;
        }

        // Try to acquire the lock with timeout to prevent deadlocks
        ReentrantLock structureLock = structureLocks.computeIfAbsent(structure, k -> new ReentrantLock());
        boolean lockAcquired = false;

        try {
            lockAcquired = structureLock.tryLock(500, TimeUnit.MILLISECONDS);
            if (!lockAcquired) {
                LOG.warning("Could not acquire lock for structure " + structure.getName());
                return false;
            }

            // Double-check if computation is already active
            if (activeTasks.containsKey(structure) && !activeTasks.get(structure).isDone()) {
                LOG.info("Correlation computation already in progress for structure: " + structure.getName());
                return false;
            }

            // Mark computation as active and update timestamp
            lastComputationTime.put(structure, now);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            LOG.warning("Interrupted while trying to start computation for: " + structure.getName());
            return false;
        } finally {
            if (lockAcquired) {
                structureLock.unlock();
            }
        }
    }

    /**
     * Registers an active task for the specified structure.
     *
     * @param structure The structure being computed
     * @param task The computation task
     */
    public void registerTask(Structure structure, Future<?> task) {
        if (structure == null || task == null) {
            return;
        }

        ReentrantLock structureLock = structureLocks.computeIfAbsent(structure, k -> new ReentrantLock());
        boolean lockAcquired = false;

        try {
            lockAcquired = structureLock.tryLock(500, TimeUnit.MILLISECONDS);
            if (lockAcquired) {
                // Cancel any existing task for this structure
                cancelExistingTask(structure);
                // Register the new task
                activeTasks.put(structure, task);
                LOG.info("Registered correlation computation task for structure: " + structure.getName());
            } else {
                LOG.warning("Could not register task for structure " + structure.getName() + " - lock unavailable");
                // Cancel the task if we couldn't register it
                task.cancel(true);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            LOG.warning("Interrupted while registering task for: " + structure.getName());
            task.cancel(true);
        } finally {
            if (lockAcquired) {
                structureLock.unlock();
            }
        }
    }

    /**
     * Cancels any existing computation task for the specified structure with
     * improved thread safety.
     *
     * @param structure The structure to cancel computation for
     * @return true if a task was cancelled, false otherwise
     */
    public boolean cancelExistingTask(Structure structure) {
        if (structure == null) {
            return false;
        }

        // Use try-lock to avoid deadlocks
        ReentrantLock structureLock = structureLocks.computeIfAbsent(structure, k -> new ReentrantLock());
        boolean lockAcquired = false;

        try {
            // Try acquiring lock with timeout to avoid permanent blocking
            lockAcquired = structureLock.tryLock(1, TimeUnit.SECONDS);

            if (!lockAcquired) {
                LOG.warning("Could not acquire lock for structure " + structure.getName()
                        + " - proceeding with cancellation without lock");
                // Continue with cancellation even without lock
            }

            Future<?> existingTask = activeTasks.get(structure);
            if (existingTask == null || existingTask.isDone()) {
                LOG.info("No active task to cancel for structure: " + structure.getName());
                return false;
            }

            LOG.info("Cancelling correlation computation for structure: " + structure.getName());
            boolean cancelled = existingTask.cancel(true);

            if (cancelled) {
                activeTasks.remove(structure);
                // Clean up progress handle
                finishProgress(structure);
            }

            return cancelled;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            LOG.warning("Interrupted while cancelling task for " + structure.getName());
            return false;
        } finally {
            if (lockAcquired) {
                structureLock.unlock();
            }
        }
    }

    /**
     * Ends the computation for a structure, releasing its resources.
     *
     * @param structure The structure to end computation for
     */
    /** As {@link #endComputation(Structure)}, for one task: nothing when the structure's task is another one (S4). */
    public void endComputation(Structure structure, Future<?> task) {
        if (structure == null) {
            return;
        }
        Future<?> current = activeTasks.get(structure);
        if (current != null && current != task) {
            LOG.info("Another correlation computation runs for " + structure.getName() + ": its task is kept");
            return;
        }
        endComputation(structure);
    }

    public void endComputation(Structure structure) {
        if (structure == null) {
            return;
        }

        ReentrantLock structureLock = structureLocks.computeIfAbsent(structure, k -> new ReentrantLock());
        boolean lockAcquired = false;

        try {
            lockAcquired = structureLock.tryLock(500, TimeUnit.MILLISECONDS);
            if (lockAcquired) {
                activeTasks.remove(structure);
                // Clean up progress handle
                finishProgress(structure);
                LOG.info("Completed correlation computation for structure: " + structure.getName());
            } else {
                // Try to clean up even without the lock
                LOG.warning("Could not acquire lock to end computation for " + structure.getName()
                        + " - trying cleanup without lock");
                activeTasks.remove(structure);
                finishProgress(structure);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            LOG.warning("Interrupted while ending computation for: " + structure.getName());
        } finally {
            if (lockAcquired) {
                structureLock.unlock();
            }
        }
    }

    /**
     * Checks if a computation is currently active for the specified structure.
     *
     * @param structure The structure to check
     * @return true if computation is active, false otherwise
     */
    public boolean isComputationActive(Structure structure) {
        if (structure == null) {
            return false;
        }

        Future<?> task = activeTasks.get(structure);
        return task != null && !task.isDone();
    }

    /**
     * Cancels all currently running computations with non-blocking approach.
     */
    public void cancelAllComputations() {
        // Create a snapshot of active tasks to avoid concurrent modification
        Map<Structure, Future<?>> tasksCopy = new HashMap<>();

        // Make a copy of the active tasks map
        synchronized (activeTasks) {
            tasksCopy.putAll(activeTasks);
        }

        // Cancel each task without holding locks on the collection
        for (Map.Entry<Structure, Future<?>> entry : tasksCopy.entrySet()) {
            Structure structure = entry.getKey();
            Future<?> task = entry.getValue();

            if (task != null && !task.isDone()) {
                LOG.info("Cancelling correlation computation for structure: " + structure.getName());
                task.cancel(true);

                // Clean up progress handle
                finishProgress(structure);
            }
        }

        // Clear active tasks
        activeTasks.clear();
    }

    /**
     * Creates an optimized thread pool for correlation computations.
     *
     * @return A thread pool executor optimized for correlation tasks
     */
    public static ExecutorService createOptimizedExecutor() {
        int processors = Runtime.getRuntime().availableProcessors();
        int coreThreads = Math.max(2, processors / 2); // Half of cores for core threads
        int maxThreads = Math.max(processors, 4);      // Use at least all cores for max threads

        ThreadFactory threadFactory = new ThreadFactory() {
            private final AtomicInteger counter = new AtomicInteger(0);

            @Override
            public Thread newThread(Runnable r) {
                Thread thread = new Thread(r, "Correlation-Computation-" + counter.incrementAndGet());
                thread.setDaemon(true);

                // Set priority slightly below normal to avoid interfering with UI
                thread.setPriority(Thread.NORM_PRIORITY - 1);

                return thread;
            }
        };

        // Use a bounded queue with rejection policy
        return new ThreadPoolExecutor(
                coreThreads,
                maxThreads,
                60, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(100),
                threadFactory,
                new ThreadPoolExecutor.CallerRunsPolicy() // Fall back to caller's thread if queue is full
        );
    }

    /**
     * Cleans up all resources and shuts down.
     */
    public void shutdown() {
        LOG.info("Shutting down correlation computation manager");
        cancelAllComputations();

        // Clear all locks and resources
        locks.clear();
        lastComputationTime.clear();
        structureLocks.clear();
    }
}
