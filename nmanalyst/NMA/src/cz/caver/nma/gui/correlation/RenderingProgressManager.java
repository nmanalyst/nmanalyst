package cz.caver.nma.gui.correlation;

import com.caversoft.structure.Structure;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.Cancellable;

/**
 * Manages progress reporting for correlation matrix rendering operations.
 * Provides structure-specific progress tracking with NetBeans Progress API
 * integration.
 */
public class RenderingProgressManager {

    private static final Logger LOG = Logger.getLogger(RenderingProgressManager.class.getName());

    // Progress handle storage per structure
    private final Map<Structure, ProgressHandle> progressHandles = new ConcurrentHashMap<>();
    private final Map<Structure, AtomicInteger> progressValues = new ConcurrentHashMap<>();

    // Progress listeners for external components
    private final List<RenderingProgressListener> progressListeners = Collections.synchronizedList(new ArrayList<>());

    /**
     * Interface for receiving rendering progress updates
     */
    public interface RenderingProgressListener {

        void onRenderingProgressUpdate(Structure structure, int percentage, String message);
    }

    /**
     * Adds a progress listener to receive rendering updates
     */
    public void addProgressListener(RenderingProgressListener listener) {
        if (listener != null) {
            progressListeners.add(listener);
        }
    }

    /**
     * Removes a progress listener
     */
    public void removeProgressListener(RenderingProgressListener listener) {
        progressListeners.remove(listener);
    }

    /**
     * Creates and initializes a progress handle for rendering a specific
     * structure
     */
    public ProgressHandle createProgressHandle(Structure structure, Cancellable cancellable) {
        if (structure == null) {
            return null;
        }

        // FIX: Always clean up any old handle before creating a new one.
        // This prevents orphaned progress bars if a previous run crashed.
        cleanupProgressHandle(structure);

        String displayName = "Rendering correlation matrix for " + structure.getName();
        ProgressHandle handle = ProgressHandleFactory.createHandle(displayName, cancellable);

        progressHandles.put(structure, handle);
        progressValues.put(structure, new AtomicInteger(0)); // Reset progress tracking

        handle.start(100); // Always start with a max of 100
        LOG.info("Created new progress handle for " + structure.getName());
        return handle;
    }

    /**
     * Updates progress for the rendering of a specific structure
     */
    public void updateProgress(Structure structure, int percentage, String message) {
        if (structure == null) {
            return;
        }

        ProgressHandle handle = progressHandles.get(structure);
        AtomicInteger currentProgress = progressValues.get(structure);

        if (handle != null && currentProgress != null) {
            int clampedPercentage = Math.max(0, Math.min(100, percentage));

            // FIX: Only update if the new value is greater than or equal to the old one.
            // This atomically gets the current value and updates it if the new one is valid.
            int lastValue = currentProgress.get();
            if (clampedPercentage >= lastValue) {
                if (currentProgress.compareAndSet(lastValue, clampedPercentage)) {
                    SwingUtilities.invokeLater(() -> {
                        try {
                            handle.progress(message, clampedPercentage);
                        } catch (Exception e) {
                            LOG.log(Level.WARNING, "Error updating progress handle on EDT: {0}", e.getMessage());
                        }
                    });
                }
            } else {
                LOG.warning("Ignoring progress update for " + structure.getName() + " that would go backwards from " + lastValue + " to " + clampedPercentage);
            }

            // Notify progress listeners
            notifyProgressListeners(structure, clampedPercentage, message);

            // Log progress
            LOG.log(Level.INFO, "Rendering {0}: {1}% - {2}",
                    new Object[]{structure.getName(), clampedPercentage, message});
        }
    }

    public void cleanupProgressHandle(Structure structure) {
        if (structure == null) {
            return;
        }
        ProgressHandle handle = progressHandles.remove(structure);
        progressValues.remove(structure); // Clean up the progress value tracker
        if (handle != null) {
            try {
                // Ensure finish is called on the EDT if it might affect UI
                SwingUtilities.invokeLater(handle::finish);
            } catch (Exception e) {
                LOG.log(Level.WARNING, "Error finishing progress handle: {0}", e.getMessage());
            }
        }
    }

    /**
     * Notifies all registered progress listeners about a progress update
     */
    private void notifyProgressListeners(final Structure structure, final int percentage, final String message) {
        // Make a defensive copy to avoid concurrent modification
        final List<RenderingProgressListener> listeners = new ArrayList<>(progressListeners);

        // Notify on the EDT to ensure thread safety
        if (!listeners.isEmpty()) {
            Runnable notifyTask = () -> {
                for (RenderingProgressListener listener : listeners) {
                    try {
                        listener.onRenderingProgressUpdate(structure, percentage, message);
                    } catch (Exception e) {
                        LOG.log(Level.WARNING, "Error in progress listener: {0}", e.getMessage());
                    }
                }
            };

            if (!SwingUtilities.isEventDispatchThread()) {
                SwingUtilities.invokeLater(notifyTask);
            } else {
                notifyTask.run();
            }
        }
    }

    /**
     * Completes and cleans up the progress handle for a structure
     */
    public void completeProgress(Structure structure) {
        if (structure == null) {
            return;
        }

        // Complete the progress
        updateProgress(structure, 100, "Rendering completed");

        // Clean up the handle
        cleanupProgressHandle(structure);
    }

    /**
     * Cleans up all progress handles
     */
    public void cleanupAllHandles() {
        for (Structure structure : new ArrayList<>(progressHandles.keySet())) {
            cleanupProgressHandle(structure);
        }
    }
}
