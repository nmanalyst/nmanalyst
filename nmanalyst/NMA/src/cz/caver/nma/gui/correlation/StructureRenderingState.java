package cz.caver.nma.gui.correlation;

import com.caversoft.structure.Structure;
import cz.caver.nma.util.ChainKeyHelper;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.imageio.ImageIO;
import net.tascalate.concurrent.Promise;

/**
 * Enhanced StructureRenderingState with atomic state transitions and
 * validation.
 */
public class StructureRenderingState {

    private static final Logger LOG = Logger.getLogger(StructureRenderingState.class.getName());

    // Constants for validation
    private static final int MINIMUM_VALID_COMPLETION = 95;
    private static final long DEBOUNCE_INTERVAL_MS = 500;

    /**
     * Possible states of the rendering process
     */
    public enum RenderingStatus {
        IDLE, // No rendering has started or needed
        RENDERING, // Rendering is in progress
        COMPLETED, // Rendering has completed successfully
        CANCELLED, // Rendering was cancelled
        ERROR       // Rendering encountered an error
    }

    // Atomic reference for state to ensure thread-safe transitions
    private final AtomicReference<RenderingStatus> status = new AtomicReference<>(RenderingStatus.IDLE);

    // State properties with proper visibility guarantees
    private final Structure structure;
    private volatile Image buffer;
    private volatile Promise<?> renderingTask;
    private volatile long lastUpdateTimestamp;
    private volatile long renderingStartTime;
    private volatile boolean bufferValid = false;
    private volatile int completionPercentage = 0;
    private volatile long lastCompletionTime = 0;
    private volatile boolean recentlyCompleted = false;

    // FIX: Add a lock to synchronize access to mutable state like the buffer and task.
    // This is more robust than relying solely on atomic variables for complex state changes.
    private final ReentrantLock stateLock = new ReentrantLock();

    private volatile List<String> computedChains;
    // the fingerprints of the present dataset (a load from disk looks for its file) and of the kept picture's dataset
    volatile String wantedFingerprint, bufferFingerprint;
    private static final java.util.Map<CorrelationDataset, String> FINGERPRINTS = Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /**
     * Creates a new rendering state for a specific structure.
     */
    public StructureRenderingState(Structure structure) {
        this.structure = structure;
        this.lastUpdateTimestamp = System.currentTimeMillis();
        this.computedChains = Collections.emptyList();
    }

    /**
     * Sets the chains this rendering is for. CRITICAL: Must be called before
     * saving buffer to ensure correct filename.
     */
    public void setComputedChains(List<String> chains) {
        this.computedChains = ChainKeyHelper.createSortedImmutableChainList(chains);
    }

    public List<String> getComputedChains() {
        return computedChains;
    }

    /**
     * Generates a chain-aware filename for buffer caching.
     */
    private String getBufferFileName(String fingerprint) {
        String baseName = structure.getName().replaceAll("[^a-zA-Z0-9.-]", "_");
        String chainSuffix = ChainKeyHelper.getSortedChainKeySuffix(computedChains);
        return baseName + chainSuffix + "_" + fingerprint + ".png";
    }

    /** A dataset's cells (pairs and values, in any order) as a fingerprint, computed once per dataset and size. */
    static String fingerprintOf(CorrelationDataset d) {
        String fp = d == null || d.isEmpty() ? null : FINGERPRINTS.get(d);
        if (d != null && !d.isEmpty() && (fp == null || !fp.startsWith(d.size() + "-"))) {
            long h = 0;
            for (CorrelationDataItem i : d.getDataItems()) {
                long v = ((long) i.getDataItemID().hashCode() << 32) ^ (Float.floatToIntBits(i.getCorrelation()) & 0xffffffffL);
                h += (v = (v ^ (v >>> 33)) * 0xff51afd7ed558ccdL) ^ (v >>> 33);
            }
            FINGERPRINTS.put(d, fp = d.size() + "-" + Long.toHexString(h));
        }
        return fp;
    }

