package cz.caver.nma.gui.correlation;

import com.caversoft.structure.Structure;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.imageio.ImageIO;
import net.tascalate.concurrent.Promise;

/**
 * Enhanced version of StructureRenderingState with improved state transitions
 * and buffer validation to prevent corruption during structure switching.
 */
public class StructureRenderingState {

    private static final Logger LOG = Logger.getLogger(StructureRenderingState.class.getName());

    private volatile boolean recentlyCompleted = false;
    private volatile long lastCompletionTime = 0;
    private volatile int completionPercentage = 0;
    private static final int MINIMUM_VALID_COMPLETION = 99; // Minimum percentage for a valid buffer

    /**
     * Possible states of the rendering process with clearer semantics
     */
    public enum RenderingStatus {
        IDLE, // No rendering has started or needed
        RENDERING, // Rendering is in progress
        COMPLETED, // Rendering has completed successfully
        CANCELLED, // Rendering was cancelled
        ERROR           // Rendering encountered an error
    }

    private final Structure structure;
    private final AtomicReference<RenderingStatus> status = new AtomicReference<>(RenderingStatus.IDLE);
    private volatile Image buffer;
    private volatile Promise<?> renderingTask;
    private volatile long lastUpdateTimestamp;
    private volatile long renderingStartTime;
    private volatile boolean bufferValid = false;

    /**
     * Creates a new rendering state for a specific structure.
     *
     * @param structure The structure this state belongs to
     */
    public StructureRenderingState(Structure structure) {
        this.structure = structure;
        this.lastUpdateTimestamp = System.currentTimeMillis();
    }

