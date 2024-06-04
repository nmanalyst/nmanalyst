/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

import com.caversoft.structure.Structure;
import java.io.File;
import java.io.Serializable;

/**
 *
 * @author Pierre
 */
public class NMAFluctuationResult implements NMAResultBase, Comparable<NMAFluctuationResult>, Serializable {

    /**
     * Unique ID.
     */
    final private int internalId;
    private final Structure structure;

    /**
     * Computation directory of current results.
     */
    private File computationDirectory = null;

    public NMAFluctuationResult(int id, Structure structure) {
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

    //TODO ControlalbleStructure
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

        final NMAFluctuationResult other = (NMAFluctuationResult) obj;
        if (!this.structure.equals(other.structure)) {
            return false;
        }
        return this.internalId == other.internalId;

    }

    @Override
    public int compareTo(NMAFluctuationResult o) {
        return Integer.compare(internalId, o.internalId);
    }

}