    /**
     * Saves the buffer to disk if it's valid and complete. NOW CHAIN-AWARE:
     * Different chain selections get different cache files.
     */
    public boolean saveBufferToDisk() {
        if (buffer == null || !bufferValid || status.get() != RenderingStatus.COMPLETED
                || completionPercentage < MINIMUM_VALID_COMPLETION || bufferFingerprint == null) {
            LOG.info("Not saving buffer for " + structure.getName()
                    + " - buffer is null, invalid, or incomplete (status: " + status.get()
                    + ", completion: " + completionPercentage + "%)");
            return false;
        }

        try {
            File tempDir = new File(System.getProperty("java.io.tmpdir"), "correlation_buffers");
            if (!tempDir.exists()) {
                tempDir.mkdirs();
            }

            // CRITICAL CHANGE: Use chain-aware filename
            File bufferFile = new File(tempDir, getBufferFileName(bufferFingerprint));

            // Save buffer as PNG
            BufferedImage bufferedImage = new BufferedImage(
                    buffer.getWidth(null), buffer.getHeight(null), BufferedImage.TYPE_INT_ARGB);
            bufferedImage.getGraphics().drawImage(buffer, 0, 0, null);
            bufferedImage.getGraphics().dispose();

            ImageIO.write(bufferedImage, "png", bufferFile);
            LOG.info("Saved correlation buffer to disk: " + bufferFile.getAbsolutePath()
                    + " (chains: " + ChainKeyHelper.getSortedChainKey(computedChains)
                    + ", completion: " + completionPercentage + "%)");
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to save buffer to disk: " + e.getMessage(), e);
            return false;
        }
    }

    /**
     * Loads a buffer from disk with validation. NOW CHAIN-AWARE: Loads the
     * correct cache file for current chain selection.
     */
    public boolean loadBufferFromDisk() {
        String fingerprint = wantedFingerprint;
        try {
            File tempDir = new File(System.getProperty("java.io.tmpdir"), "correlation_buffers");

            // CRITICAL CHANGE: Use chain-aware filename
            File bufferFile = new File(tempDir, getBufferFileName(fingerprint));

            if (fingerprint != null && bufferFile.exists()) {
                BufferedImage loadedImage = ImageIO.read(bufferFile);

                if (loadedImage != null && loadedImage.getWidth() > 0 && loadedImage.getHeight() > 0) {
                    boolean hasContent = hasImageContent(loadedImage);

                    if (hasContent) {
                        synchronized (this) {
                            this.buffer = loadedImage;
                            this.bufferFingerprint = fingerprint;
                            this.bufferValid = true;
                            this.status.set(RenderingStatus.COMPLETED);
                            this.completionPercentage = 100;
                            this.lastUpdateTimestamp = System.currentTimeMillis();
                        }
                        LOG.info("Loaded validated correlation buffer from disk: "
                                + bufferFile.getAbsolutePath()
                                + " (chains: " + ChainKeyHelper.getSortedChainKey(computedChains)
                                + ") - Status is now: " + status.get());
                        return true;
                    } else {
                        LOG.warning("Loaded image failed content validation: " + bufferFile.getAbsolutePath());
                        bufferFile.delete();
                    }
                } else {
                    LOG.warning("Loaded image failed basic validation: " + bufferFile.getAbsolutePath());
                    bufferFile.delete();
                }
            } else {
                LOG.info("No cached buffer found for " + structure.getName()
                        + " with chains " + ChainKeyHelper.getSortedChainKey(computedChains));
            }
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to load buffer from disk: " + e.getMessage(), e);
        }
        return false;
    }

    /**
     * Atomically begins a rendering operation. REASON: This centralizes the
     * logic for starting a render, preventing race conditions. The check for
     * 'isRendering' and setting the status to 'RENDERING' now happens within a
     * single locked, atomic block.
     *
     * @param newRenderingTask The promise associated with the new rendering
     * task.
     * @return true if the rendering operation was successfully started, false
     * otherwise.
     */
    public boolean beginRendering(Promise<?> newRenderingTask) {
        stateLock.lock();
        try {
            if (status.get() == RenderingStatus.RENDERING) {
                LOG.warning("Attempted to begin rendering for " + structure.getName() + ", but it is already in progress.");
                return false;
            }
            this.status.set(RenderingStatus.RENDERING);
            this.renderingTask = newRenderingTask;
            this.renderingStartTime = System.currentTimeMillis();
            this.completionPercentage = 0;
            this.bufferValid = false; // Mark buffer as invalid until render completes.
            this.lastUpdateTimestamp = System.currentTimeMillis();
            LOG.info("State for " + structure.getName() + " transitioned to RENDERING.");
            return true;
        } finally {
            stateLock.unlock();
        }
    }

