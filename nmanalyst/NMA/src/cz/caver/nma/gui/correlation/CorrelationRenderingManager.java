package cz.caver.nma.gui.correlation;

import com.caversoft.structure.Structure;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMAController;
import cz.caver.nma.gui.correlation.StructureRenderingState.RenderingStatus;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.lang.ref.SoftReference;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import net.tascalate.concurrent.Promise;
import org.openide.util.Lookup;

/**
 * Enhanced CorrelationRenderingManager with request management and debouncing.
 */
public class CorrelationRenderingManager {

    private static final Logger LOG = Logger.getLogger(CorrelationRenderingManager.class.getName());

    // FIX: Add a thread-safe list to hold listeners.
    private final List<RenderCompletionListener> listeners = new CopyOnWriteArrayList<>();

    // Constants for rendering management
    private static final long DEBOUNCE_INTERVAL_MS = 500;
    private static final int MAX_BUFFER_CACHE_SIZE = 5;
    private static final int MINIMUM_VALID_COMPLETION = 95;
    private static final int QUICK_RENDER_THRESHOLD = 50000;
    private static final int QUICK_RENDER_SAMPLE_FACTOR = 4;

    // Workspace loading flag
    private final AtomicBoolean workspaceLoading = new AtomicBoolean(false);

    // Thread-safe collections for state management
    private final ConcurrentMap<Structure, StructureRenderingState> renderingStates = new ConcurrentHashMap<>();
    private final ConcurrentMap<Structure, Long> structureSwitchTimestamps = new ConcurrentHashMap<>();
    private final ConcurrentMap<Structure, ReentrantLock> structureLocks = new ConcurrentHashMap<>();

    // Error tracking
    private final Map<Structure, List<RenderingError>> errorHistory = new ConcurrentHashMap<>();
    private final int MAX_ERRORS_PER_STRUCTURE = 3;

    // Request queue management
    private final PriorityBlockingQueue<RenderRequest> renderQueue
            = new PriorityBlockingQueue<>(10, Comparator.comparing(RenderRequest::getPriority).reversed());
    private final ScheduledExecutorService scheduledExecutor
            = Executors.newSingleThreadScheduledExecutor(new DaemonThreadFactory("RenderScheduler"));

    // Buffer pooling for memory efficiency
    private final ConcurrentLinkedQueue<SoftReference<BufferedImage>> bufferPool
            = new ConcurrentLinkedQueue<>();

    // Progress management
    private final RenderingProgressManager progressManager = new RenderingProgressManager();

    // Reference to NMAController
    private final NMAController nmaController;

    /**
     * Tracks rendering errors with context
     */
    private static class RenderingError {

        final long timestamp;
        final String message;
        final int completionPercentage;

        RenderingError(String message, int completionPercentage) {
            this.timestamp = System.currentTimeMillis();
            this.message = message;
            this.completionPercentage = completionPercentage;
        }
    }

    /**
     * Request record class to manage render operations
     */
    private static class RenderRequest {

        final Structure structure;
        final long timestamp;
        final int priority;

        RenderRequest(Structure structure, int priority) {
            this.structure = structure;
            this.timestamp = System.currentTimeMillis();
            this.priority = priority;
        }

        int getPriority() {
            return priority;
        }
    }

    /**
     * Constructor that initializes the request processor
     */
    public CorrelationRenderingManager() {
        this.nmaController = Lookup.getDefault().lookup(NMAController.class);

        // Start a periodic task to check for and process queued render requests
        scheduledExecutor.scheduleWithFixedDelay(
                this::processRenderQueue, 100, 100, TimeUnit.MILLISECONDS);
    }

    /**
     * Process any pending render requests
     */
    private void processRenderQueue() {
        if (renderQueue.isEmpty() || workspaceLoading.get()) {
            return;
        }

        try {
            RenderRequest request = renderQueue.poll();
            if (request == null) {
                return;
            }

            Structure structure = request.structure;

            // Skip if this is a stale request (older than debounce interval)
            if (System.currentTimeMillis() - request.timestamp > DEBOUNCE_INTERVAL_MS * 2) {
                LOG.info("Skipping stale render request for: " + structure.getName());
                return;
            }

            StructureRenderingState state = getState(structure);

            // Skip if already rendering or recently completed
            if (state.isRendering() || state.shouldPreventRerender()) {
                return;
            }

            // Otherwise, prepare for rendering (actual rendering happens elsewhere)
            LOG.info("Processing queued render request for: " + structure.getName());

            // Notify NMAController to start rendering if this is still the active structure
            Structure activeStructure = nmaController.getSelectedStructure();
            if (structure.equals(activeStructure)) {
                SwingUtilities.invokeLater(() -> {
                    try {
                        nmaController.getDataset(NMADataType.CORRELATION).repaintJFreeChart();
                    } catch (Exception e) {
                        LOG.log(Level.WARNING, "Error requesting render after queue processing", e);
                    }
                });
            }

        } catch (Exception e) {
            LOG.log(Level.WARNING, "Error processing render queue", e);
        }
    }