    public boolean shouldPreventRerender() {
        // If we completed rendering very recently (within 500ms), prevent re-rendering
        if (recentlyCompleted) {
            long now = System.currentTimeMillis();
            if (now - lastCompletionTime < 500) {
                LOG.fine("Preventing rerender for " + structure.getName()
                        + " - completed " + (now - lastCompletionTime) + "ms ago");
                return true;
            } else {
                // Reset the flag after 500ms
                recentlyCompleted = false;
            }
        }
        return false;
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
     * Atomically updates the rendering status if it currently matches the
     * expected status. This prevents race conditions during structure
     * switching.
     *
     * @param expectedStatus The expected current status
     * @param newStatus The new status to set
     * @return true if the status was updated, false if the current status
     * wasn't as expected
     */
    public boolean updateStatus(RenderingStatus expectedStatus, RenderingStatus newStatus) {
        boolean updated = status.compareAndSet(expectedStatus, newStatus);
        if (updated) {
            lastUpdateTimestamp = System.currentTimeMillis();
            if (newStatus == RenderingStatus.RENDERING) {
                renderingStartTime = System.currentTimeMillis();
                bufferValid = false;
            } else if (newStatus == RenderingStatus.COMPLETED) {
                bufferValid = true;
            } else if (newStatus == RenderingStatus.CANCELLED || newStatus == RenderingStatus.ERROR) {
                bufferValid = false;
            }
            LOG.info("Status for " + structure.getName() + " changed from "
                    + expectedStatus + " to " + newStatus + " (buffer valid: " + bufferValid + ")");
        }
        return updated;
    }

    /**
     * Sets the rendering status regardless of current value. Use with caution
     * as it may override ongoing operations.
     */
    public void setStatus(RenderingStatus newStatus) {
        RenderingStatus oldStatus = status.getAndSet(newStatus);
        lastUpdateTimestamp = System.currentTimeMillis();

        if (newStatus == RenderingStatus.RENDERING) {
            renderingStartTime = System.currentTimeMillis();
            bufferValid = false;
        } else if (newStatus == RenderingStatus.COMPLETED) {
            bufferValid = true;
        } else if (newStatus == RenderingStatus.CANCELLED || newStatus == RenderingStatus.ERROR) {
            bufferValid = false;
        }

        LOG.info("Status for " + structure.getName() + " changed from "
                + oldStatus + " to " + newStatus + " (buffer valid: " + bufferValid + ")");
    }

    /**
     * Gets the precomputed image buffer.
     */
    public Image getBuffer() {
        return buffer;
    }

    /**
     * Sets the precomputed image buffer. This does not affect the buffer
     * validity flag - that is controlled by state transitions.
     */
    public void setBuffer(Image buffer) {
        this.buffer = buffer;
        lastUpdateTimestamp = System.currentTimeMillis();

        // Log buffer state
        if (buffer == null) {
            LOG.info("Buffer cleared for structure: " + structure.getName());
        } else {
            LOG.info("Buffer set for structure: " + structure.getName()
                    + " (size: " + buffer.getWidth(null) + "x" + buffer.getHeight(null) + ")");
        }
    }

    /**
     * Gets the current rendering task.
     */
    public Promise<?> getRenderingTask() {
        return renderingTask;
    }

    /**
     * Sets the current rendering task.
     */
    public void setRenderingTask(Promise<?> renderingTask) {
        this.renderingTask = renderingTask;
        lastUpdateTimestamp = System.currentTimeMillis();
    }

    /**
     * Gets the timestamp of the last update to this state.
     */
    public long getLastUpdateTimestamp() {
        return lastUpdateTimestamp;
    }

    /**
     * Checks if this rendering state has an active rendering task.
     */
    public boolean isRendering() {
        return status.get() == RenderingStatus.RENDERING
                && renderingTask != null
                && !renderingTask.isDone();
    }

    /**
     * Checks if this rendering state has a completed buffer that is valid for
     * use. A buffer is valid if rendering completed successfully and wasn't
     * cancelled.
     */
    public boolean hasCompletedBuffer() {
        return status.get() == RenderingStatus.COMPLETED && buffer != null && bufferValid;
    }

    /**
     * Cancels the current rendering task if one exists. Critical fix: Ensures
     * the status is set to CANCELLED, not IDLE.
     *
     * @return true if a task was cancelled, false otherwise
     */
    public boolean cancelRendering() {
        Promise<?> task = renderingTask;
        if (task != null && !task.isDone()) {
            boolean cancelled = task.cancel(true);
            if (cancelled) {
                // CRITICAL FIX: Set status to CANCELLED instead of IDLE or COMPLETED
                setStatus(RenderingStatus.CANCELLED);
                bufferValid = false; // Ensure buffer is marked as invalid
                LOG.info("Cancelled rendering task for structure: " + structure.getName()
                        + " (completion: " + completionPercentage + "%)");
            }
            return cancelled;
        }
        return false;
    }

    /**
     * Saves the buffer to disk only if it's valid and COMPLETELY rendered. This
     * prevents saving partial or corrupted buffers.
     */
    public boolean saveBufferToDisk() {
        // CRITICAL FIX: Only save if buffer is valid, status is COMPLETED, and rendering is substantially complete
        if (buffer == null || !bufferValid || status.get() != RenderingStatus.COMPLETED || completionPercentage < MINIMUM_VALID_COMPLETION) {
            LOG.info("Not saving buffer for " + structure.getName()
                    + " - buffer is null, invalid, or incomplete (status: " + status.get()
                    + ", completion: " + completionPercentage + "%)");
            return false;
        }

        try {
            // Create temporary file path
            File tempDir = new File(System.getProperty("java.io.tmpdir"), "correlation_buffers");
            if (!tempDir.exists()) {
                tempDir.mkdirs();
            }

            File bufferFile = new File(tempDir, structure.getName().replaceAll("[^a-zA-Z0-9.-]", "_") + ".png");

            // Save buffer as PNG
            BufferedImage bufferedImage = new BufferedImage(
                    buffer.getWidth(null), buffer.getHeight(null), BufferedImage.TYPE_INT_ARGB);
            bufferedImage.getGraphics().drawImage(buffer, 0, 0, null);
            bufferedImage.getGraphics().dispose();

            ImageIO.write(bufferedImage, "png", bufferFile);
            LOG.info("Saved correlation buffer to disk: " + bufferFile.getAbsolutePath()
                    + " (completion: " + completionPercentage + "%)");
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to save buffer to disk: " + e.getMessage(), e);
            return false;
        }
    }

    /**
     * Loads and validates a buffer from disk. Enhanced to check for
     * partial/corrupted buffers and delete them if found.
     *
     * @return true if a valid buffer was loaded, false otherwise
     */
    public boolean loadBufferFromDisk() {
        try {
            File tempDir = new File(System.getProperty("java.io.tmpdir"), "correlation_buffers");
            File bufferFile = new File(tempDir, structure.getName().replaceAll("[^a-zA-Z0-9.-]", "_") + ".png");

            if (bufferFile.exists()) {
                BufferedImage loadedImage = ImageIO.read(bufferFile);

                // Basic validation - ensure the image is not empty
                if (loadedImage != null && loadedImage.getWidth() > 0 && loadedImage.getHeight() > 0) {
                    // Additional validation - check that image has meaningful content
                    boolean hasContent = hasImageContent(loadedImage);

                    if (hasContent) {
                        // Image looks valid, update state
                        synchronized (this) {
                            this.buffer = loadedImage;
                            this.bufferValid = true;
                            this.status.set(RenderingStatus.COMPLETED);
                            this.completionPercentage = 100; // Assume 100% for loaded buffers that pass validation
                            this.lastUpdateTimestamp = System.currentTimeMillis();
                        }
                        LOG.info("Loaded validated correlation buffer from disk: "
                                + bufferFile.getAbsolutePath() + " - Status is now: " + status.get());
                        return true;
                    } else {
                        LOG.warning("Loaded image from disk failed content validation: " + bufferFile.getAbsolutePath());

                        // CRITICAL FIX: Delete invalid file to prevent future loads
                        boolean deleted = bufferFile.delete();
                        if (deleted) {
                            LOG.info("Deleted invalid buffer file: " + bufferFile.getAbsolutePath());
                        } else {
                            LOG.warning("Failed to delete invalid buffer file: " + bufferFile.getAbsolutePath());
                        }
                    }
                } else {
                    LOG.warning("Loaded image from disk failed basic validation: " + bufferFile.getAbsolutePath());

                    // Delete invalid file
                    bufferFile.delete();
                }
            }
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to load buffer from disk: " + e.getMessage(), e);
        }
        return false;
    }

    /**
     * Enhanced image content validation for detecting incomplete renders.
     * Samples the image and checks for blank/empty regions that would indicate
     * a partial render.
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

    public void markAsCompleted() {
        status.set(RenderingStatus.COMPLETED);
        bufferValid = true;
        lastUpdateTimestamp = System.currentTimeMillis();
        lastCompletionTime = System.currentTimeMillis();
        recentlyCompleted = true;
    }

    /**
     * Sets the current rendering progress percentage. This helps track how
     * complete a rendering job is.
     *
     * @param percentage The completion percentage (0-100)
     */
    public void setCompletionPercentage(int percentage) {
        this.completionPercentage = Math.min(100, Math.max(0, percentage));
    }

    /**
     * Gets the current rendering progress percentage.
     *
     * @return The completion percentage
     */
    public int getCompletionPercentage() {
        return completionPercentage;
    }
}