    /**
     * Completes a rendering operation.
     *
     * @param success true if the render completed successfully, false if it was
     * cancelled or errored.
     */
    public void endRendering(boolean success) {
        stateLock.lock();
        try {
            if (success && completionPercentage >= MINIMUM_VALID_COMPLETION) {
                this.status.set(RenderingStatus.COMPLETED);
                this.bufferValid = true;
                this.lastCompletionTime = System.currentTimeMillis();
                this.recentlyCompleted = true; // For debouncing immediate re-renders.
                LOG.info("State for " + structure.getName() + " transitioned to COMPLETED.");
            } else if (!success) {
                this.status.set(RenderingStatus.ERROR);
                LOG.warning("State for " + structure.getName() + " transitioned to ERROR.");
            } else {
                this.status.set(RenderingStatus.CANCELLED);
                LOG.warning("State for " + structure.getName() + " transitioned to CANCELLED (insufficient completion: " + completionPercentage + "%).");
            }
            this.renderingTask = null; // Clear the completed/failed task.
            this.lastUpdateTimestamp = System.currentTimeMillis();
        } finally {
            stateLock.unlock();
        }
    }

    /**
     * Cancels the current rendering task if it is running.
     *
     * @return true if a task was successfully cancelled, false otherwise.
     */
    /** What else a cancel of the drawing stops: its job's handle (B2d, B2a's B2f). */
    private volatile Runnable cancelHook;

    public void setCancelHook(Runnable hook) {
        this.cancelHook = hook;
    }

    /** A stopped rendering ends CANCELLED, with no failure line (T58 b, apply 123). */
    public void endStopped() {
        stateLock.lock();
        try {
            this.status.set(RenderingStatus.CANCELLED);
            this.renderingTask = null;
            this.lastUpdateTimestamp = System.currentTimeMillis();
            LOG.info("State for " + structure.getName() + " transitioned to CANCELLED (stopped).");
        } finally {
            stateLock.unlock();
        }
    }

    public boolean cancelRendering() {
        Runnable hook = cancelHook;
        if (hook != null) {
            hook.run();
        }
        stateLock.lock();
        try {
            Promise<?> task = this.renderingTask;
            if (task != null && !task.isDone()) {
                boolean cancelled = task.cancel(true);
                if (cancelled) {
                    this.status.set(RenderingStatus.CANCELLED);
                    this.renderingTask = null;
                    LOG.info("Cancelled rendering task and updated state for structure: " + structure.getName());
                }
                return cancelled;
            }
            return false;
        } finally {
            stateLock.unlock();
        }
    }

    /**
     * Determines if a rerender should be prevented based on timing.
     *
     * @return true if rerendering should be prevented, false otherwise
     */
    public boolean shouldPreventRerender() {
        if (recentlyCompleted) {
            long now = System.currentTimeMillis();
            if (now - lastCompletionTime < DEBOUNCE_INTERVAL_MS) {
                LOG.fine("Preventing rerender for " + structure.getName()
                        + " - completed " + (now - lastCompletionTime) + "ms ago");
                return true;
            } else {
                recentlyCompleted = false;
            }
        }
        return false;
    }

    /**
     * Atomically updates the rendering status if it currently matches the
     * expected status. This prevents race conditions during structure
     * switching.
     *
     * @param expectedStatus The expected current status
     * @param newStatus The new status to set
     * @return true if the status was updated, false if not
     */
    public boolean updateStatus(RenderingStatus expectedStatus, RenderingStatus newStatus) {
        boolean updated = status.compareAndSet(expectedStatus, newStatus);
        if (updated) {
            stateLock.lock();
            try {
                lastUpdateTimestamp = System.currentTimeMillis();
                updateBufferValidity(newStatus);

                LOG.info("Status for " + structure.getName() + " changed from "
                        + expectedStatus + " to " + newStatus + " (buffer valid: " + bufferValid + ")");
            } finally {
                stateLock.unlock();
            }
        }
        return updated;
    }

    /**
     * Updates buffer validity based on the new status.
     */
    private void updateBufferValidity(RenderingStatus newStatus) {
        switch (newStatus) {
            case RENDERING:
                renderingStartTime = System.currentTimeMillis();
                bufferValid = false;
                break;
            case COMPLETED:
                bufferValid = true;
                lastCompletionTime = System.currentTimeMillis();
                recentlyCompleted = true;
                break;
            case CANCELLED:
            case ERROR:
                bufferValid = false;
                break;
            default:
                // IDLE status doesn't affect buffer validity
                break;
        }
    }