    /**
     * Queues a render request with appropriate debouncing
     */
    public void queueRenderRequest(Structure structure, int priority) {
        if (structure == null || workspaceLoading.get()) {
            return;
        }

        // Get the lock for this structure
        ReentrantLock lock = structureLocks.computeIfAbsent(structure, k -> new ReentrantLock());

        if (lock.tryLock()) {
            try {
                // Check if we already have a recent timestamp
                Long lastRequest = structureSwitchTimestamps.get(structure);
                long now = System.currentTimeMillis();

                if (lastRequest != null && now - lastRequest < DEBOUNCE_INTERVAL_MS) {
                    LOG.info("Debouncing render request for: " + structure.getName());
                    return;
                }

                // Update timestamp
                structureSwitchTimestamps.put(structure, now);

                // Queue the request
                renderQueue.offer(new RenderRequest(structure, priority));
                LOG.info("Queued render request for: " + structure.getName());

            } finally {
                lock.unlock();
            }
        } else {
            LOG.info("Skipping render request due to lock contention: " + structure.getName());
        }
    }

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
     * Handles structure switching with debouncing for rapid switches.
     *
     * @param previousStructure The previously active structure
     * @param newStructure The newly active structure
     * @return true if a rerender should be triggered, false otherwise
     */
    public boolean handleStructureSwitchWithDebounce(Structure previousStructure, Structure newStructure) {
        if (newStructure == null) {
            return false;
        }

        // Record structure switch timestamp
        long now = System.currentTimeMillis();
        Long lastSwitch = structureSwitchTimestamps.put(newStructure, now);

        // Standard handling (preserve background rendering)
        handleStructureSwitch(previousStructure, newStructure);

        // Determine if we should rerender based on debounce interval
        boolean shouldRerender = lastSwitch == null || (now - lastSwitch > DEBOUNCE_INTERVAL_MS);

        if (!shouldRerender) {
            LOG.info("Debouncing rendering for structure: " + newStructure.getName());
        }

        return shouldRerender;
    }

    /**
     * Enhanced structure switching with improved debouncing and handling of
     * rapid switches between multiple structures
     */
    public boolean handleMultiStructureSwitch(List<Structure> previousStructures, Structure newStructure) {
        if (newStructure == null) {
            return false;
        }

        // Record timestamp of this structure being selected
        long now = System.currentTimeMillis();

        // Get timestamps of previous selections of this structure
        Long lastSwitch = structureSwitchTimestamps.put(newStructure, now);

        // Handle standard switching of render state
        handleStructureSwitch(previousStructures.isEmpty() ? null : previousStructures.get(0), newStructure);

        // Check rapid oscillation between structures
        if (previousStructures.size() >= 3) {
            // Calculate how many unique structures were selected in the last few switches
            long uniqueStructures = previousStructures.stream().distinct().count();

            // If user is rapidly toggling between multiple structures, use stronger debouncing
            if (uniqueStructures >= 3) {
                LOG.info("Detected rapid structure switching - applying extended debounce");
                return lastSwitch == null || (now - lastSwitch > DEBOUNCE_INTERVAL_MS * 3);
            }
        }

        // Normal debouncing
        boolean shouldRerender = lastSwitch == null || (now - lastSwitch > DEBOUNCE_INTERVAL_MS);

        if (!shouldRerender) {
            LOG.info("Debouncing rendering for structure: " + newStructure.getName()
                    + " - last switch " + (now - lastSwitch) + "ms ago");
        }

        return shouldRerender;
    }

