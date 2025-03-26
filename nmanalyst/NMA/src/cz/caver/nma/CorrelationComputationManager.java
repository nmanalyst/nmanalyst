package cz.caver.nma;

import com.caversoft.structure.Structure;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.Cancellable;

/**
 * Manages correlation computations on a per-structure basis to prevent
 * concurrent calculations for the same structure while allowing calculations
 * for different structures to run in parallel.
 */
/**
 * Manages correlation computations with proper progress tracking.
 */
public class CorrelationComputationManager {

    private static final Logger LOG = Logger.getLogger(CorrelationComputationManager.class.getName());
    private static final long DEBOUNCE_DELAY_MS = 300; // Prevent rapid clicking

    private final ConcurrentMap<Structure, Object> locks = new ConcurrentHashMap<>();
    private final ConcurrentMap<Structure, Future<?>> activeTasks = new ConcurrentHashMap<>();
    private final ConcurrentMap<Structure, Long> lastComputationTime = new ConcurrentHashMap<>();
    private final ConcurrentMap<Structure, ProgressHandle> progressHandles = new ConcurrentHashMap<>();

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
     * Creates and registers a progress handle for a structure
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

        progressHandles.put(structure, handle);
        return handle;
    }

    /**
     * Updates progress for a specific structure computation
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
                    handle.progress(message, percentage);
                }
            } catch (Exception e) {
                LOG.warning("Error updating progress handle: " + e.getMessage());
            }
        }

        // Notify listeners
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
     * Finishes progress tracking for a structure
     */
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
     * Attempts to acquire a computation lock for the specified structure.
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

        // Try to acquire the lock
        synchronized (lock) {
            // Double-check if computation is already active
            if (activeTasks.containsKey(structure) && !activeTasks.get(structure).isDone()) {
                LOG.info("Correlation computation already in progress for structure: " + structure.getName());
                return false;
            }

            // Mark computation as active and update timestamp
            lastComputationTime.put(structure, now);
            return true;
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

        Object lock = locks.computeIfAbsent(structure, k -> new Object());
        synchronized (lock) {
            // Cancel any existing task for this structure
            cancelExistingTask(structure);
            // Register the new task
            activeTasks.put(structure, task);
            LOG.info("Registered correlation computation task for structure: " + structure.getName());
        }
    }

    /**
     * Cancels any existing computation task for the specified structure.
     *
     * @param structure The structure to cancel computation for
     * @return true if a task was cancelled, false otherwise
     */
    public boolean cancelExistingTask(Structure structure) {
        if (structure == null) {
            return false;
        }

        Object lock = locks.computeIfAbsent(structure, k -> new Object());
        synchronized (lock) {
            Future<?> existingTask = activeTasks.get(structure);
            if (existingTask != null && !existingTask.isDone()) {
                LOG.info("Cancelling correlation computation for structure: " + structure.getName());
                boolean cancelled = existingTask.cancel(true);
                if (cancelled) {
                    activeTasks.remove(structure);
                    // Clean up progress handle
                    finishProgress(structure);
                }
                return cancelled;
            }
            return false;
        }
    }

    /**
     * Ends the computation for a structure, releasing its resources.
     *
     * @param structure The structure to end computation for
     */
    public void endComputation(Structure structure) {
        if (structure == null) {
            return;
        }

        Object lock = locks.get(structure);
        if (lock != null) {
            synchronized (lock) {
                activeTasks.remove(structure);
                // Clean up progress handle
                finishProgress(structure);
                LOG.info("Completed correlation computation for structure: " + structure.getName());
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
     * Cancels all currently running computations.
     */
    public void cancelAllComputations() {
        for (Map.Entry<Structure, Future<?>> entry : activeTasks.entrySet()) {
            Structure structure = entry.getKey();
            Future<?> task = entry.getValue();
            if (task != null && !task.isDone()) {
                LOG.info("Cancelling correlation computation for structure: " + structure.getName());
                task.cancel(true);
                // Clean up progress handle
                finishProgress(structure);
            }
        }
        activeTasks.clear();
    }

    /**
     * Creates an optimized thread pool for correlation computations.
     *
     * @return A thread pool executor optimized for correlation tasks
     */
    public static ExecutorService createOptimizedExecutor() {
        int processors = Runtime.getRuntime().availableProcessors();
        int maxThreads = Math.max(processors, 4);

        ThreadFactory threadFactory = new ThreadFactory() {
            private final AtomicInteger counter = new AtomicInteger(0);

            @Override
            public Thread newThread(Runnable r) {
                Thread thread = new Thread(r, "Correlation-Computation-" + counter.incrementAndGet());
                thread.setDaemon(true);
                return thread;
            }
        };

        return new ThreadPoolExecutor(
                processors,
                maxThreads,
                60, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(100),
                threadFactory,
                new ThreadPoolExecutor.CallerRunsPolicy()
        );
    }
}
