package cz.caver.nma.gui.correlation;

import com.caversoft.structure.Structure;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMAController;
import cz.caver.nma.gui.correlation.StructureRenderingState.RenderingStatus;
import java.awt.GraphicsConfiguration;
import java.awt.Image;
import java.awt.Transparency;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import net.tascalate.concurrent.Promise;
import org.openide.util.Lookup;

/**
 * Enhanced CorrelationRenderingManager with improved structure switching and
 * rendering task management.
 */
public class CorrelationRenderingManager {

    private static final Logger LOG = Logger.getLogger(CorrelationRenderingManager.class.getName());

    private final Map<Structure, StructureRenderingState> renderingStates = new ConcurrentHashMap<>();
    private final Map<Structure, Long> structureSwitchTimestamps = new ConcurrentHashMap<>();
    private final Object renderingLock = new Object();

    // Debounce settings for structure switching
    private static final long DEBOUNCE_INTERVAL_MS = 500; // Debounce time for rapid switches
    private static final int MAX_BUFFER_CACHE_SIZE = 5;   // Maximum number of buffers to keep in memory

    private final NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);
    private final RenderingProgressManager progressManager = new RenderingProgressManager();

    /**
     * Gets the progress manager for rendering operations.
     */
    public RenderingProgressManager getProgressManager() {
        return progressManager;
    }

    /**
     * Gets the rendering state for a structure, creating it if it doesn't
     * exist.
     *
     * @param structure The structure
     * @return The rendering state
     */
    public StructureRenderingState getState(Structure structure) {
        if (structure == null) {
            return null;
        }
        return renderingStates.computeIfAbsent(structure, StructureRenderingState::new);
    }

    /**
     * Starts rendering a correlation matrix for a structure with improved
     * context isolation and state management to prevent corruption during
     * structure switching.
     *
     * @param structure The structure
     * @param dataset The correlation dataset
     * @param renderContext The isolated rendering context
     * @param renderTask The promise representing the rendering task
     * @return true if rendering was started, false if already in progress
     */
    public boolean startRendering(Structure structure,
            CorrelationDataset dataset,
            RenderingContext renderContext,
            Promise<?> renderTask) {
        if (structure == null || dataset == null || renderContext == null || renderTask == null) {
            LOG.warning("Cannot start rendering with null parameters");
            return false;
        }

        StructureRenderingState state = getState(structure);

        synchronized (renderingLock) {
            // Check if memory pressure is high before starting a new rendering task
            if (checkMemoryPressure()) {
                LOG.warning("Delaying rendering due to high memory pressure");
                return false;
            }

            // If already rendering, don't start a new rendering task
            if (state.isRendering()) {
                LOG.info("Rendering already in progress for structure: " + structure.getName());
                return false;
            }

            // Try to load from disk cache first - but only if we don't already have a valid buffer
            if (!state.hasCompletedBuffer() && state.loadBufferFromDisk()) {
                // If loaded successfully with valid buffer, we don't need to render
                SwingUtilities.invokeLater(() -> {
                    if (structure.equals(nmaController.getSelectedStructure())) {
                        try {
                            nmaController.getDataset(NMADataType.CORRELATION).repaintJFreeChart();
                        } catch (Exception e) {
                            LOG.log(Level.WARNING, "Error requesting repaint after loading buffer: " + e.getMessage(), e);
                        }
                    }
                });
                return false;
            }

            // Update state to rendering
            state.setStatus(RenderingStatus.RENDERING);
            state.setRenderingTask(renderTask);

            // Set buffer in state - this doesn't mark it as valid yet
            state.setBuffer(renderContext.getBuffer());

            // Initialize progress reporting with cancellation support
            progressManager.createProgressHandle(structure, () -> {
                return state.cancelRendering();
            });

            // Manage buffer cache to limit memory usage
            manageBufferCache();

            LOG.info("Started rendering correlation matrix for structure: " + structure.getName()
                    + " with dataset size: " + dataset.size());
            return true;
        }
    }

    /**
     * Completes the rendering process for a structure with enhanced validation.
     * Modified to support background rendering completion.
     *
     * @param structure The structure
     * @param renderContext The rendering context
     * @param success Whether the rendering completed successfully
     */
    public void completeRendering(Structure structure, RenderingContext renderContext, boolean success) {
        if (structure == null) {
            return;
        }

        StructureRenderingState state = renderingStates.get(structure);
        if (state == null) {
            return;
        }

        synchronized (renderingLock) {
            if (success) {
                // Get completion percentage for validation
                int completionPercentage = state.getCompletionPercentage();

                // Only complete if the rendering has sufficient progress
                if (state.getStatus() == RenderingStatus.RENDERING
                        && renderContext != null && renderContext.getBuffer() != null
                        && completionPercentage >= 99) {  // Must be at least 95% complete

                    // Now it's safe to mark as completed
                    state.setStatus(RenderingStatus.COMPLETED);

                    // Save buffer to disk for potential later reuse - only if valid
                    state.saveBufferToDisk();

                    // Log rendering performance information
                    long duration = System.currentTimeMillis() - renderContext.getCreationTimestamp();
                    boolean isActiveStructure = structure.equals(NMAController.getDefault().getSelectedStructure());

                    LOG.info(String.format("Completed %srendering for structure %s in %.2f seconds (completion: %d%%)",
                            isActiveStructure ? "" : "background ",
                            structure.getName(), duration / 1000.0, completionPercentage));

                    // If this is not the active structure, we don't need any UI updates
                    if (!isActiveStructure) {
                        LOG.info("Background rendering completed for " + structure.getName()
                                + " - buffer saved and ready for when structure becomes active");
                    }
                } else {
                    // Not enough progress was made - mark as cancelled instead
                    LOG.warning("Cannot complete rendering for " + structure.getName()
                            + " - insufficient progress (status: " + state.getStatus()
                            + ", completion: " + completionPercentage + "%)");
                    state.setStatus(RenderingStatus.CANCELLED);
                }
            } else {
                // Set appropriate failure state
                state.setStatus(RenderingStatus.ERROR);
                LOG.warning("Rendering failed for structure: " + structure.getName());
            }

            // Complete the progress reporting
            progressManager.completeProgress(structure);
        }
    }

    /**
     * Handles structure switching with debouncing for rapid switches. Prevents
     * excessive rerendering when quickly toggling between structures.
     *
     * @param previousStructure The previously active structure
     * @param newStructure The newly active structure
     * @return true if a rerender should be triggered, false otherwise
     */
    public boolean handleStructureSwitchWithDebounce(Structure previousStructure, Structure newStructure) {
        if (newStructure == null) {
            return false;
        }

        long now = System.currentTimeMillis();
        Long lastSwitch = structureSwitchTimestamps.get(newStructure);

        // Update timestamp for this structure
        structureSwitchTimestamps.put(newStructure, now);

        // Standard structure switch handling logic
        handleStructureSwitch(previousStructure, newStructure);

        // Decide if we should trigger a rerender (if not recently switched)
        boolean shouldRerender = lastSwitch == null
                || (now - lastSwitch > DEBOUNCE_INTERVAL_MS);

        if (!shouldRerender) {
            LOG.info("Debouncing rendering request for structure " + newStructure.getName()
                    + " - last switched " + (now - lastSwitch) + "ms ago");
        }

        return shouldRerender;
    }

    /**
     * Handles structure switching by ensuring the previous rendering state is
     * preserved and the new rendering state is properly initialized. Modified
     * to allow background rendering to continue.
     *
     * @param previousStructure The previously active structure
     * @param newStructure The newly active structure
     */
    public void handleStructureSwitch(Structure previousStructure, Structure newStructure) {
        if (newStructure == null) {
            return;
        }

        LOG.info("Handling structure switch from "
                + (previousStructure != null ? previousStructure.getName() : "null")
                + " to " + newStructure.getName());

        // CRITICAL FIX: Do NOT cancel rendering for the previous structure!
        // Instead, just let it continue in the background
        if (previousStructure != null && !previousStructure.equals(newStructure)) {
            StructureRenderingState prevState = renderingStates.get(previousStructure);
            if (prevState != null && prevState.isRendering()) {
                LOG.info("Structure switched - allowing background rendering to continue for: "
                        + previousStructure.getName() + " (progress: " + prevState.getCompletionPercentage() + "%)");

                // No cancellation here - just log that we're continuing in background
            }
        }

        // Ensure the new structure has a rendering state
        StructureRenderingState newState = getState(newStructure);

        // Try to load from disk if we don't have a valid buffer
        if (!newState.hasCompletedBuffer()) {
            boolean loaded = newState.loadBufferFromDisk();
            if (loaded) {
                LOG.info("Successfully loaded buffer from disk after structure switch to "
                        + newStructure.getName());
            }
        }
    }

    /**
     * Determines the optimal buffer size based on structure complexity and
     * available memory.
     *
     * @param structure The structure to render
     * @return The recommended buffer size
     */
    public int determineOptimalBufferSize(Structure structure) {
        // Base size
        int baseSize = 2048;

        // Adjust based on structure complexity and available memory
        int residueCount = structure.getResidues().size();
        Runtime runtime = Runtime.getRuntime();
        long maxMemory = runtime.maxMemory();
        long allocatedMemory = runtime.totalMemory();
        long freeMemory = runtime.freeMemory();
        long availableMemory = maxMemory - allocatedMemory + freeMemory;

        // Scale down for very large structures or low memory conditions
        if (residueCount > 5000 || availableMemory < 100_000_000) {
            return 1024;
        } else if (residueCount > 2000 || availableMemory < 200_000_000) {
            return 1536;
        }

        return baseSize;
    }

    /**
     * Prepares a new buffer for rendering a structure's correlation matrix.
     *
     * @param structure The structure
     * @param gc The graphics configuration to use for creating the buffer
     * @param size The size of the buffer
     * @return The prepared buffer
     */
    public Image prepareBuffer(Structure structure, GraphicsConfiguration gc, int size) {
        StructureRenderingState state = getState(structure);

        // Create a new buffer if one doesn't exist or if it's the wrong size
        Image currentBuffer = state.getBuffer();
        if (currentBuffer == null
                || currentBuffer.getWidth(null) != size
                || currentBuffer.getHeight(null) != size) {

            // Create buffer with transparency support
            Image buffer = gc.createCompatibleImage(size, size, Transparency.TRANSLUCENT);
            state.setBuffer(buffer);
            return buffer;
        }

        return currentBuffer;
    }

    /**
     * Manages buffer memory usage by implementing an LRU-style cache to limit
     * the number of stored buffers for rarely used structures.
     */
    private void manageBufferCache() {
        // If we have more than a certain number of buffers, remove the least recently used
        if (renderingStates.size() > MAX_BUFFER_CACHE_SIZE) {
            synchronized (renderingLock) {
                // Find least recently used structures that aren't currently rendering
                renderingStates.entrySet().stream()
                        .filter(entry -> !entry.getValue().isRendering())
                        .sorted((e1, e2) -> Long.compare(
                        e1.getValue().getLastUpdateTimestamp(),
                        e2.getValue().getLastUpdateTimestamp()
                ))
                        .limit(renderingStates.size() - MAX_BUFFER_CACHE_SIZE)
                        .forEach(entry -> {
                            // Save buffer to disk before removing from memory
                            entry.getValue().saveBufferToDisk();

                            LOG.info("Removing cached buffer for structure: "
                                    + entry.getKey().getName());
                            entry.getValue().setBuffer(null);
                            renderingStates.remove(entry.getKey());
                        });
            }
        }
    }

    /**
     * Checks if we're already rendering for a structure.
     */
    public boolean isRendering(Structure structure) {
        StructureRenderingState state = renderingStates.get(structure);
        return state != null && state.isRendering();
    }

    /**
     * Checks if memory pressure is high and performs cleanup if needed.
     *
     * @return true if cleanup was needed and performed
     */
    private boolean checkMemoryPressure() {
        Runtime runtime = Runtime.getRuntime();
        long maxMemory = runtime.maxMemory();
        long usedMemory = runtime.totalMemory() - runtime.freeMemory();

        // If memory usage is very high (>85%), perform emergency cleanup
        if ((double) usedMemory / maxMemory > 0.85) {
            LOG.warning("High memory pressure detected - performing emergency cleanup");

            // Clear all non-essential buffers
            synchronized (renderingLock) {
                Structure activeStructure = nmaController.getSelectedStructure();

                for (StructureRenderingState state : renderingStates.values()) {
                    // Save any completed buffers to disk before clearing
                    if (state.hasCompletedBuffer()) {
                        state.saveBufferToDisk();
                    }

                    // Clear the buffer if not for the currently active structure
                    if (activeStructure == null || !state.getStructure().equals(activeStructure)) {
                        state.setBuffer(null);
                    }
                }
            }

            // Request garbage collection
            System.gc();
            return true;
        }

        return false;
    }
}