    /**
     * Records a rendering error and determines recovery action
     *
     * @return true if rendering should be retried, false otherwise
     */
    public boolean handleRenderingError(Structure structure, Exception error, int completionPercentage) {
        if (structure == null) {
            return false;
        }

        // Get current error list for this structure
        List<RenderingError> errors = errorHistory.computeIfAbsent(
                structure, k -> new ArrayList<>());

        // Add the new error
        String message = error != null ? error.getMessage() : "Unknown error";
        errors.add(new RenderingError(message, completionPercentage));

        // Trim old errors (keep only recent ones)
        long now = System.currentTimeMillis();
        errors.removeIf(e -> now - e.timestamp > 3600000); // Older than 1 hour

        // Log detailed error information
        LOG.warning("Rendering error for " + structure.getName()
                + ": " + message + " at " + completionPercentage + "% completion");

        // Determine if we should retry based on error pattern
        int recentErrorCount = errors.size();

        // If we have too many recent errors, stop retrying
        if (recentErrorCount >= MAX_ERRORS_PER_STRUCTURE) {
            LOG.severe("Too many rendering errors for " + structure.getName()
                    + " (" + recentErrorCount + "). Stopping retries.");
            return false;
        }

        // For nearly complete renders, retry once
        if (completionPercentage >= 80) {
            return recentErrorCount <= 1;
        }

        // For early failures, retry a few times with reduced quality
        return recentErrorCount <= 2;
    }

    /**
     * Attempts to create a partial visualization from incomplete rendering
     */
    public Image createRecoveryVisualization(Structure structure, StructureRenderingState state) {
        Image buffer = state.getBuffer();
        if (buffer == null) {
            return null;
        }

        try {
            // Create a new buffer for the recovery visualization
            BufferedImage recoveryBuffer = new BufferedImage(
                    buffer.getWidth(null), buffer.getHeight(null), BufferedImage.TYPE_INT_ARGB);

            Graphics2D g2d = recoveryBuffer.createGraphics();

            // Draw the partial buffer (what we have so far)
            g2d.drawImage(buffer, 0, 0, null);

            // Add a semi-transparent overlay with error information
            g2d.setColor(new Color(255, 255, 255, 180));
            g2d.fillRect(0, 0, recoveryBuffer.getWidth(), recoveryBuffer.getHeight());

            g2d.setColor(Color.RED);
            g2d.setFont(new Font("SansSerif", Font.BOLD, 16));

            String message = "Partial rendering (" + state.getCompletionPercentage() + "% complete)";
            int textWidth = g2d.getFontMetrics().stringWidth(message);

            g2d.drawString(message,
                    (recoveryBuffer.getWidth() - textWidth) / 2,
                    recoveryBuffer.getHeight() / 2);

            g2d.dispose();

            return recoveryBuffer;
        } catch (Exception e) {
            LOG.warning("Failed to create recovery visualization: " + e.getMessage());
            return null;
        }
    }

    /**
     * Handles structure switching without cancelling background rendering
     */
    private void handleStructureSwitch(Structure previousStructure, Structure newStructure) {
        if (newStructure == null) {
            return;
        }

        LOG.info("Handling structure switch from "
                + (previousStructure != null ? previousStructure.getName() : "null")
                + " to " + newStructure.getName());

        // Don't cancel previous structure's rendering - let it continue in background
        // Ensure new structure has rendering state
        StructureRenderingState newState = getState(newStructure);

        // Try to load from disk if no valid buffer
        if (!newState.hasCompletedBuffer()) {
            boolean loaded = newState.loadBufferFromDisk();
            if (loaded) {
                LOG.info("Loaded buffer from disk for: " + newStructure.getName());
            }
        }
    }

    /**
     * Determines the optimal buffer size based on structure complexity and
     * available memory.
     */
    public int determineOptimalBufferSize(Structure structure) {
        // Base size
        int baseSize = 2048;

        // Get structure complexity metrics
        int residueCount = structure.getResidues().size();
        int aminoAcidCount = structure.getAminoAcidResidues().size();

        // Get current memory state
        Runtime runtime = Runtime.getRuntime();
        long maxMemory = runtime.maxMemory();
        long allocatedMemory = runtime.totalMemory();
        long freeMemory = runtime.freeMemory();
        long availableMemory = maxMemory - allocatedMemory + freeMemory;

        // Log memory status for diagnostics
        LOG.fine("Memory status: max=" + (maxMemory / 1048576) + "MB, used="
                + ((allocatedMemory - freeMemory) / 1048576) + "MB, available="
                + (availableMemory / 1048576) + "MB");

        // Adapt buffer size based on structure size and available memory
        if (availableMemory < 100 * 1024 * 1024) { // Less than 100MB available
            LOG.warning("Low memory condition detected, using minimal buffer");
            return 512; // Minimum viable size
        } else if (residueCount > 5000 || availableMemory < 200 * 1024 * 1024) {
            return 1024; // Reduced size for large structures or constrained memory
        } else if (residueCount > 2000 || availableMemory < 500 * 1024 * 1024) {
            return 1536; // Medium size for moderate structures
        }

        // For smaller structures with ample memory, use the base size
        return baseSize;
    }

