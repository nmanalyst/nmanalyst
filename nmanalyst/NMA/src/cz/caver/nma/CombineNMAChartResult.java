package cz.caver.nma;

import com.caversoft.structure.Structure;
import java.io.File;
import java.io.Serializable;

/**
 * Represents the result of a combined NMA chart analysis.
 * This class is analogous to SingleNMAChartResult.
 * 
 */
public class CombineNMAChartResult implements NMAResultBase, Comparable<CombineNMAChartResult>, Serializable {

    /**
     * Unique ID.
     */
    private final int internalId;
    private final Structure structure;

    /**
     * Computation directory of current results.
     */
    private File computationDirectory = null;

    public CombineNMAChartResult(int id, Structure structure) {
        this.internalId = id;
        this.structure = structure;
    }

    public int getInternalId() {
        return internalId;
    }

    @Override
    public void setComputationDirectory(File directory) {
        computationDirectory = directory;
    }

    @Override
    public File getComputationDirectory() {
        return computationDirectory;
    }

    // TODO: ControllableStructure
    @Override
    public Structure getStructure() {
        return structure;
    }

    @Override
    public int hashCode() {
        int hash = 5;
        hash = 89 * hash + this.internalId;
        return hash;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }

        final CombineNMAChartResult other = (CombineNMAChartResult) obj;
        if (!this.structure.equals(other.structure)) {
            return false;
        }
        return this.internalId == other.internalId;
    }

    @Override
    public int compareTo(CombineNMAChartResult o) {
        return Integer.compare(internalId, o.internalId);
    }
}
