package cz.caver.nma.gui.correlation;

import com.caversoft.structure.Structure;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.Cancellable;
import org.openide.windows.WindowManager;

/**
 * Manages progress reporting for correlation matrix rendering operations.
 * Provides structure-specific progress tracking with NetBeans Progress API integration.
 */
public class RenderingProgressManager {
    
    private static final Logger LOG = Logger.getLogger(RenderingProgressManager.class.getName());
    
    // Progress handle storage per structure
    private final Map<Structure, ProgressHandle> progressHandles = new ConcurrentHashMap<>();
    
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
     * Creates and initializes a progress handle for rendering a specific structure
     */
    public ProgressHandle createProgressHandle(Structure structure, Cancellable cancellable) {
        if (structure == null) {
            return null;
        }
        
        // Clean up any existing handle first
        cleanupProgressHandle(structure);
        
        String displayName = "Rendering correlation matrix for " + structure.getName();
        ProgressHandle handle = ProgressHandleFactory.createHandle(
                displayName,
                cancellable
        );
        
        // Initialize with fixed 100 work units
        handle.start(100);
        handle.progress(displayName, 0);
        
        // Store the handle
        progressHandles.put(structure, handle);
        return handle;
    }
    
    /**
     * Updates progress for the rendering of a specific structure
     */
    public void updateProgress(Structure structure, int percentage, String message) {
        if (structure == null) {
            return;
        }
        
        // Ensure percentage is within valid range
        int clampedPercentage = Math.max(0, Math.min(100, percentage));
        
        // Update progress handle if available
        final ProgressHandle handle = progressHandles.get(structure);
        if (handle != null) {
            try {
                // Ensure UI updates happen on the EDT
                if (!SwingUtilities.isEventDispatchThread()) {
                    SwingUtilities.invokeLater(() -> {
                        try {
                            handle.progress(message, clampedPercentage);
                        } catch (Exception e) {
                            LOG.log(Level.WARNING, "Error updating progress on EDT: {0}", e.getMessage());
                        }
                    });
                } else {
                    handle.progress(message, clampedPercentage);
                }
            } catch (Exception e) {
                LOG.log(Level.WARNING, "Error updating progress handle: {0}", e.getMessage());
            }
        }
        
        // Notify progress listeners
        notifyProgressListeners(structure, clampedPercentage, message);
        
        // Log progress
        LOG.log(Level.INFO, "Rendering {0}: {1}% - {2}", 
                new Object[]{structure.getName(), clampedPercentage, message});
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
     * Cleans up the progress handle for a structure
     */
    public void cleanupProgressHandle(Structure structure) {
        ProgressHandle handle = progressHandles.remove(structure);
        if (handle != null) {
            try {
                handle.finish();
            } catch (Exception e) {
                LOG.log(Level.WARNING, "Error finishing progress handle: {0}", e.getMessage());
            }
        }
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