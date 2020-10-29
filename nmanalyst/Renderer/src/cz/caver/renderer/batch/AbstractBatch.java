package cz.caver.renderer.batch;

import com.caversoft.color.Color;
import java.nio.FloatBuffer;
import com.jogamp.opengl.GL2GL3;
import javax.vecmath.Vector3f;

/**
 * Abstract class which implements the common functionality of all specific
 * batches.
 */
public abstract class AbstractBatch {

    /**
     * Size of the batch.
     */
    private int batchCapacity;
    /**
     * Pointer to the end of positions FloatBuffer.
     */
    private int currentBatchSize;
    /**
     * Buffer of atom positions.
     */
    protected FloatBuffer positions;
    /**
     * Buffer of atom radii.
     */
    protected FloatBuffer radii;
    /**
     * Buffer of atom positions.
     */
    protected FloatBuffer colors;

    public AbstractBatch(int batchSize) {
        this.batchCapacity = batchSize;
        this.currentBatchSize = 0;

        // each atom position and color has 3 float values
        positions = FloatBuffer.allocate(batchCapacity * 3);
        radii = FloatBuffer.allocate(batchCapacity);
        colors = FloatBuffer.allocate(batchCapacity * 3);
    }

    /**
     * Returns the size of the batch.
     *
     * @return batch capacity
     */
    public int getBatchCapacity() {
        return batchCapacity;
    }

    /**
     * Returns the number of items which are currently in the batch.
     *
     * @return current batch size
     */
    public int getCurrentBatchSize() {
        return currentBatchSize;
    }

    /**
     * Increases the value of current items in batch.
     */
    public void incrementCurrentBatchSize() {
        ++currentBatchSize;
    }

    /**
     * Increases the value of current items in batch.
     */
    public void addToCurrentBatchSize(int value) {
        currentBatchSize += value;
    }

    /**
     * Initializes the batch to empty value.
     */
    public void clearBatch() {
        currentBatchSize = 0;
        positions.clear();
        radii.clear();
        colors.clear();
    }

    /**
     * Detects if the batch is full.
     *
     * @return true if the batch is full, false otherwise
     */
    public boolean isFull() {
        return currentBatchSize >= batchCapacity;
    }

    /**
     * Detects if there are still 2 empty positions in batch. Necessary when
     * adding two end atoms of a stick, tube etc. It is not suitable to insert
     * just one end atom to batch.
     *
     * @return true if there are still 2 positions available for atom adding,
     * false otherwise
     */
    public boolean isAlmostFull() {
        return currentBatchSize + 1 == batchCapacity;
    }

    /**
     * Detects if the batch is empty.
     *
     * @return true if the batch is empty, false otherwise
     */
    public boolean isEmpty() {
        return currentBatchSize == 0;
    }

    /**
     * Abstract method for batch rendering. Implemented in particular xxxBatch
     * classes.
     *
     * @param gl OpenGl gl
     * @param material color of atom
     */
    public abstract void renderBatch(GL2GL3 gl);

    public void addPosition(Vector3f position) {
        positions.put(position.x);
        positions.put(position.y);
        positions.put(position.z);
    }

    public void addColor(Color color) {
        colors.put(color.getR());
        colors.put(color.getG());
        colors.put(color.getB());
    }
}
