/**
 *
 * @author Pierre
 */
package cz.caver.nma.model;

import com.caversoft.structure.Structure;
import java.util.HashMap;
import java.util.Map;
import java.lang.ref.WeakReference;

/**
 * Encapsulates the state of a single normal mode computation, ensuring thread
 * safety and isolation between concurrent computations. This class prevents
 * race conditions by isolating eigenvector data for each structure's
 * computation.
 */
public class NMAComputationContext {

    // Calculation intermediate results
    private double[][] ks;
    private double[][] myEigenVectorsNOSlice;
    private double[] myEigenValuesNOSlice;
    private final WeakReference<Structure> structureRef;
    private final long creationTimestamp;
    private Map<String, Object> additionalData = new HashMap<>();
    private final String structureName;

    /**
     * Creates a new computation context for the specified structure.
     *
     * @param structure The structure being processed
     */
    public NMAComputationContext(Structure structure) {
        this.structureRef = new WeakReference<>(structure);
        this.structureName = structure != null ? structure.getName() : "unknown";
        this.creationTimestamp = System.currentTimeMillis();
    }

    /**
     * Gets the force constants matrix.
     *
     * @return The force constants matrix
     */
    public double[][] getKs() {
        return ks;
    }

    /**
     * Sets the force constants matrix.
     *
     * @param ks The force constants matrix
     */
    public void setKs(double[][] ks) {
        this.ks = ks;
    }

    /**
     * Gets the eigenvectors matrix without slicing.
     *
     * @return The eigenvectors matrix
     */
    public double[][] getEigenVectorsNOSlice() {
        return myEigenVectorsNOSlice;
    }

    /**
     * Sets the eigenvectors matrix without slicing.
     *
     * @param myEigenVectorsNOSlice The eigenvectors matrix
     */
    public void setEigenVectorsNOSlice(double[][] myEigenVectorsNOSlice) {
        this.myEigenVectorsNOSlice = myEigenVectorsNOSlice;
    }

    /**
     * Gets the eigenvalues array without slicing.
     *
     * @return The eigenvalues array
     */
    public double[] getEigenValuesNOSlice() {
        return myEigenValuesNOSlice;
    }

    /**
     * Sets the eigenvalues array without slicing.
     *
     * @param myEigenValuesNOSlice The eigenvalues array
     */
    public void setEigenValuesNOSlice(double[] myEigenValuesNOSlice) {
        this.myEigenValuesNOSlice = myEigenValuesNOSlice;
    }

    /**
     * Gets the structure associated with this computation context.
     *
     * @return The structure or null if it has been garbage collected
     */
    public Structure getStructure() {
        return structureRef.get();
    }

    /**
     * Gets the timestamp when this context was created.
     *
     * @return The creation timestamp
     */
    public long getCreationTimestamp() {
        return creationTimestamp;
    }

    /**
     * Stores additional data in this context.
     *
     * @param key The key for the data
     * @param value The data value
     */
    public void putData(String key, Object value) {
        if (additionalData != null) {
            additionalData.put(key, value);
        }
    }

    /**
     * Retrieves additional data from this context.
     *
     * @param key The key for the data
     * @return The data value, or null if not found
     */
    public Object getData(String key) {
        return additionalData != null ? additionalData.get(key) : null;
    }

    /**
     * Cleans up this context by nullifying large data structures to help the
     * garbage collector reclaim memory.
     */
    public void cleanup() {
        this.ks = null;
        this.myEigenVectorsNOSlice = null;
        this.myEigenValuesNOSlice = null;
        if (this.additionalData != null) {
            this.additionalData.clear();
            this.additionalData = null;
        }
    }

    @Override
    public String toString() {
        return "NMAComputationContext{structure=" + structureName
                + ", created=" + creationTimestamp + "}";
    }
}