    /**
     * Creates a memory-efficient buffer with appropriate transparency.
     *
     * <p>A null {@code gc} is tolerated rather than dereferenced: this used to be
     * the crash site, reached whenever the NMA window could not supply a
     * configuration. See {@link CorrelationBufferPolicy}.</p>
     */
    private Image createCompatibleBuffer(GraphicsConfiguration gc, int size) {
        // Use BufferedImage.TYPE_INT_RGB for cases where transparency isn't needed
        // to reduce memory consumption
        BufferedImage buffer = CorrelationBufferPolicy.createBuffer(gc, size);

        // Initialize buffer with transparent background
        Graphics2D g2d = buffer.createGraphics();
        g2d.setComposite(AlphaComposite.Clear);
        g2d.fillRect(0, 0, size, size);
        g2d.dispose(); // Important: dispose graphics context to free resources

        return buffer;
    }

    /**
     * Prepares a buffer for rendering a structure's correlation matrix.
     */
    public Image prepareBuffer(Structure structure, GraphicsConfiguration gc, int size) {
        StructureRenderingState state = getState(structure);

        // Create a new buffer if one doesn't exist or if it's the wrong size
        Image currentBuffer = state.getBuffer();
        if (currentBuffer == null
                || currentBuffer.getWidth(null) != size
                || currentBuffer.getHeight(null) != size) {

            // Create buffer with transparency support
            Image buffer = createCompatibleBuffer(gc, size);
            state.setBuffer(buffer);
            return buffer;
        }

        return currentBuffer;
    }

    /**
     * Safely starts a new rendering operation with proper validation
     *
     * @return true if rendering was started, false otherwise
     */
    public boolean startRendering(Structure structure,
            CorrelationDataset dataset,
            RenderingContext renderContext,
            Promise<?> renderTask) {

        if (structure == null || dataset == null || renderContext == null || renderTask == null) {
            LOG.warning("Cannot start rendering with null parameters");
            return false;
        }

        if (workspaceLoading.get()) {
            LOG.info("Skipping render during workspace loading: " + structure.getName());
            return false;
        }

        StructureRenderingState state = getState(structure);
        ReentrantLock lock = structureLocks.computeIfAbsent(structure, k -> new ReentrantLock());

        // Try to acquire lock with timeout
        boolean lockAcquired = false;
        try {
            lockAcquired = lock.tryLock(500, TimeUnit.MILLISECONDS);
            if (!lockAcquired) {
                LOG.warning("Could not acquire lock for: " + structure.getName());
                return false;
            }

            // Check for debouncing
            if (state.shouldPreventRerender()) {
                return false;
            }

            // Check if already rendering
            if (state.isRendering()) {
                LOG.info("Rendering already in progress for: " + structure.getName());
                return false;
            }

            // Try to load from disk if available
            if (!state.hasCompletedBuffer() && state.loadBufferFromDisk()) {
                LOG.info("Loaded buffer from disk for: " + structure.getName());

                // Schedule UI update on EDT
                SwingUtilities.invokeLater(() -> {
                    if (structure.equals(NMAController.getDefault().getSelectedStructure())) {
                        try {
                            NMAController.getDefault().getDataset(NMADataType.CORRELATION)
                                    .repaintJFreeChart();
                        } catch (Exception e) {
                            LOG.log(Level.WARNING, "Error requesting repaint", e);
                        }
                    }
                });
                return false;
            }

            // Check memory availability
            if (checkMemoryPressure()) {
                LOG.warning("Delaying rendering due to high memory pressure for: " + structure.getName());
                return false;
            }

            // Update state to rendering
            state.setStatus(RenderingStatus.RENDERING);
            state.setRenderingTask(renderTask);
            state.setBuffer(renderContext.getBuffer());

            // Setup progress reporting
            progressManager.createProgressHandle(structure, () -> state.cancelRendering());

            // Manage cache size
            manageBufferCache();

            // Check if this is a large dataset that could benefit from progressive rendering
            if (dataset.size() > QUICK_RENDER_THRESHOLD) {
                LOG.info("Large dataset detected for " + structure.getName()
                        + " (" + dataset.size() + " items) - using progressive rendering");
            }

            LOG.info("Started rendering for structure: " + structure.getName()
                    + " with dataset size: " + dataset.size());
            return true;

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            LOG.warning("Interrupted while starting rendering: " + e.getMessage());
            return false;
        } finally {
            if (lockAcquired) {
                lock.unlock();
            }
        }
    }