    /**
     * Sets the rendering status regardless of current value with proper
     * validation.
     */
    public void setStatus(RenderingStatus newStatus) {
        RenderingStatus oldStatus = status.getAndSet(newStatus);

        stateLock.lock();
        try {
            lastUpdateTimestamp = System.currentTimeMillis();
            updateBufferValidity(newStatus);

            LOG.info("Status for " + structure.getName() + " changed from "
                    + oldStatus + " to " + newStatus + " (buffer valid: " + bufferValid + ")");
        } finally {
            stateLock.unlock();
        }
    }

    public Image getBuffer() {
        // This can be lock-free as it's just a read of a volatile variable.
        return buffer;
    }

    public boolean hasCompletedBuffer() {
        // Check multiple conditions for a truly valid buffer.
        return status.get() == RenderingStatus.COMPLETED && buffer != null && bufferValid;
    }

    public boolean isRendering() {
        // A more robust check for the rendering state.
        return status.get() == RenderingStatus.RENDERING && renderingTask != null && !renderingTask.isDone();
    }

    // Add a simple getter for the lock
    public ReentrantLock getLock() {
        return stateLock;
    }

    public void setCompletionPercentage(int percentage) {
        this.completionPercentage = Math.max(0, Math.min(100, percentage));
    }

    /**
     * Sets the current rendering task.
     */
    public void setRenderingTask(Promise<?> renderingTask) {
        stateLock.lock();
        try {
            this.renderingTask = renderingTask;
            lastUpdateTimestamp = System.currentTimeMillis();
        } finally {
            stateLock.unlock();
        }
    }

    /**
     * Gets the structure associated with this rendering state.
     */
    public Structure getStructure() {
        return structure;
    }

    /**
     * Gets the current rendering status.
     */
    public RenderingStatus getStatus() {
        return status.get();
    }

    /**
     * Sets the buffer with proper thread safety.
     */
    public void setBuffer(Image buffer) {
        stateLock.lock();
        try {
            this.buffer = buffer;
            lastUpdateTimestamp = System.currentTimeMillis();

            if (buffer == null) {
                LOG.info("Buffer cleared for structure: " + structure.getName());
            } else {
                LOG.info("Buffer set for structure: " + structure.getName()
                        + " (size: " + buffer.getWidth(null) + "x" + buffer.getHeight(null) + ")");
            }
        } finally {
            stateLock.unlock();
        }
    }

    /**
     * Gets the last update timestamp.
     */
    public long getLastUpdateTimestamp() {
        return lastUpdateTimestamp;
    }

    /**
     * Gets the completion percentage.
     */
    public int getCompletionPercentage() {
        return completionPercentage;
    }

    /**
     * Checks if an image has meaningful content.
     */
    private boolean hasImageContent(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();

        // We'll check for content in different quadrants of the image
        int sampledPixels = 0;
        int nonTransparentPixels = 0;
        int sampleRate = 10; // Check every 10th pixel

        // Check all quadrants to detect partial renders
        for (int quadrant = 0; quadrant < 4; quadrant++) {
            int startX = (quadrant % 2 == 0) ? 0 : width / 2;
            int startY = (quadrant < 2) ? 0 : height / 2;
            int endX = startX + width / 2;
            int endY = startY + height / 2;

            int quadrantNonTransparentPixels = 0;
            int quadrantSampledPixels = 0;

            for (int y = startY; y < endY; y += sampleRate) {
                for (int x = startX; x < endX; x += sampleRate) {
                    quadrantSampledPixels++;
                    int pixel = image.getRGB(x, y);
                    // Check if pixel has content (not white or transparent)
                    int alpha = (pixel >> 24) & 0xff;
                    int red = (pixel >> 16) & 0xff;
                    int green = (pixel >> 8) & 0xff;
                    int blue = pixel & 0xff;

                    if (alpha > 0 && (red < 250 || green < 250 || blue < 250)) {
                        quadrantNonTransparentPixels++;
                    }
                }
            }

            // If any quadrant is less than 5% filled, the render is likely incomplete
            double quadrantContentRatio = (double) quadrantNonTransparentPixels / quadrantSampledPixels;
            if (quadrantContentRatio < 0.05) {
                LOG.warning("Quadrant " + quadrant + " has insufficient content: "
                        + (quadrantContentRatio * 100) + "% - likely an incomplete render");
                return false;
            }

            sampledPixels += quadrantSampledPixels;
            nonTransparentPixels += quadrantNonTransparentPixels;
        }

        double contentRatio = (double) nonTransparentPixels / sampledPixels;
        LOG.info("Image content validation: " + contentRatio * 100 + "% non-empty pixels");

        // Require at least 10% non-empty pixels overall
        return contentRatio > 0.1;
    }
}
