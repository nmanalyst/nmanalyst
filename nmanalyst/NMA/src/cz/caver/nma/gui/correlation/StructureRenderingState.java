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
 * Encapsulates the rendering state for a specific structure's correlation
 * matrix. Provides thread-safe access to rendering state and buffer management.
 */
public class StructureRenderingState {

    private static final Logger LOG = Logger.getLogger(StructureRenderingState.class.getName());

    /**
     * Possible states of the rendering process
     */
    public enum RenderingStatus {
        IDLE, // No rendering has started or needed
        RENDERING, // Rendering is in progress
        COMPLETED    // Rendering has completed successfully
    }

    private final Structure structure;
    private final AtomicReference<RenderingStatus> status = new AtomicReference<>(RenderingStatus.IDLE);
    private volatile Image buffer;
    private volatile Promise<?> renderingTask;
    private volatile long lastUpdateTimestamp;
    private volatile long renderingStartTime;

    /**
     * Creates a new rendering state for a specific structure.
     *
     * @param structure The structure this state belongs to
     */
    public StructureRenderingState(Structure structure) {
        this.structure = structure;
        this.lastUpdateTimestamp = System.currentTimeMillis();
    }

    /**
     * Gets the structure associated with this rendering state.
     *
     * @return The structure
     */
    public Structure getStructure() {
        return structure;
    }

    /**
     * Gets the current rendering status.
     *
     * @return The current status
     */
    public RenderingStatus getStatus() {
        return status.get();
    }

    /**
     * Attempts to update the rendering status.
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
            }
        }
        return updated;
    }

    /**
     * Sets the rendering status regardless of current value.
     *
     * @param newStatus The new status to set
     */
    public void setStatus(RenderingStatus newStatus) {
        status.set(newStatus);
        lastUpdateTimestamp = System.currentTimeMillis();
        if (newStatus == RenderingStatus.RENDERING) {
            renderingStartTime = System.currentTimeMillis();
        }
    }

    /**
     * Gets the precomputed image buffer.
     *
     * @return The image buffer or null if not set
     */
    public Image getBuffer() {
        return buffer;
    }

    /**
     * Sets the precomputed image buffer.
     *
     * @param buffer The image buffer
     */
    public void setBuffer(Image buffer) {
        this.buffer = buffer;
        lastUpdateTimestamp = System.currentTimeMillis();
    }

    /**
     * Gets the current rendering task.
     *
     * @return The Promise representing the rendering task
     */
    public Promise<?> getRenderingTask() {
        return renderingTask;
    }

    /**
     * Sets the current rendering task.
     *
     * @param renderingTask The Promise representing the rendering task
     */
    public void setRenderingTask(Promise<?> renderingTask) {
        this.renderingTask = renderingTask;
        lastUpdateTimestamp = System.currentTimeMillis();
    }

    /**
     * Gets the timestamp of the last update to this state.
     *
     * @return The timestamp in milliseconds
     */
    public long getLastUpdateTimestamp() {
        return lastUpdateTimestamp;
    }

    /**
     * Gets the rendering start time.
     *
     * @return The start time in milliseconds, or 0 if rendering hasn't started
     */
    public long getRenderingStartTime() {
        return renderingStartTime;
    }

    /**
     * Gets the rendering duration (if completed).
     *
     * @return The duration in milliseconds, or -1 if rendering hasn't completed
     */
    public long getRenderingDuration() {
        if (status.get() == RenderingStatus.COMPLETED && renderingStartTime > 0) {
            return lastUpdateTimestamp - renderingStartTime;
        }
        return -1;
    }

    /**
     * Checks if this rendering state has an active rendering task.
     *
     * @return true if a rendering task is in progress
     */
    public boolean isRendering() {
        return status.get() == RenderingStatus.RENDERING
                && renderingTask != null
                && !renderingTask.isDone();
    }

    /**
     * Checks if this rendering state has a completed buffer.
     *
     * @return true if rendering is complete and a buffer is available
     */
    public boolean hasCompletedBuffer() {
        return status.get() == RenderingStatus.COMPLETED && buffer != null;
    }

    /**
     * Cancels the current rendering task if one exists.
     *
     * @return true if a task was cancelled, false otherwise
     */
    public boolean cancelRendering() {
        Promise<?> task = renderingTask;
        if (task != null && !task.isDone()) {
            boolean cancelled = task.cancel(true);
            if (cancelled) {
                setStatus(RenderingStatus.IDLE);
                LOG.info("Cancelled rendering task for structure: " + structure.getName());
            }
            return cancelled;
        }
        return false;
    }

    /**
     * Saves the buffer to a temporary file for potential later reuse. This is
     * useful for very large structures that take a long time to render.
     */
    public void saveBufferToDisk() {
        if (buffer == null || !hasCompletedBuffer()) {
            return;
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
            LOG.info("Saved correlation buffer to disk: " + bufferFile.getAbsolutePath());

        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to save buffer to disk: " + e.getMessage(), e);
        }
    }

    /**
     * Loads the buffer from disk if available.
     *
     * @return true if buffer was successfully loaded
     */
    public boolean loadBufferFromDisk() {
        try {
            File tempDir = new File(System.getProperty("java.io.tmpdir"), "correlation_buffers");
            File bufferFile = new File(tempDir, structure.getName().replaceAll("[^a-zA-Z0-9.-]", "_") + ".png");

            if (bufferFile.exists()) {
                BufferedImage loadedImage = ImageIO.read(bufferFile);
                if (loadedImage != null) {
                    // Ensure we set both buffer and status atomically
                    synchronized (this) {
                        buffer = loadedImage;
                        status.set(RenderingStatus.COMPLETED); // Force status update
                        lastUpdateTimestamp = System.currentTimeMillis();
                    }
                    LOG.info("Loaded correlation buffer from disk: " + bufferFile.getAbsolutePath()
                            + " - Status is now: " + status.get());
                    return true;
                }
            }
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to load buffer from disk: " + e.getMessage(), e);
        }
        return false;
    }

    @Override
    public String toString() {
        return "StructureRenderingState{"
                + "structure=" + structure.getName()
                + ", status=" + status.get()
                + ", hasBuffer=" + (buffer != null)
                + ", isRendering=" + isRendering()
                + '}';
    }
}