    /**
     * FIX: Adds a listener to be notified of rendering completion events.
     *
     * @param listener The listener to add.
     */
    public void addListener(RenderCompletionListener listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    /**
     * FIX: Removes a previously registered listener.
     *
     * @param listener The listener to remove.
     */
    public void removeListener(RenderCompletionListener listener) {
        listeners.remove(listener);
    }

    /**
     * Completes the rendering process with proper validation
     */
    public void completeRendering(Structure structure, RenderingContext renderContext, boolean success) {
        if (structure == null) {
            return;
        }

        StructureRenderingState state = renderingStates.get(structure);
        if (state == null) {
            return;
        }

        if (success) {
            state.endRendering(true); // Sets state to COMPLETED

            // ============ CRITICAL FIX ============
            // Use buffer from context (immutable) instead of state (can be cleared)
            Image contextBuffer = renderContext.getBuffer();
            if (contextBuffer != null && state.getStatus() == RenderingStatus.COMPLETED) {
                // Restore the buffer to state before saving
                state.setBuffer(contextBuffer);
                state.bufferFingerprint = StructureRenderingState.fingerprintOf(renderContext.getDataset());
                // ======================================

                if (state.hasCompletedBuffer()) {
                    state.saveBufferToDisk();
                    long duration = System.currentTimeMillis() - renderContext.getCreationTimestamp();
                    LOG.info(String.format("Completed rendering for structure %s in %.2f seconds.",
                            structure.getName(), duration / 1000.0));

                    // Notify all registered listeners
                    LOG.log(Level.INFO, "Notifying {0} listeners of render completion for {1}", new Object[]{listeners.size(), structure.getName()});
                    for (RenderCompletionListener listener : listeners) {
                        listener.onRenderCompleted(structure);
                    }
                }
            }
        } else {
            state.endRendering(false);
            LOG.warning("Rendering failed for structure: " + structure.getName());
        }

        // Complete progress reporting
        progressManager.completeProgress(structure);
    }

    /**
     * Ends a rendering that was stopped (its bar's Cancel, its structure's removal, quitting, a workspace load): its
     * state CANCELLED, its progress ended, without the lines of a failure; the stop itself is logged where it ends
     * (T58 b, apply 123).
     */
    public void endStoppedRendering(Structure structure) {
        if (structure == null) {
            return;
        }
        StructureRenderingState state = renderingStates.get(structure);
        if (state == null) {
            return;
        }
        state.endStopped();
        progressManager.completeProgress(structure);
    }

    /**
     * Manages buffer cache size to limit memory usage
     */
    private void manageBufferCache() {
        if (renderingStates.size() <= MAX_BUFFER_CACHE_SIZE) {
            return;
        }

        // Find least recently used states that aren't rendering
        renderingStates.entrySet().stream()
                .filter(entry -> !entry.getValue().isRendering())
                .sorted(Comparator.comparingLong(e -> e.getValue().getLastUpdateTimestamp()))
                .limit(renderingStates.size() - MAX_BUFFER_CACHE_SIZE)
                .forEach(entry -> {
                    // Save to disk before removing
                    entry.getValue().saveBufferToDisk();
                    LOG.info("Removing cached buffer for: " + entry.getKey().getName());
                    entry.getValue().setBuffer(null);
                    renderingStates.remove(entry.getKey());
                });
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
            synchronized (renderingStates) {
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

    /**
     * Specially handles a workspace loading event to prevent spurious rendering
     */
    public void handleWorkspaceLoading() {
        // Clean states to prepare for potentially new structures
        renderingStates.clear();
        structureSwitchTimestamps.clear();

        // Block new renders during loading
        workspaceLoading.set(true);

        LOG.info("Workspace loading - rendering suppressed");
    }

    /**
     * Handles workspace loading completion
     */
    public void handleWorkspaceLoaded() {
        workspaceLoading.set(false);
        LOG.info("Workspace loaded - rendering enabled");
    }

    /**
     * Daemon thread factory for background tasks
     */
    private static class DaemonThreadFactory implements ThreadFactory {

        private final AtomicInteger count = new AtomicInteger(0);
        private final String prefix;

        DaemonThreadFactory(String prefix) {
            this.prefix = prefix;
        }

        @Override
        public Thread newThread(Runnable r) {
            Thread thread = new Thread(r, prefix + "-" + count.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        }
    }
}
