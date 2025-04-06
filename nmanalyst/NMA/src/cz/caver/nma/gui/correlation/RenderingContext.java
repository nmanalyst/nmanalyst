package cz.caver.nma.gui.correlation;

import com.caversoft.structure.Structure;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.geom.Rectangle2D;

/**
 * Immutable container that encapsulates all necessary context for a single
 * correlation matrix rendering operation. This ensures isolation of rendering
 * state even when the active structure changes during rendering.
 */
public class RenderingContext {

    private final Structure structure;
    private final CorrelationDataset dataset;
    private final Image buffer;
    private final Graphics2D graphics;
    private final Rectangle2D renderArea;
    private final long creationTimestamp;

    /**
     * Creates a new rendering context with all necessary references.
     *
     * @param structure The structure being rendered
     * @param dataset The correlation dataset for the structure
     * @param buffer The image buffer to render into
     * @param graphics The graphics context for rendering
     * @param renderArea The area to render into
     */
    public RenderingContext(Structure structure, CorrelationDataset dataset,
            Image buffer, Graphics2D graphics, Rectangle2D renderArea) {
        this.structure = structure;
        this.dataset = dataset;
        this.buffer = buffer;
        this.graphics = graphics;
        this.renderArea = renderArea;
        this.creationTimestamp = System.currentTimeMillis();
    }

    // Getters only - no setters to ensure immutability
    public Structure getStructure() {
        return structure;
    }

    public CorrelationDataset getDataset() {
        return dataset;
    }

    public Image getBuffer() {
        return buffer;
    }

    public Graphics2D getGraphics() {
        return graphics;
    }

    public Rectangle2D getRenderArea() {
        return renderArea;
    }

    public long getCreationTimestamp() {
        return creationTimestamp;
    }

    /**
     * Checks if this context is still valid for the given structure. This helps
     * detect when a rendering operation should be cancelled because the user
     * has switched to a different structure. Modified to always return true to
     * allow background rendering.
     */
    public boolean isValidForStructure(Structure currentStructure) {
        // Always return true to allow background rendering
        return true;
    }

    /**
     * Returns the age of this context in milliseconds.
     */
    public long getAgeMillis() {
        return System.currentTimeMillis() - creationTimestamp;
    }
}
